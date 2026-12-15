package com.moaz.cashier.ui

/**
 * Voice-command parsing (v1.14.7): pure Kotlin, no Android types, so
 * it is unit-testable. Speech recognition itself lives in
 * ui/components/VoiceControl.kt; this file only turns the recognised
 * Arabic/English text into an action the app already knows how to do.
 *
 * Safety rule: a voice command only *opens* a screen or *prefills* a
 * form. Nothing financial is ever saved from speech alone — the user
 * reviews the filled form and presses save himself.
 */

enum class VoiceAction {
    NEW_SALE,
    ADD_PRODUCT,
    ADD_CUSTOMER,
    NEW_EXPENSE,
    CALCULATOR,
    SALES_HISTORY,
    STOCKTAKE,
    SHIFT,
    ACCOUNTING,
    PRODUCTS,
    CUSTOMERS,
    EXPENSES,
    REPORTS,
    HOME,
    SETTINGS
}

/** Prefilled expense fields extracted from speech, for review. */
data class ExpenseVoiceDraft(
    val title: String = "",
    val amountText: String = "",
    val category: String = "",
    val method: String = "cash" // "cash" | "transfer"
)

data class ParsedVoiceCommand(
    val action: VoiceAction,
    /** Accounting section tab 0..6, or -1 to keep the current one. */
    val accountingTab: Int = -1,
    /** Accounting module 0..6 inside the modules tab, or -1. */
    val accountingModule: Int = -1,
    /** Open the manual journal-entry dialog inside accounting. */
    val openManualEntry: Boolean = false,
    val expenseDraft: ExpenseVoiceDraft? = null
)

/**
 * Normalises Arabic/English speech text for matching: Arabic-Indic
 * digits become Western, diacritics/tatweel are dropped, and common
 * letter variants (إ أ آ ة ى ؤ ئ) fold to one form, so «مصروفات
 * جديدة» and «مصروفات جديده» match the same keyword.
 */
