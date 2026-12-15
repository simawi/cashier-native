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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.Expense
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
import com.moaz.cashier.ui.components.LoadingSkeleton
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.SearchField
import com.moaz.cashier.ui.components.SecondaryButton
import com.moaz.cashier.ui.components.StatCard
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.rememberIsCompact
import com.moaz.cashier.ui.ExpenseVoiceDraft
import com.moaz.cashier.ui.components.VoiceListenDialog
import com.moaz.cashier.ui.parseExpenseVoiceDraft
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.OutlinedButton
import com.moaz.cashier.ui.rememberIsExpanded
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzRadius
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/** Expenses — manager only, with today/month totals and category filters. */
@Composable
fun ExpensesScreen(
    viewModel: CashierViewModel,
    openAddSignal: Int = 0,
    onOpenAddConsumed: () -> Unit = {},
    voiceDraft: ExpenseVoiceDraft? = null,
    onVoiceDraftConsumed: () -> Unit = {}
) {
    val currentUser by viewModel.currentUser.collectAsState()
    if (currentUser == null) {
        // Account still loading: do not flash the manager-only message.
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LoadingSkeleton(height = 120.dp)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    tr("جارٍ التحميل…"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }
    if (currentUser?.isManager != true) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyState(
                icon = Icons.Filled.Lock,
                title = tr("المصروفات للمدير فقط"),
                message = tr("هذه الشاشة غير متاحة لحساب الموظف.")
            )
        }
        return
    }

    val expenses by viewModel.expenses.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var pendingVoiceDraft by remember { mutableStateOf<ExpenseVoiceDraft?>(null) }
    var toDelete by remember { mutableStateOf<Expense?>(null) }

    LaunchedEffect(openAddSignal) {
        if (openAddSignal > 0) {
            pendingVoiceDraft = voiceDraft
            showAdd = true
            onOpenAddConsumed()
            onVoiceDraftConsumed()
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
    // Search ignores Arabic letter variants, diacritics and extra
    // spaces, matching title, category and note.
    val normalizedQuery = remember(query) { cashierSearchNormalize(query) }
    val queryFiltered = remember(expenses, normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            expenses
        } else {
            expenses.filter { expense ->
                cashierSearchNormalize(expense.title)
                    .contains(normalizedQuery) ||
                    cashierSearchNormalize(expense.category)
                        .contains(normalizedQuery) ||
                    cashierSearchNormalize(expense.note)
                        .contains(normalizedQuery)
            }
        }
    }
    // Category chip counts describe the current search, so each number
    // is exactly what tapping the chip will show.
    val categoryCounts = remember(queryFiltered) {
        queryFiltered.groupingBy { it.category.trim() }.eachCount()
    }
    val filtered = remember(queryFiltered, selectedCategory) {
        queryFiltered.filter { expense ->
            selectedCategory == null ||
                expense.category.trim() == selectedCategory
        }
    }
    val searchOrFilterActive =
        query.isNotBlank() || selectedCategory != null
    // Room flows start empty while loading; do not flash the
    // "no expenses yet" state before the first emission arrives.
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
        isExpandedWidth -> 3
        isCompactWidth -> 1
        else -> 2
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (filtered.isNotEmpty()) {
            CompactActionFab(
                text = tr("مصروف جديد"),
                icon = Icons.Filled.Add,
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
                    title = tr("المصروفات"),
                    subtitle = tr("تسجيل ومتابعة مصروفات تشغيل المحل"),
                    trailing = {
                        StatusPill(
                            text = trf("%s مصروف", cashierGrouped(expenses.size)),
                            color = cashierOrangeColor(),
                            icon = Icons.Filled.ReceiptLong
                        )
                    }
                )
            }
            item {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        label = tr("مصروفات اليوم"),
                        minor = todayTotalMinor,
                        currency = baseCurrency,
                        icon = Icons.Filled.Today,
                        color = cashierOrangeColor(),
                        subtitle = tr("منذ بداية اليوم"),
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    StatCard(
                        label = tr("مصروفات الشهر"),
                        minor = monthTotalMinor,
                        currency = baseCurrency,
                        icon = Icons.Filled.CalendarMonth,
                        color = cashierAccentTextColor(),
                        subtitle = tr("منذ بداية الشهر"),
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
            item {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = tr("ابحث في المصروفات أو الفئات…")
                )
                if (categories.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            ExpenseCategoryChip(
                                label = tr("كل الفئات") + " (" +
                                    cashierGrouped(queryFiltered.size) + ")",
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null }
                            )
                        }
                        items(categories, key = { it }) { category ->
                            ExpenseCategoryChip(
                                label = category + " (" +
                                    cashierGrouped(
                                        categoryCounts[category] ?: 0
                                    ) + ")",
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
                // expenses at all; offer one tap back to the full list.
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.ReceiptLong,
                            title = if (query.isNotBlank()) {
                                tr("لا توجد نتائج للبحث")
                            } else {
                                tr("لا توجد نتائج مطابقة")
                            },
                            message = if (query.isNotBlank()) {
                                tr("جرّب كلمة بحث مختلفة.")
                            } else {
                                tr("غيّر كلمة البحث أو الفئة المختارة.")
                            },
                            actionLabel = tr("عرض الكل"),
                            onAction = {
                                query = ""
                                selectedCategory = null
                            }
                        )
                    }
                }
            } else if (expenses.isEmpty() && !initialLoadDone) {
                item { LoadingSkeleton(height = 220.dp) }
            } else if (expenses.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.ReceiptLong,
                            title = tr("لا توجد مصروفات بعد"),
                            message = tr("سجّل أول مصروف لمتابعة تكاليف تشغيل المحل."),
                            actionLabel = tr("إضافة مصروف"),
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
                            ExpenseCard(
                                expense = entry,
                                currency = baseCurrency,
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
        AddExpenseSheet(
            currency = baseCurrency,
            categories = categories,
            voiceDraft = pendingVoiceDraft,
            onMessage = { viewModel.showMessage(it) },
            onDismiss = { showAdd = false; pendingVoiceDraft = null },
            onSave = { expense, onResult ->
                viewModel.addExpense(expense) { success ->
                    onResult(success)
                    if (success) {
                        showAdd = false
                        pendingVoiceDraft = null
                    }
                }
            }
        )
    }

    toDelete?.let { expense ->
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
            title = { Text(tr("حذف المصروف")) },
            text = {
                Text(trf("هل تريد حذف \"%s\" نهائياً من سجل المصروفات؟", expense.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteExpense(expense) { success ->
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
private fun ExpenseCategoryChip(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseCard(
    expense: Expense,
    currency: CurrencyInfo,
    onDelete: () -> Unit
) {
    // Arabic month/weekday names with Latin digits, matching the money
    // amounts elsewhere; the time separates same-day expenses.
    val dateText = remember(expense.createdAt, com.moaz.cashier.ui.AppLanguage.current) {
        SimpleDateFormat(
            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                "EEEE، d MMMM yyyy • h:mm a"
            } else {
                "EEEE, d MMMM yyyy • h:mm a"
            },
            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                Locale.forLanguageTag("ar-u-nu-latn")
            } else {
                Locale.ENGLISH
            }
        )
            .format(Date(expense.createdAt))
    }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                IconBadge(
                    icon = Icons.Filled.ReceiptLong,
                    color = cashierOrangeColor(),
                    size = 50.dp,
                    iconSize = 20.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        expense.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        dateText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (expense.note.isNotBlank()) {
                        Text(
                            expense.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = trf("حذف %s", expense.title),
                        tint = cashierDangerColor()
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (expense.category.isNotBlank()) {
                    StatusPill(
                        modifier = Modifier.widthIn(max = 230.dp),
                        text = expense.category,
                        color = cashierOrangeColor(),
                        icon = Icons.Filled.Category
                    )
                }
                StatusPill(
                    text = if (expense.method == "transfer") {
                        tr("تحويل")
                    } else {
                        tr("نقداً")
                    },
                    color = cashierAccentTextColor(),
                    icon = Icons.Filled.Payments
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        tr("المبلغ"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MoneyText(
                        expense.amountMinor,
                        currency,
                        maxLines = 2,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = cashierOrangeColor()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddExpenseSheet(
    currency: CurrencyInfo,
    categories: List<String>,
    voiceDraft: ExpenseVoiceDraft? = null,
    onMessage: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (Expense, (Boolean) -> Unit) -> Unit
) {
    var title by remember { mutableStateOf(voiceDraft?.title ?: "") }
    var category by remember { mutableStateOf(voiceDraft?.category ?: "") }
    var amount by remember { mutableStateOf(voiceDraft?.amountText ?: "") }
    var note by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(voiceDraft?.method ?: "cash") }
    var error by remember { mutableStateOf<String?>(null) }
    var voiceFilled by remember {
        mutableStateOf(
            voiceDraft != null &&
                (voiceDraft.title.isNotBlank() || voiceDraft.amountText.isNotBlank())
        )
    }
    var showVoiceFill by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    EditorSheet(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Filled.ReceiptLong,
                    color = cashierOrangeColor(),
                    size = 40.dp,
                    iconSize = 20.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        tr("إضافة مصروف جديد"),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        tr("سجّل مصروف تشغيل المحل بدقة"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = { showVoiceFill = true },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Mic, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(tr("تعبئة بالصوت"))
            }
            if (voiceFilled) {
                Text(
                    tr("راجع الحقول المعبأة بالصوت وعدّلها إن لزم، ثم اضغط حفظ المصروف."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            AppTextField(
                value = title,
                onValueChange = { title = it },
                label = tr("عنوان المصروف"),
                placeholder = tr("مثال: إيجار المحل"),
                leadingIcon = Icons.Filled.ReceiptLong,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                isError = error == tr("اكتب عنوان المصروف")
            )
            AppTextField(
                value = amount,
                onValueChange = { amount = cashierMoneyInput(it) },
                label = trf("المبلغ (%s)", currency.displaySymbol()),
                leadingIcon = Icons.Filled.Payments,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    autoCorrect = false,
                    imeAction = ImeAction.Next
                ),
                isError = error == tr("أدخل مبلغاً صحيحاً أكبر من صفر")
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
            AppTextField(
                value = category,
                onValueChange = { category = it },
                label = tr("الفئة"),
                placeholder = tr("مثال: إيجار، كهرباء، نقل"),
                leadingIcon = Icons.Filled.Category,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                )
            )
            if (categories.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories, key = { it }) { existing ->
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            selected = category == existing,
                            onClick = { category = existing },
                            modifier = Modifier.heightIn(min = 48.dp),
                            label = {
                                Text(
                                    existing,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 200.dp)
                                )
                            }
                        )
                    }
                }
            }
            AppTextField(
                value = note,
                onValueChange = { note = it },
                label = tr("ملاحظة (اختياري)"),
                singleLine = false
            )

            error?.let {
                Surface(
                    shape = RoundedCornerShape(MzRadius.sm),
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

            if (showVoiceFill) {
                VoiceListenDialog(
                    title = tr("قل المصروف"),
                    examples = tr(
                        "مثال: «إيجار المحل 5000 تحويل» — راجع الحقول ثم اضغط حفظ"
                    ),
                    onResult = { heard ->
                        showVoiceFill = false
                        val draft = parseExpenseVoiceDraft(heard)
                        if (draft.title.isNotBlank()) title = draft.title
                        if (draft.amountText.isNotBlank()) {
                            amount = cashierMoneyInput(draft.amountText)
                        }
                        if (draft.category.isNotBlank()) {
                            category = draft.category
                        }
                        method = draft.method
                        voiceFilled = true
                        error = null
                    },
                    onDismiss = { showVoiceFill = false },
                    onMessage = onMessage
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = tr("إلغاء"),
                    onClick = onDismiss,
                    enabled = !saving,
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = tr("حفظ المصروف"),
                    enabled = !saving,
                    loading = saving,
                    onClick = {
                        val amountMinor = MoneyMath.parse(amount, currency.digits)
                        when {
                            title.isBlank() -> error = tr("اكتب عنوان المصروف")
                            amountMinor == null || amountMinor <= 0 ->
                                error = tr("أدخل مبلغاً صحيحاً أكبر من صفر")
                            else -> {
                                saving = true
                                onSave(
                                    Expense(
                                        title = title.trim(),
                                        category = category.trim(),
                                        amountMinor = amountMinor,
                                        note = note.trim(),
                                        method = method
                                    )
                                ) { success ->
                                    saving = false
                                    if (!success) {
                                        error = tr("تعذّر حفظ المصروف — حاول مجدداً")
                                    }
                                }
                            }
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
