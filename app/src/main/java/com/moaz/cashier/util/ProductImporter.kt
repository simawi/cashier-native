package com.moaz.cashier.util

import android.util.Xml
import com.moaz.cashier.money.MoneyMath
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.util.zip.ZipInputStream

/** One product row parsed from an import file; money in minor units. */
data class ImportedProduct(
    val name: String,
    val priceMinor: Long = 0,
    val costMinor: Long = 0,
    val quantity: Int = 0,
    val barcode: String = "",
    val category: String = ""
)

/** Result of CashierRepository.importProducts. */
data class ImportReport(
    val added: Int,
    val updated: Int,
    val skipped: Int,
    val messages: List<String>
)

/**
 * Product import from CSV and XLSX files (v1.9.0).
 *
 * Headers are tolerant, Arabic or English, in any order:
 * الاسم/name, السعر/price, التكلفة/cost, الكمية/quantity/stock,
 * الباركود/barcode, التصنيف/category. A file without a recognisable
 * header row is read positionally in that same column order.
 * Money text is parsed with [MoneyMath.parse] using the base currency's
 * decimal digits ([digits], default 2 = SDG piasters).
 *
 * XLSX is parsed by hand with java.util.zip + XmlPullParser instead of
 * adding Apache POI: the format subset needed here (sharedStrings +
 * first worksheet) is small, and POI would add several MB to the APK
 * for one import screen. Inline strings and plain numeric cells are
 * handled; formulas read their cached value; styling/dates are ignored.
 */
object ProductImporter {

    private val NAME_HEADERS = setOf(
        "الاسم", "اسم المنتج", "المنتج", "name", "product", "product name"
    )
    private val PRICE_HEADERS = setOf(
        "السعر", "سعر البيع", "price", "selling price", "sale price"
    )
    private val COST_HEADERS = setOf(
        "التكلفة", "سعر التكلفة", "سعر الشراء", "cost", "purchase price"
    )
    private val QUANTITY_HEADERS = setOf(
        "الكمية", "المخزون", "quantity", "stock", "qty"
    )
    private val BARCODE_HEADERS = setOf(
        "الباركود", "الكود", "barcode", "code", "ean"
    )
    private val CATEGORY_HEADERS = setOf(
        "التصنيف", "الفئة", "القسم", "category", "group"
    )

    /** Ready-to-fill CSV template (BOM so Excel opens Arabic correctly). */
    fun templateCsv(): String =
        "\uFEFFالاسم,السعر,التكلفة,الكمية,الباركود,التصنيف\n" +
            "سكر 1 كيلو,1500,1200,50,629100100001,مواد غذائية\n" +
            "زيت طعام 1 لتر,3200,2800,30,629100100002,مواد غذائية\n"

    /**
     * Parses CSV text. Delimiter is auto-detected from the first line
     * (comma, semicolon or tab — Excel in Arabic locales exports ";").
     * Returns the products and human-readable row problems.
     */
    fun parseCsv(
        text: String,
        digits: Int = 2
    ): Pair<List<ImportedProduct>, List<String>> {
        val clean = text.removePrefix("\uFEFF")
        if (clean.isBlank()) {
            return emptyList<ImportedProduct>() to listOf("الملف فارغ")
        }
        val delimiter = detectDelimiter(clean.lineSequence().first())
        val rows = splitCsv(clean, delimiter)
        return rowsToProducts(rows, digits)
    }

    /**
     * Parses the first worksheet of an .xlsx file. Returns the products
     * and human-readable problems; an unreadable file yields an empty
     * list plus one error message instead of throwing.
     */
    fun parseXlsx(
        bytes: ByteArray,
        digits: Int = 2
    ): Pair<List<ImportedProduct>, List<String>> {
        return try {
            val entries = unzipEntries(bytes)
            val sharedStrings = entries["xl/sharedStrings.xml"]
                ?.let { parseSharedStrings(it) }
                ?: emptyList()
            val sheetName = selectSheet(entries)
                ?: return emptyList<ImportedProduct>() to
                    listOf("لا توجد ورقة عمل في ملف XLSX")
            val rows = parseSheet(entries.getValue(sheetName), sharedStrings)
            rowsToProducts(rows, digits)
        } catch (e: Throwable) {
            emptyList<ImportedProduct>() to
                listOf(
                    "تعذّرت قراءة ملف XLSX: %s\u0001" +
                        (e.message ?: "error")
                )
        }
    }

