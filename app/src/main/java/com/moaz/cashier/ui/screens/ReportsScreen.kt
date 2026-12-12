package com.moaz.cashier.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.theme.MzColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Reports — manager only (spec 4.6). Amounts in minor units. */
@Composable
fun ReportsScreen(viewModel: CashierViewModel) {
    val currentUser by viewModel.currentUser.collectAsState()
    if (currentUser?.isManager != true) {
        EmptyState(
            icon = Icons.Filled.Lock,
            message = "التقارير للمدير فقط"
        )
        return
    }

    val report by viewModel.report.collectAsState()
    val period by viewModel.reportPeriod.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val currencies by viewModel.currencies.collectAsState()
    var displayCode by remember { mutableStateOf<String?>(null) }
    val displayCurrency = currencies.firstOrNull { it.code == displayCode }
        ?: baseCurrency
    val dayFormat = SimpleDateFormat("dd/MM", Locale.getDefault())

    LaunchedEffect(period) {
        viewModel.loadReport(period)
    }

    fun convert(minor: Long): Long =
        MoneyMath.convert(minor, baseCurrency, displayCurrency)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = period == CashierViewModel.ReportPeriod.TODAY,
                    onClick = { viewModel.loadReport(CashierViewModel.ReportPeriod.TODAY) },
                    label = { Text("اليوم") }
                )
                FilterChip(
                    selected = period == CashierViewModel.ReportPeriod.MONTH,
                    onClick = { viewModel.loadReport(CashierViewModel.ReportPeriod.MONTH) },
                    label = { Text("الشهر") }
                )
                FilterChip(
                    selected = period == CashierViewModel.ReportPeriod.LAST_14_DAYS,
                    onClick = { viewModel.loadReport(CashierViewModel.ReportPeriod.LAST_14_DAYS) },
                    label = { Text("آخر 14 يوماً") }
                )
            }
        }
        if (currencies.size > 1) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("العرض بـ", modifier = Modifier.padding(top = 10.dp))
                    currencies.forEach { currency ->
                        FilterChip(
                            selected = displayCurrency.code == currency.code,
                            onClick = { displayCode = currency.code },
                            label = { Text(currency.code) }
                        )
                    }
                }
            }
        }

        report?.let { data ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(
                        label = "المبيعات",
                        minor = convert(data.salesTotalMinor),
                        currency = displayCurrency,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "الربح",
                        minor = convert(data.profitMinor),
                        currency = displayCurrency,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(
                        label = "المصروفات",
                        minor = convert(data.expensesTotalMinor),
                        currency = displayCurrency,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "الصافي",
                        minor = convert(data.salesTotalMinor - data.expensesTotalMinor),
                        currency = displayCurrency,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                StatCard(
                    label = "الديون المستحقة على العملاء",
                    minor = convert(data.outstandingDebtMinor),
                    currency = displayCurrency,
                    modifier = Modifier.fillMaxWidth(),
                    valueColor = if (data.outstandingDebtMinor > 0) {
                        MzColors.Danger
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("مبيعات آخر 14 يوماً", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SalesBarChart(
                            daily = data.dailyTotals,
                            modifier = Modifier.fillMaxWidth().height(160.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                dayFormat.format(Date(data.dailyTotals.first().first)),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                dayFormat.format(Date(data.dailyTotals.last().first)),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            item {
                Text("الأكثر مبيعاً", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            if (data.topSellers.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.BarChart,
                        message = "لا توجد مبيعات بعد في هذه الفترة"
                    )
                }
            } else {
                items(data.topSellers) { seller ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(seller.productName, fontWeight = FontWeight.Bold)
                            Row {
                                Text("× ${seller.totalQty}  •  ")
                                MoneyText(convert(seller.totalAmountMinor), displayCurrency)
                            }
                        }
                    }
                }
            }
        } ?: item {
            Text("جارٍ تحميل التقرير…")
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    minor: Long,
    currency: CurrencyInfo,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color =
        MaterialTheme.colorScheme.onSurface
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            MoneyText(minor, currency, color = valueColor)
        }
    }
}

@Composable
private fun SalesBarChart(
    daily: List<Pair<Long, Long>>,
    modifier: Modifier = Modifier
) {
    val barColor = MzColors.Accent
    val max = (daily.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    Canvas(modifier = modifier) {
        val barWidth = size.width / (daily.size * 1.6f)
        val gap = size.width / daily.size
        daily.forEachIndexed { index, (_, total) ->
            val barHeight = (total.toFloat() / max.toFloat() * size.height)
            val x = index * gap + (gap - barWidth) / 2f
            drawRect(
                color = barColor,
                topLeft = Offset(x, size.height - barHeight),
                size = Size(barWidth, barHeight)
            )
        }
    }
}
