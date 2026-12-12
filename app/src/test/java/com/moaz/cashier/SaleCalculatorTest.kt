package com.moaz.cashier

import com.moaz.cashier.money.SaleCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

/** JVM unit tests for core sale logic in minor units. */
class SaleCalculatorTest {

    @Test
    fun lineTotal_andSubtotal() {
        assertEquals(240_000L, SaleCalculator.lineTotal(120_000L, 2))
        val subtotal = SaleCalculator.subtotal(
            listOf(120_000L to 2, 100_000L to 3, 50_000L to 1)
        )
        assertEquals(590_000L, subtotal)
        assertEquals(0L, SaleCalculator.subtotal(emptyList()))
    }

    @Test
    fun total_appliesDiscount() {
        assertEquals(540_000L, SaleCalculator.total(590_000L, 50_000L))
        assertEquals(590_000L, SaleCalculator.total(590_000L, 0L))
    }

    @Test
    fun total_discountClampedNeverNegative() {
        // Discount larger than subtotal -> total 0, never negative.
        assertEquals(0L, SaleCalculator.total(100_000L, 150_000L))
        // Negative discount is treated as 0.
        assertEquals(100_000L, SaleCalculator.total(100_000L, -5_000L))
    }

    @Test
    fun change_exactAndOverpaid() {
        assertEquals(0L, SaleCalculator.change(540_000L, 540_000L))
        assertEquals(60_000L, SaleCalculator.change(600_000L, 540_000L))
        // Underpaid -> no change (never negative).
        assertEquals(0L, SaleCalculator.change(500_000L, 540_000L))
    }

    @Test
    fun remaining_creditSale() {
        assertEquals(540_000L, SaleCalculator.remaining(540_000L, 0L))
        assertEquals(240_000L, SaleCalculator.remaining(540_000L, 300_000L))
        assertEquals(0L, SaleCalculator.remaining(540_000L, 600_000L))
    }

    @Test
    fun debtAfterPayment_partialAndOverpay() {
        assertEquals(340_000L, SaleCalculator.debtAfterPayment(540_000L, 200_000L))
        assertEquals(0L, SaleCalculator.debtAfterPayment(540_000L, 540_000L))
        // Overpayment never creates negative debt.
        assertEquals(0L, SaleCalculator.debtAfterPayment(540_000L, 700_000L))
        assertEquals(540_000L, SaleCalculator.debtAfterPayment(540_000L, 0L))
    }

    @Test
    fun profit_priceMinusCostTimesQuantity() {
        val profit = SaleCalculator.profit(
            listOf(
                Triple(120_000L, 90_000L, 2),   // +60,000
                Triple(100_000L, 70_000L, 3),   // +90,000
                Triple(50_000L, 60_000L, 1)     // -10,000 (sold below cost)
            )
        )
        assertEquals(140_000L, profit)
    }

    @Test
    fun proportionalAmount_reflectsDiscountAndPromo() {
        // No discount: full list price back.
        assertEquals(
            50_000L,
            SaleCalculator.proportionalAmount(50_000L, 100_000L, 100_000L)
        )
        // 20% total discount: refund 80% of list price.
        assertEquals(
            40_000L,
            SaleCalculator.proportionalAmount(50_000L, 80_000L, 100_000L)
        )
        // 100% discount: nothing was paid, nothing refunded.
        assertEquals(
            0L,
            SaleCalculator.proportionalAmount(50_000L, 0L, 100_000L)
        )
        // Half-up rounding: 1 * 1 / 2 -> 1.
        assertEquals(
            1L,
            SaleCalculator.proportionalAmount(1L, 1L, 2L)
        )
    }

    @Test
    fun promoDiscount_percentFixedAndCaps() {
        // 10% of 100,000 = 10,000.
        assertEquals(
            10_000L,
            SaleCalculator.promoDiscount("percent", 1000L, 100_000L, 0L)
        )
        // Fixed 5,000 after a 97,000 manual discount caps at 3,000.
        assertEquals(
            3_000L,
            SaleCalculator.promoDiscount("fixed", 5_000L, 100_000L, 97_000L)
        )
        // Half-up only, no double rounding: 10% of 150 = 15 exactly,
        // and 10% of 155 = 15.5 -> 16.
        assertEquals(
            15L,
            SaleCalculator.promoDiscount("percent", 1000L, 150L, 0L)
        )
        assertEquals(
            16L,
            SaleCalculator.promoDiscount("percent", 1000L, 155L, 0L)
        )
        // Unknown type / non-positive value grant nothing.
        assertEquals(
            0L,
            SaleCalculator.promoDiscount("bogus", 5_000L, 100_000L, 0L)
        )
        assertEquals(
            0L,
            SaleCalculator.promoDiscount("percent", 0L, 100_000L, 0L)
        )
    }

    @Test
    fun fullSaleScenario_cashWithDiscountAndChange() {
        // 2x sugar (1,200) + 3x tea (1,000), discount 100, paid 5,000 SDG.
        val subtotal = SaleCalculator.subtotal(
            listOf(120_000L to 2, 100_000L to 3)
        )
        val total = SaleCalculator.total(subtotal, 10_000L)
        val change = SaleCalculator.change(500_000L, total)
        assertEquals(540_000L, subtotal)
        assertEquals(530_000L, total)
        assertEquals(0L, change) // paid 5,000 < total 5,300
        assertEquals(30_000L, SaleCalculator.remaining(total, 500_000L))
    }
}
