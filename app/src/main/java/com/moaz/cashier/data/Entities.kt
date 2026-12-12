package com.moaz.cashier.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.moaz.cashier.money.CurrencyInfo

/**
 * Room entities.
 *
 * Money rule (since DB version 2): every money field is a [Long] count of
 * MINOR units (piasters/cents) of the base currency, named `*Minor`.
 * There is no floating-point money anywhere in the app. See
 * com.moaz.cashier.money.MoneyMath for parsing/formatting/conversion.
 */

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val barcode: String = "",
    val category: String = "",
    val costMinor: Long = 0,
    val priceMinor: Long = 0,
    val stock: Int = 0,
    val lowStockThreshold: Int = 5
)

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val note: String = ""
)

@Entity(tableName = "sales")
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long? = null,
    /** cash | transfer | credit */
    val paymentMethod: String = "cash",
    val subtotalMinor: Long = 0,
    val discountMinor: Long = 0,
    val totalMinor: Long = 0,
    val paidMinor: Long = 0,
    /** Base currency code the amounts are stored in (e.g. "SDG"). */
    val currencyCode: String = "SDG",
    /** Name of the user who rang the sale (manager/employee audit). */
    val soldByName: String = "",
    val voided: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sale_items")
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long = 0,
    val productId: Long = 0,
    val productName: String = "",
    val priceMinor: Long = 0,
    val costMinor: Long = 0,
    val quantity: Int = 1
)

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String = "",
    val amountMinor: Long = 0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "payments")
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long = 0,
    val amountMinor: Long = 0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class Setting(
    @PrimaryKey val key: String,
    val value: String = ""
)

/**
 * One currency in the money system. [rateMicros] = base-currency major
 * units per 1 major unit of this currency, x1,000,000 (see MoneyMath).
 * Exactly one row has [isBase] = true; its rate is always 1,000,000.
 */
@Entity(tableName = "currencies")
data class CurrencyRate(
    @PrimaryKey val code: String,
    val nameAr: String,
    val symbol: String,
    val digits: Int = 2,
    val rateMicros: Long = 1_000_000L,
    val isBase: Boolean = false,
    val sortOrder: Int = 0
) {
    fun toInfo(): CurrencyInfo = CurrencyInfo(
        code = code,
        nameAr = nameAr,
        symbol = symbol,
        digits = digits,
        rateMicros = rateMicros,
        isBase = isBase
    )

    companion object {
        fun fromInfo(info: CurrencyInfo, sortOrder: Int): CurrencyRate = CurrencyRate(
            code = info.code,
            nameAr = info.nameAr,
            symbol = info.symbol,
            digits = info.digits,
            rateMicros = info.rateMicros,
            isBase = info.isBase,
            sortOrder = sortOrder
        )
    }
}

object Roles {
    const val MANAGER = "MANAGER"
    const val EMPLOYEE = "EMPLOYEE"
}

/**
 * Local account mapping for a real Firebase Auth account (v1.4.0): the
 * manager and every employee sign in with email + password, and this row
 * links their Firebase UID to a name and role on THIS device. Passwords
 * live only in Firebase — nothing secret is stored here.
 */
@Entity(tableName = "users")
data class User(
    /** Firebase Auth UID. */
    @PrimaryKey val uid: String,
    val name: String,
    val email: String,
    /** Roles.MANAGER | Roles.EMPLOYEE */
    val role: String = Roles.EMPLOYEE,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isManager: Boolean get() = role == Roles.MANAGER
}

/**
 * Offline-first sync outbox: every local change that should reach the cloud
 * is recorded here first, in the same transaction as the change itself.
 * The SyncEngine pushes pending rows to Cloud Firestore
 * (shops/{ownerUid}/...) when the owner is signed in and the device is
 * online; until then the app is fully offline and sales are never
 * blocked by sync.
 */
@Entity(tableName = "sync_queue")
data class SyncQueueEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** products | customers | sales | sale_items | expenses | payments | currencies */
    val entityType: String,
    val entityId: Long,
    /** UPSERT | DELETE */
    val operation: String,
    /** JSON payload of the row (for DELETE: {"id": ...}). */
    val payload: String,
    val createdAt: Long = System.currentTimeMillis(),
    val syncedAt: Long? = null,
    val attempts: Int = 0,
    val lastError: String = ""
)

object SyncOps {
    const val UPSERT = "UPSERT"
    const val DELETE = "DELETE"
}

/** One line in the shopping cart (kept in memory, not a table). */
data class CartLine(
    val product: Product,
    val quantity: Int
)

/** Top-sellers report row. */
data class TopSeller(
    val productName: String,
    val totalQty: Int,
    val totalAmountMinor: Long
)

/** Per-customer credit balance row (reports / outstanding debt). */
data class CustomerCredit(
    val customerId: Long,
    val balanceMinor: Long
)

/** Per-customer payments total row (reports / outstanding debt). */
data class CustomerPaymentsTotal(
    val customerId: Long,
    val totalMinor: Long
)

object SettingKeys {
    const val SHOP_NAME = "shop_name"
    const val PHONE = "phone"
    const val BASE_CURRENCY = "base_currency"
    const val SHOP_LOGO_PATH = "shop_logo_path"
    const val LANGUAGE = "language"
    const val SYNC_ENABLED = "sync_enabled"
    const val LAST_SYNC_AT = "last_sync_at"
}

object Defaults {
    const val SHOP_NAME = "محلي"
    const val BASE_CURRENCY = "SDG"
    const val PHONE = ""
}
