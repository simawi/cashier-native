package com.moaz.cashier

import com.moaz.cashier.money.CalculatorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** JVM unit tests for the shop calculator arithmetic. */
class CalculatorEngineTest {

    @Test
    fun basicOperations() {
        assertEquals(
            "15",
            CalculatorEngine.format(
                CalculatorEngine.apply(BigDecimal(10), "+", BigDecimal(5))!!
            )
        )
        assertEquals(
            "5",
            CalculatorEngine.format(
                CalculatorEngine.apply(BigDecimal(10), "-", BigDecimal(5))!!
            )
        )
        assertEquals(
            "50",
            CalculatorEngine.format(
                CalculatorEngine.apply(BigDecimal(10), "×", BigDecimal(5))!!
            )
        )
        assertEquals(
            "2.5",
            CalculatorEngine.format(
                CalculatorEngine.apply(BigDecimal(10), "÷", BigDecimal(4))!!
            )
        )
        assertNull(
            CalculatorEngine.apply(BigDecimal(10), "÷", BigDecimal.ZERO)
        )
    }

    @Test
    fun percentShopConvention() {
        // 200 + 10% -> percent part is 20 (total 220).
        assertEquals(
            "20",
            CalculatorEngine.format(
                CalculatorEngine.percentValue(
                    BigDecimal(200), "+", BigDecimal(10)
                )
            )
        )
        // 200 × 10% -> 0.1 factor (total 20).
        assertEquals(
            "0.1",
            CalculatorEngine.format(
                CalculatorEngine.percentValue(
                    BigDecimal(200), "×", BigDecimal(10)
                )
            )
        )
        // Bare 50% -> 0.5.
        assertEquals(
            "0.5",
            CalculatorEngine.format(
                CalculatorEngine.percentValue(null, null, BigDecimal(50))
            )
        )
    }
}
