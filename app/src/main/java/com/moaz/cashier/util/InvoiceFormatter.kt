package com.moaz.cashier.util

import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Formats money with 2 decimals and formats a printable Arabic invoice. */
object Money {
    fun format(amount: Double, currency: String): String {
        val value = if (amount == amount.toLong().toDouble()) {
            amount.toLong().toString()
        } else {
            "%,.2f".format(amount)
        }
        return "$value $currency"
    }
}

object InvoiceFormatter {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    fun paymentMethodLabel(method: String): String = when (method) {
        "cash" -> "نقدي"
        "transfer" -> "تحويل"
        "credit" -> "دين"
        else -> method
    }

    fun format(
        shopName: String,
        currency: String,
        phone: String,
        sale: Sale,
        items: List<SaleItem>,
        customerName: String?
    ): String {
        val sb = StringBuilder()
        sb.appendLine("====================")
        sb.appendLine(shopName)
        if (phone.isNotBlank()) sb.appendLine("هاتف: $phone")
        sb.appendLine("====================")
        sb.appendLine("فاتورة رقم: ${sale.id}")
        sb.appendLine("التاريخ: ${dateFormat.format(Date(sale.createdAt))}")
        sb.appendLine("العميل: ${customerName ?: "زبون عابر"}")
        sb.appendLine("طريقة الدفع: ${paymentMethodLabel(sale.paymentMethod)}")
        sb.appendLine("--------------------")
        for (item in items) {
            sb.appendLine(
                "${item.productName} × ${item.quantity} = " +
                    Money.format(item.price * item.quantity, currency)
            )
        }
        sb.appendLine("--------------------")
        sb.appendLine("المجموع الفرعي: ${Money.format(sale.subtotal, currency)}")
        if (sale.discount > 0) {
            sb.appendLine("الخصم: ${Money.format(sale.discount, currency)}")
        }
        sb.appendLine("الإجمالي: ${Money.format(sale.total, currency)}")
        sb.appendLine("المدفوع: ${Money.format(sale.paid, currency)}")
        val change = (sale.paid - sale.total).coerceAtLeast(0.0)
        if (sale.paymentMethod == "cash" && change > 0) {
            sb.appendLine("الباقي للزبون: ${Money.format(change, currency)}")
        }
        if (sale.paymentMethod == "credit" && sale.total > sale.paid) {
            sb.appendLine("المتبقي ديناً: ${Money.format(sale.total - sale.paid, currency)}")
        }
        sb.appendLine("====================")
        sb.appendLine("شكراً لزيارتكم")
        return sb.toString()
    }
}