    // ---- shared row handling ----

    private fun rowsToProducts(
        rows: List<List<String>>,
        digits: Int
    ): Pair<List<ImportedProduct>, List<String>> {
        val messages = mutableListOf<String>()
        val nonEmpty = rows.filter { row -> row.any { it.isNotBlank() } }
        if (nonEmpty.isEmpty()) {
            return emptyList<ImportedProduct>() to listOf("لا توجد أسطر بيانات")
        }

        // Map header names to column indexes when a header row exists.
        val header = nonEmpty.first().map { normalizeHeader(it) }
        fun columnOf(aliases: Set<String>): Int {
            val normalized = aliases.map { normalizeHeader(it) }.toSet()
            return header.indexOfFirst { it in normalized }
        }
        val nameCol = columnOf(NAME_HEADERS)
        val hasHeader = nameCol >= 0 || columnOf(PRICE_HEADERS) >= 0
        val columns = if (hasHeader) {
            Columns(
                name = nameCol,
                price = columnOf(PRICE_HEADERS),
                cost = columnOf(COST_HEADERS),
                quantity = columnOf(QUANTITY_HEADERS),
                barcode = columnOf(BARCODE_HEADERS),
                category = columnOf(CATEGORY_HEADERS)
            )
        } else {
            messages.add(
                "لم يتم التعرف على سطر العناوين؛ قُرئت الأعمدة بالترتيب: الاسم، السعر، التكلفة، الكمية، الباركود، التصنيف"
            )
            Columns(0, 1, 2, 3, 4, 5)
        }
        if (columns.name < 0) {
            return emptyList<ImportedProduct>() to
                listOf("عمود الاسم (الاسم/name) غير موجود في العناوين")
        }
        val dataRows = if (hasHeader) nonEmpty.drop(1) else nonEmpty

        val products = mutableListOf<ImportedProduct>()
        dataRows.forEachIndexed { index, row ->
            val rowNo = index + (if (hasHeader) 2 else 1)
            fun cell(col: Int): String =
                if (col in row.indices) row[col].trim() else ""
            val name = cell(columns.name)
            if (name.isEmpty()) {
                messages.add("السطر %s: الاسم فارغ، تم التخطي\u0001" + rowNo)
                return@forEachIndexed
            }
            // An empty/invalid price must never import as a 0-price
            // product: the row is skipped with a warning instead.
            val priceText = cell(columns.price)
            val price = if (priceText.isBlank()) {
                null
            } else {
                parseMoney(priceText, digits)
            }
            if (price == null || price <= 0L) {
                // Explicit zero is rejected too, exactly like the
                // product editor («اكتب سعر البيع»).
                messages.add(
                    "السطر %s (%s): السعر فارغ أو صفر أو غير صحيح، تم التخطي\u0001" + rowNo + "\u0001" + name
                )
                return@forEachIndexed
            }
            val cost = parseMoney(cell(columns.cost), digits)
            if (cost == null) {
                messages.add("السطر %s (%s): التكلفة غير صحيحة، تم التخطي\u0001" + rowNo + "\u0001" + name)
                return@forEachIndexed
            }
            val quantity = parseQuantity(cell(columns.quantity))
            if (quantity == null) {
                messages.add(
                    "السطر %s (%s): الكمية غير صحيحة، تم التخطي\u0001" + rowNo + "\u0001" + name
                )
                return@forEachIndexed
            }
            products.add(
                ImportedProduct(
                    name = name,
                    priceMinor = price,
                    costMinor = cost,
                    quantity = quantity,
                    barcode = cleanBarcode(cell(columns.barcode)),
                    category = cell(columns.category)
                )
            )
        }
        return products to messages
    }

