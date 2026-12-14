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

    /** Language of the device itself, e.g. "ar" or "en". */
    fun deviceLanguage(): String =
        java.util.Locale.getDefault().language.ifBlank { ARABIC }

    /** Saved setting -> effective language ("auto" follows device). */
    fun resolve(setting: String): String =
        if (setting == AUTO) deviceLanguage() else setting

    var current by mutableStateOf(deviceLanguage())

    val isArabic: Boolean get() = current == ARABIC
    val isRtl: Boolean get() = current in setOf("ar","fa","ur","he","ps","sd","ug","yi","dv","ckb")
}

/** Translates an Arabic UI string to the current app language. */
fun tr(arabic: String): String =
    if (AppLanguage.isArabic) arabic else Translations.en[arabic] ?: arabic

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
