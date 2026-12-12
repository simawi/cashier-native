package com.moaz.cashier.printer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.ui.tr
import com.moaz.cashier.util.InvoiceFormatter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renders receipts to a monochrome-friendly [Bitmap] at the printer's
 * dot width (384 for 58mm, 576 for 80mm). Drawing text with Android
 * Canvas gives correct Arabic shaping/RTL on every thermal printer,
 * including models with no Arabic code page.
 */
object ReceiptRenderer {

    fun renderInvoice(
        dotsWidth: Int,
        shopName: String,
        phone: String,
        logoPath: String?,
        currency: CurrencyInfo,
        sale: Sale,
        items: List<SaleItem>,
        customerName: String?
    ): Bitmap {
        // Height grows with the item count (title wraps + addons +
        // amount row per item); Renderer also grows its canvas on
        // demand, so a long invoice is never silently truncated.
        val estimatedHeight = 1400 + items.sumOf { item ->
            220 + item.productName.length * 4 +
                item.variantName.length * 4 + item.addonsText.length * 4
        }
        val r = Renderer(dotsWidth, estimatedHeight)
        r.logo(logoPath)
        r.centered(shopName, r.titleSize, bold = true)
        if (phone.isNotBlank()) {
            r.centered(tr("هاتف") + ": " + phone, r.smallSize)
        }
        r.divider()
        val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .format(Date(sale.createdAt))
        r.row(tr("فاتورة رقم"), sale.id.toString())
        r.row(tr("التاريخ"), dateText)
        r.row(
            tr("العميل"),
            customerName?.takeIf { it.isNotBlank() } ?: tr("زبون عابر")
        )
        r.row(
            tr("طريقة الدفع"),
            tr(InvoiceFormatter.paymentMethodLabel(sale.paymentMethod))
        )
        if (sale.soldByName.isNotBlank()) {
            r.row(tr("البائع"), sale.soldByName)
        }
        r.divider()
        fun money(minor: Long): String = MoneyMath.format(minor, currency)
        for (item in items) {
            // v1.9.0: variant name, addons and weight on the item.
            // priceMinor is the effective charged unit price; weight
            // lines have quantity 1, so it is the weighed line price.
            val title = if (item.variantName.isNotBlank()) {
                item.productName + " — " + item.variantName
            } else {
                item.productName
            }
            r.wrapped(title, r.bodySize, bold = true)
            if (item.addonsText.isNotBlank()) {
                r.wrapped("+ " + item.addonsText, r.smallSize)
            }
            val lineTotal = SaleCalculator.lineTotal(item.priceMinor, item.quantity)
            if (item.weightGrams > 0) {
                r.row(
                    InvoiceFormatter.formatWeightKg(item.weightGrams) +
                        " " + tr("كجم"),
                    money(lineTotal)
                )
            } else {
                r.row(
                    item.quantity.toString() + " × " + money(item.priceMinor),
                    money(lineTotal)
                )
            }
        }
        r.divider()
        r.row(tr("المجموع الفرعي"), money(sale.subtotalMinor))
        if (sale.discountMinor > 0) {
            r.row(tr("الخصم"), money(sale.discountMinor))
        }
        if (sale.promoCode.isNotBlank() || sale.promoDiscountMinor > 0) {
            val label = if (sale.promoCode.isNotBlank()) {
                tr("خصم كود") + " " + sale.promoCode
            } else {
                tr("خصم الكود")
            }
            r.row(label, money(sale.promoDiscountMinor))
        }
        r.grandRow(tr("الإجمالي"), money(sale.totalMinor))
        r.row(tr("المدفوع"), money(sale.paidMinor))
        if (sale.cashPaidMinor > 0 && sale.paymentMethod == "split") {
            r.row(tr("نقدي"), money(sale.cashPaidMinor))
        }
        if (sale.transferPaidMinor > 0 && sale.paymentMethod == "split") {
            r.row(tr("تحويل"), money(sale.transferPaidMinor))
        }
        val change = SaleCalculator.change(sale.paidMinor, sale.totalMinor)
        if (change > 0 && sale.creditMinor == 0L) {
            r.row(tr("الباقي للعميل"), money(change))
        }
        if (sale.creditMinor > 0) {
            r.row(tr("المتبقي ديناً"), money(sale.creditMinor), bold = true)
        }
        r.divider()
        r.centered(tr("شكراً لزيارتكم"), r.bodySize, bold = true)
        r.footer()
        return r.finish()
    }

