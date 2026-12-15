package com.moaz.cashier.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Widgets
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.StocktakeItem
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.AppLanguage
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
    Account("1300", "الأصول الثابتة", "أصول"),
    Account("1310", "مجمع الإهلاك", "أصول"),
    Account("2000", "ذمم الموردين", "خصوم"),
    Account("2100", "رواتب مستحقة", "خصوم"),
    Account("2200", "ضرائب مستحقة", "خصوم"),
    Account("3000", "رأس المال", "حقوق ملكية"),
    Account("3100", "الأرباح المحتجزة", "حقوق ملكية"),
    Account("4000", "إيرادات المبيعات", "إيرادات"),
    Account("5000", "تكلفة البضاعة المباعة", "مصروفات"),
    Account("5100", "المصروفات التشغيلية", "مصروفات"),
    Account("5200", "مصروف الإهلاك", "مصروفات"),
    Account("5300", "الرواتب والأجور", "مصروفات"),
    Account("5400", "مصروف الضرائب", "مصروفات"),
    // Stocktake shortage/surplus and damaged/lost stock. A credit
    // balance here is a stocktake gain (surplus found on counting).
    Account("5500", "فروقات الجرد والتلف", "مصروفات")
)

private fun accountName(code: String): String =
    ACCOUNTS.firstOrNull { it.code == code }?.let { tr(it.nameAr) } ?: code

/** One organised navigation tile: icon on top, full name below,
 * never clipped by a scrolling chip row. */
@Composable
private fun NavTile(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    minHeight: Dp = 76.dp,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .heightIn(min = minHeight)
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow)
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) Icon(
                icon, contentDescription = label,
                modifier = Modifier.size(22.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 3)
        }
    }
}

/** Full-width account selector: shows the whole account name and
 * opens a complete list, instead of clipped scrolling chips. */
@Composable
private fun AccountSelector(
    selectedCode: String,
    codes: List<String>,
    onSelect: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text(
            selectedCode + " \u2022 " + accountName(selectedCode),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Start,
            maxLines = 2)
        Icon(Icons.Filled.ExpandMore, contentDescription = tr("اختر الحساب"))
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(tr("اختر الحساب")) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(codes) { code ->
                    val acc = ACCOUNTS.firstOrNull { it.code == code }
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { onSelect(code); open = false }
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                code + " \u2022 " + accountName(code),
                                fontWeight = if (code == selectedCode)
                                    FontWeight.Bold else FontWeight.Normal)
                            if (acc != null) Text(
                                tr(acc.typeAr),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (code == selectedCode) Icon(
                            Icons.Filled.Check, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = { open = false }) { Text(tr("إلغاء")) }
        }
    )
}

private data class AiRecommendation(
    val priority: Int, // 0 high, 1 medium, 2 low
    val text: String,
    val actionLabel: String,
    val action: () -> Unit
)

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

private fun moduleRoot(json: String): JSONObject =
    try { if (json.isBlank()) JSONObject() else JSONObject(json) } catch (e: Exception) { JSONObject() }
private fun JSONObject.arr(key: String): JSONArray = optJSONArray(key) ?: JSONArray()
/** Sum of the monthly depreciation entries actually posted: each
 * month posts cost/life (integer division), the final month posts
 * the remainder, so book value must use this — not cost*months/life,
 * which drifts by rounding. */
private fun accumulatedDepreciation(cost: Long, life: Int, months: Int): Long =
    if (months >= life) cost else (cost / life) * months

private fun monthDiff(from: Long, to: Long): Int {
    val a = java.util.Calendar.getInstance().apply { timeInMillis = from }
    val b = java.util.Calendar.getInstance().apply { timeInMillis = to }
    return ((b.get(java.util.Calendar.YEAR) - a.get(java.util.Calendar.YEAR)) * 12 +
        b.get(java.util.Calendar.MONTH) - a.get(java.util.Calendar.MONTH)).coerceAtLeast(0)
}

