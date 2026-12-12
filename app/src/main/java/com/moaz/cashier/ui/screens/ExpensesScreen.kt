package com.moaz.cashier.ui.screens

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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.moaz.cashier.data.Expense
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.AppTextField
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.SearchField
import com.moaz.cashier.ui.components.SecondaryButton
import com.moaz.cashier.ui.components.StatCard
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.theme.MzColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Expenses — manager only, with today/month totals and category filters. */
@Composable
fun ExpensesScreen(
    viewModel: CashierViewModel,
    openAddSignal: Int = 0,
    onOpenAddConsumed: () -> Unit = {}
) {
    val currentUser by viewModel.currentUser.collectAsState()
    if (currentUser?.isManager != true) {
        EmptyState(
            icon = Icons.Filled.Lock,
            title = "المصروفات للمدير فقط",
            message = "هذه الشاشة غير متاحة لحساب الموظف."
        )
        return
    }

    val expenses by viewModel.expenses.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Expense?>(null) }

    LaunchedEffect(openAddSignal) {
        if (openAddSignal > 0) {
            showAdd = true
            onOpenAddConsumed()
        }
    }

    val categories = remember(expenses) {
        expenses.map { it.category.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    LaunchedEffect(categories) {
        if (selectedCategory != null && selectedCategory !in categories) {
            selectedCategory = null
        }
    }
    val todayTotalMinor = expenses
        .filter { it.createdAt >= startOfDay() }
        .sumOf { it.amountMinor }
    val monthTotalMinor = expenses
        .filter { it.createdAt >= startOfMonth() }
        .sumOf { it.amountMinor }
    val filtered = remember(expenses, query, selectedCategory) {
        expenses.filter { expense ->
            val matchesQuery = query.isBlank() ||
                expense.title.contains(query, ignoreCase = true) ||
                expense.category.contains(query, ignoreCase = true) ||
                expense.note.contains(query, ignoreCase = true)
            val matchesCategory = selectedCategory == null ||
                expense.category.trim() == selectedCategory
            matchesQuery && matchesCategory
        }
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
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("مصروف جديد")
            }
        }
    ) { padding ->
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
                    title = "المصروفات",
                    subtitle = "تسجيل ومتابعة مصروفات تشغيل المحل",
                    trailing = {
                        StatusPill(
                            text = "${expenses.size} مصروف",
                            color = Color(0xFFEA580C),
                            icon = Icons.Filled.ReceiptLong
                        )
                    }
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        label = "مصروفات اليوم",
                        minor = todayTotalMinor,
                        currency = baseCurrency,
                        icon = Icons.Filled.Today,
                        color = Color(0xFFEA580C),
                        subtitle = "منذ بداية اليوم",
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "مصروفات الشهر",
                        minor = monthTotalMinor,
                        currency = baseCurrency,
                        icon = Icons.Filled.CalendarMonth,
                        color = MzColors.Primary,
                        subtitle = "منذ بداية الشهر",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "ابحث في المصروفات أو الفئات…"
                )
                if (categories.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            ExpenseCategoryChip(
                                label = "كل الفئات",
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null }
                            )
                        }
                        items(categories, key = { it }) { category ->
                            ExpenseCategoryChip(
                                label = category,
                                selected = selectedCategory == category,
                                onClick = {
                                    selectedCategory =
                                        if (selectedCategory == category) {
                                            null
                                        } else {
                                            category
                                        }
                                }
                            )
                        }
                    }
                }
            }

            if (expenses.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.ReceiptLong,
                            title = "لا توجد مصروفات بعد",
                            message = "سجّل أول مصروف لمتابعة تكاليف تشغيل المحل.",
                            actionLabel = "إضافة مصروف",
                            onAction = { showAdd = true }
                        )
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.ReceiptLong,
                            title = "لا توجد مصروفات مطابقة",
                            message = "غيّر كلمة البحث أو الفئة المختارة."
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { expense ->
                    ExpenseCard(
                        expense = expense,
                        currency = baseCurrency,
                        onDelete = { toDelete = expense }
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddExpenseSheet(
            currency = baseCurrency,
            categories = categories,
            onDismiss = { showAdd = false },
            onSave = { expense ->
                viewModel.addExpense(expense)
                showAdd = false
            }
        )
    }

    toDelete?.let { expense ->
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
            title = { Text("حذف المصروف") },
            text = {
                Text("هل تريد حذف \"${expense.title}\" نهائياً من سجل المصروفات؟")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteExpense(expense)
                        toDelete = null
                    }
                ) {
                    Text("حذف نهائياً", color = MzColors.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun ExpenseCategoryChip(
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
private fun ExpenseCard(
    expense: Expense,
    currency: CurrencyInfo,
    onDelete: () -> Unit
) {
    val dateText = remember(expense.createdAt) {
        SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar"))
            .format(Date(expense.createdAt))
    }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Filled.ReceiptLong,
                color = Color(0xFFEA580C),
                size = 50.dp,
                iconSize = 25.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    expense.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    dateText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (expense.note.isNotBlank()) {
                    Text(
                        expense.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (expense.category.isNotBlank()) {
                    Spacer(modifier = Modifier.height(7.dp))
                    StatusPill(
                        text = expense.category,
                        color = Color(0xFFEA580C),
                        icon = Icons.Filled.Category
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "المبلغ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    expense.amountMinor,
                    currency,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color(0xFFEA580C)
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "حذف ${expense.title}",
                        tint = MzColors.Danger
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddExpenseSheet(
    currency: CurrencyInfo,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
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
                .heightIn(max = 700.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Filled.ReceiptLong,
                    color = Color(0xFFEA580C),
                    size = 48.dp,
                    iconSize = 25.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        "إضافة مصروف جديد",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        "سجّل مصروف تشغيل المحل بدقة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AppTextField(
                value = title,
                onValueChange = { title = it },
                label = "عنوان المصروف",
                placeholder = "مثال: إيجار المحل",
                leadingIcon = Icons.Filled.ReceiptLong,
                isError = error == "اكتب عنوان المصروف"
            )
            AppTextField(
                value = amount,
                onValueChange = { amount = it },
                label = "المبلغ (${currency.symbol})",
                leadingIcon = Icons.Filled.Payments,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                )
            )
            AppTextField(
                value = category,
                onValueChange = { category = it },
                label = "الفئة",
                placeholder = "مثال: إيجار، كهرباء، نقل",
                leadingIcon = Icons.Filled.Category
            )
            if (categories.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories, key = { it }) { existing ->
                        FilterChip(
                            selected = category == existing,
                            onClick = { category = existing },
                            label = { Text(existing) }
                        )
                    }
                }
            }
            AppTextField(
                value = note,
                onValueChange = { note = it },
                label = "ملاحظة (اختياري)",
                singleLine = false
            )

            error?.let {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        it,
                        modifier = Modifier.padding(12.dp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = "إلغاء",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = "حفظ المصروف",
                    onClick = {
                        val amountMinor = MoneyMath.parse(amount, currency.digits)
                        when {
                            title.isBlank() -> error = "اكتب عنوان المصروف"
                            amountMinor == null || amountMinor <= 0 ->
                                error = "أدخل مبلغاً صحيحاً أكبر من صفر"
                            else -> onSave(
                                Expense(
                                    title = title.trim(),
                                    category = category.trim(),
                                    amountMinor = amountMinor,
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

private fun startOfDay(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun startOfMonth(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}