fun normalizeVoiceText(raw: String): String {
    val sb = StringBuilder(raw.length)
    for (ch in raw.lowercase()) {
        sb.append(
            when (ch) {
                in '٠'..'٩' -> '0' + (ch - '٠')
                in '۰'..'۹' -> '0' + (ch - '۰')
                'إ', 'أ', 'آ', 'ٱ' -> 'ا'
                'ة' -> 'ه'
                'ى', 'ئ' -> 'ي'
                'ؤ' -> 'و'
                'ـ' -> continue
                in 'ً'..'ٟ', 'ٰ' -> continue
                else -> ch
            }
        )
    }
    return sb.toString()
        .replace(Regex("""(?<=\d)[,،](?=\d{3}\b)"""), "") // 5,000 -> 5000
        .replace(Regex("""[،؛.!؟?;:()\[\]"'«»]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
}

/**
 * Whole-word phrase match (so «سجل المبيعات» never matches «بيع»),
 * tolerating the Arabic prefixes ال / و / وال on spoken words
 * («الحاسبة» matches «حاسبة», «والصندوق» matches «الصندوق»).
 */
private fun String.has(vararg phrases: String): Boolean {
    val tokens = split(' ').filter { it.isNotEmpty() }
    fun tokenMatches(spoken: String, keyword: String): Boolean =
        spoken == keyword || spoken == "ال$keyword" ||
            spoken == "و$keyword" || spoken == "وال$keyword"
    return phrases.any { phrase ->
        val words = normalizeVoiceText(phrase).split(' ')
            .filter { it.isNotEmpty() }
        words.isNotEmpty() && tokens.indices.any { start ->
            start + words.size <= tokens.size &&
                words.indices.all { i -> tokenMatches(tokens[start + i], words[i]) }
        }
    }
}

/**
 * Parses one recognised utterance into a command, or null when it
 * matches nothing the app can open. Order matters: specific phrases
 * (accounting modules, «مصروف جديد») are checked before generic ones
 * («المصروفات», «المحاسبة»).
 */
fun parseVoiceCommand(raw: String): ParsedVoiceCommand? {
    val text = normalizeVoiceText(raw)
    if (text.isBlank()) return null

    // --- Expenses: «مصروف جديد إيجار 5000» prefills the form;
    // a bare «المصروفات» just opens the list. ---
    if (text.has("مصروف", "مصروفات", "expense", "expenses")) {
        // «مصروف إيجار» (a category, no «جديد») also opens the new
        // expense form prefilled; a bare «المصروفات» opens the list.
        val hasCategory = expenseCategories.any { (keys, _) ->
            keys.any { text.has(it) }
        }
        val wantsNew = text.has(
            "جديد", "جديده", "سجل", "تسجيل", "اضف", "اضافه", "انشاء",
            "new", "add", "create", "record"
        ) || extractAmount(text) != null || hasCategory
        return if (wantsNew) {
            ParsedVoiceCommand(
                VoiceAction.NEW_EXPENSE,
                expenseDraft = parseExpenseVoiceDraft(raw)
            )
        } else {
            ParsedVoiceCommand(VoiceAction.EXPENSES)
        }
    }

    // --- Accounting modules (tab 6) before generic accounting. ---
    fun module(m: Int) = ParsedVoiceCommand(
        VoiceAction.ACCOUNTING, accountingTab = 6, accountingModule = m
    )
    when {
        text.has("الذكاء المالي", "ذكاء مالي", "finance ai", "financial intelligence") ->
            return module(5)
        text.has("اصول", "اهلاك", "assets", "depreciation") -> return module(0)
        text.has("رواتب", "payroll", "salaries") -> return module(1)
        text.has("ضرائب", "ضريبه", "taxes", "tax") -> return module(2)
        text.has("موازنات", "موازنه", "مراكز التكلفه", "budgets", "cost centers", "cost centres") ->
            return module(3)
        text.has("فترات ماليه", "فتره ماليه", "سنه ماليه", "fiscal periods", "fiscal period") ->
            return module(4)
        text.has("زكاة", "zakat") -> return module(6)
        text.has("قيد يدوي", "manual entry", "manual journal") ->
            return ParsedVoiceCommand(
                VoiceAction.ACCOUNTING, accountingTab = 1, openManualEntry = true
            )
        text.has("شجره الحسابات", "الحسابات", "chart of accounts", "accounts") ->
            return ParsedVoiceCommand(VoiceAction.ACCOUNTING, accountingTab = 0)
        text.has("قيود يوميه", "القيود", "journal", "journals") ->
            return ParsedVoiceCommand(VoiceAction.ACCOUNTING, accountingTab = 1)
        text.has("استاذ", "ledger") ->
            return ParsedVoiceCommand(VoiceAction.ACCOUNTING, accountingTab = 2)
        text.has("ميزان مراجعه", "ميزان المراجعه", "trial balance") ->
            return ParsedVoiceCommand(VoiceAction.ACCOUNTING, accountingTab = 3)
        text.has("قائمه الدخل", "income statement") ->
            return ParsedVoiceCommand(VoiceAction.ACCOUNTING, accountingTab = 4)
        text.has("ميزانيه", "balance sheet") ->
            return ParsedVoiceCommand(VoiceAction.ACCOUNTING, accountingTab = 5)
        text.has("وحدات", "modules") ->
            return ParsedVoiceCommand(VoiceAction.ACCOUNTING, accountingTab = 6)
        text.has("محاسبه", "accounting") ->
            return ParsedVoiceCommand(VoiceAction.ACCOUNTING)
    }

    // --- Quick actions and main sections. ---
    return when {
        text.has(
            "بيع جديد", "فاتوره جديده", "عمليه بيع", "new sale", "start sale",
            "بيع", "الكاشير", "cashier", "pos"
        ) -> ParsedVoiceCommand(VoiceAction.NEW_SALE)
        text.has("حاسبه", "calculator") ->
            ParsedVoiceCommand(VoiceAction.CALCULATOR)
        text.has(
            "فواتير ومرتجعات", "الفواتير والمرتجعات", "فواتير", "مرتجعات",
            "سجل المبيعات", "invoices", "returns", "sales history"
        ) -> ParsedVoiceCommand(VoiceAction.SALES_HISTORY)
        text.has(
            "منتج جديد", "اضافه منتج", "اضف منتج", "new product", "add product"
        ) -> ParsedVoiceCommand(VoiceAction.ADD_PRODUCT)
        text.has(
            "عميل جديد", "اضافه عميل", "اضف عميل", "new customer", "add customer"
        ) -> ParsedVoiceCommand(VoiceAction.ADD_CUSTOMER)
        text.has("جرد", "stocktake", "stock count", "inventory count") ->
            ParsedVoiceCommand(VoiceAction.STOCKTAKE)
        text.has("ورديه", "الصندوق", "shift", "cash drawer") ->
            ParsedVoiceCommand(VoiceAction.SHIFT)
        text.has("منتجات", "المخزون", "products", "inventory") ->
            ParsedVoiceCommand(VoiceAction.PRODUCTS)
        text.has("عملاء", "customers") ->
            ParsedVoiceCommand(VoiceAction.CUSTOMERS)
        text.has("تقارير", "reports") ->
            ParsedVoiceCommand(VoiceAction.REPORTS)
        text.has("اعدادات", "settings") ->
            ParsedVoiceCommand(VoiceAction.SETTINGS)
        text.has("رئيسيه", "home", "dashboard") ->
            ParsedVoiceCommand(VoiceAction.HOME)
        else -> null
    }
}

private val amountRegex = Regex("""\d+(?:\.\d+)?""")

/** First numeric amount in normalised text, digits or Arabic words. */
internal fun extractAmount(normalized: String): String? {
    amountRegex.find(normalized)?.let { return it.value }
    return parseArabicAmountWords(normalized)
}

private val arabicOnes = mapOf(
    "واحد" to 1, "احد" to 1, "اثنين" to 2, "اتنين" to 2, "ثلاثه" to 3,
    "اربعه" to 4, "خمسه" to 5, "سته" to 6, "سبعه" to 7, "ثمانيه" to 8,
    "تسعه" to 9, "عشره" to 10, "احد عشر" to 11, "اثنا عشر" to 12
)
private val arabicTens = mapOf(
    "عشرين" to 20, "ثلاثين" to 30, "اربعين" to 40, "خمسين" to 50,
    "ستين" to 60, "سبعين" to 70, "ثمانين" to 80, "تسعين" to 90
)
private val arabicHundreds = mapOf(
    "ميه" to 100, "مئه" to 100, "مائه" to 100, "مائتين" to 200,
    "ميتين" to 200, "ثلاثمئه" to 300, "اربعمئه" to 400, "خمسمئه" to 500,
    "ستمئه" to 600, "سبعمئه" to 700, "ثمانمئه" to 800, "تسعمئه" to 900
)

/**
 * «خمسة آلاف» -> "5000", «ألفين وخمسمية»-style phrases included.
 * Only fires when a scale word (مية/ألف/مليون) is present, so a
 * stray «واحد» in a title never becomes an amount.
 */
internal fun parseArabicAmountWords(normalized: String): String? {
    val tokens = normalized.split(' ').map { it.removePrefix("و") }
    if (tokens.none { it in arabicHundreds || it in setOf("الف", "الفين", "الاف", "مليون") }) {
        return null
    }
    var total = 0L
    var current = 0L
    var seen = false
    for (token in tokens) {
        when {
            token in arabicOnes -> { current += arabicOnes.getValue(token); seen = true }
            token in arabicTens -> { current += arabicTens.getValue(token); seen = true }
            token in arabicHundreds -> { current += arabicHundreds.getValue(token); seen = true }
            token == "الف" -> { total += (if (current == 0L) 1 else current) * 1_000; current = 0; seen = true }
            token == "الفين" -> { total += 2_000; seen = true }
            token == "الاف" -> { total += (if (current == 0L) 1 else current) * 1_000; current = 0; seen = true }
            token == "مليون" -> { total += (if (current == 0L) 1 else current) * 1_000_000; current = 0; seen = true }
        }
    }
    val value = total + current
    return if (seen && value > 0) value.toString() else null
}

// Spoken keyword -> (Arabic category, English category).
private val expenseCategories = listOf(
    listOf("ايجار") to ("إيجار" to "Rent"),
    listOf("كهرباء", "electricity") to ("كهرباء" to "Electricity"),
    listOf("مياه", "ماء", "water") to ("مياه" to "Water"),
    listOf("نقل", "مواصلات", "transport") to ("نقل" to "Transport"),
    listOf("وقود", "بنزين", "fuel") to ("وقود" to "Fuel"),
    listOf("صيانه", "maintenance") to ("صيانة" to "Maintenance"),
    listOf("انترنت", "internet") to ("إنترنت" to "Internet"),
    listOf("اتصالات", "هاتف", "phone") to ("اتصالات" to "Phone"),
    listOf("رواتب", "راتب", "salary", "salaries") to ("رواتب" to "Salaries"),
    listOf("تسويق", "اعلان", "marketing") to ("تسويق" to "Marketing"),
    listOf("ضريبه", "ضرائب", "tax") to ("ضرائب" to "Taxes"),
    listOf("مشتريات", "بضاعه", "purchases") to ("مشتريات" to "Purchases")
)

// Words stripped from the spoken title: the command itself, payment
// method, currency names and filler around the amount.
private val expenseFillerWords = setOf(
    "مصروف", "مصروفات", "جديد", "جديده", "سجل", "تسجيل", "اضف", "اضافه",
    "انشاء", "افتح", "بمبلغ", "مبلغ", "قيمته", "قيمه", "بسعر", "ثمنه",
    "نقدا", "نقدي", "كاش", "تحويل", "بالتحويل", "بنك", "بالبنك", "بنكي", "بالحساب",
    "جنيه", "جنيهات", "دولار", "ريال", "درهم", "دينار", "سوداني",
    "expense", "expenses", "new", "add", "create", "record", "open",
    "amount", "for", "of", "cash", "transfer", "bank", "pounds",
    "dollars", "sdg", "usd"
)

/**
 * Extracts title / amount / category / payment method from speech
 * like «مصروف جديد إيجار المحل 5000 تحويل» or "new expense rent
 * 5000 transfer". The original wording is kept for the title; only
 * matching uses the normalised form.
 */
fun parseExpenseVoiceDraft(raw: String): ExpenseVoiceDraft {
    val normalized = normalizeVoiceText(raw)
    val amount = extractAmount(normalized) ?: ""
    val method = if (
        normalized.has("تحويل", "بالتحويل", "بنك", "بالبنك", "transfer", "bank")
    ) "transfer" else "cash"

    val english = raw.none { it in '؀'..'ۿ' }
    val category = expenseCategories.firstOrNull { (keys, _) ->
        keys.any { normalized.has(it) }
    }?.second?.let { if (english) it.second else it.first } ?: ""

    val amountTokens = amountRegex.findAll(normalized).map { it.value }.toSet()
    val amountWords = if (amountTokens.isEmpty() && amount.isNotEmpty()) {
        arabicOnes.keys + arabicTens.keys + arabicHundreds.keys +
            setOf("الف", "الفين", "الاف", "مليون")
    } else {
        emptySet()
    }
    val title = raw.split(Regex("""\s+"""))
        .map { it.trim('،', ',', '.', '؛', ';') }
        .filter { token ->
            val n = normalizeVoiceText(token)
            n.isNotEmpty() &&
                n !in expenseFillerWords &&
                n.removePrefix("و") !in amountWords &&
                n !in amountTokens &&
                amountRegex.matchEntire(n) == null
        }
        .joinToString(" ")
        .trim()

    return ExpenseVoiceDraft(
        title = title.ifBlank { category },
        amountText = amount,
        category = category,
        method = method
    )
}
