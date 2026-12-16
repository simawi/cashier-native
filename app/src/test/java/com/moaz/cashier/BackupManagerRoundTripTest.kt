package com.moaz.cashier

import com.moaz.cashier.data.BackupData
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.util.BackupManager
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the versioned JSON boundary used by backup export and restore
 * parsing. Room/database restore integration tests remain a separate gate.
 */
class BackupManagerRoundTripTest {

    private fun snapshot(): BackupData = BackupData(
        products = listOf(
            Product(
                id = 1, name = "سكر", barcode = "1001",
                category = "مواد غذائية", costMinor = 90_000L,
                priceMinor = 120_000L, stock = 10, lowStockThreshold = 2
            )
        ),
        customers = emptyList(),
        sales = listOf(
            Sale(
                id = 1, subtotalMinor = 120_000L, totalMinor = 120_000L,
                paidMinor = 70_000L, cashPaidMinor = 70_000L,
                creditMinor = 50_000L, currencyCode = "SDG",
                soldByName = "موظف"
            )
        ),
        saleItems = listOf(
            SaleItem(
                id = 1, saleId = 1, productId = 1, productName = "سكر",
                priceMinor = 120_000L, costMinor = 90_000L, quantity = 1
            )
        ),
        expenses = emptyList(), payments = emptyList(),
        returns = emptyList(), returnItems = emptyList(),
        shifts = emptyList(), cashMovements = emptyList(),
        currencies = listOf(
            CurrencyRate(
                code = "SDG", nameAr = "جنيه سوداني", symbol = "ج.س",
                digits = 2, rateMicros = 1_000_000L, isBase = true
            )
        ),
        settings = mapOf("shop_name" to "متجر الاختبار")
    )

    @Test
    fun exportThenParse_preservesFinancialAndShopData() {
        val original = snapshot()
        val json = BackupManager.export(original, "متجر الاختبار")
        val restored = BackupManager.parseOrThrow(json)

        assertEquals(3, BackupManager.FORMAT_VERSION)
        assertEquals(original.products, restored.products)
        assertEquals(original.sales, restored.sales)
        assertEquals(original.saleItems, restored.saleItems)
        assertEquals(original.currencies, restored.currencies)
        assertEquals(original.settings, restored.settings)
        assertEquals("متجر الاختبار", JSONObject(json).getString("shopName"))
    }

    @Test
    fun exportThenParse_preservesNullableAndEmptyFields() {
        val original = snapshot().copy(
            products = snapshot().products.map { it.copy(expiryDate = null) },
            sales = snapshot().sales.map {
                it.copy(customerId = null, shiftId = null)
            },
            shopLogoBase64 = null
        )
        val restored = BackupManager.parseOrThrow(
            BackupManager.export(original, "متجر")
        )

        assertNull(restored.sales.single().customerId)
        assertNull(restored.sales.single().shiftId)
        assertNull(restored.products.single().expiryDate)
        assertTrue(restored.shopLogoBase64.isNullOrBlank())
    }

    @Test
    fun parseLegacyV1_backupDefaultsNewerSectionsToEmpty() {
        val root = JSONObject()
            .put("format", BackupManager.FORMAT)
            .put("version", 1)
        listOf(
            "products", "customers", "sales", "saleItems", "expenses",
            "payments", "returns", "returnItems", "shifts", "cashMovements"
        ).forEach { root.put(it, JSONArray()) }
        root.put(
            "currencies",
            JSONArray().put(
                JSONObject()
                    .put("code", "SDG")
                    .put("nameAr", "جنيه سوداني")
                    .put("symbol", "ج.س")
                    .put("digits", 2)
                    .put("rateMicros", 1_000_000L)
                    .put("isBase", true)
            )
        )
        root.put("settings", JSONObject().put("shop_name", "قديم"))

        val restored = BackupManager.parseOrThrow(root.toString())

        assertTrue(restored.variants.isEmpty())
        assertTrue(restored.suppliers.isEmpty())
        assertTrue(restored.stocktakes.isEmpty())
        assertEquals("قديم", restored.settings["shop_name"])
    }

    @Test
    fun parseOrThrow_rejectsTruncatedJson() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupManager.parseOrThrow("{\"format\":")
        }
    }
}
