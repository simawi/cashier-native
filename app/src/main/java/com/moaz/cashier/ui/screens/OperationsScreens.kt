package com.moaz.cashier.ui.screens

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SouthWest
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.CashierRepository
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.data.SaleReturn
import com.moaz.cashier.data.Shift
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.AppLanguage
import com.moaz.cashier.ui.AdaptiveMaxWidth
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.rememberIsCompact
import com.moaz.cashier.ui.rememberIsExpanded
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.AppTextField
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.InitialAvatar
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.QuantityStepper
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.SearchField
import com.moaz.cashier.ui.components.SecondaryButton
import com.moaz.cashier.ui.components.SectionHeader
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.util.InvoicePrinter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/*
 * Operations screens (v1.6.0): sales history with invoice detail, returns /
 * exchange, and cashier shifts with drawer reconciliation (Z-report).
 * Arabic-first; every user-visible string goes through tr()/trf().
 */

// ---------------------------------------------------------------------------
// Shared helpers
// ---------------------------------------------------------------------------

private fun paymentLabel(method: String): String = when (method) {
    "transfer" -> tr("تحويل")
    "credit" -> tr("دين")
    "split" -> tr("مقسّم")
    else -> tr("نقداً")
}

private fun paymentIcon(method: String): ImageVector = when (method) {
    "transfer" -> Icons.Filled.SwapHoriz
    "credit" -> Icons.Filled.CreditCard
    "split" -> Icons.Filled.AccountBalanceWallet
    else -> Icons.Filled.Payments
}

private fun paymentColor(method: String): Color = when (method) {
    "transfer" -> Color(0xFF2563EB)
    "credit" -> MzColors.Warning
    "split" -> Color(0xFF7C3AED)
    else -> MzColors.Success
}

private fun formatDateTime(millis: Long): String {
    val pattern = if (AppLanguage.isArabic) "d MMM yyyy، h:mm a" else "d MMM yyyy, h:mm a"
    val locale = if (AppLanguage.isArabic) Locale("ar") else Locale.ENGLISH
    return SimpleDateFormat(pattern, locale).format(Date(millis))
}

@Composable
private fun BackHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = tr("رجوع")
            )
        }
        Spacer(Modifier.width(4.dp))
        ScreenHeader(
            title = title,
            subtitle = subtitle,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MoneyRow(
    label: String,
    minor: Long,
    currency: CurrencyInfo,
    bold: Boolean = false,
    color: Color = Color.Unspecified
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = if (bold) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.weight(1f)
        )
        MoneyText(
            minor = minor,
            currency = currency,
            style = if (bold) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.bodyLarge
            },
            color = color
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ---------------------------------------------------------------------------
// 1) Sales history
// ---------------------------------------------------------------------------

/** All past invoices; tap one for detail, print, return/exchange, or void. */
@Composable
fun SalesHistoryScreen(viewModel: CashierViewModel, onBack: () -> Unit) {
    val sales by viewModel.sales.collectAsState()
    val customers by viewModel.customers.collectAsState()
    val currency by viewModel.baseCurrency.collectAsState()
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Sale?>(null) }

    val customerNames = remember(customers) { customers.associate { it.id to it.name } }
    val filtered = remember(sales, query, customerNames) {
        val q = query.trim()
        if (q.isEmpty()) {
            sales
        } else {
            sales.filter { sale ->
                sale.id.toString().contains(q) ||
                    sale.soldByName.contains(q, ignoreCase = true) ||
                    (sale.customerId?.let { customerNames[it] } ?: "")
                        .contains(q, ignoreCase = true)
            }
        }
    }

    // Adaptive layout (v1.7.0): Compact single column; Medium 2 and
    // Expanded 3 invoice cards per row inside a centered max width.
    val isCompactWidth = rememberIsCompact()
    val isExpandedWidth = rememberIsExpanded()
    val listColumns = when {
        isExpandedWidth -> 3
        isCompactWidth -> 1
        else -> 2
    }

    AdaptiveMaxWidth(maxWidth = 1100.dp) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        BackHeader(
            title = tr("سجل المبيعات"),
            subtitle = trf("%s فاتورة", sales.size),
            onBack = onBack
        )
        Spacer(Modifier.height(12.dp))
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = tr("ابحث برقم الفاتورة أو العميل أو الكاشير")
        )
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.ReceiptLong,
                title = if (sales.isEmpty()) {
                    tr("لا توجد فواتير بعد")
                } else {
                    tr("لا نتائج مطابقة")
                },
                message = if (sales.isEmpty()) {
                    tr("ستظهر هنا كل فواتير البيع بعد إتمام أول عملية بيع.")
                } else {
                    tr("جرّب كلمة بحث مختلفة.")
                }
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    filtered.chunked(listColumns),
                    key = { row -> row.first().id }
                ) { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        row.forEach { entry ->
                            Box(modifier = Modifier.weight(1f)) {
                                SaleCard(
                                    sale = entry,
                                    customerName = entry.customerId?.let {
                                        customerNames[it]
                                    },
                                    currency = currency,
                                    onClick = { selected = entry }
                                )
                            }
                        }
                        repeat(listColumns - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
    }

    selected?.let { sale ->
        SaleDetailSheet(
            viewModel = viewModel,
            sale = sale,
            customerName = sale.customerId?.let { customerNames[it] },
            onDismiss = { selected = null },
            onExchange = {
                selected = null
                onBack()
            }
        )
    }
}

