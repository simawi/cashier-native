package com.moaz.cashier

import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.AppLanguage
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** JVM unit tests for precise minor-unit money handling (no Android deps). */
class MoneyTest {

    private var previousLanguage: String = AppLanguage.current

    @Before
    fun useArabicForArabicCurrencyAssertions() {
        previousLanguage = AppLanguage.current
        AppLanguage.current = AppLanguage.ARABIC
    }

    @After
    fun restoreLanguage() {
        AppLanguage.current = previousLanguage
    }

    private val sdg = CurrencyInfo.SDG
    private val usd = CurrencyInfo(
        code = "USD", nameAr = "دولار أمريكي", symbol = "$",
        digits = 2, rateMicros = 11_000_000_000L // 1 USD = 11,000 SDG
    )
    private val zeroDigit = CurrencyInfo(
        code = "XXX", nameAr = "اختبار", symbol = "X",
        digits = 0, rateMicros = MoneyMath.RATE_SCALE
    )

    @Test
    fun parse_wholeAmount() {
        assertEquals(120_000L, MoneyMath.parse("1200", 2))
        assertEquals(0L, MoneyMath.parse("0", 2))
    }

    @Test
    fun parse_decimalsAndGrouping() {
        assertEquals(120_050L, MoneyMath.parse("1200.5", 2))
        assertEquals(120_055L, MoneyMath.parse("1,200.55", 2))
        assertEquals(99L, MoneyMath.parse("0.99", 2))
    }

    @Test
    fun parse_arabicDigitsAndSeparator() {
        assertEquals(120_050L, MoneyMath.parse("١٢٠٠٫٥", 2))
        assertEquals(500L, MoneyMath.parse("٥", 2))
    }

    @Test
    fun parse_roundsHalfUpToMinorUnit() {
        // 1.005 SDG -> 101 piasters (half-up, documented rule).
        assertEquals(101L, MoneyMath.parse("1.005", 2))
        assertEquals(100L, MoneyMath.parse("1.004", 2))
    }

    @Test
    fun parse_invalidReturnsNull() {
        assertNull(MoneyMath.parse("", 2))
        assertNull(MoneyMath.parse("abc", 2))
        assertNull(MoneyMath.parse("1.2.3", 2))
        assertNull(MoneyMath.parse("-", 2))
    }

    @Test
    fun parse_zeroDigitCurrency() {
        assertEquals(1500L, MoneyMath.parse("1500", 0))
        assertEquals(1501L, MoneyMath.parse("1500.5", 0))
    }

    @Test
    fun format_wholeAmountHasNoDecimals() {
        assertEquals("1,200 ج.س", MoneyMath.format(120_000L, sdg))
        assertEquals("0 ج.س", MoneyMath.format(0L, sdg))
        assertEquals("1,000,000 ج.س", MoneyMath.format(100_000_000L, sdg))
    }

    @Test
    fun format_fractionTrimmed() {
        assertEquals("1,200.5 ج.س", MoneyMath.format(120_050L, sdg))
        assertEquals("0.99 ج.س", MoneyMath.format(99L, sdg))
        assertEquals("0.05 ج.س", MoneyMath.format(5L, sdg))
    }

    @Test
    fun format_negativeAndZeroDigit() {
        assertEquals("-250 ج.س", MoneyMath.format(-25_000L, sdg))
        assertEquals("1,500 X", MoneyMath.format(1500L, zeroDigit))
    }

    @Test
    fun formatPlain_roundTripsWithParse() {
        val values = listOf(0L, 5L, 99L, 120_000L, 120_050L, 123_456_789L)
        for (value in values) {
            assertEquals(value, MoneyMath.parse(MoneyMath.formatPlain(value, 2), 2))
        }
    }

    @Test
    fun convert_sdgToUsd() {
        // 11,000 SDG = $1.00 at the seeded rate.
        assertEquals(100L, MoneyMath.convert(1_100_000L, sdg, usd))
        // 5,500 SDG = $0.50.
        assertEquals(50L, MoneyMath.convert(550_000L, sdg, usd))
    }

    @Test
    fun convert_usdToSdg() {
        assertEquals(1_100_000L, MoneyMath.convert(100L, usd, sdg))
        assertEquals(11_000_000L, MoneyMath.convert(1_000L, usd, sdg))
    }

    @Test
    fun convert_sameCurrencyIsIdentity() {
        assertEquals(123_456L, MoneyMath.convert(123_456L, sdg, sdg))
    }

    @Test
    fun convert_roundsHalfUp() {
        // 5,500 piasters = 55 SDG = $0.005 -> 1 cent (half-up).
        assertEquals(1L, MoneyMath.convert(5_500L, sdg, usd))
        // 1 piaster is far below one cent -> 0.
        assertEquals(0L, MoneyMath.convert(1L, sdg, usd))
    }

    @Test
    fun rate_parseAndRender() {
        assertEquals(11_000_000_000L, MoneyMath.rateToMicros("11000"))
        assertEquals(2_933_330_000L, MoneyMath.rateToMicros("2933.33"))
        assertEquals("11000", MoneyMath.microsToRateText(11_000_000_000L))
        assertEquals("2933.33", MoneyMath.microsToRateText(2_933_330_000L))
        assertNull(MoneyMath.rateToMicros("0"))
        assertNull(MoneyMath.rateToMicros("-5"))
        assertNull(MoneyMath.rateToMicros("abc"))
    }

    @Test
    fun parse_rejectsNegativeAndExponential() {
        assertNull(MoneyMath.parse("-5", 2))
        assertNull(MoneyMath.parse("-0.01", 2))
        assertNull(MoneyMath.parse("+5", 2))
        assertNull(MoneyMath.parse("1e3", 2))
        assertNull(MoneyMath.parse("1E3", 2))
        assertNull(MoneyMath.rateToMicros("1e3"))
    }

    @Test
    fun formatPlain_longMinValue() {
        // -Long.MIN_VALUE overflows; formatting must not wrap around.
        assertEquals(
            "-92,233,720,368,547,758.08",
            MoneyMath.formatPlain(Long.MIN_VALUE, 2)
        )
        assertEquals(
            "-9,223,372,036,854,775,808",
            MoneyMath.formatPlain(Long.MIN_VALUE, 0)
        )
    }

    @Test
    fun convert_overflowClamps() {
        val huge = CurrencyInfo(
            code = "HUG", nameAr = "ضخم", symbol = "H",
            digits = 2, rateMicros = Long.MAX_VALUE
        )
        assertEquals(
            Long.MAX_VALUE,
            MoneyMath.convert(Long.MAX_VALUE, huge, sdg)
        )
        assertEquals(
            Long.MIN_VALUE,
            MoneyMath.convert(Long.MIN_VALUE, huge, sdg)
        )
    }

    @Test
    fun rebaseRates_newBaseBecomesOne() {
        val rebased = MoneyMath.rebaseRates(listOf(sdg, usd), "USD")
        val newUsd = rebased.first { it.code == "USD" }
        val newSdg = rebased.first { it.code == "SDG" }
        assertEquals(MoneyMath.RATE_SCALE, newUsd.rateMicros)
        assertEquals(true, newUsd.isBase)
        assertEquals(false, newSdg.isBase)
        // 1 SDG = 1/11000 USD -> rateMicros = 1e6/11000 = 91 (rounded).
        assertEquals(91L, newSdg.rateMicros)
    }
}
