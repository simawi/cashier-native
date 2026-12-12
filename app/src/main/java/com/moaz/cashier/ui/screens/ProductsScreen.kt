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
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.WarningAmber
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
import com.moaz.cashier.data.Product
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.AdaptiveMaxWidth
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.rememberIsCompact
import com.moaz.cashier.ui.rememberIsExpanded
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.BarcodeScannerDialog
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

private enum class ProductFilter { ALL, LOW_STOCK, OUT_OF_STOCK }

/** Products and inventory, with manager-only editing preserved. */
@Composable
fun ProductsScreen(
    viewModel: CashierViewModel,
    openEditorSignal: Int = 0,
    onOpenEditorConsumed: () -> Unit = {}
) {
    val products by viewModel.products.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isManager = currentUser?.isManager == true

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ProductFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Product?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Product?>(null) }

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
    val lowStockCount = products.count {
        it.stock in 1..it.lowStockThreshold
    }
    val outOfStockCount = products.count { it.stock <= 0 }
    val inventoryUnits = products.sumOf { it.stock.coerceAtLeast(0) }
    val inventoryValueMinor = products.sumOf {
        it.priceMinor * it.stock.coerceAtLeast(0).toLong()
    }
    val filtered = remember(products, query, filter, selectedCategory) {
        products.filter { product ->
            val matchesQuery = query.isBlank() ||
                product.name.contains(query, ignoreCase = true) ||
                product.barcode.contains(query) ||
                product.category.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                ProductFilter.ALL -> true
                ProductFilter.LOW_STOCK ->
                    product.stock in 1..product.lowStockThreshold
                ProductFilter.OUT_OF_STOCK -> product.stock <= 0
            }
            val matchesCategory = selectedCategory == null ||
                product.category.trim() == selectedCategory
            matchesQuery && matchesFilter && matchesCategory
        }.sortedWith(
            compareBy<Product> { it.stock > it.lowStockThreshold }
                .thenBy { it.name.lowercase() }
        )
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
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (isManager) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editing = null
                        showEditor = true
                    },
                    containerColor = MzColors.Accent,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(tr("منتج جديد"))
                }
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
                bottom = 96.dp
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
                            text = trf("%s منتج", products.size),
                            color = MzColors.Accent,
                            icon = Icons.Filled.Inventory
                        )
                    }
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InventorySummaryCard(
                        label = tr("وحدات بالمخزون"),
                        value = inventoryUnits.toString(),
                        icon = Icons.Filled.Inventory,
                        color = MzColors.Accent,
                        modifier = Modifier.weight(1f)
                    )
                    InventorySummaryCard(
                        label = tr("قرب النفاد"),
                        value = lowStockCount.toString(),
                        icon = Icons.Filled.WarningAmber,
                        color = MzColors.Warning,
                        modifier = Modifier.weight(1f),
                        onClick = { filter = ProductFilter.LOW_STOCK }
                    )
                    InventorySummaryCard(
                        label = tr("نفدت"),
                        value = outOfStockCount.toString(),
                        icon = Icons.Filled.Delete,
                        color = MzColors.Danger,
                        modifier = Modifier.weight(1f),
                        onClick = { filter = ProductFilter.OUT_OF_STOCK }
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
                            color = MzColors.Primary,
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("قيمة المخزون بسعر البيع"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            MoneyText(
                                inventoryValueMinor,
                                baseCurrency,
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
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = tr("ابحث بالاسم أو الباركود أو الفئة…")
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        ProductFilterChip(
                            label = trf("الكل (%s)", products.size),
                            selected = filter == ProductFilter.ALL,
                            onClick = { filter = ProductFilter.ALL }
                        )
                    }
                    item {
                        ProductFilterChip(
                            label = trf("قرب النفاد (%s)", lowStockCount),
                            selected = filter == ProductFilter.LOW_STOCK,
                            onClick = { filter = ProductFilter.LOW_STOCK }
                        )
                    }
                    item {
                        ProductFilterChip(
                            label = trf("نفدت (%s)", outOfStockCount),
                            selected = filter == ProductFilter.OUT_OF_STOCK,
                            onClick = { filter = ProductFilter.OUT_OF_STOCK }
                        )
                    }
                    items(categories, key = { it }) { category ->
                        ProductFilterChip(
                            label = category,
                            selected = selectedCategory == category,
                            onClick = {
                                selectedCategory =
                                    if (selectedCategory == category) null else category
                            }
                        )
                    }
                }
            }

            if (products.isEmpty()) {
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
            } else if (filtered.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Filled.Inventory,
                            title = tr("لا توجد منتجات مطابقة"),
                            message = tr("غيّر كلمة البحث أو الفلاتر المختارة.")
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
            onDismiss = { showEditor = false },
            onSave = {
                viewModel.saveProduct(it)
                showEditor = false
            }
        )
    }

    toDelete?.let { product ->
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
            title = { Text(tr("حذف المنتج")) },
            text = {
                Text(
                    trf("هل تريد حذف \"%s\" نهائياً من المخزون؟ ", product.name) +
                        tr("لن تتأثر عمليات البيع السابقة.")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProduct(product)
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
                )
            )
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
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
private fun ProductListCard(
    product: Product,
    currency: CurrencyInfo,
    isManager: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val outOfStock = product.stock <= 0
    val lowStock = !outOfStock && product.stock <= product.lowStockThreshold
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialAvatar(product.name, size = 54.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    product.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOf(product.category, product.barcode)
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
                Spacer(modifier = Modifier.height(7.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = when {
                            outOfStock -> tr("نفد من المخزون")
                            lowStock -> trf("قرب النفاد • %s", product.stock)
                            else -> trf("المخزون %s", product.stock)
                        },
                        color = when {
                            outOfStock -> MzColors.Danger
                            lowStock -> MzColors.Warning
                            else -> MzColors.Success
                        },
                        icon = if (lowStock || outOfStock) {
                            Icons.Filled.WarningAmber
                        } else {
                            null
                        }
                    )
                    if (isManager) {
                        Text(
                            tr("التكلفة"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MoneyText(
                            product.costMinor,
                            currency,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    tr("سعر البيع"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    product.priceMinor,
                    currency,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                if (isManager) {
                    Row {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = trf("تعديل %s", product.name),
                                tint = MzColors.Accent
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = trf("حذف %s", product.name),
                                tint = MzColors.Danger
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorSheet(
    product: Product?,
    currency: CurrencyInfo,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var name by remember(product?.id) { mutableStateOf(product?.name ?: "") }
    var barcode by remember(product?.id) { mutableStateOf(product?.barcode ?: "") }
    var category by remember(product?.id) { mutableStateOf(product?.category ?: "") }
    var cost by remember(product?.id) {
        mutableStateOf(
            product?.let { MoneyMath.formatPlain(it.costMinor, currency.digits) } ?: ""
        )
    }
    var price by remember(product?.id) {
        mutableStateOf(
            product?.let { MoneyMath.formatPlain(it.priceMinor, currency.digits) } ?: ""
        )
    }
    var stock by remember(product?.id) {
        mutableStateOf(product?.stock?.toString() ?: "")
    }
    var threshold by remember(product?.id) {
        mutableStateOf(product?.lowStockThreshold?.toString() ?: "5")
    }
    var error by remember { mutableStateOf<String?>(null) }
    var showScanner by remember { mutableStateOf(false) }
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
                .heightIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Filled.Inventory,
                    color = MzColors.Accent,
                    size = 48.dp,
                    iconSize = 25.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        if (product == null) tr("إضافة منتج جديد") else tr("تعديل المنتج"),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        tr("بيانات المنتج والسعر والمخزون"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AppTextField(
                value = name,
                onValueChange = { name = it },
                label = tr("اسم المنتج"),
                placeholder = tr("مثال: سكر 1 كيلو"),
                leadingIcon = Icons.Filled.Inventory,
                isError = error == tr("اكتب اسم المنتج")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = tr("الباركود"),
                    leadingIcon = Icons.Filled.QrCode2,
                    trailingIcon = {
                        IconButton(onClick = { showScanner = true }) {
                            Icon(
                                Icons.Filled.QrCodeScanner,
                                contentDescription = tr("مسح الباركود بالكاميرا"),
                                tint = MzColors.Accent
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                AppTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = tr("الفئة"),
                    leadingIcon = Icons.Filled.Category,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = cost,
                    onValueChange = { cost = it },
                    label = trf("التكلفة (%s)", currency.symbol),
                    leadingIcon = Icons.Filled.Payments,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    modifier = Modifier.weight(1f)
                )
                AppTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = trf("سعر البيع (%s)", currency.symbol),
                    leadingIcon = Icons.Filled.Sell,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = stock,
                    onValueChange = { stock = it },
                    label = tr("المخزون الحالي"),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    modifier = Modifier.weight(1f)
                )
                AppTextField(
                    value = threshold,
                    onValueChange = { threshold = it },
                    label = tr("حد تنبيه النفاد"),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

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
                    text = tr("إلغاء"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = if (product == null) tr("إضافة المنتج") else tr("حفظ التعديلات"),
                    onClick = {
                        val costMinor = MoneyMath.parse(cost, currency.digits)
                        val priceMinor = MoneyMath.parse(price, currency.digits)
                        val stockValue = stock.toIntOrNull()
                        val thresholdValue = threshold.toIntOrNull()
                        when {
                            name.isBlank() -> error = tr("اكتب اسم المنتج")
                            cost.isNotBlank() && costMinor == null ->
                                error = tr("سعر التكلفة غير صحيح")
                            price.isNotBlank() && priceMinor == null ->
                                error = tr("سعر البيع غير صحيح")
                            stock.isNotBlank() &&
                                (stockValue == null || stockValue < 0) ->
                                error = tr("المخزون يجب أن يكون رقماً صحيحاً لا يقل عن صفر")
                            threshold.isNotBlank() &&
                                (thresholdValue == null || thresholdValue < 0) ->
                                error = tr("حد التنبيه يجب أن يكون رقماً صحيحاً لا يقل عن صفر")
                            else -> onSave(
                                (product ?: Product(name = name)).copy(
                                    name = name.trim(),
                                    barcode = barcode.trim(),
                                    category = category.trim(),
                                    costMinor = costMinor ?: 0L,
                                    priceMinor = priceMinor ?: 0L,
                                    stock = stockValue ?: 0,
                                    lowStockThreshold = thresholdValue ?: 5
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

    if (showScanner) {
        BarcodeScannerDialog(
            onDismiss = { showScanner = false },
            onScanned = { code ->
                barcode = code
                showScanner = false
            }
        )
    }
}
