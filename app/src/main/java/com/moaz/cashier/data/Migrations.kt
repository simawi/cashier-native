package com.moaz.cashier.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Database migrations. User data is never wiped by an upgrade: every schema
 * change ships with a real migration (no destructive fallback).
 *
 * Version history:
 *  - v1: 7 tables, money stored as Double major units.
 *  - v2: money stored as Long minor units (*Minor columns), plus new
 *        currencies / users / sync_queue tables and sale audit columns
 *        (currencyCode, soldByName).
 *  - v3: users becomes the Firebase account mapping (uid/name/email/role/
 *        active); the old PIN login rows are dropped — they cannot be
 *        linked to a Firebase UID. Shop data is untouched; the first
 *        verified account to sign in becomes the manager again.
 *  - v4: split payments, returns, shifts, held carts, audit log (v1.6.0).
 *  - v5: variants, add-ons, promo codes, suppliers/purchases and
 *        weighed (scale barcode) products (v1.9.0).
 *  - v6: product expiry dates, customer loyalty points (balance,
 *        sale earn/redeem, return claw-back), shop-membership
 *        ownerUid on users, and stocktake sessions (v1.10.15).
 *  - v7: expense/purchase payment method columns (v1.14.3).
 *  - v8: no table-shape change. The 22 columns added by earlier
 *        ALTER TABLE ... DEFAULT migrations now also carry a
 *        matching @ColumnInfo(defaultValue = ...) in Entities.kt
 *        (v1.15.0). Those annotations change Room's identity
 *        hash even though no table changes, so the database
 *        version is bumped with the no-op MIGRATION_7_8 below;
 *        shipping the annotations at version 7 would fail
 *        Room's identity check on existing installs.
 *
 * NOTE (verify before an in-place-upgrade release): a database
 * fresh-created before v8 has no SQL DEFAULT on those 22 columns
 * in its stored schema (only columns added by ALTER TABLE carry
 * one), while a fresh v8 install and a database migrated up
 * from v1 do. Room's post-migration TableInfo validation
 * compares defaultValue, so an upgrade from a fresh-created
 * v7 (or earlier) database must be tested on a real install;
 * if validation rejects it, MIGRATION_7_8 must recreate the
 * nine affected tables with the defaults instead of staying
 * a no-op.
 */

/** Seed rows for the currencies table (rates are editable defaults). */
object CurrencySeed {
    // rateMicros = base (SDG) major units per 1 major unit, x1,000,000.
    // USD uses the shop's working rate (1 USD = 11,000 SDG); EGP/SAR/AED are
    // approximations derived from it. The manager edits them in Settings.
    val ROWS = listOf(
        CurrencyRate("SDG", "جنيه سوداني", "ج.س", 2, 1_000_000L, true, 0),
        CurrencyRate("USD", "دولار أمريكي", "$", 2, 11_000_000_000L, false, 1),
        CurrencyRate("EGP", "جنيه مصري", "ج.م", 2, 220_000_000L, false, 2),
        CurrencyRate("SAR", "ريال سعودي", "ر.س", 2, 2_933_330_000L, false, 3),
        CurrencyRate("AED", "درهم إماراتي", "د.إ", 2, 2_995_170_000L, false, 4)
    )

