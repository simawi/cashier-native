package com.moaz.cashier.util

import com.moaz.cashier.data.AuditLogEntry
import com.moaz.cashier.data.BackupData
import com.moaz.cashier.data.BackupValidator
import com.moaz.cashier.data.CashMovement
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Expense
import com.moaz.cashier.data.HeldCart
import com.moaz.cashier.data.HeldCartItem
import com.moaz.cashier.data.Payment
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.ProductAddon
import com.moaz.cashier.data.ProductVariant
import com.moaz.cashier.data.PromoCode
import com.moaz.cashier.data.Purchase
import com.moaz.cashier.data.PurchaseItem
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.data.SaleReturn
import com.moaz.cashier.data.SaleReturnItem
import com.moaz.cashier.data.Shift
import com.moaz.cashier.data.Stocktake
import com.moaz.cashier.data.StocktakeItem
import com.moaz.cashier.data.Supplier
import com.moaz.cashier.data.SupplierPayment
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full shop backup as one JSON file. Money stays in minor units.
 * User account mappings are NOT included (they are device-local Firebase
 * links); restoring never touches who can sign in.
 *
 * Format v2 adds the v1.9 tables (variants, add-ons, promo codes,
 * suppliers, purchases, supplier payments), held carts and the audit
 * log, plus the soldByWeight/scaleCode, promo and variant/weight sale
 * fields. Format v3 (v1.10.15) adds product expiryDate, customer
 * loyaltyPoints, sale/return loyalty fields and stocktake sessions.
 * Version 1 and 2 files still parse (new fields restore as
 * null/zero/empty).
 * Parsing is strict: a malformed file throws an Arabic
 * [IllegalArgumentException] from [parseOrThrow] before anything is
 * deleted; [parse] keeps the old null-on-invalid contract.
 */
object BackupManager {

    const val FORMAT = "cashier-by-mz-backup"
    const val FORMAT_VERSION = 3