@Composable
private fun SaleCard(
    sale: Sale,
    customerName: String?,
    currency: CurrencyInfo,
    onClick: () -> Unit
) {
    AppCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = if (sale.voided) {
                    Icons.Filled.Block
                } else {
                    paymentIcon(sale.paymentMethod)
                },
                color = if (sale.voided) MzColors.Danger else paymentColor(sale.paymentMethod)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = trf("فاتورة رقم %s", sale.id),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (sale.voided) {
                        Spacer(Modifier.width(8.dp))
                        StatusPill(text = tr("ملغاة"), color = MzColors.Danger)
                    }
                }
                Text(
                    text = formatDateTime(sale.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val meta = listOfNotNull(
                    customerName?.takeIf { it.isNotBlank() },
                    sale.soldByName.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                MoneyText(
                    minor = sale.totalMinor,
                    currency = currency,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (sale.voided) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        Color.Unspecified
                    }
                )
                Spacer(Modifier.height(4.dp))
                StatusPill(
                    text = paymentLabel(sale.paymentMethod),
                    color = paymentColor(sale.paymentMethod)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaleDetailSheet(
    viewModel: CashierViewModel,
    sale: Sale,
    customerName: String?,
    onDismiss: () -> Unit,
    onExchange: () -> Unit
) {
    val context = LocalContext.current
    val currency by viewModel.baseCurrency.collectAsState()
    val allReturns by viewModel.returns.collectAsState()
    val saleReturns = remember(allReturns, sale.id) {
        allReturns.filter { it.saleId == sale.id }
    }
    var items by remember(sale.id) { mutableStateOf<List<SaleItem>?>(null) }
    var showReturn by remember(sale.id) { mutableStateOf(false) }
    var confirmVoid by remember(sale.id) { mutableStateOf(false) }

    LaunchedEffect(sale.id) {
        items = viewModel.saleWithItems(sale.id).second
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            if (showReturn) {
                ReturnForm(
                    viewModel = viewModel,
                    sale = sale,
                    items = items.orEmpty(),
                    currency = currency,
                    onCancel = { showReturn = false },
                    onDone = { showReturn = false },
                    onExchange = onExchange
                )
                return@Column
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Filled.ReceiptLong,
                    color = MzColors.Accent,
                    size = 48.dp,
                    iconSize = 26.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trf("فاتورة رقم %s", sale.id),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatDateTime(sale.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (sale.voided) {
                    StatusPill(text = tr("ملغاة"), color = MzColors.Danger)
                } else {
                    StatusPill(
                        text = paymentLabel(sale.paymentMethod),
                        color = paymentColor(sale.paymentMethod)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            if (!customerName.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InitialAvatar(name = customerName, size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = tr("العميل"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = customerName,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (sale.soldByName.isNotBlank()) {
                InfoRow(label = tr("الكاشير"), value = sale.soldByName)
            }

            Spacer(Modifier.height(10.dp))
            SectionHeader(title = tr("الأصناف"))
            Spacer(Modifier.height(6.dp))
            val loadedItems = items
            if (loadedItems == null) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (loadedItems.isEmpty()) {
                Text(
                    text = tr("لا توجد أصناف مسجلة في هذه الفاتورة."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                loadedItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.productName,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = trf(
                                    "%s × %s",
                                    MoneyMath.format(item.priceMinor, currency),
                                    item.quantity
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MoneyText(
                            minor = item.priceMinor * item.quantity,
                            currency = currency,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            MoneyRow(tr("المجموع الفرعي"), sale.subtotalMinor, currency)
            if (sale.discountMinor > 0) {
                MoneyRow(
                    label = tr("الخصم"),
                    minor = -sale.discountMinor,
                    currency = currency,
                    color = MzColors.Success
                )
            }
            MoneyRow(tr("الإجمالي"), sale.totalMinor, currency, bold = true)
            if (sale.paymentMethod == "split" ||
                sale.cashPaidMinor > 0 || sale.transferPaidMinor > 0
            ) {
                if (sale.cashPaidMinor > 0) {
                    MoneyRow(tr("مدفوع نقداً"), sale.cashPaidMinor, currency)
                }
                if (sale.transferPaidMinor > 0) {
                    MoneyRow(tr("مدفوع تحويل"), sale.transferPaidMinor, currency)
                }
            } else if (sale.paidMinor > 0 && sale.paymentMethod != "credit") {
                MoneyRow(tr("المدفوع"), sale.paidMinor, currency)
            }
            if (sale.creditMinor > 0) {
                MoneyRow(
                    label = tr("المتبقي ديناً على العميل"),
                    minor = sale.creditMinor,
                    currency = currency,
                    color = MzColors.Warning
                )
            }

            if (saleReturns.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SectionHeader(title = tr("مرتجعات هذه الفاتورة"))
                Spacer(Modifier.height(6.dp))
                saleReturns.forEach { ret ->
                    ReturnRow(ret = ret, currency = currency)
                }
            }

            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = tr("طباعة الفاتورة"),
                icon = Icons.Filled.Print,
                onClick = { viewModel.printInvoiceSmart(context, sale.id) },
                modifier = Modifier.fillMaxWidth()
            )
            if (!sale.voided) {
                Spacer(Modifier.height(10.dp))
                SecondaryButton(
                    text = tr("مرتجع / استبدال"),
                    icon = Icons.Filled.AssignmentReturn,
                    onClick = { showReturn = true },
                    enabled = !items.isNullOrEmpty(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (viewModel.isManager()) {
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(
                        text = tr("إلغاء الفاتورة"),
                        icon = Icons.Filled.Block,
                        contentColor = MzColors.Danger,
                        onClick = { confirmVoid = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (confirmVoid) {
        AlertDialog(
            onDismissRequest = { confirmVoid = false },
            icon = { Icon(Icons.Filled.Block, contentDescription = null) },
            title = { Text(tr("إلغاء الفاتورة؟")) },
            text = {
                Text(
                    trf(
                        "سيتم إلغاء فاتورة رقم %s وإرجاع أصنافها إلى المخزون. لا يمكن التراجع عن هذا الإجراء.",
                        sale.id
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmVoid = false
                        viewModel.voidSale(sale)
                        onDismiss()
                    }
                ) {
                    Text(tr("نعم، إلغاء الفاتورة"), color = MzColors.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmVoid = false }) {
                    Text(tr("تراجع"))
                }
            }
        )
    }
}

@Composable
private fun ReturnRow(ret: SaleReturn, currency: CurrencyInfo) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            icon = Icons.Filled.AssignmentReturn,
            color = MzColors.Warning,
            size = 36.dp,
            iconSize = 19.dp
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = trf("مرتجع رقم %s", ret.id),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = listOf(
                    formatDateTime(ret.createdAt),
                    if (ret.refundMethod == "debt") {
                        tr("خصم من دين العميل")
                    } else {
                        tr("نقداً")
                    },
                    ret.reason.takeIf { it.isNotBlank() }
                ).filterNotNull().joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        MoneyText(
            minor = -ret.totalMinor,
            currency = currency,
            style = MaterialTheme.typography.bodyLarge,
            color = MzColors.Warning
        )
    }
}

/** Return / exchange form for one invoice, shown inside the detail sheet. */
@Composable
private fun ReturnForm(
    viewModel: CashierViewModel,
    sale: Sale,
    items: List<SaleItem>,
    currency: CurrencyInfo,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    onExchange: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val returnable = remember(sale.id) { mutableStateMapOf<Long, Int>() }
    val quantities = remember(sale.id) { mutableStateMapOf<Long, Int>() }
    val restock = remember(sale.id) { mutableStateMapOf<Long, Boolean>() }
    var refundMethod by remember(sale.id) { mutableStateOf("cash") }
    var reason by remember(sale.id) { mutableStateOf("") }
    var saving by remember(sale.id) { mutableStateOf(false) }
    var doneReturnId by remember(sale.id) { mutableStateOf<Long?>(null) }

    LaunchedEffect(sale.id, items) {
        items.forEach { item ->
            returnable[item.id] = viewModel.returnableQty(item)
        }
    }

    val totalMinor = items.sumOf { item ->
        item.priceMinor * (quantities[item.id] ?: 0)
    }.coerceAtMost(sale.totalMinor)
    val anySelected = quantities.values.any { it > 0 }

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(
            icon = Icons.Filled.AssignmentReturn,
            color = MzColors.Warning,
            size = 48.dp,
            iconSize = 26.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tr("مرتجع / استبدال"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = trf("من فاتورة رقم %s", sale.id),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        text = tr("اختر الكمية المرجعة من كل صنف، وحدد هل ترجع البضاعة إلى المخزون أم أنها تالفة."),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(14.dp))

    items.forEach { item ->
        val maxQty = returnable[item.id] ?: 0
        val qty = quantities[item.id] ?: 0
        val backToStock = restock[item.id] ?: true
        AppCard(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.productName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = trf(
                            "%s — المباع %s، القابل للإرجاع %s",
                            MoneyMath.format(item.priceMinor, currency),
                            item.quantity,
                            maxQty
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                QuantityStepper(
                    quantity = qty,
                    onDecrease = {
                        quantities[item.id] = (qty - 1).coerceAtLeast(0)
                    },
                    onIncrease = {
                        quantities[item.id] = (qty + 1).coerceAtMost(maxQty)
                    },
                    increaseEnabled = qty < maxQty
                )
            }
            if (qty > 0) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = backToStock,
                        onClick = { restock[item.id] = true },
                        label = { Text(tr("يرجع للمخزون")) }
                    )
                    FilterChip(
                        selected = !backToStock,
                        onClick = { restock[item.id] = false },
                        label = { Text(tr("تالف")) }
                    )
                    Spacer(Modifier.weight(1f))
                    MoneyText(
                        minor = item.priceMinor * qty,
                        currency = currency,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }

    Spacer(Modifier.height(4.dp))
    SectionHeader(title = tr("طريقة رد المبلغ"))
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = refundMethod == "cash",
            onClick = { refundMethod = "cash" },
            label = { Text(tr("نقداً")) }
        )
        if (sale.customerId != null) {
            FilterChip(
                selected = refundMethod == "debt",
                onClick = { refundMethod = "debt" },
                label = { Text(tr("خصم من دين العميل")) }
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    AppTextField(
        value = reason,
        onValueChange = { reason = it },
        label = tr("سبب الإرجاع (اختياري)"),
        placeholder = tr("مثال: مقاس غير مناسب"),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(14.dp))
    HorizontalDivider()
    Spacer(Modifier.height(8.dp))
    MoneyRow(
        label = tr("إجمالي المرتجع"),
        minor = totalMinor,
        currency = currency,
        bold = true,
        color = MzColors.Warning
    )
    Spacer(Modifier.height(14.dp))
    PrimaryButton(
        text = tr("تأكيد المرتجع"),
        icon = Icons.Filled.AssignmentReturn,
        enabled = anySelected && !saving,
        loading = saving,
        onClick = {
            saving = true
            val lines = items.mapNotNull { item ->
                val qty = quantities[item.id] ?: 0
                if (qty > 0) {
                    Triple(item, qty, restock[item.id] ?: true)
                } else {
                    null
                }
            }
            viewModel.createReturn(sale, lines, refundMethod, reason) { returnId ->
                saving = false
                if (returnId > 0) {
                    doneReturnId = returnId
                }
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(10.dp))
    SecondaryButton(
        text = tr("رجوع لتفاصيل الفاتورة"),
        onClick = onCancel,
        enabled = !saving,
        modifier = Modifier.fillMaxWidth()
    )

    doneReturnId?.let { returnId ->
        AlertDialog(
            onDismissRequest = {
                doneReturnId = null
                onDone()
            },
            icon = { Icon(Icons.Filled.AssignmentReturn, contentDescription = null) },
            title = { Text(tr("تم تسجيل المرتجع")) },
            text = {
                Text(
                    tr("يمكنك طباعة إيصال المرتجع، أو بدء عملية بيع جديدة لاستبدال البضاعة.")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            viewModel.returnReceiptRows(returnId)?.let { (title, rows) ->
                                if (viewModel.hasThermalPrinter()) {
                                    viewModel.printReceiptThermal(context, title, rows)
                                } else {
                                    InvoicePrinter.printReceipt(
                                        context,
                                        viewModel.shopName.value,
                                        viewModel.shopPhone.value,
                                        viewModel.shopLogoPath.value,
                                        title,
                                        rows
                                    )
                                }
                            }
                        }
                        doneReturnId = null
                        onDone()
                    }
                ) {
                    Text(tr("طباعة إيصال المرتجع"))
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            doneReturnId = null
                            onExchange()
                        }
                    ) {
                        Text(tr("بيع جديد (استبدال)"))
                    }
                    TextButton(
                        onClick = {
                            doneReturnId = null
                            onDone()
                        }
                    ) {
                        Text(tr("إغلاق"))
                    }
                }
            }
        )
    }
}

// ---------------------------------------------------------------------------
// 2) Cashier shift
// ---------------------------------------------------------------------------

/**
 * Shift open/close with drawer reconciliation: live summary, cash in/out
 * movements, counted-cash close with a printable Z-report, and recent shifts.
 */
@Composable
fun ShiftScreen(viewModel: CashierViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currency by viewModel.baseCurrency.collectAsState()
    val openShift by viewModel.openShift.collectAsState()
    val recentShifts by viewModel.recentShifts.collectAsState()
    val sales by viewModel.sales.collectAsState()
    val returns by viewModel.returns.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    val movementsFlow = remember(openShift?.id) {
        openShift?.let { viewModel.cashMovements(it.id) } ?: flowOf(emptyList())
    }
    val movements by movementsFlow.collectAsState(initial = emptyList())

    var summary by remember { mutableStateOf<CashierRepository.ShiftSummary?>(null) }
    var zReport by remember {
        mutableStateOf<Pair<String, List<Pair<String, String?>>>?>(null)
    }

    // Refresh the live summary whenever anything in the drawer changes.
    LaunchedEffect(openShift?.id, sales.size, returns.size, movements.size) {
        val shift = openShift
        summary = if (shift == null) null else viewModel.shiftSummary(shift)
    }

    fun showZReport(forSummary: CashierRepository.ShiftSummary) {
        zReport = viewModel.zReportRows(forSummary)
    }

    // Adaptive layout (v1.7.0): centered max width on larger screens;
    // movement / recent-shift cards flow 2 per row on Medium/Expanded.
    val isCompactWidth = rememberIsCompact()
    val listColumns = if (isCompactWidth) 1 else 2

    AdaptiveMaxWidth(maxWidth = 1000.dp) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BackHeader(
                title = tr("الوردية والدرج"),
                subtitle = if (openShift != null) {
                    trf("وردية مفتوحة — %s", openShift?.userName.orEmpty())
                } else {
                    tr("لا توجد وردية مفتوحة")
                },
                onBack = onBack
            )
        }

        val shift = openShift
        if (shift == null) {
            item {
                OpenShiftCard(
                    currency = currency,
                    userName = currentUser?.name.orEmpty(),
                    onOpen = { minor -> viewModel.openShift(minor) {} }
                )
            }
        } else {
            item {
                ShiftSummaryCard(
                    shift = shift,
                    summary = summary,
                    currency = currency
                )
            }
            item {
                CashMovementForm(
                    currency = currency,
                    onAdd = { type, minor, reason ->
                        viewModel.addCashMovement(type, minor, reason)
                    }
                )
            }
            if (movements.isNotEmpty()) {
                item { SectionHeader(title = tr("حركات الكاش في الوردية")) }
                items(
                    movements.chunked(listColumns),
                    key = { row -> row.first().id }
                ) { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        row.forEach { entry ->
                            Box(modifier = Modifier.weight(1f)) {
                                val isIn = entry.type == "in"
                                AppCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconBadge(
                                            icon = if (isIn) {
                                                Icons.Filled.SouthWest
                                            } else {
                                                Icons.Filled.NorthEast
                                            },
                                            color = if (isIn) MzColors.Success else MzColors.Danger,
                                            size = 38.dp,
                                            iconSize = 20.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isIn) tr("إدخال كاش") else tr("إخراج كاش"),
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = listOf(
                                                    entry.reason.takeIf { it.isNotBlank() },
                                                    entry.createdByName.takeIf { it.isNotBlank() },
                                                    formatDateTime(entry.createdAt)
                                                ).filterNotNull().joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        MoneyText(
                                            minor = if (isIn) {
                                                entry.amountMinor
                                            } else {
                                                -entry.amountMinor
                                            },
                                            currency = currency,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = if (isIn) MzColors.Success else MzColors.Danger
                                        )
                                    }

                                }
                            }
                        }
                        repeat(listColumns - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                CloseShiftCard(
                    currency = currency,
                    expectedMinor = summary?.expectedCashMinor,
                    onClose = { counted, note ->
                        viewModel.closeShift(counted, note) { closedSummary ->
                            if (closedSummary != null) showZReport(closedSummary)
                        }
                    }
                )
            }
        }

        if (recentShifts.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(title = tr("الورديات الأخيرة"))
            }
            items(
                recentShifts.chunked(listColumns),
                key = { row -> row.first().id }
            ) { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    row.forEach { entry ->
                        Box(modifier = Modifier.weight(1f)) {
                            RecentShiftCard(
                                shift = entry,
                                currency = currency,
                                onClick = {
                                    if (!entry.isOpen) {
                                        scope.launch {
                                            showZReport(
                                                viewModel.shiftSummary(entry)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                    repeat(listColumns - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
    }

    zReport?.let { (title, rows) ->
        AlertDialog(
            onDismissRequest = { zReport = null },
            icon = { Icon(Icons.Filled.ReceiptLong, contentDescription = null) },
            title = { Text(title) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    rows.forEach { (label, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (value != null) {
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (viewModel.hasThermalPrinter()) {
                            viewModel.printReceiptThermal(context, title, rows)
                        } else {
                            InvoicePrinter.printReceipt(
                                context,
                                viewModel.shopName.value,
                                viewModel.shopPhone.value,
                                viewModel.shopLogoPath.value,
                                title,
                                rows
                            )
                        }
                    }
                ) {
                    Icon(
                        Icons.Filled.Print,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(tr("طباعة التقرير"))
                }
            },
            dismissButton = {
                TextButton(onClick = { zReport = null }) {
                    Text(tr("إغلاق"))
                }
            }
        )
    }
}

@Composable
private fun OpenShiftCard(
    currency: CurrencyInfo,
    userName: String,
    onOpen: (Long) -> Unit
) {
    var openingText by remember { mutableStateOf("") }
    val openingMinor = MoneyMath.parse(openingText, currency.digits)
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Filled.LockOpen,
                color = MzColors.Success,
                size = 48.dp,
                iconSize = 26.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("فتح وردية جديدة"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (userName.isNotBlank()) {
                        trf("باسم %s", userName)
                    } else {
                        tr("ابدأ الوردية بتسجيل الفكة الموجودة في الدرج")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        AppTextField(
            value = openingText,
            onValueChange = { openingText = it },
            label = tr("الفكة الافتتاحية في الدرج"),
            placeholder = tr("0"),
            leadingIcon = Icons.Filled.Payments,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            text = tr("فتح الوردية"),
            icon = Icons.Filled.PointOfSale,
            enabled = openingMinor != null && openingMinor >= 0,
            onClick = { openingMinor?.let(onOpen) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = tr("ستُربط مبيعاتك ومرتجعاتك وحركات الكاش بهذه الوردية حتى إغلاقها وتقرير Z."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ShiftSummaryCard(
    shift: Shift,
    summary: CashierRepository.ShiftSummary?,
    currency: CurrencyInfo
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Filled.Schedule,
                color = MzColors.Accent,
                size = 48.dp,
                iconSize = 26.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trf("وردية %s", shift.userName),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = trf("فُتحت %s", formatDateTime(shift.openedAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(text = tr("مفتوحة"), color = MzColors.Success)
        }
        Spacer(Modifier.height(14.dp))
        if (summary == null) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            InfoRow(label = tr("عدد الفواتير"), value = summary.salesCount.toString())
            MoneyRow(tr("مبيعات نقدية"), summary.cashSalesMinor, currency)
            MoneyRow(tr("مبيعات تحويل"), summary.transferSalesMinor, currency)
            MoneyRow(tr("مبيعات بالدين"), summary.creditSalesMinor, currency)
            if (summary.cashReturnsMinor > 0) {
                MoneyRow(
                    label = tr("مرتجعات نقدية"),
                    minor = -summary.cashReturnsMinor,
                    currency = currency,
                    color = MzColors.Warning
                )
            }
            if (summary.debtCollectedCashMinor > 0) {
                MoneyRow(
                    tr("تحصيل ديون نقداً"),
                    summary.debtCollectedCashMinor,
                    currency
                )
            }
            if (summary.debtCollectedTransferMinor > 0) {
                MoneyRow(
                    tr("تحصيل ديون تحويل"),
                    summary.debtCollectedTransferMinor,
                    currency
                )
            }
            if (summary.expensesMinor > 0) {
                MoneyRow(
                    label = tr("مصروفات"),
                    minor = -summary.expensesMinor,
                    currency = currency,
                    color = MzColors.Danger
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            MoneyRow(tr("فكة افتتاحية"), shift.openingCashMinor, currency)
            if (summary.cashInMinor > 0) {
                MoneyRow(tr("إدخال كاش"), summary.cashInMinor, currency)
            }
            if (summary.cashOutMinor > 0) {
                MoneyRow(
                    label = tr("إخراج كاش"),
                    minor = -summary.cashOutMinor,
                    currency = currency,
                    color = MzColors.Danger
                )
            }
            MoneyRow(
                label = tr("الكاش المتوقع في الدرج"),
                minor = summary.expectedCashMinor,
                currency = currency,
                bold = true,
                color = MzColors.Accent
            )
        }
    }
}

@Composable
private fun CashMovementForm(
    currency: CurrencyInfo,
    onAdd: (type: String, minor: Long, reason: String) -> Unit
) {
    var type by remember { mutableStateOf("in") }
    var amountText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val amountMinor = MoneyMath.parse(amountText, currency.digits)

    AppCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = tr("حركة كاش"),
            subtitle = tr("إدخال أو إخراج مبلغ من الدرج خارج المبيعات")
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = type == "in",
                onClick = { type = "in" },
                label = { Text(tr("إدخال")) }
            )
            FilterChip(
                selected = type == "out",
                onClick = { type = "out" },
                label = { Text(tr("إخراج")) }
            )
        }
        Spacer(Modifier.height(12.dp))
        AppTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = tr("المبلغ"),
            placeholder = tr("0"),
            leadingIcon = Icons.Filled.Payments,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        AppTextField(
            value = reason,
            onValueChange = { reason = it },
            label = tr("السبب"),
            placeholder = tr("مثال: فكة إضافية من الخزنة"),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        SecondaryButton(
            text = tr("تسجيل الحركة"),
            icon = Icons.Filled.AccountBalanceWallet,
            enabled = amountMinor != null && amountMinor > 0,
            onClick = {
                amountMinor?.let { minor ->
                    onAdd(type, minor, reason)
                    amountText = ""
                    reason = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CloseShiftCard(
    currency: CurrencyInfo,
    expectedMinor: Long?,
    onClose: (countedMinor: Long, note: String) -> Unit
) {
    var countedText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var confirmClose by remember { mutableStateOf(false) }
    val countedMinor = MoneyMath.parse(countedText, currency.digits)

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Filled.Lock,
                color = MzColors.Warning,
                size = 48.dp,
                iconSize = 26.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("إغلاق الوردية"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = tr("عُدّ الكاش في الدرج وسجّله لإصدار تقرير Z"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        AppTextField(
            value = countedText,
            onValueChange = { countedText = it },
            label = tr("الكاش المعدود في الدرج"),
            placeholder = tr("0"),
            leadingIcon = Icons.Filled.MoneyOff,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        if (countedMinor != null && expectedMinor != null) {
            val difference = countedMinor - expectedMinor
            Spacer(Modifier.height(8.dp))
            MoneyRow(
                label = tr("الفرق زيادة/نقص"),
                minor = difference,
                currency = currency,
                bold = true,
                color = when {
                    difference == 0L -> MzColors.Success
                    difference > 0 -> MzColors.Accent
                    else -> MzColors.Danger
                }
            )
        }
        Spacer(Modifier.height(10.dp))
        AppTextField(
            value = note,
            onValueChange = { note = it },
            label = tr("ملاحظة الإغلاق (اختياري)"),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            text = tr("إغلاق الوردية وتقرير Z"),
            icon = Icons.Filled.ReceiptLong,
            enabled = countedMinor != null && countedMinor >= 0,
            onClick = { confirmClose = true },
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (confirmClose && countedMinor != null) {
        AlertDialog(
            onDismissRequest = { confirmClose = false },
            icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
            title = { Text(tr("إغلاق الوردية؟")) },
            text = {
                Text(
                    if (expectedMinor != null) {
                        trf(
                            "الكاش المتوقع %s والمعدود %s. بعد الإغلاق سيصدر تقرير Z ولا يمكن تعديل الوردية.",
                            MoneyMath.format(expectedMinor, currency),
                            MoneyMath.format(countedMinor, currency)
                        )
                    } else {
                        tr("بعد الإغلاق سيصدر تقرير Z ولا يمكن تعديل الوردية.")
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClose = false
                        onClose(countedMinor, note)
                    }
                ) {
                    Text(tr("نعم، إغلاق الوردية"))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClose = false }) {
                    Text(tr("تراجع"))
                }
            }
        )
    }
}

@Composable
private fun RecentShiftCard(
    shift: Shift,
    currency: CurrencyInfo,
    onClick: () -> Unit
) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
        onClick = if (shift.isOpen) null else onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = if (shift.isOpen) Icons.Filled.LockOpen else Icons.Filled.History,
                color = if (shift.isOpen) MzColors.Success else MzColors.Accent,
                size = 42.dp,
                iconSize = 22.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = shift.userName.ifBlank { tr("كاشير") },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = if (shift.isOpen) tr("مفتوحة") else tr("مغلقة"),
                        color = if (shift.isOpen) {
                            MzColors.Success
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Text(
                    text = if (shift.closedAt != null) {
                        trf(
                            "%s — %s",
                            formatDateTime(shift.openedAt),
                            formatDateTime(shift.closedAt)
                        )
                    } else {
                        trf("فُتحت %s", formatDateTime(shift.openedAt))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!shift.isOpen) {
                    Text(
                        text = tr("اضغط لعرض تقرير Z وطباعته"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MzColors.Accent
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = tr("الكاش المعدود"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    minor = shift.countedCashMinor ?: shift.openingCashMinor,
                    currency = currency,
                    style = MaterialTheme.typography.titleMedium
                )
                shift.differenceMinor?.let { difference ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = trf(
                            "الفرق %s",
                            MoneyMath.format(difference, currency)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            difference == 0L -> MzColors.Success
                            difference > 0 -> MzColors.Accent
                            else -> MzColors.Danger
                        }
                    )
                }
            }
        }
    }
}