    fun insertSql(): List<String> = ROWS.map { c ->
        "INSERT OR IGNORE INTO currencies " +
            "(code, nameAr, symbol, digits, rateMicros, isBase, sortOrder) VALUES " +
            "('${c.code}', '${c.nameAr}', '${c.symbol}', ${c.digits}, " +
            "${c.rateMicros}, ${if (c.isBase) 1 else 0}, ${c.sortOrder})"
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Old Double amounts were major units of SDG with 2 decimal digits,
        // so minor units = ROUND(amount * 100). ROUND is half-away-from-zero
        // in SQLite, matching the app's half-up rule for positive amounts.

        // ---- products: cost/price Double -> costMinor/priceMinor Long ----
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `products_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `barcode` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `costMinor` INTEGER NOT NULL, " +
                "`priceMinor` INTEGER NOT NULL, `stock` INTEGER NOT NULL, " +
                "`lowStockThreshold` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO products_new " +
                "(id, name, barcode, category, costMinor, priceMinor, stock, lowStockThreshold) " +
                "SELECT id, name, barcode, category, " +
                "CAST(ROUND(cost * 100) AS INTEGER), " +
                "CAST(ROUND(price * 100) AS INTEGER), " +
                "stock, lowStockThreshold FROM products"
        )
        db.execSQL("DROP TABLE products")
        db.execSQL("ALTER TABLE products_new RENAME TO products")

        // ---- sales: money Long + currencyCode + soldByName ----
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sales_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`customerId` INTEGER, `paymentMethod` TEXT NOT NULL, " +
                "`subtotalMinor` INTEGER NOT NULL, `discountMinor` INTEGER NOT NULL, " +
                "`totalMinor` INTEGER NOT NULL, `paidMinor` INTEGER NOT NULL, " +
                "`currencyCode` TEXT NOT NULL, `soldByName` TEXT NOT NULL, " +
                "`voided` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO sales_new " +
                "(id, customerId, paymentMethod, subtotalMinor, discountMinor, " +
                "totalMinor, paidMinor, currencyCode, soldByName, voided, createdAt) " +
                "SELECT id, customerId, paymentMethod, " +
                "CAST(ROUND(subtotal * 100) AS INTEGER), " +
                "CAST(ROUND(discount * 100) AS INTEGER), " +
                "CAST(ROUND(total * 100) AS INTEGER), " +
                "CAST(ROUND(paid * 100) AS INTEGER), " +
                "'SDG', '', voided, createdAt FROM sales"
        )
        db.execSQL("DROP TABLE sales")
        db.execSQL("ALTER TABLE sales_new RENAME TO sales")

        // ---- sale_items ----
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sale_items_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`saleId` INTEGER NOT NULL, `productId` INTEGER NOT NULL, " +
                "`productName` TEXT NOT NULL, `priceMinor` INTEGER NOT NULL, " +
                "`costMinor` INTEGER NOT NULL, `quantity` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO sale_items_new " +
                "(id, saleId, productId, productName, priceMinor, costMinor, quantity) " +
                "SELECT id, saleId, productId, productName, " +
                "CAST(ROUND(price * 100) AS INTEGER), " +
                "CAST(ROUND(cost * 100) AS INTEGER), quantity FROM sale_items"
        )
        db.execSQL("DROP TABLE sale_items")
        db.execSQL("ALTER TABLE sale_items_new RENAME TO sale_items")

        // ---- expenses ----
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `expenses_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                "`amountMinor` INTEGER NOT NULL, `note` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO expenses_new (id, title, category, amountMinor, note, createdAt) " +
                "SELECT id, title, category, CAST(ROUND(amount * 100) AS INTEGER), " +
                "note, createdAt FROM expenses"
        )
        db.execSQL("DROP TABLE expenses")
        db.execSQL("ALTER TABLE expenses_new RENAME TO expenses")

        // ---- payments ----
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `payments_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`customerId` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, " +
                "`note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO payments_new (id, customerId, amountMinor, note, createdAt) " +
                "SELECT id, customerId, CAST(ROUND(amount * 100) AS INTEGER), " +
                "note, createdAt FROM payments"
        )
        db.execSQL("DROP TABLE payments")
        db.execSQL("ALTER TABLE payments_new RENAME TO payments")

        // ---- new tables: currencies, users, sync_queue ----
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `currencies` (" +
                "`code` TEXT NOT NULL, `nameAr` TEXT NOT NULL, " +
                "`symbol` TEXT NOT NULL, `digits` INTEGER NOT NULL, " +
                "`rateMicros` INTEGER NOT NULL, `isBase` INTEGER NOT NULL, " +
                "`sortOrder` INTEGER NOT NULL, PRIMARY KEY(`code`))"
        )
        CurrencySeed.insertSql().forEach { db.execSQL(it) }

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `users` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `role` TEXT NOT NULL, " +
                "`pinHash` TEXT NOT NULL, `pinSalt` TEXT NOT NULL, " +
                "`active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
        )

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sync_queue` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`entityType` TEXT NOT NULL, `entityId` INTEGER NOT NULL, " +
                "`operation` TEXT NOT NULL, `payload` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `syncedAt` INTEGER, " +
                "`attempts` INTEGER NOT NULL, `lastError` TEXT NOT NULL)"
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // PIN accounts have no Firebase UID, so the old rows cannot carry
        // over. Only the users table changes — products, customers, sales
        // and every other shop table survive the upgrade untouched.
        db.execSQL("DROP TABLE IF EXISTS `users`")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `users` (" +
                "`uid` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`email` TEXT NOT NULL, `role` TEXT NOT NULL, " +
                "`active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`uid`))"
        )
    }
}

