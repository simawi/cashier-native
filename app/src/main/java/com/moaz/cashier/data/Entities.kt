package com.moaz.cashier.data

import androidx.room.ColumnInfo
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
    val lowStockThreshold: Int = 5,
    /** Sold by weight via scale barcodes (v1.9.0); priceMinor = price per kg. */
    @ColumnInfo(defaultValue = "0")
    val soldByWeight: Boolean = false,
    /** Item code embedded in scale barcodes for this product (v1.9.0). */
    @ColumnInfo(defaultValue = "''")
    val scaleCode: String = "",
    /**
     * Expiry date (v1.10.15): epoch millis of the expiry day at
     * 00:00 UTC, or null when the product has no tracked expiry.
     * See data/Expiry.kt for parse/format/alert rules.
     */
    val expiryDate: Long? = null
)

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val note: String = "",
    /** Loyalty points balance (v1.10.15); never negative. */
    @ColumnInfo(defaultValue = "0")
    val loyaltyPoints: Long = 0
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
    @ColumnInfo(defaultValue = "0")
    val cashPaidMinor: Long = 0,
    @ColumnInfo(defaultValue = "0")
    val transferPaidMinor: Long = 0,
    /** Amount left as customer debt on this sale (0 when fully paid). */
    @ColumnInfo(defaultValue = "0")
    val creditMinor: Long = 0,
    /** Open shift this sale belongs to, when one was open (v1.6.0). */
    val shiftId: Long? = null,
    /** Base currency code the amounts are stored in (e.g. "SDG"). */
    val currencyCode: String = "SDG",
    /** Name of the user who rang the sale (manager/employee audit). */
    val soldByName: String = "",
    /** Promo code applied to this sale, "" when none (v1.9.0). */
    @ColumnInfo(defaultValue = "''")
    val promoCode: String = "",
    /** Promo part of discountMinor, in minor units (v1.9.0). */
    @ColumnInfo(defaultValue = "0")
    val promoDiscountMinor: Long = 0,
    /** Loyalty part of discountMinor, in minor units (v1.10.15). */
    @ColumnInfo(defaultValue = "0")
    val loyaltyDiscountMinor: Long = 0,
    /** Loyalty points redeemed on this sale (v1.10.15). */
    @ColumnInfo(defaultValue = "0")
    val loyaltyPointsRedeemed: Long = 0,
    /** Loyalty points earned by this sale (v1.10.15). */
    @ColumnInfo(defaultValue = "0")
    val loyaltyPointsEarned: Long = 0,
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
    val quantity: Int = 1,
    /** Variant sold, when the line was a product variant (v1.9.0). */
    val variantId: Long? = null,
    @ColumnInfo(defaultValue = "''")
    val variantName: String = "",
    /** Add-on names chosen on the line, comma-joined for receipts (v1.9.0). */
    @ColumnInfo(defaultValue = "''")
    val addonsText: String = "",
    /**
     * Weighed quantity in grams (v1.9.0). Weight lines have quantity = 1
     * and priceMinor = the computed line amount for [weightGrams].
     * [WEIGHT_GRAMS_SCALE_PRICE] (-1) marks a scale price-mode line:
     * the label carried only a price, no weight, so stock is never
     * decremented/restored for it and costMinor is the proportional
     * cost estimated from that price (see CashierRepository).
     */
    @ColumnInfo(defaultValue = "0")
    val weightGrams: Int = 0
)

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String = "",
    val amountMinor: Long = 0,
    val note: String = "",
    @ColumnInfo(defaultValue = "''")
    val createdByName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** cash | transfer — only cash leaves the shift drawer (v1.14.3). */
    @ColumnInfo(defaultValue = "'cash'")
    val method: String = "cash"
)

