package com.moaz.cashier.ui.screens

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.displaySymbol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import com.moaz.cashier.ui.trRepo
import com.moaz.cashier.ui.trf

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moaz.cashier.CashierApp
import com.moaz.cashier.data.CashierRepository
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.Purchase
import com.moaz.cashier.data.PurchaseItem
import com.moaz.cashier.data.Supplier
import com.moaz.cashier.data.SupplierPayment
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
import com.moaz.cashier.ui.components.EditorSheet
import com.moaz.cashier.ui.components.AppTextField
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.InitialAvatar
import com.moaz.cashier.ui.components.InvoiceCard
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.QuantityStepper
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.SearchField
import com.moaz.cashier.ui.components.SecondaryButton
import com.moaz.cashier.ui.components.SectionHeader
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.components.readableSemanticColor
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzRadius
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
    "split" -> tr("دفع مقسّم")
    else -> tr("نقداً")
}

private fun paymentIcon(method: String): ImageVector = when (method) {
    "transfer" -> Icons.Filled.SwapHoriz
    "credit" -> Icons.Filled.CreditCard
    "split" -> Icons.Filled.AccountBalanceWallet
    else -> Icons.Filled.Payments
}

@Composable
private fun successColor(): Color =
    readableSemanticColor(MzColors.Success)

@Composable
private fun warningColor(): Color =
    readableSemanticColor(MzColors.Warning)

@Composable
private fun paymentColor(method: String): Color = when (method) {
    "transfer" -> MaterialTheme.colorScheme.secondary
    "credit" -> warningColor()
    "split" -> MaterialTheme.colorScheme.tertiary
    else -> successColor()
}

