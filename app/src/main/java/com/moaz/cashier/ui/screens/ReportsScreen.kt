package com.moaz.cashier.ui.screens

import com.moaz.cashier.ui.AppLanguage
import com.moaz.cashier.ui.displayName
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.TopSeller
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.AdaptiveMaxWidth
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.rememberIsCompact
import com.moaz.cashier.ui.rememberIsExpanded
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.ExportChoiceHost
import com.moaz.cashier.ui.components.ExportRequest
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.InitialAvatar
import com.moaz.cashier.ui.components.LoadingSkeleton
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.SalesBarChart
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.SectionHeader
import com.moaz.cashier.ui.components.StatCard
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.components.readableSemanticColor
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.ui.theme.MzSpacing

/** Dark-safe semantic colors: the fixed logo palette is too dark on black. */
@Composable
private fun successColor(): Color =
    readableSemanticColor(MzColors.Success)

@Composable
private fun warningColor(): Color =
    readableSemanticColor(MzColors.Warning)

/** Reports — manager only, with KPI cards, chart and ranked top sellers. */
@Composable
fun ReportsScreen(viewModel: CashierViewModel, onOpenAccounting: () -> Unit = {}) {
    val currentUser by viewModel.currentUser.collectAsState()
    if (currentUser?.isManager != true) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            EmptyState(
                icon = Icons.Filled.Lock,
                title = tr("التقارير للمدير فقط"),
                message = tr("هذه الشاشة غير متاحة لحساب الموظف.")
            )
        }
        return
    }

    val report by viewModel.report.collectAsState()
    val period by viewModel.reportPeriod.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val currencies by viewModel.currencies.collectAsState()
    var displayCode by remember { mutableStateOf<String?>(null) }
    var exportRequest by remember { mutableStateOf<ExportRequest?>(null) }
    ExportChoiceHost(
        request = exportRequest,
        onDismiss = { exportRequest = null },
        onMessage = viewModel::showMessage
    )
    val displayCurrency = currencies.firstOrNull { it.code == displayCode }
        ?: baseCurrency

    LaunchedEffect(period) {
        viewModel.loadReport(period)
    }

    fun convert(minor: Long): Long =
        MoneyMath.convert(minor, baseCurrency, displayCurrency)

    val periodLabel = when (period) {
        CashierViewModel.ReportPeriod.TODAY -> tr("اليوم")
        CashierViewModel.ReportPeriod.MONTH -> tr("هذا الشهر")
        CashierViewModel.ReportPeriod.LAST_14_DAYS -> tr("آخر 14 يوماً")
    }

    // Adaptive layout (v1.7.0): Compact keeps the current layout; Medium
    // widens the KPI grid; Expanded also puts the chart and top sellers
    // side by side. Content is centered at a max width.
    val isCompactWidth = rememberIsCompact()
    val isExpandedWidth = rememberIsExpanded()
    val kpiColumns = if (isCompactWidth) 2 else 3
    val employeeColumns = if (isCompactWidth) 1 else 2

    AdaptiveMaxWidth(maxWidth = 1100.dp) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenHeader(
                title = tr("التقارير"),
                subtitle = tr("أداء المحل المالي والمبيعات"),
                trailing = {
                    StatusPill(
                        text = periodLabel,
                        color = MaterialTheme.colorScheme.secondary,
                        icon = Icons.Filled.BarChart
                    )
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenAccounting, modifier = Modifier.fillMaxWidth()) {
                Text(tr("المحاسبة — شجرة الحسابات والقيود والميزان"))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(MzRadius.lg),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PeriodOption(
                        label = tr("اليوم"),
                        icon = Icons.Filled.Today,
                        selected = period == CashierViewModel.ReportPeriod.TODAY,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.loadReport(
                                CashierViewModel.ReportPeriod.TODAY
                            )
                        }
                    )
                    PeriodOption(
                        label = tr("الشهر"),
                        icon = Icons.Filled.CalendarMonth,
                        selected = period == CashierViewModel.ReportPeriod.MONTH,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.loadReport(
                                CashierViewModel.ReportPeriod.MONTH
                            )
                        }
                    )
                    PeriodOption(
                        label = tr("14 يوماً"),
                        icon = Icons.Filled.DateRange,
                        selected =
                            period == CashierViewModel.ReportPeriod.LAST_14_DAYS,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.loadReport(
                                CashierViewModel.ReportPeriod.LAST_14_DAYS
                            )
                        }
                    )
                }
            }
            if (currencies.size > 1) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    tr("عرض المبالغ بعملة"),
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(currencies, key = { it.code }) { currency ->
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = displayCurrency.code == currency.code,
                            onClick = { displayCode = currency.code },
                            label = {
                                Text(
                                    "${currency.displayName()} (${currency.code})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor =
                                    MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor =
                                    MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = displayCurrency.code == currency.code,
                                borderColor =
                                    MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MzColors.Accent
                            )
                        )
                    }
                }
            }
        }

        val data = report
        if (data == null) {
            item {
                Text(
                    tr("جارٍ تحميل التقارير…"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(kpiColumns) {
                        LoadingSkeleton(
                            modifier = Modifier.weight(1f),
                            height = 136.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LoadingSkeleton(height = 220.dp)
            }
        } else {
            item {
                // Same six KPI cards/values; 2 across on Compact,
                // 3 across on Medium/Expanded.
                val kpiCards: List<@Composable (Modifier) -> Unit> = listOf(
                    { modifier ->
                        StatCard(
                            label = tr("إجمالي المبيعات"),
                            minor = convert(data.salesTotalMinor),
                            currency = displayCurrency,
                            icon = Icons.Filled.ShoppingCart,
                            color = MaterialTheme.colorScheme.secondary,
                            subtitle = periodLabel,
                            modifier = modifier
                        )
                    },
                    { modifier ->
                        StatCard(
                            label = tr("الربح"),
                            minor = convert(data.profitMinor),
                            currency = displayCurrency,
                            icon = Icons.Filled.TrendingUp,
                            color = if (data.profitMinor < 0)
                                readableSemanticColor(MzColors.Danger)
                            else successColor(),
                            valueColor = if (data.profitMinor < 0)
                                readableSemanticColor(MzColors.Danger)
                            else successColor(),
                            subtitle = tr("بعد تكلفة المنتجات"),
                            modifier = modifier
                        )
                    },
                    { modifier ->
                        StatCard(
                            label = tr("المصروفات"),
                            minor = convert(data.expensesTotalMinor),
                            currency = displayCurrency,
                            icon = Icons.Filled.ReceiptLong,
                            color = readableSemanticColor(MzColors.Warning),
                            subtitle = periodLabel,
                            modifier = modifier
                        )
                    },
                    { modifier ->
                        // Real net profit: profitMinor is already sales
                        // minus COGS minus returned profit, so only
                        // expenses remain to deduct. (Previously this
                        // was sales - expenses, ignoring COGS/returns.)
                        StatCard(
                            label = tr("صافي ربح الفترة"),
                            minor = convert(
                                data.profitMinor - data.expensesTotalMinor
                            ),
                            currency = displayCurrency,
                            icon = Icons.Filled.AccountBalanceWallet,
                            color = if (data.profitMinor - data.expensesTotalMinor < 0)
                                readableSemanticColor(MzColors.Danger)
                            else MaterialTheme.colorScheme.primary,
                            valueColor = if (data.profitMinor - data.expensesTotalMinor < 0)
                                readableSemanticColor(MzColors.Danger)
                            else Color.Unspecified,
                            // State the boundary: operating expenses
                            // only — accounting payroll/taxes/
                            // depreciation live in Accounting, not here.
                            subtitle = if (AppLanguage.isArabic)
                                "بعد المصروفات التشغيلية فقط؛ بلا رواتب/ضرائب/إهلاك المحاسبة"
                            else "After operating expenses only; excl. accounting payroll/tax/depreciation",
                            modifier = modifier
                        )
                    },
                    { modifier ->
                        StatCard(
                            label = tr("إجمالي المرتجعات"),
                            minor = convert(data.returnsTotalMinor),
                            currency = displayCurrency,
                            icon = Icons.Filled.Undo,
                            color = warningColor(),
                            subtitle = periodLabel,
                            modifier = modifier
                        )
                    },
                    { modifier ->
                        StatCard(
                            label = tr("صافي المبيعات"),
                            minor = convert(
                                data.salesTotalMinor - data.returnsTotalMinor
                            ),
                            currency = displayCurrency,
                            icon = Icons.Filled.TrendingUp,
                            color = MaterialTheme.colorScheme.secondary,
                            subtitle = tr("بعد خصم المرتجعات"),
                            modifier = modifier
                        )
                    }
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    kpiCards.chunked(kpiColumns).forEach { rowCards ->
                        Row(
                            modifier = Modifier
                                .height(IntrinsicSize.Max),
                            horizontalArrangement =
                                Arrangement.spacedBy(10.dp)
                        ) {
                            rowCards.forEach { card ->
                                card(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                            repeat(kpiColumns - rowCards.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (data.outstandingDebtMinor > 0) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.58f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            icon = Icons.Filled.People,
                            color = if (data.outstandingDebtMinor > 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                successColor()
                            },
                            size = 40.dp,
                            iconSize = 20.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("الديون المستحقة على العملاء"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                tr("إجمالي الأرصدة غير المسددة حتى الآن"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MoneyText(
                        convert(data.outstandingDebtMinor),
                        displayCurrency,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (data.outstandingDebtMinor > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            successColor()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )
                    }
                }
            }

            item {
                val bestDay = data.dailyTotals.maxByOrNull { it.second }
                val bestDayMinor = bestDay
                    ?.takeIf { it.second > 0 }
                    ?.let { convert(it.second) }
                if (isExpandedWidth) {
                    // Expanded: chart and top sellers side by side; the
                    // top-sellers section below is then skipped.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1.2f)) {
                            ReportsChartCard(
                                dailyTotals = data.dailyTotals.map { it.first to convert(it.second) },
                                currency = displayCurrency,
                                bestDayMinor = bestDayMinor
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            TopSellersColumn(
                                topSellers = data.topSellers,
                                periodLabel = periodLabel,
                                amountFor = { seller ->
                                    convert(seller.totalAmountMinor)
                                },
                                currency = displayCurrency
                            )
                        }
                    }
                } else {
                    ReportsChartCard(
                        dailyTotals = data.dailyTotals.map { it.first to convert(it.second) },
                        currency = displayCurrency,
                        bestDayMinor = bestDayMinor
                    )
                }
            }


            item {
                SectionHeader(
                    title = tr("تقارير الموظفين"),
                    subtitle = trf("مبيعات وربح كل موظف في %s", periodLabel)
                )
            }
            if (data.employeeStats.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.People,
                            title = tr("لا توجد مبيعات موظفين بعد"),
                            message = tr("ستظهر مبيعات كل موظف هنا بعد تسجيل عمليات بيع في الفترة.")
                        )
                    }
                }
            } else {
                itemsIndexed(
                    data.employeeStats.chunked(employeeColumns),
                    key = { index, row ->
                        "${row.first().soldByName}-$index"
                    }
                ) { _, row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        row.forEach { entry ->
                            Box(modifier = Modifier.weight(1f)) {
                                AppCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        InitialAvatar(entry.soldByName.ifBlank { "؟" }, size = 42.dp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                entry.soldByName.ifBlank { tr("بدون اسم") },
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                trf("%s فاتورة", cashierGrouped(entry.salesCount)),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    tr("الربح") + ": ",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                MoneyText(
                                                    convert(entry.profitMinor),
                                                    displayCurrency,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = if (entry.profitMinor < 0)
                                                        readableSemanticColor(MzColors.Danger)
                                                    else successColor(),
                                                    maxLines = 2,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                )
                                            }
                                        }
                                        Column(
                                            horizontalAlignment =
                                                Alignment.End,
                                            modifier = Modifier
                                                .widthIn(max = 150.dp)
                                        ) {
                                            Text(
                                                tr("إجمالي المبيعات"),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            MoneyText(
                                                convert(entry.totalMinor),
                                                displayCurrency,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 2,
                                                textAlign = TextAlign.End
                                            )
                                        }
                                    }

                                }
                            }
                        }
                        repeat(employeeColumns - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                // Long Arabic labels ellipsize side by side on phones;
                // stack them on Compact, keep the row on wider windows.
                val exportButtons: @Composable (Modifier) -> Unit = { buttonModifier ->
                    OutlinedButton(
                        onClick = {
                            exportRequest = ExportRequest(
                                title = tr("تصدير تقرير الموظفين"),
                                fileName = "cashier-employees.csv",
                                mimeType = "text/csv"
                            ) { viewModel.buildEmployeeStatsCsv() }
                        },
                        modifier = buttonModifier.heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            tr("تصدير تقرير الموظفين"),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            exportRequest = ExportRequest(
                                title = tr("تصدير كل المبيعات Excel/CSV"),
                                fileName = "cashier-sales.csv",
                                mimeType = "text/csv"
                            ) { viewModel.buildSalesCsv() }
                        },
                        modifier = buttonModifier.heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            tr("تصدير كل المبيعات Excel/CSV"),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                if (isCompactWidth) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        exportButtons(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        exportButtons(Modifier.weight(1f))
                    }
                }
            }

            if (!isExpandedWidth) {
                item {
                    TopSellersHeader(periodLabel = periodLabel)
                }
                if (data.topSellers.isEmpty()) {
                    item {
                        EmptyTopSellersCard()
                    }
                } else {
                    itemsIndexed(
                        data.topSellers,
                        key = { index, seller -> "${seller.productName}-$index" }
                    ) { index, seller ->
                        TopSellerCard(
                            rank = index + 1,
                            seller = seller,
                            amountMinor = convert(seller.totalAmountMinor),
                            currency = displayCurrency
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ReportsChartCard(
    dailyTotals: List<Pair<Long, Long>>,
    currency: CurrencyInfo,
    bestDayMinor: Long?
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            SectionHeader(
                title = tr("مبيعات آخر 14 يوماً"),
                subtitle = tr("اليوم مميّز باللون السماوي")
            )
            Spacer(modifier = Modifier.height(MzSpacing.md))
            Surface(
                shape = RoundedCornerShape(MzRadius.lg),
                color = MaterialTheme.colorScheme.surfaceVariant
                    .copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                SalesBarChart(
                    daily = dailyTotals,
                    currency = currency,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(MzSpacing.md)
                )
            }
            if (bestDayMinor != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(MzRadius.sm),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor =
                        MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = warningColor()
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            tr("أعلى مبيعات يومية في الفترة") + " — " + tr("آخر 14 يوماً"),
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold
                        )
                        MoneyText(
                            bestDayMinor,
                            currency,
                            maxLines = 2,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .widthIn(max = 170.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopSellersHeader(periodLabel: String) {
    SectionHeader(
        title = tr("الأكثر مبيعاً"),
        subtitle = trf("مرتبة حسب الكمية المباعة في %s", periodLabel)
    )
}

@Composable
private fun EmptyTopSellersCard() {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        EmptyState(
            icon = Icons.Filled.BarChart,
            title = tr("لا توجد مبيعات بعد"),
            message = tr("ستظهر المنتجات الأكثر مبيعاً هنا بعد تسجيل عمليات بيع.")
        )
    }
}

/** Top sellers as a plain column, for the Expanded side-by-side row. */
@Composable
private fun TopSellersColumn(
    topSellers: List<TopSeller>,
    periodLabel: String,
    amountFor: (TopSeller) -> Long,
    currency: CurrencyInfo
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TopSellersHeader(periodLabel = periodLabel)
        if (topSellers.isEmpty()) {
            EmptyTopSellersCard()
        } else {
            topSellers.forEachIndexed { index, seller ->
                TopSellerCard(
                    rank = index + 1,
                    seller = seller,
                    amountMinor = amountFor(seller),
                    currency = currency
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodOption(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(MzRadius.sm),
        color = if (selected) {
            MzColors.Primary
        } else {
            Color.Transparent
        },
        contentColor = if (selected) {
            Color.White
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TopSellerCard(
    rank: Int,
    seller: TopSeller,
    amountMinor: Long,
    currency: CurrencyInfo
) {
    val rankColor = when (rank) {
        1 -> readableSemanticColor(MzColors.Warning)
        2 -> MaterialTheme.colorScheme.onSurfaceVariant
        3 -> readableSemanticColor(MzColors.Danger)
        else -> MaterialTheme.colorScheme.secondary
    }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                InitialAvatar(seller.productName, size = 42.dp)
                Surface(
                    shape = CircleShape,
                    color = rankColor,
                    // Surface-colored digit stays readable on the
                    // lightened dark-theme rank colors too.
                    contentColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .heightIn(min = 23.dp)
                        .widthIn(min = 23.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            rank.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    seller.productName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    trf("الكمية المباعة: %s", cashierGrouped(seller.totalQty)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.widthIn(max = 150.dp)
            ) {
                Text(
                    tr("إجمالي البيع"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    amountMinor,
                    currency,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}
