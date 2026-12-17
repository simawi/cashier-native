package com.moaz.cashier.ui.screens

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.displaySymbol
import com.moaz.cashier.ui.trf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Payment
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.AdaptiveMaxWidth
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.CompactActionFab
import com.moaz.cashier.ui.components.EditorSheet
import com.moaz.cashier.ui.components.AppTextField
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.InitialAvatar
import com.moaz.cashier.ui.components.LoadingSkeleton
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.SearchField
import com.moaz.cashier.ui.components.SecondaryButton
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.rememberIsCompact
import com.moaz.cashier.ui.rememberIsExpanded
import com.moaz.cashier.ui.components.readableSemanticColor
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzRadius
import java.util.Locale
import kotlinx.coroutines.delay

private enum class CustomerFilter { ALL, WITH_DEBT, NO_DEBT }

/** Customers and debts with search, balances and quick payment entry. */
@Composable
fun CustomersScreen(
    viewModel: CashierViewModel,
    openAddSignal: Int = 0,
    onOpenAddConsumed: () -> Unit = {}
) {
    val customers by viewModel.customers.collectAsState()
    val sales by viewModel.sales.collectAsState()
    val customerPayments by viewModel.customerPayments.collectAsState()
    val returns by viewModel.returns.collectAsState()
    val uiMessage by viewModel.uiMessage.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val shopName by viewModel.shopName.collectAsState()
    val isManager = currentUser?.isManager == true

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CustomerFilter.ALL) }
    var showAdd by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<Customer?>(null) }
    var editing by remember { mutableStateOf<Customer?>(null) }
    var toDelete by remember { mutableStateOf<Customer?>(null) }

    LaunchedEffect(openAddSignal) {
        if (openAddSignal > 0) {
            showAdd = true
            onOpenAddConsumed()
        }
    }

    val debts by produceState(
        initialValue = emptyMap<Long, Long>(),
        customers,
        sales,
        customerPayments,
        returns,
        uiMessage
    ) {
        value = customers.associate { customer ->
            customer.id to viewModel.customerDebt(customer.id)
        }
    }
    val totalDebtMinor = debts.values.sumOf { it.coerceAtLeast(0L) }
    val customersWithDebt = debts.values.count { it > 0 }
    // Search ignores Arabic letter variants (أ/ا, ة/ه, ي/ى), diacritics,
    // extra spaces and Arabic-Indic digits, and matches phone numbers by
    // digits so 09…, +249… and spaced numbers all find the same customer.
    val normalizedQuery = remember(query) { cashierSearchNormalize(query) }
    val queryDigits = remember(query) { cashierSearchDigits(query) }
    val queryFiltered = remember(customers, normalizedQuery, queryDigits) {
        if (normalizedQuery.isEmpty()) {
            customers
        } else {
            customers.filter { customer ->
                cashierSearchNormalize(customer.name)
                    .contains(normalizedQuery) ||
                    cashierSearchNormalize(customer.note)
                        .contains(normalizedQuery) ||
                    cashierPhoneMatches(customer.phone, queryDigits)
            }
        }
    }
    // Chip counts describe the current search, not the whole shop, so
    // they always add up to what tapping the chip will show.
    val queryWithDebt = queryFiltered.count { (debts[it.id] ?: 0L) > 0 }
    val filtered = remember(queryFiltered, debts, filter) {
        queryFiltered.filter { customer ->
            val debt = debts[customer.id] ?: 0L
            when (filter) {
                CustomerFilter.ALL -> true
                CustomerFilter.WITH_DEBT -> debt > 0
                CustomerFilter.NO_DEBT -> debt <= 0
            }
        }.sortedWith(
            compareByDescending<Customer> { debts[it.id] ?: 0L }
                .thenBy { it.name.lowercase() }
        )
    }
    val searchOrFilterActive =
        query.isNotBlank() || filter != CustomerFilter.ALL
    // The Room flow starts empty while loading; do not flash the
    // "no customers yet" state (or the FAB) before the first emission
    // has had a chance to arrive.
    var initialLoadDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(600)
        initialLoadDone = true
    }

    // Adaptive layout (v1.7.0): Compact keeps the single-column list;
    // Medium/Expanded flow the same cards into a multi-column grid.
    val isCompactWidth = rememberIsCompact()
    val isExpandedWidth = rememberIsExpanded()
    val listColumns = when {
        isExpandedWidth -> 2
        isCompactWidth -> 1
        else -> 2
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (filtered.isNotEmpty()) {
            CompactActionFab(
                text = tr("عميل جديد"),
                icon = Icons.Filled.PersonAdd,
                onClick = { showAdd = true }
            )
            }
        }
    ) { padding ->
        AdaptiveMaxWidth(maxWidth = 1100.dp) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 84.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenHeader(
                    title = tr("العملاء والديون"),
                    subtitle = tr("متابعة أرصدة العملاء وتسجيل الدفعات"),
                    trailing = {
                        StatusPill(
                            text = trf("%s عميل", cashierGrouped(customers.size)),
                            color = cashierAccentTextColor(),
                            icon = Icons.Filled.People
                        )
                    }
                )
            }
            item {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppCard(
                        modifier = Modifier.weight(1.25f).fillMaxHeight(),
                        containerColor = if (totalDebtMinor > 0) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.62f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentPadding = PaddingValues(15.dp)
                    ) {
                        Column {
                            IconBadge(
                                icon = Icons.Filled.Payments,
                                color = if (totalDebtMinor > 0) {
                                    cashierDangerColor()
                                } else {
                                    cashierSuccessColor()
                                },
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                tr("إجمالي الديون المستحقة"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MoneyText(
                                totalDebtMinor,
                                baseCurrency,
                                maxLines = 2,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (totalDebtMinor > 0) {
                                    cashierDangerColor()
                                } else {
                                    cashierSuccessColor()
                                }
                            )
                        }
                    }
                    AppCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentPadding = PaddingValues(15.dp),
                        onClick = {
                            filter = if (filter == CustomerFilter.WITH_DEBT) {
                                CustomerFilter.ALL
                            } else {
                                CustomerFilter.WITH_DEBT
                            }
                        }
                    ) {
                        Column {
                            IconBadge(
                                icon = Icons.Filled.People,
                                color = cashierWarningColor(),
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                cashierGrouped(customersWithDebt),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFeatureSettings = "tnum"
                                )
                            )
                            Text(
                                tr("عميل لديه دين"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = tr("ابحث باسم العميل أو رقم الهاتف…")
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        CustomerFilterChip(
                            label = trf("الكل (%s)", cashierGrouped(queryFiltered.size)),
                            selected = filter == CustomerFilter.ALL,
                            onClick = { filter = CustomerFilter.ALL }
                        )
                    }
                    item {
                        CustomerFilterChip(
                            label = trf("لديهم دين (%s)", cashierGrouped(queryWithDebt)),
                            selected = filter == CustomerFilter.WITH_DEBT,
                            onClick = { filter = CustomerFilter.WITH_DEBT }
                        )
                    }
                    item {
                        CustomerFilterChip(
                            label = trf(
                                "بدون دين (%s)",
                                cashierGrouped(queryFiltered.size - queryWithDebt)
                            ),
                            selected = filter == CustomerFilter.NO_DEBT,
                            onClick = { filter = CustomerFilter.NO_DEBT }
                        )
                    }
                }
                if (searchOrFilterActive) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        trf(
                            "النتائج المعروضة: %s",
                            cashierGrouped(filtered.size)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (filtered.isEmpty() && searchOrFilterActive) {
                // Searching/filtering must never claim there are no
                // customers at all; offer one tap back to the full list.
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.People,
                            title = if (query.isNotBlank()) {
                                tr("لا توجد نتائج للبحث")
                            } else {
                                tr("لا توجد نتائج مطابقة")
                            },
                            message = if (query.isNotBlank()) {
                                tr("جرّب كلمة بحث مختلفة.")
                            } else {
                                tr("غيّر كلمة البحث أو فلتر الديون المختار.")
                            },
                            actionLabel = tr("عرض الكل"),
                            onAction = {
                                query = ""
                                filter = CustomerFilter.ALL
                            }
                        )
                    }
                }
            } else if (customers.isEmpty() && !initialLoadDone) {
                item { LoadingSkeleton(height = 220.dp) }
            } else if (customers.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.People,
                            title = tr("لا يوجد عملاء بعد"),
                            message = tr("أضف أول عميل لمتابعة مشترياته وديونه ودفعاته."),
                            actionLabel = tr("إضافة عميل"),
                            onAction = { showAdd = true }
                        )
                    }
                }
            } else {
                items(
                    filtered.chunked(listColumns),
                    key = { row -> row.first().id }
                ) { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        row.forEach { entry ->
                            Box(modifier = Modifier.weight(1f)) {
                                // FIFO: payments and debt returns
                                // settle the oldest credit first, so
                                // age is of the oldest UNPAID part.
                                val oldestCreditAt = run {
                                    var settled = customerPayments
                                        .filter { it.customerId == entry.id }
                                        .sumOf { it.amountMinor } +
                                        returns.filter {
                                            it.customerId == entry.id &&
                                                it.refundMethod == "debt"
                                        }.sumOf { it.totalMinor }
                                    var oldest: Long? = null
                                    for (sale in sales.filter {
                                        it.customerId == entry.id &&
                                            it.creditMinor > 0 && !it.voided
                                    }.sortedBy { it.createdAt }) {
                                        if (settled >= sale.creditMinor) {
                                            settled -= sale.creditMinor
                                        } else {
                                            oldest = sale.createdAt
                                            break
                                        }
                                    }
                                    oldest
                                }
                                CustomerCard(
                                    customer = entry,
                                    debtMinor = debts[entry.id] ?: 0L,
                                    currency = baseCurrency,
                                    isManager = isManager,
                                    shopName = shopName,
                                    debtAgeDays = oldestCreditAt?.let {
                                        ((System.currentTimeMillis() - it) / 86_400_000L)
                                            .coerceAtLeast(0L)
                                    },
                                    onPay = { paying = entry },
                                    onEdit = { editing = entry },
                                    onDelete = { toDelete = entry },
                                    onMessage = viewModel::showMessage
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

    if (showAdd) {
        CustomerEditorSheet(
            initial = null,
            onDismiss = { showAdd = false },
            onSave = { customer, onResult ->
                // Close + success only after the save is confirmed.
                viewModel.saveCustomer(customer) { id ->
                    onResult(id > 0L)
                    if (id > 0L) {
                        viewModel.showMessage(tr("تمت إضافة العميل"))
                        showAdd = false
                    }
                }
            }
        )
    }

    editing?.let { customer ->
        CustomerEditorSheet(
            initial = customer,
            onDismiss = { editing = null },
            onSave = { updated, onResult ->
                viewModel.saveCustomer(updated) { id ->
                    onResult(id > 0L)
                    if (id > 0L) {
                        viewModel.showMessage(tr("تم حفظ تعديلات العميل"))
                        editing = null
                    }
                }
            }
        )
    }

    paying?.let { customer ->
        RecordPaymentSheet(
            customer = customer,
            debtMinor = debts[customer.id] ?: 0L,
            currency = baseCurrency,
            onDismiss = { paying = null },
            onSave = { amountMinor, method, onResult ->
                // Do not close optimistically: the sheet closes via
                // onResult(true) only after the ViewModel confirms
                // the payment (incl. overpayment-as-credit) saved.
                viewModel.recordPayment(
                    Payment(
                        customerId = customer.id,
                        amountMinor = amountMinor,
                        method = method
                    )
                ) { success -> onResult(success) }
            }
        )
    }

    toDelete?.let { customer ->
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { toDelete = null },
            icon = {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(cashierDangerColor().copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = cashierDangerColor()
                    )
                }
            },
            title = { Text(tr("حذف العميل")) },
            text = {
                val balance = debts[customer.id] ?: 0L
                Text(
                    trf("هل تريد حذف \"%s\" نهائياً؟ ", customer.name) +
                        when {
                            balance > 0L -> trf(
                                "عليه دين مستحق (%s) ولن يتم الحذف حتى يُسدَّد.",
                                MoneyMath.format(balance, baseCurrency)
                            )
                            balance < 0L -> trf(
                                "له رصيد دائن لصالحه (%s) ولن يتم الحذف حتى يُسوّى حتى لا يضيع.",
                                MoneyMath.format(-balance, baseCurrency)
                            )
                            else -> tr("راجع رصيد الدين قبل الحذف.")
                        }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCustomer(customer) { success ->
                            if (success) toDelete = null
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("حذف نهائياً"), color = cashierDangerColor())
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { toDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(tr("إلغاء")) }
            }
        )
    }
}

@Composable
private fun CustomerFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        shape = RoundedCornerShape(MzRadius.pill),
        selected = selected,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        label = {
            Text(
                label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 200.dp)
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = MzColors.Accent
        )
    )
}

@Composable
private fun CustomerCard(
    customer: Customer,
    debtMinor: Long,
    currency: CurrencyInfo,
    isManager: Boolean,
    shopName: String,
    debtAgeDays: Long?,
    onPay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // A negative balance means the customer overpaid; show it as credit
    // in their favour instead of a confusing negative "debt".
    val inCredit = debtMinor < 0
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
        onClick = if (isManager) onEdit else null
    ) {
      Column {
        Row(verticalAlignment = Alignment.Top) {
            InitialAvatar(customer.name, size = 42.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    customer.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (customer.phone.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Phone,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            customer.phone,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDirection = TextDirection.Ltr
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (customer.note.isNotBlank()) {
                    Text(
                        customer.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            // Edit/delete live on the loyalty row below: beside
            // the avatar they squeezed the name/phone column to
            // ~100dp on narrow phones.
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (inCredit) {
                        tr("رصيد لصالح العميل")
                    } else {
                        tr("الرصيد المستحق")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    if (inCredit) -debtMinor else debtMinor,
                    currency,
                    maxLines = 2,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (debtMinor > 0) {
                        cashierDangerColor()
                    } else {
                        cashierSuccessColor()
                    }
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (debtMinor > 0) {
                StatusPill(
                    modifier = Modifier.widthIn(max = 160.dp),
                    text = tr("عليه دين"),
                    color = cashierDangerColor(),
                    icon = Icons.Filled.Payments
                )
            } else if (inCredit) {
                StatusPill(
                    modifier = Modifier.widthIn(max = 160.dp),
                    text = tr("رصيد لصالح العميل"),
                    color = cashierSuccessColor(),
                    icon = Icons.Filled.CheckCircle
                )
            } else {
                StatusPill(
                    modifier = Modifier.widthIn(max = 160.dp),
                    text = tr("لا يوجد دين"),
                    color = cashierSuccessColor(),
                    icon = Icons.Filled.CheckCircle
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Stars,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = cashierAccentTextColor()
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                trf(
                    "نقاط الولاء: %s نقطة",
                    cashierGrouped(customer.loyaltyPoints)
                ),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (isManager) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = trf(
                            "تعديل %s", customer.name
                        ),
                        tint = cashierAccentTextColor()
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = trf(
                            "حذف %s", customer.name
                        ),
                        tint = cashierDangerColor()
                    )
                }
            }
        }
        if (debtMinor > 0 && debtAgeDays != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.History,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = cashierWarningColor()
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    when (debtAgeDays) {
                        0L -> tr("أقدم دين: اليوم")
                        1L -> tr("أقدم دين: من يوم")
                        else -> trf(
                            "أقدم دين: من %s يوم",
                            cashierGrouped(debtAgeDays)
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = cashierWarningColor(),
                    fontWeight = FontWeight.Bold
                )
            }
        }
        // Always available: with no debt this records an advance
        // payment that stays as credit in the customer's favour.
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onPay,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(
                Icons.Filled.Payments,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                if (debtMinor > 0) {
                    tr("تسجيل دفعة")
                } else {
                    tr("تسجيل دفعة مقدّمة")
                },
                maxLines = 1
            )
        }
        if (debtMinor > 0 && customer.phone.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val digits = normalizeWhatsAppPhone(customer.phone)
                    if (digits.length !in 10..15) {
                        onMessage(tr("رقم الهاتف غير صالح لواتساب — راجعه أولاً"))
                    } else {
                        val message = trf(
                            "السلام عليكم %s، معك %s. نذكّرك بلطف بأن لديك رصيداً مستحقاً قدره %s. نشكر تعاملك معنا، ويسعدنا استلام السداد في الوقت المناسب لك.",
                            customer.name,
                            com.moaz.cashier.ui.displayShopName(shopName).ifBlank { tr("محلنا") },
                            MoneyMath.format(debtMinor, currency)
                        )
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(
                                        "https://wa.me/" + digits +
                                            "?text=" + android.net.Uri.encode(message)
                                    )
                                )
                            )
                        }.onFailure {
                            // No browser/WhatsApp to open the link;
                            // nothing is sent.
                            onMessage(
                                if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                    "تعذّر فتح واتساب — لم يتم إرسال التذكير"
                                } else {
                                    "Could not open WhatsApp — the reminder was not sent"
                                }
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(
                    Icons.Filled.Chat,
                    contentDescription = null,
                    tint = cashierWhatsAppColor()
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    tr("واتساب تذكير"),
                    color = cashierWhatsAppColor(),
                    maxLines = 1
                )
            }
        }
      }
    }
}

/** Digits-only international number for wa.me (local 0… becomes Sudan 249…). */
private fun normalizeWhatsAppPhone(phone: String): String {
    // Arabic-Indic digits to Latin, drop international 00 prefix.
    val latin = phone.map { ch ->
        when (ch) {
            in '٠'..'٩' -> '0' + (ch - '٠')
            in '۰'..'۹' -> '0' + (ch - '۰')
            else -> ch
        }
    }.joinToString("")
    var digits = latin.filter { it.isDigit() }
    if (digits.startsWith("00")) digits = digits.drop(2)
    // Sudanese mobile without the leading 0 (9xxxxxxxx).
    if (digits.length == 9 && digits.startsWith("9"))
        digits = "249" + digits
    return if (digits.startsWith("0")) "249" + digits.drop(1) else digits
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerEditorSheet(
    initial: Customer?,
    onDismiss: () -> Unit,
    onSave: (Customer, (Boolean) -> Unit) -> Unit
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var phone by remember(initial?.id) { mutableStateOf(initial?.phone ?: "") }
    var note by remember(initial?.id) { mutableStateOf(initial?.note ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    EditorSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        footer = {
        error?.let { ErrorBanner(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(
                text = tr("إلغاء"),
                onClick = onDismiss,
                enabled = !saving,
                modifier = Modifier.weight(1f)
            )
            PrimaryButton(
                text = if (initial == null) tr("حفظ العميل") else tr("حفظ التعديلات"),
                enabled = !saving,
                loading = saving,
                onClick = {
                    if (name.isBlank()) {
                        error = tr("اكتب اسم العميل")
                    } else if (!saving) {
                        saving = true
                        onSave(
                            Customer(
                                id = initial?.id ?: 0L,
                                name = name.trim(),
                                phone = phone.trim(),
                                note = note.trim(),
                                // Editing details must never wipe
                                // the loyalty balance.
                                loyaltyPoints =
                                    initial?.loyaltyPoints ?: 0L
                            )
                        ) { success ->
                            saving = false
                            if (!success) {
                                error = tr("تعذّر حفظ العميل — حاول مجدداً")
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1.4f),
                icon = Icons.Filled.Add
            )
        }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetTitle(
                icon = if (initial == null) {
                    Icons.Filled.PersonAdd
                } else {
                    Icons.Filled.Edit
                },
                title = if (initial == null) {
                    tr("إضافة عميل جديد")
                } else {
                    tr("تعديل بيانات العميل")
                },
                subtitle = tr("بيانات العميل لمتابعة الدين والدفعات")
            )
            AppTextField(
                value = name,
                onValueChange = { name = it },
                label = tr("اسم العميل"),
                leadingIcon = Icons.Filled.Person,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                isError = error != null && name.isBlank()
            )
            AppTextField(
                value = phone,
                onValueChange = { value ->
                    phone = cashierLatinDigits(value).filter { ch ->
                        ch.isDigit() || ch == '+' || ch == ' ' || ch == '-'
                    }
                },
                label = tr("رقم الهاتف"),
                leadingIcon = Icons.Filled.Phone,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    autoCorrect = false,
                    imeAction = ImeAction.Next
                )
            )
            AppTextField(
                value = note,
                onValueChange = { note = it },
                label = tr("ملاحظة (اختياري)"),
                singleLine = false
            )
            if (initial != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Stars,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = cashierAccentTextColor()
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        trf(
                            "نقاط الولاء: %s نقطة",
                            cashierGrouped(initial.loyaltyPoints)
                        ),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            error?.let { ErrorBanner(it) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecordPaymentSheet(
    customer: Customer,
    debtMinor: Long,
    currency: CurrencyInfo,
    onDismiss: () -> Unit,
    onSave: (
        amountMinor: Long,
        method: String,
        onResult: (Boolean) -> Unit
    ) -> Unit
) {
    var amount by remember(customer.id) { mutableStateOf("") }
    var method by remember(customer.id) { mutableStateOf("cash") }
    var saving by remember(customer.id) { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val amountMinor = MoneyMath.parse(amount, currency.digits) ?: 0L
    val remainingMinor = (debtMinor - amountMinor).coerceAtLeast(0L)
    // Signed balance: negative debt = credit in customer's favour.
    val inCredit = debtMinor < 0L
    val creditAfterMinor = amountMinor - debtMinor

    EditorSheet(
        onDismissRequest = { if (!saving) onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetTitle(
                icon = Icons.Filled.Payments,
                title = tr("تسجيل دفعة"),
                subtitle = customer.name
            )
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (debtMinor > 0L) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.58f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f)
                },
                contentPadding = PaddingValues(15.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InitialAvatar(customer.name, size = 42.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            when {
                                inCredit -> tr("رصيد لصالح العميل")
                                debtMinor > 0L -> tr("الدين الحالي")
                                else -> tr("لا يوجد دين — دفعة مقدّمة")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MoneyText(
                            if (inCredit) -debtMinor else debtMinor,
                            currency,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (debtMinor > 0L) {
                                cashierDangerColor()
                            } else {
                                cashierSuccessColor()
                            },
                            maxLines = 2
                        )
                    }
                }
            }
            AppTextField(
                value = amount,
                onValueChange = { amount = cashierMoneyInput(it) },
                label = trf("مبلغ الدفعة (%s)", currency.displaySymbol()),
                leadingIcon = Icons.Filled.Payments,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    autoCorrect = false,
                    imeAction = ImeAction.Done
                ),
                isError = error != null
            )
            Text(
                tr("طريقة الدفع"),
                fontWeight = FontWeight.Bold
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
            }
            if (debtMinor > 0L) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    shape = RoundedCornerShape(MzRadius.pill),
                    modifier = Modifier.heightIn(min = 48.dp),
                    selected = amountMinor == debtMinor && amount.isNotBlank(),
                    onClick = {
                        amount = MoneyMath.formatPlain(debtMinor, currency.digits)
                    },
                    label = { Text(tr("سداد كامل الدين")) }
                )
                if (debtMinor >= 2) {
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = amountMinor == debtMinor / 2 &&
                            amount.isNotBlank(),
                        onClick = {
                            amount = MoneyMath.formatPlain(
                                debtMinor / 2,
                                currency.digits
                            )
                        },
                        label = { Text(tr("نصف الدين")) }
                    )
                }
            }
            }
            if (amount.isNotBlank() && amountMinor > 0L && debtMinor <= 0L) {
                Surface(
                    shape = RoundedCornerShape(MzRadius.md),
                    color = cashierSuccessColor().copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr("سيصبح رصيد العميل الدائن"),
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold
                        )
                        MoneyText(
                            creditAfterMinor,
                            currency,
                            maxLines = 2,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(max = 170.dp),
                            color = cashierSuccessColor()
                        )
                    }
                }
            } else if (amount.isNotBlank() && amountMinor > debtMinor) {
                Surface(
                    shape = RoundedCornerShape(MzRadius.md),
                    color = cashierWarningColor().copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        tr("المبلغ أكبر من الدين الحالي، والزيادة ستبقى رصيداً لصالح العميل."),
                        modifier = Modifier.padding(14.dp),
                        color = cashierWarningColor(),
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (amount.isNotBlank() && amountMinor > 0) {
                Surface(
                    shape = RoundedCornerShape(MzRadius.md),
                    color = if (remainingMinor == 0L) {
                        cashierSuccessColor().copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (remainingMinor == 0L) {
                                tr("سيُسدد الدين بالكامل")
                            } else {
                                tr("المتبقي بعد الدفعة")
                            },
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold
                        )
                        MoneyText(
                            remainingMinor,
                            currency,
                            maxLines = 2,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .widthIn(max = 170.dp),
                            color = if (remainingMinor == 0L) {
                                cashierSuccessColor()
                            } else {
                                Color.Unspecified
                            }
                        )
                    }
                }
            }
            error?.let { ErrorBanner(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = tr("إلغاء"),
                    onClick = onDismiss,
                    enabled = !saving,
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = tr("حفظ الدفعة"),
                    onClick = {
                        val valueMinor = MoneyMath.parse(amount, currency.digits)
                        if (valueMinor == null || valueMinor <= 0) {
                            error = tr("أدخل مبلغاً صحيحاً أكبر من صفر")
                        } else if (!saving) {
                            // Overpayment is allowed: the excess stays
                            // as credit for the customer (see warning
                            // above). Close only on confirmed success.
                            saving = true
                            error = null
                            onSave(valueMinor, method) { success ->
                                saving = false
                                if (success) onDismiss()
                            }
                        }
                    },
                    enabled = !saving,
                    loading = saving,
                    modifier = Modifier.weight(1.4f),
                    icon = Icons.Filled.CheckCircle
                )
            }
        }
    }
}

@Composable
private fun SheetTitle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon = icon, color = cashierAccentTextColor(), size = 40.dp, iconSize = 20.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(MzRadius.sm),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            message,
            modifier = Modifier.padding(12.dp),
            fontWeight = FontWeight.Bold
        )
    }
}

// ---------------------------------------------------------------------------
// Shared search / formatting / semantic-color helpers for the list screens
// (Customers, Products, Expenses live in this package).
// ---------------------------------------------------------------------------

/**
 * Normalizes text for search: trims and collapses spaces, lowercases,
 * folds Arabic letter variants (أ إ آ -> ا, ة -> ه, ى -> ي, ؤ -> و,
 * ئ -> ي), strips diacritics/tatweel and converts Arabic-Indic digits
 * to Latin digits, so typing the name the way it sounds still matches.
 */
internal fun cashierSearchNormalize(text: String): String {
    val builder = StringBuilder()
    var lastWasSpace = true
    for (raw in text) {
        val ch = when (raw) {
            in '\u0660'..'\u0669' -> '0' + (raw - '\u0660')
            in '\u06F0'..'\u06F9' -> '0' + (raw - '\u06F0')
            'أ', 'إ', 'آ', 'ٱ' -> 'ا'
            'ة' -> 'ه'
            'ى', 'ئ' -> 'ي'
            'ؤ' -> 'و'
            else -> raw
        }
        when {
            ch in '\u064B'..'\u0652' || ch == '\u0670' || ch == 'ـ' -> Unit
            ch.isWhitespace() -> {
                if (!lastWasSpace) builder.append(' ')
                lastWasSpace = true
            }
            else -> {
                builder.append(ch.lowercaseChar())
                lastWasSpace = false
            }
        }
    }
    return builder.toString().trim()
}

/** Digits of [text] as Latin digits only (for phone/barcode search). */
internal fun cashierSearchDigits(text: String): String =
    cashierLatinDigits(text).filter { it.isDigit() }

/** Converts Arabic-Indic digits to Latin digits, leaving the rest. */
internal fun cashierLatinDigits(text: String): String =
    text.map { ch ->
        when (ch) {
            in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
            in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
            else -> ch
        }
    }.joinToString("")

/**
 * Phone search by digits: local (09…), international (+249…) and spaced
 * forms of the same number all match each other.
 */
internal fun cashierPhoneMatches(phone: String, queryDigits: String): Boolean {
    if (queryDigits.isEmpty()) return false
    fun core(digits: String): String = when {
        digits.startsWith("249") && digits.length > 3 -> digits.drop(3)
        digits.startsWith("0") -> digits.drop(1)
        else -> digits
    }
    val phoneDigits = cashierSearchDigits(phone)
    if (phoneDigits.isEmpty()) return false
    val queryCore = core(queryDigits)
    return phoneDigits.contains(queryDigits) ||
        (queryCore.length >= 3 && core(phoneDigits).contains(queryCore))
}

/** Barcode search ignoring spaces/dashes and digit script. */
internal fun cashierBarcodeMatches(barcode: String, query: String): Boolean {
    fun compact(value: String): String =
        cashierSearchNormalize(value).filter { it.isLetterOrDigit() }
    val needle = compact(query)
    return needle.isNotEmpty() && compact(barcode).contains(needle)
}

/** Keeps only characters MoneyMath.parse understands in a money field. */
internal fun cashierMoneyInput(value: String): String =
    cashierLatinDigits(value).filter { ch ->
        ch.isDigit() || ch == '.' || ch == ',' || ch == '٫' ||
            ch == '٬' || ch == ' '
    }

/** Whole-number input: Latin digits only (stock, thresholds, codes). */
internal fun cashierWholeNumberInput(value: String): String =
    cashierSearchDigits(value)

/** Grouped count for pills/chips/summaries (1,234 instead of 1234). */
internal fun cashierGrouped(value: Long): String =
    String.format(Locale.US, "%,d", value)

internal fun cashierGrouped(value: Int): String =
    cashierGrouped(value.toLong())

/*
 * Semantic text colors that stay readable on the black dark theme.
 * The fixed MzColors values are tuned for light surfaces and fall below
 * readable contrast for small text on dark cards, so dark mode uses the
 * brighter 300/400-level equivalents. Dark is detected from the actual
 * theme background, so the manual light/dark setting is respected.
 */
@Composable
internal fun cashierDangerColor(): Color =
    readableSemanticColor(MzColors.Danger)

@Composable
internal fun cashierWarningColor(): Color =
    readableSemanticColor(MzColors.Warning)

@Composable
internal fun cashierSuccessColor(): Color =
    readableSemanticColor(MzColors.Success)

@Composable
internal fun cashierAccentTextColor(): Color =
    MaterialTheme.colorScheme.primary

@Composable
internal fun cashierOrangeColor(): Color =
    readableSemanticColor(MzColors.Warning)

@Composable
internal fun cashierWhatsAppColor(): Color =
    readableSemanticColor(MzColors.Success)
