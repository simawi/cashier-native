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

    @Query("SELECT * FROM products ORDER BY name ASC")
    suspend fun getAllOnce(): List<Product>

    @Query("SELECT * FROM products WHERE barcode = :barcode LIMIT 1")
    suspend fun getByBarcode(barcode: String): Product?

    @Query("UPDATE products SET stock = stock + :qty WHERE id = :id")
    suspend fun incrementStock(id: Long, qty: Int)

    @Query("UPDATE products SET stock = :stock WHERE id = :id")
    suspend fun setStock(id: Long, stock: Int)

    @Query("SELECT * FROM products WHERE scaleCode = :scaleCode AND scaleCode != '' LIMIT 1")
    suspend fun getByScaleCode(scaleCode: String): Product?

    @Query("UPDATE products SET costMinor = :costMinor WHERE id = :id")
    suspend fun updateCost(id: Long, costMinor: Long)

    @Query(
        "SELECT * FROM products WHERE barcode = :barcode " +
            "AND barcode != '' AND id != :excludeId LIMIT 1"
    )
    suspend fun getByBarcodeExcluding(barcode: String, excludeId: Long): Product?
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

    @Query("SELECT * FROM customers ORDER BY name ASC")
    suspend fun getAllOnce(): List<Customer>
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSale(sale: Sale): Long

    @Insert
    suspend fun insertSale(sale: Sale): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<SaleItem>)

    @Insert
    suspend fun insertItems(items: List<SaleItem>)

    @Query("UPDATE sales SET voided = 1 WHERE id = :id")
    suspend fun voidSale(id: Long)

    @Query(
        "SELECT COALESCE(SUM(totalMinor), 0) FROM sales " +
            "WHERE createdAt BETWEEN :from AND :to AND voided = 0"
    )
    suspend fun totalSalesBetween(from: Long, to: Long): Long

    @Query("SELECT * FROM sale_items WHERE id = :id")
    suspend fun getItemById(id: Long): SaleItem?

    /**
     * Profit = what was actually charged (totalMinor, i.e. after
     * manual discount and promo) minus the cost of the goods sold.
     * Returns are deducted separately (returnedProfitBetween).
     */
    @Query(
        "SELECT COALESCE(SUM(sales.totalMinor - COALESCE(" +
            "(SELECT SUM(sale_items.costMinor * sale_items.quantity) " +
            "FROM sale_items WHERE sale_items.saleId = sales.id), 0)), 0) " +
            "FROM sales WHERE sales.createdAt BETWEEN :from AND :to " +
            "AND sales.voided = 0"
    )
    suspend fun totalProfitBetween(from: Long, to: Long): Long

    /**
     * Top sellers net of returns in the window: returned quantities
     * are subtracted, and returned amounts at the proportional
     * (post-discount/promo) price actually refunded.
     */
    @Query(
        "SELECT productName, SUM(qty) AS totalQty, " +
            "SUM(amountMinor) AS totalAmountMinor FROM (" +
            "SELECT sale_items.productName AS productName, " +
            "sale_items.quantity AS qty, " +
            "sale_items.priceMinor * sale_items.quantity AS amountMinor " +
            "FROM sale_items INNER JOIN sales " +
            "ON sale_items.saleId = sales.id " +
            "WHERE sales.createdAt BETWEEN :from AND :to " +
            "AND sales.voided = 0 " +
            "UNION ALL " +
            "SELECT sale_return_items.productName, " +
            "-sale_return_items.quantity, " +
            "-(CASE WHEN sales.subtotalMinor > 0 THEN " +
            "sale_return_items.priceMinor * sale_return_items.quantity " +
            "* sales.totalMinor / sales.subtotalMinor " +
            "ELSE sale_return_items.priceMinor " +
            "* sale_return_items.quantity END) " +
            "FROM sale_return_items " +
            "INNER JOIN sale_returns " +
            "ON sale_return_items.returnId = sale_returns.id " +
            "INNER JOIN sales ON sale_returns.saleId = sales.id " +
            "WHERE sale_returns.createdAt BETWEEN :from AND :to " +
            "AND sales.voided = 0" +
            ") GROUP BY productName HAVING SUM(qty) > 0 " +
            "ORDER BY totalQty DESC LIMIT 10"
    )
    suspend fun topSellersBetween(from: Long, to: Long): List<TopSeller>

    @Query(
        "SELECT COALESCE(SUM(creditMinor), 0) FROM sales " +
            "WHERE customerId = :customerId AND voided = 0"
    )
    suspend fun creditBalanceForCustomer(customerId: Long): Long

    @Query(
        "SELECT customerId AS customerId, " +
            "COALESCE(SUM(creditMinor), 0) AS balanceMinor FROM sales " +
            "WHERE customerId IS NOT NULL AND creditMinor > 0 AND voided = 0 " +
            "GROUP BY customerId"
    )
    suspend fun creditBalancesByCustomer(): List<CustomerCredit>

    @Query(
        "SELECT soldByName, COUNT(*) AS salesCount, " +
            "COALESCE(SUM(totalMinor), 0) AS totalMinor, 0 AS profitMinor " +
            "FROM sales WHERE createdAt BETWEEN :from AND :to AND voided = 0 " +
            "GROUP BY soldByName ORDER BY totalMinor DESC"
    )
    suspend fun salesByEmployeeBetween(from: Long, to: Long): List<EmployeeStats>

    /** Employee profit: totalMinor (post discount/promo) - goods cost. */
    @Query(
        "SELECT COALESCE(SUM(sales.totalMinor - COALESCE(" +
            "(SELECT SUM(sale_items.costMinor * sale_items.quantity) " +
            "FROM sale_items WHERE sale_items.saleId = sales.id), 0)), 0) " +
            "FROM sales WHERE sales.createdAt BETWEEN :from AND :to " +
            "AND sales.voided = 0 AND sales.soldByName = :name"
    )
    suspend fun profitByEmployeeBetween(from: Long, to: Long, name: String): Long

    @Query("SELECT * FROM sale_items")
    suspend fun getAllItemsOnce(): List<SaleItem>

    @Query("SELECT * FROM sale_items")
    fun getAllItems(): Flow<List<SaleItem>>

    @Query("SELECT * FROM sales ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<Sale>
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    fun getAllDesc(): Flow<List<Expense>>

    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM expenses " +
            "WHERE createdAt BETWEEN :from AND :to"
    )
    suspend fun totalBetween(from: Long, to: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(expense: Expense): Long

    @Insert
    suspend fun insert(expense: Expense): Long

    @Delete
    suspend fun delete(expense: Expense)

    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<Expense>

    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM expenses " +
            "WHERE createdAt BETWEEN :from AND :to"
    )
    suspend fun totalBetweenOnce(from: Long, to: Long): Long

    /** Shift window + recording user only (drawer reconciliation). */
    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM expenses " +
            "WHERE createdAt BETWEEN :from AND :to " +
            "AND createdByName = :name"
    )
    suspend fun totalBetweenByUser(from: Long, to: Long, name: String): Long

    /** Cash expenses only — transfer expenses never touch the drawer. */
    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM expenses " +
            "WHERE createdAt BETWEEN :from AND :to " +
            "AND createdByName = :name AND method = 'cash'"
    )
    suspend fun cashTotalBetweenByUser(
        from: Long, to: Long, name: String
    ): Long
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY createdAt DESC")
    fun getAllDesc(): Flow<List<Payment>>

    @Query("SELECT * FROM payments WHERE customerId = :customerId ORDER BY createdAt DESC")
    fun getByCustomer(customerId: Long): Flow<List<Payment>>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM payments WHERE customerId = :customerId")
    suspend fun totalByCustomer(customerId: Long): Long

    @Query(
        "SELECT customerId AS customerId, " +
            "COALESCE(SUM(amountMinor), 0) AS totalMinor FROM payments " +
            "GROUP BY customerId"
    )
    suspend fun totalsByCustomer(): List<CustomerPaymentsTotal>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(payment: Payment): Long

    @Insert
    suspend fun insert(payment: Payment): Long

    @Delete
    suspend fun delete(payment: Payment)

    @Query("SELECT * FROM payments WHERE id = :id")
    suspend fun getById(id: Long): Payment?

    @Query(
        "SELECT COUNT(*) FROM payments WHERE customerId = :customerId " +
            "AND createdAt > :after"
    )
    suspend fun countByCustomerAfter(customerId: Long, after: Long): Int

    @Query("SELECT * FROM payments ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<Payment>

    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM payments " +
            "WHERE createdAt BETWEEN :from AND :to AND method = :method"
    )
    suspend fun totalBetweenByMethod(from: Long, to: Long, method: String): Long

    /** Shift window + recording user + method (drawer reconciliation). */
    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM payments " +
            "WHERE createdAt BETWEEN :from AND :to AND method = :method " +
            "AND recordedByName = :name"
    )
    suspend fun totalBetweenByMethodAndUser(
        from: Long, to: Long, method: String, name: String
    ): Long
}

