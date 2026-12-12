package com.moaz.cashier.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.ui.AppLanguage
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Prints a premium Arabic RTL invoice through the Android Print Framework.
 *
 * The invoice is rendered as HTML in an off-screen [WebView] and handed to
 * the system print dialog, so it works with regular A4 printers, PDF
 * ("Save as PDF") and receipt printers that register a print service —
 * the user picks the printer/paper in the system dialog.
 *
 * All amounts are Long minor units formatted via [MoneyMath.format];
 * line totals / change / remaining come from [SaleCalculator].
 * Never throws: any failure is swallowed so a print problem can never
 * crash a completed sale.
 */
object InvoicePrinter {

    /** Keeps the WebView alive until the print job has been handed over. */
    private var pendingWebView: WebView? = null

    private const val MAX_LOGO_BYTES = 1_500_000L
    private const val MAX_LOGO_DIMENSION = 512

    fun print(
        context: Context,
        shopName: String,
        phone: String,
        logoPath: String?,
        currency: CurrencyInfo,
        sale: Sale,
        items: List<SaleItem>,
        customerName: String?
    ) {
        try {
            val html = buildHtml(shopName, phone, logoPath, currency, sale, items, customerName)
            val jobName = tr("فاتورة") + " " + sale.id + " - " + shopName

            val webView = WebView(context)
            pendingWebView = webView
            webView.settings.javaScriptEnabled = false
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    try {
                        if (pendingWebView === view) {
                            val printManager = context.getSystemService(
                                Context.PRINT_SERVICE
                            ) as? PrintManager ?: return
                            val adapter = view.createPrintDocumentAdapter(jobName)
                            val attributes = PrintAttributes.Builder()
                                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                                .build()
                            printManager.print(jobName, adapter, attributes)
                        }
                    } catch (e: Exception) {
                        // Printing must never crash the sale flow.
                    } finally {
                        if (pendingWebView === view) pendingWebView = null
                    }
                }
            }
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        } catch (t: Throwable) {
            pendingWebView = null
        }
    }


    /**
     * Prints a generic receipt (return receipt, Z-report) as titled
     * label/value rows. A null value renders a section heading row.
     * Never throws.
     */
    fun printReceipt(
        context: Context,
        shopName: String,
        phone: String,
        logoPath: String?,
        title: String,
        rows: List<Pair<String, String?>>
    ) {
        try {
            val sb = StringBuilder()
            val dir = if (AppLanguage.isArabic) "rtl" else "ltr"
            val lang = if (AppLanguage.isArabic) "ar" else "en"
            sb.append("<!DOCTYPE html><html dir=\"").append(dir)
                .append("\" lang=\"").append(lang).append("\"><head>")
            sb.append("<meta charset=\"utf-8\">")
            sb.append(
                "<style>body{font-family:sans-serif;margin:24px;color:#111}" +
                    "h1{font-size:22px;text-align:center;margin:4px 0}" +
                    "h2{font-size:17px;text-align:center;margin:2px 0 12px}" +
                    ".phone{text-align:center;color:#555;margin-bottom:12px}" +
                    "table{width:100%;border-collapse:collapse}" +
                    "td{padding:7px 4px;border-bottom:1px solid #ddd;font-size:15px}" +
                    "td.v{text-align:end;font-weight:bold;white-space:nowrap}" +
                    "tr.head td{background:#eef4fb;font-weight:bold}" +
                    "img.logo{display:block;margin:0 auto;max-height:80px}</style>"
            )
            sb.append("</head><body>")
            logoDataUri(logoPath)?.let { uri ->
                sb.append("<img class=\"logo\" src=\"").append(uri).append("\">")
            }
            sb.append("<h1>").append(escapeHtml(shopName)).append("</h1>")
            if (phone.isNotBlank()) {
                sb.append("<div class=\"phone\">")
                    .append(escapeHtml(phone)).append("</div>")
            }
            sb.append("<h2>").append(escapeHtml(title)).append("</h2>")
            sb.append("<table>")
            for ((label, value) in rows) {
                if (value == null) {
                    sb.append("<tr class=\"head\"><td colspan=\"2\">")
                        .append(escapeHtml(label)).append("</td></tr>")
                } else {
                    sb.append("<tr><td>").append(escapeHtml(label))
                        .append("</td><td class=\"v\">")
                        .append(escapeHtml(value)).append("</td></tr>")
                }
            }
            sb.append("</table>")
            sb.append(
                "<p style=\"text-align:center;color:#777\">CASHIER by MZ</p>"
            )
            sb.append("</body></html>")

            val jobName = "$title - $shopName"
            val webView = WebView(context)
            pendingWebView = webView
            webView.settings.javaScriptEnabled = false
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    try {
                        if (pendingWebView === view) {
                            val printManager = context.getSystemService(
                                Context.PRINT_SERVICE
                            ) as? PrintManager ?: return
                            val adapter = view.createPrintDocumentAdapter(jobName)
                            val attributes = PrintAttributes.Builder()
                                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                                .build()
                            printManager.print(jobName, adapter, attributes)
                        }
                    } catch (e: Exception) {
                        // Printing must never crash the app.
                    } finally {
                        if (pendingWebView === view) pendingWebView = null
                    }
                }
            }
            webView.loadDataWithBaseURL(null, sb.toString(), "text/html", "UTF-8", null)
        } catch (t: Throwable) {
            // Printing must never crash the app.
        }
    }

    private fun buildHtml(
        shopName: String,
        phone: String,
        logoPath: String?,
        currency: CurrencyInfo,
        sale: Sale,
        items: List<SaleItem>,
        customerName: String?
    ): String {
        fun money(minor: Long): String = escapeHtml(MoneyMath.format(minor, currency))

        val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .format(Date(sale.createdAt))
        val logoDataUri = logoDataUri(logoPath)
        val change = SaleCalculator.change(sale.paidMinor, sale.totalMinor)
        val remaining = SaleCalculator.remaining(sale.totalMinor, sale.paidMinor)

        val dir = if (AppLanguage.isArabic) "rtl" else "ltr"
        val lang = if (AppLanguage.isArabic) "ar" else "en"
        val sb = StringBuilder()
        sb.append(
            """
            <!DOCTYPE html>
            <html dir="$dir" lang="$lang">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <style>
              @page { margin: 10mm; }
              * { box-sizing: border-box; }
              body {
                font-family: sans-serif;
                color: #14213d;
                margin: 0;
                padding: 24px 20px;
                background: #ffffff;
              }
              .invoice { max-width: 720px; margin: 0 auto; }
              .header { text-align: center; }
              .logo { max-height: 110px; max-width: 260px; object-fit: contain; }
              .shop-name {
                font-size: 30px; font-weight: 800; color: #0b3d91;
                margin: 10px 0 4px 0; line-height: 1.3;
              }
              .shop-phone { font-size: 15px; color: #5b6b82; margin: 0; }
              .divider {
                height: 4px; border-radius: 2px; margin: 18px 0;
                background: linear-gradient(to left, #0b3d91, #0891b2);
              }
              .meta {
                width: 100%; border-collapse: collapse; font-size: 15px;
                margin-bottom: 16px;
              }
              .meta td { padding: 5px 6px; vertical-align: top; }
              .meta .label { color: #5b6b82; white-space: nowrap; width: 130px; }
              .meta .value { font-weight: 700; }
              table.items {
                width: 100%; border-collapse: collapse; font-size: 15px;
              }
              table.items th {
                background: #0b3d91; color: #ffffff; font-weight: 700;
                padding: 10px 8px; text-align: start;
              }
              table.items th.num, table.items td.num { text-align: end; }
              table.items td {
                padding: 9px 8px; border-bottom: 1px solid #e3eaf4;
              }
              table.items tr:nth-child(even) td { background: #f4f8fd; }
              .totals {
                margin-top: 16px; margin-inline-start: auto; width: 320px;
                max-width: 100%; font-size: 16px;
              }
              .totals .row {
                display: flex; justify-content: space-between;
                padding: 6px 2px;
              }
              .totals .row .amount { font-weight: 700; }
              .totals .grand {
                border-top: 2px solid #0b3d91; margin-top: 6px;
                padding-top: 10px; font-size: 21px; color: #0b3d91;
              }
              .totals .grand .amount { font-weight: 800; }
              .thanks {
                text-align: center; font-size: 17px; font-weight: 700;
                margin: 26px 0 6px 0;
              }
              .footer {
                text-align: center; font-size: 12px; color: #8a97a8;
                margin: 0; letter-spacing: 1px;
              }
              .ltr { direction: ltr; unicode-bidi: embed; display: inline-block; }
            </style>
            </head>
            <body>
            <div class="invoice">
            """.trimIndent()
        )

        // ---- Header: logo, shop name, phone ----
        sb.append("<div class=\"header\">")
        if (logoDataUri != null) {
            sb.append("<img class=\"logo\" src=\"").append(logoDataUri)
                .append("\" alt=\"\">")
        }
        sb.append("<div class=\"shop-name\">").append(escapeHtml(shopName)).append("</div>")
        if (phone.isNotBlank()) {
            sb.append("<p class=\"shop-phone\">").append(escapeHtml(tr("هاتف"))).append(": <span class=\"ltr\">")
                .append(escapeHtml(phone)).append("</span></p>")
        }
        sb.append("</div>")
        sb.append("<div class=\"divider\"></div>")

        // ---- Meta: invoice number, date, customer, payment, cashier ----
        sb.append("<table class=\"meta\">")
        metaRow(sb, tr("فاتورة رقم"), "<span class=\"ltr\">${sale.id}</span>")
        metaRow(sb, tr("التاريخ"), "<span class=\"ltr\">${escapeHtml(dateText)}</span>")
        metaRow(sb, tr("العميل"), escapeHtml(customerName?.takeIf { it.isNotBlank() } ?: tr("زبون عابر")))
        metaRow(
            sb,
            tr("طريقة الدفع"),
            escapeHtml(tr(InvoiceFormatter.paymentMethodLabel(sale.paymentMethod)))
        )
        if (sale.soldByName.isNotBlank()) {
            metaRow(sb, tr("البائع"), escapeHtml(sale.soldByName))
        }
        sb.append("</table>")

        // ---- Items ----
        sb.append("<table class=\"items\">")
        sb.append("<tr><th>").append(escapeHtml(tr("الصنف")))
            .append("</th><th class=\"num\">")
            .append(escapeHtml(tr("الكمية")))
            .append("</th><th class=\"num\">")
            .append(escapeHtml(tr("السعر")))
            .append("</th><th class=\"num\">")
            .append(escapeHtml(tr("المجموع")))
            .append("</th></tr>")
        for (item in items) {
            val lineTotal = SaleCalculator.lineTotal(item.priceMinor, item.quantity)
            val title = if (item.variantName.isNotBlank()) {
                item.productName + " — " + item.variantName
            } else {
                item.productName
            }
            sb.append("<tr>")
            sb.append("<td>").append(escapeHtml(title))
            if (item.addonsText.isNotBlank()) {
                sb.append("<div style=\"font-size:13px;color:#5b6b82\">+ ")
                    .append(escapeHtml(item.addonsText)).append("</div>")
            }
            sb.append("</td>")
            sb.append("<td class=\"num\"><span class=\"ltr\">")
            if (item.weightGrams > 0) {
                sb.append(
                    escapeHtml(
                        InvoiceFormatter.formatWeightKg(item.weightGrams) +
                            " " + tr("كجم")
                    )
                )
            } else {
                sb.append(item.quantity)
            }
            sb.append("</span></td>")
            sb.append("<td class=\"num\"><span class=\"ltr\">")
                .append(money(item.priceMinor)).append("</span></td>")
            sb.append("<td class=\"num\"><span class=\"ltr\">")
                .append(money(lineTotal)).append("</span></td>")
            sb.append("</tr>")
        }
        sb.append("</table>")

        // ---- Totals ----
        sb.append("<div class=\"totals\">")
        totalRow(sb, tr("المجموع الفرعي"), money(sale.subtotalMinor), grand = false)
        if (sale.discountMinor > 0) {
            totalRow(sb, tr("الخصم"), money(sale.discountMinor), grand = false)
        }
        if (sale.promoCode.isNotBlank() || sale.promoDiscountMinor > 0) {
            val label = if (sale.promoCode.isNotBlank()) {
                trf("خصم كود %s", sale.promoCode)
            } else {
                tr("خصم الكود")
            }
            totalRow(sb, label, money(sale.promoDiscountMinor), grand = false)
        }
        totalRow(sb, tr("الإجمالي"), money(sale.totalMinor), grand = true)
        totalRow(sb, tr("المدفوع"), money(sale.paidMinor), grand = false)
        if (sale.paymentMethod == "split") {
            if (sale.cashPaidMinor > 0) {
                totalRow(sb, tr("مدفوع نقداً"), money(sale.cashPaidMinor), grand = false)
            }
            if (sale.transferPaidMinor > 0) {
                totalRow(sb, tr("مدفوع تحويل"), money(sale.transferPaidMinor), grand = false)
            }
        }
        if (change > 0 && sale.creditMinor == 0L) {
            totalRow(sb, tr("الباقي للعميل"), money(change), grand = false)
        }
        val remainingDue = if (sale.creditMinor > 0) {
            sale.creditMinor
        } else {
            remaining
        }
        if (remainingDue > 0 &&
            (sale.paymentMethod == "credit" ||
                sale.paymentMethod == "split" || sale.creditMinor > 0)
        ) {
            totalRow(sb, tr("المتبقي ديناً"), money(remainingDue), grand = false)
        }
        sb.append("</div>")

        sb.append("<p class=\"thanks\">").append(escapeHtml(tr("شكراً لزيارتكم"))).append("</p>")
        sb.append("<p class=\"footer\">CASHIER by MZ</p>")
        sb.append("</div></body></html>")
        return sb.toString()
    }

    private fun metaRow(sb: StringBuilder, label: String, valueHtml: String) {
        sb.append("<tr><td class=\"label\">").append(escapeHtml(label))
            .append("</td><td class=\"value\">").append(valueHtml)
            .append("</td></tr>")
    }

    private fun totalRow(
        sb: StringBuilder,
        label: String,
        amountHtml: String,
        grand: Boolean
    ) {
        sb.append(if (grand) "<div class=\"row grand\">" else "<div class=\"row\">")
        sb.append("<span>").append(escapeHtml(label)).append("</span>")
        sb.append("<span class=\"amount ltr\">").append(amountHtml).append("</span>")
        sb.append("</div>")
    }

    /**
     * Embeds the shop logo as a base64 data URI. Small files are embedded
     * as-is; oversized files are decoded downscaled and recompressed.
     * Returns null (no logo on the invoice) on any problem.
     */
    private fun logoDataUri(logoPath: String?): String? {
        if (logoPath.isNullOrBlank()) return null
        return try {
            val file = File(logoPath)
            if (!file.exists() || file.length() == 0L) return null
            if (file.length() <= MAX_LOGO_BYTES) {
                val mime = when (file.extension.lowercase(Locale.ROOT)) {
                    "png" -> "image/png"
                    "jpg", "jpeg" -> "image/jpeg"
                    "webp" -> "image/webp"
                    "gif" -> "image/gif"
                    else -> "image/png"
                }
                val encoded = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                "data:$mime;base64,$encoded"
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(logoPath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                var sampleSize = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >=
                    MAX_LOGO_DIMENSION
                ) {
                    sampleSize *= 2
                }
                val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bitmap = BitmapFactory.decodeFile(logoPath, options) ?: return null
                val hasAlpha = bitmap.hasAlpha()
                val stream = ByteArrayOutputStream()
                val format = if (hasAlpha) {
                    Bitmap.CompressFormat.PNG
                } else {
                    Bitmap.CompressFormat.JPEG
                }
                if (!bitmap.compress(format, 90, stream)) return null
                val mime = if (hasAlpha) "image/png" else "image/jpeg"
                val encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                "data:$mime;base64,$encoded"
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun escapeHtml(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
