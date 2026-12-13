package com.moaz.cashier.util

/**
 * Decoding of scale (weighed-goods) barcodes, v1.9.0.
 *
 * Retail scales print EAN-13 style labels:
 *
 *     prefix (2) + itemCode (codeLength) + value (rest) + check digit (1)
 *
 * Example with the defaults (prefixes 20/21/22, codeLength 5,
 * valueType "weight", decimals 3):
 *     20 00123 01250 7   -> itemCode "00123", 1.250 kg = 1250 g
 *
 * In "price" mode the value is the amount in major units with
 * [ScaleConfig.decimals] decimal digits (set decimals = 2 for the usual
 * piasters/cents): 20 00123 01250 7 -> 12.50 major = 1250 minor units.
 *
 * The check digit is stripped but not verified: scanners already
 * validate it, and some scales print a placeholder. The item code is
 * returned exactly as printed, including leading zeros, so it can be
 * matched against Product.scaleCode (try the zero-stripped form too if
 * the shop entered codes without leading zeros).
 */
data class ScaleConfig(
    val enabled: Boolean = false,
    val prefixes: List<String> = listOf("20", "21", "22"),
    val codeLength: Int = 5,
    /** "weight" | "price" */
    val valueType: String = "weight",
    val decimals: Int = 3,
    /**
     * Minor units per major unit of the BASE currency (100 for 2-digit
     * currencies, 1 for 0-digit, 1000 for 3-digit). Price-mode labels
     * embed a major-unit amount, so this factor — not a hard-coded
     * 100 — converts it to minor units. Callers should pass
     * MoneyMath.minorPerMajor(baseCurrency.digits).
     */
    val minorPerMajor: Long = 100L
)

data class ScaleDecoded(
    val itemCode: String,
    /** Weighed amount in grams; 0 in price mode. */
    val weightGrams: Int,
    /** Embedded amount in minor units in price mode; null in weight mode. */
    val embeddedPriceMinor: Long?
)

object ScaleBarcode {

    /**
     * Decodes [barcode] under [config], or returns null when scale
     * barcodes are disabled or the code does not match the configured
     * layout (wrong prefix, non-digits, too short/long for a value).
     */
    fun decode(barcode: String, config: ScaleConfig): ScaleDecoded? {
        if (!config.enabled) return null
        val code = normalizeDigits(barcode.trim())
        if (code.isEmpty() || !code.all { it.isDigit() }) return null
        // Security (v1.10.21): verify EAN-13 check digit so a
        // fabricated typed scale code is rejected.
        if (code.length == 13) {
            var sum = 0
            for (i in 0 until 12) {
                val d = code[i] - '0'
                sum += if (i % 2 == 0) d else d * 3
            }
            if ((10 - sum % 10) % 10 != code[12] - '0') return null
        }

        // Longest configured prefix wins so shops can use 1-3 digit
        // prefixes; the standard setup uses 2-digit prefixes.
        val prefix = config.prefixes
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.all { ch -> ch.isDigit() } }
            .filter { code.startsWith(it) }
            .maxByOrNull { it.length }
            ?: return null

        val codeLength = config.codeLength.coerceIn(1, 10)
        // Layout: prefix + itemCode + value (>= 1 digit) + check digit.
        val valueLength = code.length - prefix.length - codeLength - 1
        if (valueLength < 1) return null

        val itemCode = code.substring(
            prefix.length, prefix.length + codeLength
        )
        val valueText = code.substring(
            prefix.length + codeLength, code.length - 1
        )
        // Absurdly long values would overflow the scaling below.
        if (valueText.trimStart('0').length > 12) return null
        val value = valueText.toLongOrNull() ?: return null
        val decimals = config.decimals.coerceIn(0, 6)

        return if (config.valueType == "price") {
            // value = major units with `decimals` digits -> minor
            // units of the base currency, rounded half-up.
            val minor = scaleValue(
                value,
                numerator = config.minorPerMajor.coerceIn(1L, 1_000_000L),
                decimals
            )
            ScaleDecoded(
                itemCode = itemCode,
                weightGrams = 0,
                embeddedPriceMinor = minor
            )
        } else {
            // value = kg with `decimals` digits -> grams, rounded half-up.
            val grams = scaleValue(value, numerator = 1000L, decimals)
            ScaleDecoded(
                itemCode = itemCode,
                weightGrams = grams.coerceIn(0L, Int.MAX_VALUE.toLong())
                    .toInt(),
                embeddedPriceMinor = null
            )
        }
    }

    /** value * numerator / 10^decimals, rounded half-up, exact Long math. */
    private fun scaleValue(value: Long, numerator: Long, decimals: Int): Long {
        var divisor = 1L
        repeat(decimals) { divisor *= 10L }
        return (value * numerator + divisor / 2) / divisor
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