@Dao
interface SettingDao {
    @Query("SELECT value FROM settings WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Query("SELECT * FROM settings")
    fun getAll(): Flow<List<Setting>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: Setting)

    @Query("SELECT * FROM settings")
    suspend fun getAllOnce(): List<Setting>

    @Query("DELETE FROM settings")
    suspend fun deleteAll()

    @Query("DELETE FROM settings WHERE `key` = :key")
    suspend fun delete(key: String)
}

@Dao
interface CurrencyDao {
    @Query("SELECT * FROM currencies ORDER BY sortOrder ASC, code ASC")
    fun getAll(): Flow<List<CurrencyRate>>

    @Query("SELECT * FROM currencies ORDER BY sortOrder ASC, code ASC")
    suspend fun getAllOnce(): List<CurrencyRate>

    @Query("SELECT COUNT(*) FROM currencies")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(currency: CurrencyRate)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(currencies: List<CurrencyRate>)

    @Query("DELETE FROM currencies")
    suspend fun deleteAll()
}

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY role ASC, name ASC")
    fun getAll(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE uid = :uid")
    suspend fun getByUid(uid: String): User?

    @Query("SELECT * FROM users ORDER BY role ASC, name ASC")
    suspend fun getAllOnce(): List<User>

    @Query("SELECT COUNT(*) FROM users WHERE role = :role")
    suspend fun countByRole(role: String): Int

    @Insert
    suspend fun insert(user: User)

    @Update
    suspend fun update(user: User)

    @Delete
    suspend fun delete(user: User)
}