    fun export(data: BackupData, shopName: String): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", FORMAT_VERSION)
        root.put("shopName", shopName)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("products", JSONArray().apply {
            data.products.forEach { p ->
                put(JSONObject()
                    .put("id", p.id).put("name", p.name)
                    .put("barcode", p.barcode).put("category", p.category)
                    .put("costMinor", p.costMinor).put("priceMinor", p.priceMinor)
                    .put("stock", p.stock)
                    .put("lowStockThreshold", p.lowStockThreshold)
                    .put("soldByWeight", p.soldByWeight)
                    .put("scaleCode", p.scaleCode)
                    .put("expiryDate", p.expiryDate ?: JSONObject.NULL))
            }
        })
        root.put("customers", JSONArray().apply {
            data.customers.forEach { c ->
                put(JSONObject()
                    .put("id", c.id).put("name", c.name)
                    .put("phone", c.phone).put("note", c.note)
                    .put("loyaltyPoints", c.loyaltyPoints))
            }
        })
        root.put("sales", JSONArray().apply {
            data.sales.forEach { s ->
                put(JSONObject()
                    .put("id", s.id)
                    .put("customerId", s.customerId ?: JSONObject.NULL)
                    .put("paymentMethod", s.paymentMethod)
                    .put("subtotalMinor", s.subtotalMinor)
                    .put("discountMinor", s.discountMinor)
                    .put("totalMinor", s.totalMinor)
                    .put("paidMinor", s.paidMinor)
                    .put("cashPaidMinor", s.cashPaidMinor)
                    .put("transferPaidMinor", s.transferPaidMinor)
                    .put("creditMinor", s.creditMinor)
                    .put("shiftId", s.shiftId ?: JSONObject.NULL)
                    .put("currencyCode", s.currencyCode)
                    .put("soldByName", s.soldByName)
                    .put("promoCode", s.promoCode)
                    .put("promoDiscountMinor", s.promoDiscountMinor)
                    .put("loyaltyDiscountMinor", s.loyaltyDiscountMinor)
                    .put("loyaltyPointsRedeemed", s.loyaltyPointsRedeemed)
                    .put("loyaltyPointsEarned", s.loyaltyPointsEarned)
                    .put("voided", s.voided)
                    .put("createdAt", s.createdAt))
            }
        })
        root.put("saleItems", JSONArray().apply {
            data.saleItems.forEach { i ->
                put(JSONObject()
                    .put("id", i.id).put("saleId", i.saleId)
                    .put("productId", i.productId)
                    .put("productName", i.productName)
                    .put("priceMinor", i.priceMinor)
                    .put("costMinor", i.costMinor)
                    .put("quantity", i.quantity)
                    .put("variantId", i.variantId ?: JSONObject.NULL)
                    .put("variantName", i.variantName)
                    .put("addonsText", i.addonsText)
                    .put("weightGrams", i.weightGrams))
            }
        })
        root.put("expenses", JSONArray().apply {
            data.expenses.forEach { e ->
                put(JSONObject()
                    .put("id", e.id).put("title", e.title)
                    .put("category", e.category)
                    .put("amountMinor", e.amountMinor)
                    .put("method", e.method)
                    .put("note", e.note)
                    .put("createdByName", e.createdByName)
                    .put("createdAt", e.createdAt))
            }
        })
        root.put("payments", JSONArray().apply {
            data.payments.forEach { p ->
                put(JSONObject()
                    .put("id", p.id).put("customerId", p.customerId)
                    .put("amountMinor", p.amountMinor)
                    .put("method", p.method)
                    .put("recordedByName", p.recordedByName)
                    .put("note", p.note)
                    .put("createdAt", p.createdAt))
            }
        })
        root.put("returns", JSONArray().apply {
            data.returns.forEach { r ->
                put(JSONObject()
                    .put("id", r.id).put("saleId", r.saleId)
                    .put("customerId", r.customerId ?: JSONObject.NULL)
                    .put("totalMinor", r.totalMinor)
                    .put("refundMethod", r.refundMethod)
                    .put("reason", r.reason)
                    .put("createdByName", r.createdByName)
                    .put("shiftId", r.shiftId ?: JSONObject.NULL)
                    .put("loyaltyPointsDeducted", r.loyaltyPointsDeducted)
                    .put("loyaltyPointsRestored", r.loyaltyPointsRestored)
                    .put("createdAt", r.createdAt))
            }
        })
        root.put("returnItems", JSONArray().apply {
            data.returnItems.forEach { i ->
                put(JSONObject()
                    .put("id", i.id).put("returnId", i.returnId)
                    .put("saleItemId", i.saleItemId)
                    .put("productId", i.productId)
                    .put("productName", i.productName)
                    .put("priceMinor", i.priceMinor)
                    .put("costMinor", i.costMinor)
                    .put("quantity", i.quantity)
                    .put("restocked", i.restocked))
            }
        })
        root.put("shifts", JSONArray().apply {
            data.shifts.forEach { s ->
                put(JSONObject()
                    .put("id", s.id).put("userUid", s.userUid)
                    .put("userName", s.userName)
                    .put("openingCashMinor", s.openingCashMinor)
                    .put("openedAt", s.openedAt)
                    .put("closedAt", s.closedAt ?: JSONObject.NULL)
                    .put("countedCashMinor", s.countedCashMinor ?: JSONObject.NULL)
                    .put("expectedCashMinor", s.expectedCashMinor ?: JSONObject.NULL)
                    .put("differenceMinor", s.differenceMinor ?: JSONObject.NULL)
                    .put("note", s.note))
            }
        })
        root.put("cashMovements", JSONArray().apply {
            data.cashMovements.forEach { m ->
                put(JSONObject()
                    .put("id", m.id).put("shiftId", m.shiftId)
                    .put("type", m.type).put("amountMinor", m.amountMinor)
                    .put("reason", m.reason)
                    .put("createdByName", m.createdByName)
                    .put("createdAt", m.createdAt))
            }
        })
        root.put("variants", JSONArray().apply {
            data.variants.forEach { v ->
                put(JSONObject()
                    .put("id", v.id).put("productId", v.productId)
                    .put("name", v.name)
                    .put("priceMinor", v.priceMinor)
                    .put("costMinor", v.costMinor)
                    .put("stock", v.stock)
                    .put("barcode", v.barcode))
            }
        })
        root.put("addons", JSONArray().apply {
            data.addons.forEach { a ->
                put(JSONObject()
                    .put("id", a.id).put("productId", a.productId)
                    .put("name", a.name)
                    .put("priceMinor", a.priceMinor)
                    .put("active", a.active))
            }
        })
        root.put("promoCodes", JSONArray().apply {
            data.promoCodes.forEach { p ->
                put(JSONObject()
                    .put("id", p.id).put("code", p.code)
                    .put("type", p.type).put("value", p.value)
                    .put("minTotalMinor", p.minTotalMinor)
                    .put("expiryAt", p.expiryAt)
                    .put("usageLimit", p.usageLimit)
                    .put("usedCount", p.usedCount)
                    .put("active", p.active))
            }
        })
        root.put("suppliers", JSONArray().apply {
            data.suppliers.forEach { s ->
                put(JSONObject()
                    .put("id", s.id).put("name", s.name)
                    .put("phone", s.phone).put("note", s.note))
            }
        })
        root.put("purchases", JSONArray().apply {
            data.purchases.forEach { p ->
                put(JSONObject()
                    .put("id", p.id).put("supplierId", p.supplierId)
                    .put("totalMinor", p.totalMinor)
                    .put("paidMinor", p.paidMinor)
                    .put("paidMethod", p.paidMethod)
                    .put("note", p.note)
                    .put("createdByName", p.createdByName)
                    .put("createdAt", p.createdAt))
            }
        })
        root.put("purchaseItems", JSONArray().apply {
            data.purchaseItems.forEach { i ->
                put(JSONObject()
                    .put("id", i.id).put("purchaseId", i.purchaseId)
                    .put("productId", i.productId)
                    .put("productName", i.productName)
                    .put("costMinor", i.costMinor)
                    .put("quantity", i.quantity))
            }
        })
        root.put("supplierPayments", JSONArray().apply {
            data.supplierPayments.forEach { p ->
                put(JSONObject()
                    .put("id", p.id).put("supplierId", p.supplierId)
                    .put("amountMinor", p.amountMinor)
                    .put("method", p.method)
                    .put("note", p.note)
                    .put("recordedByName", p.recordedByName)
                    .put("createdAt", p.createdAt))
            }
        })
        root.put("heldCarts", JSONArray().apply {
            data.heldCarts.forEach { c ->
                put(JSONObject()
                    .put("id", c.id).put("label", c.label)
                    .put("customerId", c.customerId ?: JSONObject.NULL)
                    .put("discountMinor", c.discountMinor)
                    .put("createdByName", c.createdByName)
                    .put("createdAt", c.createdAt))
            }
        })
        root.put("heldCartItems", JSONArray().apply {
            data.heldCartItems.forEach { i ->
                put(JSONObject()
                    .put("id", i.id).put("heldCartId", i.heldCartId)
                    .put("productId", i.productId)
                    .put("quantity", i.quantity))
            }
        })
        root.put("auditLog", JSONArray().apply {
            data.auditLog.forEach { a ->
                put(JSONObject()
                    .put("id", a.id).put("userName", a.userName)
                    .put("action", a.action).put("details", a.details)
                    .put("createdAt", a.createdAt))
            }
        })
        root.put("stocktakes", JSONArray().apply {
            data.stocktakes.forEach { t ->
                put(JSONObject()
                    .put("id", t.id)
                    .put("createdByName", t.createdByName)
                    .put("note", t.note)
                    .put("createdAt", t.createdAt)
                    .put("appliedAt", t.appliedAt ?: JSONObject.NULL)
                    .put("appliedByName", t.appliedByName))
            }
        })
        root.put("stocktakeItems", JSONArray().apply {
            data.stocktakeItems.forEach { i ->
                put(JSONObject()
                    .put("id", i.id).put("stocktakeId", i.stocktakeId)
                    .put("productId", i.productId)
                    .put("productName", i.productName)
                    .put("expectedQty", i.expectedQty)
                    .put("countedQty", i.countedQty))
            }
        })
        root.put("currencies", JSONArray().apply {
            data.currencies.forEach { c ->
                put(JSONObject()
                    .put("code", c.code).put("nameAr", c.nameAr)
                    .put("symbol", c.symbol).put("digits", c.digits)
                    .put("rateMicros", c.rateMicros)
                    .put("isBase", c.isBase)
                    .put("sortOrder", c.sortOrder))
            }
        })
        root.put("settings", JSONObject().apply {
            data.settings.forEach { (key, value) -> put(key, value) }
        })
        // Shop logo travels with the backup (v1.10.1); the raw
        // device-local path in settings is meaningless elsewhere.
        data.shopLogoBase64?.takeIf { it.isNotBlank() }?.let { logo ->
            root.put("shopLogoBase64", logo)
        }
        return root.toString(2)
    }

    /** Parses a backup file; null when it is not a valid backup. */
    fun parse(text: String): BackupData? = try {
        parseOrThrow(text)
    } catch (e: Exception) {
        null
    }

    /** Lightweight backup summary for the restore confirmation. */
    data class BackupSummary(
        val shopName: String,
        val exportedAt: Long,
        val products: Int,
        val customers: Int,
        val sales: Int,
        val expenses: Int
    )

    /**
     * Reads only the header/counts of a backup file (no full
     * validation, nothing is restored): shop name, export time
     * and row counts, or null when the text is not a CASHIER
     * backup at all. The full [parseOrThrow] validation still
     * runs before any restore deletes data.
     */
    fun summaryOrNull(text: String): BackupSummary? = try {
        val root = JSONObject(text)
        if (root.optString("format") != FORMAT) {
            null
        } else {
            fun count(key: String): Int =
                root.optJSONArray(key)?.length() ?: 0
            BackupSummary(
                shopName = root.optString("shopName"),
                exportedAt = root.optLong("exportedAt"),
                products = count("products"),
                customers = count("customers"),
                sales = count("sales"),
                expenses = count("expenses")
            )
        }
    } catch (e: Exception) {
        null
    }

    /**
     * Parses and fully validates a backup file. Throws an Arabic
     * [IllegalArgumentException] describing the problem when the
     * file is malformed; callers must not delete anything then.
     */
    fun parseOrThrow(text: String): BackupData {
        fun fail(reason: String): Nothing = throw IllegalArgumentException(
            trf(
                "ملف النسخة الاحتياطية غير صالح: %s — لم يتم حذف أي بيانات",
                reason
            )
        )
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            fail(tr("الملف ليس JSON صالحاً"))
        }
        if (root.optString("format") != FORMAT) {
            fail(tr("ليس نسخة احتياطية من CASHIER"))
        }
        if (!root.has("version")) fail(tr("رقم إصدار النسخة مفقود"))
        val version = root.optInt("version", -1)
        if (version < 1 || version > FORMAT_VERSION) {
            fail(trf("إصدار نسخة غير مدعوم (%s)", version))
        }
        val coreKeys = listOf(
            "products", "customers", "sales", "saleItems", "expenses",
            "payments", "returns", "returnItems", "shifts",
            "cashMovements", "currencies"
        )
        val v2Keys = listOf(
            "variants", "addons", "promoCodes", "suppliers", "purchases",
            "purchaseItems", "supplierPayments", "heldCarts",
            "heldCartItems", "auditLog"
        )
        val v3Keys = listOf("stocktakes", "stocktakeItems")
        val requiredKeys = when {
            version >= 3 -> coreKeys + v2Keys + v3Keys
            version >= 2 -> coreKeys + v2Keys
            else -> coreKeys
        }
        for (key in requiredKeys) {
            if (root.optJSONArray(key) == null) {
                fail(trf("قسم «%s» مفقود أو غير صالح", key))
            }
        }
        if (root.optJSONObject("settings") == null) {
            fail(tr("قسم الإعدادات مفقود أو غير صالح"))
        }
        fun objects(key: String): List<JSONObject> {
            val array = root.optJSONArray(key) ?: return emptyList()
            return (0 until array.length()).map { index ->
                array.optJSONObject(index)
                    ?: fail(trf("عنصر غير صالح في قسم «%s»", key))
            }
        }
        fun JSONObject.longOrNull(key: String): Long? =
            if (!has(key) || isNull(key)) null else optLong(key)

        val data = BackupData(
            products = objects("products").map { o ->
                Product(
                    id = o.optLong("id"), name = o.optString("name"),
                    barcode = o.optString("barcode"),
                    category = o.optString("category"),
                    costMinor = o.optLong("costMinor"),
                    priceMinor = o.optLong("priceMinor"),
                    stock = o.optInt("stock"),
                    lowStockThreshold = o.optInt("lowStockThreshold", 5),
                    soldByWeight = o.optBoolean("soldByWeight"),
                    scaleCode = o.optString("scaleCode"),
                    expiryDate = o.longOrNull("expiryDate")
                )
            },
            customers = objects("customers").map { o ->
                Customer(
                    id = o.optLong("id"), name = o.optString("name"),
                    phone = o.optString("phone"), note = o.optString("note"),
                    loyaltyPoints = o.optLong("loyaltyPoints")
                )
            },
            sales = objects("sales").map { o ->
                Sale(
                    id = o.optLong("id"),
                    customerId = o.longOrNull("customerId"),
                    paymentMethod = o.optString("paymentMethod", "cash"),
                    subtotalMinor = o.optLong("subtotalMinor"),
                    discountMinor = o.optLong("discountMinor"),
                    totalMinor = o.optLong("totalMinor"),
                    paidMinor = o.optLong("paidMinor"),
                    cashPaidMinor = o.optLong("cashPaidMinor"),
                    transferPaidMinor = o.optLong("transferPaidMinor"),
                    creditMinor = o.optLong("creditMinor"),
                    shiftId = o.longOrNull("shiftId"),
                    currencyCode = o.optString("currencyCode", "SDG"),
                    soldByName = o.optString("soldByName"),
                    promoCode = o.optString("promoCode"),
                    promoDiscountMinor = o.optLong("promoDiscountMinor"),
                    loyaltyDiscountMinor = o.optLong("loyaltyDiscountMinor"),
                    loyaltyPointsRedeemed =
                        o.optLong("loyaltyPointsRedeemed"),
                    loyaltyPointsEarned = o.optLong("loyaltyPointsEarned"),
                    voided = o.optBoolean("voided"),
                    createdAt = o.optLong("createdAt")
                )
            },
            saleItems = objects("saleItems").map { o ->
                SaleItem(
                    id = o.optLong("id"), saleId = o.optLong("saleId"),
                    productId = o.optLong("productId"),
                    productName = o.optString("productName"),
                    priceMinor = o.optLong("priceMinor"),
                    costMinor = o.optLong("costMinor"),
                    quantity = o.optInt("quantity", 1),
                    variantId = o.longOrNull("variantId"),
                    variantName = o.optString("variantName"),
                    addonsText = o.optString("addonsText"),
                    weightGrams = o.optInt("weightGrams")
                )
            },
            expenses = objects("expenses").map { o ->
                Expense(
                    id = o.optLong("id"), title = o.optString("title"),
                    category = o.optString("category"),
                    amountMinor = o.optLong("amountMinor"),
                    note = o.optString("note"),
                    createdByName = o.optString("createdByName"),
                    createdAt = o.optLong("createdAt"),
                    method = o.optString("method", "cash")
                )
            },
            payments = objects("payments").map { o ->
                Payment(
                    id = o.optLong("id"),
                    customerId = o.optLong("customerId"),
                    amountMinor = o.optLong("amountMinor"),
                    method = o.optString("method", "cash"),
                    recordedByName = o.optString("recordedByName"),
                    note = o.optString("note"),
                    createdAt = o.optLong("createdAt")
                )
            },
            returns = objects("returns").map { o ->
                SaleReturn(
                    id = o.optLong("id"), saleId = o.optLong("saleId"),
                    customerId = o.longOrNull("customerId"),
                    totalMinor = o.optLong("totalMinor"),
                    refundMethod = o.optString("refundMethod", "cash"),
                    reason = o.optString("reason"),
                    createdByName = o.optString("createdByName"),
                    shiftId = o.longOrNull("shiftId"),
                    loyaltyPointsDeducted =
                        o.optLong("loyaltyPointsDeducted"),
                    loyaltyPointsRestored =
                        o.optLong("loyaltyPointsRestored"),
                    createdAt = o.optLong("createdAt")
                )
            },
            returnItems = objects("returnItems").map { o ->
                SaleReturnItem(
                    id = o.optLong("id"), returnId = o.optLong("returnId"),
                    saleItemId = o.optLong("saleItemId"),
                    productId = o.optLong("productId"),
                    productName = o.optString("productName"),
                    priceMinor = o.optLong("priceMinor"),
                    costMinor = o.optLong("costMinor"),
                    quantity = o.optInt("quantity", 1),
                    restocked = o.optBoolean("restocked", true)
                )
            },
            shifts = objects("shifts").map { o ->
                Shift(
                    id = o.optLong("id"), userUid = o.optString("userUid"),
                    userName = o.optString("userName"),
                    openingCashMinor = o.optLong("openingCashMinor"),
                    openedAt = o.optLong("openedAt"),
                    closedAt = o.longOrNull("closedAt"),
                    countedCashMinor = o.longOrNull("countedCashMinor"),
                    expectedCashMinor = o.longOrNull("expectedCashMinor"),
                    differenceMinor = o.longOrNull("differenceMinor"),
                    note = o.optString("note")
                )
            },
            cashMovements = objects("cashMovements").map { o ->
                CashMovement(
                    id = o.optLong("id"), shiftId = o.optLong("shiftId"),
                    type = o.optString("type", "in"),
                    amountMinor = o.optLong("amountMinor"),
                    reason = o.optString("reason"),
                    createdByName = o.optString("createdByName"),
                    createdAt = o.optLong("createdAt")
                )
            },
            variants = objects("variants").map { o ->
                ProductVariant(
                    id = o.optLong("id"),
                    productId = o.optLong("productId"),
                    name = o.optString("name"),
                    priceMinor = o.optLong("priceMinor"),
                    costMinor = o.optLong("costMinor"),
                    stock = o.optInt("stock"),
                    barcode = o.optString("barcode")
                )
            },
            addons = objects("addons").map { o ->
                ProductAddon(
                    id = o.optLong("id"),
                    productId = o.optLong("productId"),
                    name = o.optString("name"),
                    priceMinor = o.optLong("priceMinor"),
                    active = o.optBoolean("active", true)
                )
            },
            promoCodes = objects("promoCodes").map { o ->
                PromoCode(
                    id = o.optLong("id"), code = o.optString("code"),
                    type = o.optString("type", "percent"),
                    value = o.optLong("value"),
                    minTotalMinor = o.optLong("minTotalMinor"),
                    expiryAt = o.optLong("expiryAt"),
                    usageLimit = o.optInt("usageLimit"),
                    usedCount = o.optInt("usedCount"),
                    active = o.optBoolean("active", true)
                )
            },
            suppliers = objects("suppliers").map { o ->
                Supplier(
                    id = o.optLong("id"), name = o.optString("name"),
                    phone = o.optString("phone"), note = o.optString("note")
                )
            },
            purchases = objects("purchases").map { o ->
                Purchase(
                    id = o.optLong("id"),
                    supplierId = o.optLong("supplierId"),
                    totalMinor = o.optLong("totalMinor"),
                    paidMinor = o.optLong("paidMinor"),
                    paidMethod = o.optString("paidMethod", "cash"),
                    note = o.optString("note"),
                    createdByName = o.optString("createdByName"),
                    createdAt = o.optLong("createdAt")
                )
            },
            purchaseItems = objects("purchaseItems").map { o ->
                PurchaseItem(
                    id = o.optLong("id"),
                    purchaseId = o.optLong("purchaseId"),
                    productId = o.optLong("productId"),
                    productName = o.optString("productName"),
                    costMinor = o.optLong("costMinor"),
                    quantity = o.optInt("quantity")
                )
            },
            supplierPayments = objects("supplierPayments").map { o ->
                SupplierPayment(
                    id = o.optLong("id"),
                    supplierId = o.optLong("supplierId"),
                    amountMinor = o.optLong("amountMinor"),
                    method = o.optString("method", "cash"),
                    note = o.optString("note"),
                    recordedByName = o.optString("recordedByName"),
                    createdAt = o.optLong("createdAt")
                )
            },
            heldCarts = objects("heldCarts").map { o ->
                HeldCart(
                    id = o.optLong("id"), label = o.optString("label"),
                    customerId = o.longOrNull("customerId"),
                    discountMinor = o.optLong("discountMinor"),
                    createdByName = o.optString("createdByName"),
                    createdAt = o.optLong("createdAt")
                )
            },
            heldCartItems = objects("heldCartItems").map { o ->
                HeldCartItem(
                    id = o.optLong("id"),
                    heldCartId = o.optLong("heldCartId"),
                    productId = o.optLong("productId"),
                    quantity = o.optInt("quantity", 1)
                )
            },
            auditLog = objects("auditLog").map { o ->
                AuditLogEntry(
                    id = o.optLong("id"),
                    userName = o.optString("userName"),
                    action = o.optString("action"),
                    details = o.optString("details"),
                    createdAt = o.optLong("createdAt")
                )
            },
            stocktakes = objects("stocktakes").map { o ->
                Stocktake(
                    id = o.optLong("id"),
                    createdByName = o.optString("createdByName"),
                    note = o.optString("note"),
                    createdAt = o.optLong("createdAt"),
                    appliedAt = o.longOrNull("appliedAt"),
                    appliedByName = o.optString("appliedByName")
                )
            },
            stocktakeItems = objects("stocktakeItems").map { o ->
                StocktakeItem(
                    id = o.optLong("id"),
                    stocktakeId = o.optLong("stocktakeId"),
                    productId = o.optLong("productId"),
                    productName = o.optString("productName"),
                    expectedQty = o.optInt("expectedQty"),
                    countedQty = o.optInt("countedQty")
                )
            },
            currencies = objects("currencies").map { o ->
                CurrencyRate(
                    code = o.optString("code"), nameAr = o.optString("nameAr"),
                    symbol = o.optString("symbol"),
                    digits = o.optInt("digits", 2),
                    rateMicros = o.optLong("rateMicros", 1_000_000L),
                    isBase = o.optBoolean("isBase"),
                    sortOrder = o.optInt("sortOrder")
                )
            },
            settings = root.optJSONObject("settings")?.let { obj ->
                obj.keys().asSequence().associateWith { obj.optString(it) }
            } ?: emptyMap(),
            shopLogoBase64 = root.optString("shopLogoBase64")
                .takeIf { it.isNotBlank() }
        )
        BackupValidator.validate(data)
        return data
    }
}
