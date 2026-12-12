package com.moaz.cashier.money

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Core money & currencies system.
 *
 * ALL money in the app is stored as [Long] minor units (piasters / cents /
 * halalas ...). There is no floating-point money anywhere: entities, DAOs,
 * repository, ViewModel and UI all pass minor units around, and this file is
 * the single place that converts between minor units and display text.
 *
 * Rounding rules (documented once, applied everywhere):
 *  - Parsing user input rounds half-up to the currency's minor unit
 *    (e.g. "1.005" SDG with 2 digits -> 101 piasters).
 *  - Currency conversion rounds half-up to the target minor unit.
 *  - Sale totals/discounts/change are exact integer arithmetic, no rounding.
 *
 * Exchange rates: [CurrencyInfo.rateMicros] is how many MAJOR units of the
 * base currency one MAJOR unit of this currency is worth, multiplied by
 * [MoneyMath.RATE_SCALE] (1_000_000) so rates also avoid floating point.
 * Example: base SDG, 1 USD = 11,000 SDG -> rateMicros = 11_000_000_000.
 * The base currency itself always has rateMicros = RATE_SCALE (1.0).
 */
data class CurrencyInfo(
    val code: String,
    val nameAr: String,
    val symbol: String,
    /** Minor-unit decimal digits: 2 = 100 piasters per pound, 0 = no fraction. */
    val digits: Int,
    /** Base-currency major units per 1 major unit of this currency, x1e6. */
    val rateMicros: Long,
    val isBase: Boolean = false
) {
    companion object {
        /** Fallback used before the currencies table has loaded. */
        val SDG = CurrencyInfo(
            code = "SDG",
            nameAr = "جنيه سوداني",
            symbol = "ج.س",
            digits = 2,
            rateMicros = MoneyMath.RATE_SCALE,
            isBase = true
        )
    }
}

object MoneyMath {

    const val RATE_SCALE: Long = 1_000_000L

    /** 10^digits — minor units per one major unit. */
    fun minorPerMajor(digits: Int): Long {
        var result = 1L
        repeat(digits.coerceIn(0, 6)) { result *= 10L }
        return result
    }

    /**
     * Parses user-typed money text into minor units, or null if invalid.
     * Accepts Arabic-Indic digits (٠١٢٣), Arabic decimal separator (٫),
     * thousands separators ("," or "٬") and surrounding spaces.
     * Extra decimals are rounded half-up to the minor unit.
     */
    fun parse(text: String, digits: Int): Long? {
        val normalized = normalizeDigits(text.trim())
            .replace(",", "")
            .replace("٬", "")
            .replace(" ", "")
            .replace("٫", ".")
        if (normalized.isEmpty()) return null
        val value = try {
            BigDecimal(normalized)
        } catch (e: NumberFormatException) {
            return null
        }
        return try {
            value.setScale(digits.coerceIn(0, 6), RoundingMode.HALF_UP)
                .movePointRight(digits.coerceIn(0, 6))
                .longValueExact()
        } catch (e: ArithmeticException) {
            null
        }
    }

    /** Formats minor units with thousands grouping and the currency symbol. */
    fun format(minor: Long, currency: CurrencyInfo): String =
        formatPlain(minor, currency.digits) + " " + currency.symbol

    /**
     * Formats minor units without a symbol (for editable text fields).
     * Whole amounts show no decimals ("1,200"); fractions are shown with
     * trailing zeros trimmed ("1,200.5" for 120050 piasters at 2 digits).
     */
    fun formatPlain(minor: Long, digits: Int): String {
        val safeDigits = digits.coerceIn(0, 6)
        val negative = minor < 0
        val abs = if (negative) -minor else minor
        val perMajor = minorPerMajor(safeDigits)
        val major = abs / perMajor
        val fraction = abs % perMajor
        val grouped = groupThousands(major)
        val body = if (safeDigits == 0 || fraction == 0L) {
            grouped
        } else {
            val fracText = fraction.toString()
                .padStart(safeDigits, '0')
                .trimEnd('0')
            "$grouped.$fracText"
        }
        return if (negative) "-$body" else body
    }

    /**
     * Converts minor units between currencies through the base currency:
     *   minorTo = minorFrom * rateFrom * 10^digitsTo
     *             / (10^digitsFrom * rateTo)
     * computed exactly with BigDecimal and rounded half-up.
     * A non-positive target rate (misconfiguration) returns the input
     * unchanged instead of crashing; rates are validated in Settings.
     */
    fun convert(minor: Long, from: CurrencyInfo, to: CurrencyInfo): Long {
        if (from.code == to.code) return minor
        if (to.rateMicros <= 0L || from.rateMicros <= 0L) return minor
        val numerator = BigDecimal(minor)
            .multiply(BigDecimal(from.rateMicros))
            .multiply(BigDecimal(minorPerMajor(to.digits)))
        val denominator = BigDecimal(minorPerMajor(from.digits))
            .multiply(BigDecimal(to.rateMicros))
        return numerator.divide(denominator, 0, RoundingMode.HALF_UP).toLong()
    }

    /** Parses an exchange-rate text ("11000", "2933.33") into rateMicros. */
    fun rateToMicros(text: String): Long? {
        val normalized = normalizeDigits(text.trim())
            .replace(",", "")
            .replace("٬", "")
            .replace(" ", "")
            .replace("٫", ".")
        if (normalized.isEmpty()) return null
        val value = try {
            BigDecimal(normalized)
        } catch (e: NumberFormatException) {
            return null
        }
        if (value.signum() <= 0) return null
        return try {
            value.movePointRight(6)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (e: ArithmeticException) {
            null
        }
    }

    /** Renders rateMicros back to an editable decimal text. */
    fun microsToRateText(rateMicros: Long): String {
        val whole = rateMicros / RATE_SCALE
        val fraction = rateMicros % RATE_SCALE
        if (fraction == 0L) return whole.toString()
        val fracText = fraction.toString().padStart(6, '0').trimEnd('0')
        return "$whole.$fracText"
    }

    /**
     * Recomputes every rate relative to a new base currency. Used when the
     * manager changes the base currency in Settings. Historical stored
     * amounts are NOT converted (see README) — only the rates change.
     */
    fun rebaseRates(
        currencies: List<CurrencyInfo>,
        newBaseCode: String
    ): List<CurrencyInfo> {
        val newBase = currencies.firstOrNull { it.code == newBaseCode } ?: return currencies
        if (newBase.rateMicros <= 0L) return currencies
        return currencies.map { currency ->
            val newRate = BigDecimal(currency.rateMicros)
                .multiply(BigDecimal(RATE_SCALE))
                .divide(BigDecimal(newBase.rateMicros), 0, RoundingMode.HALF_UP)
                .toLong()
                .coerceAtLeast(1L)
            currency.copy(
                rateMicros = if (currency.code == newBaseCode) RATE_SCALE else newRate,
                isBase = currency.code == newBaseCode
            )
        }
    }

    private fun groupThousands(value: Long): String {
        val text = value.toString()
        if (text.length <= 3) return text
        val sb = StringBuilder()
        var count = 0
        for (i in text.length - 1 downTo 0) {
            sb.append(text[i])
            count++
            if (count == 3 && i > 0) {
                sb.append(',')
                count = 0
            }
        }
        return sb.reverse().toString()
    }

    private fun normalizeDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(
                when (ch) {
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    else -> ch
                }
            )
        }
        return sb.toString()
    }
}
