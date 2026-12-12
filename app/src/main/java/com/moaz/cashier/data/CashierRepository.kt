package com.moaz.cashier.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Single access point for all data operations. A completed sale is written
 * inside one Room transaction: the sale row, its items, and the stock
 * decrement either all succeed or all fail together.
 */
class CashierRepository(private val db: AppDatabase) {

    // ---- Products ----
    val products: Flow<List<Product>> = db.productDao().getAll()
    fun searchProducts(q: String): Flow<List<Product>> = db.productDao().search(q)
    val lowStockProducts: Flow<List<Product>> = db.productDao().getLowStock()

    suspend fun saveProduct(product: Product): Long = db.productDao().upsert(product)
    suspend fun deleteProduct(product: Product) = db.productDao().delete(product)

    // ---- Customers ----
    val customers: Flow<List<Customer>> = db.customerDao().getAll()

    suspend fun saveCustomer(customer: Customer): Long = db.customerDao().upsert(customer)
    suspend fun deleteCustomer(customer: Customer) = db.customerDao().delete(customer)
    suspend fun getCustomer(id: Long): Customer? = db.customerDao().getById(id)

    suspend fun customerDebt(customerId: Long): Double {
        val credit = db.saleDao().creditBalanceForCustomer(customerId)
        val paid = db.paymentDao().totalByCustomer(customerId)
        return (credit - paid).coerceAtLeast(0.0)
    }

    fun paymentsForCustomer(customerId: Long): Flow<List<Payment>> =
        db.paymentDao().getByCustomer(customerId)

    suspend fun recordPayment(payment: Payment): Long = db.paymentDao().insert(payment)

    // ---- Sales ----
    val sales: Flow<List<Sale>> = db.saleDao().getAllDesc()

    /**
     * Completes a sale: inserts the sale + items and decrements stock,
     * all in one transaction. Returns the new sale id, or -1 on failure.
     */
    suspend fun completeSale(
        lines: List<CartLine>,
        customerId: Long?,
        paymentMethod: String,
        discount: Double,
        paid: Double
    ): Long {
        val subtotal = lines.sumOf { it.product.price * it.quantity }
        val total = (subtotal - discount).coerceAtLeast(0.0)
        val sale = Sale(
            customerId = customerId,
            paymentMethod = paymentMethod,
            subtotal = subtotal,
            discount = discount,
            total = total,
            paid = paid.coerceAtMost(total),
            createdAt = System.currentTimeMillis()
        )
        var saleId = -1L
        db.withTransaction {
            saleId = db.saleDao().insertSale(sale)
            val items = lines.map {
                SaleItem(
                    saleId = saleId,
                    productId = it.product.id,
                    productName = it.product.name,
                    price = it.product.price,
                    cost = it.product.cost,
                    quantity = it.quantity
                )
            }
            db.saleDao().insertItems(items)
            lines.forEach { db.productDao().decrementStock(it.product.id, it.quantity) }
        }
        return saleId
    }

    suspend fun getSaleWithItems(saleId: Long): Pair<Sale?, List<SaleItem>> {
        return db.saleDao().getById(saleId) to db.saleDao().getItemsForSale(saleId)
    }

    suspend fun voidSale(saleId: Long) = db.saleDao().voidSale(saleId)

    // ---- Expenses ----
    val expenses: Flow<List<Expense>> = db.expenseDao().getAllDesc()

    suspend fun addExpense(expense: Expense): Long = db.expenseDao().insert(expense)
    suspend fun deleteExpense(expense: Expense) = db.expenseDao().delete(expense)

    // ---- Reports ----
    suspend fun totalSalesBetween(from: Long, to: Long): Double =
        db.saleDao().totalSalesBetween(from, to)

    suspend fun totalProfitBetween(from: Long, to: Long): Double =
        db.saleDao().totalProfitBetween(from, to)

    suspend fun totalExpensesBetween(from: Long, to: Long): Double =
        db.expenseDao().totalBetween(from, to)

    suspend fun topSellersBetween(from: Long, to: Long): List<TopSeller> =
        db.saleDao().topSellersBetween(from, to)

    suspend fun salesBetween(from: Long, to: Long): List<Sale> =
        db.saleDao().getBetween(from, to)

    // ---- Settings ----
    fun settingsFlow(): Flow<Map<String, String>> =
        db.settingDao().getAll().map { list -> list.associate { it.key to it.value } }

    suspend fun getSetting(key: String, default: String): String =
        db.settingDao().get(key) ?: default

    suspend fun saveSetting(key: String, value: String) =
        db.settingDao().upsert(Setting(key, value))

    // ---- Demo data / wipe ----
    suspend fun loadDemoData() {
        db.withTransaction {
            DemoData.customers.forEach { db.customerDao().upsert(it) }
            DemoData.expenses.forEach { db.expenseDao().insert(it) }
            DemoData.demoSales(db) // also inserts all demo products
        }
    }

    suspend fun clearAllData() {
        db.withTransaction {
            // Delete via raw queries through the database helper.
            db.openHelper.writableDatabase.execSQL("DELETE FROM sale_items")
            db.openHelper.writableDatabase.execSQL("DELETE FROM sales")
            db.openHelper.writableDatabase.execSQL("DELETE FROM payments")
            db.openHelper.writableDatabase.execSQL("DELETE FROM expenses")
            db.openHelper.writableDatabase.execSQL("DELETE FROM customers")
            db.openHelper.writableDatabase.execSQL("DELETE FROM products")
            // Settings (shop name / currency / phone) are kept.
        }
    }
}