@Entity(tableName = "payments")
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long = 0,
    val amountMinor: Long = 0,
    /** cash | transfer (debt collection method, v1.6.0) */
    @ColumnInfo(defaultValue = "'cash'")
    val method: String = "cash",
    @ColumnInfo(defaultValue = "''")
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
    /**
     * Shop owner (manager) Firebase UID this account belongs to
     * (v1.10.15 membership). For the manager it is their own UID;
     * "" on legacy rows created before membership existed (the
     * manager's own row then means self, an employee row is
     * backfilled when the manager next signs in on this device).
     * Sync runs under shops/{ownerUid}/... for every role.
     */
    @ColumnInfo(defaultValue = "''")
    val ownerUid: String = "",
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

/** Long addition that clamps at the limit instead of wrapping. */
private fun saturatingAdd(a: Long, b: Long): Long = try {
    Math.addExact(a, b)
} catch (e: ArithmeticException) {
    if (a > 0) Long.MAX_VALUE else Long.MIN_VALUE
}

/** Long multiplication that clamps at the limit instead of wrapping. */
private fun saturatingMultiply(a: Long, b: Long): Long = try {
    Math.multiplyExact(a, b)
} catch (e: ArithmeticException) {
    if ((a > 0) == (b > 0)) Long.MAX_VALUE else Long.MIN_VALUE
}

/**
 * One line in the shopping cart (kept in memory, not a table).
 *
 * v1.9.0: a line may carry a [variant] (its price replaces the product
 * price), paid [addons] (added per unit), or a weighed amount
 * ([weightGrams] > 0, quantity = 1, [linePriceMinor] = computed amount
 * for the weight, or the price embedded in the scale barcode).
 * [linePriceMinor], when set, is the full unit price of the line and
 * overrides variant/product/addon pricing.
 */
data class CartLine(
    val product: Product,
    val quantity: Int,
    val variant: ProductVariant? = null,
    val addons: List<ProductAddon> = emptyList(),
    val weightGrams: Int = 0,
    val linePriceMinor: Long? = null
) {
    /** Price of one unit of this line, minor units (addons included). */
    val unitPriceMinor: Long
        get() = linePriceMinor
            ?: saturatingAdd(
                variant?.priceMinor ?: product.priceMinor,
                addons.fold(0L) { acc, addon ->
                    saturatingAdd(acc, addon.priceMinor)
                }
            )

    /**
     * Line total, minor units. Weight lines have quantity = 1.
     * Saturating: an absurd price x quantity clamps at the Long
     * limit instead of wrapping into a negative total.
     */
    val lineTotalMinor: Long
        get() = saturatingMultiply(unitPriceMinor, quantity.toLong())

    val isWeightLine: Boolean get() = weightGrams > 0

    /**
     * Scale price-mode line: the barcode embedded a price, not a
     * weight. The ViewModel builds it with weightGrams = 0, an explicit
     * [linePriceMinor] and a sold-by-weight product (or, equivalently,
     * weightGrams = [WEIGHT_GRAMS_SCALE_PRICE]). Such lines never
     * decrement unit stock and their cost is proportional to the
     * embedded price, not a full kilogram.
     */
    val isScalePriceLine: Boolean
        get() = weightGrams < 0 ||
            (linePriceMinor != null && weightGrams == 0 &&
                product.soldByWeight)
}

