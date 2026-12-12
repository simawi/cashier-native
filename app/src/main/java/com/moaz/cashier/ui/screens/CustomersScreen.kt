package com.moaz.cashier.ui.screens

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Payment
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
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
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.SearchField
import com.moaz.cashier.ui.components.SecondaryButton
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.theme.MzColors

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
    val uiMessage by viewModel.uiMessage.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val shopName by viewModel.shopName.collectAsState()
    val isManager = currentUser?.isManager == true

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CustomerFilter.ALL) }
    var showAdd by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<Customer?>(null) }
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
        uiMessage
    ) {
        value = customers.associate { customer ->
            customer.id to viewModel.customerDebt(customer.id)
        }
    }
    val totalDebtMinor = debts.values.sumOf { it.coerceAtLeast(0L) }
    val customersWithDebt = debts.values.count { it > 0 }
    val filtered = remember(customers, debts, query, filter) {
        customers.filter { customer ->
            val matchesQuery = query.isBlank() ||
                customer.name.contains(query, ignoreCase = true) ||
                customer.phone.contains(query) ||
                customer.note.contains(query, ignoreCase = true)
            val debt = debts[customer.id] ?: 0L
            val matchesFilter = when (filter) {
                CustomerFilter.ALL -> true
                CustomerFilter.WITH_DEBT -> debt > 0
                CustomerFilter.NO_DEBT -> debt <= 0
            }
            matchesQuery && matchesFilter
        }.sortedWith(
            compareByDescending<Customer> { debts[it.id] ?: 0L }
                .thenBy { it.name.lowercase() }
        )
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
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MzColors.Accent,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(tr("عميل جديد"))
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
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenHeader(
                    title = tr("العملاء والديون"),
                    subtitle = tr("متابعة أرصدة العملاء وتسجيل الدفعات"),
                    trailing = {
                        StatusPill(
                            text = trf("%s عميل", customers.size),
                            color = MzColors.Accent,
                            icon = Icons.Filled.People
                        )
                    }
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppCard(
                        modifier = Modifier.weight(1.25f),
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
                                    MzColors.Danger
                                } else {
                                    MzColors.Success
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
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (totalDebtMinor > 0) {
                                    MzColors.Danger
                                } else {
                                    MzColors.Success
                                }
                            )
                        }
                    }
                    AppCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(15.dp),
                        onClick = { filter = CustomerFilter.WITH_DEBT }
                    ) {
                        Column {
                            IconBadge(
                                icon = Icons.Filled.People,
                                color = MzColors.Warning,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                customersWithDebt.toString(),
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
                            label = trf("الكل (%s)", customers.size),
                            selected = filter == CustomerFilter.ALL,
                            onClick = { filter = CustomerFilter.ALL }
                        )
                    }
                    item {
                        CustomerFilterChip(
                            label = trf("لديهم دين (%s)", customersWithDebt),
                            selected = filter == CustomerFilter.WITH_DEBT,
                            onClick = { filter = CustomerFilter.WITH_DEBT }
                        )
                    }
                    item {
                        CustomerFilterChip(
                            label = trf("بدون دين (%s)", customers.size - customersWithDebt),
                            selected = filter == CustomerFilter.NO_DEBT,
                            onClick = { filter = CustomerFilter.NO_DEBT }
                        )
                    }
                }
            }

            if (customers.isEmpty()) {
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
            } else if (filtered.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.People,
                            title = tr("لا يوجد عملاء مطابقون"),
                            message = tr("غيّر كلمة البحث أو فلتر الديون المختار.")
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
                                val oldestCreditAt = sales
                                    .filter {
                                        it.customerId == entry.id &&
                                            it.creditMinor > 0 && !it.voided
                                    }
                                    .minOfOrNull { it.createdAt }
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
                                    onDelete = { toDelete = entry }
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
        AddCustomerSheet(
            onDismiss = { showAdd = false },
            onSave = { customer ->
                viewModel.saveCustomer(customer)
                viewModel.showMessage(tr("تمت إضافة العميل"))
                showAdd = false
            }
        )
    }

    paying?.let { customer ->
        RecordPaymentSheet(
            customer = customer,
            debtMinor = debts[customer.id] ?: 0L,
            currency = baseCurrency,
            onDismiss = { paying = null },
            onSave = { amountMinor ->
                viewModel.recordPayment(
                    Payment(customerId = customer.id, amountMinor = amountMinor)
                )
                paying = null
            }
        )
    }

    toDelete?.let { customer ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            icon = {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(MzColors.Danger.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MzColors.Danger
                    )
                }
            },
            title = { Text(tr("حذف العميل")) },
            text = {
                Text(
                    trf("هل تريد حذف \"%s\" نهائياً؟ ", customer.name) +
                        tr("راجع رصيد الدين قبل الحذف.")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCustomer(customer)
                        toDelete = null
                    }
                ) {
                    Text(tr("حذف نهائياً"), color = MzColors.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text(tr("إلغاء")) }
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
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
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
    onDelete: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
      Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialAvatar(customer.name, size = 54.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    customer.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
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
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (customer.note.isNotBlank()) {
                    Text(
                        customer.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (debtMinor > 0) {
                    StatusPill(
                        text = tr("عليه دين"),
                        color = MzColors.Danger,
                        icon = Icons.Filled.Payments
                    )
                } else {
                    StatusPill(
                        text = tr("لا يوجد دين"),
                        color = MzColors.Success,
                        icon = Icons.Filled.CheckCircle
                    )
                }
                if (debtMinor > 0 && debtAgeDays != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.History,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MzColors.Warning
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            when (debtAgeDays) {
                                0L -> tr("أقدم دين: اليوم")
                                1L -> tr("أقدم دين: من يوم")
                                else -> trf("أقدم دين: من %s يوم", debtAgeDays)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MzColors.Warning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    tr("الرصيد المستحق"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    debtMinor,
                    currency,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (debtMinor > 0) {
                        MzColors.Danger
                    } else {
                        MzColors.Success
                    }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (debtMinor > 0) {
                        TextButton(onClick = onPay) {
                            Icon(
                                Icons.Filled.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("تسجيل دفعة"))
                        }
                    }
                    if (isManager) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = trf("حذف %s", customer.name),
                                tint = MzColors.Danger
                            )
                        }
                    }
                }
            }
        }
        if (debtMinor > 0 && customer.phone.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    val digits = normalizeWhatsAppPhone(customer.phone)
                    if (digits.isNotBlank()) {
                        val message = trf(
                            "السلام عليكم %s، معاك %s. بنذكّرك بلطف إنو عندك رصيد مستحق قدره %s. شاكرين تعاملك معانا، ومتى ما يناسبك السداد مرحب بيك.",
                            customer.name,
                            shopName.ifBlank { tr("محلنا") },
                            MoneyMath.format(debtMinor, currency)
                        )
                        try {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(
                                        "https://wa.me/" + digits +
                                            "?text=" + android.net.Uri.encode(message)
                                    )
                                )
                            )
                        } catch (e: Exception) {
                            // No browser/WhatsApp to open the link; nothing is sent.
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(
                    Icons.Filled.Chat,
                    contentDescription = null,
                    tint = Color(0xFF128C7E)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(tr("واتساب تذكير"), color = Color(0xFF128C7E))
            }
        }
      }
    }
}