    private data class Columns(
        val name: Int,
        val price: Int,
        val cost: Int,
        val quantity: Int,
        val barcode: Int,
        val category: Int
    )

    private fun normalizeHeader(text: String): String =
        text.trim().lowercase()
            .replace("إ", "ا").replace("أ", "ا").replace("آ", "ا")
            .replace("ة", "ه").replace("ى", "ي")
            .replace(Regex("\\s+"), " ")

    /** Blank money means 0; unparseable money means the row is invalid. */
    private fun parseMoney(text: String, digits: Int): Long? {
        if (text.isBlank()) return 0L
        // Reject absurd lengths / exponents before BigDecimal sees
        // them (a crafted cell must not hang or OOM the import).
        if (!isSafeNumberText(text)) return null
        return MoneyMath.parse(text, digits)
    }

    /**
     * True when [text] is a plausibly-sized number: at most 64
     * chars and, when an exponent is present, |exponent| <= 18.
     * Checked BEFORE any BigDecimal construction.
     */
    private fun isSafeNumberText(text: String): Boolean {
        val clean = text.trim()
        if (clean.length > 64) return false
        val eIndex = clean.indexOfFirst { it == 'e' || it == 'E' }
        if (eIndex >= 0) {
            val exponent = clean.substring(eIndex + 1)
                .toIntOrNull() ?: return false
            if (exponent > 18 || exponent < -18) return false
        }
        return true
    }

    /**
     * Blank quantity means 0 stock; anything unparseable, fractional
     * or negative is invalid (null) so the row is skipped with a
     * warning instead of silently importing wrong stock. "50.0" from
     * Excel is a valid whole quantity.
     */
    private fun parseQuantity(text: String): Int? {
        if (text.isBlank()) return 0
        val normalized = normalizeDigits(text)
            .replace(",", "").replace("٬", "").trim()
        val value = normalized.toBigDecimalOrNull() ?: return null
        if (value.signum() < 0) return null
        return try {
            value.setScale(0, java.math.RoundingMode.UNNECESSARY)
                .intValueExact()
        } catch (e: ArithmeticException) {
            null
        }
    }

    /**
     * Excel often stores barcodes as numbers, which come back as
     * "629100100001.0" or "6.29100100001E11"; restore the plain digits.
     */
    private fun cleanBarcode(text: String): String {
        val trimmed = normalizeDigits(text).replace(" ", "").trim()
        if (trimmed.isEmpty()) return ""
        val asNumber = trimmed.toBigDecimalOrNull()
        return if (asNumber != null &&
            trimmed.any { it == '.' || it == 'e' || it == 'E' }
        ) {
            asNumber.stripTrailingZeros().toPlainString()
        } else {
            trimmed
        }
    }

    private fun String.toBigDecimalOrNull(): BigDecimal? {
        if (!isSafeNumberText(this)) return null
        return try {
            BigDecimal(this)
        } catch (e: NumberFormatException) {
            null
        }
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

    // ---- CSV ----

    private fun detectDelimiter(firstLine: String): Char {
        val counts = listOf(',', ';', '\t').associateWith { delim ->
            firstLine.count { it == delim }
        }
        return counts.maxByOrNull { it.value }?.key ?: ','
    }

    /** RFC-4180 style split: quoted fields, "" escapes, CRLF, newlines. */
    private fun splitCsv(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        fun endField() {
            row.add(field.toString())
            field.setLength(0)
        }
        fun endRow() {
            endField()
            rows.add(row)
            row = mutableListOf()
        }
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes -> when {
                    ch == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                        field.append('"')
                        i++
                    }
                    ch == '"' -> inQuotes = false
                    else -> field.append(ch)
                }
                ch == '"' && field.isEmpty() -> inQuotes = true
                ch == delimiter -> endField()
                ch == '\r' -> Unit // handled by the following \n
                ch == '\n' -> endRow()
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }

    // ---- XLSX (zip + XmlPullParser, no extra dependency) ----

