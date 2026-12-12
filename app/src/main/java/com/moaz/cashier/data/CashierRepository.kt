package com.moaz.cashier.data

import androidx.room.withTransaction
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.sync.JsonUtil
import com.moaz.cashier.sync.SyncEngine
import com.moaz.cashier.sync.SyncResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Single access point for all data operations. A completed sale is written
 * inside one Room transaction: the sale row, its items, the stock decrement
 * and the sync-outbox entries either all succeed or all fail together.
 *
 * Offline-first: every mutation also records a sync_queue outbox entry in
 * the same transaction. Nothing here touches the network, so sales are
 * never blocked by connectivity. User account mappings are never synced.
 */
class CashierRepository(private val db: AppDatabase) {

    private val syncEngine = SyncEngine(db)

    // ---- Sync outbox helpers ----
    private suspend fun enqueue(
        entityType: String,
        entityId: Long,
        operation: String,
        payload: String
    ) {
        db.syncQueueDao().insert(
            SyncQueueEntry(
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payload = payload
            )
        )
    }

    private suspend fun enqueueUpsert(entityType: String, entityId: Long, payload: String) =
        enqueue(entityType, entityId, SyncOps.UPSERT, payload)

    private suspend fun enqueueDelete(entityType: String, entityId: Long) =
        enqueue(entityType, entityId, SyncOps.DELETE, JsonUtil.obj(listOf("id" to entityId)))

    val pendingSyncCount: Flow<Int> = db.syncQueueDao().pendingCount()

    /** Firestore sync under the shop owner's account UID (v1.5.0). */
    suspend fun syncNow(ownerUid: String): SyncResult =
        syncEngine.syncNow(ownerUid)

    // ---- Products ----
    val products: Flow<List<Product>> = db.productDao().getAll()
    fun searchProducts(q: String): Flow<List<Product>> = db.productDao().search(q)
    val lowStockProducts: Flow<List<Product>> = db.productDao().getLowStock()

    suspend fun saveProduct(product: Product): Long {
        var id = product.id
        db.withTransaction {
            id = db.productDao().upsert(product)
            enqueueUpsert("products", id, productPayload(product.copy(id = id)))
        }
        return id
    }

    suspend fun deleteProduct(product: Product) {
        db.withTransaction {
            db.productDao().delete(product)
            enqueueDelete("products", product.id)
        }
    }

    // ---- Customers ----
    val customers: Flow<List<Customer>> = db.customerDao().getAll()

    suspend fun saveCustomer(customer: Customer): Long {
        var id = customer.id
        db.withTransaction {
            id = db.customerDao().upsert(customer)
            enqueueUpsert("customers", id, customerPayload(customer.copy(id = id)))
        }
        return id
    }

    suspend fun deleteCustomer(customer: Customer) {
        db.withTransaction {
            db.customerDao().delete(customer)
            enqueueDelete("customers", customer.id)
        }
    }

    suspend fun getCustomer(id: Long): Customer? = db.customerDao().getById(id)

    suspend fun customerDebt(customerId: Long): Long {
        val credit = db.saleDao().creditBalanceForCustomer(customerId)
        val paid = db.paymentDao().totalByCustomer(customerId)
        return SaleCalculator.debtAfterPayment(credit, paid)
    }

    /** Total outstanding customer debt across all customers (minor units). */
    suspend fun totalOutstandingDebt(): Long {
        val credits = db.saleDao().creditBalancesByCustomer()
        val payments = db.paymentDao().totalsByCustomer()
            .associate { it.customerId to it.totalMinor }
        return credits.sumOf { credit ->
            SaleCalculator.debtAfterPayment(
                credit.balanceMinor,
                payments[credit.customerId] ?: 0L
            )
        }
    }

    fun paymentsForCustomer(customerId: Long): Flow<List<Payment>> =
        db.paymentDao().getByCustomer(customerId)

    suspend fun recordPayment(payment: Payment): Long {
        var id = payment.id
        db.withTransaction {
            id = db.paymentDao().upsert(payment)
            enqueueUpsert("payments", id, paymentPayload(payment.copy(id = id)))
        }
        return id
    }

    // ---- Sales ----
    val sales: Flow<List<Sale>> = db.saleDao().getAllDesc()