/**
 * v4 (v1.6.0 Tier-A): split-payment columns on sales, returns, shifts +
 * cash movements, held carts, audit log, payment method / actor columns.
 * Existing rows are backfilled from the old single paymentMethod so debt
 * and drawer math stay correct for historical sales. Shop data preserved.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE sales ADD COLUMN cashPaidMinor INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "ALTER TABLE sales ADD COLUMN transferPaidMinor INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "ALTER TABLE sales ADD COLUMN creditMinor INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL("ALTER TABLE sales ADD COLUMN shiftId INTEGER")
        // Backfill: cash sales were paid in cash; transfer in transfer;
        // credit sales keep their down payment as cash and the rest as debt.
        db.execSQL(
            "UPDATE sales SET cashPaidMinor = paidMinor WHERE paymentMethod = 'cash'"
        )
        db.execSQL(
            "UPDATE sales SET transferPaidMinor = paidMinor " +
                "WHERE paymentMethod = 'transfer'"
        )
        db.execSQL(
            "UPDATE sales SET cashPaidMinor = paidMinor, " +
                "creditMinor = MAX(totalMinor - paidMinor, 0) " +
                "WHERE paymentMethod = 'credit'"
        )
        db.execSQL(
            "ALTER TABLE expenses ADD COLUMN createdByName TEXT NOT NULL DEFAULT ''"
        )
        db.execSQL(
            "ALTER TABLE payments ADD COLUMN method TEXT NOT NULL DEFAULT 'cash'"
        )
        db.execSQL(
            "ALTER TABLE payments ADD COLUMN recordedByName TEXT NOT NULL DEFAULT ''"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sale_returns` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`saleId` INTEGER NOT NULL, `customerId` INTEGER, " +
                "`totalMinor` INTEGER NOT NULL, `refundMethod` TEXT NOT NULL, " +
                "`reason` TEXT NOT NULL, `createdByName` TEXT NOT NULL, " +
                "`shiftId` INTEGER, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sale_return_items` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`returnId` INTEGER NOT NULL, `saleItemId` INTEGER NOT NULL, " +
                "`productId` INTEGER NOT NULL, `productName` TEXT NOT NULL, " +
                "`priceMinor` INTEGER NOT NULL, `costMinor` INTEGER NOT NULL, " +
                "`quantity` INTEGER NOT NULL, `restocked` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `shifts` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`userUid` TEXT NOT NULL, `userName` TEXT NOT NULL, " +
                "`openingCashMinor` INTEGER NOT NULL, " +
                "`openedAt` INTEGER NOT NULL, `closedAt` INTEGER, " +
                "`countedCashMinor` INTEGER, `expectedCashMinor` INTEGER, " +
                "`differenceMinor` INTEGER, `note` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cash_movements` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`shiftId` INTEGER NOT NULL, `type` TEXT NOT NULL, " +
                "`amountMinor` INTEGER NOT NULL, `reason` TEXT NOT NULL, " +
                "`createdByName` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `held_carts` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`label` TEXT NOT NULL, `customerId` INTEGER, " +
                "`discountMinor` INTEGER NOT NULL, " +
                "`createdByName` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `held_cart_items` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`heldCartId` INTEGER NOT NULL, `productId` INTEGER NOT NULL, " +
                "`quantity` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `audit_log` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`userName` TEXT NOT NULL, `action` TEXT NOT NULL, " +
                "`details` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
    }
}

/**
 * v5 (v1.9.0): product variants + add-ons, promo codes, suppliers with
 * purchases and balance payments, weighed products (soldByWeight /
 * scaleCode), variant/addon/weight snapshots on sale_items and promo
 * fields on sales. Purely additive — every existing row is preserved.
 *
 * Column definitions mirror the Room entities exactly (same style as
 * MIGRATION_3_4): added columns carry SQL defaults so old rows backfill,
 * new tables have no SQL defaults because Room's generated CREATE TABLE
 * for these entities has none either.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // ---- products: weighed selling ----
        db.execSQL(
            "ALTER TABLE products ADD COLUMN soldByWeight INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "ALTER TABLE products ADD COLUMN scaleCode TEXT NOT NULL DEFAULT ''"
        )

        // ---- sale_items: variant / add-ons / weight snapshot ----
        db.execSQL("ALTER TABLE sale_items ADD COLUMN variantId INTEGER")
        db.execSQL(
            "ALTER TABLE sale_items ADD COLUMN variantName TEXT NOT NULL DEFAULT ''"
        )
        db.execSQL(
            "ALTER TABLE sale_items ADD COLUMN addonsText TEXT NOT NULL DEFAULT ''"
        )
        db.execSQL(
            "ALTER TABLE sale_items ADD COLUMN weightGrams INTEGER NOT NULL DEFAULT 0"
        )

        // ---- sales: promo code ----
        db.execSQL(
            "ALTER TABLE sales ADD COLUMN promoCode TEXT NOT NULL DEFAULT ''"
        )
        db.execSQL(
            "ALTER TABLE sales ADD COLUMN promoDiscountMinor INTEGER NOT NULL DEFAULT 0"
        )

        // ---- new tables ----
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `product_variants` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`productId` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                "`priceMinor` INTEGER NOT NULL, `costMinor` INTEGER NOT NULL, " +
                "`stock` INTEGER NOT NULL, `barcode` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `product_addons` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`productId` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                "`priceMinor` INTEGER NOT NULL, `active` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `promo_codes` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`code` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                "`value` INTEGER NOT NULL, `minTotalMinor` INTEGER NOT NULL, " +
                "`expiryAt` INTEGER NOT NULL, `usageLimit` INTEGER NOT NULL, " +
                "`usedCount` INTEGER NOT NULL, `active` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `suppliers` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `phone` TEXT NOT NULL, " +
                "`note` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `purchases` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`supplierId` INTEGER NOT NULL, `totalMinor` INTEGER NOT NULL, " +
                "`paidMinor` INTEGER NOT NULL, `note` TEXT NOT NULL, " +
                "`createdByName` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `purchase_items` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`purchaseId` INTEGER NOT NULL, `productId` INTEGER NOT NULL, " +
                "`productName` TEXT NOT NULL, `costMinor` INTEGER NOT NULL, " +
                "`quantity` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `supplier_payments` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`supplierId` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, " +
                "`method` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                "`recordedByName` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
    }
}

/**
 * v6 (v1.10.15): expiry dates, loyalty points, membership owner and
 * stocktake sessions. Purely additive ALTER TABLE ADD COLUMN (with
 * SQL defaults so existing rows backfill) plus two new tables whose
 * definitions mirror the Room entities exactly — every existing row
 * is preserved untouched.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // ---- products: expiry date (nullable epoch millis, UTC day) ----
        db.execSQL("ALTER TABLE products ADD COLUMN expiryDate INTEGER")

        // ---- customers: loyalty points balance ----
        db.execSQL(
            "ALTER TABLE customers ADD COLUMN loyaltyPoints " +
                "INTEGER NOT NULL DEFAULT 0"
        )

        // ---- sales: loyalty discount / redeemed / earned ----
        db.execSQL(
            "ALTER TABLE sales ADD COLUMN loyaltyDiscountMinor " +
                "INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "ALTER TABLE sales ADD COLUMN loyaltyPointsRedeemed " +
                "INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "ALTER TABLE sales ADD COLUMN loyaltyPointsEarned " +
                "INTEGER NOT NULL DEFAULT 0"
        )

        // ---- sale_returns: loyalty claw-back / give-back ----
        db.execSQL(
            "ALTER TABLE sale_returns ADD COLUMN loyaltyPointsDeducted " +
                "INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "ALTER TABLE sale_returns ADD COLUMN loyaltyPointsRestored " +
                "INTEGER NOT NULL DEFAULT 0"
        )

        // ---- users: shop owner UID for cloud membership ----
        db.execSQL(
            "ALTER TABLE users ADD COLUMN ownerUid " +
                "TEXT NOT NULL DEFAULT ''"
        )

        // ---- new tables: stocktake sessions ----
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `stocktakes` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`createdByName` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `appliedAt` INTEGER, " +
                "`appliedByName` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `stocktake_items` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`stocktakeId` INTEGER NOT NULL, " +
                "`productId` INTEGER NOT NULL, " +
                "`productName` TEXT NOT NULL, " +
                "`expectedQty` INTEGER NOT NULL, " +
                "`countedQty` INTEGER NOT NULL)"
        )
    }
}

/**
 * v7 (v1.14.3): payment method for expenses and for the on-the-spot
 * paid part of a purchase, so the shift drawer (Z) only counts cash.
 * Additive columns with SQL defaults matching @ColumnInfo defaults.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE expenses ADD COLUMN method " +
                "TEXT NOT NULL DEFAULT 'cash'"
        )
        db.execSQL(
            "ALTER TABLE purchases ADD COLUMN paidMethod " +
                "TEXT NOT NULL DEFAULT 'cash'"
        )
    }
}

/**
 * v8 (v1.15.0): no-op. No table shape changes — the 22 columns
 * added by earlier ALTER TABLE ... DEFAULT migrations gained a
 * matching @ColumnInfo(defaultValue = ...) in Entities.kt, which
 * changes Room's identity hash. Bumping the version with this
 * empty migration lets Room run its upgrade path and store the
 * new identity instead of failing the identity check at
 * version 7 on existing installs. See the header NOTE about
 * verifying an upgrade from a fresh-created pre-v8 database.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Intentionally empty: schema shape is unchanged.
    }
}
