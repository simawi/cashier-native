package com.moaz.cashier.data

import androidx.room.withTransaction
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.sync.JsonUtil
import com.moaz.cashier.sync.SyncEngine
import com.moaz.cashier.sync.SyncResult
import com.moaz.cashier.util.ImportReport
import com.moaz.cashier.util.ImportedProduct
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
        val debtReturns = db.saleReturnDao().getAllOnce()
            .filter { it.customerId == customerId && it.refundMethod == "debt" }
            .sumOf { it.totalMinor }
        return SaleCalculator.debtAfterPayment(credit, paid + debtReturns)
    }

    /** Total outstanding customer debt across all customers (minor units). */
    suspend fun totalOutstandingDebt(): Long {
        val credits = db.saleDao().creditBalancesByCustomer()
        val payments = db.paymentDao().totalsByCustomer()
            .associate { it.customerId to it.totalMinor }
        val debtReturns = db.saleReturnDao().getAllOnce()
            .filter { it.refundMethod == "debt" && it.customerId != null }
            .groupBy { it.customerId!! }
            .mapValues { entry -> entry.value.sumOf { it.totalMinor } }
        return credits.sumOf { credit ->
            SaleCalculator.debtAfterPayment(
                credit.balanceMinor,
                (payments[credit.customerId] ?: 0L) +
                    (debtReturns[credit.customerId] ?: 0L)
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
     *
     * v1.9.0: line prices come from [CartLine.unitPriceMinor] (variant /
     * add-ons / weighed amount included). [discountMinor] is the manual
     * discount only; [promoDiscountMinor] is added on top of it and both
     * are stored on the sale (discountMinor = manual + promo). Stock:
     * variant lines decrement variant stock, normal lines decrement
     * product stock, weighed lines (weightGrams > 0) decrement nothing —
     * product stock counts units, not grams, so subtracting 1 would
     * corrupt it. A non-blank [promoCode] increments the code's
     * usedCount inside the same transaction.
     */
    suspend fun completeSale(
        lines: List<CartLine>,
        customerId: Long?,
        paymentMethod: String,
        discountMinor: Long,
        paidMinor: Long,
        currencyCode: String,
        soldByName: String,
        cashPaidMinor: Long = -1L,
        transferPaidMinor: Long = 0L,
        creditMinor: Long = -1L,
        shiftId: Long? = null,
        promoCode: String = "",
        promoDiscountMinor: Long = 0L
    ): Long {
        val subtotal = SaleCalculator.subtotal(
            lines.map { it.unitPriceMinor to it.quantity }
        )
        val effectivePromoDiscount = promoDiscountMinor.coerceAtLeast(0L)
        val effectiveDiscount = discountMinor.coerceAtLeast(0L) +
            effectivePromoDiscount
        val total = SaleCalculator.total(subtotal, effectiveDiscount)
        // Split payment (v1.6.0): cash + transfer + credit must cover the
        // total. Legacy single-method calls derive the split from
        // paymentMethod + paidMinor so old behaviour is unchanged.
        val cash = when {
            cashPaidMinor >= 0 -> cashPaidMinor
            paymentMethod == "transfer" -> 0L
            else -> paidMinor.coerceIn(0L, total)
        }.coerceIn(0L, total)
        val transfer = when {
            cashPaidMinor >= 0 -> transferPaidMinor
            paymentMethod == "transfer" -> paidMinor.coerceIn(0L, total)
            else -> 0L
        }.coerceIn(0L, total - cash)
        val credit = if (creditMinor >= 0) {
            creditMinor.coerceIn(0L, total - cash - transfer)
        } else {
            (total - cash - transfer).coerceAtLeast(0L)
        }
        val sale = Sale(
            customerId = customerId,
            paymentMethod = paymentMethod,
            subtotalMinor = subtotal,
            discountMinor = effectiveDiscount.coerceIn(0L, subtotal),
            promoCode = promoCode.trim(),
            promoDiscountMinor = effectivePromoDiscount
                .coerceIn(0L, subtotal),
            totalMinor = total,
            paidMinor = (cash + transfer).coerceIn(0L, total),
            cashPaidMinor = cash,
            transferPaidMinor = transfer,
            creditMinor = credit,
            shiftId = shiftId,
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
                    priceMinor = it.unitPriceMinor,
                    // Weighed line: cost scales with grams (cost is per kg).
                    costMinor = if (it.weightGrams > 0) {
                        (it.product.costMinor * it.weightGrams + 500) / 1000
                    } else {
                        it.variant?.costMinor ?: it.product.costMinor
                    },
                    quantity = it.quantity,
                    variantId = it.variant?.id,
                    variantName = it.variant?.name ?: "",
                    addonsText = it.addons.joinToString(", ") { addon ->
                        addon.name
                    },
                    weightGrams = it.weightGrams
                )
            }
            db.saleDao().insertItems(items)
            lines.forEach { line ->
                val variant = line.variant
                when {
                    variant != null -> db.variantDao()
                        .decrementStock(variant.id, line.quantity)
                    // Weighed goods: stock counts units, not grams.
                    line.weightGrams > 0 -> Unit
                    else -> db.productDao()
                        .decrementStock(line.product.id, line.quantity)
                }
            }
            if (promoCode.isNotBlank()) {
                db.promoDao().incrementUsed(promoCode.trim())
            }
            enqueueUpsert("sales", saleId, salePayload(storedSale))
            // Items get local ids from Room; re-read them for exact payloads.
            db.saleDao().getItemsForSale(saleId).forEach { item ->
                enqueueUpsert("sale_items", item.id, saleItemPayload(item))
            }
            // Stock changed: queue the updated product rows too. Variant
            // and weighed lines do not change product stock, so their
            // product rows are unchanged (variants are not synced yet).
            lines.filter { it.variant == null && it.weightGrams == 0 }
                .forEach { line ->
                    db.productDao().getById(line.product.id)?.let { updated ->
                        enqueueUpsert(
                            "products", updated.id, productPayload(updated)
                        )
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
        db.saleDao().totalProfitBetween(from, to) -
            db.saleReturnDao().returnedProfitBetween(from, to)

    suspend fun totalReturnsBetween(from: Long, to: Long): Long =
        db.saleReturnDao().totalBetween(from, to)

    suspend fun employeeStatsBetween(from: Long, to: Long): List<EmployeeStats> =
        db.saleDao().salesByEmployeeBetween(from, to).map { row ->
            row.copy(
                profitMinor = db.saleDao()
                    .profitByEmployeeBetween(from, to, row.soldByName)
            )
        }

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
            sql.execSQL("DELETE FROM sale_return_items")
            sql.execSQL("DELETE FROM sale_returns")
            sql.execSQL("DELETE FROM cash_movements")
            sql.execSQL("DELETE FROM shifts")
            sql.execSQL("DELETE FROM held_cart_items")
            sql.execSQL("DELETE FROM held_carts")
            sql.execSQL("DELETE FROM purchase_items")
            sql.execSQL("DELETE FROM purchases")
            sql.execSQL("DELETE FROM supplier_payments")
            sql.execSQL("DELETE FROM suppliers")
            sql.execSQL("DELETE FROM promo_codes")
            sql.execSQL("DELETE FROM product_addons")
            sql.execSQL("DELETE FROM product_variants")
            sql.execSQL("DELETE FROM sync_queue")
            // Settings, currencies and user account mappings are kept.
        }
    }


    // ---- Returns / exchange (v1.6.0) ----
    val returns: Flow<List<SaleReturn>> = db.saleReturnDao().getAllDesc()

    suspend fun returnsForSale(saleId: Long): List<SaleReturn> =
        db.saleReturnDao().getBySale(saleId)

    suspend fun returnItems(returnId: Long): List<SaleReturnItem> =
        db.saleReturnDao().getItems(returnId)

    /** Quantity of one sale item that can still be returned. */
    suspend fun returnableQty(item: SaleItem): Int =
        (item.quantity - db.saleReturnDao().returnedQtyForItem(item.id))
            .coerceAtLeast(0)

    /**
     * Records a return against [sale]: validates quantities against what
     * was sold minus what was already returned, restocks items flagged
     * restocked, and queues sync entries. [lines] = (saleItem, qty, restock).
     * Returns the new return id, or -1 when nothing valid was selected.
     * Refund "debt" only reduces the customer's balance (no cash moves);
     * "cash" is money handed back from the drawer.
     */
    suspend fun createReturn(
        sale: Sale,
        lines: List<Triple<SaleItem, Int, Boolean>>,
        refundMethod: String,
        reason: String,
        createdByName: String,
        shiftId: Long?
    ): Long {
        val valid = mutableListOf<Triple<SaleItem, Int, Boolean>>()
        for ((item, qty, restock) in lines) {
            val allowed = returnableQty(item)
            val take = qty.coerceIn(0, allowed)
            if (take > 0) valid.add(Triple(item, take, restock))
        }
        if (valid.isEmpty()) return -1L
        // A return can never refund more than the sale total.
        val total = valid.sumOf { (item, qty, _) ->
            SaleCalculator.lineTotal(item.priceMinor, qty)
        }.coerceAtMost(sale.totalMinor)
        var returnId = -1L
        db.withTransaction {
            returnId = db.saleReturnDao().insert(
                SaleReturn(
                    saleId = sale.id,
                    customerId = sale.customerId,
                    totalMinor = total,
                    refundMethod = refundMethod,
                    reason = reason.trim(),
                    createdByName = createdByName,
                    shiftId = shiftId
                )
            )
            val items = valid.map { (item, qty, restock) ->
                SaleReturnItem(
                    returnId = returnId,
                    saleItemId = item.id,
                    productId = item.productId,
                    productName = item.productName,
                    priceMinor = item.priceMinor,
                    costMinor = item.costMinor,
                    quantity = qty,
                    restocked = restock
                )
            }
            db.saleReturnDao().insertItems(items)
            valid.forEach { (item, qty, restock) ->
                if (restock && item.productId > 0) {
                    db.productDao().incrementStock(item.productId, qty)
                    db.productDao().getById(item.productId)?.let { updated ->
                        enqueueUpsert("products", updated.id, productPayload(updated))
                    }
                }
            }
            db.saleReturnDao().getBySale(sale.id)
                .firstOrNull { it.id == returnId }?.let { stored ->
                    enqueueUpsert("sale_returns", stored.id, returnPayload(stored))
                }
            db.saleReturnDao().getItems(returnId).forEach { item ->
                enqueueUpsert("sale_return_items", item.id, returnItemPayload(item))
            }
        }
        return returnId
    }

    // ---- Shifts & drawer (v1.6.0) ----
    fun openShift(uid: String): Flow<Shift?> = db.shiftDao().openShiftForUser(uid)
    val recentShifts: Flow<List<Shift>> = db.shiftDao().recentShifts()
    fun cashMovements(shiftId: Long): Flow<List<CashMovement>> =
        db.cashMovementDao().getByShift(shiftId)

    suspend fun openShift(user: User, openingCashMinor: Long): Long {
        db.shiftDao().openShiftForUserOnce(user.uid)?.let { return it.id }
        return db.shiftDao().insert(
            Shift(
                userUid = user.uid,
                userName = user.name,
                openingCashMinor = openingCashMinor.coerceAtLeast(0L)
            )
        )
    }

    suspend fun addCashMovement(movement: CashMovement): Long =
        db.cashMovementDao().insert(movement)

    /** Drawer math for one shift, all minor units. */
    data class ShiftSummary(
        val shift: Shift,
        val cashSalesMinor: Long,
        val transferSalesMinor: Long,
        val creditSalesMinor: Long,
        val salesCount: Int,
        val cashReturnsMinor: Long,
        val debtCollectedCashMinor: Long,
        val debtCollectedTransferMinor: Long,
        val expensesMinor: Long,
        val cashInMinor: Long,
        val cashOutMinor: Long,
        val expectedCashMinor: Long
    )

    suspend fun shiftSummary(shift: Shift): ShiftSummary {
        val from = shift.openedAt
        val to = shift.closedAt ?: System.currentTimeMillis()
        val sales = db.saleDao().getBetween(from, to)
            .filter { it.shiftId == shift.id || it.soldByName == shift.userName }
        val cashReturns = db.saleReturnDao()
            .totalBetweenByMethod(from, to, "cash")
        val debtCash = db.paymentDao().totalBetweenByMethod(from, to, "cash")
        val debtTransfer = db.paymentDao().totalBetweenByMethod(from, to, "transfer")
        val expenses = db.expenseDao().totalBetween(from, to)
        val cashIn = db.cashMovementDao().totalByShiftAndType(shift.id, "in")
        val cashOut = db.cashMovementDao().totalByShiftAndType(shift.id, "out")
        val cashSales = sales.sumOf { it.cashPaidMinor }
        val expected = shift.openingCashMinor + cashSales + debtCash +
            cashIn - cashReturns - expenses - cashOut
        return ShiftSummary(
            shift = shift,
            cashSalesMinor = cashSales,
            transferSalesMinor = sales.sumOf { it.transferPaidMinor },
            creditSalesMinor = sales.sumOf { it.creditMinor },
            salesCount = sales.size,
            cashReturnsMinor = cashReturns,
            debtCollectedCashMinor = debtCash,
            debtCollectedTransferMinor = debtTransfer,
            expensesMinor = expenses,
            cashInMinor = cashIn,
            cashOutMinor = cashOut,
            expectedCashMinor = expected
        )
    }

    /** Closes the shift with the counted cash; returns the Z summary. */
    suspend fun closeShift(
        shift: Shift,
        countedCashMinor: Long,
        note: String
    ): ShiftSummary {
        val closed = shift.copy(
            closedAt = System.currentTimeMillis(),
            countedCashMinor = countedCashMinor.coerceAtLeast(0L),
            note = note.trim()
        )
        val summary = shiftSummary(closed)
        val finalShift = closed.copy(
            expectedCashMinor = summary.expectedCashMinor,
            differenceMinor = closed.countedCashMinor!! - summary.expectedCashMinor
        )
        db.shiftDao().update(finalShift)
        return summary.copy(shift = finalShift)
    }

    // ---- Held carts (v1.6.0) ----
    val heldCarts: Flow<List<HeldCart>> = db.heldCartDao().getAllDesc()

    suspend fun holdCart(
        label: String,
        lines: List<CartLine>,
        customerId: Long?,
        discountMinor: Long,
        createdByName: String
    ): Long {
        if (lines.isEmpty()) return -1L
        var id = -1L
        db.withTransaction {
            id = db.heldCartDao().insert(
                HeldCart(
                    label = label.trim(),
                    customerId = customerId,
                    discountMinor = discountMinor.coerceAtLeast(0L),
                    createdByName = createdByName
                )
            )
            db.heldCartDao().insertItems(
                lines.map {
                    HeldCartItem(
                        heldCartId = id,
                        productId = it.product.id,
                        quantity = it.quantity
                    )
                }
            )
        }
        return id
    }

    /** Loads a held cart back into cart lines (fresh product rows/prices). */
    suspend fun heldCartLines(heldCartId: Long): List<CartLine> =
        db.heldCartDao().getItems(heldCartId).mapNotNull { item ->
            db.productDao().getById(item.productId)?.let { product ->
                CartLine(product, item.quantity.coerceIn(1, maxOf(product.stock, 1)))
            }
        }

    suspend fun deleteHeldCart(id: Long) {
        db.withTransaction {
            db.heldCartDao().deleteItems(id)
            db.heldCartDao().delete(id)
        }
    }

    // ---- Audit log (v1.6.0) ----
    val auditLog: Flow<List<AuditLogEntry>> = db.auditLogDao().recent()

    suspend fun audit(userName: String, action: String, details: String) {
        db.auditLogDao().insert(
            AuditLogEntry(userName = userName, action = action, details = details)
        )
    }

    suspend fun productByBarcode(barcode: String): Product? =
        db.productDao().getByBarcode(barcode.trim())

    // ---- Variants / add-ons / promos / suppliers (v1.9.0) ----
    // Note: these tables are not queued for cloud sync yet and are not
    // part of the backup file format; they live on this device only
    // until sync/backup are extended. Sales, products and sale items
    // (including variant/weight snapshots) keep syncing as before.

    fun observeVariants(): Flow<List<ProductVariant>> =
        db.variantDao().getAll()

    fun observeAddons(): Flow<List<ProductAddon>> = db.addonDao().getAll()

    fun observePromos(): Flow<List<PromoCode>> = db.promoDao().getAll()

    fun observeSuppliers(): Flow<List<Supplier>> = db.supplierDao().getAll()

    fun observePurchases(): Flow<List<Purchase>> =
        db.purchaseDao().getAllDesc()

    fun variantsForProduct(productId: Long): Flow<List<ProductVariant>> =
        db.variantDao().getByProduct(productId)

    fun addonsForProduct(productId: Long): Flow<List<ProductAddon>> =
        db.addonDao().getByProduct(productId)

    fun purchasesForSupplier(supplierId: Long): Flow<List<Purchase>> =
        db.purchaseDao().getBySupplier(supplierId)

    fun supplierPayments(supplierId: Long): Flow<List<SupplierPayment>> =
        db.purchaseDao().paymentsBySupplier(supplierId)

    suspend fun saveVariant(v: ProductVariant): Long =
        db.variantDao().upsert(v)

    suspend fun deleteVariant(v: ProductVariant) =
        db.variantDao().delete(v)

    suspend fun saveAddon(a: ProductAddon): Long = db.addonDao().upsert(a)

    suspend fun deleteAddon(a: ProductAddon) = db.addonDao().delete(a)

    suspend fun savePromo(p: PromoCode): Long =
        db.promoDao().upsert(p.copy(code = p.code.trim()))

    suspend fun deletePromo(p: PromoCode) = db.promoDao().delete(p)

    /** Case-insensitive lookup; validation (active/expiry/limit) is UI-side. */
    suspend fun promoByCode(code: String): PromoCode? =
        db.promoDao().getByCode(code.trim())

    suspend fun saveSupplier(s: Supplier): Long =
        db.supplierDao().upsert(s)

    suspend fun deleteSupplier(s: Supplier) = db.supplierDao().delete(s)

    /**
     * Amount still owed to the supplier, minor units:
     * purchases total - paid at receiving - later payments.
     * Negative means the supplier was overpaid.
     */
    suspend fun supplierBalance(supplierId: Long): Long =
        db.purchaseDao().totalPurchases(supplierId) -
            db.purchaseDao().totalPaidOnPurchases(supplierId) -
            db.purchaseDao().totalPayments(supplierId)

    suspend fun recordSupplierPayment(p: SupplierPayment): Long =
        db.purchaseDao().insertPayment(
            p.copy(amountMinor = p.amountMinor.coerceAtLeast(0L))
        )

    suspend fun purchaseItems(purchaseId: Long): List<PurchaseItem> =
        db.purchaseDao().getItems(purchaseId)

    suspend fun variantByBarcode(barcode: String): ProductVariant? =
        db.variantDao().getByBarcode(barcode.trim())

    suspend fun productByScaleCode(scaleCode: String): Product? =
        db.productDao().getByScaleCode(scaleCode.trim())

    /**
     * Receives stock from a supplier in one transaction: inserts the
     * purchase + items, increases product stock and sets each product's
     * cost to the latest received cost. [lines] carry productId,
     * costMinor (unit) and quantity; purchaseId/productName are filled
     * in here. Lines with quantity <= 0 or unknown product are ignored.
     * Returns the purchase id, or -1 when no valid line was given.
     */
    suspend fun receivePurchase(
        supplierId: Long,
        lines: List<PurchaseItem>,
        paidMinor: Long,
        note: String,
        createdByName: String
    ): Long {
        val valid = mutableListOf<Pair<Product, PurchaseItem>>()
        for (line in lines) {
            if (line.quantity <= 0) continue
            val product = db.productDao().getById(line.productId) ?: continue
            valid.add(product to line)
        }
        if (valid.isEmpty()) return -1L
        val total = valid.sumOf { (_, line) ->
            line.costMinor.coerceAtLeast(0L) * line.quantity.toLong()
        }
        var purchaseId = -1L
        db.withTransaction {
            purchaseId = db.purchaseDao().insertPurchase(
                Purchase(
                    supplierId = supplierId,
                    totalMinor = total,
                    paidMinor = paidMinor.coerceIn(0L, total),
                    note = note.trim(),
                    createdByName = createdByName
                )
            )
            db.purchaseDao().insertItems(
                valid.map { (product, line) ->
                    PurchaseItem(
                        purchaseId = purchaseId,
                        productId = product.id,
                        productName = product.name,
                        costMinor = line.costMinor.coerceAtLeast(0L),
                        quantity = line.quantity
                    )
                }
            )
            valid.forEach { (product, line) ->
                db.productDao().incrementStock(product.id, line.quantity)
                db.productDao().updateCost(
                    product.id, line.costMinor.coerceAtLeast(0L)
                )
                db.productDao().getById(product.id)?.let { updated ->
                    enqueueUpsert("products", updated.id, productPayload(updated))
                }
            }
        }
        return purchaseId
    }

    /**
     * Imports products (CSV/XLSX rows parsed by util/ProductImporter).
     * A row whose barcode matches an existing product updates it (name,
     * price, cost, stock set to the file quantity, category when given;
     * low-stock threshold and weighed settings are kept). Other rows are
     * inserted. Invalid rows are skipped with a reason in the report.
     */
    suspend fun importProducts(rows: List<ImportedProduct>): ImportReport {
        var added = 0
        var updated = 0
        var skipped = 0
        val messages = mutableListOf<String>()
        fun note(message: String) {
            if (messages.size < 50) messages.add(message)
        }
        db.withTransaction {
            rows.forEachIndexed { index, row ->
                val rowNo = index + 1
                when {
                    row.name.isBlank() -> {
                        skipped++
                        note("Row $rowNo: empty name")
                    }
                    row.priceMinor < 0 || row.costMinor < 0 -> {
                        skipped++
                        note("Row $rowNo (${row.name}): negative price/cost")
                    }
                    row.quantity < 0 -> {
                        skipped++
                        note("Row $rowNo (${row.name}): negative quantity")
                    }
                    else -> {
                        val barcode = row.barcode.trim()
                        val existing = if (barcode.isNotEmpty()) {
                            db.productDao().getByBarcode(barcode)
                        } else {
                            null
                        }
                        if (existing != null) {
                            val merged = existing.copy(
                                name = row.name.trim(),
                                category = row.category.trim()
                                    .ifEmpty { existing.category },
                                costMinor = row.costMinor,
                                priceMinor = row.priceMinor,
                                stock = row.quantity
                            )
                            db.productDao().upsert(merged)
                            enqueueUpsert(
                                "products", merged.id, productPayload(merged)
                            )
                            updated++
                        } else {
                            val product = Product(
                                name = row.name.trim(),
                                barcode = barcode,
                                category = row.category.trim(),
                                costMinor = row.costMinor,
                                priceMinor = row.priceMinor,
                                stock = row.quantity
                            )
                            val id = db.productDao().upsert(product)
                            enqueueUpsert(
                                "products", id,
                                productPayload(product.copy(id = id))
                            )
                            added++
                        }
                    }
                }
            }
        }
        if (messages.size == 50 && skipped > 50) {
            messages.add("... and more skipped rows")
        }
        return ImportReport(added, updated, skipped, messages)
    }

    // ---- Backup / export raw access (v1.6.0) ----
    suspend fun allProductsOnce() = db.productDao().getAllOnce()
    suspend fun allCustomersOnce() = db.customerDao().getAllOnce()
    suspend fun allSalesOnce() = db.saleDao().getAllOnce()
    suspend fun allSaleItemsOnce() = db.saleDao().getAllItemsOnce()
    suspend fun allExpensesOnce() = db.expenseDao().getAllOnce()
    suspend fun allPaymentsOnce() = db.paymentDao().getAllOnce()
    suspend fun allReturnsOnce() = db.saleReturnDao().getAllOnce()
    suspend fun allReturnItemsOnce() = db.saleReturnDao().getAllItemsOnce()
    suspend fun allShiftsOnce() = db.shiftDao().getAllOnce()
    suspend fun allCashMovementsOnce() = db.cashMovementDao().getAllOnce()
    suspend fun allAuditOnce() = db.auditLogDao().getAllOnce()
    suspend fun allCurrenciesOnce() = db.currencyDao().getAllOnce()
    suspend fun allSettingsOnce() = db.settingDao().getAllOnce()

    /** Replaces shop data from a backup inside one transaction. */
    suspend fun restoreBackup(data: BackupData) {
        db.withTransaction {
            val sql = db.openHelper.writableDatabase
            listOf(
                "sale_return_items", "sale_returns", "cash_movements",
                "shifts", "held_cart_items", "held_carts", "sale_items",
                "sales", "payments", "expenses", "customers", "products",
                "sync_queue"
            ).forEach { sql.execSQL("DELETE FROM $it") }
            data.products.forEach { db.productDao().upsert(it) }
            data.customers.forEach { db.customerDao().upsert(it) }
            data.sales.forEach { db.saleDao().upsertSale(it) }
            if (data.saleItems.isNotEmpty()) db.saleDao().upsertItems(data.saleItems)
            data.expenses.forEach { db.expenseDao().upsert(it) }
            data.payments.forEach { db.paymentDao().upsert(it) }
            data.returns.forEach { db.saleReturnDao().upsert(it) }
            if (data.returnItems.isNotEmpty()) {
                db.saleReturnDao().upsertItems(data.returnItems)
            }
            data.shifts.forEach { db.shiftDao().upsert(it) }
            data.cashMovements.forEach { db.cashMovementDao().upsert(it) }
            data.currencies.forEach { db.currencyDao().upsert(it) }
            data.settings.forEach { (key, value) ->
                db.settingDao().upsert(Setting(key, value))
            }
            // Queue everything for sync so the cloud copy matches the restore.
            data.products.forEach {
                enqueueUpsert("products", it.id, productPayload(it))
            }
            data.customers.forEach {
                enqueueUpsert("customers", it.id, customerPayload(it))
            }
            data.sales.forEach { enqueueUpsert("sales", it.id, salePayload(it)) }
            data.saleItems.forEach {
                enqueueUpsert("sale_items", it.id, saleItemPayload(it))
            }
            data.expenses.forEach {
                enqueueUpsert("expenses", it.id, expensePayload(it))
            }
            data.payments.forEach {
                enqueueUpsert("payments", it.id, paymentPayload(it))
            }
            data.returns.forEach {
                enqueueUpsert("sale_returns", it.id, returnPayload(it))
            }
            data.returnItems.forEach {
                enqueueUpsert("sale_return_items", it.id, returnItemPayload(it))
            }
        }
    }

    private fun returnPayload(r: SaleReturn): String = JsonUtil.obj(
        listOf(
            "id" to r.id, "saleId" to r.saleId, "customerId" to r.customerId,
            "totalMinor" to r.totalMinor, "refundMethod" to r.refundMethod,
            "reason" to r.reason, "createdByName" to r.createdByName,
            "shiftId" to r.shiftId, "createdAt" to r.createdAt
        )
    )

    private fun returnItemPayload(i: SaleReturnItem): String = JsonUtil.obj(
        listOf(
            "id" to i.id, "returnId" to i.returnId, "saleItemId" to i.saleItemId,
            "productId" to i.productId, "productName" to i.productName,
            "priceMinor" to i.priceMinor, "costMinor" to i.costMinor,
            "quantity" to i.quantity, "restocked" to i.restocked
        )
    )

    // ---- Sync payloads (JSON, minor units) ----
    private fun productPayload(p: Product): String = JsonUtil.obj(
        listOf(
            "id" to p.id, "name" to p.name, "barcode" to p.barcode,
            "category" to p.category, "costMinor" to p.costMinor,
            "priceMinor" to p.priceMinor, "stock" to p.stock,
            "lowStockThreshold" to p.lowStockThreshold,
            "soldByWeight" to p.soldByWeight, "scaleCode" to p.scaleCode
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
            "cashPaidMinor" to s.cashPaidMinor,
            "transferPaidMinor" to s.transferPaidMinor,
            "creditMinor" to s.creditMinor, "shiftId" to s.shiftId,
            "promoCode" to s.promoCode,
            "promoDiscountMinor" to s.promoDiscountMinor,
            "currencyCode" to s.currencyCode, "soldByName" to s.soldByName,
            "voided" to s.voided, "createdAt" to s.createdAt
        )
    )

    private fun saleItemPayload(i: SaleItem): String = JsonUtil.obj(
        listOf(
            "id" to i.id, "saleId" to i.saleId, "productId" to i.productId,
            "productName" to i.productName, "priceMinor" to i.priceMinor,
            "costMinor" to i.costMinor, "quantity" to i.quantity,
            "variantId" to i.variantId, "variantName" to i.variantName,
            "addonsText" to i.addonsText, "weightGrams" to i.weightGrams
        )
    )

    private fun expensePayload(e: Expense): String = JsonUtil.obj(
        listOf(
            "id" to e.id, "title" to e.title, "category" to e.category,
            "amountMinor" to e.amountMinor, "note" to e.note,
            "createdByName" to e.createdByName,
            "createdAt" to e.createdAt
        )
    )

    private fun paymentPayload(p: Payment): String = JsonUtil.obj(
        listOf(
            "id" to p.id, "customerId" to p.customerId,
            "amountMinor" to p.amountMinor, "note" to p.note,
            "method" to p.method, "recordedByName" to p.recordedByName,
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


/** Full shop-data snapshot for backup export/restore (v1.6.0). */
data class BackupData(
    val products: List<Product>,
    val customers: List<Customer>,
    val sales: List<Sale>,
    val saleItems: List<SaleItem>,
    val expenses: List<Expense>,
    val payments: List<Payment>,
    val returns: List<SaleReturn>,
    val returnItems: List<SaleReturnItem>,
    val shifts: List<Shift>,
    val cashMovements: List<CashMovement>,
    val currencies: List<CurrencyRate>,
    val settings: Map<String, String>
)
