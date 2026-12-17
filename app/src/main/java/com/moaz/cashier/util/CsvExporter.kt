package com.moaz.cashier.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.EmployeeStats
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.Sale
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CSV export (opens in Excel) + share-sheet helpers (v1.6.0).
 * Amounts are written as plain major-unit numbers for spreadsheets.
 */
object CsvExporter {

    private val dateFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    }

    /**
     * Quotes one cell. Formula-injection guard: a text cell whose
     * first non-space character is =, +, - or @ is prefixed with an
     * apostrophe so Excel/Sheets never execute it as a formula.
     * Plain numbers (including negative amounts) are left untouched.
     */
    private fun esc(value: String): String {
        val trimmed = value.trimStart { it.isWhitespace() || it == '\uFEFF' || it == '\u200B' }
        val isPlainNumber = value.matches(Regex("-?\\d+(\\.\\d+)?"))
        val guarded = if (!isPlainNumber && trimmed.isNotEmpty() &&
            trimmed[0] in "=+-@|%"
        ) {
            "'" + value
        } else {
            value
        }
        val safe = guarded.replace('\r', ' ').replace('\n', ' ')
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }

    private fun row(vararg cells: String): String =
        cells.joinToString(",") { esc(it) }

    private fun saleCurrency(
        sale: Sale,
        currency: CurrencyInfo
    ): CurrencyInfo = InvoiceFormatter.currencyForSale(currency, sale)

    /** Plain spreadsheet number: no thousands separators. */
    private fun amount(minor: Long, currency: CurrencyInfo): String =
        MoneyMath.formatPlain(minor, currency.digits).replace(",", "")

    fun salesCsv(
        sales: List<Sale>,
        customersById: Map<Long, String>,
        currency: CurrencyInfo
    ): String {
        val sb = StringBuilder()
        sb.appendLine(
            row(
                "invoice", "date", "customer", "method", "subtotal",
                "discount", "total", "cash", "transfer", "credit",
                "currency", "soldBy"
            )
        )
        sales.filter { !it.voided }.forEach { s ->
            sb.appendLine(
                row(
                    s.id.toString(),
                    dateFormat.get().format(Date(s.createdAt)),
                    s.customerId?.let { customersById[it] } ?: "",
                    s.paymentMethod,
                    // Amounts are in the sale's own currency;
                    // format with its fraction digits, not
                    // today's base currency digits.
                    amount(s.subtotalMinor, saleCurrency(s, currency)),
                    amount(s.discountMinor, saleCurrency(s, currency)),
                    amount(s.totalMinor, saleCurrency(s, currency)),
                    amount(s.cashPaidMinor, saleCurrency(s, currency)),
                    amount(s.transferPaidMinor, saleCurrency(s, currency)),
                    amount(s.creditMinor, saleCurrency(s, currency)),
                    s.currencyCode,
                    s.soldByName
                )
            )
        }
        return "\uFEFF" + sb.toString()
    }

    fun productsCsv(products: List<Product>, currency: CurrencyInfo): String {
        val sb = StringBuilder()
        sb.appendLine(
            row(
                "id", "name", "barcode", "category", "cost", "price",
                "stock", "lowStockThreshold", "currency"
            )
        )
        products.forEach { p ->
            sb.appendLine(
                row(
                    p.id.toString(), p.name, p.barcode, p.category,
                    amount(p.costMinor, currency),
                    amount(p.priceMinor, currency),
                    p.stock.toString(), p.lowStockThreshold.toString(),
                    currency.code
                )
            )
        }
        return "\uFEFF" + sb.toString()
    }

    fun customersCsv(
        customers: List<Customer>,
        debtById: Map<Long, Long>,
        currency: CurrencyInfo
    ): String {
        val sb = StringBuilder()
        sb.appendLine(row("id", "name", "phone", "note", "debt", "currency"))
        customers.forEach { c ->
            sb.appendLine(
                row(
                    c.id.toString(), c.name, c.phone, c.note,
                    amount(debtById[c.id] ?: 0L, currency), currency.code
                )
            )
        }
        return "\uFEFF" + sb.toString()
    }

    fun employeeStatsCsv(
        stats: List<EmployeeStats>,
        currency: CurrencyInfo,
        periodLabel: String = ""
    ): String {
        val sb = StringBuilder()
        if (periodLabel.isNotBlank())
            sb.appendLine(row("period", periodLabel))
        sb.appendLine(
            row("employee", "salesCount", "totalSales", "profit", "currency")
        )
        stats.forEach { s ->
            sb.appendLine(
                row(
                    s.soldByName, s.salesCount.toString(),
                    amount(s.totalMinor, currency),
                    amount(s.profitMinor, currency), currency.code
                )
            )
        }
        return "\uFEFF" + sb.toString()
    }

    /**
     * Writes [content] to a SAF document the user picked with
     * CreateDocument («حفظ في الهاتف», v1.10.11). Returns false on
     * any failure (never throws).
     */
    fun writeTextFile(context: Context, uri: Uri, content: String): Boolean {
        return try {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: return false
            stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Writes [content] to cache and opens the Android share sheet.
     * Returns false when sharing is unavailable (never throws).
     */
    fun shareTextFile(
        context: Context,
        fileName: String,
        content: String,
        mimeType: String,
        chooserTitle: String
    ): Boolean {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            // Security: unique name per share so an old URI grant
            // can never re-read a newer export; prune old exports.
            dir.listFiles()?.filter {
                System.currentTimeMillis() - it.lastModified() > 3_600_000L
            }?.forEach { it.delete() }
            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val stamp = System.currentTimeMillis().toString() + "-" +
                (1000..9999).random()
            val file = File(dir, "$stamp-$safeName")
            require(file.canonicalPath.startsWith(dir.canonicalPath))
            file.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context, context.packageName + ".fileprovider", file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TITLE, fileName)
                clipData = ClipData.newUri(context.contentResolver, fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            false
        }
    }
}
