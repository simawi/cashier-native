package com.moaz.cashier

import com.moaz.cashier.data.BackupData
import com.moaz.cashier.data.BackupValidator
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.ProductVariant
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import org.junit.Assert.assertThrows
import org.junit.Test

/** JVM unit tests for backup validation (pure logic, no Android deps). */
class BackupValidatorTest {

    private fun validData(): BackupData = BackupData(
        products = listOf(
            Product(
                id = 1, name = "سكر", barcode = "1001",
                costMinor = 90_000, priceMinor = 120_000, stock = 10
            )
        ),
        customers = emptyList(),
        sales = listOf(
            Sale(
                id = 1, subtotalMinor = 120_000, totalMinor = 120_000,
                paidMinor = 120_000, cashPaidMinor = 120_000
            )
        ),
        saleItems = listOf(
            SaleItem(
                id = 1, saleId = 1, productId = 1, productName = "سكر",
                priceMinor = 120_000, costMinor = 90_000, quantity = 1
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
                code = "SDG", nameAr = "جنيه سوداني", symbol = "ج.س",
                digits = 2, rateMicros = 1_000_000L, isBase = true
            )
        ),
        settings = mapOf("shop_name" to "محلي"),
        variants = listOf(
            ProductVariant(id = 1, productId = 1, name = "كبير")
        )
    )

    @Test
    fun validate_acceptsWellFormedBackup() {
        BackupValidator.validate(validData())
    }

    @Test
    fun validate_rejectsDuplicateIds() {
        val data = validData().copy(
            products = validData().products + Product(id = 1, name = "أرز")
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validate(data)
        }
    }

    @Test
    fun validate_rejectsNonPositiveId() {
        val data = validData().copy(
            products = listOf(Product(id = 0, name = "سكر"))
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validate(data)
        }
    }

    @Test
    fun validate_rejectsNegativeMoney() {
        val data = validData().copy(
            products = listOf(
                Product(id = 1, name = "سكر", priceMinor = -1)
            )
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validate(data)
        }
    }

    @Test
    fun validate_rejectsBrokenReference() {
        val data = validData().copy(
            variants = listOf(
                ProductVariant(id = 1, productId = 99, name = "كبير")
            )
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validate(data)
        }
    }

    @Test
    fun validate_rejectsMissingBaseCurrency() {
        val data = validData().copy(
            currencies = listOf(
                CurrencyRate(
                    code = "SDG", nameAr = "جنيه", symbol = "ج.س",
                    isBase = false
                )
            )
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validate(data)
        }
    }
}