@Composable
fun AccountingScreen(viewModel: CashierViewModel, tab: Int, onTabChange: (Int) -> Unit, onBack: () -> Unit, module: Int = 0, onModuleChange: (Int) -> Unit = {}, openManualSignal: Int = 0, onOpenManualConsumed: () -> Unit = {}) {
    val sales by viewModel.sales.collectAsState()
    val expenses by viewModel.expenses.collectAsState()
    val purchases by viewModel.purchases.collectAsState()
    val customerPayments by viewModel.customerPayments.collectAsState()
    val supplierPayments by viewModel.supplierPaymentsAll.collectAsState()
    val products by viewModel.products.collectAsState()
    val customers by viewModel.customers.collectAsState()
    val variants by viewModel.variants.collectAsState()
    val stocktakes by viewModel.stocktakes.collectAsState()
    // Items of applied stocktakes, loaded once per stocktake list so
    // their variances can post to 5500 instead of vanishing into the
    // opening-inventory plug below.
    var appliedStocktakeItems by remember {
        mutableStateOf<Map<Long, List<StocktakeItem>>>(emptyMap())
    }
    LaunchedEffect(stocktakes) {
        try {
            appliedStocktakeItems = stocktakes
                .filter { it.isApplied }
                .associate { it.id to viewModel.stocktakeItems(it.id) }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Keep the previous map; the plug below still balances.
        }
    }
    val saleItems by viewModel.accountingSaleItems.collectAsState()
    val returns by viewModel.returns.collectAsState()
    val returnItems by viewModel.accountingReturnItems.collectAsState()
    val manualJson by viewModel.accountingJournalJson.collectAsState()
    val modulesJson by viewModel.accountingModulesJson.collectAsState()
    val modules = remember(modulesJson) { moduleRoot(modulesJson) }
    fun saveModules(mutator: (JSONObject) -> Unit) {
        val copy = moduleRoot(modules.toString()); mutator(copy)
        viewModel.saveAccountingModules(copy.toString())
    }
    // Settle an accrued payroll/tax record: stamp paidAt + the
    // cash/bank account on the same JSON record. Entry derivation
    // then posts debit payable / credit 1000|1010 on that date
    // instead of rewriting the original accrual.
    fun settleModule(key: String, id: String, payAccount: String) {
        saveModules { root ->
            val arr = root.arr(key)
            for (j in 0 until arr.length()) {
                val o = arr.optJSONObject(j) ?: continue
                if (o.optString("id") == id && !o.optBoolean("paid")) {
                    o.put("paid", true)
                    o.put("paidAt", System.currentTimeMillis())
                    o.put("payAccount", payAccount)
                    break
                }
            }
            root.put(key, arr)
        }
    }
    val currency by viewModel.baseCurrency.collectAsState()

    val manual = remember(manualJson) { parseManual(manualJson) }
    val entries = remember(sales, saleItems, returns, returnItems, expenses, purchases, customerPayments, supplierPayments, products, variants, stocktakes, appliedStocktakeItems, manual, modulesJson) {
        val list = mutableListOf<JournalEntry>()
        val costBySale = saleItems.groupBy { it.saleId }
            .mapValues { (_, items) -> items.sumOf {
                it.costMinor.coerceAtLeast(0) * it.quantity.coerceAtLeast(0) } }
        // A zero-total sale (e.g. 100% discount) still consumed stock,
        // so it must post its COGS even though it posts no revenue.
        sales.filter { s ->
            !s.voided && (s.totalMinor > 0 || (costBySale[s.id] ?: 0L) > 0)
        }.forEach { s ->
            // Tendered cash can include change; recognise only the
            // invoice total, transfer first then cash.
            val total = s.totalMinor.coerceAtLeast(0)
            val bank = s.transferPaidMinor.coerceIn(0, total)
            val cash = s.cashPaidMinor.coerceIn(0, total - bank)
            val recv = total - cash - bank
            val lines = mutableListOf<JournalLine>()
            if (cash > 0) lines += JournalLine("1000", cash, 0)
            if (bank > 0) lines += JournalLine("1010", bank, 0)
            if (recv > 0) lines += JournalLine("1100", recv, 0)
            if (total > 0) lines += JournalLine("4000", 0, total)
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
        // A zero-total return (e.g. fully discounted sale) that put
        // stock back still reverses COGS, even with no refund lines.
        returns.filter { ret ->
            ret.saleId !in voidedSaleIds &&
                (ret.totalMinor > 0 || (restockedByReturn[ret.id] ?: 0L) > 0)
        }.forEach { ret ->
            val lines = mutableListOf<JournalLine>()
            if (ret.totalMinor > 0) {
                lines += JournalLine("4000", ret.totalMinor, 0)
                lines += JournalLine(
                    if (ret.refundMethod == "debt") "1100" else "1000",
                    0, ret.totalMinor)
            }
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
            if (paid > 0) lines += JournalLine(
                if (p.paidMethod == "transfer") "1010" else "1000", 0, paid)
            if (p.totalMinor - paid > 0) lines += JournalLine("2000", 0, p.totalMinor - paid)
            list += JournalEntry("pur-${p.id}", p.createdAt, tr("فاتورة شراء") + " #" + p.id, lines)
        }
        expenses.filter { it.amountMinor > 0 }.forEach { e ->
            list += JournalEntry("exp-${e.id}", e.createdAt,
                e.title.ifBlank { tr("مصروف") },
                listOf(JournalLine("5100", e.amountMinor, 0),
                    JournalLine(if (e.method == "transfer") "1010" else "1000",
                        0, e.amountMinor)))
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
        // Fixed assets, payroll and tax records (stored as JSON in
        // settings; entries derived deterministically, never double-posted).
        val assets = modules.arr("assets")
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val cost = a.optLong("cost"); if (cost <= 0) continue
            val at = a.optLong("at")
            // Unknown/corrupt pay account would leave the entry
            // unbalanced in the trial balance; fall back to cash.
            val pay = a.optString("pay", "1000")
                .takeIf { code -> ACCOUNTS.any { it.code == code } } ?: "1000"
            list += JournalEntry("asset-" + a.optString("id"), at,
                tr("شراء أصل ثابت") + ": " + a.optString("name"),
                listOf(JournalLine("1300", cost, 0), JournalLine(pay, 0, cost)))
            val life = a.optInt("life", 60).coerceAtLeast(1)
            val months = minOf(monthDiff(at, System.currentTimeMillis()), life)
            val monthly = cost / life
            for (m in 1..months) {
                val amount = if (m == life) cost - monthly * (life - 1) else monthly
                if (amount > 0) list += JournalEntry(
                    "depr-" + a.optString("id") + "-" + m, at + m * 2592000000L,
                    tr("إهلاك") + ": " + a.optString("name"),
                    listOf(JournalLine("5200", amount, 0), JournalLine("1310", 0, amount)))
            }
        }
        val payroll = modules.arr("payroll")
        for (i in 0 until payroll.length()) {
            val r = payroll.optJSONObject(i) ?: continue
            val gross = r.optLong("gross"); if (gross <= 0) continue
            val ded = r.optLong("ded").coerceIn(0, gross); val net = gross - ded
            // paidAt > 0 means it was accrued as payable first and
            // settled later: keep the accrual on 2100 and post a
            // separate settlement entry on the payment date, so cash
            // is not back-dated. Records created already-paid have
            // no paidAt and credit cash/bank directly, as before.
            val paidAt = r.optLong("paidAt")
            val payAccount = r.optString("payAccount", "1000")
                .takeIf { it == "1000" || it == "1010" } ?: "1000"
            val lines = mutableListOf(JournalLine("5300", gross, 0))
            if (net > 0) lines += JournalLine(
                when {
                    !r.optBoolean("paid", true) || paidAt > 0 -> "2100"
                    else -> payAccount
                }, 0, net)
            if (ded > 0) lines += JournalLine("2200", 0, ded)
            list += JournalEntry("pay-" + r.optString("id"), r.optLong("at"),
                tr("راتب") + ": " + r.optString("name"), lines)
            if (paidAt > 0 && net > 0) list += JournalEntry(
                "pay-settle-" + r.optString("id"), paidAt,
                tr("راتب") + ": " + r.optString("name"),
                listOf(JournalLine("2100", net, 0), JournalLine(payAccount, 0, net)))
        }
        val taxes = modules.arr("taxes")
        for (i in 0 until taxes.length()) {
            val r = taxes.optJSONObject(i) ?: continue
            val amount = r.optLong("amount"); if (amount <= 0) continue
            val paidAt = r.optLong("paidAt")
            val payAccount = r.optString("payAccount", "1000")
                .takeIf { it == "1000" || it == "1010" } ?: "1000"
            list += JournalEntry("tax-" + r.optString("id"), r.optLong("at"),
                tr("ضريبة") + ": " + r.optString("name") + " (" + r.optString("country") + ")",
                listOf(JournalLine("5400", amount, 0),
                    JournalLine(
                        if (!r.optBoolean("paid") || paidAt > 0) "2200" else payAccount,
                        0, amount)))
            if (paidAt > 0) list += JournalEntry(
                "tax-settle-" + r.optString("id"), paidAt,
                tr("ضريبة") + ": " + r.optString("name") + " (" + r.optString("country") + ")",
                listOf(JournalLine("2200", amount, 0), JournalLine(payAccount, 0, amount)))
        }
        // Applied stocktakes post their variance explicitly to
        // 5500 (shortage = debit expense, surplus = credit gain),
        // valued at each product's current cost — the count itself
        // stores quantities only. Items whose product was deleted
        // have no known cost and fall through to the plug below.
        val costByProduct = products.associate { it.id to it.costMinor }
        stocktakes.filter { it.isApplied }.forEach { st ->
            val items = appliedStocktakeItems[st.id] ?: return@forEach
            val varianceValue = items.sumOf { item ->
                item.variance.toLong() *
                    (costByProduct[item.productId]?.coerceAtLeast(0) ?: 0L)
            }
            if (varianceValue != 0L) list += JournalEntry(
                "stocktake-" + st.id, st.appliedAt ?: st.createdAt,
                (if (AppLanguage.isArabic) "فروقات جرد"
                    else "Stocktake differences") + " #" + st.id,
                if (varianceValue < 0) listOf(
                    JournalLine("5500", -varianceValue, 0),
                    JournalLine("1200", 0, -varianceValue))
                else listOf(
                    JournalLine("1200", varianceValue, 0),
                    JournalLine("5500", 0, varianceValue)))
        }
        // Reconcile the inventory account to stock actually on hand,
        // including variant stock (a separate pool from product
        // stock: a variant sale decrements only the variant).
        // A positive remainder is stock that existed before recorded
        // purchases, i.e. opening capital. A negative remainder is
        // stock the books expect but the shelf does not have
        // (shortage/damage/unrecorded loss), so it surfaces on 5500
        // instead of silently reducing capital. Either way the
        // entry is balanced, so the trial balance still balances.
        val actualInventory = products.sumOf {
            it.stock.coerceAtLeast(0).toLong() * it.costMinor.coerceAtLeast(0)
        } + variants.sumOf {
            it.stock.coerceAtLeast(0).toLong() * it.costMinor.coerceAtLeast(0)
        }
        val inventoryMovements = (list + manual).sumOf { e ->
            e.lines.filter { it.account == "1200" }
                .sumOf { it.debit - it.credit } }
        val opening = actualInventory - inventoryMovements
        if (opening > 0) list += JournalEntry(
            "opening-inventory", 0L, tr("رصيد افتتاحي للمخزون"),
            listOf(JournalLine("1200", opening, 0),
                JournalLine("3000", 0, opening)))
        else if (opening < 0) list += JournalEntry(
            "inventory-shortage", 0L,
            tr("عجز مخزون — فروقات جرد وتلف"),
            listOf(JournalLine("5500", -opening, 0),
                JournalLine("1200", 0, -opening)))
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
    LaunchedEffect(openManualSignal) {
        if (openManualSignal > 0) {
            showAdd = true
            onOpenManualConsumed()
        }
    }
    var aiDays by remember { mutableStateOf(30) }
    var showModuleAdd by remember { mutableStateOf(false) }
    val sectionTiles = listOf(
        "شجرة الحسابات" to Icons.Filled.AccountBalance,
        "القيود اليومية" to Icons.Filled.ReceiptLong,
        "الأستاذ" to Icons.Filled.MenuBook,
        "ميزان المراجعة" to Icons.Filled.Scale,
        "قائمة الدخل" to Icons.Filled.TrendingUp,
        "الميزانية" to Icons.Filled.PieChart,
        "الوحدات" to Icons.Filled.Widgets,
        "قيد يدوي" to Icons.Filled.EditNote
    )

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
            }
            Spacer(Modifier.height(10.dp))
            // Organised section grid (4 x 2): every name shown in
            // full, no scrolling chips to clip in RTL/LTR. The
            // eighth tile opens the manual-entry dialog.
            sectionTiles.withIndex().chunked(4).forEach { rowTiles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowTiles.forEach { (i, tile) ->
                        NavTile(
                            label = tr(tile.first),
                            icon = tile.second,
                            selected = i < 7 && tab == i,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (i == 7) showAdd = true else onTabChange(i)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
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
                        // Show each balance on its normal side:
                        // liabilities/equity/revenue (and accumulated
                        // depreciation, a contra-asset) are
                        // credit-normal, so they must not read negative.
                        MoneyText(
                            if (acc.typeAr in listOf("خصوم", "حقوق ملكية", "إيرادات") ||
                                acc.code == "1310") -balance(acc.code)
                            else balance(acc.code), currency)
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
                                Text((if (e.at > 0) SimpleDateFormat("dd-MM-yyyy", Locale.US)
                                        .format(Date(e.at))
                                    else if (AppLanguage.isArabic) "تسوية افتتاحية (بدون تاريخ)"
                                    else "Opening adjustment (no date)") +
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
                    AccountSelector(ledgerAccount, ACCOUNTS.map { it.code }) {
                        ledgerAccount = it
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
                                Text(if (e.at > 0) SimpleDateFormat("dd-MM-yyyy", Locale.US)
                                        .format(Date(e.at))
                                    else if (AppLanguage.isArabic) "تسوية افتتاحية (بدون تاريخ)"
                                    else "Opening adjustment (no date)",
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
                val depr = balance("5200"); val salaries = balance("5300"); val taxExp = balance("5400")
                // Debit = shortage/damage loss; credit = stocktake gain.
                val stockDiff = balance("5500")
                val net = revenue - cogs - opex - depr - salaries - taxExp - stockDiff
                AppCard(Modifier.fillMaxWidth()) {
                    listOf(
                        tr("إيرادات المبيعات") to revenue,
                        tr("تكلفة البضاعة المباعة") to -cogs,
                        tr("المصروفات التشغيلية") to -opex,
                        tr("مصروف الإهلاك") to -depr,
                        tr("الرواتب والأجور") to -salaries,
                        tr("مصروف الضرائب") to -taxExp,
                        tr("فروقات الجرد والتلف") to -stockDiff,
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
            5 -> item {
                val inventory = balance("1200")
                val fixedNet = balance("1300") + balance("1310")
                val assets = balance("1000") + balance("1010") + balance("1100") + inventory + fixedNet
                val liabilities = -balance("2000") - balance("2100") - balance("2200")
                AppCard(Modifier.fillMaxWidth()) {
                    listOf(
                        tr("الصندوق") to balance("1000"),
                        tr("البنك والتحويلات") to balance("1010"),
                        tr("ذمم العملاء") to balance("1100"),
                        tr("المخزون بسعر التكلفة") to inventory,
                        tr("الأصول الثابتة بعد الإهلاك") to fixedNet,
                        tr("إجمالي الأصول") to assets,
                        tr("ذمم الموردين") to -balance("2000"),
                        tr("رواتب مستحقة") to -balance("2100"),
                        tr("ضرائب مستحقة") to -balance("2200"),
                        tr("صافي الأصول (حقوق الملكية)") to (assets - liabilities)
                    ).forEach { (label, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text(label, Modifier.weight(1f)); MoneyText(v, currency)
                        }
                    }
                }
            }

            else -> {
                item {
                    val moduleTiles = listOf(
                        "الأصول والإهلاك" to Icons.Filled.Business,
                        "الرواتب" to Icons.Filled.Payments,
                        "الضرائب" to Icons.Filled.Percent,
                        "الموازنات ومراكز التكلفة" to Icons.Filled.Savings,
                        "الفترات المالية" to Icons.Filled.CalendarMonth,
                        "الذكاء المالي" to Icons.Filled.AutoAwesome
                    )
                    moduleTiles.withIndex().chunked(3).forEach { rowTiles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowTiles.forEach { (i, tile) ->
                                NavTile(
                                    label = tr(tile.first),
                                    icon = tile.second,
                                    selected = module == i,
                                    modifier = Modifier.weight(1f),
                                    minHeight = 88.dp
                                ) { onModuleChange(i) }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (module < 4) Button(onClick = { showModuleAdd = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null); Text(tr("إضافة"))
                    }
                }
                when (module) {
                    0 -> {
                        val arr = modules.arr("assets")
                        if (arr.length() == 0) item { Text(tr("لا توجد أصول ثابتة بعد")) }
                        items((0 until arr.length()).map { arr.optJSONObject(it) }) { a ->
                            if (a != null) AppCard(Modifier.fillMaxWidth()) {
                                val cost = a.optLong("cost"); val life = a.optInt("life", 60).coerceAtLeast(1)
                                val months = minOf(monthDiff(a.optLong("at"), System.currentTimeMillis()), life)
                                val accum = accumulatedDepreciation(cost, life, months)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(a.optString("name"), fontWeight = FontWeight.Bold)
                                        Text(tr("العمر بالشهور") + ": " + life + " • " + tr("إهلاك متراكم") + " " + months + "/" + life,
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        MoneyText(cost - accum, currency)
                                        Text(tr("القيمة الدفترية"), style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = { saveModules { root ->
                                        val old = root.arr("assets"); val kept = JSONArray()
                                        for (j in 0 until old.length()) if (old.optJSONObject(j)?.optString("id") != a.optString("id")) kept.put(old.get(j))
                                        root.put("assets", kept) } }) {
                                        Icon(Icons.Filled.Delete, contentDescription = tr("حذف")) }
                                }
                            }
                        }
                    }
                    1 -> {
                        val arr = modules.arr("payroll")
                        if (arr.length() == 0) item { Text(tr("لا توجد رواتب مسجلة بعد")) }
                        items((0 until arr.length()).map { arr.optJSONObject(it) }) { r ->
                            if (r != null) AppCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(r.optString("name"), fontWeight = FontWeight.Bold)
                                        Text(if (r.optBoolean("paid", true)) tr("مدفوع") else tr("مستحق"),
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                    MoneyText(r.optLong("gross") - r.optLong("ded"), currency)
                                    IconButton(onClick = { saveModules { root ->
                                        val old = root.arr("payroll"); val kept = JSONArray()
                                        for (j in 0 until old.length()) if (old.optJSONObject(j)?.optString("id") != r.optString("id")) kept.put(old.get(j))
                                        root.put("payroll", kept) } }) {
                                        Icon(Icons.Filled.Delete, contentDescription = tr("حذف")) }
                                }
                                if (!r.optBoolean("paid", true)) Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        settleModule("payroll", r.optString("id"), "1000") }) {
                                        Text(if (AppLanguage.isArabic) "تم الدفع نقداً"
                                            else "Paid in cash") }
                                    OutlinedButton(onClick = {
                                        settleModule("payroll", r.optString("id"), "1010") }) {
                                        Text(if (AppLanguage.isArabic) "تم الدفع بالتحويل"
                                            else "Paid by transfer") }
                                }
                            }
                        }
                    }
                    2 -> {
                        val arr = modules.arr("taxes")
                        item { Text(tr("ضرائب قابلة للتخصيص حسب الدولة: سجّل الاسم والدولة والنسبة والمبلغ، ويُقيّد تلقائياً."),
                            style = MaterialTheme.typography.bodySmall) }
                        if (arr.length() == 0) item { Text(tr("لا توجد ضرائب مسجلة بعد")) }
                        items((0 until arr.length()).map { arr.optJSONObject(it) }) { r ->
                            if (r != null) AppCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(r.optString("name") + " • " + r.optString("country"), fontWeight = FontWeight.Bold)
                                        Text(r.optString("rate") + "% • " + if (r.optBoolean("paid")) tr("مدفوع") else tr("مستحق"),
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                    MoneyText(r.optLong("amount"), currency)
                                    IconButton(onClick = { saveModules { root ->
                                        val old = root.arr("taxes"); val kept = JSONArray()
                                        for (j in 0 until old.length()) if (old.optJSONObject(j)?.optString("id") != r.optString("id")) kept.put(old.get(j))
                                        root.put("taxes", kept) } }) {
                                        Icon(Icons.Filled.Delete, contentDescription = tr("حذف")) }
                                }
                                if (!r.optBoolean("paid")) Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        settleModule("taxes", r.optString("id"), "1000") }) {
                                        Text(if (AppLanguage.isArabic) "تم الدفع نقداً"
                                            else "Paid in cash") }
                                    OutlinedButton(onClick = {
                                        settleModule("taxes", r.optString("id"), "1010") }) {
                                        Text(if (AppLanguage.isArabic) "تم الدفع بالتحويل"
                                            else "Paid by transfer") }
                                }
                            }
                        }
                    }
                    3 -> {
                        val arr = modules.arr("budgets")
                        if (arr.length() == 0) item { Text(tr("لا توجد موازنات بعد")) }
                        items((0 until arr.length()).map { arr.optJSONObject(it) }) { r ->
                            if (r != null) AppCard(Modifier.fillMaxWidth()) {
                                val budget = r.optLong("amount")
                                val actual = balance(r.optString("account", "5100"))
                                Column {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(r.optString("name"), fontWeight = FontWeight.Bold)
                                            Text(tr("مركز تكلفة") + ": " + r.optString("center") + " • " + accountName(r.optString("account", "5100")),
                                                style = MaterialTheme.typography.bodySmall)
                                        }
                                        IconButton(onClick = { saveModules { root ->
                                            val old = root.arr("budgets"); val kept = JSONArray()
                                            for (j in 0 until old.length()) if (old.optJSONObject(j)?.optString("id") != r.optString("id")) kept.put(old.get(j))
                                            root.put("budgets", kept) } }) {
                                            Icon(Icons.Filled.Delete, contentDescription = tr("حذف")) }
                                    }
                                    Row(Modifier.fillMaxWidth()) {
                                        Text(tr("الموازنة") + ": ", Modifier.weight(1f)); MoneyText(budget, currency)
                                    }
                                    Row(Modifier.fillMaxWidth()) {
                                        Text(tr("الفعلي") + ": ", Modifier.weight(1f)); MoneyText(actual, currency)
                                    }
                                    Row(Modifier.fillMaxWidth()) {
                                        Text(tr("المتبقي") + ": ", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                        MoneyText(budget - actual, currency)
                                    }
                                }
                            }
                        }
                    }
                    4 -> item {
                        val startMonth = modules.optInt("fiscalStartMonth", 1).coerceIn(1, 12)
                        val closedUntil = modules.optLong("closedUntil", 0L)
                        AppCard(Modifier.fillMaxWidth()) {
                            Text(tr("السنة المالية والفترات"), fontWeight = FontWeight.Bold)
                            Text(tr("شهر بداية السنة المالية") + ": " + startMonth)
                            (1..12).chunked(6).forEach { rowMonths ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowMonths.forEach { m ->
                                        NavTile(
                                            label = m.toString(),
                                            icon = null,
                                            selected = startMonth == m,
                                            modifier = Modifier.weight(1f),
                                            minHeight = 44.dp
                                        ) { saveModules { it.put("fiscalStartMonth", m) } }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(if (closedUntil > 0) tr("مقفلة حتى") + " " +
                                SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(closedUntil))
                                else tr("لا توجد فترة مقفلة"))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { saveModules { it.put("closedUntil", System.currentTimeMillis()) } }) {
                                    Text(tr("إقفال حتى اليوم")) }
                                OutlinedButton(onClick = { saveModules { it.put("closedUntil", 0L) } }) {
                                    Text(tr("إعادة فتح")) }
                            }
                            Text(tr("الإقفال علامة تنظيمية للفترة؛ القيود التلقائية من عمليات المحل لا تُحذف."),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    else -> {
                        // FINANCE AI (v1.14.7): local analysis of the
                        // shop's real data only — period comparison,
                        // trend, debt / stagnant-stock / cash outlook
                        // and prioritised actions. No external model.
                        val now = System.currentTimeMillis()
                        val dayMs = 86_400_000L
                        fun L(ar: String, en: String) =
                            if (AppLanguage.isArabic) ar else en
                        fun money(v: Long) = MoneyMath.format(v, currency)
                        fun pct(v: Double) =
                            String.format(Locale.US, "%+.1f%%", v)
                        val from = now - aiDays * dayMs
                        val prevFrom = now - 2L * aiDays * dayMs
                        fun accIn(code: String, f: Long, t: Long): Long =
                            entries.filter { it.at in f until t }.sumOf { e ->
                                e.lines.filter { it.account == code }
                                    .sumOf { it.debit - it.credit } }
                        val costCodes = listOf("5100", "5200", "5300", "5400", "5500")
                        val revenue = -accIn("4000", from, now + 1)
                        val prevRevenue = -accIn("4000", prevFrom, from)
                        val cogs = accIn("5000", from, now + 1)
                        val costs = costCodes.sumOf { accIn(it, from, now + 1) }
                        val prevCosts = costCodes.sumOf { accIn(it, prevFrom, from) }
                        val net = revenue - cogs - costs
                        val prevNet = prevRevenue -
                            accIn("5000", prevFrom, from) - prevCosts
                        val margin = if (revenue > 0) net * 100.0 / revenue else 0.0
                        val revenueChange = if (prevRevenue > 0)
                            (revenue - prevRevenue) * 100.0 / prevRevenue else null
                        val netChange = if (prevNet != 0L)
                            (net - prevNet) * 100.0 /
                                kotlin.math.abs(prevNet).toDouble() else null
                        val receivables = balance("1100")
                        val inventory = balance("1200")
                        val cashBank = balance("1000") + balance("1010")
                        val payables = (-balance("2000")).coerceAtLeast(0) +
                            (-balance("2100")).coerceAtLeast(0) +
                            (-balance("2200")).coerceAtLeast(0)

                        // Per-customer debt: credit sales minus
                        // collections and debt-refund returns.
                        val debtByCustomer = mutableMapOf<Long, Long>()
                        sales.filter { !it.voided && it.customerId != null &&
                            it.creditMinor > 0 }.forEach {
                            debtByCustomer[it.customerId!!] =
                                (debtByCustomer[it.customerId!!] ?: 0L) + it.creditMinor }
                        customerPayments.forEach {
                            debtByCustomer[it.customerId] =
                                (debtByCustomer[it.customerId] ?: 0L) - it.amountMinor }
                        val voidedIds = sales.filter { it.voided }.map { it.id }.toSet()
                        returns.filter { it.saleId !in voidedIds &&
                            it.refundMethod == "debt" && it.customerId != null }
                            .forEach {
                                debtByCustomer[it.customerId!!] =
                                    (debtByCustomer[it.customerId!!] ?: 0L) - it.totalMinor }
                        val debtors = debtByCustomer.filter { it.value > 0 }
                        val topDebtor = debtors.maxByOrNull { it.value }
                        val topDebtorName = topDebtor?.let { d ->
                            customers.firstOrNull { it.id == d.key }?.name
                        } ?: ""
                        val oldCreditSales = sales.filter { !it.voided &&
                            it.creditMinor > 0 && it.createdAt < now - 30 * dayMs }
                            .sumOf { it.creditMinor }

                        // Stagnant stock: on hand but not sold in
                        // the last 60 days (or never sold).
                        val saleDateById = sales.associate { it.id to it.createdAt }
                        val lastSoldByProduct = mutableMapOf<Long, Long>()
                        saleItems.forEach { item ->
                            val at = saleDateById[item.saleId] ?: return@forEach
                            val prev = lastSoldByProduct[item.productId] ?: 0L
                            if (at > prev) lastSoldByProduct[item.productId] = at
                        }
                        val stagnant = products.filter { it.stock > 0 &&
                            (lastSoldByProduct[it.id] ?: 0L) < now - 60 * dayMs }
                            .sortedByDescending {
                                it.stock.toLong() * it.costMinor.coerceAtLeast(0) }
                        val stagnantValue = stagnant.sumOf {
                            it.stock.toLong() * it.costMinor.coerceAtLeast(0) }
                        val lowStockCount = products.count {
                            it.stock in 1..it.lowStockThreshold }
                        val outStockCount = products.count { it.stock == 0 }

                        // Cash outlook: last 30 days' real cash
                        // movement projected over the next 30 days.
                        val from30 = now - 30 * dayMs
                        val inflow30 = sales.filter { !it.voided &&
                            it.createdAt >= from30 }.sumOf {
                            minOf(it.totalMinor.coerceAtLeast(0),
                                it.cashPaidMinor.coerceAtLeast(0) +
                                    it.transferPaidMinor.coerceAtLeast(0)) } +
                            customerPayments.filter { it.createdAt >= from30 }
                                .sumOf { it.amountMinor.coerceAtLeast(0) }
                        val outflow30 = expenses.filter { it.createdAt >= from30 }
                            .sumOf { it.amountMinor.coerceAtLeast(0) } +
                            supplierPayments.filter { it.createdAt >= from30 }
                                .sumOf { it.amountMinor.coerceAtLeast(0) } +
                            purchases.filter { it.createdAt >= from30 }
                                .sumOf { it.paidMinor.coerceAtLeast(0) } +
                            returns.filter { it.saleId !in voidedIds &&
                                it.refundMethod != "debt" && it.createdAt >= from30 }
                                .sumOf { it.totalMinor.coerceAtLeast(0) }
                        val netFlow30 = inflow30 - outflow30
                        val projectedCash = cashBank + netFlow30

                        item {
                            AppCard(Modifier.fillMaxWidth()) {
                                Text(tr("الذكاء المالي"), fontWeight = FontWeight.Bold)
                                Text(tr("تحليل محلي ذكي من بيانات المحل الحقيقية، بدون نموذج خارجي."),
                                    style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(7, 30, 90).forEach { d ->
                                        NavTile(
                                            label = L("آخر $d يوماً", "Last $d days"),
                                            icon = null,
                                            selected = aiDays == d,
                                            modifier = Modifier.weight(1f),
                                            minHeight = 44.dp
                                        ) { aiDays = d }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    L("الفترة: آخر $aiDays يوماً مقارنة بالفترة السابقة لها",
                                        "Period: last $aiDays days vs the previous period") +
                                        " • " + tr("المصدر") + ": " +
                                        tr("قيود المحاسبة والمبيعات والمخزون"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                listOf(
                                    tr("إيرادات المبيعات") to revenue,
                                    tr("تكلفة البضاعة المباعة") to cogs,
                                    tr("المصروفات والرواتب والإهلاك والضرائب") to costs,
                                    tr("صافي الربح") to net
                                ).forEach { (label, v) ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                        Text(label, Modifier.weight(1f),
                                            fontWeight = if (label == tr("صافي الربح"))
                                                FontWeight.Bold else FontWeight.Normal)
                                        MoneyText(v, currency)
                                    }
                                }
                                Text(
                                    tr("هامش الربح") + ": " +
                                        String.format(Locale.US, "%.1f%%", margin),
                                    fontWeight = FontWeight.Bold)
                                if (revenueChange != null) Text(
                                    L("تغيّر الإيرادات عن الفترة السابقة: ",
                                        "Revenue change vs previous period: ") +
                                        pct(revenueChange) + " (" +
                                        money(prevRevenue) + " ← " +
                                        money(revenue) + ")",
                                    style = MaterialTheme.typography.bodySmall)
                                if (netChange != null) Text(
                                    L("تغيّر صافي الربح عن الفترة السابقة: ",
                                        "Net profit change vs previous period: ") +
                                        pct(netChange) + " (" +
                                        money(prevNet) + " ← " +
                                        money(net) + ")",
                                    style = MaterialTheme.typography.bodySmall)
                                if (revenue == 0L) Text(
                                    tr("لا توجد إيرادات مسجلة بعد؛ ابدأ البيع لتفعيل التحليل."),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        item {
                            // Daily revenue trend, last 14 days.
                            val daily = (13 downTo 0).map { d ->
                                val start = now - (d + 1) * dayMs
                                -accIn("4000", start, start + dayMs)
                            }
                            val maxDaily = daily.maxOrNull() ?: 0L
                            val avgDaily = daily.sum() / 14
                            AppCard(Modifier.fillMaxWidth()) {
                                Text(
                                    L("اتجاه المبيعات — آخر 14 يوماً",
                                        "Sales trend — last 14 days"),
                                    fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(72.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    daily.forEach { v ->
                                        val frac = if (maxDaily > 0)
                                            (v.coerceAtLeast(0).toDouble() /
                                                maxDaily).coerceIn(0.0, 1.0)
                                            else 0.0
                                        Box(
                                            Modifier.weight(1f)
                                                .height((8 + 56 * frac).dp)
                                                .clip(RoundedCornerShape(
                                                    topStart = 4.dp, topEnd = 4.dp))
                                                .background(
                                                    if (v == maxDaily && maxDaily > 0)
                                                        MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme
                                                        .primary.copy(alpha = 0.35f)))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    L("أعلى يوم: ", "Best day: ") + money(maxDaily) +
                                        " • " + L("المتوسط اليومي: ", "Daily average: ") +
                                        money(avgDaily),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        item {
                            AppCard(Modifier.fillMaxWidth()) {
                                Text(
                                    L("الديون والمخزون والنقد المتوقع",
                                        "Debt, stock & expected cash"),
                                    fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                listOf(
                                    tr("ديون العملاء") to receivables,
                                    tr("المخزون بسعر التكلفة") to inventory,
                                    tr("الصندوق والبنك") to cashBank,
                                    L("التزامات مستحقة (موردون ورواتب وضرائب)",
                                        "Payables due (suppliers, payroll, taxes)")
                                        to payables,
                                    L("نقد متوقع بعد 30 يوماً بنفس وتيرة آخر 30 يوماً",
                                        "Expected cash in 30 days at the last-30-days pace")
                                        to projectedCash,
                                    L("النقد المتوقع بعد سداد الالتزامات المستحقة",
                                        "Expected cash after paying payables due")
                                        to (projectedCash - payables)
                                ).forEach { (label, v) ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                        Text(label, Modifier.weight(1f))
                                        MoneyText(v, currency)
                                    }
                                }
                                Text(
                                    L("حركة نقد آخر 30 يوماً: داخل ",
                                        "Cash movement, last 30 days: in ") +
                                        money(inflow30) +
                                        L("، خارج ", ", out ") + money(outflow30) +
                                        L("، صافي ", ", net ") + money(netFlow30),
                                    style = MaterialTheme.typography.bodySmall)
                                if (topDebtor != null) Text(
                                    L("أكبر مدين: ", "Largest debtor: ") +
                                        topDebtorName + " — " + money(topDebtor.value) +
                                        L(" (من ${debtors.size} عميلاً مديناً)",
                                            " (of ${debtors.size} debtors)"),
                                    style = MaterialTheme.typography.bodySmall)
                                if (oldCreditSales > 0) Text(
                                    L("مبيعات آجلة أقدم من 30 يوماً قبل التحصيلات: ",
                                        "Credit sales older than 30 days, before collections: ") +
                                        money(oldCreditSales),
                                    style = MaterialTheme.typography.bodySmall)
                                if (stagnant.isNotEmpty()) Text(
                                    L("مخزون راكد لم يُبع منذ 60 يوماً: ${stagnant.size} صنفاً بقيمة ",
                                        "Stagnant stock unsold for 60 days: ${stagnant.size} items worth ") +
                                        money(stagnantValue) + " — " +
                                        stagnant.take(3).joinToString("، ") { it.name },
                                    style = MaterialTheme.typography.bodySmall)
                                if (lowStockCount > 0 || outStockCount > 0) Text(
                                    L("تنبيه مخزون: $outStockCount صنفاً نفد، و$lowStockCount صنفاً قارب النفاد.",
                                        "Stock alert: $outStockCount items out of stock, $lowStockCount running low."),
                                    style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        ledgerAccount = "1100"; onTabChange(2) }) {
                                        Text(L("أستاذ العملاء", "Receivables ledger")) }
                                    OutlinedButton(onClick = {
                                        ledgerAccount = "1200"; onTabChange(2) }) {
                                        Text(L("أستاذ المخزون", "Inventory ledger")) }
                                    OutlinedButton(onClick = {
                                        ledgerAccount = "1000"; onTabChange(2) }) {
                                        Text(L("أستاذ الصندوق", "Cash ledger")) }
                                }
                            }
                        }

                        item {
                            val recs = mutableListOf<AiRecommendation>()
                            if (cashBank < 0) recs += AiRecommendation(0,
                                L("الصندوق والبنك بالسالب (${money(cashBank)}): راجع المدفوعات والقيود اليدوية فوراً.",
                                    "Cash and bank are negative (${money(cashBank)}): review payments and manual entries now."),
                                L("أستاذ الصندوق", "Cash ledger")) {
                                ledgerAccount = "1000"; onTabChange(2) }
                            if (payables > cashBank && payables > 0) recs += AiRecommendation(0,
                                L("الالتزامات المستحقة (${money(payables)}) أكبر من النقد المتاح (${money(cashBank)}): رتّب السداد بالأولوية وسرّع التحصيل.",
                                    "Payables due (${money(payables)}) exceed available cash (${money(cashBank)}): prioritise payments and speed up collection."),
                                L("أستاذ الموردين", "Suppliers ledger")) {
                                ledgerAccount = "2000"; onTabChange(2) }
                            if (receivables > 0 && revenue > 0 &&
                                receivables > revenue / 2) recs += AiRecommendation(0,
                                L("ديون العملاء (${money(receivables)}) أكثر من نصف إيرادات آخر $aiDays يوماً (${money(revenue)})" +
                                    (if (topDebtor != null)
                                        "، وأكبرها $topDebtorName (${money(topDebtor.value)})" else "") +
                                    ": تابع التحصيل قبل البيع الآجل الجديد.",
                                    "Customer debt (${money(receivables)}) is over half of the last $aiDays days' revenue (${money(revenue)})" +
                                    (if (topDebtor != null)
                                        ", largest $topDebtorName (${money(topDebtor.value)})" else "") +
                                    ": chase collection before new credit sales."),
                                L("أستاذ العملاء", "Receivables ledger")) {
                                ledgerAccount = "1100"; onTabChange(2) }
                            if (net < 0) recs += AiRecommendation(0,
                                L("صافي ربح آخر $aiDays يوماً سالب (${money(net)}): راجع المصروفات (${money(costs)}) وتكلفة البضاعة (${money(cogs)}) والأسعار.",
                                    "Net profit for the last $aiDays days is negative (${money(net)}): review expenses (${money(costs)}), cost of goods (${money(cogs)}) and prices."),
                                tr("قائمة الدخل")) { onTabChange(4) }
                            if (revenueChange != null && revenueChange < -15)
                                recs += AiRecommendation(1,
                                    L("الإيرادات انخفضت ${pct(revenueChange)} عن الفترة السابقة: راجع الأصناف الأكثر مبيعاً والأسعار والعروض.",
                                        "Revenue fell ${pct(revenueChange)} vs the previous period: review best sellers, prices and offers."),
                                    tr("قائمة الدخل")) { onTabChange(4) }
                            if (prevCosts > 0 && costs > prevCosts * 6 / 5)
                                recs += AiRecommendation(1,
                                    L("المصروفات ارتفعت من ${money(prevCosts)} إلى ${money(costs)} عن الفترة السابقة: حدّد البند الأكبر وخفّضه.",
                                        "Expenses rose from ${money(prevCosts)} to ${money(costs)} vs the previous period: find the largest item and cut it."),
                                    tr("قائمة الدخل")) { onTabChange(4) }
                            if (revenue > 0 && margin in 0.0..10.0)
                                recs += AiRecommendation(1,
                                    L("هامش الربح منخفض (${String.format(Locale.US, "%.1f%%", margin)}): راجع التسعير والخصومات والمصروفات.",
                                        "Profit margin is low (${String.format(Locale.US, "%.1f%%", margin)}): review pricing, discounts and expenses."),
                                    tr("قائمة الدخل")) { onTabChange(4) }
                            if (stagnantValue > 0 && inventory > 0 &&
                                stagnantValue > inventory * 3 / 10)
                                recs += AiRecommendation(1,
                                    L("المخزون الراكد (${money(stagnantValue)}) أكثر من 30% من قيمة المخزون: اعرضه بتخفيض أو أوقف شراء مثله حتى يتحرك.",
                                        "Stagnant stock (${money(stagnantValue)}) is over 30% of inventory value: discount it or stop buying similar items until it moves."),
                                    tr("الميزانية")) { onTabChange(5) }
                            if (outStockCount > 0 || lowStockCount > 0)
                                recs += AiRecommendation(1,
                                    L("$outStockCount صنفاً نفد و$lowStockCount قارب النفاد: راجع طلب الشراء قبل فقدان مبيعات.",
                                        "$outStockCount items are out of stock and $lowStockCount are running low: review purchasing before losing sales."),
                                    L("أستاذ المخزون", "Inventory ledger")) {
                                    ledgerAccount = "1200"; onTabChange(2) }
                            if (projectedCash - payables < 0)
                                recs += AiRecommendation(0,
                                    L("النقد المتوقع بعد 30 يوماً وسداد الالتزامات سالب (${money(projectedCash - payables)}): عجّل التحصيل وأجّل المشتريات غير الضرورية.",
                                        "Expected cash in 30 days after payables is negative (${money(projectedCash - payables)}): accelerate collection and defer non-essential purchases."),
                                    L("أستاذ الصندوق", "Cash ledger")) {
                                    ledgerAccount = "1000"; onTabChange(2) }
                            if (recs.isEmpty()) recs += AiRecommendation(2,
                                L("المؤشرات متوازنة في آخر $aiDays يوماً (هامش ${String.format(Locale.US, "%.1f%%", margin)}): ضع موازنة شهرية للمصروفات لمتابعة الانحراف مبكراً.",
                                    "Indicators are balanced over the last $aiDays days (margin ${String.format(Locale.US, "%.1f%%", margin)}): set a monthly expense budget to catch drift early."),
                                tr("الموازنات ومراكز التكلفة")) { onModuleChange(3) }
                            AppCard(Modifier.fillMaxWidth()) {
                                Text(tr("تنبيهات وتوصيات") + " — " +
                                    L("مرتبة بالأولوية", "by priority"),
                                    fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                recs.sortedBy { it.priority }.take(6)
                                    .forEach { rec ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(when (rec.priority) {
                                                        0 -> MaterialTheme.colorScheme.errorContainer
                                                        1 -> MaterialTheme.colorScheme.tertiaryContainer
                                                        else -> MaterialTheme.colorScheme.secondaryContainer
                                                    })
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    when (rec.priority) {
                                                        0 -> L("عالية", "High")
                                                        1 -> L("متوسطة", "Medium")
                                                        else -> L("منخفضة", "Low")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold)
                                            }
                                            Spacer(Modifier.padding(horizontal = 4.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(rec.text,
                                                    style = MaterialTheme.typography.bodySmall)
                                                TextButton(onClick = rec.action) {
                                                    Text(rec.actionLabel) }
                                            }
                                        }
                                    }
                            }
                        }
                    }

                }
            }
        }
    }

    if (showModuleAdd) {
        var name by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var extra by remember { mutableStateOf("") }
        var paid by remember { mutableStateOf(true) }
        var payAccount by remember { mutableStateOf("1000") }
        var budgetAccount by remember { mutableStateOf("5100") }
        var error by remember { mutableStateOf("") }
        val titles = listOf("أصل ثابت", "راتب موظف", "ضريبة", "موازنة")
        AlertDialog(
            onDismissRequest = { showModuleAdd = false },
            title = { Text(tr(titles.getOrElse(module) { "إضافة" })) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(tr("الاسم")) }, singleLine = true)
                    OutlinedTextField(amount, { amount = it },
                        label = { Text(tr(if (module == 1) "الراتب الإجمالي" else "المبلغ")) }, singleLine = true)
                    OutlinedTextField(extra, { extra = it },
                        label = { Text(tr(when (module) {
                            0 -> "العمر بالشهور"; 1 -> "الاستقطاعات"
                            2 -> "الدولة والنسبة (مثال: السودان 15)"; else -> "مركز التكلفة" })) },
                        singleLine = true)
                    if (module == 0) AccountSelector(
                        payAccount, listOf("1000", "1010", "3000")) { payAccount = it }
                    if (module == 3) AccountSelector(
                        budgetAccount,
                        listOf("5100", "5200", "5300", "5400", "5500", "5000")
                    ) { budgetAccount = it }
                    if (module == 1 || module == 2) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = paid, onClick = { paid = true }, label = { Text(tr("مدفوع")) })
                        FilterChip(selected = !paid, onClick = { paid = false }, label = { Text(tr("مستحق")) })
                    }
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = MoneyMath.parse(amount, currency.digits)
                    if (name.isBlank() || minor == null || minor <= 0) {
                        error = tr("أدخل الاسم ومبلغاً صحيحاً أكبر من صفر")
                    } else {
                        val now = System.currentTimeMillis()
                        saveModules { root ->
                            when (module) {
                                0 -> root.put("assets", root.arr("assets").put(JSONObject()
                                    .put("id", "a$now").put("name", name).put("cost", minor)
                                    .put("life", extra.toIntOrNull()?.coerceIn(1, 600) ?: 60)
                                    .put("pay", payAccount).put("at", now)))
                                1 -> root.put("payroll", root.arr("payroll").put(JSONObject()
                                    .put("id", "p$now").put("name", name).put("gross", minor)
                                    .put("ded", MoneyMath.parse(extra, currency.digits) ?: 0L)
                                    .put("paid", paid).put("at", now)))
                                2 -> {
                                    val parts = extra.trim().split(" ")
                                    root.put("taxes", root.arr("taxes").put(JSONObject()
                                        .put("id", "t$now").put("name", name)
                                        .put("country", parts.dropLast(1).joinToString(" ").ifBlank { extra })
                                        .put("rate", parts.lastOrNull() ?: "")
                                        .put("amount", minor).put("paid", paid).put("at", now)))
                                }
                                else -> root.put("budgets", root.arr("budgets").put(JSONObject()
                                    .put("id", "b$now").put("name", name).put("amount", minor)
                                    .put("center", extra.ifBlank { tr("عام") }).put("account", budgetAccount).put("at", now)))
                            }
                        }
                        showModuleAdd = false
                    }
                }) { Text(tr("حفظ")) }
            },
            dismissButton = { OutlinedButton(onClick = { showModuleAdd = false }) { Text(tr("إلغاء")) } }
        )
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
                    AccountSelector(debit, ACCOUNTS.map { it.code }) { debit = it }
                    Text(tr("الحساب الدائن"), fontWeight = FontWeight.Bold)
                    AccountSelector(credit, ACCOUNTS.map { it.code }) { credit = it }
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
