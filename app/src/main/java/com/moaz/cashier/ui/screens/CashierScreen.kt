package com.moaz.cashier.ui.screens

import com.moaz.cashier.ui.displayName
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.CartLine
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.HeldCart
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.LocalWindowWidthClass
import com.moaz.cashier.ui.rememberIsExpanded
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.BarcodeScannerDialog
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
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.theme.MoneyLargeStyle
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.util.InvoicePrinter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Fast point of sale: searchable product grid, category filters, one-tap
 * add-to-cart, and checkout for discount/payment/change. Adaptive
 * (v1.7.0): Compact/Medium use a cart bar plus checkout bottom sheet;
 * Expanded (>=840dp) shows products beside a persistent checkout panel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashierScreen(
    viewModel: CashierViewModel,
    onOpenSalesHistory: () -> Unit = {},
    onOpenShift: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val products by viewModel.products.collectAsState()
    val customers by viewModel.customers.collectAsState()
    val cart by viewModel.cart.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val shopName by viewModel.shopName.collectAsState()
    val shopPhone by viewModel.shopPhone.collectAsState()
    val shopLogoPath by viewModel.shopLogoPath.collectAsState()
    val currencies by viewModel.currencies.collectAsState()
    val displayCurrencyCode by viewModel.displayCurrencyCode.collectAsState()
    val heldCarts by viewModel.heldCarts.collectAsState()
    val discountMinorState by viewModel.discountMinor.collectAsState()

    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var method by remember { mutableStateOf("cash") }
    var paidText by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("") }
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var invoiceText by remember { mutableStateOf<String?>(null) }
    // Snapshot of the just-completed sale for printing (the dialog itself
    // only holds the invoice text; the cart is cleared on success).
    var invoicePrintSale by remember { mutableStateOf<Sale?>(null) }
    var invoicePrintItems by remember { mutableStateOf<List<SaleItem>>(emptyList()) }
    var invoiceCustomerName by remember { mutableStateOf<String?>(null) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showCheckout by remember { mutableStateOf(false) }
    var splitCashText by remember { mutableStateOf("") }
    var splitTransferText by remember { mutableStateOf("") }
    var splitCreditText by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var showHoldDialog by remember { mutableStateOf(false) }
    var holdLabelText by remember { mutableStateOf("") }
    var showHeldList by remember { mutableStateOf(false) }
    var pendingResume by remember { mutableStateOf<HeldCart?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val heldSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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

    val filtered = remember(products, query, selectedCategory) {
        products
            .filter { product ->
                val matchesQuery = query.isBlank() ||
                    product.name.contains(query, ignoreCase = true) ||
                    product.barcode.contains(query)
                val matchesCategory = selectedCategory == null ||
                    product.category.trim() == selectedCategory
                matchesQuery && matchesCategory
            }
            .sortedWith(
                compareByDescending<Product> { it.stock > 0 }
                    .thenBy { it.name.lowercase() }
            )
    }
    LaunchedEffect(discountMinorState) {
        val typed = MoneyMath.parse(discountText, baseCurrency.digits) ?: 0L
        if (typed != discountMinorState) {
            discountText = if (discountMinorState == 0L) {
                ""
            } else {
                MoneyMath.formatPlain(discountMinorState, baseCurrency.digits)
            }
        }
    }

    val cartQuantities = remember(cart) {
        cart.associate { it.product.id to it.quantity }
    }
    val cartItemCount = cart.sumOf { it.quantity }
    val subtotalMinor = viewModel.cartSubtotalMinor()
    val totalMinor = viewModel.cartTotalMinor()
    val paidMinor = MoneyMath.parse(paidText, baseCurrency.digits) ?: 0L
    val changeMinor = SaleCalculator.change(paidMinor, totalMinor)
    val remainingMinor = (totalMinor - paidMinor).coerceAtLeast(0L)
    val displayCurrency = currencies.firstOrNull { it.code == displayCurrencyCode }
        ?: baseCurrency
    val splitCashMinor = MoneyMath.parse(splitCashText, baseCurrency.digits) ?: 0L
    val splitTransferMinor =
        MoneyMath.parse(splitTransferText, baseCurrency.digits) ?: 0L
    val splitCreditMinor = MoneyMath.parse(splitCreditText, baseCurrency.digits) ?: 0L
    val splitAllocatedMinor = splitCashMinor + splitTransferMinor + splitCreditMinor
    val splitRemainingMinor = totalMinor - splitAllocatedMinor
    val splitFieldsValid = listOf(splitCashText, splitTransferText, splitCreditText)
        .all { it.isBlank() || MoneyMath.parse(it, baseCurrency.digits) != null }

    // Adaptive layout (v1.7.0): Compact keeps the phone flow (grid + cart
    // bar + checkout sheet), Medium keeps the sheet with a wider grid, and
    // Expanded shows a persistent cart/checkout panel beside the products.
    val widthClass = LocalWindowWidthClass.current
    val isExpanded = rememberIsExpanded()
    val gridMinSize = when (widthClass) {
        WindowWidthSizeClass.Compact -> 104.dp
        WindowWidthSizeClass.Medium -> 120.dp
        else -> 128.dp
    }

    // Checkout actions shared by the bottom sheet and the Expanded side
    // panel, so both presentations run exactly the same logic.
    val onCompleteSale: () -> Unit = completeSale@{
        if (cart.isEmpty()) {
            message = tr("السلة فارغة — اختر منتجاً أولاً")
            return@completeSale
        }
        if (method == "credit" && selectedCustomerId == null) {
            message = tr("اختر العميل أولاً لإتمام البيع بالدين")
            return@completeSale
        }
        if (method == "split") {
            if (!splitFieldsValid ||
                splitAllocatedMinor != totalMinor
            ) {
                message = tr(
                    "وزّع كامل المبلغ على نقداً وتحويل ودين قبل الإتمام"
                )
                return@completeSale
            }
            if (splitCreditMinor > 0 &&
                selectedCustomerId == null
            ) {
                message = tr("اختر العميل أولاً لإتمام البيع بالدين")
                return@completeSale
            }
        }
        val paidAmount = when (method) {
            "credit" -> paidMinor
            "split" -> splitCashMinor + splitTransferMinor
            else -> if (paidText.isBlank()) totalMinor else paidMinor
        }
        val cashPaidAmount = when (method) {
            "cash" -> minOf(paidAmount, totalMinor)
            "transfer" -> 0L
            "credit" -> paidAmount
            else -> splitCashMinor
        }
        val transferPaidAmount = when (method) {
            "transfer" -> minOf(paidAmount, totalMinor)
            "split" -> splitTransferMinor
            else -> 0L
        }
        val creditAmount = when (method) {
            "credit" -> (totalMinor - paidAmount).coerceAtLeast(0L)
            "split" -> splitCreditMinor
            else -> 0L
        }
        // Capture everything the printed invoice needs before
        // the cart is cleared on success.
        val linesSnapshot = cart
        val methodSnapshot = method
        val customerIdSnapshot = selectedCustomerId
        val customerNameSnapshot = customers.firstOrNull {
            it.id == selectedCustomerId
        }?.name
        val subtotalSnapshot = subtotalMinor
        val discountSnapshot =
            (subtotalMinor - totalMinor).coerceAtLeast(0L)
        val totalSnapshot = totalMinor
        val soldBySnapshot = viewModel.currentUser.value?.name ?: ""
        val currencyCodeSnapshot = baseCurrency.code
        viewModel.completeSale(
            customerId = selectedCustomerId,
            paymentMethod = method,
            paidMinor = paidAmount,
            cashPaidMinor = cashPaidAmount,
            transferPaidMinor = transferPaidAmount,
            creditMinor = creditAmount
        ) { saleId ->
            if (saleId > 0) {
                invoicePrintSale = Sale(
                    id = saleId,
                    customerId = customerIdSnapshot,
                    paymentMethod = methodSnapshot,
                    subtotalMinor = subtotalSnapshot,
                    discountMinor = discountSnapshot,
                    totalMinor = totalSnapshot,
                    paidMinor = paidAmount,
                    cashPaidMinor = cashPaidAmount,
                    transferPaidMinor = transferPaidAmount,
                    creditMinor = creditAmount,
                    currencyCode = currencyCodeSnapshot,
                    soldByName = soldBySnapshot,
                    createdAt = System.currentTimeMillis()
                )
                invoicePrintItems = linesSnapshot.map { line ->
                    SaleItem(
                        saleId = saleId,
                        productId = line.product.id,
                        productName = line.product.name,
                        priceMinor = line.product.priceMinor,
                        costMinor = line.product.costMinor,
                        quantity = line.quantity
                    )
                }
                invoiceCustomerName = customerNameSnapshot
                paidText = ""
                splitCashText = ""
                splitTransferText = ""
                splitCreditText = ""
                discountText = ""
                selectedCustomerId = null
                message = null
                showCheckout = false
                scope.launch {
                    invoiceText = viewModel.buildInvoiceText(saleId)
                }
            } else {
                message = tr("تعذر إتمام البيع — تحقق من المخزون")
            }
        }

    }
    val onHoldInvoice: () -> Unit = {
        message = null
        showHoldDialog = true
    }

    if (isExpanded) {
        // Two panes: products at the start, persistent cart/checkout panel
        // at the end (Row follows layout direction, so RTL mirrors this
        // automatically). Panel width is ~38% of the window, clamped to
        // 340-440dp, leaving the products roughly 1.6x the panel width.
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val panelWidth = (maxWidth * 0.38f).coerceIn(340.dp, 440.dp)
            Row(modifier = Modifier.fillMaxSize()) {
                ProductsPane(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    gridMinSize = gridMinSize,
                    products = products,
                    filtered = filtered,
                    categories = categories,
                    query = query,
                    selectedCategory = selectedCategory,
                    cartQuantities = cartQuantities,
                    cartItemCount = cartItemCount,
                    heldCount = heldCarts.size,
                    totalMinor = totalMinor,
                    baseCurrency = baseCurrency,
                    onQueryChange = { query = it },
                    onCategoryChange = { selectedCategory = it },
                    onAddToCart = { viewModel.addToCart(it) },
                    onShowHeldList = { showHeldList = true },
                    onShowScanner = { showScanner = true },
                    onOpenSalesHistory = onOpenSalesHistory,
                    onOpenShift = onOpenShift,
                    onCheckout = {
                        message = null
                        showCheckout = true
                    },
                    showCartBar = false
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .width(panelWidth)
                        .fillMaxHeight()
                ) {
                    CheckoutContent(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
                        cart = cart,
                        cartItemCount = cartItemCount,
                        customers = customers,
                        baseCurrency = baseCurrency,
                        currencies = currencies,
                        displayCurrency = displayCurrency,
                        subtotalMinor = subtotalMinor,
                        totalMinor = totalMinor,
                        paidMinor = paidMinor,
                        changeMinor = changeMinor,
                        remainingMinor = remainingMinor,
                        splitCashMinor = splitCashMinor,
                        splitTransferMinor = splitTransferMinor,
                        splitCreditMinor = splitCreditMinor,
                        splitRemainingMinor = splitRemainingMinor,
                        method = method,
                        discountText = discountText,
                        paidText = paidText,
                        splitCashText = splitCashText,
                        splitTransferText = splitTransferText,
                        splitCreditText = splitCreditText,
                        selectedCustomerId = selectedCustomerId,
                        message = message,
                        onDiscountChange = {
                            discountText = it
                            viewModel.setDiscountMinor(
                                MoneyMath.parse(it, baseCurrency.digits) ?: 0L
                            )
                        },
                        onMethodChange = { method = it },
                        onPaidChange = { paidText = it },
                        onSplitCashChange = { splitCashText = it },
                        onSplitTransferChange = { splitTransferText = it },
                        onSplitCreditChange = { splitCreditText = it },
                        onPickCustomer = { showCustomerPicker = true },
                        onSelectDisplayCurrency = { viewModel.setDisplayCurrency(it) },
                        onDecrease = { viewModel.changeQuantity(it, -1) },
                        onIncrease = { viewModel.changeQuantity(it, 1) },
                        onRemove = { viewModel.removeFromCart(it) },
                        onCompleteSale = onCompleteSale,
                        onHold = onHoldInvoice
                    )
                }
            }
        }
    } else {
        ProductsPane(
            modifier = Modifier.fillMaxSize(),
            gridMinSize = gridMinSize,
            products = products,
            filtered = filtered,
            categories = categories,
            query = query,
            selectedCategory = selectedCategory,
            cartQuantities = cartQuantities,
            cartItemCount = cartItemCount,
            heldCount = heldCarts.size,
            totalMinor = totalMinor,
            baseCurrency = baseCurrency,
            onQueryChange = { query = it },
            onCategoryChange = { selectedCategory = it },
            onAddToCart = { viewModel.addToCart(it) },
            onShowHeldList = { showHeldList = true },
            onShowScanner = { showScanner = true },
            onOpenSalesHistory = onOpenSalesHistory,
            onOpenShift = onOpenShift,
            onCheckout = {
                message = null
                showCheckout = true
            },
            showCartBar = true
        )
    }

    // Checkout sheet is Compact/Medium only; Expanded uses the side panel.
    // Content is fully scrollable and capped/centered on Medium, so the
    // complete-sale button stays reachable in short landscape windows.
    if (showCheckout && !isExpanded) {
        ModalBottomSheet(
            onDismissRequest = { showCheckout = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                CheckoutContent(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .heightIn(max = 760.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                    cart = cart,
                    cartItemCount = cartItemCount,
                    customers = customers,
                    baseCurrency = baseCurrency,
                    currencies = currencies,
                    displayCurrency = displayCurrency,
                    subtotalMinor = subtotalMinor,
                    totalMinor = totalMinor,
                    paidMinor = paidMinor,
                    changeMinor = changeMinor,
                    remainingMinor = remainingMinor,
                    splitCashMinor = splitCashMinor,
                    splitTransferMinor = splitTransferMinor,
                    splitCreditMinor = splitCreditMinor,
                    splitRemainingMinor = splitRemainingMinor,
                    method = method,
                    discountText = discountText,
                    paidText = paidText,
                    splitCashText = splitCashText,
                    splitTransferText = splitTransferText,
                    splitCreditText = splitCreditText,
                    selectedCustomerId = selectedCustomerId,
                    message = message,
                    onDiscountChange = {
                        discountText = it
                        viewModel.setDiscountMinor(
                            MoneyMath.parse(it, baseCurrency.digits) ?: 0L
                        )
                    },
                    onMethodChange = { method = it },
                    onPaidChange = { paidText = it },
                    onSplitCashChange = { splitCashText = it },
                    onSplitTransferChange = { splitTransferText = it },
                    onSplitCreditChange = { splitCreditText = it },
                    onPickCustomer = { showCustomerPicker = true },
                    onSelectDisplayCurrency = { viewModel.setDisplayCurrency(it) },
                    onDecrease = { viewModel.changeQuantity(it, -1) },
                    onIncrease = { viewModel.changeQuantity(it, 1) },
                    onRemove = { viewModel.removeFromCart(it) },
                    onCompleteSale = onCompleteSale,
                    onHold = onHoldInvoice
                )
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onDismiss = { showScanner = false },
            onScanned = { code ->
                showScanner = false
                viewModel.addScannedToCart(code) {}
            }
        )
    }

    if (showHoldDialog) {
        AlertDialog(
            onDismissRequest = { showHoldDialog = false },
            title = { Text(tr("تعليق الفاتورة")) },
            text = {
                Column {
                    Text(
                        tr("اكتب اسماً يميّز هذه الفاتورة لاسترجاعها لاحقاً."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    AppTextField(
                        value = holdLabelText,
                        onValueChange = { holdLabelText = it },
                        label = tr("اسم الفاتورة المعلّقة"),
                        placeholder = tr("مثال: زبون أبو أحمد")
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.holdCurrentCart(
                        holdLabelText.trim(),
                        selectedCustomerId
                    )
                    holdLabelText = ""
                    paidText = ""
                    splitCashText = ""
                    splitTransferText = ""
                    splitCreditText = ""
                    discountText = ""
                    selectedCustomerId = null
                    message = null
                    showHoldDialog = false
                    showCheckout = false
                }) {
                    Text(tr("تعليق"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showHoldDialog = false }) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }

    if (showHeldList) {
        ModalBottomSheet(
            onDismissRequest = { showHeldList = false },
            sheetState = heldSheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        icon = Icons.Filled.PauseCircle,
                        color = MzColors.Warning,
                        size = 46.dp,
                        iconSize = 24.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("الفواتير المعلّقة"),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            trf("%s فاتورة بانتظار الاسترجاع", heldCarts.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (heldCarts.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.PauseCircle,
                        title = tr("لا توجد فواتير معلّقة"),
                        message = tr("علّق فاتورة من شاشة الدفع لتظهر هنا.")
                    )
                } else {
                    val timeFormat = remember {
                        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                    }
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(heldCarts, key = { it.id }) { held ->
                            AppCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        InitialAvatar(
                                            held.label.ifBlank {
                                                tr("فاتورة معلّقة")
                                            },
                                            size = 44.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                held.label.ifBlank {
                                                    tr("فاتورة معلّقة")
                                                },
                                                style = MaterialTheme.typography
                                                    .titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                if (held.createdByName.isNotBlank()) {
                                                    trf(
                                                        "%s • بواسطة %s",
                                                        timeFormat.format(
                                                            Date(held.createdAt)
                                                        ),
                                                        held.createdByName
                                                    )
                                                } else {
                                                    timeFormat.format(
                                                        Date(held.createdAt)
                                                    )
                                                },
                                                style = MaterialTheme.typography
                                                    .bodySmall,
                                                color = MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                            )
                                            customers.firstOrNull {
                                                it.id == held.customerId
                                            }?.let { customer ->
                                                Text(
                                                    customer.name,
                                                    style = MaterialTheme.typography
                                                        .bodySmall,
                                                    color = MaterialTheme
                                                        .colorScheme
                                                        .onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (held.discountMinor > 0) {
                                            StatusPill(
                                                text = tr("فيها خصم"),
                                                color = MzColors.Warning
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(onClick = {
                                            if (cart.isNotEmpty()) {
                                                pendingResume = held
                                            } else {
                                                viewModel.resumeHeldCart(held) {
                                                    customerId ->
                                                    selectedCustomerId = customerId
                                                }
                                                paidText = ""
                                                splitCashText = ""
                                                splitTransferText = ""
                                                splitCreditText = ""
                                                message = null
                                                showHeldList = false
                                            }
                                        }) {
                                            Icon(
                                                Icons.Filled.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(tr("استرجاع"))
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        TextButton(onClick = {
                                            viewModel.deleteHeldCart(held)
                                        }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = null,
                                                tint = MzColors.Danger,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                tr("حذف"),
                                                color = MzColors.Danger
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingResume?.let { held ->
        AlertDialog(
            onDismissRequest = { pendingResume = null },
            title = { Text(tr("استبدال السلة الحالية؟")) },
            text = {
                Text(
                    tr(
                        "السلة الحالية ليست فارغة، وسيتم استبدالها بالفاتورة المعلّقة."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingResume = null
                    viewModel.resumeHeldCart(held) { customerId ->
                        selectedCustomerId = customerId
                    }
                    paidText = ""
                    splitCashText = ""
                    splitTransferText = ""
                    splitCreditText = ""
                    message = null
                    showHeldList = false
                }) {
                    Text(tr("استبدال واسترجاع"))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingResume = null }) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }

    if (showCustomerPicker) {
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            title = { Text(tr("اختر العميل")) },
            text = {
                if (customers.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.People,
                        title = tr("لا يوجد عملاء"),
                        message = tr("أضف عميلاً من تبويب العملاء أولاً.")
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(customers, key = { it.id }) { customer ->
                            AppCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(12.dp),
                                onClick = {
                                    selectedCustomerId = customer.id
                                    showCustomerPicker = false
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    InitialAvatar(customer.name, size = 44.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            customer.name,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        if (customer.phone.isNotBlank()) {
                                            Text(
                                                customer.phone,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (selectedCustomerId == customer.id) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = tr("مختار"),
                                            tint = MzColors.Success
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomerPicker = false }) {
                    Text(tr("إغلاق"))
                }
            }
        )
    }

    invoiceText?.let { text ->
        AlertDialog(
            onDismissRequest = {
                invoiceText = null
                invoicePrintSale = null
                invoicePrintItems = emptyList()
                invoiceCustomerName = null
            },
            icon = {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MzColors.Success.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MzColors.Success,
                        modifier = Modifier.size(36.dp)
                    )
                }
            },
            title = {
                Text(
                    tr("تم البيع بنجاح"),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    PrimaryButton(
                        text = tr("طباعة الفاتورة"),
                        onClick = {
                            invoicePrintSale?.let { sale ->
                                viewModel.printInvoiceSmart(context, sale.id)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = invoicePrintSale != null,
                        icon = Icons.Filled.Print
                    )
                    if (viewModel.hasThermalPrinter()) {
                        TextButton(
                            onClick = {
                                invoicePrintSale?.let { sale ->
                                    InvoicePrinter.print(
                                        context = context,
                                        shopName = shopName,
                                        phone = shopPhone,
                                        logoPath = shopLogoPath,
                                        currency = baseCurrency,
                                        sale = sale,
                                        items = invoicePrintItems,
                                        customerName = invoiceCustomerName
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(tr("طباعة عبر النظام"))
                        }
                    }
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = tr("بيع جديد"),
                    onClick = {
                        invoiceText = null
                        invoicePrintSale = null
                        invoicePrintItems = emptyList()
                        invoiceCustomerName = null
                    },
                    icon = Icons.Filled.Add
                )
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(
                            Context.CLIPBOARD_SERVICE
                        ) as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText(tr("فاتورة"), text)
                        )
                        viewModel.showMessage(tr("تم نسخ الفاتورة"))
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(tr("نسخ"))
                    }
                    TextButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(
                            Intent.createChooser(intent, tr("مشاركة الفاتورة"))
                        )
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(tr("مشاركة"))
                    }
                }
            }
        )
    }
}

/**
 * Products area of the POS: header, search, categories and the product
 * grid. On Compact/Medium it fills the screen with the cart summary bar
 * below; on Expanded it is the start pane beside the checkout panel and
 * the cart bar is hidden (the panel replaces it).
 */
@Composable
private fun ProductsPane(
    modifier: Modifier,
    gridMinSize: Dp,
    products: List<Product>,
    filtered: List<Product>,
    categories: List<String>,
    query: String,
    selectedCategory: String?,
    cartQuantities: Map<Long, Int>,
    cartItemCount: Int,
    heldCount: Int,
    totalMinor: Long,
    baseCurrency: CurrencyInfo,
    showCartBar: Boolean,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onAddToCart: (Product) -> Unit,
    onShowHeldList: () -> Unit,
    onShowScanner: () -> Unit,
    onOpenSalesHistory: () -> Unit,
    onOpenShift: () -> Unit,
    onCheckout: () -> Unit
) {
    Column(modifier = modifier) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)
        ) {
            ScreenHeader(
                title = tr("نقطة البيع"),
                subtitle = tr("اختر المنتجات ثم أكمل الدفع"),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(contentAlignment = Alignment.Center) {
                            IconButton(
                                onClick = onShowHeldList,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Filled.PauseCircle,
                                    contentDescription = tr("الفواتير المعلّقة"),
                                    tint = MzColors.Accent,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            if (heldCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MzColors.Warning,
                                    contentColor = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(20.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            heldCount.toString(),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusPill(
                            text = trf("%s في السلة", cartItemCount),
                            color = MzColors.Accent,
                            icon = Icons.Filled.ShoppingCart
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = tr("الفواتير والمرتجعات"),
                    onClick = onOpenSalesHistory,
                    modifier = Modifier.weight(1.25f),
                    icon = Icons.Filled.ReceiptLong
                )
                SecondaryButton(
                    text = tr("الوردية"),
                    onClick = onOpenShift,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.Schedule
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SearchField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = tr("ابحث بالاسم أو الباركود…"),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onShowScanner() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.QrCodeScanner,
                            contentDescription = tr("مسح الباركود"),
                            modifier = Modifier.size(27.dp)
                        )
                    }
                }
            }
            if (categories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        CategoryChip(
                            label = tr("الكل"),
                            selected = selectedCategory == null,
                            onClick = { onCategoryChange(null) }
                        )
                    }
                    items(categories, key = { it }) { category ->
                        CategoryChip(
                            label = category,
                            selected = selectedCategory == category,
                            onClick = { onCategoryChange(category) }
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                products.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Filled.Inventory,
                        title = tr("لا توجد منتجات بعد"),
                        message = tr("أضف منتجات المحل من تبويب المنتجات لبدء البيع."),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                filtered.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Filled.Inventory,
                        title = tr("لا توجد نتائج مطابقة"),
                        message = tr("جرّب كلمة بحث أخرى أو غيّر الفئة المختارة."),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = gridMinSize),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { product ->
                            ProductGridCard(
                                product = product,
                                currency = baseCurrency,
                                quantityInCart = cartQuantities[product.id] ?: 0,
                                onClick = { onAddToCart(product) }
                            )
                        }
                    }
                }
            }
        }

        if (showCartBar) {
            CartSummaryBar(
                itemCount = cartItemCount,
                totalMinor = totalMinor,
                currency = baseCurrency,
                onCheckout = onCheckout
            )
        }
    }
}

/**
 * Cart review + payment content, shared unchanged by the Compact/Medium
 * checkout bottom sheet and the persistent Expanded side panel. All state
 * lives in [CashierScreen]; this only renders it and forwards events.
 * The caller supplies scrolling/padding via [modifier], so every field
 * and the complete-sale button stay reachable in short landscape windows.
 */
@Composable
private fun CheckoutContent(
    modifier: Modifier,
    cart: List<CartLine>,
    cartItemCount: Int,
    customers: List<Customer>,
    baseCurrency: CurrencyInfo,
    currencies: List<CurrencyInfo>,
    displayCurrency: CurrencyInfo,
    subtotalMinor: Long,
    totalMinor: Long,
    paidMinor: Long,
    changeMinor: Long,
    remainingMinor: Long,
    splitCashMinor: Long,
    splitTransferMinor: Long,
    splitCreditMinor: Long,
    splitRemainingMinor: Long,
    method: String,
    discountText: String,
    paidText: String,
    splitCashText: String,
    splitTransferText: String,
    splitCreditText: String,
    selectedCustomerId: Long?,
    message: String?,
    onDiscountChange: (String) -> Unit,
    onMethodChange: (String) -> Unit,
    onPaidChange: (String) -> Unit,
    onSplitCashChange: (String) -> Unit,
    onSplitTransferChange: (String) -> Unit,
    onSplitCreditChange: (String) -> Unit,
    onPickCustomer: () -> Unit,
    onSelectDisplayCurrency: (String) -> Unit,
    onDecrease: (Long) -> Unit,
    onIncrease: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onCompleteSale: () -> Unit,
    onHold: () -> Unit
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Filled.ShoppingCart,
                color = MzColors.Accent,
                size = 46.dp,
                iconSize = 24.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tr("مراجعة السلة والدفع"),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    trf("%s صنف في عملية البيع الحالية", cartItemCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        if (cart.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.ShoppingCart,
                title = tr("السلة فارغة"),
                message = tr("اختر منتجاً من الشبكة لبدء عملية بيع جديدة.")
            )
        } else {
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Column {
                    cart.forEachIndexed { index, line ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            InitialAvatar(line.product.name, size = 42.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    line.product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                MoneyText(
                                    SaleCalculator.lineTotal(
                                        line.product.priceMinor,
                                        line.quantity
                                    ),
                                    baseCurrency,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            QuantityStepper(
                                quantity = line.quantity,
                                onDecrease = { onDecrease(line.product.id) },
                                onIncrease = { onIncrease(line.product.id) },
                                increaseEnabled = line.quantity < line.product.stock
                            )
                            IconButton(
                                onClick = { onRemove(line.product.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = tr("حذف من السلة"),
                                    tint = MzColors.Danger
                                )
                            }
                        }
                        if (index != cart.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        AmountRow(tr("المجموع الفرعي"), subtotalMinor, baseCurrency)
        Spacer(modifier = Modifier.height(10.dp))
        AppTextField(
            value = discountText,
            onValueChange = onDiscountChange,
            label = trf("الخصم (%s)", baseCurrency.symbol),
            placeholder = "0",
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal
            )
        )
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr("الإجمالي المستحق"),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                MoneyText(
                    totalMinor,
                    baseCurrency,
                    style = MoneyLargeStyle,
                    maxLines = 2
                )
            }
        }

        if (currencies.size > 1) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                tr("عرض الإجمالي بعملة أخرى"),
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(currencies, key = { it.code }) { currency ->
                    FilterChip(
                        selected = displayCurrency.code == currency.code,
                        onClick = {
                            onSelectDisplayCurrency(currency.code)
                        },
                        label = { Text("${currency.displayName()} (${currency.code})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor =
                                MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor =
                                MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }
            if (displayCurrency.code != baseCurrency.code) {
                Spacer(modifier = Modifier.height(10.dp))
                AmountRow(
                    label = trf("الإجمالي بـ%s", displayCurrency.displayName()),
                    minor = MoneyMath.convert(
                        totalMinor,
                        baseCurrency,
                        displayCurrency
                    ),
                    currency = displayCurrency
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(tr("طريقة الدفع"), style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(9.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaymentOption(
                label = tr("نقداً"),
                icon = Icons.Filled.Payments,
                selected = method == "cash",
                modifier = Modifier.weight(1f),
                onClick = { onMethodChange("cash") }
            )
            PaymentOption(
                label = tr("تحويل"),
                icon = Icons.Filled.SwapHoriz,
                selected = method == "transfer",
                modifier = Modifier.weight(1f),
                onClick = { onMethodChange("transfer") }
            )
            PaymentOption(
                label = tr("دين"),
                icon = Icons.Filled.CreditCard,
                selected = method == "credit",
                modifier = Modifier.weight(1f),
                onClick = { onMethodChange("credit") }
            )
            PaymentOption(
                label = tr("مقسّم"),
                icon = Icons.Filled.CallSplit,
                selected = method == "split",
                modifier = Modifier.weight(1f),
                onClick = { onMethodChange("split") }
            )
        }

        if (method == "credit" || (method == "split" && splitCreditMinor > 0)) {
            Spacer(modifier = Modifier.height(12.dp))
            SecondaryButton(
                text = customers.firstOrNull {
                    it.id == selectedCustomerId
                }?.name ?: tr("اختر العميل للبيع بالدين"),
                onClick = onPickCustomer,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.People
            )
        }

        if (method == "split") {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                tr("وزّع الإجمالي على طرق الدفع"),
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(10.dp))
            AppTextField(
                value = splitCashText,
                onValueChange = onSplitCashChange,
                label = trf("نقداً (%s)", baseCurrency.symbol),
                placeholder = "0",
                leadingIcon = Icons.Filled.Payments,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                )
            )
            Spacer(modifier = Modifier.height(10.dp))
            AppTextField(
                value = splitTransferText,
                onValueChange = onSplitTransferChange,
                label = trf("تحويل (%s)", baseCurrency.symbol),
                placeholder = "0",
                leadingIcon = Icons.Filled.SwapHoriz,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                )
            )
            Spacer(modifier = Modifier.height(10.dp))
            AppTextField(
                value = splitCreditText,
                onValueChange = onSplitCreditChange,
                label = trf("دين (%s)", baseCurrency.symbol),
                placeholder = "0",
                leadingIcon = Icons.Filled.CreditCard,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = {
                        val rest = totalMinor - splitTransferMinor -
                            splitCreditMinor
                        if (rest >= 0) {
                            onSplitCashChange(
                                MoneyMath.formatPlain(
                                    rest,
                                    baseCurrency.digits
                                )
                            )
                        }
                    },
                    label = { Text(tr("الباقي نقداً")) }
                )
                if (splitCashText.isNotBlank() ||
                    splitTransferText.isNotBlank() ||
                    splitCreditText.isNotBlank()
                ) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            onSplitCashChange("")
                            onSplitTransferChange("")
                            onSplitCreditChange("")
                        },
                        label = { Text(tr("مسح التوزيع")) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = when {
                    splitRemainingMinor == 0L ->
                        MzColors.Success.copy(alpha = 0.12f)
                    splitRemainingMinor > 0 ->
                        MzColors.Warning.copy(alpha = 0.12f)
                    else -> MaterialTheme.colorScheme.errorContainer
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = 16.dp,
                        vertical = 14.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        when {
                            splitRemainingMinor == 0L ->
                                tr("تم توزيع كامل المبلغ")
                            splitRemainingMinor > 0 ->
                                tr("المتبقي للتوزيع")
                            else -> tr("المبلغ الموزّع يزيد عن الإجمالي")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    MoneyText(
                        minor = kotlin.math.abs(splitRemainingMinor),
                        currency = baseCurrency,
                        style = MoneyLargeStyle,
                        maxLines = 2,
                        color = when {
                            splitRemainingMinor == 0L -> MzColors.Success
                            splitRemainingMinor > 0 -> MzColors.Warning
                            else -> MaterialTheme.colorScheme.error
                        }
                    )
                }
            }
        } else {
        Spacer(modifier = Modifier.height(14.dp))
        AppTextField(
            value = paidText,
            onValueChange = onPaidChange,
            label = if (method == "credit") {
                trf("الدفعة الأولى (%s)", baseCurrency.symbol)
            } else {
                trf("المستلم من الزبون (%s)", baseCurrency.symbol)
            },
            placeholder = MoneyMath.formatPlain(totalMinor, baseCurrency.digits),
            leadingIcon = Icons.Filled.Payments,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = paidMinor == totalMinor && paidText.isNotBlank(),
                onClick = {
                    onPaidChange(
                        MoneyMath.formatPlain(
                            totalMinor,
                            baseCurrency.digits
                        )
                    )
                },
                label = { Text(tr("كامل المبلغ")) }
            )
            if (paidText.isNotBlank()) {
                FilterChip(
                    selected = false,
                    onClick = { onPaidChange("") },
                    label = { Text(tr("مسح المستلم")) }
                )
            }
        }

        if (paidText.isNotBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            val isChange = method == "cash" && paidMinor >= totalMinor
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isChange) {
                    MzColors.Success.copy(alpha = 0.12f)
                } else {
                    MzColors.Warning.copy(alpha = 0.12f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = 16.dp,
                        vertical = 14.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        when {
                            isChange -> tr("الباقي للزبون")
                            method == "credit" -> tr("المتبقي ديناً على العميل")
                            else -> tr("المتبقي على الزبون")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    MoneyText(
                        minor = if (isChange) changeMinor else remainingMinor,
                        currency = baseCurrency,
                        style = MoneyLargeStyle,
                        maxLines = 2,
                        color = if (isChange) {
                            MzColors.Success
                        } else {
                            MzColors.Warning
                        }
                    )
                }
            }
        }
        }

        message?.let {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    it,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        PrimaryButton(
            text = tr("إتمام البيع"),
            onClick = onCompleteSale,
            modifier = Modifier.fillMaxWidth(),
            enabled = cart.isNotEmpty(),
            icon = Icons.Filled.CheckCircle
        )
        Spacer(modifier = Modifier.height(10.dp))
        SecondaryButton(
            text = tr("تعليق الفاتورة"),
            onClick = onHold,
            modifier = Modifier.fillMaxWidth(),
            enabled = cart.isNotEmpty(),
            icon = Icons.Filled.PauseCircle
        )
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = MzColors.Accent
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductGridCard(
    product: Product,
    currency: CurrencyInfo,
    quantityInCart: Int,
    onClick: () -> Unit
) {
    val outOfStock = product.stock <= 0
    val lowStock = !outOfStock && product.stock <= product.lowStockThreshold
    val selected = quantityInCart > 0
    Card(
        onClick = onClick,
        enabled = !outOfStock,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 158.dp)
            .alpha(if (outOfStock) 0.62f else 1f),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MzColors.Accent
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                InitialAvatar(product.name, size = 46.dp)
                Box(contentAlignment = Alignment.Center) {
                    Surface(
                        shape = CircleShape,
                        color = if (outOfStock) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MzColors.Accent
                        },
                        contentColor = if (outOfStock) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            Color.White
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = trf("إضافة %s للسلة", product.name),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = selected,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut(),
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MzColors.Success,
                            contentColor = Color.White,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    quantityInCart.toString(),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(11.dp))
            Text(
                product.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 42.dp)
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
            Spacer(modifier = Modifier.height(7.dp))
            MoneyText(
                product.priceMinor,
                currency,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusPill(
                text = when {
                    outOfStock -> tr("نفد من المخزون")
                    lowStock -> trf("قرب النفاد • %s", product.stock)
                    else -> trf("متوفر • %s", product.stock)
                },
                color = when {
                    outOfStock -> MzColors.Danger
                    lowStock -> MzColors.Warning
                    else -> MzColors.Success
                }
            )
        }
    }
}

@Composable
private fun CartSummaryBar(
    itemCount: Int,
    totalMinor: Long,
    currency: CurrencyInfo,
    onCheckout: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.ShoppingCart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (itemCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MzColors.Success,
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(21.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                itemCount.toString(),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (itemCount == 0) tr("السلة فارغة") else tr("إجمالي السلة"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    totalMinor,
                    currency,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFeatureSettings = "tnum"
                    )
                )
            }
            PrimaryButton(
                text = tr("الدفع"),
                onClick = onCheckout,
                enabled = itemCount > 0,
                icon = Icons.Filled.Payments
            )
        }
    }
}

@Composable
private fun PaymentOption(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MzColors.Accent
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun AmountRow(
    label: String,
    minor: Long,
    currency: CurrencyInfo
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        MoneyText(minor, currency)
    }
}
