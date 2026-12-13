package com.moaz.cashier.sync

import com.moaz.cashier.ui.tr

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.moaz.cashier.data.AppDatabase
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Expense
import com.moaz.cashier.data.Payment
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.ProductAddon
import com.moaz.cashier.data.ProductVariant
import com.moaz.cashier.data.PromoCode
import com.moaz.cashier.data.Purchase
import com.moaz.cashier.data.PurchaseItem
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.data.Setting
import com.moaz.cashier.data.Supplier
import com.moaz.cashier.data.SupplierPayment
import com.moaz.cashier.data.SettingKeys
import com.moaz.cashier.data.Stocktake
import com.moaz.cashier.data.StocktakeItem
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

    data class Success(
        val pushed: Int,
        val pulled: Int,
        /** Outbox rows quarantined after repeated failures (see SyncEngine). */
        val quarantined: Int = 0
    ) : SyncResult()

    /** Some rows synced, then a failure stopped the run. Queue keeps the rest. */
    data class Partial(
        val pushed: Int,
        val pulled: Int,
        val error: String,
        val quarantined: Int = 0
    ) : SyncResult()

    data class Failed(val error: String) : SyncResult()
}

/**
 * Offline-first cloud sync engine backed by Cloud Firestore (v1.5.0).
 *
 * Local changes are recorded in the sync_queue outbox by the repository, in
 * the same transaction as the change. This engine is the only place that
 * talks to the network:
 *  - PUSH: writes pending outbox rows to Firestore in batches of 200,
 *    repeating until the queue is empty (capped, see MAX_PUSH_BATCHES),
 *    marking each row synced. A network/permission failure stops the run
 *    and records the error on that row. Rows that have already failed
 *    [MAX_ATTEMPTS] times are quarantined: skipped so one poison row can
 *    never block everything behind it, and counted in the result.
 *  - PULL: only after the push loop drains, fetches each collection from
 *    the SERVER (never the Firestore cache, so a stale cache can never
 *    overwrite newer local rows or stamp a fake "last sync") and applies
 *    documents locally by id (last-write-wins; deletes made on other
 *    devices are not propagated). Entities that still have a pending
 *    outbox row (e.g. quarantined) are skipped, so pull never clobbers a
 *    local change that has not reached the server yet. Pulled rows are
 *    written through the DAOs directly, bypassing the repository, so they
 *    are never queued back into the outbox.
 *
 * Data layout: shops/{ownerUid}/{collection}/{docId}. Collection names
 * follow the existing convention — the plural table name: products,
 * customers, sales, sale_items, expenses, payments, currencies,
 * sale_returns, sale_return_items, product_variants, product_addons,
 * promo_codes, suppliers, purchases, purchase_items, supplier_payments,
 * stocktakes, stocktake_items, settings. Outbox entityTypes for the
 * newer tables may be singular (product_variant, product_addon,
 * promo_code, supplier, purchase, purchase_item, supplier_payment,
 * stocktake, stocktake_item, setting); [collectionFor] pluralizes
 * them to the names above. docId is the entityId as a string — except
 * currencies (docId = currency code) and settings (docId = setting
 * key, only [SettingKeys.SYNCED_KEYS] shop-wide keys), both taken
 * from the payload. Document fields are the parsed JSON payload map
 * (numbers stay [Long]).
 * Security rules (see README) let the owner AND any active member of
 * the shop (memberships/{uid}.ownerUid == ownerUid, v1.10.15) read
 * and write shops/{ownerUid}/..., so employees sync the same shop
 * data under the manager's UID from their own phones.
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
        // Distinct quarantined outbox row ids seen in this run.
        val quarantinedIds = mutableSetOf<Long>()
        try {
            val shop = FirebaseFirestore.getInstance()
                .collection("shops").document(ownerUid)

            // ---- PUSH pending outbox rows, oldest first, until drained ----
            var batches = 0
            var queueDrained = false
            while (batches < MAX_PUSH_BATCHES) {
                batches++
                val pending = db.syncQueueDao().pending(limit = PUSH_BATCH_SIZE)
                if (pending.isEmpty()) {
                    queueDrained = true
                    break
                }
                var progressed = false
                for (entry in pending) {
                    // Poison-pill quarantine: a row that keeps failing is
                    // skipped (and counted) instead of blocking the queue.
                    if (entry.attempts >= MAX_ATTEMPTS) {
                        quarantinedIds.add(entry.id)
                        continue
                    }
                    val payload = JsonUtil.parse(entry.payload) as? Map<*, *>
                    val collection = collectionFor(entry.entityType)
                    val docId = docIdFor(collection, entry.entityId, payload)
                    if (payload == null || docId == null) {
                        // Malformed row: record the failure and move on;
                        // after MAX_ATTEMPTS it is quarantined above.
                        db.syncQueueDao().recordFailure(
                            entry.id, tr("بيانات مزامنة غير صالحة")
                        )
                        if (entry.attempts + 1 >= MAX_ATTEMPTS) {
                            quarantinedIds.add(entry.id)
                        }
                        progressed = true
                        continue
                    }
                    val doc = shop.collection(collection).document(docId)
                    // withTimeoutOrNull: Firestore calls can hang while
                    // offline. A timeout returns null and is treated as a
                    // failure; the outbox row stays pending.
                    // Systemic failures (offline, auth, permission) must
                    // not count toward quarantine: five offline syncs
                    // would otherwise quarantine healthy rows one by one.
                    var systemicFailure = false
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
                        if (done == true) {
                            null
                        } else {
                            systemicFailure = true
                            TIMEOUT_MESSAGE
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        systemicFailure = isSystemic(e)
                        friendlyError(e)
                    }
                    if (failure == null) {
                        db.syncQueueDao().markSynced(
                            entry.id, System.currentTimeMillis()
                        )
                        pushed++
                        progressed = true
                    } else {
                        // Network/permission failures are systemic: stop at
                        // the first one; the queue keeps the rest. The row
                        // still counts toward quarantine on later runs.
                        if (!systemicFailure) {
                            db.syncQueueDao().recordFailure(entry.id, failure)
                            if (entry.attempts + 1 >= MAX_ATTEMPTS) {
                                quarantinedIds.add(entry.id)
                            }
                        }
                        return@withContext SyncResult.Partial(
                            pushed, pulled, failure, quarantinedIds.size
                        )
                    }
                }
                // A batch of only quarantined rows makes no progress; the
                // queue is as drained as it can get this run.
                if (!progressed) {
                    queueDrained = true
                    break
                }
            }
            if (!queueDrained) {
                // Batch cap hit with rows still pending: do not pull over
                // unpushed local changes and do not stamp last-sync.
                return@withContext SyncResult.Partial(
                    pushed, pulled,
                    tr("تبقّت عناصر كثيرة بانتظار الرفع — شغّل المزامنة مجدداً"),
                    quarantinedIds.size
                )
            }

            // Entities still pending (quarantined rows, or rows queued
            // while pushing) must not be overwritten by pull.
            val pendingKeys = pendingEntityKeys()

            // ---- PULL remote documents (server only) and apply by id ----
            for (collection in PULL_COLLECTIONS) {
                val snapshot = try {
                    withTimeoutOrNull(NETWORK_TIMEOUT_MS) {
                        shop.collection(collection).get(Source.SERVER).await()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withContext failureResult(
                        pushed, pulled, friendlyError(e), quarantinedIds.size
                    )
                } ?: return@withContext failureResult(
                    pushed, pulled, TIMEOUT_MESSAGE, quarantinedIds.size
                )
                val rows = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    // Security: payload identity must match the
                    // document id, else one doc could overwrite
                    // a different local row (pull poisoning).
                    val payloadId = (data["id"] as? Number)?.toLong()
                    val ok = when (collection) {
                        "currencies" -> data["code"]?.toString() == doc.id
                        "settings" -> data["key"]?.toString() == doc.id
                        else -> payloadId != null &&
                            payloadId.toString() == doc.id
                    }
                    if (ok) data else null
                }
                pulled += applyPulledRows(collection, rows, pendingKeys)
            }

            // Housekeeping: drop synced outbox rows older than 30 days.
            db.syncQueueDao().deleteSyncedBefore(
                System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
            )
            if (quarantinedIds.isNotEmpty()) {
                // Not a full success: leave LAST_SYNC_AT untouched so the
                // manager can see the sync never fully completed.
                return@withContext SyncResult.Partial(
                    pushed, pulled,
                    tr("اكتملت المزامنة مع عزل عناصر فشلت مراراً"),
                    quarantinedIds.size
                )
            }
            // Only a complete push + server pull stamps last-sync; cache
            // reads and failures above never reach this line.
            db.settingDao().upsert(
                Setting(SettingKeys.LAST_SYNC_AT, System.currentTimeMillis().toString())
            )
            SyncResult.Success(pushed, pulled, quarantinedIds.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failureResult(pushed, pulled, friendlyError(e), quarantinedIds.size)
        }
    }

    private fun failureResult(
        pushed: Int,
        pulled: Int,
        error: String,
        quarantined: Int = 0
    ): SyncResult =
        if (pushed > 0 || pulled > 0) {
            SyncResult.Partial(pushed, pulled, error, quarantined)
        } else {
            SyncResult.Failed(error)
        }

    /**
     * (collection, entityId) pairs that still have a pending outbox row.
     * Currencies key on entityId 0 in the outbox, so their code is read
     * from the payload and hashed into the key via [currencyKey].
     */
    private suspend fun pendingEntityKeys(): Set<Pair<String, Long>> {
        val keys = mutableSetOf<Pair<String, Long>>()
        for (entry in db.syncQueueDao().pending(limit = MAX_PENDING_KEYS)) {
            val collection = collectionFor(entry.entityType)
            if (collection == "currencies") {
                val payload = JsonUtil.parse(entry.payload) as? Map<*, *>
                val code = payload?.get("code") as? String
                if (!code.isNullOrBlank()) {
                    keys.add(collection to currencyKey(code))
                }
            } else if (collection == "settings") {
                val payload = JsonUtil.parse(entry.payload) as? Map<*, *>
                val key = payload?.get("key") as? String
                if (!key.isNullOrBlank()) {
                    keys.add(collection to currencyKey(key))
                }
            } else {
                keys.add(collection to entry.entityId)
            }
        }
        return keys
    }

    private fun currencyKey(code: String): Long = code.hashCode().toLong()

    /**
     * Firestore collection for an outbox entityType. Existing types are
     * already plural table names and pass through unchanged; the newer
     * singular types are pluralized to the same convention.
     */
    private fun collectionFor(entityType: String): String =
        when (entityType) {
            "product_variant" -> "product_variants"
            "product_addon" -> "product_addons"
            "promo_code" -> "promo_codes"
            "supplier" -> "suppliers"
            "purchase" -> "purchases"
            "purchase_item" -> "purchase_items"
            "supplier_payment" -> "supplier_payments"
            "product" -> "products"
            "customer" -> "customers"
            "sale" -> "sales"
            "sale_item" -> "sale_items"
            "expense" -> "expenses"
            "payment" -> "payments"
            "currency" -> "currencies"
            "sale_return" -> "sale_returns"
            "sale_return_item" -> "sale_return_items"
            "stocktake" -> "stocktakes"
            "stocktake_item" -> "stocktake_items"
            "setting" -> "settings"
            else -> entityType
        }

    /**
     * Firestore document id for an outbox row: the entityId as a string,
     * except currencies whose id is the currency code inside the payload
     * (their outbox entityId is always 0). Null if a currency payload has
     * no usable code.
     */
    private fun docIdFor(collection: String, entityId: Long, payload: Map<*, *>?): String? =
        when (collection) {
            "currencies" ->
                (payload?.get("code") as? String)?.takeIf { it.isNotBlank() }
                    ?: entityId.takeIf { it != 0L }?.toString()
            "settings" ->
                (payload?.get("key") as? String)
                    ?.takeIf { it in SettingKeys.SYNCED_KEYS }
            else -> entityId.toString()
        }

    /** True for failures that say nothing about this row's validity. */
    private fun isSystemic(e: Exception): Boolean {
        val code = (e as? FirebaseFirestoreException)?.code
        if (code != null) {
            return when (code) {
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED,
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> true
                else -> false
            }
        }
        // Wrapped exception without a Firestore code: same raw
        // fallback as friendlyError, so unpublished rules can never
        // quarantine healthy rows one by one.
        val raw = (e.message ?: "").lowercase()
        return "permission" in raw ||
            "insufficient permissions" in raw ||
            "client is offline" in raw ||
            "unavailable" in raw ||
            "has not been used" in raw ||
            "does not exist" in raw
    }

    /** Short Arabic message for a sync failure; never leaks raw exceptions. */
    private fun friendlyError(e: Exception): String {
        val firestoreError = e as? FirebaseFirestoreException
        val code = firestoreError?.code
        // "Firestore not created / API disabled" also surfaces as
        // PERMISSION_DENIED, so use the server message to tell it apart
        // from a genuine rules/ownership denial.
        val raw = (e.message ?: "").lowercase()
        val notEnabled = "has not been used" in raw ||
            "is disabled" in raw ||
            "not enabled" in raw ||
            "does not exist" in raw ||
            "database (default) does not exist" in raw
        // v1.10.19: permission-denied must never read as offline.
        // The code is authoritative; the raw message only covers
        // wrapped exceptions that lost their Firestore type.
        val permissionDenied =
            code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                (code == null && ("permission" in raw ||
                    "insufficient permissions" in raw))
        val offline =
            code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
                (code == null && ("client is offline" in raw ||
                    "unavailable" in raw))
        return when {
            notEnabled ->
                tr("المزامنة السحابية غير مفعّلة بعد — فعّل Firestore من Firebase Console (مشروع cashier-mz) ثم أعد المزامنة")
            code == FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                tr("انتهت جلسة تسجيل الدخول — سجّل الدخول مجدداً ثم أعد المزامنة")
            permissionDenied -> RULES_MESSAGE
            offline -> OFFLINE_MESSAGE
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
        rows: List<Map<String, Any?>>,
        pendingKeys: Set<Pair<String, Long>> = emptySet()
    ): Int {
        var applied = 0
        for (row in rows) {
            // Never overwrite an entity that still has a pending local
            // change (e.g. a quarantined outbox row) with the server copy.
            if (collection == "currencies") {
                val code = row.stringField("code")
                if (code != null &&
                    (collection to currencyKey(code)) in pendingKeys
                ) {
                    continue
                }
            } else if (collection == "settings") {
                val key = row.stringField("key")
                if (key != null &&
                    (collection to currencyKey(key)) in pendingKeys
                ) {
                    continue
                }
            } else {
                val rowId = row.longField("id", 0)
                // A document without a real local id would insert a fresh
                // duplicate row on every pull; skip it as malformed.
                if (rowId <= 0L) continue
                if ((collection to rowId) in pendingKeys) continue
            }
            try {
                when (collection) {
                    "settings" -> {
                        // Only shop-wide keys are accepted from the
                        // cloud; device-local settings (language,
                        // printer, logo path...) can never be
                        // overwritten by a pulled document.
                        val key = row.stringField("key") ?: continue
                        if (key !in SettingKeys.SYNCED_KEYS) continue
                        db.settingDao().upsert(
                            Setting(key, row.stringField("value") ?: "")
                        )
                    }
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
                            lowStockThreshold = row.intField("lowStockThreshold", 5),
                            soldByWeight = row.boolField("soldByWeight"),
                            scaleCode = row.stringField("scaleCode") ?: "",
                            expiryDate = row.longFieldOrNull("expiryDate")
                        )
                    )
                    "customers" -> db.customerDao().upsert(
                        Customer(
                            id = row.longField("id", 0),
                            name = row.stringField("name") ?: continue,
                            phone = row.stringField("phone") ?: "",
                            note = row.stringField("note") ?: "",
                            loyaltyPoints =
                                row.longField("loyaltyPoints", 0)
                                    .coerceAtLeast(0L)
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
                            promoCode = row.stringField("promoCode") ?: "",
                            promoDiscountMinor = row.longField("promoDiscountMinor", 0),
                            loyaltyDiscountMinor =
                                row.longField("loyaltyDiscountMinor", 0),
                            loyaltyPointsRedeemed =
                                row.longField("loyaltyPointsRedeemed", 0),
                            loyaltyPointsEarned =
                                row.longField("loyaltyPointsEarned", 0),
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
                                quantity = row.intField("quantity", 1),
                                variantId = row.longFieldOrNull("variantId"),
                                variantName = row.stringField("variantName") ?: "",
                                addonsText = row.stringField("addonsText") ?: "",
                                weightGrams = row.intField("weightGrams", 0)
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
                            loyaltyPointsDeducted =
                                row.longField("loyaltyPointsDeducted", 0),
                            loyaltyPointsRestored =
                                row.longField("loyaltyPointsRestored", 0),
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
                                restocked = row.boolFieldOrDefault("restocked", true)
                            )
                        )
                    )
                    "product_variants" -> db.variantDao().upsert(
                        ProductVariant(
                            id = row.longField("id", 0),
                            productId = row.longField("productId", 0),
                            name = row.stringField("name") ?: continue,
                            priceMinor = row.longField("priceMinor", 0),
                            costMinor = row.longField("costMinor", 0),
                            stock = row.intField("stock", 0),
                            barcode = row.stringField("barcode") ?: ""
                        )
                    )
                    "product_addons" -> db.addonDao().upsert(
                        ProductAddon(
                            id = row.longField("id", 0),
                            productId = row.longField("productId", 0),
                            name = row.stringField("name") ?: continue,
                            priceMinor = row.longField("priceMinor", 0),
                            active = row.boolFieldOrDefault("active", true)
                        )
                    )
                    "promo_codes" -> db.promoDao().upsert(
                        PromoCode(
                            id = row.longField("id", 0),
                            code = row.stringField("code") ?: continue,
                            type = row.stringField("type") ?: "percent",
                            value = row.longField("value", 0),
                            minTotalMinor = row.longField("minTotalMinor", 0),
                            expiryAt = row.longField("expiryAt", 0),
                            usageLimit = row.intField("usageLimit", 0),
                            usedCount = row.intField("usedCount", 0),
                            active = row.boolFieldOrDefault("active", true)
                        )
                    )
                    "suppliers" -> db.supplierDao().upsert(
                        Supplier(
                            id = row.longField("id", 0),
                            name = row.stringField("name") ?: continue,
                            phone = row.stringField("phone") ?: "",
                            note = row.stringField("note") ?: ""
                        )
                    )
                    "purchases" -> db.purchaseDao().upsertPurchase(
                        Purchase(
                            id = row.longField("id", 0),
                            supplierId = row.longField("supplierId", 0),
                            totalMinor = row.longField("totalMinor", 0),
                            paidMinor = row.longField("paidMinor", 0),
                            note = row.stringField("note") ?: "",
                            createdByName = row.stringField("createdByName") ?: "",
                            createdAt = row.longField(
                                "createdAt", System.currentTimeMillis()
                            )
                        )
                    )
                    "purchase_items" -> db.purchaseDao().upsertItems(
                        listOf(
                            PurchaseItem(
                                id = row.longField("id", 0),
                                purchaseId = row.longField("purchaseId", 0),
                                productId = row.longField("productId", 0),
                                productName = row.stringField("productName") ?: "",
                                costMinor = row.longField("costMinor", 0),
                                quantity = row.intField("quantity", 0)
                            )
                        )
                    )
                    "supplier_payments" -> db.purchaseDao().upsertPayment(
                        SupplierPayment(
                            id = row.longField("id", 0),
                            supplierId = row.longField("supplierId", 0),
                            amountMinor = row.longField("amountMinor", 0),
                            method = row.stringField("method") ?: "cash",
                            note = row.stringField("note") ?: "",
                            recordedByName =
                                row.stringField("recordedByName") ?: "",
                            createdAt = row.longField(
                                "createdAt", System.currentTimeMillis()
                            )
                        )
                    )
                    "stocktakes" -> db.stocktakeDao().upsert(
                        Stocktake(
                            id = row.longField("id", 0),
                            createdByName =
                                row.stringField("createdByName") ?: "",
                            note = row.stringField("note") ?: "",
                            createdAt = row.longField(
                                "createdAt", System.currentTimeMillis()
                            ),
                            appliedAt = row.longFieldOrNull("appliedAt"),
                            appliedByName =
                                row.stringField("appliedByName") ?: ""
                        )
                    )
                    "stocktake_items" -> db.stocktakeDao().upsertItems(
                        listOf(
                            StocktakeItem(
                                id = row.longField("id", 0),
                                stocktakeId = row.longField("stocktakeId", 0),
                                productId = row.longField("productId", 0),
                                productName =
                                    row.stringField("productName") ?: "",
                                expectedQty = row.intField("expectedQty", 0),
                                countedQty = row.intField("countedQty", 0)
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
        boolFieldOrDefault(key, false)

    private fun Map<*, *>.boolFieldOrDefault(key: String, default: Boolean): Boolean =
        when (val value = this[key]) {
            is Boolean -> value
            is Long -> value != 0L
            is Int -> value != 0
            is String -> value.equals("true", ignoreCase = true) || value == "1"
            else -> default
        }

    companion object {
        /** Pull order respects references (sales before their items). */
        private val PULL_COLLECTIONS = listOf(
            "settings", "currencies", "products", "product_variants",
            "product_addons", "customers", "promo_codes", "suppliers",
            "sales", "sale_items", "expenses", "payments",
            "sale_returns", "sale_return_items",
            "purchases", "purchase_items", "supplier_payments",
            "stocktakes", "stocktake_items"
        )

        /** Outbox rows pushed per batch; batches repeat until drained. */
        private const val PUSH_BATCH_SIZE = 200

        /** Safety cap on push batches per run (50 x 200 = 10,000 rows). */
        private const val MAX_PUSH_BATCHES = 50

        /** Failures after which an outbox row is quarantined (skipped). */
        private const val MAX_ATTEMPTS = 5

        /** Upper bound when listing still-pending entities before pull. */
        private const val MAX_PENDING_KEYS = 10_000

        /** Per-call network timeout so offline sync never hangs the UI. */
        private const val NETWORK_TIMEOUT_MS = 20_000L

        // Getters, not cached vals: language can switch at runtime.
        private val OFFLINE_MESSAGE: String
            get() = tr("لا يوجد اتصال بالإنترنت — ستتم المزامنة لاحقاً")

        /** Permission-denied: internet works, the rules do not. */
        private val RULES_MESSAGE: String
            get() = tr("قواعد المزامنة غير منشورة — على صاحب المحل نشر قواعد Firestore من Firebase Console: مشروع cashier-mz ← Firestore Database ← Rules ← لصق القواعد ← Publish، ثم أعد المزامنة")

        /** Ambiguous: never claim the device is offline on a timeout. */
        private val TIMEOUT_MESSAGE: String
            get() = tr("انتهت مهلة المزامنة — ستتم لاحقاً؛ تحقق من الإنترنت، وإن كان يعمل فقد تكون قواعد المزامنة غير منشورة")
    }
}
