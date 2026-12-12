package com.moaz.cashier.sync

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.moaz.cashier.data.AppDatabase
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Expense
import com.moaz.cashier.data.Payment
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.data.Setting
import com.moaz.cashier.data.SettingKeys
import com.moaz.cashier.data.SyncOps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Outcome of one sync attempt, shown to the manager in Settings. */
sealed class SyncResult {
    /** No signed-in owner account — sync cannot run. */
    object NotSignedIn : SyncResult()

    data class Success(val pushed: Int, val pulled: Int) : SyncResult()

    /** Some rows synced, then a failure stopped the run. Queue keeps the rest. */
    data class Partial(val pushed: Int, val pulled: Int, val error: String) : SyncResult()

    data class Failed(val error: String) : SyncResult()
}

/**
 * Offline-first cloud sync engine backed by Cloud Firestore (v1.5.0).
 *
 * Local changes are recorded in the sync_queue outbox by the repository, in
 * the same transaction as the change. This engine is the only place that
 * talks to the network:
 *  - PUSH: writes pending outbox rows to Firestore, marking each row synced;
 *    stops at the first failure and records the error on that row.
 *  - PULL: fetches each collection and applies documents locally by id
 *    (last-write-wins; deletes made on other devices are not propagated).
 *    Pulled rows are written through the DAOs directly, bypassing the
 *    repository, so they are never queued back into the outbox.
 *
 * Data layout: shops/{ownerUid}/{collection}/{docId}, where collection is
 * the outbox entityType (products, customers, sales, sale_items, expenses,
 * payments, currencies) and docId is the entityId as a string — except
 * currencies, whose docId is the currency code taken from the payload.
 * Document fields are the parsed JSON payload map (numbers stay [Long]).
 * Security rules (see README) only let the signed-in owner read/write
 * shops/{their own uid}/..., so [ownerUid] must be the UID of the account
 * currently signed in to Firebase Auth on this device.
 *
 * Firestore offline persistence is left at its default (enabled). A write
 * that times out here may therefore still land on the server later; that is
 * harmless because the outbox row stays pending and the next sync re-sends
 * the same set/delete, which is idempotent. The 20s timeouts only guard
 * the UI from hanging while offline.
 *
 * It never throws (other than coroutine cancellation) and never blocks
 * sales: callers run it in a background coroutine and only display the
 * result. If Firestore is not enabled in the Firebase Console yet, or the
 * device is offline, it returns [SyncResult.Failed]/[SyncResult.Partial]
 * with a short Arabic message and the app keeps working fully offline.
 *
 * Known limitation (see README): row ids are local autoincrement values,
 * so two devices can collide; single-device backup/restore is the safe
 * use until UUIDs and updated-at timestamps exist.
 */
class SyncEngine(private val db: AppDatabase) {

    suspend fun syncNow(ownerUid: String): SyncResult = withContext(Dispatchers.IO) {
        if (ownerUid.isBlank()) return@withContext SyncResult.NotSignedIn

        var pushed = 0
        var pulled = 0
        try {
            val shop = FirebaseFirestore.getInstance()
                .collection("shops").document(ownerUid)

            // ---- PUSH pending outbox rows, oldest first ----
            val pending = db.syncQueueDao().pending(limit = 200)
            for (entry in pending) {
                val payload = JsonUtil.parse(entry.payload) as? Map<*, *>
                val docId = docIdFor(entry.entityType, entry.entityId, payload)
                if (payload == null || docId == null) {
                    val error = tr("بيانات مزامنة غير صالحة")
                    db.syncQueueDao().recordFailure(entry.id, error)
                    return@withContext SyncResult.Partial(pushed, pulled, error)
                }
                val doc = shop.collection(entry.entityType).document(docId)
                // withTimeoutOrNull: Firestore calls can hang while offline.
                // A timeout returns null and is treated as a failure; the
                // outbox row stays pending for the next attempt.
                val failure: String? = try {
                    val done = withTimeoutOrNull(NETWORK_TIMEOUT_MS) {
                        if (entry.operation == SyncOps.DELETE) {
                            doc.delete().await()
                        } else {
                            @Suppress("UNCHECKED_CAST")
                            val data = payload as Map<String, Any>
                            doc.set(data).await()
                        }
                        true
                    }
                    // done == null means the call timed out (offline).
                    if (done == true) null else OFFLINE_MESSAGE
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    friendlyError(e)
                }
                if (failure == null) {
                    db.syncQueueDao().markSynced(entry.id, System.currentTimeMillis())
                    pushed++
                } else {
                    // Stop at the first failure; the queue keeps the rest.
                    db.syncQueueDao().recordFailure(entry.id, failure)
                    return@withContext SyncResult.Partial(pushed, pulled, failure)
                }
            }

            // ---- PULL remote documents and apply by id ----
            for (collection in PULL_COLLECTIONS) {
                val snapshot = withTimeoutOrNull(NETWORK_TIMEOUT_MS) {
                    shop.collection(collection).get().await()
                } ?: return@withContext failureResult(pushed, pulled, OFFLINE_MESSAGE)
                val rows = snapshot.documents.mapNotNull { it.data }
                pulled += applyPulledRows(collection, rows)
            }

            db.settingDao().upsert(
                Setting(SettingKeys.LAST_SYNC_AT, System.currentTimeMillis().toString())
            )
            // Housekeeping: drop synced outbox rows older than 30 days.
            db.syncQueueDao().deleteSyncedBefore(
                System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
            )
            SyncResult.Success(pushed, pulled)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failureResult(pushed, pulled, friendlyError(e))
        }
    }