@Dao
interface SyncQueueDao {
    @Insert
    suspend fun insert(entry: SyncQueueEntry): Long

    @Query("SELECT * FROM sync_queue WHERE syncedAt IS NULL ORDER BY createdAt ASC, id ASC LIMIT :limit")
    suspend fun pending(limit: Int): List<SyncQueueEntry>

    /**
     * Pushable rows only, after a (createdAt, id) cursor:
     * quarantined rows (attempts >= [maxAttempts]) are excluded in
     * the query itself, and the cursor walks past rows isolated
     * earlier in the run, so a block of poison/rejected rows at the
     * head of the queue can never starve newer rows (e.g. sales)
     * behind the batch limit. A cursor (not an IN exclude-list)
     * keeps the bind-variable count constant however many rows are
     * isolated. Start a run with afterCreatedAt = Long.MIN_VALUE.
     */
    @Query(
        "SELECT * FROM sync_queue WHERE syncedAt IS NULL " +
            "AND attempts < :maxAttempts " +
            "AND (createdAt > :afterCreatedAt OR " +
            "(createdAt = :afterCreatedAt AND id > :afterId)) " +
            "ORDER BY createdAt ASC, id ASC LIMIT :limit"
    )
    suspend fun pendingPushableAfter(
        limit: Int, maxAttempts: Int,
        afterCreatedAt: Long, afterId: Long
    ): List<SyncQueueEntry>

    /**
     * Still-retryable pending rows (quarantined rows excluded), for
     * pull protection: a dead-lettered row must not freeze its
     * entity against pull forever.
     */
    @Query(
        "SELECT * FROM sync_queue WHERE syncedAt IS NULL " +
            "AND attempts < :maxAttempts " +
            "ORDER BY createdAt ASC, id ASC LIMIT :limit"
    )
    suspend fun pendingRetryable(
        limit: Int, maxAttempts: Int
    ): List<SyncQueueEntry>

    /** Dead-lettered rows still waiting (attempts >= [maxAttempts]). */
    @Query(
        "SELECT COUNT(*) FROM sync_queue WHERE syncedAt IS NULL " +
            "AND attempts >= :maxAttempts"
    )
    suspend fun quarantinedCount(maxAttempts: Int): Int

    @Query("SELECT COUNT(*) FROM sync_queue WHERE syncedAt IS NULL")
    fun pendingCount(): Flow<Int>

    @Query("UPDATE sync_queue SET syncedAt = :syncedAt, lastError = '' WHERE id = :id")
    suspend fun markSynced(id: Long, syncedAt: Long)

