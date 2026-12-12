package com.moaz.cashier.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY name ASC")
    fun getAll(): Flow<List<Product>>

    @Query(
        "SELECT * FROM products WHERE name LIKE '%' || :q || '%' " +
            "OR barcode LIKE '%' || :q || '%' ORDER BY name ASC"
    )
    fun search(q: String): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getById(id: Long): Product?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(product: Product): Long

    @Update
    suspend fun update(product: Product)

    @Delete
    suspend fun delete(product: Product)

    @Query("UPDATE products SET stock = stock - :qty WHERE id = :id")
    suspend fun decrementStock(id: Long, qty: Int)

    @Query("SELECT * FROM products WHERE stock <= lowStockThreshold ORDER BY stock ASC")
    fun getLowStock(): Flow<List<Product>>
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name ASC")
    fun getAll(): Flow<List<Customer>>

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: Long): Customer?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(customer: Customer): Long

    @Update
    suspend fun update(customer: Customer)

    @Delete
    suspend fun delete(customer: Customer)
}

@Dao
interface SaleDao {
    @Query("SELECT * FROM sales ORDER BY createdAt DESC")
    fun getAllDesc(): Flow<List<Sale>>

    @Query("SELECT * FROM sales WHERE id = :id")
    suspend fun getById(id: Long): Sale?

    @Query(
        "SELECT * FROM sales WHERE createdAt BETWEEN :from AND :to " +
            "AND voided = 0 ORDER BY createdAt DESC"
    )
    suspend fun getBetween(from: Long, to: Long): List<Sale>

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun getItemsForSale(saleId: Long): List<SaleItem>

    @Insert
    suspend fun insertSale(sale: Sale): Long

    @Insert
    suspend fun insertItems(items: List<SaleItem>)

    @Query("UPDATE sales SET voided = 1 WHERE id = :id")
    suspend fun voidSale(id: Long)

    @Query(
        "SELECT COALESCE(SUM(total), 0) FROM sales " +
            "WHERE createdAt BETWEEN :from AND :to AND voided = 0"
    )
    suspend fun totalSalesBetween(from: Long, to: Long): Double

    @Query(
        "SELECT COALESCE(SUM((price - cost) * quantity), 0) FROM sale_items " +
            "INNER JOIN sales ON sale_items.saleId = sales.id " +
            "WHERE sales.createdAt BETWEEN :from AND :to AND sales.voided = 0"
    )
    suspend fun totalProfitBetween(from: Long, to: Long): Double

    @Query(
        "SELECT productName, SUM(quantity) AS totalQty, " +
            "SUM(price * quantity) AS totalAmount FROM sale_items " +
            "INNER JOIN sales ON sale_items.saleId = sales.id " +
            "WHERE sales.createdAt BETWEEN :from AND :to AND sales.voided = 0 " +
            "GROUP BY productName ORDER BY totalQty DESC LIMIT 10"
    )
    suspend fun topSellersBetween(from: Long, to: Long): List<TopSeller>

    @Query(
        "SELECT COALESCE(SUM(total - paid), 0) FROM sales " +
            "WHERE customerId = :customerId AND paymentMethod = 'credit' AND voided = 0"
    )
    suspend fun creditBalanceForCustomer(customerId: Long): Double
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    fun getAllDesc(): Flow<List<Expense>>

    @Query(
        "SELECT COALESCE(SUM(amount), 0) FROM expenses " +
            "WHERE createdAt BETWEEN :from AND :to"
    )
    suspend fun totalBetween(from: Long, to: Long): Double

    @Insert
    suspend fun insert(expense: Expense): Long

    @Delete
    suspend fun delete(expense: Expense)
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE customerId = :customerId ORDER BY createdAt DESC")
    fun getByCustomer(customerId: Long): Flow<List<Payment>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM payments WHERE customerId = :customerId")
    suspend fun totalByCustomer(customerId: Long): Double

    @Insert
    suspend fun insert(payment: Payment): Long

    @Delete
    suspend fun delete(payment: Payment)
}

@Dao
interface SettingDao {
    @Query("SELECT value FROM settings WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Query("SELECT * FROM settings")
    fun getAll(): Flow<List<Setting>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: Setting)
}