    private fun failureResult(pushed: Int, pulled: Int, error: String): SyncResult =
        if (pushed > 0 || pulled > 0) {
            SyncResult.Partial(pushed, pulled, error)
        } else {
            SyncResult.Failed(error)
        }

    /**
     * Firestore document id for an outbox row: the entityId as a string,
     * except currencies whose id is the currency code inside the payload
     * (their outbox entityId is always 0). Null if a currency payload has
     * no usable code.
     */
    private fun docIdFor(entityType: String, entityId: Long, payload: Map<*, *>?): String? =
        if (entityType == "currencies") {
            (payload?.get("code") as? String)?.takeIf { it.isNotBlank() }
                ?: entityId.takeIf { it != 0L }?.toString()
        } else {
            entityId.toString()
        }

    /** Short Arabic message for a sync failure; never leaks raw exceptions. */
    private fun friendlyError(e: Exception): String {
        val code = (e as? FirebaseFirestoreException)?.code
        return when (code) {
            // Firestore not created in the console yet, rules not published,
            // or the signed-in account does not own shops/{ownerUid}.
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                tr("المزامنة السحابية غير مفعّلة بعد — فعّل Firestore من Firebase Console")
            FirebaseFirestoreException.Code.UNAVAILABLE -> OFFLINE_MESSAGE
            else -> tr("فشلت المزامنة، حاول مرة أخرى") +
                (code?.let { " (${it.name})" } ?: "")
        }
    }

