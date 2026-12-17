package com.moaz.cashier.ui.screens

import android.content.Intent
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.displaySymbol
import com.moaz.cashier.ui.trRepo
import com.moaz.cashier.ui.trf

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moaz.cashier.CashierApp
import com.moaz.cashier.data.CashierRepository
import com.moaz.cashier.data.Expiry
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.ProductAddon
import com.moaz.cashier.data.ProductVariant
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.AdaptiveMaxWidth
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.CompactActionFab
import com.moaz.cashier.ui.components.EditorSheet
import com.moaz.cashier.ui.components.AppTextField
import com.moaz.cashier.ui.components.BarcodeScannerDialog
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.ExportChoiceHost
import com.moaz.cashier.ui.components.ExportRequest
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
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.util.ImportedProduct
import com.moaz.cashier.util.ProductImporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ProductFilter {
    ALL, LOW_STOCK, OUT_OF_STOCK, EXPIRY_ALERTS, EXPIRING_SOON, EXPIRED
}

/** Products and inventory, with manager-only editing preserved. */
@Composable
fun ProductsScreen(
    viewModel: CashierViewModel,
    openEditorSignal: Int = 0,
    onOpenEditorConsumed: () -> Unit = {},
    onOpenStocktake: () -> Unit = {},
    openExpirySignal: Int = 0,
    onOpenExpiryConsumed: () -> Unit = {}
) {
    val products by viewModel.products.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isManager = currentUser?.isManager == true
    // Repository is exposed by the Application (same instance the
    // ViewModel uses); v1.9.0 management actions call it directly,
    // always behind the manager check above.
    val context = LocalContext.current
    val repository = remember(context) {
        (context.applicationContext as CashierApp).repository
    }
    val scope = rememberCoroutineScope()
    // Variant stock is a separate pool from product.stock (a variant
    // sale decrements only the variant), so low/out/expiry counts and
    // inventory totals must include it or variant-only stock is
    // invisible / falsely "out of stock".
    val allVariants by repository.observeVariants()
        .catch { e ->
            if (e is CancellationException) throw e
            viewModel.showMessage(tr("تعذّرت قراءة بيانات المحل"))
            emit(emptyList())
        }
        .collectAsState(initial = emptyList())
    val variantsByProduct = remember(allVariants) {
        allVariants.groupBy { it.productId }
    }
    var importPreview by remember { mutableStateOf<ImportPreview?>(null) }
    var importReport by remember { mutableStateOf<ImportReportUi?>(null) }
    var importing by remember { mutableStateOf(false) }
    var showToolsMenu by remember { mutableStateOf(false) }
    var exportRequest by remember { mutableStateOf<ExportRequest?>(null) }
    ExportChoiceHost(
        request = exportRequest,
        onDismiss = { exportRequest = null },
        onMessage = viewModel::showMessage
    )
    val importPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && viewModel.isManager()) {
            importing = true
            scope.launch {
                try {
                    val parsed = withContext(Dispatchers.IO) {
                        val name = queryDisplayName(context, uri)
                        val mime = context.contentResolver.getType(uri) ?: ""
                        val bytes = context.contentResolver
                            .openInputStream(uri)?.use { input ->
                                com.moaz.cashier.ui.components
                                    .readBytesCapped(input)
                            }
                            ?: throw IllegalStateException("too-large-or-unreadable")
                        if (name.endsWith(".xlsx", ignoreCase = true) ||
                            mime.contains("spreadsheetml")
                        ) {
                            ProductImporter.parseXlsx(
                                bytes, baseCurrency.digits
                            )
                        } else {
                            ProductImporter.parseCsv(
                                String(bytes, Charsets.UTF_8),
                                baseCurrency.digits
                            )
                        }
                    }
                    importPreview = ImportPreview(
                        rows = parsed.first,
                        warnings = parsed.second
                    )
                } catch (e: Exception) {
                    viewModel.showMessage(
                        if (e.message == "too-large-or-unreadable") {
                            tr("تعذّرت قراءة الملف أو أنه أكبر من 25 ميغابايت — اختر ملفاً صالحاً")
                        } else {
                            tr("تعذّرت قراءة الملف — تأكد أنه CSV أو Excel صالح")
                        }
                    )
                } finally {
                    importing = false
                }
            }
        }
    }

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ProductFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Product?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(openExpirySignal) {
        if (openExpirySignal > 0) {
            // Dashboard expiry alert counts expired + expiring-soon,
            // so its destination must show both, not soon-only.
            filter = ProductFilter.EXPIRY_ALERTS
            onOpenExpiryConsumed()
        }
    }
    LaunchedEffect(openEditorSignal, isManager) {
        if (openEditorSignal > 0) {
            if (isManager) {
                editing = null
                showEditor = true
            }
            onOpenEditorConsumed()
        }
    }

    val categories = remember(products) {
        products.map { it.category.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    LaunchedEffect(categories) {
        if (selectedCategory != null && selectedCategory !in categories) {
            selectedCategory = null
        }
    }
    fun variantStockOf(product: Product): Int =
        variantsByProduct[product.id]
            ?.sumOf { it.stock.coerceAtLeast(0) } ?: 0
    fun hasVariants(product: Product): Boolean =
        variantsByProduct[product.id].orEmpty().isNotEmpty()
    // With variants, selling happens through variants only, so the
    // base stock is not sellable and must not inflate availability.
    fun effectiveStock(product: Product): Int =
        if (hasVariants(product)) variantStockOf(product)
        else product.stock.coerceAtLeast(0)
    fun isOutOfStock(product: Product): Boolean =
        !product.soldByWeight && effectiveStock(product) <= 0
    fun isLowStock(product: Product): Boolean =
        !product.soldByWeight && !isOutOfStock(product) && (
            effectiveStock(product) <= product.lowStockThreshold ||
                // A single variant at/below the threshold (or empty)
                // needs reordering even if total stock looks healthy.
                variantsByProduct[product.id].orEmpty().any {
                    it.stock <= product.lowStockThreshold
                }
            )
    val lowStockCount = products.count { isLowStock(it) }
    val outOfStockCount = products.count { isOutOfStock(it) }
    val inventoryUnits = products.sumOf { effectiveStock(it) }
    val inventoryValueMinor = run {
        fun saturatingAdd(a: Long, b: Long): Long = try {
            Math.addExact(a, b)
        } catch (e: ArithmeticException) {
            Long.MAX_VALUE
        }
        fun lineValue(price: Long, stock: Int): Long =
            com.moaz.cashier.money.SaleCalculator.lineTotal(
                price.coerceAtLeast(0L), stock.coerceAtLeast(0)
            )
        saturatingAdd(
            products.fold(0L) { acc, product ->
                if (hasVariants(product)) acc
                else saturatingAdd(
                    acc, lineValue(product.priceMinor, product.stock))
            },
            allVariants.fold(0L) { acc, variant ->
                saturatingAdd(acc, lineValue(variant.priceMinor, variant.stock))
            }
        )
    }
    // Search ignores Arabic letter variants/diacritics and matches
    // barcodes (including scale codes) by compacted digits, so a typed
    // or Arabic-digit barcode still finds the product.
    val normalizedQuery = remember(query) { cashierSearchNormalize(query) }
    val queryFiltered = remember(products, normalizedQuery, query) {
        if (normalizedQuery.isEmpty()) {
            products
        } else {
            products.filter { product ->
                cashierSearchNormalize(product.name)
                    .contains(normalizedQuery) ||
                    cashierSearchNormalize(product.category)
                        .contains(normalizedQuery) ||
                    cashierBarcodeMatches(product.barcode, query) ||
                    cashierBarcodeMatches(product.scaleCode, query)
            }
        }
    }
    val nowMillis = System.currentTimeMillis()
    fun matchesStock(product: Product, stockFilter: ProductFilter): Boolean =
        when (stockFilter) {
            ProductFilter.ALL -> true
            ProductFilter.LOW_STOCK -> isLowStock(product)
            ProductFilter.OUT_OF_STOCK -> isOutOfStock(product)
            // Expiry date lives on the product and covers its variant
            // stock too; no stock gate, so the dashboard alert
            // destination always shows what the alert counted.
            ProductFilter.EXPIRY_ALERTS ->
                Expiry.needsAlert(product.expiryDate, nowMillis)
            ProductFilter.EXPIRING_SOON ->
                Expiry.isExpiringSoon(product.expiryDate, nowMillis)
            ProductFilter.EXPIRED ->
                Expiry.isExpired(product.expiryDate, nowMillis)
        }
    // Facet counts: stock chips count within search+category, category
    // chips count within search+stock filter, so every chip number is
    // exactly what tapping it will show.
    val stockFacetBase = queryFiltered.filter {
        selectedCategory == null || it.category.trim() == selectedCategory
    }
    val categoryFacetBase = queryFiltered.filter {
        matchesStock(it, filter)
    }
    val categoryCounts = remember(categoryFacetBase) {
        categoryFacetBase.groupingBy { it.category.trim() }.eachCount()
    }
    val filtered = remember(
        queryFiltered, filter, selectedCategory, variantsByProduct
    ) {
        queryFiltered.filter { product ->
            matchesStock(product, filter) &&
                (selectedCategory == null ||
                    product.category.trim() == selectedCategory)
        }.sortedWith(
            compareBy<Product> { !isLowStock(it) && !isOutOfStock(it) }
                .thenBy { it.name.lowercase() }
        )
    }
    val searchOrFilterActive = query.isNotBlank() ||
        filter != ProductFilter.ALL || selectedCategory != null
    // Room flows start empty while loading; do not flash the
    // "no products yet" state before the first emission arrives.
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
        // Outer shell already applies system-bar insets; zero here
        // avoids double top/bottom padding (white edges).
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (isManager && filtered.isNotEmpty()) {
                CompactActionFab(
                    text = tr("منتج جديد"),
                    icon = Icons.Filled.Add,
                    onClick = {
                        editing = null
                        showEditor = true
                    }
                )
            }
        }
    ) { padding ->
        AdaptiveMaxWidth(maxWidth = 1200.dp) {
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
                    title = tr("المنتجات والمخزون"),
                    subtitle = if (isManager) {
                        tr("إدارة الأصناف والأسعار وكميات المخزون")
                    } else {
                        tr("عرض الأصناف والأسعار وكميات المخزون")
                    },
                    trailing = {
                        StatusPill(
                            text = trf("%s منتج", cashierGrouped(products.size)),
                            color = cashierAccentTextColor(),
                            icon = Icons.Filled.Inventory
                        )
                        if (isManager) {
                            Box {
                                IconButton(onClick = { showToolsMenu = true }) {
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription = tr("أدوات المنتجات")
                                    )
                                }
                                DropdownMenu(
                                    expanded = showToolsMenu,
                                    onDismissRequest = { showToolsMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (importing) {
                                                    tr("جارٍ قراءة الملف…")
                                                } else {
                                                    tr("استيراد منتجات")
                                                }
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Filled.UploadFile, contentDescription = null)
                                        },
                                        enabled = !importing,
                                        onClick = {
                                            showToolsMenu = false
                                            runCatching {
                                                importPicker.launch(
                                                    arrayOf(
                                                        "text/csv",
                                                        "text/comma-separated-values",
                                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                        "application/octet-stream",
                                                        "*/*"
                                                    )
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
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(tr("قائمة إعادة الطلب"))
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.Share,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showToolsMenu = false
                                            val reorder = products
                                                .filter {
                                                    !it.soldByWeight &&
                                                        (isLowStock(it) ||
                                                            isOutOfStock(it))
                                                }
                                                .sortedBy {
                                                    effectiveStock(it)
                                                }
                                            if (reorder.isEmpty()) {
                                                viewModel.showMessage(
                                                    tr("لا توجد منتجات تحتاج إعادة طلب")
                                                )
                                            } else {
                                                val text = buildString {
                                                    appendLine(
                                                        tr("قائمة إعادة الطلب")
                                                    )
                                                    reorder.forEach { product ->
                                                        appendLine(
                                                            "- " + product.name +
                                                                " (" +
                                                                effectiveStock(
                                                                    product
                                                                ) +
                                                                ")"
                                                        )
                                                    }
                                                }
                                                val intent = Intent(
                                                    Intent.ACTION_SEND
                                                ).apply {
                                                    type = "text/plain"
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        text
                                                    )
                                                }
                                                runCatching {
                                                    context.startActivity(
                                                        Intent.createChooser(
                                                            intent,
                                                            tr("قائمة إعادة الطلب")
                                                        )
                                                    )
                                                }.onFailure {
                                                    viewModel.showMessage(
                                                        if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                                            "تعذّرت المشاركة — لا يوجد تطبيق متاح للمشاركة"
                                                        } else {
                                                            "Could not share — no app is available for sharing"
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(tr("قالب الاستيراد")) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Description, contentDescription = null)
                                        },
                                        onClick = {
                                            showToolsMenu = false
                                            exportRequest = ExportRequest(
                                                title = tr("قالب الاستيراد"),
                                                fileName = "cashier-products-template.csv",
                                                mimeType = "text/csv"
                                            ) { ProductImporter.templateCsv() }
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            }
            item {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InventorySummaryCard(
                        label = tr("وحدات بالمخزون"),
                        value = cashierGrouped(inventoryUnits),
                        icon = Icons.Filled.Inventory,
                        color = cashierAccentTextColor(),
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    InventorySummaryCard(
                        label = tr("قرب النفاد"),
                        value = cashierGrouped(lowStockCount),
                        icon = Icons.Filled.WarningAmber,
                        color = cashierWarningColor(),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            filter = if (filter == ProductFilter.LOW_STOCK) {
                                ProductFilter.ALL
                            } else {
                                ProductFilter.LOW_STOCK
                            }
                        }
                    )
                    InventorySummaryCard(
                        label = tr("نفدت"),
                        value = cashierGrouped(outOfStockCount),
                        icon = Icons.Filled.Delete,
                        color = cashierDangerColor(),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            filter = if (filter == ProductFilter.OUT_OF_STOCK) {
                                ProductFilter.ALL
                            } else {
                                ProductFilter.OUT_OF_STOCK
                            }
                        }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            icon = Icons.Filled.Payments,
                            color = cashierAccentTextColor(),
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("قيمة المخزون بسعر البيع"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            MoneyText(
                                inventoryValueMinor,
                                baseCurrency,
                                maxLines = 2,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
            item {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(
                        horizontal = 16.dp, vertical = 14.dp
                    )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            icon = Icons.Filled.FactCheck,
                            color = cashierAccentTextColor(),
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("جرد المخزون"),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                tr("عدّ الكميات الفعلية وقارنها بالمخزون المسجل، ثم يعتمد المدير الفروقات."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onOpenStocktake,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(tr("بدء الجرد"), maxLines = 1)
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
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        ProductFilterChip(
                            label = trf("الكل (%s)", cashierGrouped(stockFacetBase.size)),
                            selected = filter == ProductFilter.ALL,
                            onClick = { filter = ProductFilter.ALL }
                        )
                    }
                    item {
                        ProductFilterChip(
                            label = trf(
                                "قرب النفاد (%s)",
                                cashierGrouped(
                                    stockFacetBase.count { isLowStock(it) }
                                )
                            ),
                            selected = filter == ProductFilter.LOW_STOCK,
                            onClick = { filter = ProductFilter.LOW_STOCK }
                        )
                    }
                    item {
                        ProductFilterChip(
                            label = trf(
                                "نفدت (%s)",
                                cashierGrouped(
                                    stockFacetBase.count {
                                        isOutOfStock(it)
                                    }
                                )
                            ),
                            selected = filter == ProductFilter.OUT_OF_STOCK,
                            onClick = { filter = ProductFilter.OUT_OF_STOCK }
                        )
                    }
                    item {
                        ProductFilterChip(
                            label = trf(
                                "المنتهية وقرب الانتهاء (%s)",
                                cashierGrouped(
                                    stockFacetBase.count {
                                        Expiry.needsAlert(
                                            it.expiryDate, nowMillis
                                        )
                                    }
                                )
                            ),
                            selected =
                                filter == ProductFilter.EXPIRY_ALERTS,
                            onClick = {
                                filter = ProductFilter.EXPIRY_ALERTS
                            }
                        )
                    }
                    item {
                        ProductFilterChip(
                            label = trf(
                                "قرب الانتهاء (%s)",
                                cashierGrouped(
                                    stockFacetBase.count {
                                        Expiry.isExpiringSoon(
                                            it.expiryDate, nowMillis
                                        )
                                    }
                                )
                            ),
                            selected =
                                filter == ProductFilter.EXPIRING_SOON,
                            onClick = {
                                filter = ProductFilter.EXPIRING_SOON
                            }
                        )
                    }
                    item {
                        ProductFilterChip(
                            label = trf(
                                "منتهية الصلاحية (%s)",
                                cashierGrouped(
                                    stockFacetBase.count {
                                        Expiry.isExpired(
                                            it.expiryDate, nowMillis
                                        )
                                    }
                                )
                            ),
                            selected = filter == ProductFilter.EXPIRED,
                            onClick = {
                                filter = ProductFilter.EXPIRED
                            }
                        )
                    }
                    items(categories, key = { it }) { category ->
                        ProductFilterChip(
                            label = category + " (" +
                                cashierGrouped(categoryCounts[category] ?: 0) +
                                ")",
                            selected = selectedCategory == category,
                            onClick = {
                                selectedCategory =
                                    if (selectedCategory == category) null else category
                            }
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
                // products at all; offer one tap back to the full list.
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.Inventory,
                            title = if (query.isNotBlank()) {
                                tr("لا توجد نتائج للبحث")
                            } else {
                                tr("لا توجد نتائج مطابقة")
                            },
                            message = if (query.isNotBlank()) {
                                tr("جرّب كلمة بحث مختلفة.")
                            } else {
                                tr("غيّر كلمة البحث أو الفلاتر المختارة.")
                            },
                            actionLabel = tr("عرض الكل"),
                            onAction = {
                                query = ""
                                filter = ProductFilter.ALL
                                selectedCategory = null
                            }
                        )
                    }
                }
            } else if (products.isEmpty() && !initialLoadDone) {
                item { LoadingSkeleton(height = 220.dp) }
            } else if (products.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.Inventory,
                            title = tr("لا توجد منتجات بعد"),
                            message = if (isManager) {
                                tr("أضف أول منتج ليظهر في الكاشير والمخزون.")
                            } else {
                                tr("لم يضف المدير أي منتجات بعد.")
                            },
                            actionLabel = if (isManager) tr("إضافة منتج") else null,
                            onAction = if (isManager) {
                                {
                                    editing = null
                                    showEditor = true
                                }
                            } else {
                                null
                            }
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
                            ProductListCard(
                                product = entry,
                                currency = baseCurrency,
                                isManager = isManager,
                                variantStock = variantStockOf(entry),
                                hasLowVariant =
                                    variantsByProduct[entry.id]
                                        .orEmpty().any {
                                            it.stock <=
                                                entry.lowStockThreshold
                                        },
                                onEdit = {
                                    editing = entry
                                    showEditor = true
                                },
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

    if (showEditor && isManager) {
        ProductEditorSheet(
            product = editing,
            currency = baseCurrency,
            repository = repository,
            viewModel = viewModel,
            onDismiss = { showEditor = false },
            onSave = { product, onResult ->
                viewModel.saveProduct(product) { success ->
                    onResult(success)
                    if (success) showEditor = false
                }
            }
        )
    }

    importPreview?.let { preview ->
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { if (!importing) importPreview = null },
            icon = {
                Icon(
                    Icons.Filled.UploadFile,
                    contentDescription = null,
                    tint = cashierAccentTextColor()
                )
            },
            title = { Text(tr("معاينة الاستيراد")) },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        tr("الاستيراد من ملف CSV أو Excel — حمّل القالب، املأه، ثم استورده. المطابقة بالباركود فقط: المنتج الموجود بالباركود نفسه يُحدّث ولا يتكرر، وبدون باركود أو بباركود جديد يُضاف منتجاً جديداً حتى لو تشابه الاسم."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        trf(
                            "تم العثور على %s منتج في الملف.",
                            preview.rows.size
                        ),
                        fontWeight = FontWeight.Bold
                    )
                    preview.rows.take(5).forEach { row ->
                        Text(
                            trf(
                                "• %s — %s — الكمية %s",
                                row.name,
                                MoneyMath.format(row.priceMinor, baseCurrency),
                                row.quantity
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (preview.rows.size > 5) {
                        Text(
                            trf("…و%s منتج آخر", preview.rows.size - 5),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (preview.warnings.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            tr("تنبيهات من الملف:"),
                            fontWeight = FontWeight.Bold,
                            color = cashierWarningColor()
                        )
                        preview.warnings.take(10).forEach { warning ->
                            Text(
                                "• " + trRepo(warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (preview.warnings.size > 10) {
                            Text(
                                trf(
                                    "…و%s تنبيه آخر",
                                    preview.warnings.size - 10
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                    }
                    if (preview.rows.isEmpty()) {
                        Text(
                            tr("لا توجد منتجات صالحة في الملف — راجع القالب وحاول مجدداً."),
                            color = cashierDangerColor()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    enabled = preview.rows.isNotEmpty() && !importing,
                    onClick = {
                        importing = true
                        scope.launch {
                            try {
                                val report = repository.importProducts(
                                    preview.rows
                                )
                                importPreview = null
                                viewModel.syncNow(silent = true)
                                importReport = ImportReportUi(
                                    added = report.added,
                                    updated = report.updated,
                                    skipped = report.skipped,
                                    messages = report.messages
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                viewModel.showMessage(
                                    e.message?.takeIf { it.isNotBlank() }
                                        ?.let { trRepo(it) }
                                        ?: tr("فشل الاستيراد — لم تتغير المنتجات")
                                )
                            } finally {
                                importing = false
                            }
                        }
                    }
                ) {
                    Text(
                        if (importing) tr("جارٍ الاستيراد…")
                        else tr("تأكيد الاستيراد")
                    )
                }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    enabled = !importing,
                    onClick = { importPreview = null }
                ) { Text(tr("إلغاء")) }
            }
        )
    }

    importReport?.let { report ->
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { importReport = null },
            icon = {
                Icon(
                    Icons.Filled.Inventory,
                    contentDescription = null,
                    tint = cashierSuccessColor()
                )
            },
            title = { Text(tr("نتيجة الاستيراد")) },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(trf("أُضيف: %s منتج", report.added))
                    Text(trf("حُدّث: %s منتج", report.updated))
                    Text(trf("تُخطّي: %s منتج", report.skipped))
                    if (report.messages.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            tr("أسباب التخطي والتنبيهات:"),
                            fontWeight = FontWeight.Bold
                        )
                        report.messages.take(15).forEach { message ->
                            Text(
                                "• " + trRepo(message),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (report.messages.size > 15) {
                            Text(
                                trf(
                                    "…و%s رسالة أخرى",
                                    report.messages.size - 15
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { importReport = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("تمام"))
                }
            }
        )
    }

    toDelete?.let { product ->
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
            title = { Text(tr("حذف المنتج")) },
            text = {
                val stockUnits = product.stock.coerceAtLeast(0) +
                    variantStockOf(product)
                Text(
                    trf("هل تريد حذف \"%s\" نهائياً من المخزون؟ ", product.name) +
                        if (stockUnits > 0) {
                            trf(
                                "لديه مخزون حالي (%s وحدة) وسيُفقد نهائياً مع الحذف. ",
                                cashierGrouped(stockUnits)
                            )
                        } else {
                            ""
                        } +
                        tr("لن تتأثر عمليات البيع السابقة.")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProduct(product) { success ->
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
private fun InventorySummaryCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    AppCard(
        modifier = modifier,
        contentPadding = PaddingValues(13.dp),
        onClick = onClick
    ) {
        Column {
            IconBadge(icon = icon, color = color, size = 38.dp, iconSize = 20.dp)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProductFilterChip(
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
private fun ProductListCard(
    product: Product,
    currency: CurrencyInfo,
    isManager: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    variantStock: Int = 0,
    hasLowVariant: Boolean = false
) {
    // Base + variant pools: a product whose stock lives in variants
    // must not read as out of stock / low from product.stock alone.
    val effectiveStock =
        product.stock.coerceAtLeast(0) + variantStock.coerceAtLeast(0)
    val outOfStock = effectiveStock <= 0
    val lowStock = !outOfStock && (
        effectiveStock <= product.lowStockThreshold || hasLowVariant
        )
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                InitialAvatar(product.name, size = 42.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        product.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (product.category.isNotBlank()) {
                        Text(
                            product.category,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (product.barcode.isNotBlank()) {
                        Text(
                            product.barcode,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDirection = TextDirection.Ltr
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        tr("سعر البيع"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MoneyText(
                        product.priceMinor,
                        currency,
                        maxLines = 2,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (isManager) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            tr("التكلفة"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MoneyText(
                            product.costMinor,
                            currency,
                            maxLines = 2,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = when {
                        outOfStock -> tr("نفد من المخزون")
                        lowStock -> trf(
                            "قرب النفاد • %s",
                            cashierGrouped(effectiveStock)
                        )
                        else -> trf(
                            "المخزون %s",
                            cashierGrouped(effectiveStock)
                        )
                    },
                    color = when {
                        outOfStock -> cashierDangerColor()
                        lowStock -> cashierWarningColor()
                        else -> cashierSuccessColor()
                    },
                    icon = if (lowStock || outOfStock) {
                        Icons.Filled.WarningAmber
                    } else {
                        null
                    }
                )
                if (product.soldByWeight) {
                    StatusPill(
                        text = tr("بالوزن"),
                        color = cashierAccentTextColor(),
                        icon = Icons.Filled.Scale
                    )
                }
                product.expiryDate?.let { expiry ->
                    val days = Expiry.daysUntil(
                        expiry, System.currentTimeMillis()
                    )
                    StatusPill(
                        text = when {
                            days < 0L -> trf(
                                "منتهية الصلاحية منذ %s يوم (%s)",
                                cashierGrouped(-days),
                                Expiry.format(expiry)
                            )
                            days == 0L -> trf(
                                "تنتهي اليوم (%s)",
                                Expiry.format(expiry)
                            )
                            days <= Expiry.EXPIRING_SOON_DAYS -> trf(
                                "تنتهي خلال %s يوم (%s)",
                                cashierGrouped(days),
                                Expiry.format(expiry)
                            )
                            else -> trf(
                                "الصلاحية حتى %s",
                                Expiry.format(expiry)
                            )
                        },
                        color = when {
                            days < 0L -> cashierDangerColor()
                            days <= Expiry.EXPIRING_SOON_DAYS ->
                                cashierWarningColor()
                            else ->
                                MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        icon = Icons.Filled.EventBusy
                    )
                }
            }
            if (isManager) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = cashierAccentTextColor()
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            tr("تعديل"),
                            color = cashierAccentTextColor(),
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = trf("حذف %s", product.name),
                            tint = cashierDangerColor()
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProductEditorSheet(
    product: Product?,
    currency: CurrencyInfo,
    repository: CashierRepository,
    viewModel: CashierViewModel,
    onDismiss: () -> Unit,
    onSave: (Product, (Boolean) -> Unit) -> Unit
) {
    val businessPreset by viewModel.businessPreset.collectAsState()
    val suggestedCategories by viewModel.suggestedCategories
        .collectAsState()
    var name by rememberSaveable(product?.id) { mutableStateOf(product?.name ?: "") }
    var barcode by rememberSaveable(product?.id) { mutableStateOf(product?.barcode ?: "") }
    var category by rememberSaveable(product?.id) { mutableStateOf(product?.category ?: "") }
    var cost by rememberSaveable(product?.id) {
        mutableStateOf(
            product?.let { MoneyMath.formatPlain(it.costMinor, currency.digits) } ?: ""
        )
    }
    var price by rememberSaveable(product?.id) {
        mutableStateOf(
            product?.let { MoneyMath.formatPlain(it.priceMinor, currency.digits) } ?: ""
        )
    }
    var stock by rememberSaveable(product?.id) {
        mutableStateOf(product?.stock?.toString() ?: "")
    }
    var threshold by rememberSaveable(product?.id) {
        mutableStateOf(product?.lowStockThreshold?.toString() ?: "5")
    }
    var soldByWeight by rememberSaveable(product?.id) {
        // Business preset default (grocery: sold by weight on).
        mutableStateOf(
            product?.soldByWeight ?: businessPreset.weightDefault
        )
    }
    var scaleCode by rememberSaveable(product?.id) {
        mutableStateOf(product?.scaleCode ?: "")
    }
    var expiryText by rememberSaveable(product?.id) {
        mutableStateOf(
            product?.expiryDate?.let { Expiry.format(it) } ?: ""
        )
    }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showExpiryPicker by remember { mutableStateOf(false) }

    EditorSheet(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Filled.Inventory,
                    color = cashierAccentTextColor(),
                    size = 40.dp,
                    iconSize = 20.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (product == null) tr("إضافة منتج جديد") else tr("تعديل المنتج"),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        tr("بيانات المنتج والسعر والمخزون"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AppTextField(
                value = name,
                onValueChange = { name = it },
                label = tr("اسم المنتج"),
                // Example follows the shop business type
                // (clothing: shirt, pharmacy: medicine, ...).
                placeholder = tr(businessPreset.productNameExampleAr),
                leadingIcon = Icons.Filled.Inventory,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                isError = error == tr("اكتب اسم المنتج")
            )
            AppTextField(
                value = barcode,
                onValueChange = { barcode = it.trim() },
                label = tr("الباركود"),
                leadingIcon = Icons.Filled.QrCode2,
                trailingIcon = {
                    IconButton(
                        onClick = { showScanner = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Filled.QrCodeScanner,
                            contentDescription = tr("مسح الباركود بالكاميرا"),
                            tint = cashierAccentTextColor()
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrect = false,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )
            AppTextField(
                value = category,
                onValueChange = { category = it },
                label = tr("الفئة"),
                leadingIcon = Icons.Filled.Category,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )
            if (suggestedCategories.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestedCategories.forEach { suggested ->
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = category == suggested,
                            onClick = { category = suggested },
                            label = { Text(tr(suggested)) }
                        )
                    }
                }
            }
            Text(
                trf(
                    "الوحدة الافتراضية لنشاطك: %s",
                    tr(businessPreset.defaultUnitAr)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (businessPreset.expiryTracking) {
                Text(
                    tr("تتبّع تاريخ الصلاحية مفعّل لنشاطك — راجع تواريخ الانتهاء عند الاستلام والجرد."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (businessPreset.variantsEmphasis) {
                Text(
                    tr("نشاطك يعتمد على المتغيرات — أضف المقاسات والألوان كمتغيرات بعد حفظ المنتج."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = cost,
                    onValueChange = { cost = cashierMoneyInput(it) },
                    label = trf("التكلفة (%s)", currency.displaySymbol()),
                    leadingIcon = Icons.Filled.Payments,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        autoCorrect = false,
                        imeAction = ImeAction.Next
                    ),
                    isError = error == tr("سعر التكلفة غير صحيح"),
                    modifier = Modifier.weight(1f)
                )
                AppTextField(
                    value = price,
                    onValueChange = { price = cashierMoneyInput(it) },
                    label = trf("سعر البيع (%s)", currency.displaySymbol()),
                    leadingIcon = Icons.Filled.Sell,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        autoCorrect = false,
                        imeAction = ImeAction.Next
                    ),
                    isError = error == tr("اكتب سعر البيع") ||
                        error == tr("سعر البيع غير صحيح"),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = stock,
                    onValueChange = { stock = cashierWholeNumberInput(it) },
                    label = tr("المخزون الحالي"),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        autoCorrect = false,
                        imeAction = ImeAction.Next
                    ),
                    isError = error ==
                        tr("المخزون يجب أن يكون رقماً صحيحاً لا يقل عن صفر"),
                    modifier = Modifier.weight(1f)
                )
                AppTextField(
                    value = threshold,
                    onValueChange = {
                        threshold = cashierWholeNumberInput(it)
                    },
                    label = tr("حد تنبيه النفاد"),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        autoCorrect = false,
                        imeAction = ImeAction.Done
                    ),
                    isError = error ==
                        tr("حد التنبيه يجب أن يكون رقماً صحيحاً لا يقل عن صفر"),
                    modifier = Modifier.weight(1f)
                )
            }

            // ---- Expiry date (v1.10.15; day-month-year v1.10.19) ----
            // Stored as epoch millis (UTC day) exactly as before;
            // only the text shown/typed is dd-MM-yyyy, and the
            // calendar button opens a Material date picker.
            AppTextField(
                value = expiryText,
                onValueChange = { value ->
                    // Digits (Latin or Arabic-Indic) and dashes only.
                    expiryText = value.filter { ch ->
                        ch.isDigit() || ch == '-' ||
                            ch in '٠'..'٩' || ch in '۰'..'۹'
                    }.take(10)
                },
                label = tr("تاريخ انتهاء الصلاحية (اختياري)"),
                placeholder = tr("مثال: 31-12-2026"),
                leadingIcon = Icons.Filled.EventBusy,
                trailingIcon = {
                    IconButton(
                        onClick = { showExpiryPicker = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Filled.CalendarMonth,
                            contentDescription =
                                tr("اختيار تاريخ انتهاء الصلاحية"),
                            tint = cashierAccentTextColor()
                        )
                    }
                },
                supportingText = tr(
                    "بصيغة يوم-شهر-سنة، مثال: 31-12-2026. اضغط أيقونة التقويم للاختيار، ويظهر تنبيه قبل الانتهاء بـ30 يوماً."
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    autoCorrect = false,
                    imeAction = ImeAction.Next
                ),
                isError = error ==
                    tr("تاريخ انتهاء الصلاحية غير صحيح — اكتبه بصيغة 31-12-2026"),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showExpiryPicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                ) {
                    Icon(
                        Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(tr("اختيار التاريخ"), maxLines = 1)
                }
                if (expiryText.isNotBlank()) {
                    OutlinedButton(
                        onClick = { expiryText = "" },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                    ) {
                        Text(tr("مسح التاريخ"), maxLines = 1)
                    }
                }
            }

            // ---- Sold by weight / scale barcode (v1.9.0) ----
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        icon = Icons.Filled.Scale,
                        color = cashierAccentTextColor(),
                        size = 40.dp,
                        iconSize = 21.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("يباع بالوزن"),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            tr("سعر البيع يكون سعر الكيلو، والميزان يطبع الوزن أو السعر داخل الباركود."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = soldByWeight,
                        onCheckedChange = { soldByWeight = it }
                    )
                }
                if (soldByWeight) {
                    Spacer(modifier = Modifier.height(10.dp))
                    AppTextField(
                        value = scaleCode,
                        onValueChange = { value ->
                            scaleCode = cashierWholeNumberInput(value)
                        },
                        label = tr("كود الميزان"),
                        placeholder = tr("مثال: 00123"),
                        leadingIcon = Icons.Filled.QrCode2,
                        supportingText = tr("الرقم المعرّف للصنف داخل باركود الميزان، كما هو مضبوط في الميزان."),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            autoCorrect = false,
                            imeAction = ImeAction.Done
                        ),
                        isError = error ==
                            tr("اكتب كود الميزان للمنتج الموزون"),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // ---- Variants & add-ons (v1.9.0, saved products only) ----
            if (product != null && product.id != 0L) {
                VariantsSection(
                    product = product,
                    currency = currency,
                    repository = repository,
                    viewModel = viewModel
                )
                AddonsSection(
                    product = product,
                    currency = currency,
                    repository = repository,
                    viewModel = viewModel
                )
            } else {
                Text(
                    tr("احفظ المنتج أولاً، ثم عدّله لإضافة المتغيرات (مقاسات/نكهات) والإضافات."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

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

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = tr("إلغاء"),
                    onClick = onDismiss,
                    enabled = !saving,
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = if (product == null) tr("إضافة المنتج") else tr("حفظ التعديلات"),
                    enabled = !saving,
                    loading = saving,
                    onClick = {
                        val costMinor = MoneyMath.parse(cost, currency.digits)
                        val priceMinor = MoneyMath.parse(price, currency.digits)
                        val stockValue = stock.toIntOrNull()
                        val thresholdValue = threshold.toIntOrNull()
                        when {
                            name.isBlank() -> error = tr("اكتب اسم المنتج")
                            cost.isNotBlank() && costMinor == null ->
                                error = tr("سعر التكلفة غير صحيح")
                            price.isBlank() || priceMinor == 0L ->
                                error = tr("اكتب سعر البيع")
                            priceMinor == null ->
                                error = tr("سعر البيع غير صحيح")
                            stock.isNotBlank() &&
                                (stockValue == null || stockValue < 0) ->
                                error = tr("المخزون يجب أن يكون رقماً صحيحاً لا يقل عن صفر")
                            threshold.isNotBlank() &&
                                (thresholdValue == null || thresholdValue < 0) ->
                                error = tr("حد التنبيه يجب أن يكون رقماً صحيحاً لا يقل عن صفر")
                            soldByWeight && scaleCode.isBlank() ->
                                error = tr("اكتب كود الميزان للمنتج الموزون")
                            expiryText.isNotBlank() &&
                                Expiry.parse(expiryText) == null ->
                                error = tr("تاريخ انتهاء الصلاحية غير صحيح — اكتبه بصيغة 31-12-2026")
                            else -> {
                                saving = true
                                onSave(
                                (product ?: Product(name = name)).copy(
                                    name = name.trim(),
                                    barcode = barcode.trim(),
                                    category = category.trim(),
                                    costMinor = costMinor ?: 0L,
                                    priceMinor = priceMinor ?: 0L,
                                    stock = stockValue ?: 0,
                                    lowStockThreshold = thresholdValue ?: 5,
                                    soldByWeight = soldByWeight,
                                    scaleCode = if (soldByWeight) {
                                        scaleCode.trim()
                                    } else {
                                        ""
                                    },
                                    expiryDate = if (
                                        expiryText.isBlank()
                                    ) {
                                        null
                                    } else {
                                        Expiry.parse(expiryText)
                                    }
                                )
                                ) { success ->
                                    saving = false
                                    if (!success) {
                                        error = tr("تعذّر حفظ المنتج — حاول مجدداً")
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

    if (showScanner) {
        BarcodeScannerDialog(
            onDismiss = { showScanner = false },
            onScanned = { code ->
                barcode = code
                showScanner = false
            }
        )
    }

    if (showExpiryPicker) {
        ExpiryDatePickerDialog(
            // Seed from the typed/stored date when valid, else today.
            initialMillis = Expiry.parse(expiryText)
                ?: product?.expiryDate,
            onDismiss = { showExpiryPicker = false },
            onPicked = { pickedMillis ->
                expiryText = Expiry.format(pickedMillis)
                if (error == tr(
                        "تاريخ انتهاء الصلاحية غير صحيح — اكتبه بصيغة 31-12-2026"
                    )
                ) {
                    error = null
                }
                showExpiryPicker = false
            }
        )
    }
}

/**
 * Material 3 calendar picker for the expiry date (v1.10.19).
 * [initialMillis] and the picked value are UTC-midnight epoch
 * millis — the same representation [Expiry] stores — so the picked
 * day converts straight to dd-MM-yyyy text with no timezone shift.
 * Calendar only (no typed-input mode): manual typing stays in the
 * editor field, where the format is day-month-year.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpiryDatePickerDialog(
    initialMillis: Long?,
    onDismiss: () -> Unit,
    onPicked: (Long) -> Unit
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis
            ?: Expiry.todayUtcMillis(System.currentTimeMillis()),
        yearRange = 2000..2100
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let(onPicked)
                },
                enabled = pickerState.selectedDateMillis != null,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(tr("تأكيد"))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(tr("إلغاء"))
            }
        }
    ) {
        DatePicker(
            state = pickerState,
            showModeToggle = false,
            title = {
                Text(
                    tr("اختيار تاريخ انتهاء الصلاحية"),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(
                        start = 24.dp,
                        end = 12.dp,
                        top = 20.dp
                    )
                )
            }
        )
    }
}

// ---------------------------------------------------------------------------
// v1.9.0: import preview/report state, variants & add-ons editors
// ---------------------------------------------------------------------------

private data class ImportPreview(
    val rows: List<ImportedProduct>,
    val warnings: List<String>
)

private data class ImportReportUi(
    val added: Int,
    val updated: Int,
    val skipped: Int,
    val messages: List<String>
)

/** Display name of a picked document, for .csv/.xlsx detection. */
private fun queryDisplayName(
    context: android.content.Context,
    uri: android.net.Uri
): String {
    return try {
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) ?: "" else ""
        } ?: ""
    } catch (e: Exception) {
        ""
    }
}

/** Collapsible section used for the advanced product editors. */
@Composable
private fun ExpandableSection(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(
                    icon = icon,
                    color = cashierAccentTextColor(),
                    size = 40.dp,
                    iconSize = 21.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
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
                StatusPill(
                    text = cashierGrouped(count),
                    color = cashierAccentTextColor()
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) {
                        Icons.Filled.ExpandLess
                    } else {
                        Icons.Filled.ExpandMore
                    },
                    contentDescription = if (expanded) {
                        tr("طيّ القسم")
                    } else {
                        tr("فتح القسم")
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (expanded) {
                Spacer(modifier = Modifier.height(12.dp))
                content()
            }
        }
    }
}

@Composable
private fun VariantsSection(
    product: Product,
    currency: CurrencyInfo,
    repository: CashierRepository,
    viewModel: CashierViewModel
) {
    val allVariants by repository.observeVariants()
        .catch { e ->
            if (e is CancellationException) throw e
            viewModel.showMessage(tr("تعذّرت قراءة بيانات المحل"))
            emit(emptyList())
        }
        .collectAsState(initial = emptyList())
    val variants = remember(allVariants, product.id) {
        allVariants.filter { it.productId == product.id }
    }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<ProductVariant?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<ProductVariant?>(null) }

    ExpandableSection(
        title = tr("المتغيرات"),
        subtitle = tr("مقاسات أو نكهات بسعر ومخزون وباركود خاص لكل متغير"),
        icon = Icons.Filled.Layers,
        count = variants.size
    ) {
        if (variants.isEmpty()) {
            Text(
                tr("لا توجد متغيرات بعد — أضف أول متغير."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
        variants.forEach { variant ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        variant.name,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        trf("المخزون %s", cashierGrouped(variant.stock)) +
                            if (variant.barcode.isNotBlank()) {
                                "  •  " + variant.barcode
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    MoneyText(
                        variant.priceMinor,
                        currency,
                        maxLines = 2,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = {
                        editing = variant
                        showEditor = true
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = trf("تعديل %s", variant.name),
                        tint = cashierAccentTextColor()
                    )
                }
                IconButton(
                    onClick = { toDelete = variant },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = trf("حذف %s", variant.name),
                        tint = cashierDangerColor()
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        SecondaryButton(
            text = tr("إضافة متغير"),
            icon = Icons.Filled.Add,
            onClick = {
                editing = null
                showEditor = true
            },
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showEditor) {
        VariantEditorDialog(
            product = product,
            variant = editing,
            currency = currency,
            onDismiss = { showEditor = false },
            onSave = { variant, onResult ->
                if (viewModel.isManager()) {
                    scope.launch {
                        try {
                            // Throws on a duplicate barcode.
                            repository.saveVariant(variant)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            viewModel.showMessage(
                                e.message?.takeIf { it.isNotBlank() }
                                    ?.let { trRepo(it) }
                                    ?: tr("تعذّر حفظ المتغير — حاول مجدداً")
                            )
                            onResult(false)
                            return@launch
                        }
                        viewModel.showMessage(tr("تم حفظ المتغير"))
                        viewModel.syncNow(silent = true)
                        onResult(true)
                        showEditor = false
                    }
                } else {
                    onResult(false)
                }
            }
        )
    }
    toDelete?.let { variant ->
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { toDelete = null },
            title = { Text(tr("حذف المتغير")) },
            text = {
                Text(
                    trf(
                        "هل تريد حذف المتغير \"%s\" نهائياً؟",
                        variant.name
                    ) + if (variant.stock > 0) {
                        " " + trf(
                            "لديه مخزون حالي (%s وحدة) وسيُفقد نهائياً مع الحذف.",
                            cashierGrouped(variant.stock)
                        )
                    } else {
                        ""
                    }
                )
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        if (viewModel.isManager()) {
                            scope.launch {
                                try {
                                    repository.deleteVariant(
                                        variant,
                                        confirmedWithStock = true
                                    )
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    viewModel.showMessage(
                                        e.message?.takeIf { it.isNotBlank() }
                                            ?.let { trRepo(it) }
                                            ?: tr("تعذّر حذف المتغير — حاول مجدداً")
                                    )
                                    return@launch
                                }
                                viewModel.showMessage(tr("تم حذف المتغير"))
                                viewModel.syncNow(silent = true)
                                toDelete = null
                            }
                        }
                    }
                ) {
                    Text(tr("حذف نهائياً"), color = cashierDangerColor())
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { toDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }
}

@Composable
private fun VariantEditorDialog(
    product: Product,
    variant: ProductVariant?,
    currency: CurrencyInfo,
    onDismiss: () -> Unit,
    onSave: (ProductVariant, (Boolean) -> Unit) -> Unit
) {
    var name by rememberSaveable(variant?.id) { mutableStateOf(variant?.name ?: "") }
    var price by rememberSaveable(variant?.id) {
        mutableStateOf(
            variant?.let {
                MoneyMath.formatPlain(it.priceMinor, currency.digits)
            } ?: ""
        )
    }
    var cost by rememberSaveable(variant?.id) {
        mutableStateOf(
            variant?.let {
                MoneyMath.formatPlain(it.costMinor, currency.digits)
            } ?: ""
        )
    }
    var stock by rememberSaveable(variant?.id) {
        mutableStateOf(variant?.stock?.toString() ?: "")
    }
    var barcode by rememberSaveable(variant?.id) {
        mutableStateOf(variant?.barcode ?: "")
    }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    AlertDialog(
        shape = RoundedCornerShape(MzRadius.xl),
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                if (variant == null) tr("إضافة متغير") else tr("تعديل المتغير")
            )
        },
        text = {
            Column(
                modifier = Modifier.imePadding().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = tr("اسم المتغير"),
                    placeholder = tr("مثال: كبير / صغير / نكهة مانجو"),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    isError = error == tr("اكتب اسم المتغير"),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTextField(
                        value = price,
                        onValueChange = { price = cashierMoneyInput(it) },
                        label = trf("سعر البيع (%s)", currency.displaySymbol()),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            autoCorrect = false,
                            imeAction = ImeAction.Next
                        ),
                        isError = error == tr("اكتب سعر البيع") ||
                            error == tr("سعر البيع غير صحيح"),
                        modifier = Modifier.weight(1f)
                    )
                    AppTextField(
                        value = cost,
                        onValueChange = { cost = cashierMoneyInput(it) },
                        label = trf("التكلفة (%s)", currency.displaySymbol()),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            autoCorrect = false,
                            imeAction = ImeAction.Next
                        ),
                        isError = error == tr("سعر التكلفة غير صحيح"),
                        modifier = Modifier.weight(1f)
                    )
                }
                AppTextField(
                    value = stock,
                    onValueChange = { stock = cashierWholeNumberInput(it) },
                    label = tr("المخزون الحالي"),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        autoCorrect = false,
                        imeAction = ImeAction.Next
                    ),
                    isError = error ==
                        tr("المخزون يجب أن يكون رقماً صحيحاً لا يقل عن صفر"),
                    modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
                    value = barcode,
                    onValueChange = { barcode = it.trim() },
                    label = tr("الباركود"),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrect = false,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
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
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                modifier = Modifier.heightIn(min = 48.dp),
                onClick = {
                    if (saving) return@TextButton
                    val priceMinor = MoneyMath.parse(price, currency.digits)
                    val costMinor = MoneyMath.parse(cost, currency.digits)
                    val stockValue = stock.toIntOrNull()
                    when {
                        name.isBlank() ->
                            error = tr("اكتب اسم المتغير")
                        price.isBlank() || priceMinor == 0L ->
                            error = tr("اكتب سعر البيع")
                        priceMinor == null ->
                            error = tr("سعر البيع غير صحيح")
                        cost.isNotBlank() && costMinor == null ->
                            error = tr("سعر التكلفة غير صحيح")
                        stock.isNotBlank() &&
                            (stockValue == null || stockValue < 0) ->
                            error = tr(
                                "المخزون يجب أن يكون رقماً صحيحاً لا يقل عن صفر"
                            )
                        else -> {
                            saving = true
                            onSave(
                                ProductVariant(
                                    id = variant?.id ?: 0L,
                                    productId = product.id,
                                    name = name.trim(),
                                    priceMinor = priceMinor ?: 0L,
                                    costMinor = costMinor ?: 0L,
                                    stock = stockValue ?: 0,
                                    barcode = barcode.trim()
                                )
                            ) { success ->
                                saving = false
                                if (!success) {
                                    error = tr("تعذّر حفظ المتغير — حاول مجدداً")
                                }
                            }
                        }
                    }
                }
            ) { Text(tr("حفظ")) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(tr("إلغاء")) }
        }
    )
}

@Composable
private fun AddonsSection(
    product: Product,
    currency: CurrencyInfo,
    repository: CashierRepository,
    viewModel: CashierViewModel
) {
    val allAddons by repository.observeAddons()
        .catch { e ->
            if (e is CancellationException) throw e
            viewModel.showMessage(tr("تعذّرت قراءة بيانات المحل"))
            emit(emptyList())
        }
        .collectAsState(initial = emptyList())
    val addons = remember(allAddons, product.id) {
        allAddons.filter { it.productId == product.id }
    }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<ProductAddon?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<ProductAddon?>(null) }

    ExpandableSection(
        title = tr("الإضافات"),
        subtitle = tr("إضافات اختيارية بسعر إضافي عند البيع، مثل جبن أو صوص"),
        icon = Icons.Filled.Extension,
        count = addons.size
    ) {
        if (addons.isEmpty()) {
            Text(
                tr("لا توجد إضافات بعد — أضف أول إضافة."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
        addons.forEach { addon ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        addon.name,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (addon.active) tr("مفعّلة") else tr("موقوفة"),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (addon.active) {
                            cashierSuccessColor()
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    MoneyText(
                        addon.priceMinor,
                        currency,
                        maxLines = 2,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = {
                        editing = addon
                        showEditor = true
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = trf("تعديل %s", addon.name),
                        tint = cashierAccentTextColor()
                    )
                }
                IconButton(
                    onClick = { toDelete = addon },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = trf("حذف %s", addon.name),
                        tint = cashierDangerColor()
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        SecondaryButton(
            text = tr("إضافة إضافة"),
            icon = Icons.Filled.Add,
            onClick = {
                editing = null
                showEditor = true
            },
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showEditor) {
        AddonEditorDialog(
            product = product,
            addon = editing,
            currency = currency,
            onDismiss = { showEditor = false },
            onSave = { addon, onResult ->
                if (viewModel.isManager()) {
                    scope.launch {
                        try {
                            repository.saveAddon(addon)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            viewModel.showMessage(
                                e.message?.takeIf { it.isNotBlank() }
                                    ?.let { trRepo(it) }
                                    ?: tr("تعذّر حفظ الإضافة — حاول مجدداً")
                            )
                            onResult(false)
                            return@launch
                        }
                        viewModel.showMessage(tr("تم حفظ الإضافة"))
                        viewModel.syncNow(silent = true)
                        onResult(true)
                        showEditor = false
                    }
                } else {
                    onResult(false)
                }
            }
        )
    }
    toDelete?.let { addon ->
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { toDelete = null },
            title = { Text(tr("حذف الإضافة")) },
            text = {
                Text(trf("هل تريد حذف الإضافة \"%s\" نهائياً؟", addon.name))
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        if (viewModel.isManager()) {
                            scope.launch {
                                try {
                                    repository.deleteAddon(addon)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    viewModel.showMessage(
                                        e.message?.takeIf { it.isNotBlank() }
                                            ?.let { trRepo(it) }
                                            ?: tr("تعذّر حذف الإضافة — حاول مجدداً")
                                    )
                                    return@launch
                                }
                                viewModel.showMessage(tr("تم حذف الإضافة"))
                                viewModel.syncNow(silent = true)
                                toDelete = null
                            }
                        }
                    }
                ) {
                    Text(tr("حذف نهائياً"), color = cashierDangerColor())
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { toDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }
}

@Composable
private fun AddonEditorDialog(
    product: Product,
    addon: ProductAddon?,
    currency: CurrencyInfo,
    onDismiss: () -> Unit,
    onSave: (ProductAddon, (Boolean) -> Unit) -> Unit
) {
    var name by rememberSaveable(addon?.id) { mutableStateOf(addon?.name ?: "") }
    var price by rememberSaveable(addon?.id) {
        mutableStateOf(
            addon?.let {
                MoneyMath.formatPlain(it.priceMinor, currency.digits)
            } ?: ""
        )
    }
    var active by rememberSaveable(addon?.id) { mutableStateOf(addon?.active ?: true) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    AlertDialog(
        shape = RoundedCornerShape(MzRadius.xl),
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                if (addon == null) tr("إضافة إضافة") else tr("تعديل الإضافة")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = tr("اسم الإضافة"),
                    placeholder = tr("مثال: جبن إضافي"),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    isError = error == tr("اكتب اسم الإضافة"),
                    modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
                    value = price,
                    onValueChange = { price = cashierMoneyInput(it) },
                    label = trf("سعر الإضافة (%s)", currency.displaySymbol()),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        autoCorrect = false,
                        imeAction = ImeAction.Done
                    ),
                    isError = error == tr("سعر الإضافة غير صحيح"),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr("مفعّلة"), fontWeight = FontWeight.SemiBold)
                        Text(
                            tr("تظهر للكاشير عند بيع هذا المنتج"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = active,
                        onCheckedChange = { active = it }
                    )
                }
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
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                modifier = Modifier.heightIn(min = 48.dp),
                onClick = {
                    if (saving) return@TextButton
                    val priceMinor = MoneyMath.parse(price, currency.digits)
                    when {
                        name.isBlank() -> error = tr("اكتب اسم الإضافة")
                        price.isNotBlank() && priceMinor == null ->
                            error = tr("سعر الإضافة غير صحيح")
                        else -> {
                            saving = true
                            onSave(
                                ProductAddon(
                                    id = addon?.id ?: 0L,
                                    productId = product.id,
                                    name = name.trim(),
                                    priceMinor = priceMinor ?: 0L,
                                    active = active
                                )
                            ) { success ->
                                saving = false
                                if (!success) {
                                    error = tr("تعذّر حفظ الإضافة — حاول مجدداً")
                                }
                            }
                        }
                    }
                }
            ) { Text(tr("حفظ")) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(tr("إلغاء")) }
        }
    )
}
