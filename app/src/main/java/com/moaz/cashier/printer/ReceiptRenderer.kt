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
import com.moaz.cashier.ui.AppLanguage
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
 *
 * Sample-style monochrome design: a big full-bleed black header
 * band with the huge white invoice title, shop logo and name below
 * it (side by side when they fit the narrow paper, stacked when
 * they do not), an invoice-to customer block, prominent invoice
 * number/date, NO.-numbered items, the grand total large inside a
 * thick rounded box, a large centered thank-you, and a dark footer
 * band with the shop phone and CASHIER by MZ in white. Pure black
 * on white only, so it stays crisp on thermal paper. No tax line:
 * totals are subtotal, discount, promo, total, paid, split parts,
 * change and remaining debt only.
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
        customerName: String?,
        customerPointsBalance: Long? = null
    ): Bitmap {
        // Height grows with the item count (title wraps + addons +
        // amount row per item); Renderer also grows its canvas on
        // demand, so a long invoice is never silently truncated.
        val estimatedHeight = 2200 + items.sumOf { item ->
            280 + item.productName.length * 4 +
                item.variantName.length * 4 + item.addonsText.length * 4
        }
        val r = Renderer(dotsWidth, estimatedHeight)
        // Big black header band, huge white «فاتورة».
        r.heroBand(tr("فاتورة"))
        if (sale.voided) {
            // Prominent void band directly under the title: a
            // cancelled invoice never prints looking valid.
            r.heroBand(tr("ملغاة") + " / VOID")
        }
        // Shop logo + name below the band.
        r.shopIdentity(shopName, logoPath)
        r.solidDivider()
        // «فاتورة إلى:» customer block. No translation key exists for
        // that phrase, so branch on language instead of mixing them.
        r.customerBlock(
            if (AppLanguage.isArabic) "فاتورة إلى:" else "Invoice to:",
            customerName?.takeIf { it.isNotBlank() } ?: tr("زبون عابر")
        )
        r.dashedDivider()
        // Invoice number and date, prominent.
        r.row(
            tr("فاتورة رقم"), "#" + sale.id.toString(),
            bold = true, size = r.bodySize + 6f, leader = true
        )
        val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .format(Date(sale.createdAt))
        r.row(
            tr("التاريخ"), dateText,
            bold = true, size = r.metaSize + 2f, leader = true
        )
        r.row(
            tr("طريقة الدفع"),
            tr(InvoiceFormatter.paymentMethodLabel(sale.paymentMethod)),
            size = r.metaSize, leader = true
        )
        if (sale.soldByName.isNotBlank()) {
            r.row(tr("البائع"), sale.soldByName, size = r.metaSize, leader = true)
        }
        r.solidDivider()
        r.itemsHeader()
        // Reprints keep the sale's own currency, not today's base.
        val saleCurrency =
            InvoiceFormatter.currencyForSale(currency, sale)
        fun money(minor: Long): String =
            MoneyMath.format(minor, saleCurrency)
        for ((index, item) in items.withIndex()) {
            // v1.9.0: variant name, addons and weight on the item.
            // priceMinor is the effective charged unit price; weight
            // lines have quantity 1, so it is the weighed line price.
            // NO. numbering, ordered so the line keeps the reading
            // direction (and alignment) of the product name.
            r.wrapped(
                if (AppLanguage.isArabic) {
                    item.productName + "  (NO. " + (index + 1).toString() + ")"
                } else {
                    "NO. " + (index + 1).toString() + "  " + item.productName
                },
                r.bodySize, bold = true
            )
            if (item.variantName.isNotBlank()) {
                r.wrapped("— " + item.variantName, r.smallSize, indent = 16f)
            }
            if (item.addonsText.isNotBlank()) {
                r.wrapped("+ " + item.addonsText, r.smallSize, indent = 16f)
            }
            val lineTotal = SaleCalculator.lineTotal(item.priceMinor, item.quantity)
            if (item.weightGrams > 0) {
                r.row(
                    InvoiceFormatter.formatWeightKg(item.weightGrams) +
                        " " + tr("كجم"),
                    money(lineTotal),
                    indent = 10f, leader = true
                )
            } else {
                r.row(
                    item.quantity.toString() + " × " + money(item.priceMinor),
                    money(lineTotal),
                    indent = 10f, leader = true
                )
            }
            if (index < items.lastIndex) {
                r.itemDivider()
            }
        }
        r.solidDivider()
        r.row(tr("المجموع الفرعي"), money(sale.subtotalMinor), leader = true)
        val manualDiscountMinor = (sale.discountMinor -
            sale.promoDiscountMinor - sale.loyaltyDiscountMinor)
            .coerceAtLeast(0L)
        if (manualDiscountMinor > 0) {
            r.row(tr("الخصم"), money(manualDiscountMinor), leader = true)
        }
        if (sale.promoCode.isNotBlank() || sale.promoDiscountMinor > 0) {
            val label = if (sale.promoCode.isNotBlank()) {
                tr("خصم كود") + " " + sale.promoCode
            } else {
                tr("خصم الكود")
            }
            r.row(label, money(sale.promoDiscountMinor), leader = true)
        }
        if (sale.loyaltyDiscountMinor > 0) {
            r.row(
                tr("خصم نقاط الولاء") + " (" +
                    sale.loyaltyPointsRedeemed + " " +
                    tr("نقطة") + ")",
                money(sale.loyaltyDiscountMinor),
                leader = true
            )
        }
        r.totalBox(tr("الإجمالي"), money(sale.totalMinor))
        r.row(tr("المدفوع"), money(sale.paidMinor), leader = true)
        if (sale.cashPaidMinor > 0 && sale.paymentMethod == "split") {
            r.row(tr("نقدي"), money(sale.cashPaidMinor), indent = 10f, leader = true)
        }
        if (sale.transferPaidMinor > 0 && sale.paymentMethod == "split") {
            r.row(tr("تحويل"), money(sale.transferPaidMinor), indent = 10f, leader = true)
        }
        val change = SaleCalculator.change(sale.paidMinor, sale.totalMinor)
        if (change > 0 && sale.creditMinor == 0L) {
            r.row(tr("الباقي للعميل"), money(change), leader = true)
        }
        if (sale.creditMinor > 0) {
            r.row(
                tr("المتبقي ديناً"), money(sale.creditMinor),
                bold = true, size = r.bodySize + 2f, leader = true
            )
        }
        if (sale.loyaltyPointsEarned > 0) {
            r.row(
                tr("نقاط ولاء مكتسبة"),
                sale.loyaltyPointsEarned.toString() + " " +
                    tr("نقطة"),
                leader = true
            )
        }
        if (customerPointsBalance != null &&
            (sale.loyaltyPointsEarned > 0 ||
                sale.loyaltyPointsRedeemed > 0 ||
                customerPointsBalance > 0)
        ) {
            r.row(
                tr("رصيد نقاط الولاء"),
                customerPointsBalance.toString() + " " +
                    tr("نقطة"),
                bold = true, leader = true
            )
        }
        r.dashedDivider()
        // Large centered thank-you. «مع خالص الشكر» has no key in
        // Translations.kt, so the existing key is used as instructed.
        r.thankYou(tr("مع خالص الشكر"))
        // Terms & instructions in small text at the bottom,
        // directly above the full-width footer band (owner note).
        // Hero/footer bands already draw 0..width edge-to-edge.
        r.wrapped(
            tr("القواعد والتعليمات:") + " " + tr(
                "لا يمكن استرجاع أو استبدال البضائع بعد مرور 14 يوماً من تاريخ الشراء إلا في حالة وجود عيب مصنعي. يجب إحضار الفاتورة الأصلية عند الاسترجاع أو الاستبدال."
            ),
            r.smallSize
        )
        r.footer(phone)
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
        val r = Renderer(dotsWidth, 2000 + rows.size * 180)
        // Same visual language as the invoice: hero band, shop
        // identity below it, dark footer band with phone + brand.
        r.heroBand(title)
        r.shopIdentity(shopName, logoPath)
        r.solidDivider()
        for ((label, value) in rows) {
            if (value == null) {
                r.sectionBand(label)
            } else {
                r.row(label, value, leader = true)
            }
        }
        r.dashedDivider()
        r.footer(phone)
        return r.finish()
    }

    fun renderTest(
        dotsWidth: Int,
        shopName: String,
        paperWidthMm: Int
    ): Bitmap {
        val r = Renderer(dotsWidth)
        // Same visual language as the invoice.
        r.heroBand(tr("اختبار طباعة"))
        r.shopIdentity(shopName, null)
        r.solidDivider()
        r.centeredWithRules(tr("الطابعة متصلة وتعمل بنجاح"), r.bodySize)
        r.dashedDivider()
        r.row(tr("عرض الورق"), paperWidthMm.toString() + "mm", leader = true)
        r.row(
            tr("التاريخ"),
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()),
            leader = true
        )
        r.row("1234567890", "1,250.50", leader = true)
        r.dashedDivider()
        r.footer("")
        return r.finish()
    }

    private class Renderer(
        private val width: Int,
        estimatedHeight: Int = 6000
    ) {
        private val pad = 16f
        private val contentWidth = (width - pad * 2).toInt()
        val titleSize = if (width <= 384) 40f else 50f
        val bodySize = if (width <= 384) 26f else 31f
        val metaSize = if (width <= 384) 24f else 28f
        val smallSize = if (width <= 384) 21f else 26f
        private val grandSize = if (width <= 384) 36f else 44f
        private val bandSize = if (width <= 384) 30f else 36f
        private val heroSize = if (width <= 384) 66f else 84f
        private val thankSize = if (width <= 384) 36f else 44f

        // Canvas sized from the caller's estimate and grown on
        // demand in ensureSpace(); cropped to used height in finish().
        private var bitmap: Bitmap = Bitmap.createBitmap(
            width, estimatedHeight.coerceAtLeast(800),
            Bitmap.Config.ARGB_8888
        )
        private var canvas = Canvas(bitmap)
        private var y = 0f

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

        private fun paint(
            size: Float,
            bold: Boolean,
            color: Int = Color.BLACK
        ): TextPaint {
            return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = size
                typeface = if (bold) {
                    Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                } else {
                    Typeface.DEFAULT
                }
            }
        }

        private fun fillPaint(color: Int): Paint {
            return Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.FILL
            }
        }

        private fun strokePaint(strokeWidth: Float): Paint {
            return Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
            }
        }

        // ------------------------------------------------ header

        /**
         * Big full-bleed black header band with the title huge in
         * white («فاتورة» on invoices). The size shrinks just enough
         * for a long title (return/Z-report) to fit, then wraps.
         */
        fun heroBand(text: String) {
            var size = heroSize
            while (size > bandSize &&
                paint(size, bold = true).measureText(text) > contentWidth - 24f
            ) {
                size -= 4f
            }
            val layout = staticLayout(
                text,
                paint(size, bold = true, color = Color.WHITE),
                Layout.Alignment.ALIGN_CENTER,
                contentWidth - 16
            )
            val bandHeight = layout.height + if (width <= 384) 44f else 54f
            ensureSpace(bandHeight + 10f)
            canvas.drawRect(
                0f, y, width.toFloat(), y + bandHeight,
                fillPaint(Color.BLACK)
            )
            drawLayoutAt(
                layout, pad + 8f,
                y + (bandHeight - layout.height) / 2f
            )
            y += bandHeight + 6f
        }

        /**
         * Shop logo + name below the header band. Side by side when
         * the name fits beside the logo on the narrow paper (name at
         * the reading start, logo opposite), stacked otherwise.
         */
        fun shopIdentity(shopName: String, logoPath: String?) {
            val logo = decodeLogo(logoPath)
            if (logo == null) {
                y += 10f
                centered(shopName, titleSize, bold = true)
                return
            }
            val maxLogoWidth = width * 0.34f
            val maxLogoHeight = if (width <= 384) 92f else 114f
            val scale = minOf(
                maxLogoWidth / logo.width,
                maxLogoHeight / logo.height,
                1f
            )
            val logoW = logo.width * scale
            val logoH = logo.height * scale
            val nameWidth = (contentWidth - logoW - 20f).toInt()
                .coerceAtLeast(80)
            var nameSize = titleSize
            var nameLayout = staticLayout(
                shopName, paint(nameSize, bold = true),
                Layout.Alignment.ALIGN_NORMAL, nameWidth
            )
            while (nameLayout.lineCount > 2 && nameSize > bodySize) {
                nameSize -= 2f
                nameLayout = staticLayout(
                    shopName, paint(nameSize, bold = true),
                    Layout.Alignment.ALIGN_NORMAL, nameWidth
                )
            }
            if (nameLayout.lineCount <= 2) {
                val rowHeight = maxOf(logoH, nameLayout.height.toFloat())
                ensureSpace(rowHeight + 30f)
                y += 14f
                val arabic = AppLanguage.isArabic
                val logoX = if (arabic) pad else width - pad - logoW
                val nameX = if (arabic) {
                    width - pad - nameWidth.toFloat()
                } else {
                    pad
                }
                val logoTop = y + (rowHeight - logoH) / 2f
                canvas.drawBitmap(
                    logo, null,
                    RectF(logoX, logoTop, logoX + logoW, logoTop + logoH),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
                drawLayoutAt(
                    nameLayout, nameX,
                    y + (rowHeight - nameLayout.height) / 2f
                )
                y += rowHeight + 10f
                return
            }
            // Long shop name: logo centered, name centered below it.
            val stackedScale = minOf(
                width * 0.52f / logo.width,
                width * 0.36f / logo.height,
                1f
            )
            val w = logo.width * stackedScale
            val h = logo.height * stackedScale
            ensureSpace(h + 30f)
            y += 12f
            val left = (width - w) / 2f
            canvas.drawBitmap(
                logo, null, RectF(left, y, left + w, y + h),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            y += h + 10f
            centered(shopName, titleSize, bold = true)
        }

        /** Decodes the shop logo downsampled, or null if unusable. */
        private fun decodeLogo(logoPath: String?): Bitmap? {
            if (logoPath.isNullOrBlank()) return null
            return try {
                val file = File(logoPath)
                if (!file.exists() || file.length() == 0L) return null
                // Bounds first + downsample: never decode a huge
                // logo at full size just to print it small.
                val bounds = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeFile(logoPath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return null
                }
                var sampleSize = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) /
                    (sampleSize * 2) >= width
                ) {
                    sampleSize *= 2
                }
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                BitmapFactory.decodeFile(logoPath, options)
            } catch (e: OutOfMemoryError) {
                null
            } catch (e: Exception) {
                // A broken logo must never block printing.
                null
            }
        }

        /**
         * «فاتورة إلى:» customer block: small label over the customer
         * name in large bold, with a thick black bar at the reading
         * start edge.
         */
        fun customerBlock(label: String, name: String) {
            val textWidth = contentWidth - 22
            val labelLayout = staticLayout(
                label, paint(smallSize, bold = true),
                Layout.Alignment.ALIGN_NORMAL, textWidth
            )
            val nameLayout = staticLayout(
                name, paint(bodySize + 5f, bold = true),
                Layout.Alignment.ALIGN_NORMAL, textWidth
            )
            val blockHeight = labelLayout.height + 4f + nameLayout.height
            ensureSpace(blockHeight + 26f)
            y += 6f
            val arabic = AppLanguage.isArabic
            val barWidth = 7f
            val barX = if (arabic) width - pad - barWidth else pad
            canvas.drawRect(
                barX, y, barX + barWidth, y + blockHeight,
                fillPaint(Color.BLACK)
            )
            val textX = if (arabic) pad else pad + 22f
            drawLayoutAt(labelLayout, textX, y)
            drawLayoutAt(
                nameLayout, textX,
                y + labelLayout.height + 4f
            )
            y += blockHeight + 10f
        }

        /** Thin black strip over the items: NO. and the item label. */
        fun itemsHeader() {
            val size = smallSize + 1f
            val stripHeight = size * 1.85f
            ensureSpace(stripHeight + 20f)
            y += 2f
            canvas.drawRect(
                pad, y, width - pad, y + stripHeight,
                fillPaint(Color.BLACK)
            )
            val white = paint(size, bold = true, color = Color.WHITE)
            val baseline = y + stripHeight / 2f + size * 0.36f
            canvas.drawText("NO.", pad + 12f, baseline, white)
            val itemLabel = tr("الصنف")
            val labelWidth = white.measureText(itemLabel)
            canvas.drawText(
                itemLabel, width - pad - 12f - labelWidth,
                baseline, white
            )
            y += stripHeight + 14f
        }

        /** Large centered thank-you line. */
        fun thankYou(text: String) {
            centeredWithRules(text, thankSize)
        }

        // ------------------------------------------------ text

        fun centered(text: String, size: Float, bold: Boolean = false) {
            val layout = staticLayout(text, paint(size, bold), Layout.Alignment.ALIGN_CENTER)
            ensureSpace(layout.height + 18f)
            drawLayout(layout, pad)
            y += 8f
        }

        /** Bold centered text flanked by solid rules (thank-you). */
        fun centeredWithRules(text: String, size: Float) {
            val p = paint(size, bold = true)
            val layout = staticLayout(text, p, Layout.Alignment.ALIGN_CENTER)
            ensureSpace(layout.height + 24f)
            y += 4f
            val textWidth = p.measureText(text)
            // Rules only make sense beside a single short line.
            if (layout.lineCount == 1 && textWidth < contentWidth - 90f) {
                val lineY = y + size * 0.55f
                val leftEnd = width / 2f - textWidth / 2f - 14f
                val rightStart = width / 2f + textWidth / 2f + 14f
                val linePaint = strokePaint(2.5f)
                if (leftEnd - pad > 16f) {
                    canvas.drawLine(pad, lineY, leftEnd, lineY, linePaint)
                }
                if (width - pad - rightStart > 16f) {
                    canvas.drawLine(rightStart, lineY, width - pad, lineY, linePaint)
                }
            }
            drawLayout(layout, pad)
            y += 8f
        }

        fun wrapped(
            text: String,
            size: Float,
            bold: Boolean = false,
            indent: Float = 0f
        ) {
            // Inset on both sides so sub-lines read as indented in
            // both RTL (Arabic) and LTR (English) layouts.
            val layoutWidth = (contentWidth - indent * 2).toInt()
                .coerceAtLeast(60)
            val layout = staticLayout(
                text, paint(size, bold), Layout.Alignment.ALIGN_NORMAL, layoutWidth
            )
            ensureSpace(layout.height + 16f)
            drawLayout(layout, pad + indent)
            y += 3f
        }

        /**
         * Label on the right (RTL start), bold value on the left,
         * optionally joined by a dotted leader line.
         */
        fun row(
            label: String,
            value: String,
            bold: Boolean = false,
            size: Float = bodySize,
            indent: Float = 0f,
            leader: Boolean = false
        ) {
            ensureSpace(size * 3.2f)
            val labelPaint = paint(size, bold)
            val valuePaint = paint(size, true)
            val valueWidth = valuePaint.measureText(value)
            val labelWidth = labelPaint.measureText(label)
            val lineHeight = size * 1.35f
            val available = contentWidth - indent * 2
            if (labelWidth + valueWidth + 24f > available) {
                // Long label: stack label above value.
                wrapped(label, size, bold, indent)
                val baseline = y + size
                canvas.drawText(value, pad + indent, baseline, valuePaint)
                y += lineHeight + 5f
                return
            }
            val baseline = y + size
            canvas.drawText(value, pad + indent, baseline, valuePaint)
            val labelX = width - pad - indent - labelWidth
            canvas.drawText(label, labelX, baseline, labelPaint)
            if (leader) {
                val leaderStart = pad + indent + valueWidth + 10f
                val leaderEnd = labelX - 10f
                if (leaderEnd - leaderStart > 28f) {
                    val dotPaint = Paint().apply {
                        color = Color.BLACK
                        strokeWidth = 2f
                        pathEffect = android.graphics.DashPathEffect(
                            floatArrayOf(2f, 6f), 0f
                        )
                    }
                    canvas.drawLine(
                        leaderStart, baseline - size * 0.18f,
                        leaderEnd, baseline - size * 0.18f, dotPaint
                    )
                }
            }
            y += lineHeight + 5f
        }

        // ------------------------------------------------ bands / box

        /** Section header (return/Z rows): smaller black band. */
        fun sectionBand(text: String) {
            val size = bodySize + 1f
            val layout = staticLayout(
                text,
                paint(size, bold = true, color = Color.WHITE),
                Layout.Alignment.ALIGN_CENTER,
                contentWidth - 28
            )
            val boxHeight = layout.height + 18f
            ensureSpace(boxHeight + 24f)
            y += 8f
            val rect = RectF(pad, y, width - pad, y + boxHeight)
            canvas.drawRoundRect(rect, 9f, 9f, fillPaint(Color.BLACK))
            drawLayoutAt(layout, pad + 14f, y + 9f)
            y += boxHeight + 12f
        }

        /** Grand total: large label + amount in a thick rounded box. */
        fun totalBox(label: String, value: String) {
            // Shrink just enough that label + amount always fit on
            // one line inside the box, even with a long currency.
            var size = grandSize
            var labelPaint = paint(size, bold = true)
            var valuePaint = paint(size, bold = true)
            while (size > bodySize &&
                labelPaint.measureText(label) + valuePaint.measureText(value) >
                contentWidth - 64f
            ) {
                size -= 2f
                labelPaint = paint(size, bold = true)
                valuePaint = paint(size, bold = true)
            }
            val boxHeight = size * 1.95f
            ensureSpace(boxHeight + 30f)
            y += 8f
            val rect = RectF(pad, y, width - pad, y + boxHeight)
            canvas.drawRoundRect(rect, 14f, 14f, fillPaint(Color.WHITE))
            canvas.drawRoundRect(
                rect, 14f, 14f,
                strokePaint(if (width <= 384) 4.5f else 5.5f)
            )
            val inner = RectF(pad + 7f, y + 7f, width - pad - 7f, y + boxHeight - 7f)
            canvas.drawRoundRect(inner, 10f, 10f, strokePaint(1.5f))
            val baseline = y + boxHeight / 2f + size * 0.36f
            canvas.drawText(value, pad + 20f, baseline, valuePaint)
            val labelWidth = labelPaint.measureText(label)
            canvas.drawText(label, width - pad - 20f - labelWidth, baseline, labelPaint)
            y += boxHeight + 14f
        }

        // ------------------------------------------------ separators

        fun dashedDivider() {
            ensureSpace(42f)
            y += 8f
            val p = Paint().apply {
                color = Color.BLACK
                strokeWidth = 2.5f
                pathEffect = android.graphics.DashPathEffect(
                    floatArrayOf(9f, 6f), 0f
                )
            }
            canvas.drawLine(pad, y, width - pad, y, p)
            y += 16f
        }

        fun solidDivider() {
            ensureSpace(42f)
            y += 8f
            canvas.drawLine(pad, y, width - pad, y, strokePaint(3.5f))
            y += 16f
        }

        /** Light dashed separator between invoice items. */
        fun itemDivider() {
            ensureSpace(34f)
            y += 5f
            val p = Paint().apply {
                color = Color.BLACK
                strokeWidth = 1.8f
                pathEffect = android.graphics.DashPathEffect(
                    floatArrayOf(5f, 6f), 0f
                )
            }
            canvas.drawLine(pad + 10f, y, width - pad - 10f, y, p)
            y += 12f
        }

        /**
         * Dark footer band, full bleed: shop phone (when set) and
         * CASHIER by MZ, both white and centered.
         */
        fun footer(phone: String) {
            val lines = mutableListOf<Pair<String, Float>>()
            if (phone.isNotBlank()) {
                lines.add(tr("هاتف") + ": " + phone to metaSize)
            }
            lines.add("CASHIER" to bodySize)
            val layouts = lines.map { (text, size) ->
                staticLayout(
                    text,
                    paint(size, bold = true, color = Color.WHITE),
                    Layout.Alignment.ALIGN_CENTER,
                    contentWidth - 16
                )
            }
            val gap = 6f
            val bandHeight = layouts.sumOf { it.height } +
                gap * (layouts.size - 1) +
                if (width <= 384) 36f else 44f
            ensureSpace(bandHeight + 20f)
            y += 10f
            canvas.drawRect(
                0f, y, width.toFloat(), y + bandHeight,
                fillPaint(Color.BLACK)
            )
            var lineY = y + (bandHeight -
                layouts.sumOf { it.height } -
                gap * (layouts.size - 1)) / 2f
            for (layout in layouts) {
                drawLayoutAt(layout, pad + 8f, lineY)
                lineY += layout.height + gap
            }
            y += bandHeight + 4f
        }

        fun finish(): Bitmap {
            val height = minOf((y + 24f).toInt(), bitmap.height)
                .coerceAtLeast(1)
            return Bitmap.createBitmap(bitmap, 0, 0, width, height)
        }

        private fun staticLayout(
            text: String,
            paint: TextPaint,
            alignment: Layout.Alignment,
            layoutWidth: Int = contentWidth
        ): StaticLayout {
            return StaticLayout.Builder
                .obtain(text, 0, text.length, paint, layoutWidth)
                .setAlignment(alignment)
                .setLineSpacing(2f, 1.1f)
                .setIncludePad(false)
                .build()
        }

        private fun drawLayout(layout: StaticLayout, x: Float) {
            drawLayoutAt(layout, x, y)
            y += layout.height.toFloat()
        }

        private fun drawLayoutAt(layout: StaticLayout, x: Float, top: Float) {
            canvas.save()
            canvas.translate(x, top)
            layout.draw(canvas)
            canvas.restore()
        }
    }
}
