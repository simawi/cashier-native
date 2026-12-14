package com.moaz.cashier.ui

import java.util.Currency
import java.util.Locale

/** World currencies (ISO 4217 via Android/Java) grouped by region, and
 * world languages (ISO 639) each named in its own language. */
object WorldCatalog {
    data class CurrencyOption(val code: String, val name: String, val symbol: String, val nameAr: String, val symbolAr: String, val digits: Int, val region: String)
    data class LanguageOption(val code: String, val nativeName: String, val englishName: String)

    private val arab = setOf("SDG","EGP","SAR","AED","QAR","KWD","BHD","OMR","JOD","LBP","SYP","IQD","YER","LYD","TND","DZD","MAD","MRO","MRU","SOS","DJF","KMF")
    private val africa = setOf("ZAR","NGN","KES","GHS","ETB","TZS","UGX","RWF","ZMW","AOA","MZN","XOF","XAF","MAD","DZD","TND","LYD","EGP","SDG","SSP","ERN","BWP","NAD","MUR","SCR","KMF","DJF","SOS","MGA","MWK","ZWL","SZL","LSL","GMD","GNF","LRD","SLL","CVE","STN","MRU")
    private val europe = setOf("EUR","GBP","CHF","SEK","NOK","DKK","PLN","CZK","HUF","RON","BGN","HRK","RSD","UAH","RUB","BYN","MDL","ALL","MKD","BAM","ISK","TRY","GEL","AMD","AZN")
    private val asia = setOf("JPY","CNY","INR","PKR","BDT","LKR","NPR","IDR","MYR","SGD","THB","VND","PHP","KRW","TWD","HKD","MOP","MMK","KHR","LAK","BND","KZT","UZS","TJS","KGS","TMT","AFN","IRR","MNT","BTN","MVR")

    fun regionOf(code: String): String = when {
        code in arab -> "arab"
        code in africa -> "africa"
        code in europe -> "europe"
        code in asia -> "asia"
        else -> "other"
    }

    private val baseCurrencies: List<CurrencyOption> by lazy {
        val ar = Locale.forLanguageTag("ar")
        Currency.getAvailableCurrencies()
            .filter { it.defaultFractionDigits >= 0 }
            .map { c ->
                CurrencyOption(c.currencyCode, c.getDisplayName(ar), c.getSymbol(ar),
                    c.getDisplayName(ar), c.getSymbol(ar),
                    c.defaultFractionDigits.coerceIn(0, 3), regionOf(c.currencyCode))
            }
            .distinctBy { it.code }
            .sortedWith(compareBy({ it.region }, { it.code }))
    }

    /** Names/symbols in the UI language; nameAr/symbolAr stay Arabic for storage. */
    val currencies: List<CurrencyOption>
        get() = if (AppLanguage.isArabic) baseCurrencies else baseCurrencies.map { opt ->
            try {
                val c = Currency.getInstance(opt.code)
                opt.copy(name = c.getDisplayName(Locale.ENGLISH), symbol = c.getSymbol(Locale.ENGLISH))
            } catch (e: Exception) { opt }
        }

    /**
     * Arabic varieties named in Arabic itself. Android often has no
     * native display name for these codes and falls back to English
     * ("Algerian Arabic"), which broke the "each language in its own
     * language" rule and hid that they apply the Arabic UI.
     */
    private val arabicVarieties: Map<String, Pair<String, String>> = mapOf(
        "ar" to ("العربية" to "Arabic"),
        "arb" to ("العربية الفصحى" to "Standard Arabic"),
        "abv" to ("العربية البحرانية" to "Baharna Arabic"),
        "acm" to ("العربية العراقية" to "Mesopotamian Arabic"),
        "acw" to ("العربية الحجازية" to "Hijazi Arabic"),
        "acx" to ("العربية العُمانية" to "Omani Arabic"),
        "adf" to ("العربية الظفارية" to "Dhofari Arabic"),
        "aec" to ("العربية الصعيدية" to "Saidi Arabic"),
        "afb" to ("العربية الخليجية" to "Gulf Arabic"),
        "ajp" to ("العربية الشامية الجنوبية" to "South Levantine Arabic"),
        "apc" to ("العربية الشامية الشمالية" to "North Levantine Arabic"),
        "apd" to ("العربية السودانية" to "Sudanese Arabic"),
        "arq" to ("العربية الجزائرية" to "Algerian Arabic"),
        "ars" to ("العربية النجدية" to "Najdi Arabic"),
        "ary" to ("العربية المغربية" to "Moroccan Arabic"),
        "arz" to ("العربية المصرية" to "Egyptian Arabic"),
        "auz" to ("العربية الأوزبكية" to "Uzbeki Arabic"),
        "avl" to ("العربية البدوية الشرقية" to "Eastern Egyptian Bedawi Arabic"),
        "ayh" to ("العربية الحضرمية" to "Hadrami Arabic"),
        "ayl" to ("العربية الليبية" to "Libyan Arabic"),
        "ayn" to ("العربية الصنعانية" to "Sanaani Arabic"),
        "ayp" to ("العربية الشامية الشمالية العراقية" to "North Mesopotamian Arabic"),
        "bbz" to ("العربية الكريولية البابالية" to "Babalia Creole Arabic"),
        "pga" to ("العربية الكريولية السودانية" to "Sudanese Creole Arabic"),
        "shu" to ("العربية التشادية" to "Chadian Arabic"),
        "ssh" to ("العربية الشحية" to "Shihhi Arabic")
    )

    val languages: List<LanguageOption> by lazy {
        val fromSystem = Locale.getISOLanguages().mapNotNull { code ->
            val loc = Locale.forLanguageTag(code)
            val native = loc.getDisplayLanguage(loc)
            if (native.isBlank() || native == code) null
            else LanguageOption(code, native.replaceFirstChar { it.titlecase(loc) },
                loc.getDisplayLanguage(Locale.ENGLISH))
        }
        // Arabic varieties are always present with Arabic native names,
        // even when the device ISO list omits a dialect code.
        val arabic = arabicVarieties.map { (code, names) ->
            LanguageOption(code, names.first, names.second)
        }
        (arabic + fromSystem)
            .distinctBy { it.code }
            .sortedBy { it.englishName.lowercase() }
    }
}
