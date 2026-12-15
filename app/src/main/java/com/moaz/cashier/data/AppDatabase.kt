package com.moaz.cashier.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Product::class,
        Customer::class,
        Sale::class,
        SaleItem::class,
        Expense::class,
        Payment::class,
        Setting::class,
        CurrencyRate::class,
        User::class,
        SyncQueueEntry::class,
        SaleReturn::class,
        SaleReturnItem::class,
        Shift::class,
        CashMovement::class,
        HeldCart::class,
        HeldCartItem::class,
        AuditLogEntry::class,
        ProductVariant::class,
        ProductAddon::class,
        PromoCode::class,
        Supplier::class,
        Purchase::class,
        PurchaseItem::class,
        SupplierPayment::class,
        Stocktake::class,
        StocktakeItem::class
    ],
    version = 8,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun saleDao(): SaleDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun paymentDao(): PaymentDao
    abstract fun settingDao(): SettingDao
    abstract fun currencyDao(): CurrencyDao
    abstract fun userDao(): UserDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun saleReturnDao(): SaleReturnDao
    abstract fun shiftDao(): ShiftDao
    abstract fun cashMovementDao(): CashMovementDao
    abstract fun heldCartDao(): HeldCartDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun variantDao(): VariantDao
    abstract fun addonDao(): AddonDao
    abstract fun promoDao(): PromoDao
    abstract fun supplierDao(): SupplierDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun stocktakeDao(): StocktakeDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cashier.db"
                )
                    // Real migrations only — user data is never wiped by
                    // an upgrade (no destructive fallback).
                    .addMigrations(
                        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                        MIGRATION_4_5, MIGRATION_5_6,
                        MIGRATION_6_7, MIGRATION_7_8
                    )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Seed the currency system on first install.
                            CurrencySeed.insertSql().forEach { db.execSQL(it) }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
