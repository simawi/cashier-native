package com.moaz.cashier.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * App language (v1.5.0): Arabic (default, RTL) or English (LTR).
 *
 * UI strings are written in Arabic in code and passed through [tr]/[trf];
 * when English is selected they are looked up in [Translations]. The same
 * table is mirrored into res/values/strings.xml (Arabic) and
 * res/values-en/strings.xml (English). [current] is Compose state, so
 * switching language recomposes the whole UI instantly — no restart.
 * Non-composable callers (ViewModel messages, auth errors) can use [tr]
 * too; it simply reads the current value.
 */
object AppLanguage {
    const val ARABIC = "ar"
    const val ENGLISH = "en"
    const val AUTO = "auto"

    /**
     * Every Arabic variety in the language picker (ISO 639-3) plus the
     * generic codes. Selecting any of these must apply the Arabic
     * translation and RTL immediately — never fall back to English
     * just because the code is not exactly "ar" (e.g. Algerian "arq",
     * Sudanese "apd", Egyptian "arz").
     */
    val arabicCodes: Set<String> = setOf(
        "ar", "ara", "arb", // generic / Standard Arabic
        "abv", "acm", "acw", "acx", "adf", "aec", "afb", "ajp",
        "apc", "apd", "arq", "ars", "ary", "arz", "auz", "avl",
        "ayh", "ayl", "ayn", "ayp", "bbz", "pga", "shu", "ssh"
    )

    private val rtlCodes: Set<String> = arabicCodes + setOf(
        "fa", "fas", "per", "ur", "urd", "he", "heb", "iw", "ps", "pus",
        "sd", "snd", "ug", "uig", "yi", "yid", "dv", "div", "ckb",
        "prs", "bal", "brh", "kas", "ks", "mzn", "lrc", "azb"
    )

    /** "ar_SD" / "ARQ" / "ar-EG" -> "ar" / "arq" / "ar". */
    fun normalize(code: String): String =
        code.trim().lowercase(java.util.Locale.US)
            .replace('_', '-')
            .substringBefore('-')
            .ifBlank { ARABIC }

    fun isArabicCode(code: String): Boolean = normalize(code) in arabicCodes

    /**
     * Language of the device itself. Reads the *system* configuration
     * (not Locale.getDefault(), which an app locale can override), so
     * "Automatic" follows the phone: any Arabic system language, in
     * any regional/dialect form, opens the app in Arabic RTL.
     */
    fun deviceLanguage(): String {
        val system = try {
            val config = android.content.res.Resources.getSystem().configuration
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                config.locales.takeIf { !it.isEmpty }?.get(0)
            } else {
                @Suppress("DEPRECATION") config.locale
            }
        } catch (e: Exception) {
            null
        }
        val tag = system?.toLanguageTag()?.takeIf { it.isNotBlank() && it != "und" }
            ?: system?.language?.takeIf { it.isNotBlank() }
            ?: java.util.Locale.getDefault().toLanguageTag()
        return normalize(tag)
    }

    /** Saved setting -> effective language ("auto" follows device). */
    fun resolve(setting: String): String =
        if (setting.trim().lowercase(java.util.Locale.US) == AUTO) deviceLanguage()
        else normalize(setting)

    var current by mutableStateOf(deviceLanguage())

    val isArabic: Boolean get() = isArabicCode(current)
    val isRtl: Boolean get() = normalize(current) in rtlCodes
}

/**
 * Core-UI translations for major languages (v1.12.12). Arabic and
 * English are complete; these cover the main interface (navigation,
 * POS, settings, common actions) in 12 more languages, and any
 * string not yet translated falls back to English — stated honestly
 * in Settings, never claimed complete.
 */
fun coreTranslations(code: String): Map<String, String>? = when (code) {
    "fr" -> UiTranslationsA.fr
    "es" -> UiTranslationsA.es
    "pt" -> UiTranslationsA.pt
    "de" -> UiTranslationsA.de
    "tr" -> UiTranslationsB.tr
    "ur" -> UiTranslationsB.ur
    "fa" -> UiTranslationsB.fa
    "hi" -> UiTranslationsB.hi
    "zh" -> UiTranslationsC.zh
    "ru" -> UiTranslationsC.ru
    "am" -> UiTranslationsC.am
    "sw" -> UiTranslationsC.sw
    else -> null
}

/** Translates an Arabic UI string to the current app language. */
fun tr(arabic: String): String {
    if (AppLanguage.isArabic) return arabic
    val code = AppLanguage.normalize(AppLanguage.current)
    if (code != AppLanguage.ENGLISH) {
        coreTranslations(code)?.get(arabic)?.let { return it }
    }
    return Translations.en[arabic] ?: arabic
}

/**
 * Translates an Arabic format string. The Arabic source uses %s
 * placeholders in order; the English translation may reorder them with
 * %1$s, %2$s … — both are filled from [args].
 */
/**
 * Translates a repository/importer message. Plain Arabic keys go
 * through [tr]; templated messages are encoded by the data layer as
 * "Arabic %s key\u0001arg1\u0001arg2" (the data layer has no UI
 * language) and are decoded here through [trf], so e.g. a duplicate
 * barcode error is fully translated including its argument slot.
 */
fun trRepo(message: String): String {
    val parts = message.split('\u0001')
    return if (parts.size > 1) {
        trf(parts[0], *parts.drop(1).toTypedArray())
    } else {
        tr(message)
    }
}

fun trf(arabicFormat: String, vararg args: Any?): String {
    val format = tr(arabicFormat)
    if (args.isEmpty()) return format
    return try {
        // Normalize plain %s to positional so both locales behave alike.
        var index = 0
        val positional = Regex("%s").replace(format) { "%${++index}\$s" }
        String.format(
            java.util.Locale.US,
            positional,
            *args.map { it?.toString() ?: "" }.toTypedArray()
        )
    } catch (e: Exception) {
        format
    }
}

/** Currency name in the UI language (Arabic, else English — the two full translations). */
fun com.moaz.cashier.money.CurrencyInfo.displayName(): String {
    if (AppLanguage.isArabic && nameAr.isNotBlank()) return nameAr
    return try {
        java.util.Currency.getInstance(code)
            .getDisplayName(java.util.Locale.ENGLISH)
    } catch (e: Exception) { nameAr.ifBlank { code } }
}

/** Currency symbol in the UI language; stored symbol is the Arabic one. */
fun com.moaz.cashier.money.CurrencyInfo.displaySymbol(): String {
    if (AppLanguage.isArabic) return symbol
    return try {
        java.util.Currency.getInstance(code).getSymbol(java.util.Locale.ENGLISH)
    } catch (e: Exception) { code }
}

/**
 * Shop name for display: the untouched default «محلي» follows the app
 * language; a custom shop name is shown exactly as the owner typed it.
 */
fun displayShopName(name: String): String =
    if (name.trim() == "محلي") tr("محلي") else name