/** SaleItem.weightGrams sentinel for scale price-mode lines. */
const val WEIGHT_GRAMS_SCALE_PRICE: Int = -1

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
    const val ACCOUNTING_JOURNAL = "accounting_manual_journal"
    const val ACCOUNTING_MODULES = "accounting_modules_v1"
    // Business-type onboarding preset (v1.10.15), see BusinessType.kt.
    const val BUSINESS_TYPE = "business_type"
    const val SUGGESTED_CATEGORIES = "suggested_categories"
    const val EXPIRY_TRACKING = "expiry_tracking" // "1" / "0"
    const val VARIANTS_EMPHASIS = "variants_emphasis" // "1" / "0"
    const val WEIGHT_DEFAULT = "weight_default" // "1" / "0"
    // Loyalty points (v1.10.15). Amounts are base-currency minor
    // units stored as decimal strings; see data/Loyalty.kt.
    const val LOYALTY_ENABLED = "loyalty_enabled" // "1" / "0"
    const val LOYALTY_EARN_AMOUNT_MINOR = "loyalty_earn_amount_minor"
    const val LOYALTY_EARN_POINTS = "loyalty_earn_points"
    const val LOYALTY_POINT_VALUE_MINOR = "loyalty_point_value_minor"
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
    // Scale (weighed) barcodes (v1.9.0). Booleans use "1" / "0" like
    // PRINTER_AUTO. See util/ScaleBarcode.kt for the decoding rules.
    const val SCALE_ENABLED = "scale_enabled" // default "0"
    const val SCALE_PREFIXES = "scale_prefixes" // default "20,21,22"
    const val SCALE_CODE_LENGTH = "scale_code_length" // default "5"
    const val SCALE_VALUE_TYPE = "scale_value_type" // "weight" | "price"
    const val SCALE_DECIMALS = "scale_decimals" // default "3"

    const val SCALE_ENABLED_DEFAULT = "0"
    const val SCALE_PREFIXES_DEFAULT = "20,21,22"
    const val SCALE_CODE_LENGTH_DEFAULT = "5"
    const val SCALE_VALUE_TYPE_DEFAULT = "weight"
    const val SCALE_DECIMALS_DEFAULT = "3"

    /**
     * Manager-only accounting documents (manual journal + modules
     * incl. zakat) stored as JSON in settings. They sync between
     * the manager's devices, but an employee must never read or
     * write them: FIRESTORE-RULES.md excludes these two docIds
     * from employee access, and SyncEngine never requests or
     * applies them for an employee actor.
     */
    val ACCOUNTING_KEYS: Set<String> = setOf(
        ACCOUNTING_JOURNAL, ACCOUNTING_MODULES
    )

    /**
     * Settings shared by every device of the shop via Firestore
     * sync (v1.10.15). Everything else (language, theme, printer,
     * logo path, last-sync) stays device-local. The SyncEngine
     * also uses this set to refuse pulled device-local keys.
     * The accounting keys are in the set so the manager's devices
     * sync them; employee access is blocked separately (see
     * [ACCOUNTING_KEYS]).
     */
    val SYNCED_KEYS: Set<String> = setOf(
        SHOP_NAME, PHONE, BASE_CURRENCY,
        BUSINESS_TYPE, SUGGESTED_CATEGORIES, EXPIRY_TRACKING,
        VARIANTS_EMPHASIS, WEIGHT_DEFAULT,
        LOYALTY_ENABLED, LOYALTY_EARN_AMOUNT_MINOR,
        LOYALTY_EARN_POINTS, LOYALTY_POINT_VALUE_MINOR,
        SCALE_ENABLED, SCALE_PREFIXES, SCALE_CODE_LENGTH,
        SCALE_VALUE_TYPE, SCALE_DECIMALS,
        ACCOUNTING_JOURNAL, ACCOUNTING_MODULES
    )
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
    /** Earned points clawed back by this return (v1.10.15). */
    @ColumnInfo(defaultValue = "0")
    val loyaltyPointsDeducted: Long = 0,
    /** Redeemed points given back by this return (v1.10.15). */
    @ColumnInfo(defaultValue = "0")
    val loyaltyPointsRestored: Long = 0,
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
    const val CUSTOMER_EDIT = "CUSTOMER_EDIT"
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
    const val PROMO_SAVE = "PROMO_SAVE"
    const val PROMO_DELETE = "PROMO_DELETE"
    const val SUPPLIER_PAYMENT = "SUPPLIER_PAYMENT"
    const val PURCHASE_RECEIVE = "PURCHASE_RECEIVE"
    const val PRODUCT_IMPORT = "PRODUCT_IMPORT"
    const val EMPLOYEE_LINK = "EMPLOYEE_LINK"
    const val STOCKTAKE_SAVE = "STOCKTAKE_SAVE"
    const val STOCKTAKE_APPLY = "STOCKTAKE_APPLY"
    const val LOYALTY_EARN = "LOYALTY_EARN"
    const val LOYALTY_REDEEM = "LOYALTY_REDEEM"
    const val LOYALTY_RETURN = "LOYALTY_RETURN"
    const val LOYALTY_SETTINGS = "LOYALTY_SETTINGS"
}

