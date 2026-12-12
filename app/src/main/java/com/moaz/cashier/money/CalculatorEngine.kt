package com.moaz.cashier.money

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure calculator arithmetic (v1.10.15), BigDecimal-based so money
 * figures never pick up floating-point error. Immediate-execution
 * model: [accumulator] `pendingOp` [entry]. Percent follows shop
 * convention: `200 + 10% = 220`, `200 × 10% = 20`, bare `50% = 0.5`.
 */
object CalculatorEngine {

    /** Applies [op] (+ - × ÷) or returns null on divide-by-zero. */
    fun apply(
        accumulator: BigDecimal,
        op: String,
        entry: BigDecimal
    ): BigDecimal? = when (op) {
        "+" -> accumulator.add(entry)
        "-" -> accumulator.subtract(entry)
        "×" -> accumulator.multiply(entry)
        "÷" -> if (entry.signum() == 0) {
            null
        } else {
            accumulator.divide(entry, 10, RoundingMode.HALF_UP)
        }
        else -> entry
    }

    /**
     * Value of [entry]% in context: with a pending + or - it is that
     * percent OF the accumulator; otherwise entry / 100.
     */
    fun percentValue(
        accumulator: BigDecimal?,
        pendingOp: String?,
        entry: BigDecimal
    ): BigDecimal {
        val hundredth = entry.divide(BigDecimal(100))
        return if (accumulator != null &&
            (pendingOp == "+" || pendingOp == "-")
        ) {
            accumulator.multiply(hundredth)
        } else {
            hundredth
        }
    }

    /** Plain display text: no exponent, no trailing zeros, capped. */
    fun format(value: BigDecimal): String {
        val stripped = value.stripTrailingZeros()
        val plain = stripped.toPlainString()
        return if (plain.length > 24) {
            value.setScale(6, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString()
        } else {
            plain
        }
    }

    /** Parses an entry string, or null when it is not a number yet. */
    fun parse(entry: String): BigDecimal? =
        entry.takeIf { it.isNotBlank() && it != "-" && it != "." }
            ?.let {
                try {
                    BigDecimal(it)
                } catch (e: NumberFormatException) {
                    null
                }
            }
}
