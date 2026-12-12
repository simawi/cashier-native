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
 */
object InvoiceFormatter {

    /** Arabic source label; callers pass it through tr() for display. */
    fun paymentMethodLabel(method: String): String = when (method) {
        "cash" -> "نقدي"
        "transfer" -> "تحويل"
        "credit" -> "دين"
        "split" -> "دفع مقسّم"
        else -> method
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
        customerName: String?
    ): String {
        fun money(minor: Long): String = MoneyMath.format(minor, currency)
        // Per-call formatter (SimpleDateFormat is not thread-safe)
        // with Locale.US so digits stay Latin in both languages.
        val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .format(Date(sale.createdAt))
        val sb = StringBuilder()
        sb.appendLine("====================")
        sb.appendLine(shopName)
        if (phone.isNotBlank()) {
            sb.appendLine(tr("هاتف") + ": " + phone)
        }
        sb.appendLine("====================")
        sb.appendLine(tr("فاتورة رقم") + ": " + sale.id)
        sb.appendLine(tr("التاريخ") + ": " + dateText)
        sb.appendLine(
            tr("العميل") + ": " +
                (customerName?.takeIf { it.isNotBlank() } ?: tr("زبون عابر"))
        )
        sb.appendLine(
            tr("طريقة الدفع") + ": " +
                tr(paymentMethodLabel(sale.paymentMethod))
        )
        if (sale.soldByName.isNotBlank()) {
            sb.appendLine(tr("البائع") + ": " + sale.soldByName)
        }
        sb.appendLine("--------------------")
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
        sb.appendLine("--------------------")
        sb.appendLine(tr("المجموع الفرعي") + ": " + money(sale.subtotalMinor))
        if (sale.discountMinor > 0) {
            sb.appendLine(tr("الخصم") + ": " + money(sale.discountMinor))
        }
        if (sale.promoCode.isNotBlank() || sale.promoDiscountMinor > 0) {
            val label = if (sale.promoCode.isNotBlank()) {
                trf("خصم كود %s", sale.promoCode)
            } else {
                tr("خصم الكود")
            }
            sb.appendLine(label + ": " + money(sale.promoDiscountMinor))
        }
        sb.appendLine(tr("الإجمالي") + ": " + money(sale.totalMinor))
        sb.appendLine(tr("المدفوع") + ": " + money(sale.paidMinor))
        if (sale.paymentMethod == "split") {
            if (sale.cashPaidMinor > 0) {
                sb.appendLine(
                    tr("مدفوع نقداً") + ": " + money(sale.cashPaidMinor)
                )
            }
            if (sale.transferPaidMinor > 0) {
                sb.appendLine(
                    tr("مدفوع تحويل") + ": " + money(sale.transferPaidMinor)
                )
            }
        }
        val change = SaleCalculator.change(sale.paidMinor, sale.totalMinor)
        if (change > 0 && sale.creditMinor == 0L) {
            sb.appendLine(tr("الباقي للعميل") + ": " + money(change))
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
            sb.appendLine(tr("المتبقي ديناً") + ": " + money(remaining))
        }
        sb.appendLine("====================")
        sb.appendLine(tr("شكراً لزيارتكم"))
        return sb.toString()
    }
}
