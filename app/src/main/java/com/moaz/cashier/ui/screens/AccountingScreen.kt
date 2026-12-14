package com.moaz.cashier.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.tr
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Accounting phase 1 (v1.13.0) — additive only, no DB migration and
 * no change to selling. Automatic journal entries are derived live
 * from existing sales / purchases / expenses / payments, so they can
 * never double-post or drift from the shop data. Manual entries are
 * stored as JSON in the existing settings table.
 */
private data class Account(val code: String, val nameAr: String, val typeAr: String)
private data class JournalLine(val account: String, val debit: Long, val credit: Long)
private data class JournalEntry(
    val id: String, val at: Long, val description: String,
    val lines: List<JournalLine>, val manual: Boolean = false
)

private val ACCOUNTS = listOf(
    Account("1000", "الصندوق", "أصول"),
    Account("1010", "البنك والتحويلات", "أصول"),
    Account("1100", "ذمم العملاء", "أصول"),
    Account("1200", "المخزون", "أصول"),
    Account("2000", "ذمم الموردين", "خصوم"),
    Account("3000", "رأس المال", "حقوق ملكية"),
    Account("3100", "الأرباح المحتجزة", "حقوق ملكية"),
    Account("4000", "إيرادات المبيعات", "إيرادات"),
    Account("5000", "تكلفة البضاعة المباعة", "مصروفات"),
    Account("5100", "المصروفات التشغيلية", "مصروفات")
)

private fun accountName(code: String): String =
    ACCOUNTS.firstOrNull { it.code == code }?.let { tr(it.nameAr) } ?: code

private fun parseManual(json: String): List<JournalEntry> = try {
    val arr = JSONArray(json)
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.getJSONObject(i)
        val amount = o.optLong("amount")
        val debit = o.optString("debit"); val credit = o.optString("credit")
        if (amount <= 0 || debit == credit ||
            ACCOUNTS.none { it.code == debit } ||
            ACCOUNTS.none { it.code == credit }) null else JournalEntry(
            id = o.optString("id").ifBlank { "man-$i" }, at = o.optLong("at"),
            description = o.optString("desc"),
            lines = listOf(JournalLine(debit, amount, 0), JournalLine(credit, 0, amount)),
            manual = true
        )
    }
} catch (e: Exception) { emptyList() }

private fun manualToJson(entries: List<JournalEntry>): String {
    val arr = JSONArray()
    entries.filter { it.manual }.forEach { e ->
        val d = e.lines.firstOrNull { it.debit > 0 }
        val c = e.lines.firstOrNull { it.credit > 0 }
        if (d != null && c != null) arr.put(JSONObject()
            .put("id", e.id).put("at", e.at).put("desc", e.description)
            .put("debit", d.account).put("credit", c.account)
            .put("amount", d.debit))
    }
    return arr.toString()
}