    @Query(
        "UPDATE sync_queue SET attempts = attempts + 1, lastError = :error WHERE id = :id"
    )
    suspend fun recordFailure(id: Long, error: String)

    @Query("DELETE FROM sync_queue WHERE syncedAt IS NOT NULL AND syncedAt < :before")
    suspend fun deleteSyncedBefore(before: Long)

    /** Drops pending entries for exactly one row (demo cleanup). */
    @Query(
        "DELETE FROM sync_queue WHERE entityType = :entityType " +
            "AND entityId = :entityId AND syncedAt IS NULL"
    )
    suspend fun deletePendingFor(entityType: String, entityId: Long)
}


@Dao
interface SaleReturnDao {
    @Query("SELECT * FROM sale_returns ORDER BY createdAt DESC")
    fun getAllDesc(): Flow<List<SaleReturn>>

    @Query("SELECT * FROM sale_returns WHERE saleId = :saleId ORDER BY createdAt DESC")
    suspend fun getBySale(saleId: Long): List<SaleReturn>

    @Query("SELECT * FROM sale_return_items WHERE returnId = :returnId")
    suspend fun getItems(returnId: Long): List<SaleReturnItem>

    @Query(
        "SELECT COALESCE(SUM(quantity), 0) FROM sale_return_items " +
            "WHERE saleItemId = :saleItemId"
    )
    suspend fun returnedQtyForItem(saleItemId: Long): Int

    @Insert
    suspend fun insert(ret: SaleReturn): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(ret: SaleReturn): Long

    @Insert
    suspend fun insertItems(items: List<SaleReturnItem>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<SaleReturnItem>)

    @Query(
        "SELECT COALESCE(SUM(totalMinor), 0) FROM sale_returns " +
            "WHERE createdAt BETWEEN :from AND :to"
    )
    suspend fun totalBetween(from: Long, to: Long): Long

    @Query(
        "SELECT COALESCE(SUM(totalMinor), 0) FROM sale_returns " +
            "WHERE createdAt BETWEEN :from AND :to AND refundMethod = :method"
    )
    suspend fun totalBetweenByMethod(from: Long, to: Long, method: String): Long

    /**
     * Cash returns belonging to one shift: stamped with its shiftId,
     * or (legacy rows without a shift) recorded by the shift user
     * inside the shift window. Other users' returns are excluded.
     */
    @Query(
        "SELECT COALESCE(SUM(totalMinor), 0) FROM sale_returns " +
            "WHERE refundMethod = 'cash' AND (shiftId = :shiftId OR " +
            "(shiftId IS NULL AND createdByName = :name " +
            "AND createdAt BETWEEN :from AND :to))"
    )
    suspend fun cashTotalForShift(
        shiftId: Long, name: String, from: Long, to: Long
    ): Long

    /**
     * Profit to deduct for returns in the window: refund actually
     * paid (already proportional to discount/promo) minus the cost
     * of goods that went back into stock. Damaged (non-restocked)
     * goods keep their cost sunk, so they deduct the full refund.
     * Returns of voided sales are ignored (the sale is already out).
     */
    @Query(
        "SELECT COALESCE(SUM(sale_returns.totalMinor - COALESCE(" +
            "(SELECT SUM(sale_return_items.costMinor " +
            "* sale_return_items.quantity) FROM sale_return_items " +
            "WHERE sale_return_items.returnId = sale_returns.id " +
            "AND sale_return_items.restocked = 1), 0)), 0) " +
            "FROM sale_returns INNER JOIN sales " +
            "ON sale_returns.saleId = sales.id " +
            "WHERE sale_returns.createdAt BETWEEN :from AND :to " +
            "AND sales.voided = 0"
    )
    suspend fun returnedProfitBetween(from: Long, to: Long): Long

    /** Same deduction, attributed to the employee who sold the goods. */
    @Query(
        "SELECT COALESCE(SUM(sale_returns.totalMinor - COALESCE(" +
            "(SELECT SUM(sale_return_items.costMinor " +
            "* sale_return_items.quantity) FROM sale_return_items " +
            "WHERE sale_return_items.returnId = sale_returns.id " +
            "AND sale_return_items.restocked = 1), 0)), 0) " +
            "FROM sale_returns INNER JOIN sales " +
            "ON sale_returns.saleId = sales.id " +
            "WHERE sale_returns.createdAt BETWEEN :from AND :to " +
            "AND sales.voided = 0 AND sales.soldByName = :name"
    )
    suspend fun returnedProfitByEmployeeBetween(
        from: Long, to: Long, name: String
    ): Long