    /**
     * Completes a sale in minor units: inserts the sale + items, decrements
     * stock and records sync outbox entries, all in one transaction.
     * Returns the new sale id, or -1 on failure.
     */
    suspend fun completeSale(
        lines: List<CartLine>,
        customerId: Long?,
        paymentMethod: String,
        discountMinor: Long,
        paidMinor: Long,
        currencyCode: String,
        soldByName: String
    ): Long {
        val subtotal = SaleCalculator.subtotal(
            lines.map { it.product.priceMinor to it.quantity }
        )
        val total = SaleCalculator.total(subtotal, discountMinor)
        val sale = Sale(
            customerId = customerId,
            paymentMethod = paymentMethod,
            subtotalMinor = subtotal,
            discountMinor = discountMinor.coerceIn(0L, subtotal),
            totalMinor = total,
            paidMinor = paidMinor.coerceIn(0L, total),
            currencyCode = currencyCode,
            soldByName = soldByName,
            createdAt = System.currentTimeMillis()
        )
        var saleId = -1L
        db.withTransaction {
            saleId = db.saleDao().insertSale(sale)
            val storedSale = sale.copy(id = saleId)
            val items = lines.map {
                SaleItem(
                    saleId = saleId,
                    productId = it.product.id,
                    productName = it.product.name,
                    priceMinor = it.product.priceMinor,
                    costMinor = it.product.costMinor,
                    quantity = it.quantity
                )
            }
            db.saleDao().insertItems(items)
            lines.forEach { db.productDao().decrementStock(it.product.id, it.quantity) }
            enqueueUpsert("sales", saleId, salePayload(storedSale))
            // Items get local ids from Room; re-read them for exact payloads.
            db.saleDao().getItemsForSale(saleId).forEach { item ->
                enqueueUpsert("sale_items", item.id, saleItemPayload(item))
            }
            // Stock changed: queue the updated product rows too.
            lines.forEach { line ->
                db.productDao().getById(line.product.id)?.let { updated ->
                    enqueueUpsert("products", updated.id, productPayload(updated))
                }
            }
        }
        return saleId
    }

    suspend fun getSaleWithItems(saleId: Long): Pair<Sale?, List<SaleItem>> {
        return db.saleDao().getById(saleId) to db.saleDao().getItemsForSale(saleId)
    }

    suspend fun voidSale(saleId: Long) {
        db.withTransaction {
            db.saleDao().voidSale(saleId)
            db.saleDao().getById(saleId)?.let { sale ->
                enqueueUpsert("sales", sale.id, salePayload(sale))
            }
        }
    }

    // ---- Expenses ----
    val expenses: Flow<List<Expense>> = db.expenseDao().getAllDesc()

    suspend fun addExpense(expense: Expense): Long {
        var id = expense.id
        db.withTransaction {
            id = db.expenseDao().upsert(expense)
            enqueueUpsert("expenses", id, expensePayload(expense.copy(id = id)))
        }
        return id
    }

    suspend fun deleteExpense(expense: Expense) {
        db.withTransaction {
            db.expenseDao().delete(expense)
            enqueueDelete("expenses", expense.id)
        }
    }

    // ---- Reports (all minor units) ----
    suspend fun totalSalesBetween(from: Long, to: Long): Long =
        db.saleDao().totalSalesBetween(from, to)

    suspend fun totalProfitBetween(from: Long, to: Long): Long =
        db.saleDao().totalProfitBetween(from, to)

    suspend fun totalExpensesBetween(from: Long, to: Long): Long =
        db.expenseDao().totalBetween(from, to)

    suspend fun topSellersBetween(from: Long, to: Long): List<TopSeller> =
        db.saleDao().topSellersBetween(from, to)

    suspend fun salesBetween(from: Long, to: Long): List<Sale> =
        db.saleDao().getBetween(from, to)

    // ---- Currencies ----
    val currencies: Flow<List<CurrencyRate>> = db.currencyDao().getAll()

    /** Seeds the currency table if it is somehow empty (defensive). */
    suspend fun ensureCurrenciesSeeded() {
        if (db.currencyDao().count() == 0) {
            db.currencyDao().insertIgnore(CurrencySeed.ROWS)
        }
    }

    suspend fun saveCurrency(currency: CurrencyRate) {
        db.withTransaction {
            db.currencyDao().upsert(currency)
            enqueueUpsert("currencies", 0L, currencyPayload(currency))
        }
    }

