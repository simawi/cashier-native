package com.moaz.cashier.util

import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats a printable/shareable invoice in the current app language.
 * Amounts are minor units.
 *
 * v1.10.2 clean layout: light box-drawing rules instead of "====",
 * labels padded to one column so the values line up, and a thank-you
 * plus CASHIER by MZ footer. The designed on-screen twin is
 * ui/components/InvoiceCard.kt; both show the same fields.
 */
object InvoiceFormatter {

    /** Section rule, e.g. between header, items and totals. */
    private const val RULE = "────────────────────"

    /** Arabic source label; callers pass it through tr() for display. */
    fun paymentMethodLabel(method: String): String = when (method) {
        "cash" -> "نقدي"
        "transfer" -> "تحويل"
        "credit" -> "دين"
        "split" -> "دفع مقسّم"
        else -> method
    }

    /**
     * Currency a sale's amounts must be printed in: the sale's own
     * [Sale.currencyCode] (the base currency when it was rung),
     * never silently relabelled with today's base currency on a
     * reprint. When it differs from [passed], symbol/digits come
     * from the world catalog (JPY 0 digits, KWD 3, ...); an
     * unknown code prints as its own symbol with the passed
     * digits rather than a wrong currency's symbol.
     */
    fun currencyForSale(
        passed: CurrencyInfo,
        sale: Sale
    ): CurrencyInfo {
        val code = sale.currencyCode.trim().uppercase()
        if (code.isBlank() || code == passed.code.uppercase()) {
            return passed
        }
        val option = com.moaz.cashier.ui.WorldCatalog.currencies
            .firstOrNull { it.code == code }
        return if (option != null) {
            CurrencyInfo(
                code = option.code,
                nameAr = option.nameAr,
                symbol = option.symbolAr,
                digits = option.digits.coerceIn(0, 3),
                rateMicros = passed.rateMicros,
                isBase = false
            )
        } else {
            passed.copy(
                code = code, nameAr = code, symbol = code,
                isBase = false
            )
        }
    }

    /** Weight in kilograms with gram precision, e.g. 1250 -> "1.250". */
    fun formatWeightKg(weightGrams: Int): String {
        val sign = if (weightGrams < 0) "-" else ""
        val absolute = kotlin.math.abs(weightGrams.toLong())
        return sign + String.format(
            Locale.US, "%d.%03d", absolute / 1000, absolute % 1000
        )
    }