    /** Zip-bomb guard: max uncompressed bytes read per XLSX entry. */
    private const val MAX_ENTRY_BYTES = 20 * 1024 * 1024

    /** Zip-bomb guard: max uncompressed bytes read for the whole file. */
    private const val MAX_TOTAL_BYTES = 60 * 1024 * 1024

    private fun unzipEntries(bytes: ByteArray): Map<String, ByteArray> {
        val entries = mutableMapOf<String, ByteArray>()
        var totalRead = 0L
        var entryCount = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                // Security: count ALL entries incl. skipped ones;
                // nextEntry() inflates/discards them otherwise.
                if (++entryCount > 100) {
                    throw IllegalStateException("XLSX has too many entries")
                }
                val name = entry.name.replace('\\', '/')
                if (name == "xl/sharedStrings.xml" ||
                    name == "xl/workbook.xml" ||
                    name == "xl/_rels/workbook.xml.rels" ||
                    (name.startsWith("xl/worksheets/") &&
                        name.endsWith(".xml"))
                ) {
                    val data = readEntryCapped(zip, name)
                    totalRead += data.size
                    if (totalRead > MAX_TOTAL_BYTES) {
                        throw IllegalStateException(
                            "XLSX file too large when uncompressed"
                        )
                    }
                    entries[name] = data
                } else {
                    // Drain skipped entry under the same total cap.
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        totalRead += read
                        if (totalRead > MAX_TOTAL_BYTES) {
                            throw IllegalStateException(
                                "XLSX file too large when uncompressed"
                            )
                        }
                    }
                }
                entry = zip.nextEntry
            }
        }
        return entries
    }

    /** Reads one zip entry, refusing more than [MAX_ENTRY_BYTES]. */
    private fun readEntryCapped(
        zip: ZipInputStream,
        name: String
    ): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var readTotal = 0
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) break
            readTotal += read
            if (readTotal > MAX_ENTRY_BYTES) {
                throw IllegalStateException(
                    "XLSX entry $name too large when uncompressed"
                )
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    /**
     * Picks the worksheet to import: the workbook's first sheet (via
     * xl/workbook.xml + its rels) when that can be resolved, else
     * xl/worksheets/sheet1.xml, else the first worksheet by name.
     * Alphabetical order alone is wrong when a workbook's first
     * visible sheet is stored as e.g. sheet2.xml.
     */
    private fun selectSheet(entries: Map<String, ByteArray>): String? {
        val sheets = entries.keys.filter {
            it.startsWith("xl/worksheets/") && it.endsWith(".xml")
        }
        if (sheets.isEmpty()) return null
        workbookFirstSheet(entries)?.let { if (it in entries) return it }
        if ("xl/worksheets/sheet1.xml" in entries) {
            return "xl/worksheets/sheet1.xml"
        }
        return sheets.sorted().first()
    }

    /** Resolves the first <sheet> in workbook.xml through the rels. */
    private fun workbookFirstSheet(
        entries: Map<String, ByteArray>
    ): String? {
        val workbook = entries["xl/workbook.xml"]
            ?.toString(Charsets.UTF_8) ?: return null
        val rels = entries["xl/_rels/workbook.xml.rels"]
            ?.toString(Charsets.UTF_8) ?: return null
        val sheetTag = Regex("<sheet\\b[^>]*>").find(workbook)?.value
            ?: return null
        val relId = Regex("r:id\\s*=\\s*\"([^\"]+)\"")
            .find(sheetTag)?.groupValues?.get(1) ?: return null
        for (tag in Regex("<Relationship\\b[^>]*>").findAll(rels)) {
            val id = Regex("\\bId\\s*=\\s*\"([^\"]+)\"")
                .find(tag.value)?.groupValues?.get(1)
            if (id != relId) continue
            val target = Regex("\\bTarget\\s*=\\s*\"([^\"]+)\"")
                .find(tag.value)?.groupValues?.get(1) ?: return null
            val clean = target.replace('\\', '/').trimStart('/')
            return when {
                clean.startsWith("xl/") -> clean
                clean.startsWith("worksheets/") -> "xl/$clean"
                else -> "xl/$clean"
            }
        }
        return null
    }

    /** Each si element is one shared string; rich text runs are joined. */
    private fun parseSharedStrings(xml: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        val parser = newParser(xml)
        var current: StringBuilder? = null
        var inText = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> current = StringBuilder()
                    "t" -> inText = true
                }
                XmlPullParser.TEXT -> if (inText) current?.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inText = false
                    "si" -> {
                        strings.add(current?.toString() ?: "")
                        current = null
                    }
                }
            }
            event = parser.next()
        }
        return strings
    }

    /**
     * Reads sheet rows into plain string cells. Cell types: s = shared
     * string index, inlineStr = inline is/t text, str = formula cached
     * string, b = boolean, otherwise the raw v text (numbers).
     */
    private fun parseSheet(
        xml: ByteArray,
        sharedStrings: List<String>
    ): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = newParser(xml)
        var row: MutableList<String>? = null
        var cellType = ""
        var cellColumn = -1
        var nextColumn = 0
        var inValue = false
        var inInlineText = false
        val value = StringBuilder()

        fun finishCell() {
            val target = row ?: return
            val column = (if (cellColumn >= 0) {
                cellColumn
            } else {
                nextColumn
            }).coerceAtMost(MAX_COLUMN_INDEX)
            while (target.size <= column) target.add("")
            val raw = value.toString()
            target[column] = when (cellType) {
                "s" -> raw.toIntOrNull()
                    ?.let { sharedStrings.getOrNull(it) } ?: ""
                "b" -> if (raw == "1") "TRUE" else "FALSE"
                else -> raw
            }
            nextColumn = column + 1
            cellColumn = -1
            cellType = ""
            value.setLength(0)
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> {
                        row = mutableListOf()
                        nextColumn = 0
                    }
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t") ?: ""
                        cellColumn = columnIndex(
                            parser.getAttributeValue(null, "r")
                        )
                        value.setLength(0)
                    }
                    "v" -> inValue = true
                    "t" -> if (cellType == "inlineStr") inInlineText = true
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) value.append(parser.text)
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inValue = false
                    "t" -> inInlineText = false
                    "c" -> finishCell()
                    "row" -> {
                        row?.let { rows.add(it) }
                        row = null
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    /**
     * "B3" -> 1, "AA10" -> 26; missing reference -> -1 (sequential).
     * Capped at Excel's last column (XFD = index 16383): a crafted
     * reference like ZZZZZZ1 must not allocate a giant row list.
     */
    private fun columnIndex(reference: String?): Int {
        if (reference.isNullOrEmpty()) return -1
        var column = 0
        var seenLetter = false
        for (ch in reference) {
            if (ch in 'A'..'Z' || ch in 'a'..'z') {
                seenLetter = true
                column = column * 26 + (ch.uppercaseChar() - 'A' + 1)
                if (column - 1 > MAX_COLUMN_INDEX) {
                    return MAX_COLUMN_INDEX
                }
            } else {
                break
            }
        }
        return if (seenLetter) {
            (column - 1).coerceAtMost(MAX_COLUMN_INDEX)
        } else {
            -1
        }
    }

    /** Excel's maximum column index (XFD). */
    private const val MAX_COLUMN_INDEX = 63

    private fun newParser(xml: ByteArray): XmlPullParser {
        // Security: reject DOCTYPE/entity expansion outright.
        val head = String(xml, 0, minOf(xml.size, 4096), Charsets.UTF_8)
        require(!head.contains("<!DOCTYPE", ignoreCase = true)) {
            "DOCTYPE not allowed in XLSX"
        }
        val parser = Xml.newPullParser()
        try {
            parser.setFeature(
                XmlPullParser.FEATURE_PROCESS_DOCDECL, false
            )
        } catch (e: Exception) {
            // Parser without docdecl support is safe by default.
        }
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xml), "UTF-8")
        return parser
    }
}