    @Query(
        "SELECT DISTINCT sales.soldByName FROM sale_returns " +
            "JOIN sales ON sales.id = sale_returns.saleId " +
            "WHERE sale_returns.createdAt BETWEEN :from AND :to " +
            "AND sales.voided = 0"
    )
    suspend fun returnEmployeeNamesBetween(
        from: Long, to: Long
    ): List<String>

    @Query("SELECT * FROM sale_returns ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<SaleReturn>

    @Query("SELECT * FROM sale_return_items")
    suspend fun getAllItemsOnce(): List<SaleReturnItem>

    @Query("SELECT * FROM sale_return_items")
    fun getAllItems(): Flow<List<SaleReturnItem>>
}

@Dao
interface ShiftDao {
    @Query(
        "SELECT * FROM shifts WHERE userUid = :uid AND closedAt IS NULL " +
            "ORDER BY openedAt DESC LIMIT 1"
    )
    fun openShiftForUser(uid: String): Flow<Shift?>

    @Query(
        "SELECT * FROM shifts WHERE userUid = :uid AND closedAt IS NULL " +
            "ORDER BY openedAt DESC LIMIT 1"
    )
    suspend fun openShiftForUserOnce(uid: String): Shift?

    @Query("SELECT * FROM shifts ORDER BY openedAt DESC LIMIT 30")
    fun recentShifts(): Flow<List<Shift>>

    @Insert
    suspend fun insert(shift: Shift): Long

    @Update
    suspend fun update(shift: Shift)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(shift: Shift): Long

    @Query("SELECT * FROM shifts WHERE id = :id")
    suspend fun getById(id: Long): Shift?

    @Query("SELECT * FROM shifts ORDER BY openedAt DESC")
    suspend fun getAllOnce(): List<Shift>
}

@Dao
interface CashMovementDao {
    @Query("SELECT * FROM cash_movements WHERE shiftId = :shiftId ORDER BY createdAt ASC")
    fun getByShift(shiftId: Long): Flow<List<CashMovement>>

    @Insert
    suspend fun insert(movement: CashMovement): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(movement: CashMovement): Long

    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM cash_movements " +
            "WHERE shiftId = :shiftId AND type = :type"
    )
    suspend fun totalByShiftAndType(shiftId: Long, type: String): Long

    /** Shift movements recorded by the shift user only. */
    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM cash_movements " +
            "WHERE shiftId = :shiftId AND type = :type " +
            "AND createdByName = :name"
    )
    suspend fun totalByShiftTypeAndUser(
        shiftId: Long, type: String, name: String
    ): Long

    @Query("SELECT * FROM cash_movements ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<CashMovement>
}

@Dao
interface HeldCartDao {
    @Query("SELECT * FROM held_carts ORDER BY createdAt DESC")
    fun getAllDesc(): Flow<List<HeldCart>>

    @Query("SELECT * FROM held_cart_items WHERE heldCartId = :heldCartId")
    suspend fun getItems(heldCartId: Long): List<HeldCartItem>

    @Insert
    suspend fun insert(cart: HeldCart): Long

    @Insert
    suspend fun insertItems(items: List<HeldCartItem>)

    @Query("DELETE FROM held_cart_items WHERE heldCartId = :heldCartId")
    suspend fun deleteItems(heldCartId: Long)

