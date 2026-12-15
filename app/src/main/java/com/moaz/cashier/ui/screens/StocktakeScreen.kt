package com.moaz.cashier.ui.screens

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moaz.cashier.ui.AdaptiveMaxWidth
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.SearchField
import com.moaz.cashier.ui.components.SecondaryButton
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.theme.MzColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Stocktake (جرد المخزون, v1.10.15): count shelf quantities, save
 * as a draft session, review the variance report, and let the
 * manager apply the adjustments. Applying adds each variance
 * (counted - expected) to the CURRENT stock instead of overwriting
 * it, so sales recorded after counting are preserved. Employees
 * may count and save drafts; only the manager applies.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StocktakeScreen(
    viewModel: CashierViewModel,
    onBack: () -> Unit
) {
    val products by viewModel.products.collectAsState()
    val stocktakes by viewModel.stocktakes.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val isManager = currentUser?.isManager == true
    val scope = rememberCoroutineScope()

    var query by rememberSaveable { mutableStateOf("") }
    // productId -> counted qty text (blank/absent = not counted).
    // Saveable so an in-progress count survives rotation/process
    // death; an explicit list saver keeps the map Bundle-safe.
    var counts by rememberSaveable(
        saver = listSaver<MutableState<Map<Long, String>>, String>(
            save = { state ->
                state.value.map { (productId, text) ->
                    "$productId\u0001$text"
                }
            },
            restore = { saved ->
                mutableStateOf(
                    saved.mapNotNull { entry ->
                        val separator = entry.indexOf('\u0001')
                        if (separator <= 0) {
                            null
                        } else {
                            val productId = entry
                                .substring(0, separator)
                                .toLongOrNull()
                            productId?.let {
                                it to entry.substring(separator + 1)
                            }
                        }
                    }.toMap()
                )
            }
        )
    ) {
        mutableStateOf<Map<Long, String>>(emptyMap())
    }
    var note by rememberSaveable { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var viewingApplied by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showApplyConfirm by remember { mutableStateOf(false) }
    // Saved draft baseline (productId -> expectedQty at counting
    // time) and products removed from the draft (stored as
    // counted/expected = -1). Variance for a loaded draft is
    // against this saved baseline, not today's stock.
    var savedExpected by remember {
        mutableStateOf<Map<Long, Int>>(emptyMap())
    }
    var notCounted by remember {
        mutableStateOf<Set<Long>>(emptySet())
    }

    val normalizedQuery = remember(query) {
        cashierSearchNormalize(query)
    }
    val visibleProducts = remember(products, normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            products
        } else {
            products.filter { product ->
                cashierSearchNormalize(product.name)
                    .contains(normalizedQuery) ||
                    cashierSearchNormalize(product.category)
                        .contains(normalizedQuery) ||
                    cashierBarcodeMatches(product.barcode, query)
            }
        }
    }

    // Variance summary over entered counts. A loaded draft uses
    // its saved expected baseline; a fresh count uses current
    // stock. Products marked not-counted never enter the report.
    val entered = counts.entries.mapNotNull { (productId, text) ->
        val counted = text.trim().toIntOrNull()
        val product = products.firstOrNull { it.id == productId }
        if (counted == null || counted < 0 || product == null ||
            productId in notCounted
        ) {
            null
        } else {
            val expected = savedExpected[productId]
                ?.takeIf { it >= 0 } ?: product.stock
            Triple(product, counted, counted - expected)
        }
    }
    val shortageUnits = entered.sumOf {
        if (it.third < 0) -it.third else 0
    }
    val surplusUnits = entered.sumOf {
        if (it.third > 0) it.third else 0
    }
    val netVariance = entered.sumOf { it.third }
    val varianceValueMinor = entered.fold(0L) { acc, entry ->
        val line = try {
            Math.multiplyExact(
                entry.third.toLong(), entry.first.costMinor
            )
        } catch (e: ArithmeticException) {
            if (entry.third < 0) Long.MIN_VALUE else Long.MAX_VALUE
        }
        try {
            Math.addExact(acc, line)
        } catch (e: ArithmeticException) {
            if (line < 0) Long.MIN_VALUE else Long.MAX_VALUE
        }
    }
    val invalidCount = counts.values.any {
        it.isNotBlank() &&
            (it.trim().toIntOrNull() == null ||
                (it.trim().toIntOrNull() ?: -1) < 0)
    }

    fun clearEditor() {
        counts = emptyMap()
        savedExpected = emptyMap()
        notCounted = emptySet()
        note = ""
        editingId = null
        viewingApplied = false
        dirty = false
    }

    AdaptiveMaxWidth(maxWidth = 900.dp) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenHeader(
                    title = tr("جرد المخزون"),
                    subtitle = tr(
                        "عدّ الكميات الفعلية على الرف وقارنها بالمخزون المسجل"
                    ),
                    trailing = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("رجوع")
                            )
                        }
                    }
                )
            }

            if (viewingApplied) {
                item {
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme
                            .secondaryContainer
                    ) {
                        Text(
                            tr(
                                "أنت تعرض جلسة جرد معتمدة مسبقاً — للعرض فقط ولا يمكن تعديلها."
                            ),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SecondaryButton(
                            text = tr("بدء جرد جديد"),
                            icon = Icons.Filled.FactCheck,
                            onClick = { clearEditor() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            tr("تقرير الفروقات"),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        // FlowRow: huge counts wrap to the next
                        // line instead of clipping inside a Row.
                        FlowRow(
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatusPill(
                                text = trf(
                                    "تم عدّ %s منتج",
                                    cashierGrouped(entered.size)
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            StatusPill(
                                text = trf(
                                    "عجز %s وحدة",
                                    cashierGrouped(shortageUnits)
                                ),
                                color = MzColors.Danger
                            )
                            StatusPill(
                                text = trf(
                                    "زيادة %s وحدة",
                                    cashierGrouped(surplusUnits)
                                ),
                                color = MzColors.Warning
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            trf(
                                "صافي الفرق: %s وحدة",
                                if (netVariance > 0) {
                                    "+" + cashierGrouped(netVariance)
                                } else {
                                    cashierGrouped(netVariance)
                                }
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (isManager && entered.isNotEmpty()) {
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Text(
                                    tr("قيمة الفرق بسعر التكلفة: "),
                                    style = MaterialTheme.typography
                                        .bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(
                                    modifier = Modifier.width(8.dp)
                                )
                                MoneyText(
                                    varianceValueMinor,
                                    baseCurrency,
                                    style = MaterialTheme.typography
                                        .bodyMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                    maxLines = 2,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .widthIn(max = 200.dp)
                                )
                            }
                        }
                        if (invalidCount) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                tr(
                                    "بعض الكميات المدخلة غير صحيحة — أدخل أرقاماً صحيحة لا تقل عن صفر."
                                ),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = note,
                            onValueChange = {
                                note = it
                                dirty = true
                            },
                            label = { Text(tr("ملاحظة الجرد (اختياري)")) },
                            singleLine = true,
                            enabled = !viewingApplied && !busy,
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!viewingApplied) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SecondaryButton(
                                    text = tr("حفظ كمسودة"),
                                    icon = Icons.Filled.Save,
                                    enabled = !busy &&
                                        entered.isNotEmpty() &&
                                        !invalidCount,
                                    onClick = {
                                        busy = true
                                        try {
                                            viewModel.saveStocktakeDraft(
                                                editingId,
                                                entered.associate {
                                                    it.first.id to it.second
                                                },
                                                note
                                            ) { id, _ ->
                                                if (id != null) {
                                                    editingId = id
                                                    dirty = false
                                                    // Reload the saved
                                                    // baseline so the
                                                    // report/confirm
                                                    // shows the draft
                                                    // variance exactly.
                                                    scope.launch {
                                                        try {
                                                            val items =
                                                                viewModel
                                                                    .stocktakeItems(id)
                                                            savedExpected =
                                                                items.filter {
                                                                    it.expectedQty >= 0
                                                                }.associate {
                                                                    it.productId to
                                                                        it.expectedQty
                                                                }
                                                            notCounted =
                                                                items.filter {
                                                                    it.countedQty < 0
                                                                }.map {
                                                                    it.productId
                                                                }.toSet()
                                                        } catch (e: Exception) {
                                                            if (e is kotlinx.coroutines.CancellationException) {
                                                                throw e
                                                            }
                                                        } finally {
                                                            busy = false
                                                        }
                                                    }
                                                } else {
                                                    busy = false
                                                }
                                            }
                                        } catch (e: Exception) {
                                            busy = false
                                            viewModel.showMessage(
                                                if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                                    "تعذّر حفظ مسودة الجرد — حاول مجدداً"
                                                } else {
                                                    "Could not save the stocktake draft — try again"
                                                }
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                PrimaryButton(
                                    text = tr("اعتماد الجرد"),
                                    icon = Icons.Filled.CheckCircle,
                                    enabled = !busy && isManager &&
                                        editingId != null && !dirty &&
                                        entered.isNotEmpty(),
                                    onClick = {
                                        showApplyConfirm = true
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                when {
                                    !isManager -> tr(
                                        "يمكنك العدّ وحفظ المسودة، واعتماد الجرد على المخزون للمدير فقط."
                                    )
                                    editingId == null -> tr(
                                        "احفظ الجرد كمسودة أولاً، ثم اعتمده لتعديل المخزون."
                                    )
                                    dirty -> tr(
                                        "لديك تعديلات غير محفوظة — احفظ المسودة قبل الاعتماد."
                                    )
                                    else -> tr(
                                        "الاعتماد يضيف فرق كل منتج إلى مخزونه الحالي، فلا تضيع مبيعات سُجلت بعد العدّ. اعتمد الجرد قريباً من وقت العدّ."
                                    )
                                },
                                style = MaterialTheme.typography
                                    .bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                            if (counts.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { clearEditor() },
                                    enabled = !busy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(tr("مسح العدّ الحالي وبدء جديد"))
                                }
                            }
                        }
                    }
                }
            }

            item {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = tr("ابحث بالاسم أو الباركود أو الفئة…")
                )
            }

            if (visibleProducts.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.Inventory,
                            title = tr("لا توجد منتجات مطابقة"),
                            message = tr(
                                "غيّر كلمة البحث أو أضف منتجات أولاً من شاشة المنتجات."
                            )
                        )
                    }
                }
            } else {
                items(visibleProducts, key = { it.id }) { product ->
                    val text = counts[product.id] ?: ""
                    val counted = text.trim().toIntOrNull()
                    val isNotCounted = product.id in notCounted &&
                        text.isBlank()
                    val rowExpected = savedExpected[product.id]
                        ?.takeIf { it >= 0 } ?: product.stock
                    val variance = if (isNotCounted) {
                        null
                    } else {
                        counted?.let { it - rowExpected }
                    }
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1.15f)) {
                                Text(
                                    product.name,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (savedExpected.containsKey(product.id)) {
                                        trf(
                                            "المخزون عند العدّ (المسودة): %s",
                                            cashierGrouped(rowExpected)
                                        )
                                    } else {
                                        trf(
                                            "المخزون المسجل: %s",
                                            cashierGrouped(product.stock)
                                        )
                                    },
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                )
                                if (isNotCounted) {
                                    Spacer(
                                        modifier = Modifier.height(4.dp)
                                    )
                                    StatusPill(
                                        text = tr("غير معدود"),
                                        color = MzColors.Warning
                                    )
                                }
                                if (variance != null) {
                                    Spacer(
                                        modifier = Modifier.height(4.dp)
                                    )
                                    StatusPill(
                                        text = when {
                                            variance < 0 -> trf(
                                                "عجز %s",
                                                cashierGrouped(-variance)
                                            )
                                            variance > 0 -> trf(
                                                "زيادة %s",
                                                cashierGrouped(variance)
                                            )
                                            else -> tr("مطابق")
                                        },
                                        color = when {
                                            variance < 0 ->
                                                MzColors.Danger
                                            variance > 0 ->
                                                MzColors.Warning
                                            else -> MzColors.Success
                                        }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            OutlinedTextField(
                                value = text,
                                onValueChange = { value ->
                                    // Arabic-Indic digits count
                                    // the same as Latin ones.
                                    val clean = cashierLatinDigits(value)
                                        .filter { it.isDigit() }
                                    counts = counts.toMutableMap()
                                        .apply {
                                            if (clean.isBlank()) {
                                                remove(product.id)
                                            } else {
                                                put(product.id, clean)
                                            }
                                        }
                                    if (clean.isNotBlank()) {
                                        notCounted =
                                            notCounted - product.id
                                    }
                                    dirty = true
                                },
                                label = { Text(tr("الكمية المعدودة")) },
                                placeholder = { Text("0") },
                                singleLine = true,
                                enabled = !viewingApplied && !busy,
                                isError = text.isNotBlank() &&
                                    (counted == null || counted < 0),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    autoCorrect = false,
                                    imeAction = ImeAction.Next
                                ),
                                // Proportional (capped) width: on
                                // narrow phones the name keeps its
                                // share instead of a fixed 140dp
                                // field squeezing it away.
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(max = 160.dp)
                            )
                        }
                    }
                }
            }

            if (stocktakes.isNotEmpty()) {
                item {
                    Text(
                        tr("جلسات جرد سابقة"),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(stocktakes, key = { it.id }) { session ->
                    val dateText = SimpleDateFormat(
                        "yyyy-MM-dd HH:mm", Locale.US
                    ).format(Date(session.createdAt))
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        onClick = {
                            if (!busy) {
                                busy = true
                                scope.launch {
                                    try {
                                        val items =
                                            viewModel.stocktakeItems(
                                                session.id
                                            )
                                        counts = items.filter {
                                            it.countedQty >= 0
                                        }.associate {
                                            it.productId to
                                                it.countedQty.toString()
                                        }
                                        savedExpected = items.filter {
                                            it.expectedQty >= 0
                                        }.associate {
                                            it.productId to
                                                it.expectedQty
                                        }
                                        notCounted = items.filter {
                                            it.countedQty < 0
                                        }.map { it.productId }.toSet()
                                        note = session.note
                                        editingId =
                                            if (session.isApplied) {
                                                null
                                            } else {
                                                session.id
                                            }
                                        viewingApplied =
                                            session.isApplied
                                        dirty = false
                                    } catch (e: Exception) {
                                        if (e is kotlinx.coroutines.CancellationException) {
                                            throw e
                                        }
                                        viewModel.showMessage(
                                            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                                "تعذّر فتح جلسة الجرد — حاول مجدداً"
                                            } else {
                                                "Could not open the stocktake session — try again"
                                            }
                                        )
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    trf("جرد %s", dateText),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    trf(
                                        "بواسطة %s",
                                        session.createdByName
                                    ) + if (session.note.isNotBlank()) {
                                        " • " + session.note
                                    } else {
                                        ""
                                    },
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (session.isApplied) {
                                    Text(
                                        trf(
                                            "اعتمده %s",
                                            session.appliedByName
                                        ),
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                modifier = Modifier
                                    .widthIn(max = 130.dp),
                                text = if (session.isApplied) {
                                    tr("معتمد")
                                } else {
                                    tr("مسودة")
                                },
                                color = if (session.isApplied) {
                                    MzColors.Success
                                } else {
                                    MzColors.Warning
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showApplyConfirm) {
        AlertDialog(
            onDismissRequest = { showApplyConfirm = false },
            title = { Text(tr("اعتماد الجرد")) },
            text = {
                Text(
                    trf(
                        "فرق المسودة المحفوظ: عجز %s وحدة، زيادة %s وحدة على %s منتج معدود. سيُضاف هذا الفرق إلى المخزون الحالي عند الاعتماد، ولا يمكن التراجع. هل أنت متأكد؟",
                        cashierGrouped(shortageUnits),
                        cashierGrouped(surplusUnits),
                        cashierGrouped(entered.size)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showApplyConfirm = false
                        val id = editingId ?: return@TextButton
                        busy = true
                        try {
                            viewModel.applyStocktake(id) { success ->
                                busy = false
                                if (success) clearEditor()
                            }
                        } catch (e: Exception) {
                            busy = false
                            viewModel.showMessage(
                                if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                    "تعذّر اعتماد الجرد — حاول مجدداً"
                                } else {
                                    "Could not apply the stocktake — try again"
                                }
                            )
                        }
                    }
                ) {
                    Text(tr("نعم، اعتماد الجرد"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showApplyConfirm = false }
                ) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }
}
