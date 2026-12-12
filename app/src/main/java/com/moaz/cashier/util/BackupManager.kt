package com.moaz.cashier.util

import com.moaz.cashier.data.BackupData
import com.moaz.cashier.data.CashMovement
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Expense
import com.moaz.cashier.data.Payment
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.data.SaleReturn
import com.moaz.cashier.data.SaleReturnItem
import com.moaz.cashier.data.Shift
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full shop backup as one JSON file (v1.6.0). Money stays in minor units.
 * User account mappings are NOT included (they are device-local Firebase
 * links); restoring never touches who can sign in.
 */
object BackupManager {

    const val FORMAT = "cashier-by-mz-backup"
    const val FORMAT_VERSION = 1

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
                    .put("lowStockThreshold", p.lowStockThreshold))
            }
        })
        root.put("customers", JSONArray().apply {
            data.customers.forEach { c ->
                put(JSONObject()
                    .put("id", c.id).put("name", c.name)
                    .put("phone", c.phone).put("note", c.note))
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
                    .put("quantity", i.quantity))
            }
        })
        root.put("expenses", JSONArray().apply {
            data.expenses.forEach { e ->
                put(JSONObject()
                    .put("id", e.id).put("title", e.title)
                    .put("category", e.category)
                    .put("amountMinor", e.amountMinor)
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
        return root.toString(2)
    }

    /** Parses a backup file; null when it is not a CASHIER by MZ backup. */
    fun parse(text: String): BackupData? {
        return try {
            val root = JSONObject(text)
            if (root.optString("format") != FORMAT) return null
            fun arr(key: String): JSONArray = root.optJSONArray(key) ?: JSONArray()
            fun objects(key: String): List<JSONObject> {
                val a = arr(key)
                return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
            }
            fun JSONObject.longOrNull(key: String): Long? =
                if (isNull(key)) null else optLong(key)
            BackupData(
                products = objects("products").map { o ->
                    Product(
                        id = o.optLong("id"), name = o.optString("name"),
                        barcode = o.optString("barcode"),
                        category = o.optString("category"),
                        costMinor = o.optLong("costMinor"),
                        priceMinor = o.optLong("priceMinor"),
                        stock = o.optInt("stock"),
                        lowStockThreshold = o.optInt("lowStockThreshold", 5)
                    )
                },
                customers = objects("customers").map { o ->
                    Customer(
                        id = o.optLong("id"), name = o.optString("name"),
                        phone = o.optString("phone"), note = o.optString("note")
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
                        quantity = o.optInt("quantity", 1)
                    )
                },
                expenses = objects("expenses").map { o ->
                    Expense(
                        id = o.optLong("id"), title = o.optString("title"),
                        category = o.optString("category"),
                        amountMinor = o.optLong("amountMinor"),
                        note = o.optString("note"),
                        createdByName = o.optString("createdByName"),
                        createdAt = o.optLong("createdAt")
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
                } ?: emptyMap()
            )
        } catch (e: Exception) {
            null
        }
    }
}
