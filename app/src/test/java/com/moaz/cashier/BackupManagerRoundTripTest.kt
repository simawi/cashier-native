package com.moaz.cashier

import com.moaz.cashier.data.BackupData
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.util.BackupManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the actual JSON serialization boundary used by backup export and
 * restore parsing. This does not replace Room/database restore integration
 * tests; it protects the versioned interchange format itself.
 */
class BackupManagerRoundTripTest {

    private fun snapshot(): BackupData = BackupData(
        products = listOf(
            Product(
                id = 1,
                name = "سكر",
                barcode = "1001",
                category = "مواد غذائية",
                costMinor = 90_000L,
                priceMinor = 120_000L,
                stock = 10,
                lowStockThreshold = 2
            )
        ),
        customers = emptyList(),
        sales = listOf(
            Sale(
                id = 1,
                subtotalMinor = 120_000L,
                totalMinor = 120_000L,
                paidMinor = 70_000L,
                cashPaidMinor = 70_000L,
                creditMinor = 50_000L,
                currencyCode = "SDG",
                soldByName = "موظف"
            )
        ),
        saleItems = listOf(
            SaleItem(
                id = 1,
                saleId = 1,
                productId = 1,
                productName = "سكر",
                priceMinor = 120_000L,
                costMinor = 90_000L,
                quantity = 1
            )
        ),
        expenses = emptyList(),
        payments = emptyList(),
        returns = emptyList(),
        returnItems = emptyList(),
        shifts = emptyList(),
        cashMovements = emptyList(),
        currencies = listOf(
            CurrencyRate(
                code = "SDG",
                nameAr = "جنيه سوداني",
                symbol = "ج.س",
                digits = 2,
                rateMicros = 1_000_000L,
                isBase = true
            )
        ),
        settings = mapOf("shop_name" to "متجر الاختبار")
    )

    @Test
    fun exportThenParse_preservesFinancialAndShopData() {
        val original = snapshot()

        val json = BackupManager.export(original, "متجر الاختبار")
        val restored = BackupManager.parseOrThrow(json)

        assertEquals(BackupManager.FORMAT_VERSION, 3)
        assertEquals(original.products, restored.products)
        assertEquals(original.sales, restored.sales)
        assertEquals(original.saleItems, restored.saleItems)
        assertEquals(original.currencies, restored.currencies)
        assertEquals(original.settings, restored.settings)
        assertEquals("متجر الاختبار", org.json.JSONObject(json).getString("shopName"))
    }

    @Test
    fun exportThenParse_preservesNullableAndEmptyFields() {
        val original = snapshot().copy(
            products = snapshot().products.map { it.copy(expiryDate = null) },
            sales = snapshot().sales.map { it.copy(customerId = null, shiftId = null) },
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
}