private fun formatDateTime(millis: Long): String {
    val pattern = if (AppLanguage.isArabic) "d MMM yyyy، h:mm a" else "d MMM yyyy, h:mm a"
    val locale = if (AppLanguage.isArabic) Locale.forLanguageTag("ar-u-nu-latn") else Locale.ENGLISH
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
            color = color,
            maxLines = 2,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 190.dp)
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
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier
                .weight(1f, fill = false)
                .widthIn(max = 190.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// 1) Sales history
// ---------------------------------------------------------------------------

/** All past invoices; tap one for detail, print, return/exchange, or void. */
@Composable
fun SalesHistoryScreen(viewModel: CashierViewModel, onBack: () -> Unit) {
    var showSuppliers by remember { mutableStateOf(false) }
    if (showSuppliers) {
        SuppliersScreen(
            viewModel = viewModel,
            onBack = { showSuppliers = false }
        )
        return
    }
    val sales by viewModel.sales.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val customers by viewModel.customers.collectAsState()
    val currency by viewModel.baseCurrency.collectAsState()
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Sale?>(null) }

    val customerNames = remember(customers) { customers.associate { it.id to it.name } }
    // Employees only see their own sales; managers see everything.
    val isManagerUser = currentUser?.isManager == true
    val ownName = currentUser?.name?.trim().orEmpty()
    val visibleSales = remember(sales, isManagerUser, ownName) {
        when {
            isManagerUser -> sales
            ownName.isBlank() -> emptyList()
            else -> sales.filter {
                it.soldByName.trim().equals(ownName, ignoreCase = true)
            }
        }
    }
    val filtered = remember(visibleSales, query, customerNames) {
        // Accept Arabic-Indic digits for invoice numbers (١٢٣ -> 123).
        val q = query.trim().map { ch ->
            when (ch) {
                in '٠'..'٩' -> '0' + (ch - '٠')
                in '۰'..'۹' -> '0' + (ch - '۰')
                else -> ch
            }
        }.joinToString("")
        if (q.isEmpty()) {
            visibleSales
        } else {
            visibleSales.filter { sale ->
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
            subtitle = trf("%s فاتورة", cashierGrouped(visibleSales.size)),
            onBack = onBack
        )
        Spacer(Modifier.height(12.dp))
        if (currentUser?.isManager == true) {
            SecondaryButton(
                text = tr("الموردون والمشتريات"),
                icon = Icons.Filled.LocalShipping,
                onClick = { showSuppliers = true },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        }
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = tr("ابحث برقم الفاتورة أو العميل أو الكاشير")
        )
        if (query.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                trf(
                    "عرض %s من %s فاتورة",
                    cashierGrouped(filtered.size),
                    cashierGrouped(visibleSales.size)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.ReceiptLong,
                title = if (visibleSales.isEmpty()) {
                    tr("لا توجد فواتير بعد")
                } else {
                    tr("لا نتائج مطابقة")
                },
                message = if (visibleSales.isEmpty()) {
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
                color = if (sale.voided) MaterialTheme.colorScheme.error else paymentColor(sale.paymentMethod)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = trf("فاتورة رقم %s", sale.id),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (sale.voided) {
                        Spacer(Modifier.width(8.dp))
                        StatusPill(text = tr("ملغاة"), color = MaterialTheme.colorScheme.error)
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
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.widthIn(max = 150.dp)
            ) {
                MoneyText(
                    minor = sale.totalMinor,
                    currency = currency,
                    maxLines = 2,
                    textAlign = TextAlign.End,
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
    val shopName by viewModel.shopName.collectAsState()
    val shopPhone by viewModel.shopPhone.collectAsState()
    val shopLogoPath by viewModel.shopLogoPath.collectAsState()
    val allReturns by viewModel.returns.collectAsState()
    val allCustomers by viewModel.customers.collectAsState()
    val saleReturns = remember(allReturns, sale.id) {
        allReturns.filter { it.saleId == sale.id }
    }
    var items by remember(sale.id) { mutableStateOf<List<SaleItem>?>(null) }
    var showReturn by remember(sale.id) { mutableStateOf(false) }
    var confirmVoid by remember(sale.id) { mutableStateOf(false) }
    // SAF CreateDocument for «حفظ PDF» (v1.10.5).
    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.saveInvoicePdf(context, uri, sale.id)
    }

    LaunchedEffect(sale.id) {
        items = viewModel.saleWithItems(sale.id).second
    }

    EditorSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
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

            // Designed invoice card (v1.10.2) carries the whole
            // presentation — header, meta, items and totals — while
            // returns and the print/return/void actions stay below.
            val loadedItems = items
            if (loadedItems == null) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                InvoiceCard(
                    shopName = shopName,
                    phone = shopPhone,
                    logoPath = shopLogoPath,
                    currency = currency,
                    sale = sale,
                    items = loadedItems,
                    customerName = customerName,
                    // Current balance of the sale's customer.
                    customerPointsBalance = allCustomers
                        .firstOrNull { it.id == sale.customerId }
                        ?.loyaltyPoints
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
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SecondaryButton(
                    text = tr("حفظ PDF"),
                    icon = Icons.Filled.PictureAsPdf,
                    onClick = {
                        runCatching {
                            savePdfLauncher.launch(
                                InvoicePrinter.invoiceFileName(customerName, sale.id)
                            )
                        }.onFailure {
                            viewModel.showMessage(
                                if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                    "تعذّر فتح منتقي الملفات — حاول مجدداً"
                                } else {
                                    "Could not open the file picker — try again"
                                }
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = tr("مشاركة PDF"),
                    icon = Icons.Filled.Share,
                    onClick = {
                        runCatching {
                            viewModel.shareInvoicePdf(context, sale.id)
                        }.onFailure {
                            viewModel.showMessage(
                                if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                    "تعذّرت مشاركة الفاتورة — حاول مجدداً"
                                } else {
                                    "Could not share the invoice — try again"
                                }
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            if (!sale.voided) {
                Spacer(Modifier.height(10.dp))
                SecondaryButton(
                    text = tr("مرتجع (إرجاع ثم بيع جديد)"),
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
                        contentColor = MaterialTheme.colorScheme.error,
                        onClick = { confirmVoid = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (confirmVoid) {
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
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
                        viewModel.voidSale(sale) { success ->
                            if (success) {
                                confirmVoid = false
                                onDismiss()
                            }
                        }
                    }
                ) {
                    Text(tr("نعم، إلغاء الفاتورة"), color = MaterialTheme.colorScheme.error)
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
            color = warningColor(),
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
                    when (ret.refundMethod) {
                        "debt" -> tr("خصم من دين العميل")
                        "transfer" -> tr("تحويل")
                        else -> tr("نقداً")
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
            color = warningColor(),
            maxLines = 2,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 140.dp)
        )
    }
}

/** Return / exchange form for one invoice, shown inside the detail sheet. */
@OptIn(ExperimentalLayoutApi::class)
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
    val allCustomers by viewModel.customers.collectAsState()
    val returnable = remember(sale.id) { mutableStateMapOf<Long, Int>() }
    val quantities = remember(sale.id) { mutableStateMapOf<Long, Int>() }
    val restock = remember(sale.id) { mutableStateMapOf<Long, Boolean>() }
    // Default refund follows how the invoice was paid: transfer
    // sales refund by transfer, credit sales reduce the debt.
    var refundMethod by remember(sale.id) {
        mutableStateOf(
            when (sale.paymentMethod) {
                "transfer" -> "transfer"
                "credit" -> if (sale.customerId != null) "debt" else "cash"
                else -> "cash"
            }
        )
    }
    var reason by remember(sale.id) { mutableStateOf("") }
    var saving by remember(sale.id) { mutableStateOf(false) }
    var doneReturnId by remember(sale.id) { mutableStateOf<Long?>(null) }
    // SAF CreateDocument for the return-receipt PDF (v1.10.5).
    var pendingPdfReturnId by remember(sale.id) { mutableStateOf<Long?>(null) }
    val saveReturnPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val returnId = pendingPdfReturnId
        pendingPdfReturnId = null
        if (uri != null && returnId != null) {
            viewModel.saveReturnReceiptPdf(context, uri, returnId)
        }
    }

    LaunchedEffect(sale.id, items) {
        items.forEach { item ->
            returnable[item.id] = viewModel.returnableQty(item)
        }
    }

    // Debt refund is only offered while this sale still has
    // customer credit left (original credit minus earlier
    // debt-refund returns on the same invoice).
    val allReturns by viewModel.returns.collectAsState()
    val priorDebtReturns = allReturns
        .filter { it.saleId == sale.id && it.refundMethod == "debt" }
        .sumOf { it.totalMinor }
    val creditRemainingMinor =
        (sale.creditMinor - priorDebtReturns).coerceAtLeast(0L)
    LaunchedEffect(creditRemainingMinor) {
        if (creditRemainingMinor == 0L && refundMethod == "debt") {
            refundMethod = "cash"
        }
    }

    // Display the PROPORTIONAL refund (list price scaled by
    // total/subtotal, so discount+promo are reflected), capped at
    // the sale total minus earlier returns — exactly what the
    // repository will record.
    val grossMinor = items.fold(0L) { acc, item ->
        val line = com.moaz.cashier.money.SaleCalculator.lineTotal(
            item.priceMinor, quantities[item.id] ?: 0
        )
        try {
            Math.addExact(acc, line)
        } catch (e: ArithmeticException) {
            Long.MAX_VALUE
        }
    }
    val priorReturnsMinor = allReturns
        .filter { it.saleId == sale.id }
        .sumOf { it.totalMinor }
    val totalMinor = com.moaz.cashier.money.SaleCalculator
        .proportionalAmount(grossMinor, sale.totalMinor, sale.subtotalMinor)
        .coerceAtMost(
            (sale.totalMinor - priorReturnsMinor).coerceAtLeast(0L)
        )
    val anySelected = quantities.values.any { it > 0 }

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(
            icon = Icons.Filled.AssignmentReturn,
            color = warningColor(),
            size = 40.dp,
            iconSize = 20.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tr("مرتجع (إرجاع ثم بيع جديد)"),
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
        text = tr("الاستبدال هنا إرجاع ثم بيع جديد غير مرتبط بالفاتورة الأصلية. اختر الكمية المرجعة من كل صنف، وحدد هل ترجع البضاعة إلى المخزون أم أنها تالفة."),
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
                            cashierGrouped(item.quantity),
                            cashierGrouped(maxQty)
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
            if (maxQty == 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("لا كمية قابلة للإرجاع من هذا الصنف"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (qty > 0) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = backToStock,
                        onClick = { restock[item.id] = true },
                        label = { Text(tr("يرجع للمخزون")) }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = !backToStock,
                        onClick = { restock[item.id] = false },
                        label = { Text(tr("تالف")) }
                    )
                    MoneyText(
                        minor = com.moaz.cashier.money.SaleCalculator
                            .proportionalAmount(
                                com.moaz.cashier.money.SaleCalculator.lineTotal(item.priceMinor, qty),
                                sale.totalMinor,
                                sale.subtotalMinor
                            ),
                        currency = currency,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .widthIn(max = 190.dp)
                    )
                }
            }
        }
    }

    Spacer(Modifier.height(4.dp))
    SectionHeader(title = tr("طريقة رد المبلغ"))
    Spacer(Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            shape = RoundedCornerShape(MzRadius.pill),
            modifier = Modifier.heightIn(min = 48.dp),
            selected = refundMethod == "cash",
            onClick = { refundMethod = "cash" },
            label = { Text(tr("نقداً")) }
        )
        FilterChip(
            shape = RoundedCornerShape(MzRadius.pill),
            modifier = Modifier.heightIn(min = 48.dp),
            selected = refundMethod == "transfer",
            onClick = { refundMethod = "transfer" },
            label = { Text(tr("تحويل")) }
        )
        if (sale.customerId != null && creditRemainingMinor > 0) {
            FilterChip(
                shape = RoundedCornerShape(MzRadius.pill),
                modifier = Modifier.heightIn(min = 48.dp),
                selected = refundMethod == "debt",
                onClick = { refundMethod = "debt" },
                label = { Text(tr("خصم من دين العميل")) }
            )
        }
    }
    if (refundMethod == "debt") {
        Spacer(Modifier.height(6.dp))
        Text(
            tr("يُخصم من الدين بقدر الدين الحالي للعميل فقط، وأي باقٍ يُرد نقداً."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.height(12.dp))
    AppTextField(
        value = reason,
        onValueChange = { reason = it },
        label = tr("سبب الإرجاع (اختياري)"),
        placeholder = tr("مثال: مقاس غير مناسب"),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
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
        color = warningColor()
    )
    if (!anySelected) {
        Spacer(Modifier.height(6.dp))
        Text(
            tr("اختر كمية مرجعة واحدة على الأقل"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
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
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = {
                doneReturnId = null
                onDone()
            },
            icon = { Icon(Icons.Filled.AssignmentReturn, contentDescription = null) },
            title = { Text(tr("تم تسجيل المرتجع")) },
            text = {
                Column {
                    Text(
                        tr("يمكنك طباعة إيصال المرتجع، أو بدء بيع جديد منفصل لاستبدال البضاعة.")
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            pendingPdfReturnId = returnId
                            runCatching {
                                saveReturnPdfLauncher.launch(
                                    InvoicePrinter.returnFileName(
                                        allCustomers.firstOrNull {
                                            it.id == sale.customerId
                                        }?.name,
                                        returnId
                                    )
                                )
                            }.onFailure {
                                pendingPdfReturnId = null
                                viewModel.showMessage(
                                    if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                        "تعذّر فتح منتقي الملفات — حاول مجدداً"
                                    } else {
                                        "Could not open the file picker — try again"
                                    }
                                )
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(tr("حفظ إيصال PDF"))
                    }
                    TextButton(
                        onClick = {
                            runCatching {
                                viewModel.shareReturnReceiptPdf(context, returnId)
                            }.onFailure {
                                viewModel.showMessage(
                                    if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                        "تعذّرت مشاركة إيصال المرتجع — حاول مجدداً"
                                    } else {
                                        "Could not share the return receipt — try again"
                                    }
                                )
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(tr("مشاركة PDF"))
                    }
                    TextButton(
                        onClick = {
                            doneReturnId = null
                            onExchange()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(tr("إرجاع ثم بيع جديد"))
                    }
                }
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
                TextButton(
                    onClick = {
                        doneReturnId = null
                        onDone()
                    }
                ) {
                    Text(tr("إغلاق"))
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
    val expenses by viewModel.expenses.collectAsState()
    val customerPayments by viewModel.customerPayments.collectAsState()
    val supplierPayments by viewModel.supplierPaymentsAll.collectAsState()
    val purchases by viewModel.purchases.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    // Employees only see their own shifts; managers see everything.
    val isManagerUser = currentUser?.isManager == true
    val ownName = currentUser?.name?.trim().orEmpty()
    val ownOpenShift = openShift?.takeIf { shift ->
        isManagerUser ||
            (ownName.isNotBlank() &&
                shift.userName.trim().equals(ownName, ignoreCase = true))
    }
    val visibleRecentShifts = remember(recentShifts, isManagerUser, ownName) {
        when {
            isManagerUser -> recentShifts
            ownName.isBlank() -> emptyList()
            else -> recentShifts.filter {
                it.userName.trim().equals(ownName, ignoreCase = true)
            }
        }
    }

    val movementsFlow = remember(ownOpenShift?.id) {
        ownOpenShift?.let { viewModel.cashMovements(it.id) }
            ?: flowOf(emptyList())
    }
    val movements by movementsFlow
        .catch { e ->
            if (e is CancellationException) throw e
            viewModel.showMessage(tr("تعذّرت قراءة بيانات المحل"))
            emit(emptyList())
        }
        .collectAsState(initial = emptyList())

    var summary by remember { mutableStateOf<CashierRepository.ShiftSummary?>(null) }
    var zReport by remember {
        mutableStateOf<Pair<String, List<Pair<String, String?>>>?>(null)
    }

    // Refresh the live summary whenever anything in the drawer
    // changes: sales (incl. voids, same size), returns, cash
    // movements, expenses, customer payments, supplier payments
    // and purchase receiving. Keying on the lists themselves,
    // not their sizes, so edits/voids refresh too.
    LaunchedEffect(
        ownOpenShift?.id, sales, returns, movements,
        expenses, customerPayments, supplierPayments, purchases
    ) {
        val shift = ownOpenShift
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
        modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BackHeader(
                title = tr("الوردية والدرج"),
                subtitle = if (ownOpenShift != null) {
                    trf("وردية مفتوحة — %s", ownOpenShift?.userName.orEmpty())
                } else {
                    tr("لا توجد وردية مفتوحة")
                },
                onBack = onBack
            )
        }

        val shift = ownOpenShift
        if (shift == null) {
            item {
                if (openShift != null) {
                    // Another employee's shift is open; do not show
                    // or let this employee close it.
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            tr("توجد وردية مفتوحة باسم موظف آخر"),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                OpenShiftCard(
                    currency = currency,
                    userName = currentUser?.name.orEmpty(),
                    onOpen = { minor -> viewModel.openShift(minor) {} }
                )
                }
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
                    onAdd = { type, minor, reason, onResult ->
                        viewModel.addCashMovement(
                            type, minor, reason, onResult
                        )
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
                                            color = if (isIn) successColor() else MaterialTheme.colorScheme.error,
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
                                            color = if (isIn) successColor() else MaterialTheme.colorScheme.error,
                                            maxLines = 2,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier
                                                .widthIn(max = 140.dp)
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

        if (visibleRecentShifts.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(title = tr("الورديات الأخيرة"))
            }
            items(
                visibleRecentShifts.chunked(listColumns),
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
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { zReport = null },
            icon = { Icon(Icons.Filled.ReceiptLong, contentDescription = null) },
            title = { Text(title) },
            text = {
                Column(
                    modifier = Modifier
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
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .widthIn(max = 170.dp)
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
                color = successColor(),
                size = 40.dp,
                iconSize = 20.dp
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
                        tr("ابدأ الوردية بتسجيل النقد الموجود في الدرج")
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
            label = tr("النقد الافتتاحي في الدرج"),
            placeholder = tr("0"),
            supportingText = tr("أدخل صفراً إذا كان الدرج فارغاً"),
            leadingIcon = Icons.Filled.Payments,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = tr("ستُربط مبيعاتك ومرتجعاتك وحركات الكاش بهذه الوردية حتى إغلاقها وتقرير Z."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            text = tr("فتح الوردية"),
            icon = Icons.Filled.PointOfSale,
            enabled = openingMinor != null && openingMinor >= 0,
            onClick = { openingMinor?.let(onOpen) },
            modifier = Modifier.fillMaxWidth()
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
                color = MaterialTheme.colorScheme.secondary,
                size = 40.dp,
                iconSize = 20.dp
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
            StatusPill(text = tr("مفتوحة"), color = successColor())
        }
        Spacer(Modifier.height(14.dp))
        if (summary == null) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("جارٍ تحميل ملخص الوردية…"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    color = warningColor()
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
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (summary.supplierCashPaymentsMinor > 0) {
                MoneyRow(
                    label = tr("مدفوعات نقدية للموردين"),
                    minor = -summary.supplierCashPaymentsMinor,
                    currency = currency,
                    color = MaterialTheme.colorScheme.error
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
                    color = MaterialTheme.colorScheme.error
                )
            }
            MoneyRow(
                label = tr("الكاش المتوقع في الدرج"),
                minor = summary.expectedCashMinor,
                currency = currency,
                bold = true,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CashMovementForm(
    currency: CurrencyInfo,
    onAdd: (
        type: String,
        minor: Long,
        reason: String,
        onResult: (Boolean) -> Unit
    ) -> Unit
) {
    var type by remember { mutableStateOf("in") }
    var amountText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val amountMinor = MoneyMath.parse(amountText, currency.digits)

    AppCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = tr("حركة كاش"),
            subtitle = tr("إدخال أو إخراج مبلغ من الدرج خارج المبيعات")
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                shape = RoundedCornerShape(MzRadius.pill),
                modifier = Modifier.heightIn(min = 48.dp),
                selected = type == "in",
                onClick = { type = "in" },
                label = { Text(tr("إدخال")) }
            )
            FilterChip(
                shape = RoundedCornerShape(MzRadius.pill),
                modifier = Modifier.heightIn(min = 48.dp),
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
            isError = amountText.isNotBlank() &&
                (amountMinor == null || amountMinor <= 0),
            supportingText = if (amountText.isNotBlank() &&
                (amountMinor == null || amountMinor <= 0)
            ) {
                tr("أدخل مبلغاً صحيحاً أكبر من صفر")
            } else {
                null
            },
            leadingIcon = Icons.Filled.Payments,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        AppTextField(
            value = reason,
            onValueChange = { reason = it },
            label = tr("السبب"),
            placeholder = tr("مثال: نقد إضافي من الخزنة"),
            isError = reason.isBlank() && amountText.isNotBlank(),
            supportingText = if (reason.isBlank()) {
                tr("سبب حركة الكاش مطلوب")
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        SecondaryButton(
            text = tr("تسجيل الحركة"),
            icon = Icons.Filled.AccountBalanceWallet,
            enabled = amountMinor != null && amountMinor > 0 &&
                reason.isNotBlank() && !saving,
            onClick = {
                amountMinor?.let { minor ->
                    saving = true
                    onAdd(type, minor, reason) { success ->
                        saving = false
                        if (success) {
                            amountText = ""
                            reason = ""
                        }
                    }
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
                color = warningColor(),
                size = 40.dp,
                iconSize = 20.dp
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
            supportingText = tr("أدخل صفراً إذا كان الدرج فارغاً"),
            leadingIcon = Icons.Filled.MoneyOff,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            ),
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
                    difference == 0L -> successColor()
                    difference > 0 -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.error
                }
            )
        }
        Spacer(Modifier.height(10.dp))
        AppTextField(
            value = note,
            onValueChange = { note = it },
            label = tr("ملاحظة الإغلاق (اختياري)"),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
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
            shape = RoundedCornerShape(MzRadius.xl),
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
                color = if (shift.isOpen) successColor() else MaterialTheme.colorScheme.secondary,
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
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = if (shift.isOpen) tr("مفتوحة") else tr("مغلقة"),
                        color = if (shift.isOpen) {
                            successColor()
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
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.widthIn(max = 150.dp)
            ) {
                Text(
                    text = tr("الكاش المعدود"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    minor = shift.countedCashMinor ?: shift.openingCashMinor,
                    currency = currency,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    textAlign = TextAlign.End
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
                            difference == 0L -> successColor()
                            difference > 0 -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.error
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3) Suppliers & purchases (v1.9.0, manager only)
// ---------------------------------------------------------------------------

/**
 * Suppliers, purchase receiving (stock in + supplier balance), supplier
 * payments and purchase history. Manager-only: employees see a lock
 * state here, and every write re-checks viewModel.isManager().
 * Reached from Sales History; can also be wired as its own route.
 */
@Composable
fun SuppliersScreen(viewModel: CashierViewModel, onBack: () -> Unit) {
    val currentUser by viewModel.currentUser.collectAsState()
    if (currentUser?.isManager != true) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            BackHeader(
                title = tr("الموردون والمشتريات"),
                subtitle = tr("إدارة الموردين واستلام البضاعة وسداد المستحقات"),
                onBack = onBack
            )
            Spacer(Modifier.height(24.dp))
            EmptyState(
                icon = Icons.Filled.Lock,
                title = tr("للمدير فقط"),
                message = tr("الموردون والمشتريات للمدير فقط")
            )
        }
        return
    }

    val context = LocalContext.current
    val repository = remember(context) {
        (context.applicationContext as CashierApp).repository
    }
    val scope = rememberCoroutineScope()
    val currency by viewModel.baseCurrency.collectAsState()
    val products by viewModel.products.collectAsState()
    val suppliers by repository.observeSuppliers()
        .catch { e ->
            if (e is CancellationException) throw e
            viewModel.showMessage(tr("تعذّرت قراءة بيانات الموردين — أعد فتح القسم"))
            emit(emptyList())
        }
        .collectAsState(initial = emptyList())
    val purchases by repository.observePurchases()
        .catch { e ->
            if (e is CancellationException) throw e
            viewModel.showMessage(tr("تعذّرت قراءة المشتريات — أعد فتح القسم"))
            emit(emptyList())
        }
        .collectAsState(initial = emptyList())

    val supplierPayments by viewModel.supplierPaymentsAll.collectAsState()
    // Balances are computed per supplier; refresh after payments too
    // (payments have no observable flow in the contract).
    var balanceRefresh by remember { mutableStateOf(0) }
    var balances by remember { mutableStateOf<Map<Long, Long>>(emptyMap()) }
    LaunchedEffect(suppliers, purchases, supplierPayments, balanceRefresh) {
        balances = try {
            suppliers.associate { supplier ->
                supplier.id to repository.supplierBalance(supplier.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            viewModel.showMessage(tr("تعذّر حساب مستحقات الموردين — حاول مجدداً"))
            emptyMap()
        }
    }
    val totalOwedMinor = balances.values.filter { it > 0 }.sum()
    val supplierNames = remember(suppliers) {
        suppliers.associate { it.id to it.name }
    }
    val sortedPurchases = remember(purchases) {
        purchases.sortedByDescending { it.createdAt }
    }
    // Later supplier payments settle the oldest unpaid purchases
    // first (FIFO), so a purchase card never keeps saying
    // «باقي مستحق» after the supplier was actually paid.
    val purchaseRemaining = remember(purchases, supplierPayments) {
        val remaining = purchases.associate {
            it.id to (it.totalMinor - it.paidMinor).coerceAtLeast(0L)
        }.toMutableMap()
        val bySupplier = purchases.groupBy { it.supplierId }
        for ((supplierId, supplierPurchases) in bySupplier) {
            var pool = supplierPayments
                .filter { it.supplierId == supplierId }
                .sumOf { it.amountMinor.coerceAtLeast(0L) }
            for (purchase in supplierPurchases
                .sortedBy { it.createdAt }) {
                if (pool <= 0L) break
                val due = remaining[purchase.id] ?: 0L
                val applied = minOf(due, pool)
                remaining[purchase.id] = due - applied
                pool -= applied
            }
        }
        remaining
    }

    var supplierQuery by remember { mutableStateOf("") }
    val filteredSuppliers = remember(suppliers, supplierQuery) {
        val q = supplierQuery.trim()
        if (q.isEmpty()) {
            suppliers
        } else {
            suppliers.filter { supplier ->
                supplier.name.contains(q, ignoreCase = true) ||
                    supplier.phone.contains(q)
            }
        }
    }
    val filteredPurchases = remember(sortedPurchases, supplierQuery, supplierNames) {
        val q = supplierQuery.trim()
        if (q.isEmpty()) {
            sortedPurchases
        } else {
            sortedPurchases.filter { purchase ->
                (supplierNames[purchase.supplierId] ?: "")
                    .contains(q, ignoreCase = true)
            }
        }
    }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var showSupplierEditor by remember { mutableStateOf(false) }
    var supplierToDelete by remember { mutableStateOf<Supplier?>(null) }
    var paymentFor by remember { mutableStateOf<Supplier?>(null) }
    var showReceive by remember { mutableStateOf(false) }

    val isCompactWidth = rememberIsCompact()
    val isExpandedWidth = rememberIsExpanded()
    val listColumns = when {
        isExpandedWidth -> 3
        isCompactWidth -> 1
        else -> 2
    }

    AdaptiveMaxWidth(maxWidth = 1100.dp) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BackHeader(
                    title = tr("الموردون والمشتريات"),
                    subtitle = trf("%s مورد", cashierGrouped(suppliers.size)),
                    onBack = onBack
                )
            }
            if (suppliers.isNotEmpty()) {
                item {
                    SearchField(
                        value = supplierQuery,
                        onValueChange = { supplierQuery = it },
                        placeholder = tr("ابحث باسم المورد أو الهاتف…")
                    )
                    if (supplierQuery.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            trf(
                                "عرض %s من %s مورد",
                                cashierGrouped(filteredSuppliers.size),
                                cashierGrouped(suppliers.size)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor =
                        MaterialTheme.colorScheme.primaryContainer,
                    contentPadding = PaddingValues(
                        horizontal = 16.dp, vertical = 14.dp
                    )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            icon = Icons.Filled.LocalShipping,
                            color = MaterialTheme.colorScheme.primary,
                            size = 44.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("إجمالي المستحق للموردين"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onPrimaryContainer
                            )
                            MoneyText(
                                totalOwedMinor,
                                currency,
                                style = MaterialTheme.typography.titleLarge
                                    .copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme
                                    .onPrimaryContainer,
                                maxLines = 2
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        text = tr("استلام مشتريات"),
                        icon = Icons.Filled.LocalShipping,
                        enabled = suppliers.isNotEmpty() &&
                            products.isNotEmpty(),
                        onClick = { showReceive = true },
                        modifier = Modifier.weight(1.2f)
                    )
                    SecondaryButton(
                        text = tr("مورد جديد"),
                        icon = Icons.Filled.PersonAdd,
                        onClick = {
                            editingSupplier = null
                            showSupplierEditor = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (suppliers.isEmpty() || products.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (suppliers.isEmpty()) {
                            tr("أضف مورداً ومنتجات أولاً لتفعيل استلام المشتريات.")
                        } else {
                            tr("أضف منتجات أولاً لتتمكن من استلام مشتريات عليها.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (filteredSuppliers.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        if (suppliers.isNotEmpty()) {
                            EmptyState(
                                icon = Icons.Filled.Storefront,
                                title = tr("لا يوجد موردون مطابقون لبحثك"),
                                message = tr(
                                    "جرّب اسماً أو رقم هاتف مختلفاً، أو امسح البحث."
                                )
                            )
                        } else {
                        EmptyState(
                            icon = Icons.Filled.Storefront,
                            title = tr("لا يوجد موردون بعد"),
                            message = tr(
                                "أضف أول مورد لاستلام البضاعة ومتابعة المستحق له."
                            ),
                            actionLabel = tr("إضافة مورد"),
                            onAction = {
                                editingSupplier = null
                                showSupplierEditor = true
                            }
                        )
                        }
                    }
                }
            } else {
                items(
                    filteredSuppliers.chunked(listColumns),
                    key = { row -> row.first().id }
                ) { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        row.forEach { supplier ->
                            Box(modifier = Modifier.weight(1f)) {
                                SupplierCard(
                                    supplier = supplier,
                                    balanceMinor = balances[supplier.id],
                                    currency = currency,
                                    onPayment = { paymentFor = supplier },
                                    onEdit = {
                                        editingSupplier = supplier
                                        showSupplierEditor = true
                                    },
                                    onDelete = {
                                        supplierToDelete = supplier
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

            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(
                    title = tr("سجل المشتريات"),
                    subtitle = trf(
                        "%s عملية استلام",
                        cashierGrouped(filteredPurchases.size)
                    )
                )
            }
            if (filteredPurchases.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.ReceiptLong,
                            title = if (sortedPurchases.isEmpty()) {
                                tr("لا توجد مشتريات بعد")
                            } else {
                                tr("لا نتائج مطابقة")
                            },
                            message = if (sortedPurchases.isEmpty()) {
                                tr(
                                    "ستظهر هنا عمليات استلام البضاعة من الموردين."
                                )
                            } else {
                                tr("جرّب كلمة بحث مختلفة.")
                            }
                        )
                    }
                }
            } else {
                items(
                    filteredPurchases.chunked(listColumns),
                    key = { row -> row.first().id }
                ) { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        row.forEach { purchase ->
                            Box(modifier = Modifier.weight(1f)) {
                                PurchaseCard(
                                    purchase = purchase,
                                    remainingMinor =
                                        purchaseRemaining[purchase.id]
                                            ?: (purchase.totalMinor -
                                                purchase.paidMinor),
                                    supplierName =
                                        supplierNames[purchase.supplierId],
                                    currency = currency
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

    if (showSupplierEditor) {
        SupplierEditorDialog(
            supplier = editingSupplier,
            onDismiss = { showSupplierEditor = false },
            onSave = { supplier, onResult ->
                if (viewModel.isManager()) {
                    scope.launch {
                        try {
                            repository.saveSupplier(supplier)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            viewModel.showMessage(
                                e.message?.takeIf { it.isNotBlank() }
                                    ?.let { trRepo(it) }
                                    ?: tr("تعذّر حفظ المورد — حاول مجدداً")
                            )
                            onResult(false)
                            return@launch
                        }
                        viewModel.showMessage(tr("تم حفظ المورد"))
                        viewModel.syncNow(silent = true)
                        onResult(true)
                        showSupplierEditor = false
                    }
                } else {
                    onResult(false)
                }
            }
        )
    }

    supplierToDelete?.let { supplier ->
        val balance = balances[supplier.id] ?: 0L
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { supplierToDelete = null },
            title = { Text(tr("حذف المورد")) },
            text = {
                Text(
                    trf(
                        "هل تريد حذف المورد \"%s\" نهائياً؟",
                        supplier.name
                    ) + if (balance > 0) {
                        " " + trf(
                            "لا يزال عليه مستحق قدره %s — راجعه قبل الحذف.",
                            MoneyMath.format(balance, currency)
                        )
                    } else {
                        ""
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (viewModel.isManager()) {
                            scope.launch {
                                try {
                                    repository.deleteSupplier(supplier)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    viewModel.showMessage(
                                        e.message?.takeIf { it.isNotBlank() }
                                            ?.let { trRepo(it) }
                                            ?: tr("تعذّر حذف المورد — حاول مجدداً")
                                    )
                                    return@launch
                                }
                                viewModel.showMessage(tr("تم حذف المورد"))
                                viewModel.syncNow(silent = true)
                                supplierToDelete = null
                            }
                        }
                    }
                ) {
                    Text(tr("حذف نهائياً"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { supplierToDelete = null }) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }

    paymentFor?.let { supplier ->
        SupplierPaymentDialog(
            supplier = supplier,
            balanceMinor = balances[supplier.id] ?: 0L,
            currency = currency,
            onDismiss = { paymentFor = null },
            onSave = { amountMinor, method, note, onResult ->
                if (viewModel.isManager()) {
                    scope.launch {
                        try {
                            repository.recordSupplierPayment(
                                SupplierPayment(
                                    supplierId = supplier.id,
                                    amountMinor = amountMinor,
                                    method = method,
                                    note = note,
                                    recordedByName =
                                        currentUser?.name ?: ""
                                )
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            viewModel.showMessage(
                                e.message?.takeIf { it.isNotBlank() }
                                    ?.let { trRepo(it) }
                                    ?: tr("تعذّر تسجيل دفعة المورد — حاول مجدداً")
                            )
                            onResult(false)
                            return@launch
                        }
                        balanceRefresh++
                        viewModel.showMessage(
                            tr("تم تسجيل دفعة المورد")
                        )
                        viewModel.syncNow(silent = true)
                        onResult(true)
                        paymentFor = null
                    }
                } else {
                    onResult(false)
                }
            }
        )
    }

    if (showReceive) {
        ReceivePurchaseSheet(
            suppliers = suppliers,
            products = products,
            currency = currency,
            onDismiss = { showReceive = false },
            onConfirm = { supplierId, lines, paidMinor, note, paidMethod, onResult ->
                if (viewModel.isManager()) {
                    scope.launch {
                        val purchaseId = try {
                            // Throws when the supplier no longer exists.
                            repository.receivePurchase(
                                supplierId,
                                lines,
                                paidMinor,
                                note,
                                currentUser?.name ?: "",
                                paidMethod = paidMethod
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            viewModel.showMessage(
                                e.message?.takeIf { it.isNotBlank() }
                                    ?.let { trRepo(it) }
                                    ?: tr("تعذّر استلام المشتريات — حاول مجدداً")
                            )
                            onResult(false)
                            return@launch
                        }
                        if (purchaseId <= 0L) {
                            viewModel.showMessage(
                                tr("لا توجد أصناف صالحة للاستلام — راجع الكميات والمنتجات")
                            )
                            onResult(false)
                            return@launch
                        }
                        balanceRefresh++
                        viewModel.showMessage(
                            tr("تم استلام المشتريات وتحديث المخزون")
                        )
                        viewModel.syncNow(silent = true)
                        onResult(true)
                        showReceive = false
                    }
                } else {
                    onResult(false)
                }
            }
        )
    }
}

@Composable
private fun SupplierCard(
    supplier: Supplier,
    balanceMinor: Long?,
    currency: CurrencyInfo,
    onPayment: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialAvatar(supplier.name, size = 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        supplier.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOf(supplier.phone, supplier.note)
                        .filter { it.isNotBlank() }
                        .joinToString("  •  ")
                    if (meta.isNotBlank()) {
                        Text(
                            meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // Edit/delete sit on the payment row below:
                // beside the avatar they squeezed name/phone.
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        tr("المستحق له"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (balanceMinor == null) {
                        Text("…", style = MaterialTheme.typography.titleMedium)
                    } else {
                        MoneyText(
                            balanceMinor,
                            currency,
                            style = MaterialTheme.typography.titleMedium
                                .copy(fontFeatureSettings = "tnum"),
                            color = if (balanceMinor > 0) {
                                warningColor()
                            } else {
                                successColor()
                            },
                            maxLines = 2
                        )
                    }
                }
                StatusPill(
                    text = when {
                        balanceMinor == null -> tr("جارٍ الحساب…")
                        balanceMinor > 0 -> tr("عليه مستحق")
                        balanceMinor < 0 -> tr("له رصيد عندنا")
                        else -> tr("مسدّد بالكامل")
                    },
                    color = when {
                        balanceMinor == null ->
                            MaterialTheme.colorScheme.onSurfaceVariant
                        balanceMinor > 0 -> warningColor()
                        else -> successColor()
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SecondaryButton(
                    text = tr("تسجيل دفعة للمورد"),
                    icon = Icons.Filled.Payments,
                    onClick = onPayment,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = trf(
                            "تعديل %s", supplier.name
                        ),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = trf(
                            "حذف %s", supplier.name
                        ),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun PurchaseCard(
    purchase: Purchase,
    remainingMinor: Long,
    supplierName: String?,
    currency: CurrencyInfo
) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Filled.LocalShipping,
                    color = MaterialTheme.colorScheme.secondary,
                    size = 42.dp,
                    iconSize = 22.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        supplierName ?: tr("مورد محذوف"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        formatDateTime(purchase.createdAt) +
                            if (purchase.createdByName.isNotBlank()) {
                                "  •  " + purchase.createdByName
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    modifier = Modifier.widthIn(max = 140.dp),
                    text = if (remainingMinor > 0) {
                        tr("باقي مستحق")
                    } else {
                        tr("مسدّدة")
                    },
                    color = if (remainingMinor > 0) {
                        warningColor()
                    } else {
                        successColor()
                    }
                )
            }
            Spacer(Modifier.height(8.dp))
            MoneyRow(tr("إجمالي المشتريات"), purchase.totalMinor, currency)
            MoneyRow(tr("المدفوع"), purchase.paidMinor, currency)
            if (remainingMinor != 0L) {
                MoneyRow(
                    label = tr("المتبقي للمورد"),
                    minor = remainingMinor,
                    currency = currency,
                    bold = true,
                    color = if (remainingMinor > 0) {
                        warningColor()
                    } else {
                        successColor()
                    }
                )
            }
            if (purchase.note.isNotBlank()) {
                Text(
                    purchase.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SupplierEditorDialog(
    supplier: Supplier?,
    onDismiss: () -> Unit,
    onSave: (Supplier, (Boolean) -> Unit) -> Unit
) {
    var name by remember(supplier?.id) { mutableStateOf(supplier?.name ?: "") }
    var phone by remember(supplier?.id) {
        mutableStateOf(supplier?.phone ?: "")
    }
    var note by remember(supplier?.id) { mutableStateOf(supplier?.note ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    AlertDialog(
        modifier = Modifier.imePadding(),
        shape = RoundedCornerShape(MzRadius.xl),
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                if (supplier == null) tr("إضافة مورد") else tr("تعديل المورد")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = tr("اسم المورد"),
                    leadingIcon = Icons.Filled.Storefront,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = tr("رقم الهاتف"),
                    leadingIcon = Icons.Filled.Phone,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = tr("ملاحظة (اختياري)"),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    if (name.isBlank()) {
                        error = tr("اكتب اسم المورد")
                    } else if (!saving) {
                        saving = true
                        onSave(
                            Supplier(
                                id = supplier?.id ?: 0L,
                                name = name.trim(),
                                phone = phone.trim(),
                                note = note.trim()
                            )
                        ) { success ->
                            saving = false
                            if (!success) {
                                error = tr("تعذّر حفظ المورد — حاول مجدداً")
                            }
                        }
                    }
                }
            ) { Text(tr("حفظ")) }
        },
        dismissButton = {
            TextButton(
                enabled = !saving,
                onClick = onDismiss
            ) { Text(tr("إلغاء")) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupplierPaymentDialog(
    supplier: Supplier,
    balanceMinor: Long,
    currency: CurrencyInfo,
    onDismiss: () -> Unit,
    onSave: (
        amountMinor: Long,
        method: String,
        note: String,
        onResult: (Boolean) -> Unit
    ) -> Unit
) {
    var amountText by remember(supplier.id) { mutableStateOf("") }
    var method by remember(supplier.id) { mutableStateOf("cash") }
    var note by remember(supplier.id) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val amountMinor = MoneyMath.parse(amountText, currency.digits)

    AlertDialog(
        modifier = Modifier.imePadding(),
        shape = RoundedCornerShape(MzRadius.xl),
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(trf("دفعة للمورد — %s", supplier.name)) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MoneyRow(tr("المستحق له الآن"), balanceMinor, currency)
                AppTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = trf("مبلغ الدفعة (%s)", currency.displaySymbol()),
                    leadingIcon = Icons.Filled.Payments,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = method != "transfer",
                        onClick = { method = "cash" },
                        label = { Text(tr("نقداً")) }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = method == "transfer",
                        onClick = { method = "transfer" },
                        label = { Text(tr("تحويل")) }
                    )
                    if (balanceMinor > 0) {
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = amountMinor == balanceMinor,
                            onClick = {
                                amountText = MoneyMath.formatPlain(
                                    balanceMinor, currency.digits
                                )
                            },
                            label = { Text(tr("سداد كامل المستحق")) }
                        )
                    }
                }
                AppTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = tr("ملاحظة (اختياري)"),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    if (amountMinor == null || amountMinor <= 0L) {
                        error = tr("أدخل مبلغاً صحيحاً أكبر من صفر")
                    } else if (!saving) {
                        saving = true
                        onSave(amountMinor, method, note.trim()) { success ->
                            saving = false
                            if (!success) {
                                error = tr("تعذّر تسجيل دفعة المورد — حاول مجدداً")
                            }
                        }
                    }
                }
            ) { Text(tr("تسجيل الدفعة")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("إلغاء")) }
        }
    )
}

/** One editable line in the receive-purchase sheet. */
private data class PurchaseLineDraft(
    val productId: Long,
    val productName: String,
    val quantity: Int,
    val costText: String,
    // Typed quantity text, kept in sync with [quantity] by the
    // stepper; blank/invalid text blocks confirming.
    val quantityText: String = quantity.toString()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReceivePurchaseSheet(
    suppliers: List<Supplier>,
    products: List<Product>,
    currency: CurrencyInfo,
    onDismiss: () -> Unit,
    onConfirm: (
        supplierId: Long,
        lines: List<PurchaseItem>,
        paidMinor: Long,
        note: String,
        paidMethod: String,
        onResult: (Boolean) -> Unit
    ) -> Unit
) {
    var supplierId by remember {
        mutableStateOf(suppliers.firstOrNull()?.id ?: 0L)
    }
    var query by remember { mutableStateOf("") }
    var lines by remember { mutableStateOf<List<PurchaseLineDraft>>(emptyList()) }
    var paidText by remember { mutableStateOf("") }
    var paidMethod by remember { mutableStateOf("cash") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val matchedProducts = remember(products, query) {
        val q = query.trim()
        products.filter { product ->
            q.isEmpty() ||
                product.name.contains(q, ignoreCase = true) ||
                product.barcode.contains(q)
        }
    }
    val filteredProducts = matchedProducts.take(30)
    val lineCosts = lines.map { line ->
        MoneyMath.parse(line.costText, currency.digits)
    }
    val totalMinor = lines.indices.fold(0L) { acc, index ->
        try {
            Math.addExact(acc, Math.multiplyExact(lineCosts[index] ?: 0L, lines[index].quantity.toLong()))
        } catch (e: ArithmeticException) {
            Long.MAX_VALUE
        }
    }
    val paidMinor = if (paidText.isBlank()) {
        0L
    } else {
        MoneyMath.parse(paidText, currency.digits)
    }

    EditorSheet(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Filled.LocalShipping,
                    color = MaterialTheme.colorScheme.secondary,
                    size = 40.dp,
                    iconSize = 20.dp
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        tr("استلام مشتريات"),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        tr("البضاعة تدخل المخزون، والباقي يبقى مستحقاً للمورد"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(tr("المورد"), fontWeight = FontWeight.Bold)
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(suppliers, key = { it.id }) { supplier ->
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = supplierId == supplier.id,
                        onClick = { supplierId = supplier.id },
                        label = {
                            Text(
                                supplier.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            Text(tr("أضف أصنافاً"), fontWeight = FontWeight.Bold)
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = tr("ابحث بالاسم أو الباركود…")
            )
            filteredProducts.forEach { product ->
                val alreadyAdded = lines.any { it.productId == product.id }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            lines = if (alreadyAdded) {
                                lines.map { line ->
                                    if (line.productId == product.id) {
                                        val newQty = (line.quantity + 1)
                                            .coerceAtMost(1_000_000)
                                        line.copy(
                                            quantity = newQty,
                                            quantityText = newQty.toString()
                                        )
                                    } else {
                                        line
                                    }
                                }
                            } else {
                                lines + PurchaseLineDraft(
                                    productId = product.id,
                                    productName = product.name,
                                    quantity = 1,
                                    costText = MoneyMath.formatPlain(
                                        product.costMinor, currency.digits
                                    )
                                )
                            }
                        }
                        .heightIn(min = 56.dp)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InitialAvatar(product.name, size = 42.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            product.name,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            trf(
                                "المخزون الحالي %s",
                                cashierGrouped(product.stock)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = trf(
                            "إضافة %s", product.name
                        ),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            if (matchedProducts.size > filteredProducts.size) {
                Text(
                    trf(
                        "عرض أول %s منتج — ابحث بالاسم أو الباركود لعرض الباقي",
                        filteredProducts.size
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (filteredProducts.isEmpty()) {
                Text(
                    if (products.isEmpty()) {
                        tr("لا توجد منتجات بعد")
                    } else {
                        tr("لا توجد منتجات مطابقة")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (lines.isNotEmpty()) {
                HorizontalDivider()
                Text(tr("أصناف الاستلام"), fontWeight = FontWeight.Bold)
                lines.forEachIndexed { index, line ->
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    line.productName,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = {
                                        lines = lines.filterIndexed { i, _ ->
                                            i != index
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = trf(
                                            "حذف %s", line.productName
                                        ),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                QuantityStepper(
                                    quantity = line.quantity,
                                    onDecrease = {
                                        lines = lines.mapIndexed { i, item ->
                                            if (i == index) {
                                                val qty = (item.quantity - 1)
                                                    .coerceAtLeast(1)
                                                item.copy(
                                                    quantity = qty,
                                                    quantityText = qty.toString()
                                                )
                                            } else {
                                                item
                                            }
                                        }
                                    },
                                    onIncrease = {
                                        lines = lines.mapIndexed { i, item ->
                                            if (i == index) {
                                                val qty = (item.quantity + 1)
                                                    .coerceAtMost(1_000_000)
                                                item.copy(
                                                    quantity = qty,
                                                    quantityText = qty.toString()
                                                )
                                            } else {
                                                item
                                            }
                                        }
                                    }
                                )
                                // Typed quantity beside +/- with
                                // the same 1..1,000,000 validation.
                                AppTextField(
                                    value = line.quantityText,
                                    onValueChange = { value ->
                                        val clean = cashierLatinDigits(value)
                                            .filter { it.isDigit() }
                                        val parsed = clean.toIntOrNull()
                                        lines = lines.mapIndexed { i, item ->
                                            if (i == index) {
                                                item.copy(
                                                    quantityText = clean,
                                                    quantity = parsed
                                                        ?.coerceIn(1, 1_000_000)
                                                        ?: item.quantity
                                                )
                                            } else {
                                                item
                                            }
                                        }
                                    },
                                    label = tr("الكمية"),
                                    isError = line.quantityText.isBlank() ||
                                        (line.quantityText.toIntOrNull()
                                            ?: 0) !in 1..1_000_000,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier.width(96.dp)
                                )
                            }
                            AppTextField(
                                value = line.costText,
                                onValueChange = { value ->
                                    lines = lines.mapIndexed { i, item ->
                                        if (i == index) {
                                            item.copy(costText = value)
                                        } else {
                                            item
                                        }
                                    }
                                },
                                label = trf(
                                    "تكلفة الوحدة (%s)",
                                    currency.displaySymbol()
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            MoneyRow(
                                label = tr("إجمالي الصنف"),
                                minor = try {
                                    Math.multiplyExact(
                                        lineCosts[index] ?: 0L,
                                        line.quantity.toLong()
                                    )
                                } catch (e: ArithmeticException) {
                                    Long.MAX_VALUE
                                },
                                currency = currency
                            )
                        }
                    }
                }
            }

            HorizontalDivider()
            MoneyRow(
                label = tr("إجمالي المشتريات"),
                minor = totalMinor,
                currency = currency,
                bold = true,
                color = MaterialTheme.colorScheme.secondary
            )
            AppTextField(
                value = paidText,
                onValueChange = { paidText = it },
                label = trf("المدفوع الآن (%s)", currency.displaySymbol()),
                supportingText = tr("اتركه فارغاً أو صفراً إذا كان الشراء كله بالآجل"),
                leadingIcon = Icons.Filled.Payments,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )
            // Method for the on-the-spot paid amount only; the
            // remainder stays owed to the supplier either way.
            Text(tr("طريقة الدفع"), fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    shape = RoundedCornerShape(MzRadius.pill),
                    modifier = Modifier.heightIn(min = 48.dp),
                    selected = paidMethod != "transfer",
                    onClick = { paidMethod = "cash" },
                    label = { Text(tr("نقداً")) }
                )
                FilterChip(
                    shape = RoundedCornerShape(MzRadius.pill),
                    modifier = Modifier.heightIn(min = 48.dp),
                    selected = paidMethod == "transfer",
                    onClick = { paidMethod = "transfer" },
                    label = { Text(tr("تحويل")) }
                )
            }
            if (paidMinor != null && totalMinor > 0 &&
                paidMinor > totalMinor
            ) {
                Text(
                    tr("المدفوع أكبر من إجمالي المشتريات"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (paidMinor != null && totalMinor > 0) {
                MoneyRow(
                    label = tr("المتبقي مستحقاً للمورد"),
                    minor = totalMinor - paidMinor,
                    currency = currency,
                    bold = true,
                    color = if (totalMinor - paidMinor > 0) {
                        warningColor()
                    } else {
                        successColor()
                    }
                )
            }
            AppTextField(
                value = note,
                onValueChange = { note = it },
                label = tr("ملاحظة (اختياري)"),
                placeholder = tr("مثال: فاتورة المورد رقم 123"),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth()
            )
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = tr("إلغاء"),
                    onClick = onDismiss,
                    enabled = !saving,
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = tr("تأكيد الاستلام"),
                    icon = Icons.Filled.LocalShipping,
                    enabled = !saving,
                    loading = saving,
                    onClick = {
                        when {
                            supplierId == 0L ->
                                error = tr("اختر المورد أولاً")
                            lines.isEmpty() ->
                                error = tr("أضف صنفاً واحداً على الأقل")
                            lines.any {
                                (it.quantityText.toIntOrNull() ?: 0) !in 1..1_000_000
                            } -> error = tr("راجع كمية كل صنف")
                            lineCosts.any { it == null || it < 0L } ->
                                error = tr("راجع تكلفة كل صنف")
                            paidMinor == null || (paidMinor ?: 0L) < 0L ->
                                error = tr("المبلغ المدفوع غير صحيح")
                            (paidMinor ?: 0L) > totalMinor ->
                                error = tr(
                                    "المدفوع أكبر من إجمالي المشتريات"
                                )
                            else -> {
                                saving = true
                                error = null
                                onConfirm(
                                    supplierId,
                                    lines.mapIndexed { index, line ->
                                        PurchaseItem(
                                            productId = line.productId,
                                            productName = line.productName,
                                            costMinor = lineCosts[index] ?: 0L,
                                            quantity = line.quantity
                                        )
                                    },
                                    paidMinor ?: 0L,
                                    note.trim(),
                                    paidMethod
                                ) { success ->
                                    saving = false
                                    if (!success) {
                                        error = tr("تعذّر استلام المشتريات — حاول مجدداً")
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1.4f)
                )
            }
        }
    }
}