    /**
     * Applies one collection's pulled documents locally. Returns rows
     * applied. Firestore returns Long/Double/String/Boolean values, which
     * the field helpers below already handle. Direct DAO upserts bypass
     * the repository, so pulled rows are not queued back into the outbox.
     */
    private suspend fun applyPulledRows(
        collection: String,
        rows: List<Map<String, Any?>>
    ): Int {
        var applied = 0
        for (row in rows) {
            try {
                when (collection) {
                    "currencies" -> db.currencyDao().upsert(
                        CurrencyRate(
                            code = row.stringField("code") ?: continue,
                            nameAr = row.stringField("nameAr") ?: "",
                            symbol = row.stringField("symbol") ?: "",
                            digits = row.intField("digits", 2),
                            rateMicros = row.longField("rateMicros", 1_000_000L),
                            isBase = row.boolField("isBase"),
                            sortOrder = row.intField("sortOrder", 0)
                        )
                    )
                    "products" -> db.productDao().upsert(
                        Product(
                            id = row.longField("id", 0),
                            name = row.stringField("name") ?: continue,
                            barcode = row.stringField("barcode") ?: "",
                            category = row.stringField("category") ?: "",
                            costMinor = row.longField("costMinor", 0),
                            priceMinor = row.longField("priceMinor", 0),
                            stock = row.intField("stock", 0),
                            lowStockThreshold = row.intField("lowStockThreshold", 5)
                        )
                    )
                    "customers" -> db.customerDao().upsert(
                        Customer(
                            id = row.longField("id", 0),
                            name = row.stringField("name") ?: continue,
                            phone = row.stringField("phone") ?: "",
                            note = row.stringField("note") ?: ""
                        )
                    )
                    "sales" -> db.saleDao().upsertSale(
                        Sale(
                            id = row.longField("id", 0),
                            customerId = row.longFieldOrNull("customerId"),
                            paymentMethod = row.stringField("paymentMethod") ?: "cash",
                            subtotalMinor = row.longField("subtotalMinor", 0),
                            discountMinor = row.longField("discountMinor", 0),
                            totalMinor = row.longField("totalMinor", 0),
                            paidMinor = row.longField("paidMinor", 0),
                            cashPaidMinor = row.longField("cashPaidMinor", 0),
                            transferPaidMinor = row.longField("transferPaidMinor", 0),
                            creditMinor = row.longField("creditMinor", 0),
                            shiftId = row.longFieldOrNull("shiftId"),
                            currencyCode = row.stringField("currencyCode") ?: "SDG",
                            soldByName = row.stringField("soldByName") ?: "",
                            voided = row.boolField("voided"),
                            createdAt = row.longField("createdAt", System.currentTimeMillis())
                        )
                    )
                    "sale_items" -> db.saleDao().upsertItems(
                        listOf(
                            SaleItem(
                                id = row.longField("id", 0),
                                saleId = row.longField("saleId", 0),
                                productId = row.longField("productId", 0),
                                productName = row.stringField("productName") ?: "",
                                priceMinor = row.longField("priceMinor", 0),
                                costMinor = row.longField("costMinor", 0),
                                quantity = row.intField("quantity", 1)
                            )
                        )
                    )
                    "expenses" -> db.expenseDao().upsert(
                        Expense(
                            id = row.longField("id", 0),
                            title = row.stringField("title") ?: continue,
                            category = row.stringField("category") ?: "",
                            amountMinor = row.longField("amountMinor", 0),
                            note = row.stringField("note") ?: "",
                            createdByName = row.stringField("createdByName") ?: "",
                            createdAt = row.longField("createdAt", System.currentTimeMillis())
                        )
                    )
                    "payments" -> db.paymentDao().upsert(
                        Payment(
                            id = row.longField("id", 0),
                            customerId = row.longField("customerId", 0),
                            amountMinor = row.longField("amountMinor", 0),
                            method = row.stringField("method") ?: "cash",
                            recordedByName = row.stringField("recordedByName") ?: "",
                            note = row.stringField("note") ?: "",
                            createdAt = row.longField("createdAt", System.currentTimeMillis())
                        )
                    )
                    "sale_returns" -> db.saleReturnDao().upsert(
                        com.moaz.cashier.data.SaleReturn(
                            id = row.longField("id", 0),
                            saleId = row.longField("saleId", 0),
                            customerId = row.longFieldOrNull("customerId"),
                            totalMinor = row.longField("totalMinor", 0),
                            refundMethod = row.stringField("refundMethod") ?: "cash",
                            reason = row.stringField("reason") ?: "",
                            createdByName = row.stringField("createdByName") ?: "",
                            shiftId = row.longFieldOrNull("shiftId"),
                            createdAt = row.longField("createdAt", System.currentTimeMillis())
                        )
                    )
                    "sale_return_items" -> db.saleReturnDao().upsertItems(
                        listOf(
                            com.moaz.cashier.data.SaleReturnItem(
                                id = row.longField("id", 0),
                                returnId = row.longField("returnId", 0),
                                saleItemId = row.longField("saleItemId", 0),
                                productId = row.longField("productId", 0),
                                productName = row.stringField("productName") ?: "",
                                priceMinor = row.longField("priceMinor", 0),
                                costMinor = row.longField("costMinor", 0),
                                quantity = row.intField("quantity", 1),
                                restocked = row.boolField("restocked")
                            )
                        )
                    )
                    else -> continue
                }
                applied++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Skip a malformed document; never let pull crash the app.
            }
        }
        return applied
    }

    private fun Map<*, *>.stringField(key: String): String? =
        this[key] as? String

    private fun Map<*, *>.longField(key: String, default: Long): Long =
        when (val value = this[key]) {
            is Long -> value
            is Int -> value.toLong()
            is Double -> value.toLong()
            is String -> value.toLongOrNull() ?: default
            else -> default
        }

    private fun Map<*, *>.longFieldOrNull(key: String): Long? =
        when (val value = this[key]) {
            is Long -> value
            is Int -> value.toLong()
            is Double -> value.toLong()
            is String -> value.toLongOrNull()
            else -> null
        }

    private fun Map<*, *>.intField(key: String, default: Int): Int =
        longField(key, default.toLong()).toInt()

    private fun Map<*, *>.boolField(key: String): Boolean =
        when (val value = this[key]) {
            is Boolean -> value
            is Long -> value != 0L
            is Int -> value != 0
            else -> false
        }

    companion object {
        /** Pull order respects references (sales before their items). */
        private val PULL_COLLECTIONS = listOf(
            "currencies", "products", "customers",
            "sales", "sale_items", "expenses", "payments",
            "sale_returns", "sale_return_items"
        )

        /** Per-call network timeout so offline sync never hangs the UI. */
        private const val NETWORK_TIMEOUT_MS = 20_000L

        private val OFFLINE_MESSAGE =
            tr("لا يوجد اتصال بالإنترنت — ستتم المزامنة لاحقاً")
    }
}