    fun format(
        shopName: String,
        currency: CurrencyInfo,
        phone: String,
        sale: Sale,
        items: List<SaleItem>,
        customerName: String?,
        customerPointsBalance: Long? = null
    ): String {
        val saleCurrency = currencyForSale(currency, sale)
        fun money(minor: Long): String =
            MoneyMath.format(minor, saleCurrency)
        // Per-call formatter (SimpleDateFormat is not thread-safe)
        // with Locale.US so digits stay Latin in both languages.
        val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .format(Date(sale.createdAt))

        // Label/value rows rendered with the labels padded to a single
        // column, so values align down the invoice.
        fun StringBuilder.appendRows(rows: List<Pair<String, String>>) {
            val labelWidth = rows.maxOfOrNull { it.first.length } ?: 0
            for ((label, value) in rows) {
                appendLine(label.padEnd(labelWidth) + " : " + value)
            }
        }

        val sb = StringBuilder()
        sb.appendLine(RULE)
        if (sale.voided) {
            // Prominent void banner: a cancelled invoice must
            // never print/share looking like a valid one.
            sb.appendLine("*** " + tr("ملغاة") + " / VOID ***")
            sb.appendLine(RULE)
        }
        sb.appendLine(shopName)
        if (phone.isNotBlank()) {
            sb.appendRows(listOf(tr("هاتف") to phone))
        }
        sb.appendLine(RULE)

        val metaRows = mutableListOf<Pair<String, String>>()
        metaRows += tr("فاتورة رقم") to sale.id.toString() +
            if (sale.voided) " (" + tr("ملغاة") + ")" else ""
        metaRows += tr("التاريخ") to dateText
        metaRows += tr("العميل") to
            (customerName?.takeIf { it.isNotBlank() } ?: tr("زبون عابر"))
        metaRows += tr("طريقة الدفع") to
            tr(paymentMethodLabel(sale.paymentMethod))
        if (sale.soldByName.isNotBlank()) {
            metaRows += tr("البائع") to sale.soldByName
        }
        sb.appendRows(metaRows)
        sb.appendLine(RULE)

        for (item in items) {
            // Variant, addons and weight ride on the item line.
            // priceMinor is the effective charged unit price; weight
            // lines have quantity 1, so it is the weighed line price.
            val title = if (item.variantName.isNotBlank()) {
                item.productName + " — " + item.variantName
            } else {
                item.productName
            }
            val amount = money(
                SaleCalculator.lineTotal(item.priceMinor, item.quantity)
            )
            if (item.weightGrams > 0) {
                sb.appendLine(
                    title + " (" + formatWeightKg(item.weightGrams) +
                        " " + tr("كجم") + ") = " + amount
                )
            } else {
                sb.appendLine(title + " × " + item.quantity + " = " + amount)
            }
            if (item.addonsText.isNotBlank()) {
                sb.appendLine("  + " + item.addonsText)
            }
        }
        sb.appendLine(RULE)

        val totalRows = mutableListOf<Pair<String, String>>()
        totalRows += tr("المجموع الفرعي") to money(sale.subtotalMinor)
        // discountMinor is the total (manual + promo + loyalty);
        // the manual line is only the remainder.
        val manualDiscountMinor = (sale.discountMinor -
            sale.promoDiscountMinor - sale.loyaltyDiscountMinor)
            .coerceAtLeast(0L)
        if (manualDiscountMinor > 0) {
            totalRows += tr("الخصم") to money(-manualDiscountMinor)
        }
        if (sale.promoCode.isNotBlank() || sale.promoDiscountMinor > 0) {
            val label = if (sale.promoCode.isNotBlank()) {
                trf("خصم كود %s", sale.promoCode)
            } else {
                tr("خصم الكود")
            }
            totalRows += label to money(-sale.promoDiscountMinor)
        }
        if (sale.loyaltyDiscountMinor > 0) {
            totalRows += trf(
                "خصم نقاط الولاء (%s نقطة)",
                sale.loyaltyPointsRedeemed
            ) to money(-sale.loyaltyDiscountMinor)
        }
        totalRows += tr("الإجمالي") to money(sale.totalMinor)
        totalRows += tr("المدفوع") to money(sale.paidMinor)
        if (sale.paymentMethod == "split") {
            if (sale.cashPaidMinor > 0) {
                totalRows += tr("مدفوع نقداً") to money(sale.cashPaidMinor)
            }
            if (sale.transferPaidMinor > 0) {
                totalRows +=
                    tr("مدفوع تحويل") to money(sale.transferPaidMinor)
            }
        }
        val change = SaleCalculator.change(sale.paidMinor, sale.totalMinor)
        if (change > 0 && sale.creditMinor == 0L) {
            totalRows += tr("الباقي للعميل") to money(change)
        }
        val remaining = if (sale.creditMinor > 0) {
            sale.creditMinor
        } else {
            SaleCalculator.remaining(sale.totalMinor, sale.paidMinor)
        }
        if (remaining > 0 &&
            (sale.paymentMethod == "credit" ||
                sale.paymentMethod == "split" || sale.creditMinor > 0)
        ) {
            totalRows += tr("المتبقي ديناً") to money(remaining)
        }
        if (sale.loyaltyPointsEarned > 0) {
            totalRows += tr("نقاط ولاء مكتسبة") to
                trf("%s نقطة", sale.loyaltyPointsEarned)
        }
        if (customerPointsBalance != null &&
            (sale.loyaltyPointsEarned > 0 ||
                sale.loyaltyPointsRedeemed > 0 ||
                customerPointsBalance > 0)
        ) {
            totalRows += tr("رصيد نقاط الولاء") to
                trf("%s نقطة", customerPointsBalance)
        }
        sb.appendRows(totalRows)

        sb.appendLine(RULE)
        sb.appendLine(tr("شكراً لزيارتكم"))
        sb.appendLine("CASHIER")
        return sb.toString()
    }
}
