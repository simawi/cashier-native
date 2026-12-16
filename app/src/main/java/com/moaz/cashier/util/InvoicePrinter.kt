package com.moaz.cashier.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.core.content.FileProvider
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
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.ceil
import kotlin.math.roundToInt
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

    /** Last PDF save/share failure detail, shown to the user and logged. */
    @Volatile var lastPdfError: String? = null
        private set

    private fun recordPdfError(context: Context?, stage: String, t: Throwable? = null) {
        val detail = stage + (t?.let { ": " + it.javaClass.simpleName + " " + (it.message ?: "") } ?: "")
        lastPdfError = detail.take(180)
        if (context != null) CrashLog.record(context, "PDF", detail)
    }

    /** Keeps the WebView alive until the print job has been handed over. */
    private var pendingWebView: WebView? = null

    /** Security (v1.10.21): invoice HTML is local data only. */
    private fun hardenWebView(webView: WebView) {
        webView.settings.allowFileAccess = false
        webView.settings.allowContentAccess = false
        @Suppress("DEPRECATION")
        webView.settings.allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        webView.settings.allowUniversalAccessFromFileURLs = false
        webView.settings.domStorageEnabled = false
        webView.settings.blockNetworkLoads = true
        webView.settings.mixedContentMode =
            android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
    }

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
        customerName: String?,
        customerPointsBalance: Long? = null
    ) {
        try {
            val html = buildHtml(shopName, phone, logoPath, currency, sale, items, customerName, customerPointsBalance)
            val jobName = tr("فاتورة") + " " + sale.id + " - " + shopName

            val webView = WebView(context)
            pendingWebView = webView
            webView.settings.javaScriptEnabled = false
            hardenWebView(webView)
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
            val html = buildReceiptHtml(shopName, phone, logoPath, title, rows)
            val jobName = "$title - $shopName"
            val webView = WebView(context)
            pendingWebView = webView
            webView.settings.javaScriptEnabled = false
            hardenWebView(webView)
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
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        } catch (t: Throwable) {
            // Printing must never crash the app.
        }
    }

    private fun buildReceiptHtml(
        shopName: String,
        phone: String,
        logoPath: String?,
        title: String,
        rows: List<Pair<String, String?>>
    ): String {
            val sb = StringBuilder()
            val dir = if (AppLanguage.isArabic) "rtl" else "ltr"
            val lang = if (AppLanguage.isArabic) "ar" else "en"
            sb.append("<!DOCTYPE html><html dir=\"").append(dir)
                .append("\" lang=\"").append(lang).append("\"><head>")
            sb.append("<meta charset=\"utf-8\">")
            sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
            sb.append("<style>").append(premiumCss()).append("</style>")
            sb.append("</head><body><div class=\"page\">")
            appendHeaderBand(sb, shopName, phone, logoDataUri(logoPath), title, receipt = true)
            sb.append("<div class=\"content\">")
            sb.append("<table class=\"rows-card\">")
            for ((label, value) in rows) {
                if (value == null) {
                    sb.append("<tr class=\"head\"><td colspan=\"2\">")
                        .append(escapeHtml(label)).append("</td></tr>")
                } else {
                    sb.append("<tr><td>")
                        .append(escapeHtml(label))
                        .append("</td><td class=\"v\">")
                        .append(escapeHtml(value)).append("</td></tr>")
                }
            }
            sb.append("</table>")
            sb.append("<div class=\"spacer\"></div>")
            sb.append("</div>")
            appendFooterBand(sb, phone)
            sb.append("</div></body></html>")
            return sb.toString()
    }

    // ------------------------------------------------------------------
    // PDF (v1.10.5): the same premium A4 HTML drawn into a real
    // PdfDocument. Saving goes through SAF CreateDocument (the user
    // picks the location, no storage permission); sharing writes to
    // cache/exports and sends via FileProvider. Fully offline.
    // ------------------------------------------------------------------

    /** «فاتورة-<اسم العميل>-<رقم>.pdf»; walk-in sales use «زبون». */
    fun invoiceFileName(customerName: String?, saleId: Long): String =
        "فاتورة-" + sanitizeFileName(customerName) + "-" + saleId + ".pdf"

    /** «مرتجع-<اسم العميل>-<رقم>.pdf»; walk-in sales use «زبون». */
    fun returnFileName(customerName: String?, returnId: Long): String =
        "مرتجع-" + sanitizeFileName(customerName) + "-" + returnId + ".pdf"

    private fun sanitizeFileName(name: String?): String {
        val cleaned = name.orEmpty()
            .replace(Regex("[\\/:*?\"<>|\u0000-\u001F]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
            .take(60)
            .trim()
        return cleaned.ifBlank { "زبون" }
    }

    /** Keeps PDF WebViews alive until rendering finishes. */
    private val pendingPdfWebViews = mutableSetOf<WebView>()

    fun saveInvoicePdf(
        context: Context,
        uri: Uri,
        shopName: String,
        phone: String,
        logoPath: String?,
        currency: CurrencyInfo,
        sale: Sale,
        items: List<SaleItem>,
        customerName: String?,
        customerPointsBalance: Long? = null,
        onResult: (Boolean) -> Unit
    ) {
        val html = try {
            buildHtml(shopName, phone, logoPath, currency, sale, items, customerName, customerPointsBalance)
        } catch (t: Throwable) {
            recordPdfError(context, "build-html", t); onResult(false); return
        }
        renderHtmlToPdf(
            context, html,
            openStream = {
                context.contentResolver.openOutputStream(uri, "wt")
            },
            verifyWritten = {
                context.contentResolver.openFileDescriptor(uri, "r")
                    ?.use { it.statSize }
            },
            onResult = onResult
        )
    }

    fun shareInvoicePdf(
        context: Context,
        shopName: String,
        phone: String,
        logoPath: String?,
        currency: CurrencyInfo,
        sale: Sale,
        items: List<SaleItem>,
        customerName: String?,
        customerPointsBalance: Long? = null,
        onResult: (Boolean) -> Unit
    ) {
        val html = try {
            buildHtml(shopName, phone, logoPath, currency, sale, items, customerName, customerPointsBalance)
        } catch (t: Throwable) {
            recordPdfError(context, "build-html", t); onResult(false); return
        }
        sharePdf(context, html, invoiceFileName(customerName, sale.id), onResult)
    }

    fun saveReceiptPdf(
        context: Context,
        uri: Uri,
        shopName: String,
        phone: String,
        logoPath: String?,
        title: String,
        rows: List<Pair<String, String?>>,
        onResult: (Boolean) -> Unit
    ) {
        val html = try {
            buildReceiptHtml(shopName, phone, logoPath, title, rows)
        } catch (t: Throwable) {
            recordPdfError(context, "build-html", t); onResult(false); return
        }
        renderHtmlToPdf(
            context, html,
            openStream = {
                context.contentResolver.openOutputStream(uri, "wt")
            },
            verifyWritten = {
                context.contentResolver.openFileDescriptor(uri, "r")
                    ?.use { it.statSize }
            },
            onResult = onResult
        )
    }

    fun shareReceiptPdf(
        context: Context,
        shopName: String,
        phone: String,
        logoPath: String?,
        title: String,
        rows: List<Pair<String, String?>>,
        fileName: String,
        onResult: (Boolean) -> Unit
    ) {
        val html = try {
            buildReceiptHtml(shopName, phone, logoPath, title, rows)
        } catch (t: Throwable) {
            recordPdfError(context, "build-html", t); onResult(false); return
        }
        sharePdf(context, html, fileName, onResult)
    }

    private fun sharePdf(
        context: Context,
        html: String,
        fileName: String,
        onResult: (Boolean) -> Unit
    ) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.filter {
            System.currentTimeMillis() - it.lastModified() > 3_600_000L
        }?.forEach { it.delete() }
        val file = File(
            dir,
            System.currentTimeMillis().toString() + "-" +
                fileName.replace(Regex("[^\\p{L}\\p{N}._-]"), "_")
        )
        renderHtmlToPdf(
            context, html,
            openStream = { FileOutputStream(file) },
            verifyWritten = { if (file.exists()) file.length() else null }
        ) { ok ->
            if (!ok) {
                onResult(false)
                return@renderHtmlToPdf
            }
            try {
                val uri = FileProvider.getUriForFile(
                    context, context.packageName + ".fileprovider", file
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TITLE, fileName)
                    clipData = ClipData.newUri(context.contentResolver, fileName, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(intent, tr("مشاركة الفاتورة PDF")).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (context !is android.app.Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(chooser)
                onResult(true)
            } catch (t: Throwable) {
                recordPdfError(context, "share-intent", t)
                onResult(false)
            }
        }
    }

    /**
     * Renders [html] in an off-screen WebView laid out at A4 width
     * (794 CSS px) and draws it page by page into a [PdfDocument]
     * (595x842 pt). Long invoices paginate by vertical slices.
     * [onResult] is called exactly once, on the main thread.
     */
    private fun renderHtmlToPdf(
        context: Context,
        html: String,
        openStream: () -> OutputStream?,
        verifyWritten: (() -> Long?)? = null,
        onResult: (Boolean) -> Unit
    ) {
        val mainHandler = Handler(Looper.getMainLooper())
        var finished = false
        lateinit var webView: WebView
        lateinit var timeoutRunnable: Runnable
        fun finish(ok: Boolean, reason: String? = null) {
            if (finished) return
            finished = true
            if (!ok) recordPdfError(context, reason ?: "render")
            try { mainHandler.removeCallbacks(timeoutRunnable) }
            catch (t: Throwable) { }
            pendingPdfWebViews.remove(webView)
            try { webView.destroy() } catch (t: Throwable) { }
            onResult(ok)
        }
        try {
            // Whole-document draw so off-screen content is not blank.
            WebView.enableSlowWholeDocumentDraw()
            webView = WebView(context)
            pendingPdfWebViews.add(webView)
            // Cap raster density at 2x: full device density made the
            // off-screen WebView bitmap huge on high-DPI phones and
            // could fail/OOM before any bytes reached the SAF file,
            // leaving the 0-byte file CreateDocument had created.
            val density = (context.resources.displayMetrics.density
                .takeIf { it > 0f } ?: 1f).coerceAtMost(2f)
            val cssWidth = 794f
            val cssPageHeight = 1123f
            val widthPx = (cssWidth * density).roundToInt()
            val pageHeightPx = (cssPageHeight * density).roundToInt()
            webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            webView.settings.javaScriptEnabled = true
            hardenWebView(webView)
            webView.settings.textZoom = 100
            webView.settings.useWideViewPort = false
            webView.settings.loadWithOverviewMode = false
            webView.setInitialScale(100)
            webView.measure(
                View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(pageHeightPx, View.MeasureSpec.EXACTLY)
            )
            webView.layout(0, 0, widthPx, pageHeightPx)
            // Safety net: never leave the user waiting forever.
            timeoutRunnable = Runnable { finish(false, "render-timeout") }
            mainHandler.postDelayed(timeoutRunnable, 30_000L)
            webView.webViewClient = object : WebViewClient() {
                override fun onReceivedError(
                    view: WebView,
                    request: android.webkit.WebResourceRequest?,
                    error: android.webkit.WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        finish(false, "webview-error " + (error?.description ?: ""))
                    }
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    if (finished) return
                    // Give the embedded logo a moment to decode, pin the
                    // page min-height to one A4 page, then read height.
                    mainHandler.postDelayed(Runnable {
                        if (finished) return@Runnable
                        view.evaluateJavascript(
                            "(function(){var p=document.querySelector('.page');" +
                                "if(p){p.style.minHeight='1112px';}" +
                                "return Math.max(document.documentElement.scrollHeight," +
                                "document.body?document.body.scrollHeight:0);})()"
                        ) { value ->
                            if (finished) return@evaluateJavascript
                            try {
                                val cssHeight = value?.trim('"')
                                    ?.toDoubleOrNull()
                                    ?.takeIf { it > 0 }
                                    ?: cssPageHeight.toDouble()
                                // Cap at 50 pages BEFORE measure/layout
                                // so a huge invoice cannot OOM the
                                // whole-document WebView draw.
                                val heightPx = (cssHeight * density)
                                    .roundToInt()
                                    .coerceIn(
                                        pageHeightPx, pageHeightPx * 50
                                    )
                                view.measure(
                                    View.MeasureSpec.makeMeasureSpec(
                                        widthPx, View.MeasureSpec.EXACTLY
                                    ),
                                    View.MeasureSpec.makeMeasureSpec(
                                        heightPx, View.MeasureSpec.EXACTLY
                                    )
                                )
                                view.layout(0, 0, widthPx, heightPx)
                                mainHandler.post(Runnable {
                                    if (finished) return@Runnable
                                    val ok = try {
                                        writePdf(
                                            view, widthPx, heightPx,
                                            pageHeightPx, openStream,
                                            verifyWritten
                                        )
                                    } catch (t: Throwable) {
                                        recordPdfError(context, "write-pdf", t)
                                        false
                                    }
                                    finish(ok, if (ok) null else (lastPdfError ?: "write-pdf"))
                                })
                            } catch (t: Throwable) {
                                recordPdfError(context, "measure", t)
                                finish(false, lastPdfError)
                            }
                        }
                    }, 350L)
                }
            }
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        } catch (t: Throwable) {
            recordPdfError(context, "render-start", t)
            try { finish(false, lastPdfError) } catch (ignored: Throwable) { onResult(false) }
        }
    }

    private fun writePdf(
        webView: WebView,
        widthPx: Int,
        heightPx: Int,
        pageHeightPx: Int,
        openStream: () -> OutputStream?,
        verifyWritten: (() -> Long?)? = null
    ): Boolean {
        val document = PdfDocument()
        try {
            val pageWidthPt = 595
            val pageHeightPt = 842
            val scale = pageWidthPt.toFloat() / widthPx.toFloat()
            val pages = ceil(heightPx.toDouble() / pageHeightPx.toDouble())
                .toInt().coerceIn(1, 50)
            for (pageIndex in 0 until pages) {
                val pageInfo = PdfDocument.PageInfo
                    .Builder(pageWidthPt, pageHeightPt, pageIndex + 1)
                    .create()
                val page = document.startPage(pageInfo)
                val canvas: Canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                canvas.save()
                canvas.scale(scale, scale)
                canvas.translate(0f, -(pageIndex * pageHeightPx).toFloat())
                canvas.clipRect(
                    0f,
                    (pageIndex * pageHeightPx).toFloat(),
                    widthPx.toFloat(),
                    ((pageIndex + 1) * pageHeightPx).toFloat()
                )
                webView.draw(canvas)
                canvas.restore()
                document.finishPage(page)
            }
            // Render fully to memory FIRST and prove the bytes are a
            // real PDF before touching the destination: SAF
            // CreateDocument creates an empty file up front, so any
            // failure while streaming straight into it left a 0-byte
            // «invoice» behind (owner screenshot, v1.10.16).
            val buffer = ByteArrayOutputStream()
            document.writeTo(buffer)
            val bytes = buffer.toByteArray()
            if (bytes.size < 1024 ||
                !bytes.copyOfRange(0, 4).contentEquals(
                    "%PDF".toByteArray(Charsets.US_ASCII)
                )
            ) {
                lastPdfError = "invalid-pdf ${bytes.size}B"
                return false
            }
            val stream = openStream() ?: run {
                lastPdfError = "destination-unavailable"
                return false
            }
            stream.use {
                it.write(bytes)
                it.flush()
            }
            // Prove the destination really holds the bytes (some SAF
            // providers report success on a truncated write).
            val written = try { verifyWritten?.invoke() } catch (t: Throwable) { null }
            if (written != null && written in 1 until bytes.size.toLong()) {
                lastPdfError = "truncated-write $written/${bytes.size}"
                return false
            }
            return true
        } finally {
            document.close()
        }
    }

    private fun buildHtml(
        shopName: String,
        phone: String,
        logoPath: String?,
        currency: CurrencyInfo,
        sale: Sale,
        items: List<SaleItem>,
        customerName: String?,
        customerPointsBalance: Long? = null
    ): String {
        // Reprints keep the sale's own currency, not today's base.
        val saleCurrency =
            InvoiceFormatter.currencyForSale(currency, sale)
        fun money(minor: Long): String =
            escapeHtml(MoneyMath.format(minor, saleCurrency))

        val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .format(Date(sale.createdAt))
        val logoDataUri = logoDataUri(logoPath)
        val change = SaleCalculator.change(sale.paidMinor, sale.totalMinor)
        val remaining = SaleCalculator.remaining(sale.totalMinor, sale.paidMinor)

        val dir = if (AppLanguage.isArabic) "rtl" else "ltr"
        val lang = if (AppLanguage.isArabic) "ar" else "en"
        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html dir=\"").append(dir)
            .append("\" lang=\"").append(lang).append("\"><head>")
        sb.append("<meta charset=\"utf-8\">")
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
        sb.append("<style>").append(premiumCss()).append("</style>")
        sb.append("</head><body><div class=\"page\">")

        // ---- Top: dark MZ band with the huge title; logo + shop opposite ----
        appendHeaderBand(sb, shopName, phone, logoDataUri, tr("فاتورة"), receipt = false)

        sb.append("<div class=\"content\">")
        if (sale.voided) {
            // Prominent void banner: a cancelled invoice must
            // never print/share looking like a valid one.
            sb.append("<div class=\"void-banner\">")
                .append(escapeHtml(tr("ملغاة") + " / VOID"))
                .append("</div>")
        }

        // ---- Bill-to block (start) vs invoice number + date (end) ----
        sb.append("<table class=\"bill-row\"><tr><td class=\"bill-cell\">")
        sb.append("<div class=\"bill-heading\">")
            .append(escapeHtml(tr("فاتورة إلى:")))
            .append("</div>")
        sb.append("<div class=\"customer-name\">")
            .append(
                escapeHtml(
                    customerName?.takeIf { it.isNotBlank() } ?: tr("زبون عابر")
                )
            )
            .append("</div>")
        sb.append("<div class=\"bill-line\"><span class=\"bill-label\">")
            .append(escapeHtml(tr("طريقة الدفع"))).append(":</span> ")
            .append(
                escapeHtml(
                    tr(InvoiceFormatter.paymentMethodLabel(sale.paymentMethod))
                )
            )
            .append("</div>")
        if (sale.soldByName.isNotBlank()) {
            sb.append("<div class=\"bill-line\"><span class=\"bill-label\">")
                .append(escapeHtml(tr("البائع"))).append(":</span> ")
                .append(escapeHtml(sale.soldByName)).append("</div>")
        }
        sb.append("</td><td class=\"invoice-cell\">")
        sb.append("<div class=\"invoice-number ltr\">#").append(sale.id).append("</div>")
        sb.append("<div class=\"invoice-date\">")
            .append(escapeHtml(tr("التاريخ"))).append(": <span class=\"ltr\">")
            .append(escapeHtml(dateText)).append("</span></div>")
        sb.append("</td></tr></table>")

        // ---- Items: NO at the start edge, then item / price / qty / total ----
        sb.append("<table class=\"items\">")
        sb.append("<colgroup><col style=\"width:7%\"><col style=\"width:43%\">")
            .append("<col style=\"width:18%\"><col style=\"width:12%\">")
            .append("<col style=\"width:20%\"></colgroup>")
        sb.append("<tr><th class=\"no\">NO</th><th>")
            .append(escapeHtml(tr("اسم الصنف")))
            .append("</th><th class=\"num\">")
            .append(escapeHtml(tr("سعر القطعة")))
            .append("</th><th class=\"qty\">")
            .append(escapeHtml(tr("العدد")))
            .append("</th><th class=\"num\">")
            .append(escapeHtml(tr("المجموع")))
            .append("</th></tr>")
        for ((index, item) in items.withIndex()) {
            val lineTotal = SaleCalculator.lineTotal(item.priceMinor, item.quantity)
            sb.append("<tr>")
            sb.append("<td class=\"no\"><span class=\"ltr\">")
                .append(index + 1).append("</span></td>")
            sb.append("<td><div class=\"product-name\">")
                .append(escapeHtml(item.productName)).append("</div>")
            if (item.variantName.isNotBlank()) {
                sb.append("<div class=\"sub-line\">")
                    .append(escapeHtml(item.variantName)).append("</div>")
            }
            if (item.addonsText.isNotBlank()) {
                sb.append("<div class=\"sub-line\">+ ")
                    .append(escapeHtml(item.addonsText)).append("</div>")
            }
            if (item.weightGrams > 0) {
                sb.append("<div class=\"sub-line\">")
                    .append(escapeHtml(tr("الوزن"))).append(": <span class=\"ltr\">")
                    .append(
                        escapeHtml(
                            InvoiceFormatter.formatWeightKg(item.weightGrams) +
                                " " + tr("كجم")
                        )
                    )
                    .append("</span></div>")
            }
            sb.append("</td>")
            sb.append("<td class=\"num unit-price\"><span class=\"ltr\">")
                .append(money(item.priceMinor)).append("</span></td>")
            sb.append("<td class=\"qty\"><span class=\"ltr\">")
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
            sb.append("<td class=\"num line-total\"><span class=\"ltr\">")
                .append(money(lineTotal)).append("</span></td>")
            sb.append("</tr>")
        }
        sb.append("</table>")

        // ---- Under the table: totals at the end side. Terms move
        // to the bottom of the invoice in small text (owner note),
        // just above the footer band. ----
        sb.append("<div class=\"under-row\"><div class=\"totals\">")
        totalRow(sb, tr("المجموع الفرعي"), money(sale.subtotalMinor), grand = false)
        val manualDiscountMinor = (sale.discountMinor -
            sale.promoDiscountMinor - sale.loyaltyDiscountMinor)
            .coerceAtLeast(0L)
        if (manualDiscountMinor > 0) {
            totalRow(
                sb, tr("الخصم"), "- " + money(manualDiscountMinor),
                grand = false, kind = "discount"
            )
        }
        if (sale.promoCode.isNotBlank() || sale.promoDiscountMinor > 0) {
            val label = if (sale.promoCode.isNotBlank()) {
                trf("خصم كود %s", sale.promoCode)
            } else {
                tr("خصم الكود")
            }
            totalRow(
                sb, label, "- " + money(sale.promoDiscountMinor),
                grand = false, kind = "discount"
            )
        }
        if (sale.loyaltyDiscountMinor > 0) {
            totalRow(
                sb,
                trf(
                    "خصم نقاط الولاء (%s نقطة)",
                    sale.loyaltyPointsRedeemed
                ),
                "- " + money(sale.loyaltyDiscountMinor),
                grand = false, kind = "discount"
            )
        }
        totalRow(sb, tr("المجموع"), money(sale.totalMinor), grand = true)
        totalRow(
            sb, tr("المدفوع"), money(sale.paidMinor),
            grand = false, kind = "paid"
        )
        if (sale.paymentMethod == "split") {
            if (sale.cashPaidMinor > 0) {
                totalRow(
                    sb, tr("مدفوع نقداً"), money(sale.cashPaidMinor),
                    grand = false, kind = "split"
                )
            }
            if (sale.transferPaidMinor > 0) {
                totalRow(
                    sb, tr("مدفوع تحويل"), money(sale.transferPaidMinor),
                    grand = false, kind = "split"
                )
            }
        }
        if (change > 0 && sale.creditMinor == 0L) {
            totalRow(
                sb, tr("الباقي للعميل"), money(change),
                grand = false, kind = "change"
            )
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
            totalRow(
                sb, tr("المتبقي ديناً"), money(remainingDue),
                grand = false, kind = "debt"
            )
        }
        if (sale.loyaltyPointsEarned > 0) {
            totalRow(
                sb, tr("نقاط ولاء مكتسبة"),
                trf("%s نقطة", sale.loyaltyPointsEarned),
                grand = false, kind = "paid"
            )
        }
        if (customerPointsBalance != null &&
            (sale.loyaltyPointsEarned > 0 ||
                sale.loyaltyPointsRedeemed > 0 ||
                customerPointsBalance > 0)
        ) {
            totalRow(
                sb, tr("رصيد نقاط الولاء"),
                trf("%s نقطة", customerPointsBalance),
                grand = false, kind = "paid"
            )
        }
        sb.append("</div></div>")

        // Push the thanks line, terms and footer band toward the
        // page bottom.
        sb.append("<div class=\"spacer\"></div>")
        sb.append("<p class=\"thanks\">")
            .append(escapeHtml(tr("مع خالص الشكر"))).append("</p>")
        // Terms & instructions: small text at the very bottom of
        // the invoice, directly above the footer band.
        sb.append("<div class=\"terms-block\">")
        sb.append("<span class=\"terms-heading\">")
            .append(escapeHtml(tr("القواعد والتعليمات:")))
            .append("</span> ")
        sb.append("<span class=\"terms-text\">")
            .append(
                escapeHtml(
                    tr(
                        "لا يمكن استرجاع أو استبدال البضائع بعد مرور 14 يوماً من تاريخ الشراء إلا في حالة وجود عيب مصنعي. يجب إحضار الفاتورة الأصلية عند الاسترجاع أو الاستبدال."
                    )
                )
            ).append("</span></div>")
        sb.append("</div>")
        appendFooterBand(sb, phone)
        sb.append("</div></body></html>")
        return sb.toString()
    }

    /**
     * Full-width header band (v1.10.6, owner note): the blue band
     * closes across the entire invoice width, with the huge white
     * document title on the start side and the shop logo, name and
     * phone integrated inside the band on the opposite side.
     */
    private fun appendHeaderBand(
        sb: StringBuilder,
        shopName: String,
        phone: String,
        logoDataUri: String?,
        docTitle: String,
        receipt: Boolean
    ) {
        sb.append("<div class=\"header-band\">")
        sb.append("<div class=\"doc-title")
        if (receipt) sb.append(" receipt-title")
        sb.append("\">").append(escapeHtml(docTitle)).append("</div>")
        sb.append("<div class=\"shop-identity\">")
        if (logoDataUri != null) {
            sb.append("<span class=\"logo-chip\">")
                .append("<img class=\"logo\" src=\"").append(logoDataUri)
                .append("\" alt=\"\"></span>")
        }
        sb.append("<div class=\"shop-text\">")
        sb.append("<div class=\"shop-name\">").append(escapeHtml(shopName))
            .append("</div>")
        if (phone.isNotBlank()) {
            sb.append("<div class=\"shop-phone\">")
                .append(escapeHtml(tr("هاتف")))
                .append(": <span class=\"ltr phone-spaced\">")
                .append(escapeHtml(phone)).append("</span></div>")
        }
        sb.append("</div></div></div>")
    }

    /** Dark full-width footer band: shop phone opposite CASHIER by MZ. */
    private fun appendFooterBand(sb: StringBuilder, phone: String) {
        sb.append("<div class=\"footer-band\"><table class=\"footer-table\"><tr><td>")
        if (phone.isNotBlank()) {
            sb.append("<span class=\"footer-phone\">&#9742; <span class=\"ltr\">")
                .append(escapeHtml(phone)).append("</span></span>")
        }
        sb.append("</td><td class=\"footer-brand\">CASHIER</td>")
        sb.append("</tr></table></div>")
    }

    private fun totalRow(
        sb: StringBuilder,
        label: String,
        amountHtml: String,
        grand: Boolean,
        kind: String = ""
    ) {
        val rowClass = when {
            grand -> "row grand"
            kind.isNotBlank() -> "row $kind"
            else -> "row"
        }
        sb.append("<div class=\"").append(rowClass).append("\">")
        sb.append("<span>").append(escapeHtml(label)).append("</span>")
        sb.append("<span class=\"amount ltr\">").append(amountHtml).append("</span>")
        sb.append("</div>")
    }

    /**
     * MZ identity for the invoice and the return / Z receipt, laid out
     * like the owner's sample invoice: deep blue #0B3C8C, logo blue
     * #0E7FE0, cyan #22C3EE. WebView print-safe CSS only (tables and
     * basic flex, exact colors, no shadows).
     */
    private fun premiumCss(): String = """
        @page { margin: 0; }
        * {
          box-sizing: border-box;
          -webkit-print-color-adjust: exact;
          print-color-adjust: exact;
        }
        html, body { margin: 0; padding: 0; width: 100%; }
        body {
          font-family: sans-serif;
          color: #132A4A;
          background: #ffffff;
          font-size: 15px;
          line-height: 1.45;
        }
        .page {
          display: flex; flex-direction: column; min-height: 99vh;
          width: 100%; margin: 0; padding: 0;
        }
        /* Header/footer bands are full-bleed: they cover the whole
           invoice width edge-to-edge with no white page margins;
           only the inner content keeps its padding. */
        .header-band {
          width: 100%; margin: 0; border-radius: 0;
          background: linear-gradient(135deg, #0B3C8C 0%, #0E7FE0 78%, #22C3EE 145%);
          display: flex; justify-content: space-between; align-items: center;
          padding: 26px 34px; gap: 24px;
        }
        .doc-title {
          font-size: 58px; font-weight: 800; line-height: 1.15;
          color: #ffffff; word-break: break-word; flex: 0 1 auto;
        }
        .doc-title.receipt-title { font-size: 36px; }
        .shop-identity {
          display: flex; align-items: center; gap: 14px;
          flex: 0 1 auto; min-width: 0;
        }
        .logo-chip {
          display: inline-block; background: #ffffff;
          border-radius: 12px; padding: 6px 10px; line-height: 0;
          flex: 0 0 auto;
        }
        .logo { max-height: 64px; max-width: 150px; object-fit: contain; }
        .shop-text { min-width: 0; }
        .shop-name {
          font-size: 25px; font-weight: 800; line-height: 1.3;
          color: #ffffff; word-break: break-word;
        }
        .shop-phone {
          font-size: 14px; color: rgba(255,255,255,0.9);
          font-weight: 700; margin-top: 4px;
        }
        .phone-spaced { letter-spacing: 2px; }
        .content {
          flex: 1 1 auto; display: flex; flex-direction: column;
          padding: 20px 34px 14px 34px;
        }
        .void-banner {
          background: #B3261E; color: #ffffff; text-align: center;
          font-size: 30px; font-weight: 800; letter-spacing: 2px;
          padding: 10px 12px; margin-bottom: 16px;
          border: 3px solid #7A1710; border-radius: 8px;
        }
        .bill-row { width: 100%; border-collapse: collapse; }
        .bill-row td { vertical-align: top; padding: 0; }
        td.bill-cell { width: 55%; }
        td.invoice-cell { text-align: end; }
        .bill-heading {
          font-size: 17px; font-weight: 800; color: #0E7FE0;
        }
        .customer-name {
          font-size: 21px; font-weight: 800; color: #132A4A;
          border-bottom: 2px dashed #9DBBDD;
          padding-bottom: 5px; margin-top: 4px; width: 88%;
          word-break: break-word;
        }
        .bill-line {
          font-size: 15px; color: #132A4A; font-weight: 700;
          border-bottom: 1px dashed #C4D6EE;
          padding-bottom: 5px; margin-top: 10px; width: 88%;
          word-break: break-word;
        }
        .bill-label { color: #5E7191; }
        .invoice-number {
          font-size: 36px; font-weight: 800; color: #0B3C8C; line-height: 1.2;
        }
        .invoice-date { font-size: 14px; color: #5E7191; margin-top: 5px; }
        table.items {
          width: 100%; border-collapse: collapse;
          font-size: 15px; margin-top: 24px;
        }
        table.items th {
          background: linear-gradient(135deg, #0B3C8C, #0E7FE0);
          color: #ffffff; font-weight: 800; font-size: 15px;
          padding: 12px; text-align: start;
        }
        table.items th.no, table.items td.no { text-align: center; }
        table.items th.qty, table.items td.qty { text-align: center; }
        table.items th.num, table.items td.num { text-align: end; }
        table.items th + th { border-inline-start: 1px solid #2E6DB8; }
        table.items td {
          padding: 11px 12px; background: #ffffff;
          border-bottom: 1px solid #DCE7F5; vertical-align: top;
        }
        table.items td + td { border-inline-start: 1px solid #E6EEF8; }
        table.items tr:nth-child(even) td { background: #F4F8FE; }
        table.items tr:last-child td { border-bottom: 2px solid #0E7FE0; }
        td.no { color: #5E7191; font-weight: 800; }
        .product-name { font-weight: 800; color: #132A4A; word-break: break-word; }
        .sub-line {
          font-size: 12.5px; color: #5E7191; margin-top: 3px;
          line-height: 1.4; word-break: break-word;
        }
        td.qty { font-weight: 800; color: #0B3C8C; }
        .unit-price { color: #42597A; }
        .line-total { font-weight: 800; color: #0B3C8C; }
        /* Totals block spans the full table width (owner note):
           the total band and the separator lines of the rows
           below it (paid/change/debt) align edge-to-edge with
           the items table, like the other bands. */
        .under-row { width: 100%; margin-top: 20px; }
        .under-row .totals { width: 100%; }
        .terms-block {
          margin-top: 14px; padding-top: 10px;
          border-top: 1px solid #DCE7F5;
        }
        .terms-heading {
          font-size: 11.5px; font-weight: 800; color: #0B3C8C;
        }
        .terms-text {
          font-size: 11.5px; line-height: 1.7; color: #40536E;
        }
        .totals .row {
          display: flex; justify-content: space-between; align-items: center;
          padding: 8px 2px; font-size: 15px;
          border-bottom: 1px solid #DCE7F5;
        }
        .totals .row .amount {
          font-weight: 800; color: #132A4A;
          white-space: nowrap; padding-inline-start: 14px;
        }
        .totals .row.discount .amount { color: #B42318; }
        .totals .row.grand {
          font-size: 23px; font-weight: 800; color: #ffffff;
          background: linear-gradient(135deg, #0B3C8C, #0E7FE0);
          padding: 13px 14px; border-bottom: none; border-radius: 0;
          margin: 6px 0;
        }
        .totals .row.grand .amount { color: #ffffff; font-size: 24px; }
        .totals .row.split { color: #5E7191; padding-inline-start: 26px; }
        .totals .row.change .amount { color: #12733F; }
        .totals .row.debt .amount { color: #9A5B00; }
        table.rows-card { width: 100%; border-collapse: collapse; }
        table.rows-card td {
          padding: 10px 14px; border-bottom: 1px solid #DCE7F5;
          font-size: 15px; background: #ffffff; vertical-align: top;
          word-break: break-word;
        }
        table.rows-card td + td { border-inline-start: 1px solid #E6EEF8; }
        table.rows-card td.v {
          text-align: end; font-weight: 800; color: #0B3C8C;
          padding-inline-start: 18px;
        }
        table.rows-card tr.head td {
          background: linear-gradient(135deg, #0B3C8C, #0E7FE0);
          color: #ffffff; font-weight: 800; font-size: 15px;
          padding-top: 11px; padding-bottom: 11px;
        }
        .spacer { flex: 1 1 auto; min-height: 22px; }
        .thanks {
          text-align: center; font-size: 31px; font-weight: 800;
          color: #0B3C8C; margin: 26px 0 16px 0;
        }
        .footer-band {
          width: 100%; margin: 0; border-radius: 0;
          background: linear-gradient(135deg, #0B3C8C 0%, #0E7FE0 82%, #22C3EE 150%);
          color: #ffffff; padding: 15px 34px;
        }
        .footer-table { width: 100%; border-collapse: collapse; }
        .footer-table td { padding: 0; vertical-align: middle; }
        .footer-phone { font-size: 15px; font-weight: 700; letter-spacing: 1px; }
        .footer-brand {
          text-align: end; font-size: 12px; font-weight: 800;
          letter-spacing: 2px; white-space: nowrap;
        }
        .ltr { direction: ltr; unicode-bidi: embed; display: inline-block; }
    """.trimIndent()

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
        } catch (e: OutOfMemoryError) {
            null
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