/** Per-employee sales/profit report row (v1.6.0). */
data class EmployeeStats(
    val soldByName: String,
    val salesCount: Int,
    val totalMinor: Long,
    val profitMinor: Long
)

/** A sellable variant of a product, e.g. size/colour (v1.9.0). */
@Entity(tableName = "product_variants")
data class ProductVariant(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val name: String,
    val priceMinor: Long = 0,
    val costMinor: Long = 0,
    val stock: Int = 0,
    val barcode: String = ""
)

/** A paid extra that can be added to a product on a sale line (v1.9.0). */
@Entity(tableName = "product_addons")
data class ProductAddon(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val name: String,
    val priceMinor: Long = 0,
    val active: Boolean = true
)

/**
 * Discount code (v1.9.0). [type] is "percent" or "fixed". For percent,
 * [value] is percent x100 (10% = 1000); for fixed, [value] is minor
 * units. [expiryAt] 0 = no expiry; [usageLimit] 0 = unlimited.
 */
@Entity(tableName = "promo_codes")
data class PromoCode(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val type: String = "percent",
    val value: Long = 0,
    val minTotalMinor: Long = 0,
    val expiryAt: Long = 0,
    val usageLimit: Int = 0,
    val usedCount: Int = 0,
    val active: Boolean = true
)

/** A goods supplier the shop buys stock from (v1.9.0). */
@Entity(tableName = "suppliers")
data class Supplier(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val note: String = ""
)

/**
 * Stock received from a supplier (v1.9.0). [paidMinor] is what was paid
 * on the spot; the rest stays as supplier balance until settled through
 * supplier_payments.
 */
@Entity(tableName = "purchases")
data class Purchase(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val supplierId: Long,
    val totalMinor: Long = 0,
    val paidMinor: Long = 0,
    /** cash | transfer for the on-the-spot paid part (v1.14.3). */
    @ColumnInfo(defaultValue = "'cash'")
    val paidMethod: String = "cash",
    val note: String = "",
    val createdByName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "purchase_items")
data class PurchaseItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long = 0,
    val productId: Long = 0,
    /** Product name snapshot at receiving time. */
    val productName: String = "",
    /** Unit cost paid, minor units. */
    val costMinor: Long = 0,
    val quantity: Int = 0
)

/** A later payment settling part of a supplier balance (v1.9.0). */
@Entity(tableName = "supplier_payments")
data class SupplierPayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val supplierId: Long,
    val amountMinor: Long = 0,
    /** cash | transfer */
    val method: String = "cash",
    val note: String = "",
    val recordedByName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * One stocktake (inventory count) session (v1.10.15). A session is
 * saved as a draft ([appliedAt] null) while counting, then applied
 * once by the manager: each item's variance (counted - expected)
 * is added to the product's current stock, so sales recorded after
 * the count are preserved instead of being overwritten.
 */
@Entity(tableName = "stocktakes")
data class Stocktake(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdByName: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** Null while the session is still a draft. */
    val appliedAt: Long? = null,
    val appliedByName: String = ""
) {
    val isApplied: Boolean get() = appliedAt != null
}

/** One counted product inside a [Stocktake] session (v1.10.15). */
@Entity(tableName = "stocktake_items")
data class StocktakeItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val stocktakeId: Long = 0,
    val productId: Long = 0,
    /** Product name snapshot at counting time. */
    val productName: String = "",
    /** Stock the system showed when the count was saved. */
    val expectedQty: Int = 0,
    /** Quantity actually counted on the shelf. */
    val countedQty: Int = 0
) {
    /** counted - expected; negative = shortage, positive = surplus. */
    val variance: Int get() = countedQty - expectedQty
}
