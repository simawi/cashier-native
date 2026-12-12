package com.moaz.cashier.sync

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Outcome of one sync attempt, shown to the manager in Settings. */
sealed class SyncResult {
    /** No Supabase URL/key saved yet — the app stays fully offline. */
    object NotConfigured : SyncResult()

    data class Success(val pushed: Int, val pulled: Int) : SyncResult()

    /** Some rows synced, then a failure stopped the run. Queue keeps the rest. */
    data class Partial(val pushed: Int, val pulled: Int, val error: String) : SyncResult()

    data class Failed(val error: String) : SyncResult()
}

/**
 * Offline-first sync engine.
 *
 * Local changes are recorded in the sync_queue outbox by the repository, in
 * the same transaction as the change. This engine is the only place that
 * talks to the network:
 *  - PUSH: sends pending outbox rows to Supabase (upsert/delete), marking
 *    each row synced; stops at the first failure and records the error.
 *  - PULL: fetches each table and applies rows locally by id
 *    (last-write-wins; deletes made on other devices are not propagated).
 *
 * Without a configured Supabase project it returns [SyncResult.NotConfigured]
 * immediately. It never throws and never blocks sales: callers run it in a
 * background coroutine and only display the result.
 *
 * Known stub limitations (see README): row ids are local autoincrement
 * values, so two devices can collide; real multi-device sync needs UUIDs,
 * updated-at timestamps and Supabase RLS policies.
 */
class SyncEngine(private val db: AppDatabase) {

    suspend fun syncNow(): SyncResult = withContext(Dispatchers.IO) {
        val url = db.settingDao().get(SettingKeys.SUPABASE_URL).orEmpty()
        val anonKey = db.settingDao().get(SettingKeys.SUPABASE_ANON_KEY).orEmpty()
        val client = SupabaseClient(url, anonKey)
        if (!client.isConfigured) return@withContext SyncResult.NotConfigured

        var pushed = 0
        var pulled = 0
        try {
            // ---- PUSH pending outbox rows, oldest first ----
            val pending = db.syncQueueDao().pending(limit = 200)
            for (entry in pending) {
                val result = when (entry.operation) {
                    SyncOps.DELETE -> client.delete(entry.entityType, entry.entityId)
                    else -> client.upsert(entry.entityType, entry.payload)
                }
                if (result.isSuccess) {
                    db.syncQueueDao().markSynced(entry.id, System.currentTimeMillis())
                    pushed++
                } else {
                    val error = result.exceptionOrNull()?.message ?: "sync failed"
                    db.syncQueueDao().recordFailure(entry.id, error)
                    return@withContext SyncResult.Partial(pushed, pulled, error)
                }
            }

            // ---- PULL remote rows and apply by id ----
            for (table in PULL_TABLES) {
                val result = client.fetchAll(table)
                if (result.isFailure) {
                    val error = result.exceptionOrNull()?.message ?: "pull failed"
                    return@withContext if (pushed > 0 || pulled > 0) {
                        SyncResult.Partial(pushed, pulled, error)
                    } else {
                        SyncResult.Failed(error)
                    }
                }
                pulled += applyPulledRows(table, result.getOrDefault("[]"))
            }

            db.settingDao().upsert(
                Setting(SettingKeys.LAST_SYNC_AT, System.currentTimeMillis().toString())
            )
            // Housekeeping: drop synced outbox rows older than 30 days.
            db.syncQueueDao().deleteSyncedBefore(
                System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
            )
            SyncResult.Success(pushed, pulled)
        } catch (e: Exception) {
            if (pushed > 0 || pulled > 0) {
                SyncResult.Partial(pushed, pulled, e.message ?: "sync failed")
            } else {
                SyncResult.Failed(e.message ?: "sync failed")
            }
        }
    }

    /** Applies one table's pulled JSON array locally. Returns rows applied. */
    private suspend fun applyPulledRows(table: String, json: String): Int {
        val parsed = JsonUtil.parse(json) as? List<*> ?: return 0
        var applied = 0
        for (item in parsed) {
            val row = item as? Map<*, *> ?: continue
            try {
                when (table) {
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
                            createdAt = row.longField("createdAt", System.currentTimeMillis())
                        )
                    )
                    "payments" -> db.paymentDao().upsert(
                        Payment(
                            id = row.longField("id", 0),
                            customerId = row.longField("customerId", 0),
                            amountMinor = row.longField("amountMinor", 0),
                            note = row.stringField("note") ?: "",
                            createdAt = row.longField("createdAt", System.currentTimeMillis())
                        )
                    )
                    else -> continue
                }
                applied++
            } catch (e: Exception) {
                // Skip a malformed row; never let pull crash the app.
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
        private val PULL_TABLES = listOf(
            "currencies", "products", "customers",
            "sales", "sale_items", "expenses", "payments"
        )
    }
}