    @Query("DELETE FROM held_carts WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cart: HeldCart): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<HeldCartItem>)

    @Query("SELECT * FROM held_carts ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<HeldCart>

    @Query("SELECT * FROM held_cart_items")
    suspend fun getAllItemsOnce(): List<HeldCartItem>
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_log ORDER BY createdAt DESC LIMIT 300")
    fun recent(): Flow<List<AuditLogEntry>>

    @Insert
    suspend fun insert(entry: AuditLogEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: AuditLogEntry): Long

    @Query("SELECT * FROM audit_log ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<AuditLogEntry>
}

@Dao
interface VariantDao {
    @Query("SELECT * FROM product_variants ORDER BY productId ASC, name ASC")
    fun getAll(): Flow<List<ProductVariant>>

    @Query("SELECT * FROM product_variants WHERE productId = :productId ORDER BY name ASC")
    fun getByProduct(productId: Long): Flow<List<ProductVariant>>

    @Query("SELECT * FROM product_variants WHERE productId = :productId ORDER BY name ASC")
    suspend fun getByProductOnce(productId: Long): List<ProductVariant>

    @Query("SELECT * FROM product_variants WHERE id = :id")
    suspend fun getById(id: Long): ProductVariant?

    @Query(
        "SELECT * FROM product_variants WHERE barcode = :barcode " +
            "AND barcode != '' LIMIT 1"
    )
    suspend fun getByBarcode(barcode: String): ProductVariant?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(variant: ProductVariant): Long

    @Delete
    suspend fun delete(variant: ProductVariant)

    @Query("DELETE FROM product_variants WHERE productId = :productId")
    suspend fun deleteByProduct(productId: Long)

    @Query("UPDATE product_variants SET stock = stock - :qty WHERE id = :id")
    suspend fun decrementStock(id: Long, qty: Int)

    @Query("UPDATE product_variants SET stock = stock + :qty WHERE id = :id")
    suspend fun incrementStock(id: Long, qty: Int)

    @Query("SELECT * FROM product_variants ORDER BY productId ASC, name ASC")
    suspend fun getAllOnce(): List<ProductVariant>

    @Query(
        "SELECT * FROM product_variants WHERE barcode = :barcode " +
            "AND barcode != '' AND id != :excludeId LIMIT 1"
    )
    suspend fun getByBarcodeExcluding(
        barcode: String, excludeId: Long
    ): ProductVariant?
}

@Dao
interface AddonDao {
    @Query("SELECT * FROM product_addons ORDER BY productId ASC, name ASC")
    fun getAll(): Flow<List<ProductAddon>>

    @Query("SELECT * FROM product_addons WHERE productId = :productId ORDER BY name ASC")
    fun getByProduct(productId: Long): Flow<List<ProductAddon>>

    @Query("SELECT * FROM product_addons WHERE productId = :productId ORDER BY name ASC")
    suspend fun getByProductOnce(productId: Long): List<ProductAddon>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(addon: ProductAddon): Long

    @Delete
    suspend fun delete(addon: ProductAddon)

    @Query("DELETE FROM product_addons WHERE productId = :productId")
    suspend fun deleteByProduct(productId: Long)

    @Query("SELECT * FROM product_addons ORDER BY productId ASC, name ASC")
    suspend fun getAllOnce(): List<ProductAddon>

    @Query("SELECT * FROM product_addons WHERE id = :id")
    suspend fun getById(id: Long): ProductAddon?
}

@Dao
interface PromoDao {
    @Query("SELECT * FROM promo_codes ORDER BY code ASC")
    fun getAll(): Flow<List<PromoCode>>

    @Query("SELECT * FROM promo_codes WHERE code = :code COLLATE NOCASE LIMIT 1")
    suspend fun getByCode(code: String): PromoCode?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(promo: PromoCode): Long

    @Delete
    suspend fun delete(promo: PromoCode)

    @Query(
        "UPDATE promo_codes SET usedCount = usedCount + 1 " +
            "WHERE code = :code COLLATE NOCASE"
    )
    suspend fun incrementUsed(code: String)

    @Query("SELECT * FROM promo_codes ORDER BY code ASC")
    suspend fun getAllOnce(): List<PromoCode>

    @Query("SELECT * FROM promo_codes WHERE id = :id")
    suspend fun getById(id: Long): PromoCode?

    /** Gives back one use (voided sale), never below zero. */
    @Query(
        "UPDATE promo_codes SET usedCount = MAX(usedCount - 1, 0) " +
            "WHERE code = :code COLLATE NOCASE"
    )
    suspend fun decrementUsed(code: String)
}

@Dao
interface SupplierDao {
    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    fun getAll(): Flow<List<Supplier>>

    @Query("SELECT * FROM suppliers WHERE id = :id")
    suspend fun getById(id: Long): Supplier?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(supplier: Supplier): Long

    @Delete
    suspend fun delete(supplier: Supplier)

    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    suspend fun getAllOnce(): List<Supplier>
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchases ORDER BY createdAt DESC")
    fun getAllDesc(): Flow<List<Purchase>>

    @Query("SELECT * FROM purchases WHERE supplierId = :supplierId ORDER BY createdAt DESC")
    fun getBySupplier(supplierId: Long): Flow<List<Purchase>>

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun getItems(purchaseId: Long): List<PurchaseItem>

    @Insert
    suspend fun insertPurchase(purchase: Purchase): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchase(purchase: Purchase): Long

    @Insert
    suspend fun insertItems(items: List<PurchaseItem>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<PurchaseItem>)

    @Query(
        "SELECT * FROM supplier_payments WHERE supplierId = :supplierId " +
            "ORDER BY createdAt DESC"
    )
    fun paymentsBySupplier(supplierId: Long): Flow<List<SupplierPayment>>

    @Query("SELECT * FROM supplier_payments ORDER BY createdAt DESC")
    fun allSupplierPayments(): Flow<List<SupplierPayment>>

    @Insert
    suspend fun insertPayment(payment: SupplierPayment): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayment(payment: SupplierPayment): Long

    /** Total value of goods received from this supplier, minor units. */
    @Query(
        "SELECT COALESCE(SUM(totalMinor), 0) FROM purchases " +
            "WHERE supplierId = :supplierId"
    )
    suspend fun totalPurchases(supplierId: Long): Long

    /** Amount paid on the spot at receiving time, minor units. */
    @Query(
        "SELECT COALESCE(SUM(paidMinor), 0) FROM purchases " +
            "WHERE supplierId = :supplierId"
    )
    suspend fun totalPaidOnPurchases(supplierId: Long): Long

    /** Later balance-settling payments, minor units. */
    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM supplier_payments " +
            "WHERE supplierId = :supplierId"
    )
    suspend fun totalPayments(supplierId: Long): Long

    @Query("SELECT * FROM purchases ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<Purchase>

    @Query("SELECT * FROM purchase_items")
    suspend fun getAllItemsOnce(): List<PurchaseItem>

    @Query("SELECT * FROM supplier_payments ORDER BY createdAt DESC")
    suspend fun getAllPaymentsOnce(): List<SupplierPayment>

    @Query(
        "SELECT * FROM purchases WHERE supplierId = :supplierId " +
            "ORDER BY createdAt DESC"
    )
    suspend fun getBySupplierOnce(supplierId: Long): List<Purchase>

    @Query(
        "SELECT * FROM supplier_payments WHERE supplierId = :supplierId " +
            "ORDER BY createdAt DESC"
    )
    suspend fun paymentsBySupplierOnce(
        supplierId: Long
    ): List<SupplierPayment>

    // No delete-by-supplier cascade here on purpose: purchases,
    // purchase items and supplier payments are financial history.
    // A supplier with any such record cannot be deleted at all
    // (see CashierRepository.deleteSupplier), so no DAO may erase
    // that history as a side effect of deleting the supplier row.

    /** Supplier payments in a shift window by user+method (cash out). */
    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM supplier_payments " +
            "WHERE createdAt BETWEEN :from AND :to AND method = :method " +
            "AND recordedByName = :name"
    )
    suspend fun totalSupplierPaymentsBetweenByMethodAndUser(
        from: Long, to: Long, method: String, name: String
    ): Long

    /** Cash paid on the spot when receiving purchases (drawer out). */
    @Query(
        "SELECT COALESCE(SUM(paidMinor), 0) FROM purchases " +
            "WHERE createdAt BETWEEN :from AND :to " +
            "AND paidMethod = 'cash' AND createdByName = :name"
    )
    suspend fun cashPaidOnPurchasesBetweenByUser(
        from: Long, to: Long, name: String
    ): Long
}

@Dao
interface StocktakeDao {
    @Query("SELECT * FROM stocktakes ORDER BY createdAt DESC")
    fun getAll(): Flow<List<Stocktake>>

    @Query("SELECT * FROM stocktakes WHERE id = :id")
    suspend fun getById(id: Long): Stocktake?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stocktake: Stocktake): Long

    @Query(
        "SELECT * FROM stocktake_items WHERE stocktakeId = :stocktakeId " +
            "ORDER BY productName ASC"
    )
    suspend fun getItems(stocktakeId: Long): List<StocktakeItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<StocktakeItem>)

    @Query("DELETE FROM stocktake_items WHERE stocktakeId = :stocktakeId")
    suspend fun deleteItems(stocktakeId: Long)

    @Query("SELECT * FROM stocktakes ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<Stocktake>

    @Query("SELECT * FROM stocktake_items")
    suspend fun getAllItemsOnce(): List<StocktakeItem>
}
