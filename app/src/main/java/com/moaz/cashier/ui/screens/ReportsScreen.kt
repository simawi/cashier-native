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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.util.Money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportsScreen(viewModel: CashierViewModel) {
    val report by viewModel.report.collectAsState()
    val period by viewModel.reportPeriod.collectAsState()
    val currency by viewModel.currency.collectAsState()
    val dayFormat = SimpleDateFormat("dd/MM", Locale.getDefault())

    LaunchedEffect(period) {
        viewModel.loadReport(period)
    }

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

        report?.let { data ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(
                        label = "المبيعات",
                        value = Money.format(data.salesTotal, currency),
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "الربح",
                        value = Money.format(data.profit, currency),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(
                        label = "المصروفات",
                        value = Money.format(data.expensesTotal, currency),
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "الصافي",
                        value = Money.format(
                            data.salesTotal - data.expensesTotal,
                            currency
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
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
                item { Text("لا توجد مبيعات بعد") }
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
                            Text("× ${seller.totalQty}  •  ${Money.format(seller.totalAmount, currency)}")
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
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SalesBarChart(
    daily: List<Pair<Long, Double>>,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val max = (daily.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
    Canvas(modifier = modifier) {
        val barWidth = size.width / (daily.size * 1.6f)
        val gap = size.width / daily.size
        daily.forEachIndexed { index, (_, total) ->
            val barHeight = (total / max * size.height).toFloat()
            val x = index * gap + (gap - barWidth) / 2f
            drawRect(
                color = barColor,
                topLeft = Offset(x, size.height - barHeight),
                size = Size(barWidth, barHeight)
            )
        }
    }
}