@Composable
fun AccountingScreen(viewModel: CashierViewModel, tab: Int, onTabChange: (Int) -> Unit, onBack: () -> Unit) {
    val sales by viewModel.sales.collectAsState()
    val expenses by viewModel.expenses.collectAsState()
    val purchases by viewModel.purchases.collectAsState()
    val customerPayments by viewModel.customerPayments.collectAsState()
    val supplierPayments by viewModel.supplierPaymentsAll.collectAsState()
    val products by viewModel.products.collectAsState()
    val saleItems by viewModel.accountingSaleItems.collectAsState()
    val returns by viewModel.returns.collectAsState()
    val returnItems by viewModel.accountingReturnItems.collectAsState()
    val manualJson by viewModel.accountingJournalJson.collectAsState()
    val currency by viewModel.baseCurrency.collectAsState()

    val manual = remember(manualJson) { parseManual(manualJson) }
    val entries = remember(sales, saleItems, returns, returnItems, expenses, purchases, customerPayments, supplierPayments, products, manual) {
        val list = mutableListOf<JournalEntry>()
        val costBySale = saleItems.groupBy { it.saleId }
            .mapValues { (_, items) -> items.sumOf {
                it.costMinor.coerceAtLeast(0) * it.quantity.coerceAtLeast(0) } }
        sales.filter { !it.voided && it.totalMinor > 0 }.forEach { s ->
            // Tendered cash can include change; recognise only the
            // invoice total, transfer first then cash.
            val bank = s.transferPaidMinor.coerceIn(0, s.totalMinor)
            val cash = s.cashPaidMinor.coerceIn(0, s.totalMinor - bank)
            val recv = s.totalMinor - cash - bank
            val lines = mutableListOf<JournalLine>()
            if (cash > 0) lines += JournalLine("1000", cash, 0)
            if (bank > 0) lines += JournalLine("1010", bank, 0)
            if (recv > 0) lines += JournalLine("1100", recv, 0)
            lines += JournalLine("4000", 0, s.totalMinor)
            val cost = costBySale[s.id] ?: 0L
            if (cost > 0) {
                lines += JournalLine("5000", cost, 0)
                lines += JournalLine("1200", 0, cost)
            }
            list += JournalEntry("sale-${s.id}", s.createdAt,
                tr("فاتورة بيع") + " #" + s.id, lines)
        }
        val voidedSaleIds = sales.filter { it.voided }.map { it.id }.toSet()
        val restockedByReturn = returnItems.filter { it.restocked }
            .groupBy { it.returnId }
            .mapValues { (_, items) -> items.sumOf {
                it.costMinor.coerceAtLeast(0) * it.quantity.coerceAtLeast(0) } }
        returns.filter { it.saleId !in voidedSaleIds && it.totalMinor > 0 }
            .forEach { ret ->
                val lines = mutableListOf(JournalLine("4000", ret.totalMinor, 0))
                lines += JournalLine(
                    if (ret.refundMethod == "debt") "1100" else "1000",
                    0, ret.totalMinor)
                val cost = restockedByReturn[ret.id] ?: 0L
                if (cost > 0) {
                    lines += JournalLine("1200", cost, 0)
                    lines += JournalLine("5000", 0, cost)
                }
                list += JournalEntry("return-${ret.id}", ret.createdAt,
                    tr("مرتجع بيع") + " #" + ret.id, lines)
            }
        purchases.filter { it.totalMinor > 0 }.forEach { p ->
            val paid = p.paidMinor.coerceIn(0, p.totalMinor)
            val lines = mutableListOf(JournalLine("1200", p.totalMinor, 0))
            if (paid > 0) lines += JournalLine("1000", 0, paid)
            if (p.totalMinor - paid > 0) lines += JournalLine("2000", 0, p.totalMinor - paid)
            list += JournalEntry("pur-${p.id}", p.createdAt, tr("فاتورة شراء") + " #" + p.id, lines)
        }
        expenses.filter { it.amountMinor > 0 }.forEach { e ->
            list += JournalEntry("exp-${e.id}", e.createdAt,
                e.title.ifBlank { tr("مصروف") },
                listOf(JournalLine("5100", e.amountMinor, 0), JournalLine("1000", 0, e.amountMinor)))
        }
        customerPayments.filter { it.amountMinor > 0 }.forEach { p ->
            val acc = if (p.method == "transfer") "1010" else "1000"
            list += JournalEntry("cpay-${p.id}", p.createdAt, tr("تحصيل من عميل"),
                listOf(JournalLine(acc, p.amountMinor, 0), JournalLine("1100", 0, p.amountMinor)))
        }
        supplierPayments.filter { it.amountMinor > 0 }.forEach { p ->
            val acc = if (p.method == "transfer") "1010" else "1000"
            list += JournalEntry("spay-${p.id}", p.createdAt, tr("سداد لمورد"),
                listOf(JournalLine("2000", p.amountMinor, 0), JournalLine(acc, 0, p.amountMinor)))
        }
        // Reconcile the inventory account to stock actually on hand.
        // Stock that existed before recorded purchases (or count
        // adjustments) is opening capital, so inventory never shows
        // an unexplained negative balance.
        val actualInventory = products.sumOf {
            it.stock.coerceAtLeast(0).toLong() * it.costMinor.coerceAtLeast(0) }
        val inventoryMovements = (list + manual).sumOf { e ->
            e.lines.filter { it.account == "1200" }
                .sumOf { it.debit - it.credit } }
        val opening = actualInventory - inventoryMovements
        if (opening != 0L) list += JournalEntry(
            "opening-inventory", 0L, tr("رصيد افتتاحي للمخزون"),
            if (opening > 0) listOf(
                JournalLine("1200", opening, 0), JournalLine("3000", 0, opening))
            else listOf(
                JournalLine("3000", -opening, 0), JournalLine("1200", 0, -opening)))
        (list + manual).sortedByDescending { it.at }
    }

    fun totals(code: String): Pair<Long, Long> {
        var d = 0L; var c = 0L
        entries.forEach { e -> e.lines.filter { it.account == code }.forEach { d += it.debit; c += it.credit } }
        return d to c
    }
    fun balance(code: String): Long { val (d, c) = totals(code); return d - c }

    var ledgerAccount by remember { mutableStateOf("1000") }
    var showAdd by remember { mutableStateOf(false) }
    val tabs = listOf("شجرة الحسابات", "القيود اليومية", "الأستاذ", "ميزان المراجعة", "قائمة الدخل", "الميزانية")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = tr("رجوع"),
                        modifier = Modifier.size(18.dp))
                }
                Column(Modifier.weight(1f)) {
                    ScreenHeader(title = tr("المحاسبة"), subtitle = tr("قيود تلقائية من عمليات المحل وقيود يدوية"))
                }
                Button(onClick = { showAdd = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(tr("قيد يدوي"))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEachIndexed { i, t ->
                    FilterChip(selected = tab == i, onClick = { onTabChange(i) }, label = { Text(tr(t)) })
                }
            }
        }

        when (tab) {
            0 -> items(ACCOUNTS) { acc ->
                AppCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(acc.code + " • " + tr(acc.nameAr), fontWeight = FontWeight.Bold)
                            Text(tr(acc.typeAr), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        MoneyText(balance(acc.code), currency)
                    }
                }
            }
            1 -> {
                if (entries.isEmpty()) item { Text(tr("لا توجد قيود بعد")) }
                if (entries.size > 200) item { Text(
                    tr("يُعرض أحدث 200 قيد من") + " " + entries.size,
                    style = MaterialTheme.typography.bodySmall) }
                items(entries.take(200)) { e ->
                    AppCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(e.description, fontWeight = FontWeight.Bold)
                                Text(SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(e.at)) +
                                    if (e.manual) " • " + tr("يدوي") else " • " + tr("تلقائي"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (e.manual) IconButton(onClick = {
                                viewModel.saveAccountingJournal(
                                    manualToJson(manual.filter { it.id != e.id }))
                            }) { Icon(Icons.Filled.Delete, contentDescription = tr("حذف")) }
                        }
                        e.lines.forEach { l ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(accountName(l.account), Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall)
                                Text(if (l.debit > 0) tr("مدين") else tr("دائن"),
                                    style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.padding(horizontal = 3.dp))
                                MoneyText(maxOf(l.debit, l.credit), currency)
                            }
                        }
                    }
                }
            }
            2 -> {
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ACCOUNTS.forEach { acc ->
                            FilterChip(selected = ledgerAccount == acc.code,
                                onClick = { ledgerAccount = acc.code },
                                label = { Text(acc.code + " " + tr(acc.nameAr)) })
                        }
                    }
                }
                val lines = entries.sortedBy { it.at }.flatMap { e ->
                    e.lines.filter { it.account == ledgerAccount }.map { e to it }
                }
                if (lines.isEmpty()) item { Text(tr("لا توجد حركات على هذا الحساب")) }
                var runningTotal = 0L
                val withBalance = lines.map { pair ->
                    runningTotal += pair.second.debit - pair.second.credit
                    Triple(pair.first, pair.second, runningTotal)
                }
                items(withBalance) { (e, l, bal) ->
                    AppCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(e.description, fontWeight = FontWeight.Bold)
                                Text(SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(e.at)),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                MoneyText(if (l.debit > 0) l.debit else -l.credit, currency)
                                Row {
                                    Text(tr("الرصيد") + ": ", style = MaterialTheme.typography.bodySmall)
                                    MoneyText(bal, currency)
                                }
                            }
                        }
                    }
                }
            }
            3 -> {
                item { Row(Modifier.fillMaxWidth()) {
                    Text(tr("الحساب"), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text(tr("مدين"), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.padding(horizontal = 8.dp))
                    Text(tr("دائن"), fontWeight = FontWeight.Bold)
                } }
                items(ACCOUNTS) { acc ->
                    val (d, c) = totals(acc.code)
                    AppCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(acc.code + " " + tr(acc.nameAr), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            MoneyText(d, currency); Spacer(Modifier.padding(horizontal = 8.dp)); MoneyText(c, currency)
                        }
                    }
                }
                item {
                    val td = ACCOUNTS.sumOf { totals(it.code).first }
                    val tc = ACCOUNTS.sumOf { totals(it.code).second }
                    AppCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(tr("الإجمالي"), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            MoneyText(td, currency); Spacer(Modifier.padding(horizontal = 8.dp)); MoneyText(tc, currency)
                        }
                        Text(if (td == tc) tr("الميزان متوازن") else tr("الميزان غير متوازن — راجع القيود اليدوية"),
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
            4 -> item {
                val revenue = -balance("4000")
                val cogs = balance("5000")
                val opex = balance("5100")
                val net = revenue - cogs - opex
                AppCard(Modifier.fillMaxWidth()) {
                    listOf(
                        tr("إيرادات المبيعات") to revenue,
                        tr("تكلفة البضاعة المباعة") to -cogs,
                        tr("المصروفات التشغيلية") to -opex,
                        tr("صافي الربح") to net
                    ).forEach { (label, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text(label, Modifier.weight(1f),
                                fontWeight = if (label == tr("صافي الربح")) FontWeight.Bold else FontWeight.Normal)
                            MoneyText(v, currency)
                        }
                    }
                    Text(tr("الإيرادات بعد المرتجعات، والتكلفة من بنود الفواتير والمرتجعات المعادة للمخزون."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            else -> item {
                val inventory = balance("1200")
                val assets = balance("1000") + balance("1010") + balance("1100") + inventory
                val liabilities = -balance("2000")
                AppCard(Modifier.fillMaxWidth()) {
                    listOf(
                        tr("الصندوق") to balance("1000"),
                        tr("البنك والتحويلات") to balance("1010"),
                        tr("ذمم العملاء") to balance("1100"),
                        tr("المخزون بسعر التكلفة") to inventory,
                        tr("إجمالي الأصول") to assets,
                        tr("ذمم الموردين") to liabilities,
                        tr("صافي الأصول (حقوق الملكية)") to (assets - liabilities)
                    ).forEach { (label, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text(label, Modifier.weight(1f)); MoneyText(v, currency)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var debit by remember { mutableStateOf("1000") }
        var credit by remember { mutableStateOf("3000") }
        var amount by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var error by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("قيد يدوي")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("الحساب المدين"), fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ACCOUNTS.forEach { a -> FilterChip(debit == a.code, { debit = a.code }, label = { Text(tr(a.nameAr)) }) }
                    }
                    Text(tr("الحساب الدائن"), fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ACCOUNTS.forEach { a -> FilterChip(credit == a.code, { credit = a.code }, label = { Text(tr(a.nameAr)) }) }
                    }
                    OutlinedTextField(amount, { amount = it }, label = { Text(tr("المبلغ")) }, singleLine = true)
                    OutlinedTextField(desc, { desc = it }, label = { Text(tr("البيان")) }, singleLine = true)
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = MoneyMath.parse(amount, currency.digits)
                    when {
                        debit == credit -> error = tr("اختر حسابين مختلفين")
                        minor == null || minor <= 0 -> error = tr("أدخل مبلغاً صحيحاً أكبر من صفر")
                        else -> {
                            val entry = JournalEntry(
                                "man-" + System.currentTimeMillis(), System.currentTimeMillis(),
                                desc.ifBlank { tr("قيد يدوي") },
                                listOf(JournalLine(debit, minor, 0), JournalLine(credit, 0, minor)), true)
                            viewModel.saveAccountingJournal(manualToJson(manual + entry))
                            showAdd = false
                        }
                    }
                }) { Text(tr("حفظ")) }
            },
            dismissButton = { OutlinedButton(onClick = { showAdd = false }) { Text(tr("إلغاء")) } }
        )
    }
}