/** Digits-only international number for wa.me (local 0… becomes Sudan 249…). */
private fun normalizeWhatsAppPhone(phone: String): String {
    val digits = phone.filter { it.isDigit() }
    return if (digits.startsWith("0")) "249" + digits.drop(1) else digits
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCustomerSheet(
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetTitle(
                icon = Icons.Filled.PersonAdd,
                title = tr("إضافة عميل جديد"),
                subtitle = tr("بيانات العميل لمتابعة الدين والدفعات")
            )
            AppTextField(
                value = name,
                onValueChange = { name = it },
                label = tr("اسم العميل"),
                leadingIcon = Icons.Filled.Person,
                isError = error != null && name.isBlank()
            )
            AppTextField(
                value = phone,
                onValueChange = { phone = it },
                label = tr("رقم الهاتف"),
                leadingIcon = Icons.Filled.Phone,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )
            AppTextField(
                value = note,
                onValueChange = { note = it },
                label = tr("ملاحظة (اختياري)"),
                singleLine = false
            )
            error?.let { ErrorBanner(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = tr("إلغاء"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = tr("حفظ العميل"),
                    onClick = {
                        if (name.isBlank()) {
                            error = tr("اكتب اسم العميل")
                        } else {
                            onSave(
                                Customer(
                                    name = name.trim(),
                                    phone = phone.trim(),
                                    note = note.trim()
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.4f),
                    icon = Icons.Filled.Add
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordPaymentSheet(
    customer: Customer,
    debtMinor: Long,
    currency: CurrencyInfo,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var amount by remember(customer.id) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val amountMinor = MoneyMath.parse(amount, currency.digits) ?: 0L
    val remainingMinor = (debtMinor - amountMinor).coerceAtLeast(0L)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetTitle(
                icon = Icons.Filled.Payments,
                title = tr("تسجيل دفعة"),
                subtitle = customer.name
            )
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.58f),
                contentPadding = PaddingValues(15.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InitialAvatar(customer.name, size = 48.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("الدين الحالي"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MoneyText(
                            debtMinor,
                            currency,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MzColors.Danger
                        )
                    }
                }
            }
            AppTextField(
                value = amount,
                onValueChange = { amount = it },
                label = trf("مبلغ الدفعة (%s)", currency.symbol),
                leadingIcon = Icons.Filled.Payments,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                ),
                isError = error != null
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = amountMinor == debtMinor && amount.isNotBlank(),
                    onClick = {
                        amount = MoneyMath.formatPlain(debtMinor, currency.digits)
                    },
                    label = { Text(tr("سداد كامل الدين")) }
                )
                FilterChip(
                    selected = amountMinor == debtMinor / 2 && amount.isNotBlank(),
                    onClick = {
                        amount = MoneyMath.formatPlain(debtMinor / 2, currency.digits)
                    },
                    label = { Text(tr("نصف الدين")) }
                )
            }
            if (amount.isNotBlank() && amountMinor > 0) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (remainingMinor == 0L) {
                        MzColors.Success.copy(alpha = 0.12f)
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
                            color = if (remainingMinor == 0L) {
                                MzColors.Success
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
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = tr("حفظ الدفعة"),
                    onClick = {
                        val valueMinor = MoneyMath.parse(amount, currency.digits)
                        if (valueMinor == null || valueMinor <= 0) {
                            error = tr("أدخل مبلغاً صحيحاً أكبر من صفر")
                        } else {
                            onSave(valueMinor)
                        }
                    },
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
        IconBadge(icon = icon, color = MzColors.Accent, size = 48.dp, iconSize = 25.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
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