    /**
     * Changes the base currency: rates are recomputed relative to the new
     * base and the choice is saved in settings. Historical amounts keep
     * their stored minor units (they are not converted) — the manager is
     * warned about this in Settings and the README.
     */
    suspend fun setBaseCurrency(newBaseCode: String) {
        val current = db.currencyDao().getAllOnce()
        if (current.none { it.code == newBaseCode }) return
        val rebased = MoneyMath.rebaseRates(current.map { it.toInfo() }, newBaseCode)
        db.withTransaction {
            rebased.forEach { info ->
                val sortOrder = current.first { it.code == info.code }.sortOrder
                val row = CurrencyRate.fromInfo(info, sortOrder)
                db.currencyDao().upsert(row)
                enqueueUpsert("currencies", 0L, currencyPayload(row))
            }
            db.settingDao().upsert(Setting(SettingKeys.BASE_CURRENCY, newBaseCode))
        }
    }

    // ---- Users (never synced: account mappings stay on the device) ----
    val users: Flow<List<User>> = db.userDao().getAll()

    suspend fun userByUid(uid: String): User? = db.userDao().getByUid(uid)

    suspend fun managerCount(): Int = db.userDao().countByRole(Roles.MANAGER)

    suspend fun createUser(user: User) = db.userDao().insert(user)

    suspend fun updateUser(user: User) = db.userDao().update(user)

    suspend fun deleteUser(user: User) = db.userDao().delete(user)

    // ---- Settings ----
    fun settingsFlow(): Flow<Map<String, String>> =
        db.settingDao().getAll().map { list -> list.associate { it.key to it.value } }

    suspend fun getSetting(key: String, default: String): String =
        db.settingDao().get(key) ?: default

    suspend fun saveSetting(key: String, value: String) =
        db.settingDao().upsert(Setting(key, value))

    // ---- Demo data / wipe ----
    suspend fun loadDemoData() {
        // Demo rows are intentionally NOT queued for sync.
        db.withTransaction {
            DemoData.customers.forEach { db.customerDao().upsert(it) }
            DemoData.expenses.forEach { db.expenseDao().insert(it) }
            DemoData.demoSales(db) // also inserts all demo products
        }
    }

    /**
     * Removes ONLY the known demo dataset (v1.5.0): demo products matched
     * by exact name + barcode, demo customers by exact name + phone, demo
     * expenses by exact title + amount, and sales whose every item is a
     * demo product (with their items). Real shop data is untouched — a
     * real product that merely shares a demo name but has a different
     * barcode is kept. Returns how many demo rows were removed in total.
     */
    suspend fun removeDemoData(): Int {
        var removed = 0
        db.withTransaction {
            val sql = db.openHelper.writableDatabase
            fun execCount(statement: String, args: Array<Any?>): Int {
                sql.execSQL(statement, args)
                sql.query("SELECT changes()").use { cursor ->
                    return if (cursor.moveToFirst()) cursor.getInt(0) else 0
                }
            }
            // Demo product ids (exact name + barcode pairs from DemoData).
            val demoProductIds = mutableListOf<Long>()
            for (p in DemoData.products) {
                sql.query(
                    "SELECT id FROM products WHERE name = ? AND barcode = ?",
                    arrayOf<Any?>(p.name, p.barcode)
                ).use { cursor ->
                    while (cursor.moveToNext()) demoProductIds.add(cursor.getLong(0))
                }
            }
            if (demoProductIds.isNotEmpty()) {
                val placeholders = demoProductIds.joinToString(",") { "?" }
                val idArgs = demoProductIds.map { it as Any? }.toTypedArray()
                // Sales made only of demo items are demo sales.
                val demoSaleIds = mutableListOf<Long>()
                sql.query(
                    "SELECT saleId FROM sale_items GROUP BY saleId " +
                        "HAVING SUM(CASE WHEN productId IN ($placeholders) " +
                        "THEN 0 ELSE 1 END) = 0",
                    idArgs
                ).use { cursor ->
                    while (cursor.moveToNext()) demoSaleIds.add(cursor.getLong(0))
                }
                if (demoSaleIds.isNotEmpty()) {
                    val salePlaceholders = demoSaleIds.joinToString(",") { "?" }
                    val saleArgs = demoSaleIds.map { it as Any? }.toTypedArray()
                    removed += execCount(
                        "DELETE FROM sale_items WHERE saleId IN ($salePlaceholders)",
                        saleArgs
                    )
                    removed += execCount(
                        "DELETE FROM sales WHERE id IN ($salePlaceholders)",
                        saleArgs
                    )
                }
                // Any remaining demo items inside mixed sales.
                removed += execCount(
                    "DELETE FROM sale_items WHERE productId IN ($placeholders)",
                    idArgs
                )
                removed += execCount(
                    "DELETE FROM products WHERE id IN ($placeholders)",
                    idArgs
                )
            }
            for (c in DemoData.customers) {
                removed += execCount(
                    "DELETE FROM customers WHERE name = ? AND phone = ? " +
                        "AND id NOT IN (SELECT customerId FROM sales " +
                        "WHERE customerId IS NOT NULL) " +
                        "AND id NOT IN (SELECT customerId FROM payments)",
                    arrayOf(c.name, c.phone)
                )
            }
            for (e in DemoData.expenses) {
                removed += execCount(
                    "DELETE FROM expenses WHERE title = ? AND category = ? " +
                        "AND amountMinor = ?",
                    arrayOf(e.title, e.category, e.amountMinor)
                )
            }
            // Demo rows were never queued for sync; drop any stale queue
            // entries that referenced the removed demo products/sales.
            sql.execSQL(
                "DELETE FROM sync_queue WHERE entityType IN " +
                    "('products','sales','sale_items','customers','expenses') " +
                    "AND syncedAt IS NULL AND entityId NOT IN " +
                    "(SELECT id FROM products UNION SELECT id FROM sales " +
                    "UNION SELECT id FROM sale_items UNION SELECT id FROM customers " +
                    "UNION SELECT id FROM expenses)"
            )
        }
        return removed
    }