    /** Generic titled label/value receipt (return receipt, Z-report). */
    fun renderRows(
        dotsWidth: Int,
        shopName: String,
        phone: String,
        logoPath: String?,
        title: String,
        rows: List<Pair<String, String?>>
    ): Bitmap {
        val r = Renderer(dotsWidth, 1200 + rows.size * 160)
        r.logo(logoPath)
        r.centered(shopName, r.titleSize, bold = true)
        if (phone.isNotBlank()) {
            r.centered(tr("هاتف") + ": " + phone, r.smallSize)
        }
        r.centered(title, r.bodySize + 4f, bold = true)
        r.divider()
        for ((label, value) in rows) {
            if (value == null) {
                r.divider()
                r.wrapped(label, r.bodySize, bold = true)
            } else {
                r.row(label, value)
            }
        }
        r.divider()
        r.footer()
        return r.finish()
    }

    fun renderTest(
        dotsWidth: Int,
        shopName: String,
        paperWidthMm: Int
    ): Bitmap {
        val r = Renderer(dotsWidth)
        r.centered(shopName, r.titleSize, bold = true)
        r.centered(tr("اختبار طباعة"), r.bodySize + 4f, bold = true)
        r.divider()
        r.centered(
            tr("الطابعة متصلة وتعمل بنجاح"),
            r.bodySize
        )
        r.row(tr("عرض الورق"), paperWidthMm.toString() + "mm")
        r.row(
            tr("التاريخ"),
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        )
        r.row("1234567890", "1,250.50")
        r.divider()
        r.footer()
        return r.finish()
    }

    private class Renderer(
        private val width: Int,
        estimatedHeight: Int = 6000
    ) {
        private val pad = 14f
        private val contentWidth = (width - pad * 2).toInt()
        val titleSize = if (width <= 384) 34f else 42f
        val bodySize = if (width <= 384) 25f else 30f
        val smallSize = if (width <= 384) 21f else 25f

        // Canvas sized from the caller's estimate and grown on
        // demand in ensureSpace(); cropped to used height in finish().
        private var bitmap: Bitmap = Bitmap.createBitmap(
            width, estimatedHeight.coerceAtLeast(800),
            Bitmap.Config.ARGB_8888
        )
        private var canvas = Canvas(bitmap)
        private var y = 16f

        init {
            canvas.drawColor(Color.WHITE)
        }

        /** Grows the canvas so [needed] more pixels fit below y. */
        private fun ensureSpace(needed: Float) {
            if (y + needed <= bitmap.height) return
            val newHeight = maxOf(
                bitmap.height * 2,
                (y + needed + 400f).toInt()
            )
            val grown = Bitmap.createBitmap(
                width, newHeight, Bitmap.Config.ARGB_8888
            )
            val grownCanvas = Canvas(grown)
            grownCanvas.drawColor(Color.WHITE)
            grownCanvas.drawBitmap(bitmap, 0f, 0f, null)
            bitmap = grown
            canvas = grownCanvas
        }

        private fun paint(size: Float, bold: Boolean): TextPaint {
            return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = size
                typeface = if (bold) {
                    Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                } else {
                    Typeface.DEFAULT
                }
            }
        }

