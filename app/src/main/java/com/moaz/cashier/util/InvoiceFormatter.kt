package com.moaz.cashier.util

import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Formats a printable/shareable Arabic invoice. Amounts are minor units. */
object InvoiceFormatter {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    fun paymentMethodLabel(method: String): String = when (method) {
        "cash" -> "نقدي"
        "transfer" -> "تحويل"
        "credit" -> "دين"
        "split" -> "دفع مقسّم"
        else -> method
    }

    /** Weight in kilograms with gram precision, e.g. 1250 -> "1.250". */
    fun formatWeightKg(weightGrams: Int): String =
        String.format(
            Locale.US, "%d.%03d",
            weightGrams / 1000, kotlin.math.abs(weightGrams % 1000)
        )

    fun format(
        shopName: String,
        currency: CurrencyInfo,
        phone: String,
        sale: Sale,
        items: List<SaleItem>,
        customerName: String?
    ): String {
        fun money(minor: Long): String = MoneyMath.format(minor, currency)
        val sb = StringBuilder()
        sb.appendLine("====================")
        sb.appendLine(shopName)
        if (phone.isNotBlank()) sb.appendLine("هاتف: $phone")
        sb.appendLine("====================")
        sb.appendLine("فاتورة رقم: ${sale.id}")
        sb.appendLine("التاريخ: ${dateFormat.format(Date(sale.createdAt))}")
        sb.appendLine("العميل: ${customerName ?: "زبون عابر"}")
        sb.appendLine("طريقة الدفع: ${paymentMethodLabel(sale.paymentMethod)}")
        if (sale.soldByName.isNotBlank()) sb.appendLine("البائع: ${sale.soldByName}")
        sb.appendLine("--------------------")
        for (item in items) {
            // v1.9.0: variant, addons and weight ride on the item line.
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
                        " كجم) = " + amount
                )
            } else {
                sb.appendLine(title + " × " + item.quantity + " = " + amount)
            }
            if (item.addonsText.isNotBlank()) {
                sb.appendLine("  + " + item.addonsText)
            }
        }
        sb.appendLine("--------------------")
        sb.appendLine("المجموع الفرعي: ${money(sale.subtotalMinor)}")
        if (sale.discountMinor > 0) {
            sb.appendLine("الخصم: ${money(sale.discountMinor)}")
        }
        if (sale.promoCode.isNotBlank() || sale.promoDiscountMinor > 0) {
            val label = if (sale.promoCode.isNotBlank()) {
                "خصم كود " + sale.promoCode
            } else {
                "خصم الكود"
            }
            sb.appendLine(label + ": " + money(sale.promoDiscountMinor))
        }
        sb.appendLine("الإجمالي: ${money(sale.totalMinor)}")
        sb.appendLine("المدفوع: ${money(sale.paidMinor)}")
        val change = SaleCalculator.change(sale.paidMinor, sale.totalMinor)
        if (sale.paymentMethod == "cash" && change > 0) {
            sb.appendLine("الباقي للزبون: ${money(change)}")
        }
        val remaining = SaleCalculator.remaining(sale.totalMinor, sale.paidMinor)
        if (sale.paymentMethod == "credit" && remaining > 0) {
            sb.appendLine("المتبقي ديناً: ${money(remaining)}")
        }
        sb.appendLine("====================")
        sb.appendLine("شكراً لزيارتكم")
        return sb.toString()
    }
}