    suspend fun clearAllData() {
        db.withTransaction {
            // Delete via raw queries through the database helper.
            val sql = db.openHelper.writableDatabase
            sql.execSQL("DELETE FROM sale_items")
            sql.execSQL("DELETE FROM sales")
            sql.execSQL("DELETE FROM payments")
            sql.execSQL("DELETE FROM expenses")
            sql.execSQL("DELETE FROM customers")
            sql.execSQL("DELETE FROM products")
            sql.execSQL("DELETE FROM sync_queue")
            // Settings, currencies and user account mappings are kept.
        }
    }

    // ---- Sync payloads (JSON, minor units) ----
    private fun productPayload(p: Product): String = JsonUtil.obj(
        listOf(
            "id" to p.id, "name" to p.name, "barcode" to p.barcode,
            "category" to p.category, "costMinor" to p.costMinor,
            "priceMinor" to p.priceMinor, "stock" to p.stock,
            "lowStockThreshold" to p.lowStockThreshold
        )
    )

    private fun customerPayload(c: Customer): String = JsonUtil.obj(
        listOf(
            "id" to c.id, "name" to c.name, "phone" to c.phone, "note" to c.note
        )
    )

    private fun salePayload(s: Sale): String = JsonUtil.obj(
        listOf(
            "id" to s.id, "customerId" to s.customerId,
            "paymentMethod" to s.paymentMethod,
            "subtotalMinor" to s.subtotalMinor, "discountMinor" to s.discountMinor,
            "totalMinor" to s.totalMinor, "paidMinor" to s.paidMinor,
            "currencyCode" to s.currencyCode, "soldByName" to s.soldByName,
            "voided" to s.voided, "createdAt" to s.createdAt
        )
    )

    private fun saleItemPayload(i: SaleItem): String = JsonUtil.obj(
        listOf(
            "id" to i.id, "saleId" to i.saleId, "productId" to i.productId,
            "productName" to i.productName, "priceMinor" to i.priceMinor,
            "costMinor" to i.costMinor, "quantity" to i.quantity
        )
    )

    private fun expensePayload(e: Expense): String = JsonUtil.obj(
        listOf(
            "id" to e.id, "title" to e.title, "category" to e.category,
            "amountMinor" to e.amountMinor, "note" to e.note,
            "createdAt" to e.createdAt
        )
    )

    private fun paymentPayload(p: Payment): String = JsonUtil.obj(
        listOf(
            "id" to p.id, "customerId" to p.customerId,
            "amountMinor" to p.amountMinor, "note" to p.note,
            "createdAt" to p.createdAt
        )
    )

    private fun currencyPayload(c: CurrencyRate): String = JsonUtil.obj(
        listOf(
            "code" to c.code, "nameAr" to c.nameAr, "symbol" to c.symbol,
            "digits" to c.digits, "rateMicros" to c.rateMicros,
            "isBase" to c.isBase, "sortOrder" to c.sortOrder
        )
    )
}