        fun logo(logoPath: String?) {
            if (logoPath.isNullOrBlank()) return
            try {
                val file = File(logoPath)
                if (!file.exists() || file.length() == 0L) return
                // Bounds first + downsample: never decode a huge
                // logo at full size just to print it small.
                val bounds = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeFile(logoPath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return
                var sampleSize = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) /
                    (sampleSize * 2) >= width
                ) {
                    sampleSize *= 2
                }
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                val source = BitmapFactory.decodeFile(logoPath, options)
                    ?: return
                val maxWidth = width * 0.55f
                val maxHeight = width * 0.38f
                val scale = minOf(
                    maxWidth / source.width,
                    maxHeight / source.height,
                    1f
                )
                val w = source.width * scale
                val h = source.height * scale
                val left = (width - w) / 2f
                ensureSpace(h + 20f)
                val dest = RectF(left, y, left + w, y + h)
                canvas.drawBitmap(source, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
                y += h + 10f
            } catch (e: Exception) {
                // A broken logo must never block printing.
            }
        }

        fun centered(text: String, size: Float, bold: Boolean = false) {
            val layout = staticLayout(text, paint(size, bold), Layout.Alignment.ALIGN_CENTER)
            ensureSpace(layout.height + 16f)
            drawLayout(layout, pad)
            y += 6f
        }

        fun wrapped(text: String, size: Float, bold: Boolean = false) {
            val layout = staticLayout(text, paint(size, bold), Layout.Alignment.ALIGN_NORMAL)
            ensureSpace(layout.height + 16f)
            drawLayout(layout, pad)
            y += 2f
        }

        /** Label on the right (RTL start), value on the left. */
        fun row(label: String, value: String, bold: Boolean = false) {
            ensureSpace(bodySize * 3.2f)
            val labelPaint = paint(bodySize, bold)
            val valuePaint = paint(bodySize, true)
            val valueWidth = valuePaint.measureText(value)
            val labelWidth = labelPaint.measureText(label)
            val lineHeight = bodySize * 1.35f
            if (labelWidth + valueWidth + 24f > contentWidth) {
                // Long label: stack label above value.
                wrapped(label, bodySize, bold)
                val baseline = y + bodySize
                canvas.drawText(value, pad, baseline, valuePaint)
                y += lineHeight + 4f
                return
            }
            val baseline = y + bodySize
            canvas.drawText(value, pad, baseline, valuePaint)
            val labelX = width - pad - labelWidth
            canvas.drawText(label, labelX, baseline, labelPaint)
            y += lineHeight + 4f
        }

        fun grandRow(label: String, value: String) {
            ensureSpace(bodySize * 3.4f)
            y += 4f
            line(thick = true)
            val size = bodySize + 8f
            val labelPaint = paint(size, true)
            val valuePaint = paint(size, true)
            val baseline = y + size
            canvas.drawText(value, pad, baseline, valuePaint)
            val labelWidth = labelPaint.measureText(label)
            canvas.drawText(label, width - pad - labelWidth, baseline, labelPaint)
            y += size * 1.4f + 4f
            line(thick = true)
        }

        fun divider() {
            ensureSpace(40f)
            y += 6f
            val p = Paint().apply {
                color = Color.BLACK
                strokeWidth = 2f
                pathEffect = android.graphics.DashPathEffect(
                    floatArrayOf(8f, 6f), 0f
                )
            }
            canvas.drawLine(pad, y, width - pad, y, p)
            y += 14f
        }

        private fun line(thick: Boolean) {
            ensureSpace(30f)
            val p = Paint().apply {
                color = Color.BLACK
                strokeWidth = if (thick) 4f else 2f
            }
            canvas.drawLine(pad, y, width - pad, y, p)
            y += 12f
        }

        fun footer() {
            y += 8f
            centered("CASHIER by MZ", smallSize)
        }

        fun finish(): Bitmap {
            val height = minOf((y + 24f).toInt(), bitmap.height)
                .coerceAtLeast(1)
            return Bitmap.createBitmap(bitmap, 0, 0, width, height)
        }

        private fun staticLayout(
            text: String,
            paint: TextPaint,
            alignment: Layout.Alignment
        ): StaticLayout {
            return StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(alignment)
                .setLineSpacing(2f, 1.1f)
                .setIncludePad(false)
                .build()
        }

        private fun drawLayout(layout: StaticLayout, x: Float) {
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height.toFloat()
        }
    }
}
