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
    /** cash | transfer | credit | split (v1.6.0) */
    val paymentMethod: String = "cash",
    val subtotalMinor: Long = 0,
    val discountMinor: Long = 0,
    val totalMinor: Long = 0,
    val paidMinor: Long = 0,
    /** Split payment breakdown (v1.6.0); paidMinor = cash + transfer. */
    val cashPaidMinor: Long = 0,
    val transferPaidMinor: Long = 0,
    /** Amount left as customer debt on this sale (0 when fully paid). */
    val creditMinor: Long = 0,
    /** Open shift this sale belongs to, when one was open (v1.6.0). */
    val shiftId: Long? = null,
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
    val createdByName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "payments")
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long = 0,
    val amountMinor: Long = 0,
    /** cash | transfer (debt collection method, v1.6.0) */
    val method: String = "cash",
    val recordedByName: String = "",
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
    // Thermal printer (v1.8.0)
    const val PRINTER_TYPE = "printer_type"
    const val PRINTER_BT_ADDRESS = "printer_bt_address"
    const val PRINTER_BT_NAME = "printer_bt_name"
    const val PRINTER_IP = "printer_ip"
    const val PRINTER_PORT = "printer_port"
    const val PRINTER_USB_VENDOR = "printer_usb_vendor"
    const val PRINTER_USB_PRODUCT = "printer_usb_product"
    const val PRINTER_USB_NAME = "printer_usb_name"
    const val PRINTER_PAPER = "printer_paper"
    const val PRINTER_AUTO = "printer_auto"
}

object Defaults {
    const val SHOP_NAME = "محلي"
    const val BASE_CURRENCY = "SDG"
    const val PHONE = ""
}

/** A return/exchange against an original sale (v1.6.0). */
@Entity(tableName = "sale_returns")
data class SaleReturn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long = 0,
    val customerId: Long? = null,
    val totalMinor: Long = 0,
    /** cash = refund handed back; debt = reduced from customer debt. */
    val refundMethod: String = "cash",
    val reason: String = "",
    val createdByName: String = "",
    val shiftId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sale_return_items")
data class SaleReturnItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val returnId: Long = 0,
    val saleItemId: Long = 0,
    val productId: Long = 0,
    val productName: String = "",
    val priceMinor: Long = 0,
    val costMinor: Long = 0,
    val quantity: Int = 1,
    /** False when the goods came back damaged and stay out of stock. */
    val restocked: Boolean = true
)

/** One cashier shift with drawer reconciliation / Z-report (v1.6.0). */
@Entity(tableName = "shifts")
data class Shift(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userUid: String = "",
    val userName: String = "",
    val openingCashMinor: Long = 0,
    val openedAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null,
    val countedCashMinor: Long? = null,
    val expectedCashMinor: Long? = null,
    val differenceMinor: Long? = null,
    val note: String = ""
) {
    val isOpen: Boolean get() = closedAt == null
}

/** Cash put into / taken out of the drawer during a shift (v1.6.0). */
@Entity(tableName = "cash_movements")
data class CashMovement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shiftId: Long = 0,
    /** in | out */
    val type: String = "in",
    val amountMinor: Long = 0,
    val reason: String = "",
    val createdByName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/** A parked (held) cart, persisted so it survives app restarts (v1.6.0). */
@Entity(tableName = "held_carts")
data class HeldCart(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String = "",
    val customerId: Long? = null,
    val discountMinor: Long = 0,
    val createdByName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "held_cart_items")
data class HeldCartItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val heldCartId: Long = 0,
    val productId: Long = 0,
    val quantity: Int = 1
)

/** Sensitive-action audit trail, manager-only viewer (v1.6.0). */
@Entity(tableName = "audit_log")
data class AuditLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userName: String = "",
    /** Stable action key, e.g. SALE_RETURN, PRODUCT_DELETE (see AuditActions). */
    val action: String = "",
    val details: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

object AuditActions {
    const val SALE_RETURN = "SALE_RETURN"
    const val SALE_VOID = "SALE_VOID"
    const val PRODUCT_SAVE = "PRODUCT_SAVE"
    const val PRODUCT_DELETE = "PRODUCT_DELETE"
    const val CUSTOMER_DELETE = "CUSTOMER_DELETE"
    const val DEBT_PAYMENT = "DEBT_PAYMENT"
    const val EXPENSE_DELETE = "EXPENSE_DELETE"
    const val SHIFT_OPEN = "SHIFT_OPEN"
    const val SHIFT_CLOSE = "SHIFT_CLOSE"
    const val CASH_MOVEMENT = "CASH_MOVEMENT"
    const val EMPLOYEE_CREATE = "EMPLOYEE_CREATE"
    const val EMPLOYEE_DISABLE = "EMPLOYEE_DISABLE"
    const val EMPLOYEE_ENABLE = "EMPLOYEE_ENABLE"
    const val EMPLOYEE_REMOVE = "EMPLOYEE_REMOVE"
    const val CLEAR_DATA = "CLEAR_DATA"
    const val BACKUP_EXPORT = "BACKUP_EXPORT"
    const val BACKUP_RESTORE = "BACKUP_RESTORE"
    const val DEMO_DATA = "DEMO_DATA"
}

/** Per-employee sales/profit report row (v1.6.0). */
data class EmployeeStats(
    val soldByName: String,
    val salesCount: Int,
    val totalMinor: Long,
    val profitMinor: Long
)
