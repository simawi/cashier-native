package com.moaz.cashier.ui.screens

import com.moaz.cashier.ui.displayName
import com.moaz.cashier.ui.displaySymbol
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moaz.cashier.data.CartLine
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Expiry
import com.moaz.cashier.data.HeldCart
import com.moaz.cashier.data.LoyaltyMath
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.ProductAddon
import com.moaz.cashier.data.ProductVariant
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.ui.CartAddResult
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.LocalWindowWidthClass
import com.moaz.cashier.ui.rememberIsExpanded
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.CalculatorDialog
import com.moaz.cashier.ui.components.EditorSheet
import com.moaz.cashier.ui.components.BarcodeScannerDialog
import com.moaz.cashier.ui.components.AppTextField
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.InvoiceCard
import com.moaz.cashier.ui.components.InitialAvatar
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.QuantityStepper
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.SearchField
import com.moaz.cashier.ui.components.SecondaryButton
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.components.readableSemanticColor
import com.moaz.cashier.ui.theme.MoneyLargeStyle
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzElevation
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.ui.theme.MzSpacing
import com.moaz.cashier.util.InvoiceFormatter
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
    val allVariants by viewModel.variants.collectAsState()
    val allAddons by viewModel.addons.collectAsState()
    val pendingSelection by viewModel.pendingSelection.collectAsState()
    val pendingWeightProduct by viewModel.pendingWeightProduct.collectAsState()
    val pendingOutOfStockProduct by
        viewModel.pendingOutOfStockProduct.collectAsState()
    val pendingExpiredProduct by
        viewModel.pendingExpiredProduct.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isManagerUser = currentUser?.isManager == true
    val appliedPromo by viewModel.appliedPromo.collectAsState()
    val loyaltySettings by viewModel.loyaltySettings.collectAsState()
    val promoError by viewModel.promoError.collectAsState()

    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var method by rememberSaveable { mutableStateOf("cash") }
    // How the first payment of a credit sale is taken.
    var creditFirstMethod by rememberSaveable { mutableStateOf("cash") }
    var paidText by rememberSaveable { mutableStateOf("") }
    var discountText by rememberSaveable { mutableStateOf("") }
    var selectedCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var redeemPointsText by rememberSaveable { mutableStateOf("") }
    var invoicePointsBalance by remember {
        mutableStateOf<Long?>(null)
    }
    var invoiceText by rememberSaveable { mutableStateOf<String?>(null) }
    // Snapshot of the just-completed sale for printing (the dialog itself
    // only holds the invoice text; the cart is cleared on success).
    var invoicePrintSale by remember { mutableStateOf<Sale?>(null) }
    var invoicePrintItems by remember { mutableStateOf<List<SaleItem>>(emptyList()) }
    var invoiceCustomerName by rememberSaveable { mutableStateOf<String?>(null) }
    // Saveable sale id so the success dialog (and printing by id)
    // survives rotation even though the Sale snapshot does not.
    var invoiceSaleId by rememberSaveable { mutableStateOf<Long?>(null) }
    // SAF CreateDocument for «حفظ PDF» (v1.10.5): the user picks the
    // location, so no storage permission is needed.
    var pendingPdfSaleId by rememberSaveable { mutableStateOf<Long?>(null) }
    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val saleId = pendingPdfSaleId
        pendingPdfSaleId = null
        if (uri != null && saleId != null) {
            viewModel.saveInvoicePdf(context, uri, saleId)
        }
    }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showCheckout by rememberSaveable { mutableStateOf(false) }
    var splitCashText by rememberSaveable { mutableStateOf("") }
    var splitTransferText by rememberSaveable { mutableStateOf("") }
    var splitCreditText by rememberSaveable { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }
    var calculatorForPaid by remember { mutableStateOf(false) }
    var showManualBarcode by remember { mutableStateOf(false) }
    var manualBarcodeText by remember { mutableStateOf("") }
    var manualBarcodeError by remember { mutableStateOf<String?>(null) }
    var manualBarcodeSubmitting by remember { mutableStateOf(false) }
    var showHoldDialog by remember { mutableStateOf(false) }
    var holdLabelText by remember { mutableStateOf("") }
    var showHeldList by remember { mutableStateOf(false) }
    var pendingResume by remember { mutableStateOf<HeldCart?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var completingSale by remember { mutableStateOf(false) }

    val categories = remember(products) {
        val collator = java.text.Collator.getInstance(
            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                Locale("ar")
            } else {
                Locale.ENGLISH
            }
        )
        products.map { it.category.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith { a, b -> collator.compare(a, b) }
    }
    LaunchedEffect(categories) {
        if (selectedCategory != null && selectedCategory !in categories) {
            selectedCategory = null
        }
    }

    val filtered = remember(products, query, selectedCategory, allVariants) {
        val needle = normalizeSearchText(query)
        products
            .filter { product ->
                val matchesQuery = needle.isEmpty() ||
                    normalizeSearchText(product.name).contains(needle) ||
                    normalizeSearchText(product.category).contains(needle) ||
                    normalizeSearchText(product.barcode).contains(needle) ||
                    allVariants.any { variant ->
                        variant.productId == product.id &&
                            (normalizeSearchText(variant.name)
                                .contains(needle) ||
                                normalizeSearchText(variant.barcode)
                                    .contains(needle))
                    }
                val matchesCategory = selectedCategory == null ||
                    product.category.trim() == selectedCategory
                matchesQuery && matchesCategory
            }
            .sortedWith(
                // Available first, using the same availability rule as
                // the product card (variants / sold-by-weight).
                compareByDescending<Product> { product ->
                    val productVariants = allVariants.filter {
                        it.productId == product.id
                    }
                    product.soldByWeight ||
                        if (productVariants.isNotEmpty()) {
                            productVariants.any { it.stock > 0 }
                        } else {
                            product.stock > 0
                        }
                }.thenBy { normalizeSearchText(it.name) }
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
        cart.groupBy { it.product.id }
            .mapValues { entry -> entry.value.sumOf { it.quantity } }
    }
    val cartItemCount = cart.sumOf { it.quantity }
    val subtotalMinor = viewModel.cartSubtotalMinor()
    val promoDiscountMinor = viewModel.promoDiscountMinor()
    // Loyalty redemption: discount capped by the selected
    // customer's balance and the amount due after manual/promo
    // discounts. The repository re-validates inside its
    // transaction; invalid/excessive input blocks the sale below
    // instead of silently changing the amount.
    val totalBeforeLoyaltyMinor = viewModel.cartTotalMinor()
    val selectedCustomer = customers.firstOrNull {
        it.id == selectedCustomerId
    }
    val redeemParsed = redeemPointsText.trim().toLongOrNull()
    val redeemInvalid = redeemPointsText.isNotBlank() &&
        (redeemParsed == null || redeemParsed < 0L)
    val maxRedeemablePoints = if (selectedCustomer != null) {
        LoyaltyMath.maxRedeemablePoints(
            loyaltySettings,
            selectedCustomer.loyaltyPoints,
            totalBeforeLoyaltyMinor
        )
    } else {
        0L
    }
    val redeemPoints = if (redeemInvalid) {
        0L
    } else {
        minOf(redeemParsed ?: 0L, maxRedeemablePoints)
    }
    val loyaltyDiscountMinor = LoyaltyMath.redeemDiscountMinor(
        loyaltySettings, redeemPoints, totalBeforeLoyaltyMinor
    )
    val totalMinor = (totalBeforeLoyaltyMinor - loyaltyDiscountMinor)
        .coerceAtLeast(0L)
    val earnPreviewPoints = if (selectedCustomer != null) {
        LoyaltyMath.earnedPoints(loyaltySettings, totalMinor)
    } else {
        0L
    }
    var selectedCustomerBalance by remember { mutableStateOf(0L) }
    LaunchedEffect(selectedCustomerId, cart.isEmpty()) {
        selectedCustomerBalance = selectedCustomerId?.let {
            runCatching { viewModel.customerDebt(it) }.getOrDefault(0L)
        } ?: 0L
    }
    val customerCreditMinor =
        (-selectedCustomerBalance).coerceAtLeast(0L)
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
        WindowWidthSizeClass.Compact -> 148.dp
        WindowWidthSizeClass.Medium -> 158.dp
        else -> 168.dp
    }

    // Checkout actions shared by the bottom sheet and the Expanded side
    // panel, so both presentations run exactly the same logic.
    val onCompleteSale: () -> Unit = completeSale@{
        // Guard against double-taps recording the same sale twice while
        // the first completion is still writing.
        if (completingSale) return@completeSale
        if (cart.isEmpty()) {
            message = tr("السلة فارغة — اختر منتجاً أولاً")
            return@completeSale
        }
        // Invalid money text must stop the sale, never silently become
        // zero (a cash sale paid 0 with no debt recorded).
        val discountInvalid = discountText.isNotBlank() &&
            (MoneyMath.parse(discountText, baseCurrency.digits) == null ||
                discountMinorState > subtotalMinor)
        if (discountInvalid) {
            message = tr("راجع مبلغ الخصم — يجب أن يكون رقماً صحيحاً لا يزيد عن المجموع الفرعي")
            return@completeSale
        }
        if (method != "split" && paidText.isNotBlank()) {
            val parsedPaid = MoneyMath.parse(paidText, baseCurrency.digits)
            if (parsedPaid == null || parsedPaid < 0L) {
                message = tr("المبلغ المستلم غير صحيح — اكتبه بالأرقام فقط")
                return@completeSale
            }
            if (method == "credit" && parsedPaid > totalMinor) {
                message = tr("الدفعة الأولى أكبر من الإجمالي — راجع المبلغ")
                return@completeSale
            }
            if (method == "transfer" && parsedPaid > totalMinor) {
                // Transfer excess is not change and must not
                // silently vanish.
                message = tr("مبلغ التحويل أكبر من الإجمالي — راجع المبلغ، الزيادة لا تُحفظ")
                return@completeSale
            }
        }
        if (method == "split" &&
            listOf(splitCashText, splitTransferText, splitCreditText)
                .any { text ->
                    text.isNotBlank() &&
                        (MoneyMath.parse(text, baseCurrency.digits)
                            ?: -1L) < 0L
                }
        ) {
            message = tr("راجع مبالغ الدفع المقسّم — أدخلها بالأرقام فقط")
            return@completeSale
        }
        if (redeemInvalid) {
            message = tr("عدد نقاط الاستبدال غير صحيح — أدخله بالأرقام فقط")
            return@completeSale
        }
        if ((redeemParsed ?: 0L) > 0L && selectedCustomerId == null) {
            message = tr("اختر العميل أولاً لاستبدال نقاط الولاء")
            return@completeSale
        }
        if ((redeemParsed ?: 0L) > maxRedeemablePoints) {
            message = trf(
                "أقصى نقاط يمكن استبدالها في هذه الفاتورة هو %s نقطة",
                maxRedeemablePoints
            )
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
                    "وزّع المبلغ كاملاً على النقد والتحويل والدين قبل الإتمام"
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
            "credit" -> if (creditFirstMethod == "transfer") {
                0L
            } else {
                paidAmount
            }
            else -> splitCashMinor
        }
        val transferPaidAmount = when (method) {
            "transfer" -> minOf(paidAmount, totalMinor)
            "credit" -> if (creditFirstMethod == "transfer") {
                paidAmount
            } else {
                0L
            }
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
        val manualDiscountSnapshot = discountMinorState
            .coerceIn(0L, subtotalMinor)
        // Sale.discountMinor is the TOTAL discount (manual + promo
        // + loyalty); renderers derive each part from it.
        val discountSnapshot = manualDiscountSnapshot +
            promoDiscountMinor + loyaltyDiscountMinor
        val loyaltyDiscountSnapshot = loyaltyDiscountMinor
        val loyaltyRedeemedSnapshot = redeemPoints
        val loyaltyEarnedSnapshot = earnPreviewPoints
        val pointsBalanceSnapshot = selectedCustomer?.let {
            (it.loyaltyPoints - redeemPoints + earnPreviewPoints)
                .coerceAtLeast(0L)
        }
        val promoCodeSnapshot = if (promoDiscountMinor > 0L) {
            appliedPromo?.code ?: ""
        } else {
            ""
        }
        val promoDiscountSnapshot = promoDiscountMinor
        val totalSnapshot = totalMinor
        val soldBySnapshot = viewModel.currentUser.value?.name ?: ""
        val currencyCodeSnapshot = baseCurrency.code
        completingSale = true
        viewModel.completeSale(
            customerId = selectedCustomerId,
            paymentMethod = method,
            paidMinor = paidAmount,
            cashPaidMinor = cashPaidAmount,
            transferPaidMinor = transferPaidAmount,
            creditMinor = creditAmount,
            loyaltyPointsRedeemed = loyaltyRedeemedSnapshot
        ) { saleId ->
            completingSale = false
            if (saleId > 0) {
                invoiceSaleId = saleId
                invoicePrintSale = Sale(
                    id = saleId,
                    customerId = customerIdSnapshot,
                    paymentMethod = methodSnapshot,
                    subtotalMinor = subtotalSnapshot,
                    discountMinor = discountSnapshot,
                    promoCode = promoCodeSnapshot,
                    promoDiscountMinor = promoDiscountSnapshot,
                    loyaltyDiscountMinor = loyaltyDiscountSnapshot,
                    loyaltyPointsRedeemed = loyaltyRedeemedSnapshot,
                    loyaltyPointsEarned = loyaltyEarnedSnapshot,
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
                        // Weight/embedded-price lines carry their
                        // charged line price (quantity 1).
                        priceMinor = if (line.linePriceMinor != null) {
                            line.lineTotalMinor
                        } else {
                            line.unitPriceMinor
                        },
                        costMinor = line.variant?.costMinor
                            ?: line.product.costMinor,
                        quantity = line.quantity,
                        variantId = line.variant?.id,
                        variantName = line.variant?.name ?: "",
                        addonsText = line.addons.joinToString("، ") {
                            it.name
                        },
                        weightGrams = line.weightGrams
                    )
                }
                invoiceCustomerName = customerNameSnapshot
                invoicePointsBalance = pointsBalanceSnapshot
                redeemPointsText = ""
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
                    onManualBarcode = { showManualBarcode = true },
                    variants = allVariants,
                    addons = allAddons,
                    onOpenSalesHistory = onOpenSalesHistory,
                    onOpenShift = onOpenShift,
                    onOpenCalculator = {
                        calculatorForPaid = false
                        showCalculator = true
                    },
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
                            .imePadding()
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
                        manualDiscountMinor = discountMinorState,
                        appliedPromoCode = appliedPromo?.code,
                        promoDiscountMinor = promoDiscountMinor,
                        promoError = promoError,
                        onApplyPromo = { viewModel.applyPromo(it) },
                        onRemovePromo = { viewModel.removePromo() },
                        onDiscountChange = {
                            discountText = sanitizeMoneyInput(it)
                            viewModel.setDiscountMinor(
                                MoneyMath.parse(sanitizeMoneyInput(it), baseCurrency.digits) ?: 0L
                            )
                        },
                        onMethodChange = { method = it },
                        creditFirstMethod = creditFirstMethod,
                        onCreditFirstMethodChange = {
                            creditFirstMethod = it
                        },
                        customerCreditMinor = customerCreditMinor,
                        onPaidChange = { paidText = sanitizeMoneyInput(it) },
                        onSplitCashChange = { splitCashText = sanitizeMoneyInput(it) },
                        onSplitTransferChange = { splitTransferText = sanitizeMoneyInput(it) },
                        onSplitCreditChange = { splitCreditText = sanitizeMoneyInput(it) },
                        loyaltyEnabled = loyaltySettings.enabled,
                        customerPointsBalance =
                            selectedCustomer?.loyaltyPoints,
                        redeemPointsText = redeemPointsText,
                        maxRedeemablePoints = maxRedeemablePoints,
                        loyaltyDiscountMinor = loyaltyDiscountMinor,
                        earnPreviewPoints = earnPreviewPoints,
                        pointValueMinor =
                            loyaltySettings.pointValueMinor,
                        onRedeemPointsChange = {
                            redeemPointsText = it.filter { ch ->
                                ch.isDigit()
                            }
                        },
                        onUseMaxRedeem = {
                            redeemPointsText =
                                maxRedeemablePoints.toString()
                        },
                        onClearCustomer = {
                            selectedCustomerId = null
                            redeemPointsText = ""
                        },
                        onPickCustomer = { showCustomerPicker = true },
                        onSelectDisplayCurrency = { viewModel.setDisplayCurrency(it) },
                        onDecrease = { viewModel.changeQuantity(it, -1) },
                        onIncrease = { viewModel.changeQuantity(it, 1) },
                        onRemove = { viewModel.removeFromCart(it) },
                        onCompleteSale = onCompleteSale,
                        completingSale = completingSale,
                        onOpenCalculator = {
                            calculatorForPaid = true
                            showCalculator = true
                        },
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
            onManualBarcode = { showManualBarcode = true },
            variants = allVariants,
            addons = allAddons,
            onOpenSalesHistory = onOpenSalesHistory,
            onOpenShift = onOpenShift,
            onOpenCalculator = {
                calculatorForPaid = false
                showCalculator = true
            },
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
        EditorSheet(onDismissRequest = { showCheckout = false }) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                CheckoutContent(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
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
                    manualDiscountMinor = discountMinorState,
                    appliedPromoCode = appliedPromo?.code,
                    promoDiscountMinor = promoDiscountMinor,
                    promoError = promoError,
                    onApplyPromo = { viewModel.applyPromo(it) },
                    onRemovePromo = { viewModel.removePromo() },
                    onDiscountChange = {
                        discountText = sanitizeMoneyInput(it)
                        viewModel.setDiscountMinor(
                            MoneyMath.parse(sanitizeMoneyInput(it), baseCurrency.digits) ?: 0L
                        )
                    },
                    onMethodChange = { method = it },
                    creditFirstMethod = creditFirstMethod,
                    onCreditFirstMethodChange = {
                        creditFirstMethod = it
                    },
                    customerCreditMinor = customerCreditMinor,
                    onPaidChange = { paidText = sanitizeMoneyInput(it) },
                    onSplitCashChange = { splitCashText = sanitizeMoneyInput(it) },
                    onSplitTransferChange = { splitTransferText = sanitizeMoneyInput(it) },
                    onSplitCreditChange = { splitCreditText = sanitizeMoneyInput(it) },
                    loyaltyEnabled = loyaltySettings.enabled,
                    customerPointsBalance =
                        selectedCustomer?.loyaltyPoints,
                    redeemPointsText = redeemPointsText,
                    maxRedeemablePoints = maxRedeemablePoints,
                    loyaltyDiscountMinor = loyaltyDiscountMinor,
                    earnPreviewPoints = earnPreviewPoints,
                    pointValueMinor =
                        loyaltySettings.pointValueMinor,
                    onRedeemPointsChange = {
                        redeemPointsText = it.filter { ch ->
                            ch.isDigit()
                        }
                    },
                    onUseMaxRedeem = {
                        redeemPointsText =
                            maxRedeemablePoints.toString()
                    },
                    onClearCustomer = {
                        selectedCustomerId = null
                        redeemPointsText = ""
                    },
                    onPickCustomer = { showCustomerPicker = true },
                    onSelectDisplayCurrency = { viewModel.setDisplayCurrency(it) },
                    onDecrease = { viewModel.changeQuantity(it, -1) },
                    onIncrease = { viewModel.changeQuantity(it, 1) },
                    onRemove = { viewModel.removeFromCart(it) },
                    onCompleteSale = onCompleteSale,
                    completingSale = completingSale,
                    onOpenCalculator = {
                        calculatorForPaid = true
                        showCalculator = true
                    },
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

    if (showCalculator) {
        CalculatorDialog(
            onDismiss = { showCalculator = false },
            onUseResult = if (calculatorForPaid) {
                { result ->
                    if (result.trim().startsWith("-")) {
                        viewModel.showMessage(
                            tr("النتيجة سالبة — لا تصلح مبلغاً مدفوعاً"))
                    } else {
                        paidText = sanitizeMoneyInput(result)
                    }
                }
            } else {
                null
            },
            onMessage = { viewModel.showMessage(it) }
        )
    }

    if (showManualBarcode) {
        val barcodeFocusRequester = remember { FocusRequester() }
        val keyboardController = LocalSoftwareKeyboardController.current
        fun closeManualBarcode() {
            keyboardController?.hide()
            manualBarcodeText = ""
            manualBarcodeError = null
            manualBarcodeSubmitting = false
            showManualBarcode = false
        }
        fun submitManualBarcode() {
            // Normalize Arabic-Indic digits (٠١٢٣ / ۰۱۲۳) to Latin
            // before lookup, matching cashierBarcodeMatches search.
            val code = cashierLatinDigits(manualBarcodeText.trim())
            if (code.isEmpty() || manualBarcodeSubmitting) return
            manualBarcodeSubmitting = true
            manualBarcodeError = null
            viewModel.addScannedToCart(code) { result ->
                manualBarcodeSubmitting = false
                when (result) {
                    CartAddResult.ADDED,
                    CartAddResult.NEEDS_CHOICE,
                    CartAddResult.EXPIRED_CONFIRMATION ->
                        closeManualBarcode()
                    CartAddResult.OUT_OF_STOCK ->
                        manualBarcodeError =
                            tr("نفد مخزون هذا المنتج — لم تتم إضافته للسلة")
                    CartAddResult.NOT_FOUND ->
                        manualBarcodeError =
                            trf("لا يوجد منتج بالباركود %s", code)
                    CartAddResult.ERROR ->
                        manualBarcodeError =
                            tr("تعذّرت قراءة الباركود — حاول مجدداً")
                }
            }
        }
        LaunchedEffect(Unit) {
            runCatching { barcodeFocusRequester.requestFocus() }
            keyboardController?.show()
        }
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            // Default decor fitting: opting out of it could offset
            // touch targets on some devices, making Cancel/Add
            // appear frozen (Moaz, 2026-12-15).
            onDismissRequest = { closeManualBarcode() },
            title = {
                Text(
                    tr("إدخال الباركود يدوياً"),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(modifier = Modifier.imePadding().verticalScroll(rememberScrollState())) {
                    Text(
                        tr("اكتب باركود المنتج أو باركود الميزان ثم اضغط إضافة."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    AppTextField(
                        value = manualBarcodeText,
                        onValueChange = {
                            manualBarcodeText = it
                            manualBarcodeError = null
                        },
                        modifier = Modifier.focusRequester(barcodeFocusRequester),
                        isError = manualBarcodeError != null,
                        supportingText = manualBarcodeError,
                        label = tr("الباركود"),
                        placeholder = "20…",
                        leadingIcon = Icons.Filled.QrCodeScanner,
                        keyboardOptions = KeyboardOptions(
                            // Barcodes may contain letters (Code 39 etc.),
                            // not only digits.
                            keyboardType = KeyboardType.Ascii,
                            capitalization = KeyboardCapitalization.None,
                            autoCorrect = false,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { submitManualBarcode() }
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { submitManualBarcode() },
                    enabled = manualBarcodeText.isNotBlank() &&
                        !manualBarcodeSubmitting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إضافة"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { closeManualBarcode() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }

    // Variant/addon picker (v1.9.0), driven by the ViewModel so a
    // scanned variant barcode can preselect its variant.
    pendingSelection?.let { pending ->
        VariantAddonSheet(
            pending = pending,
            currency = baseCurrency,
            onDismiss = { viewModel.cancelPendingSelection() },
            onConfirm = { variant, selectedAddons ->
                viewModel.confirmSelection(variant, selectedAddons)
            }
        )
    }

    // Zero-stock product tapped by the manager: enter the real
    // quantity, save it, and the product is added to the cart.
    pendingOutOfStockProduct?.let { product ->
        OutOfStockQuantityDialog(
            product = product,
            onDismiss = { viewModel.cancelPendingOutOfStock() },
            onConfirm = { quantity ->
                viewModel.confirmOutOfStockQuantity(quantity)
            }
        )
    }

    // Expired product: explicit confirmation before it can enter
    // the cart (tap, scan, variant, scale or held-cart resume).
    pendingExpiredProduct?.let { product ->
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { viewModel.cancelExpiredAdd() },
            title = { Text(tr("منتج منتهي الصلاحية")) },
            text = {
                Text(
                    trf(
                        "المنتج \"%s\" منتهي الصلاحية (%s). هل تريد إضافته للسلة رغم الانتهاء؟",
                        product.name,
                        product.expiryDate?.let { Expiry.format(it) } ?: ""
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.confirmExpiredAdd() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        tr("إضافة رغم الانتهاء"),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.cancelExpiredAdd() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(tr("إلغاء")) }
            }
        )
    }

    // Weight entry for sold-by-weight products (v1.9.0).
    pendingWeightProduct?.let { product ->
        WeightEntryDialog(
            product = product,
            currency = baseCurrency,
            priceForGrams = { grams -> viewModel.weightPriceMinor(product, grams) },
            onDismiss = { viewModel.cancelPendingWeight() },
            onConfirm = { grams -> viewModel.addWeightLine(product, grams) }
        )
    }

    if (showHoldDialog) {
        var holdSaving by remember { mutableStateOf(false) }
        val holdLosesConfiguration = cart.any {
            it.variant != null || it.addons.isNotEmpty() ||
                it.weightGrams > 0 || it.linePriceMinor != null
        } || appliedPromo != null
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { if (!holdSaving) showHoldDialog = false },
            title = {
                Text(tr("تعليق الفاتورة"), modifier = Modifier.fillMaxWidth())
            },
            text = {
                Column(modifier = Modifier.imePadding().verticalScroll(rememberScrollState())) {
                    Text(
                        tr("اكتب اسماً يميّز هذه الفاتورة لاسترجاعها لاحقاً."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (holdLosesConfiguration) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            tr("تنبيه قبل التعليق: نوع المنتج والإضافات والوزن وكود الخصم لا تُحفظ في الفاتورة المعلّقة — ستعود الأصناف عادية وستحتاج إعادة اختيار التهيئة عند الاسترجاع."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    AppTextField(
                        value = holdLabelText,
                        onValueChange = { holdLabelText = it },
                        label = tr("اسم الفاتورة المعلّقة"),
                        placeholder = tr("مثال: زبون أبو أحمد"),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !holdSaving,
                    onClick = {
                        // Clear customer/payment and close ONLY
                        // after the hold is confirmed saved.
                        holdSaving = true
                        viewModel.holdCurrentCart(
                            holdLabelText.trim(),
                            selectedCustomerId
                        ) { success ->
                            holdSaving = false
                            if (success) {
                                holdLabelText = ""
                                paidText = ""
                                splitCashText = ""
                                splitTransferText = ""
                                splitCreditText = ""
                                discountText = ""
                                redeemPointsText = ""
                                selectedCustomerId = null
                                message = null
                                showHoldDialog = false
                                showCheckout = false
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("تعليق"))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !holdSaving,
                    onClick = { showHoldDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }

    if (showHeldList) {
        EditorSheet(onDismissRequest = { showHeldList = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        icon = Icons.Filled.PauseCircle,
                        color = MzColors.Warning,
                        size = 40.dp,
                        iconSize = 20.dp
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
                    val timeFormat = remember(
                        com.moaz.cashier.ui.AppLanguage.current
                    ) {
                        SimpleDateFormat(
                            "dd/MM/yyyy  •  hh:mm a",
                            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                Locale.Builder().setLanguage("ar")
                                    .setExtension('u', "nu-latn").build()
                            } else {
                                Locale.ENGLISH
                            }
                        )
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
                                                    .onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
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
                                                // Clear payment /
                                                // customer and close
                                                // only on success; a
                                                // failure keeps the
                                                // current selection.
                                                viewModel.resumeHeldCart(held) {
                                                    success, customerId ->
                                                    if (success) {
                                                        selectedCustomerId =
                                                            customerId
                                                        redeemPointsText = ""
                                                        paidText = ""
                                                        splitCashText = ""
                                                        splitTransferText = ""
                                                        splitCreditText = ""
                                                        message = null
                                                        showHeldList = false
                                                    }
                                                }
                                            }
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(tr("استرجاع"))
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        TextButton(
                                            onClick = {
                                                viewModel.deleteHeldCart(held)
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = null,
                                                tint = readableSemanticColor(MzColors.Danger),
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                tr("حذف"),
                                                color = readableSemanticColor(
                                                    MzColors.Danger
                                                )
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
            shape = RoundedCornerShape(MzRadius.xl),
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
                    viewModel.resumeHeldCart(held) { success, customerId ->
                        if (success) {
                            selectedCustomerId = customerId
                            redeemPointsText = ""
                            paidText = ""
                            splitCashText = ""
                            splitTransferText = ""
                            splitCreditText = ""
                            message = null
                            showHeldList = false
                        }
                    }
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
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { showCustomerPicker = false },
            title = {
                Text(tr("اختر العميل"), modifier = Modifier.fillMaxWidth())
            },
            text = {
                if (customers.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.People,
                        title = tr("لا يوجد عملاء"),
                        message = tr("أضف عميلاً من تبويب العملاء أولاً.")
                    )
                } else {
                    var customerQuery by remember { mutableStateOf("") }
                    val shownCustomers = remember(customers, customerQuery) {
                        val needle = normalizeSearchText(customerQuery)
                        if (needle.isEmpty()) {
                            customers
                        } else {
                            customers.filter { customer ->
                                normalizeSearchText(customer.name)
                                    .contains(needle) ||
                                    normalizeSearchText(customer.phone)
                                        .contains(needle)
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                    ) {
                        SearchField(
                            value = customerQuery,
                            onValueChange = { customerQuery = it },
                            placeholder = tr("ابحث بالاسم أو رقم الهاتف…")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (shownCustomers.isEmpty()) {
                            Text(
                                tr("لا توجد نتائج مطابقة"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        }
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(shownCustomers, key = { it.id }) { customer ->
                            AppCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(12.dp),
                                onClick = {
                                    if (selectedCustomerId !=
                                        customer.id
                                    ) {
                                        redeemPointsText = ""
                                    }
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
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            trf(
                                                "نقاط الولاء: %s نقطة",
                                                cashierGrouped(
                                                    customer.loyaltyPoints
                                                )
                                            ),
                                            style = MaterialTheme
                                                .typography.bodySmall,
                                            color = MaterialTheme
                                                .colorScheme
                                                .onSurfaceVariant
                                        )
                                        if (customer.phone.isNotBlank()) {
                                            Text(
                                                // Isolate so +249… keeps its
                                                // order inside RTL.
                                                "\u2066" + customer.phone +
                                                    "\u2069",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme
                                                    .onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (selectedCustomerId == customer.id) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = tr("مختار"),
                                            tint = readableSemanticColor(MzColors.Success)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showCustomerPicker = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إغلاق"))
                }
            }
        )
    }

    invoiceText?.let { text ->
        val dismissInvoice = {
            invoiceText = null
            invoiceSaleId = null
            invoicePrintSale = null
            invoicePrintItems = emptyList()
            invoiceCustomerName = null
            invoicePointsBalance = null
        }
        // Custom dialog (v1.10.6): AlertDialog squeezed its text slot,
        // clipping the invoice card top and the PDF/share/copy row.
        // Here the card scrolls in the flexible middle and every
        // action stays fully visible at any height/font scale.
        Dialog(
            onDismissRequest = dismissInvoice,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            // Short landscape windows: drop the medallion and
            // tighten padding so print/share/new-sale actions
            // stay on screen (the invoice itself scrolls).
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
            val shortDialog = maxHeight < 560.dp
            Surface(
                shape = RoundedCornerShape(MzRadius.xl),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(
                        horizontal = 16.dp,
                        vertical = if (shortDialog) 8.dp else 24.dp
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (shortDialog) 12.dp else 20.dp)
                ) {
                    if (!shortDialog) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            IconBadge(
                                icon = Icons.Filled.CheckCircle,
                                color = MzColors.Success,
                                size = 56.dp,
                                iconSize = 32.dp
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Text(
                        tr("تم البيع بنجاح"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                    Spacer(
                        modifier = Modifier.height(
                            if (shortDialog) 8.dp else 14.dp
                        )
                    )
                // Copy/share always carry the plain-text invoice from
                // InvoiceFormatter (via buildInvoiceText); fall back to
                // formatting the snapshot if that text came back empty.
                val shareText = text.ifBlank {
                    invoicePrintSale?.let { sale ->
                        InvoiceFormatter.format(
                            shopName = shopName,
                            currency = baseCurrency,
                            phone = shopPhone,
                            sale = sale,
                            items = invoicePrintItems,
                            customerName = invoiceCustomerName
                        )
                    } ?: text
                }

                    // Designed invoice card (v1.10.2), scrollable and
                    // height-capped so a long invoice never pushes the
                    // actions off screen. The Sale snapshot does not
                    // survive rotation, so after one the raw text is
                    // shown instead of an empty card.
                    val cardSale = invoicePrintSale
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                    if (cardSale != null) {
                            InvoiceCard(
                                shopName = shopName,
                                phone = shopPhone,
                                logoPath = shopLogoPath,
                                currency = baseCurrency,
                                sale = cardSale,
                                items = invoicePrintItems,
                                customerName = invoiceCustomerName,
                                customerPointsBalance =
                                    invoicePointsBalance
                            )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(MzRadius.md),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // No monospace: it breaks Arabic shaping.
                            Text(
                                text,
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    PrimaryButton(
                        text = tr("طباعة الفاتورة"),
                        onClick = {
                            val printId = invoicePrintSale?.id ?: invoiceSaleId
                            if (printId != null) {
                                viewModel.printInvoiceSmart(context, printId)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = invoicePrintSale != null ||
                            invoiceSaleId != null,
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(tr("طباعة عبر النظام"))
                        }
                    }
                    // Copy/share live in the content, not the dialog
                    // button row, where three actions clipped on narrow
                    // screens and in English.
                    // Save PDF (SAF) / share PDF / copy text (v1.10.5).
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SecondaryButton(
                            text = tr("حفظ PDF"),
                            onClick = {
                                val pdfId = invoicePrintSale?.id
                                    ?: invoiceSaleId
                                if (pdfId != null) {
                                    pendingPdfSaleId = pdfId
                                    runCatching {
                                        savePdfLauncher.launch(
                                            InvoicePrinter.invoiceFileName(
                                                invoiceCustomerName, pdfId
                                            )
                                        )
                                    }.onFailure {
                                        pendingPdfSaleId = null
                                        viewModel.showMessage(
                                            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                                "تعذّر فتح منتقي الملفات — حاول مجدداً"
                                            } else {
                                                "Could not open the file picker — try again"
                                            }
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = invoicePrintSale != null ||
                                invoiceSaleId != null,
                            icon = Icons.Filled.PictureAsPdf,
                            compact = true
                        )
                        SecondaryButton(
                            text = tr("مشاركة"),
                            onClick = {
                                val pdfId = invoicePrintSale?.id
                                    ?: invoiceSaleId
                                if (pdfId != null) {
                                    runCatching {
                                        viewModel.shareInvoicePdf(context, pdfId)
                                    }.onFailure {
                                        viewModel.showMessage(
                                            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                                "تعذّرت مشاركة الفاتورة — حاول مجدداً"
                                            } else {
                                                "Could not share the invoice — try again"
                                            }
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = invoicePrintSale != null ||
                                invoiceSaleId != null,
                            icon = Icons.Filled.Share,
                            compact = true
                        )
                        SecondaryButton(
                            text = tr("نسخ"),
                            onClick = {
                                val clipboard = context.getSystemService(
                                    Context.CLIPBOARD_SERVICE
                                ) as ClipboardManager
                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText(tr("فاتورة"), shareText)
                                )
                                viewModel.showMessage(tr("تم نسخ الفاتورة"))
                            },
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.ContentCopy,
                            compact = true
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    PrimaryButton(
                        text = tr("بيع جديد"),
                        onClick = dismissInvoice,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Filled.Add
                    )
                    // Undo last sale (v1.10.17): immediate, from the
                    // success dialog only; manager-only inside
                    // viewModel.voidSale, with confirmation.
                    var showUndoConfirm by remember {
                        mutableStateOf(false)
                    }
                    if (invoicePrintSale != null && isManagerUser) {
                        TextButton(
                            onClick = { showUndoConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                tr("تراجع عن هذا البيع"),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (showUndoConfirm) {
                        AlertDialog(
                            onDismissRequest = {
                                showUndoConfirm = false
                            },
                            title = { Text(tr("تراجع عن هذا البيع")) },
                            text = {
                                Text(
                                    tr("سيُلغى البيع ويعود المخزون كما كان. متابعة؟")
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        invoicePrintSale?.let { sale ->
                                            viewModel.voidSale(sale) { success ->
                                                if (success) {
                                                    showUndoConfirm = false
                                                    dismissInvoice()
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Text(tr("تراجع"))
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        showUndoConfirm = false
                                    }
                                ) {
                                    Text(tr("إلغاء"))
                                }
                            }
                        )
                    }
                }
            }
            }
        }
    }
}

/**
 * Products area of the POS: header, search, categories and the product
 * grid. On Compact/Medium it fills the screen with the cart summary bar
 * below; on Expanded it is the start pane beside the checkout panel and
 * the cart bar is hidden (the panel replaces it).
 */
@OptIn(ExperimentalLayoutApi::class)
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
    onManualBarcode: () -> Unit,
    variants: List<ProductVariant>,
    addons: List<ProductAddon>,
    onOpenSalesHistory: () -> Unit,
    onOpenShift: () -> Unit,
    onOpenCalculator: () -> Unit = {},
    onCheckout: () -> Unit
) {
    // Short landscape windows: collapse the title header, the
    // history/shift buttons and the manual-barcode row so the
    // product grid keeps a usable height.
    BoxWithConstraints(modifier = modifier) {
    val shortHeight = maxHeight < 520.dp
    // POS curtain (v1.12.5): tools/filters start folded so more
    // products show; drag the handle down (or tap it) to expand,
    // drag up to fold. Search + scanner always stay visible.
    var headerExpanded by rememberSaveable { mutableStateOf(false) }
    val showExtras = headerExpanded
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(
                start = 12.dp, end = 12.dp,
                top = if (shortHeight) 6.dp else 8.dp
            )
        ) {
            AnimatedVisibility(
                visible = showExtras,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
            Column {
            ScreenHeader(
                title = tr("نقطة البيع"),
                subtitle = null,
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
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (heldCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(MzRadius.pill),
                                    // Deep brand blue: white count text
                                    // stays above 4.5:1 in both themes.
                                    color = MzColors.PrimaryDark,
                                    contentColor = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .heightIn(min = 20.dp)
                                        .widthIn(min = 20.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(
                                            horizontal = 5.dp
                                        )
                                    ) {
                                        Text(
                                            if (heldCount > 99) {
                                                "99+"
                                            } else {
                                                heldCount.toString()
                                            },
                                            style = MaterialTheme.typography
                                                .labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = onOpenCalculator,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Calculate,
                                contentDescription = tr("الحاسبة"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusPill(
                            modifier = Modifier
                                .widthIn(max = 140.dp),
                            text = trf(
                                "%s في السلة",
                                cashierGrouped(cartItemCount)
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            icon = Icons.Filled.ShoppingCart
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.height(4.dp))
            // Compact action chips (v1.10.17 declutter): small,
            // auto-aligned, wrap instead of crowding the header.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PosActionChip(
                    label = tr("الفواتير والمرتجعات"),
                    icon = Icons.Filled.ReceiptLong,
                    onClick = onOpenSalesHistory
                )
                PosActionChip(
                    label = tr("الوردية"),
                    icon = Icons.Filled.Schedule,
                    onClick = onOpenShift
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SearchField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = tr("ابحث بالاسم أو الباركود…"),
                    modifier = Modifier.weight(1f),
                    compact = true
                )
                if (shortHeight) {
                    // Short landscape: manual barcode and held
                    // invoices stay reachable even with the tools
                    // curtain folded.
                    IconButton(
                        onClick = onShowHeldList,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Filled.PauseCircle,
                            contentDescription = tr("الفواتير المعلّقة"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    IconButton(
                        onClick = onManualBarcode,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Filled.Keyboard,
                            contentDescription = tr("إدخال الباركود يدوياً"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(MzRadius.lg),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(MzRadius.lg))
                        .clickable { onShowScanner() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.QrCodeScanner,
                            contentDescription = tr("مسح الباركود"),
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = showExtras,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
            Column {
            Spacer(modifier = Modifier.height(2.dp))
            TextButton(
                onClick = onManualBarcode,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    Icons.Filled.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("إدخال باركود أو كود ميزان يدوياً"))
            }
            if (categories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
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
            }
            // Curtain handle: tap or drag down/up to expand/fold.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(MzRadius.pill))
                    .clickable { headerExpanded = !headerExpanded }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            if (dragAmount > 6f) headerExpanded = true
                            if (dragAmount < -6f) headerExpanded = false
                        }
                    }
                    .padding(vertical = 4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(MzRadius.pill),
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.width(44.dp).height(4.dp)
                ) {}
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    tr(
                        if (headerExpanded) "إخفاء الأدوات والفلاتر"
                        else "الأدوات والفلاتر"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    if (headerExpanded) Icons.Filled.ExpandLess
                    else Icons.Filled.ExpandMore,
                    contentDescription = tr(
                        if (headerExpanded) "إخفاء الأدوات والفلاتر"
                        else "الأدوات والفلاتر"
                    ),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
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
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { product ->
                            ProductGridCard(
                                product = product,
                                currency = baseCurrency,
                                quantityInCart = cartQuantities[product.id] ?: 0,
                                variants = variants.filter {
                                    it.productId == product.id
                                },
                                hasAddons = addons.any {
                                    it.productId == product.id && it.active
                                },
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
    manualDiscountMinor: Long,
    appliedPromoCode: String?,
    promoDiscountMinor: Long,
    promoError: String?,
    onApplyPromo: (String) -> Unit,
    onRemovePromo: () -> Unit,
    onDiscountChange: (String) -> Unit,
    onMethodChange: (String) -> Unit,
    creditFirstMethod: String = "cash",
    onCreditFirstMethodChange: (String) -> Unit = {},
    customerCreditMinor: Long = 0L,
    onPaidChange: (String) -> Unit,
    onSplitCashChange: (String) -> Unit,
    onSplitTransferChange: (String) -> Unit,
    onSplitCreditChange: (String) -> Unit,
    loyaltyEnabled: Boolean = false,
    customerPointsBalance: Long? = null,
    redeemPointsText: String = "",
    maxRedeemablePoints: Long = 0L,
    loyaltyDiscountMinor: Long = 0L,
    earnPreviewPoints: Long = 0L,
    pointValueMinor: Long = 0L,
    onRedeemPointsChange: (String) -> Unit = {},
    onUseMaxRedeem: () -> Unit = {},
    onClearCustomer: () -> Unit = {},
    onPickCustomer: () -> Unit,
    onSelectDisplayCurrency: (String) -> Unit,
    onDecrease: (CartLine) -> Unit,
    onIncrease: (CartLine) -> Unit,
    onRemove: (CartLine) -> Unit,
    onCompleteSale: () -> Unit,
    completingSale: Boolean = false,
    onOpenCalculator: () -> Unit = {},
    onHold: () -> Unit
) {
    // Reset the promo box when a sale/hold empties the cart, so a stale
    // code from the previous customer is not left on screen.
    var promoText by remember(cart.isEmpty()) { mutableStateOf("") }
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Filled.ShoppingCart,
                color = MzColors.Accent,
                size = 40.dp,
                iconSize = 20.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tr("مراجعة السلة والدفع"),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    trf(
                        "%s صنف في عملية البيع الحالية",
                        cashierGrouped(cartItemCount)
                    ),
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
                        // Two rows: name/details get the full width
                        // (previously squeezed between the stepper and
                        // the delete button), controls sit below.
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InitialAvatar(line.product.name, size = 42.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        if (line.variant != null) {
                                            line.product.name + " — " +
                                                line.variant.name
                                        } else {
                                            line.product.name
                                        },
                                        style = MaterialTheme.typography
                                            .titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (line.addons.isNotEmpty()) {
                                        Text(
                                            "+ " + line.addons
                                                .joinToString("، ") { it.name },
                                            style = MaterialTheme.typography
                                                .bodySmall,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (line.weightGrams > 0) {
                                        Text(
                                            trf(
                                                "%s كجم",
                                                InvoiceFormatter
                                                    .formatWeightKg(
                                                        line.weightGrams
                                                    )
                                            ),
                                            style = MaterialTheme.typography
                                                .bodySmall,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant
                                        )
                                    } else if (line.linePriceMinor == null) {
                                        Text(
                                            "\u2066" + trf(
                                                "%s × %s",
                                                MoneyMath.format(
                                                    line.unitPriceMinor,
                                                    baseCurrency
                                                ),
                                                line.quantity
                                            ) + "\u2069",
                                            style = MaterialTheme.typography
                                                .bodySmall,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onRemove(line) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = tr("حذف من السلة"),
                                        tint = readableSemanticColor(
                                            MzColors.Danger
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (line.weightGrams > 0 ||
                                    line.linePriceMinor != null
                                ) {
                                    // Weighed lines keep quantity 1.
                                    StatusPill(
                                        text = tr("بالوزن"),
                                        color = MaterialTheme.colorScheme
                                            .primary
                                    )
                                } else {
                                    QuantityStepper(
                                        quantity = line.quantity,
                                        onDecrease = { onDecrease(line) },
                                        onIncrease = { onIncrease(line) },
                                        increaseEnabled = line.quantity <
                                            (line.variant?.stock
                                                ?: line.product.stock)
                                    )
                                    if (line.quantity >=
                                        (line.variant?.stock
                                            ?: line.product.stock)
                                    ) {
                                        Spacer(
                                            modifier = Modifier.width(8.dp)
                                        )
                                        Text(
                                            tr("وصلت حد المخزون المتوفر"),
                                            style = MaterialTheme.typography
                                                .bodySmall,
                                            color = readableSemanticColor(
                                                MzColors.Warning
                                            ),
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                                if (line.weightGrams > 0 ||
                                    line.linePriceMinor != null
                                ) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                                MoneyText(
                                    line.lineTotalMinor,
                                    baseCurrency,
                                    style = MaterialTheme.typography
                                        .titleMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                    maxLines = 2,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .widthIn(max = 150.dp)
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
        val discountTooLarge = manualDiscountMinor > subtotalMinor &&
            subtotalMinor > 0L
        AppTextField(
            value = discountText,
            onValueChange = onDiscountChange,
            label = trf("الخصم (%s)", baseCurrency.displaySymbol()),
            placeholder = "0",
            isError = discountTooLarge,
            supportingText = if (discountTooLarge) {
                tr("الخصم أكبر من المجموع الفرعي")
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            )
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (manualDiscountMinor > 0L) {
            Spacer(modifier = Modifier.height(8.dp))
            AmountRow(tr("الخصم اليدوي"), -manualDiscountMinor, baseCurrency)
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (appliedPromoCode != null) {
            Surface(
                shape = RoundedCornerShape(MzRadius.sm),
                color = MzColors.Success.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = 14.dp, vertical = 10.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = readableSemanticColor(MzColors.Success),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            trf("كود الخصم: %s", appliedPromoCode),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (promoDiscountMinor > 0L) {
                            Text(
                                trf(
                                    "خصم الكود: %s",
                                    MoneyMath.format(
                                        promoDiscountMinor, baseCurrency
                                    )
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        } else {
                            Text(
                                tr(
                                    "الكود مطبّق لكنه لا يمنح خصماً على السلة الحالية (تحقق من الحد الأدنى)"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = readableSemanticColor(
                                    MzColors.Warning
                                )
                            )
                        }
                    }
                    TextButton(onClick = onRemovePromo) {
                        Text(
                            tr("إزالة"),
                            color = readableSemanticColor(MzColors.Danger)
                        )
                    }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppTextField(
                    value = promoText,
                    onValueChange = { promoText = it },
                    label = tr("كود الخصم"),
                    placeholder = tr("مثال: WELCOME10"),
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrect = false,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (promoText.isNotBlank() &&
                                cart.isNotEmpty()
                            ) {
                                onApplyPromo(promoText)
                            }
                        }
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                SecondaryButton(
                    text = tr("تطبيق"),
                    onClick = { onApplyPromo(promoText) },
                    enabled = promoText.isNotBlank() && cart.isNotEmpty()
                )
            }
            promoError?.let { error ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        if (promoDiscountMinor > 0L) {
            Spacer(modifier = Modifier.height(8.dp))
            AmountRow(tr("خصم كود الخصم"), -promoDiscountMinor, baseCurrency)
        }
        if (loyaltyEnabled) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Stars,
                    contentDescription = null,
                    tint = MzColors.Accent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    tr("نقاط الولاء"),
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (selectedCustomerId == null) {
                Text(
                    tr("اختر العميل بالأسفل ليكسب نقاطاً على هذه الفاتورة أو يستبدل رصيده خصماً."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    trf(
                        "رصيد العميل: %s نقطة (قيمة النقطة %s)",
                        customerPointsBalance ?: 0L,
                        MoneyMath.format(pointValueMinor, baseCurrency)
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                if ((customerPointsBalance ?: 0L) > 0L &&
                    pointValueMinor > 0L
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppTextField(
                            value = redeemPointsText,
                            onValueChange = onRedeemPointsChange,
                            label = tr("نقاط للاستبدال"),
                            placeholder = "0",
                            leadingIcon = Icons.Filled.Stars,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                autoCorrect = false,
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryButton(
                            text = trf(
                                "الأقصى (%s)",
                                cashierGrouped(maxRedeemablePoints)
                            ),
                            onClick = onUseMaxRedeem,
                            enabled = maxRedeemablePoints > 0L,
                            modifier = Modifier
                                .widthIn(max = 170.dp)
                        )
                    }
                }
                if (loyaltyDiscountMinor > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AmountRow(
                        tr("خصم نقاط الولاء"),
                        -loyaltyDiscountMinor,
                        baseCurrency
                    )
                }
                if (earnPreviewPoints > 0L) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        trf(
                            "سيكسب العميل %s نقطة على هذه الفاتورة",
                            earnPreviewPoints
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = readableSemanticColor(MzColors.Success)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(MzRadius.lg),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = MzSpacing.lg,
                    vertical = MzSpacing.md
                ),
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
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 200.dp)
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
                        shape = RoundedCornerShape(MzRadius.pill),
                        selected = displayCurrency.code == currency.code,
                        onClick = {
                            onSelectDisplayCurrency(currency.code)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = {
                            Text(
                                "${currency.displayName()} (${currency.code})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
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
                label = tr("دفع مقسّم"),
                icon = Icons.Filled.CallSplit,
                selected = method == "split",
                modifier = Modifier.weight(1f),
                onClick = { onMethodChange("split") }
            )
        }

        if (loyaltyEnabled || method == "credit" ||
            (method == "split" && splitCreditMinor > 0)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            val selectedCustomerName = customers.firstOrNull {
                it.id == selectedCustomerId
            }?.name
            SecondaryButton(
                text = selectedCustomerName ?: if (
                    method == "credit" ||
                    (method == "split" && splitCreditMinor > 0)
                ) {
                    tr("اختر العميل للبيع بالدين")
                } else {
                    tr("اختر العميل (لنقاط الولاء)")
                },
                onClick = onPickCustomer,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.People
            )
            if (selectedCustomerId != null && method != "credit" &&
                splitCreditMinor <= 0L
            ) {
                TextButton(onClick = onClearCustomer) {
                    Text(tr("إلغاء اختيار العميل"))
                }
            }
            if (selectedCustomerId != null && customerCreditMinor > 0L) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    trf(
                        "رصيد لصالح العميل (%s) — يُخصم تلقائياً من دينه عند البيع بالدين",
                        MoneyMath.format(customerCreditMinor, baseCurrency)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = readableSemanticColor(MzColors.Success),
                    fontWeight = FontWeight.Bold
                )
            }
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
                label = trf("نقداً (%s)", baseCurrency.displaySymbol()),
                placeholder = "0",
                leadingIcon = Icons.Filled.Payments,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                )
            )
            Spacer(modifier = Modifier.height(10.dp))
            AppTextField(
                value = splitTransferText,
                onValueChange = onSplitTransferChange,
                label = trf("تحويل (%s)", baseCurrency.displaySymbol()),
                placeholder = "0",
                leadingIcon = Icons.Filled.SwapHoriz,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                )
            )
            Spacer(modifier = Modifier.height(10.dp))
            AppTextField(
                value = splitCreditText,
                onValueChange = onSplitCreditChange,
                label = trf("دين (%s)", baseCurrency.displaySymbol()),
                placeholder = "0",
                leadingIcon = Icons.Filled.CreditCard,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                FilterChip(
                    shape = RoundedCornerShape(MzRadius.pill),
                    selected = false,
                    modifier = Modifier.heightIn(min = 48.dp),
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
                }
                if (splitCashText.isNotBlank() ||
                    splitTransferText.isNotBlank() ||
                    splitCreditText.isNotBlank()
                ) {
                    item {
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        selected = false,
                        modifier = Modifier.heightIn(min = 48.dp),
                        onClick = {
                            onSplitCashChange("")
                            onSplitTransferChange("")
                            onSplitCreditChange("")
                        },
                        label = { Text(tr("مسح الدفع المقسّم")) }
                    )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(MzRadius.lg),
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
                                tr("تم توزيع المبلغ كاملاً")
                            splitRemainingMinor > 0 ->
                                tr("المتبقي من الدفع المقسّم")
                            else -> tr("المبلغ الموزّع يزيد عن الإجمالي")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    MoneyText(
                        minor = kotlin.math.abs(splitRemainingMinor),
                        currency = baseCurrency,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(max = 200.dp),
                        color = when {
                            splitRemainingMinor == 0L -> MzColors.Success
                            splitRemainingMinor > 0 -> MzColors.Warning
                            else -> MaterialTheme.colorScheme.error
                        }
                    )
                }
            }
        } else {
        if (method == "credit") {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                tr("طريقة الدفعة الأولى"),
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    shape = RoundedCornerShape(MzRadius.pill),
                    modifier = Modifier.heightIn(min = 48.dp),
                    selected = creditFirstMethod != "transfer",
                    onClick = { onCreditFirstMethodChange("cash") },
                    label = { Text(tr("نقداً")) }
                )
                FilterChip(
                    shape = RoundedCornerShape(MzRadius.pill),
                    modifier = Modifier.heightIn(min = 48.dp),
                    selected = creditFirstMethod == "transfer",
                    onClick = { onCreditFirstMethodChange("transfer") },
                    label = { Text(tr("تحويل")) }
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        AppTextField(
            value = paidText,
            onValueChange = onPaidChange,
            label = if (method == "credit") {
                trf("الدفعة الأولى (%s)", baseCurrency.displaySymbol())
            } else {
                trf("المستلم من العميل (%s)", baseCurrency.displaySymbol())
            },
            // Credit: blank means a zero first payment (all debt),
            // unlike cash/transfer where blank means paid in full.
            placeholder = if (method == "credit") {
                tr("0 — فارغ يعني صفر")
            } else {
                MoneyMath.formatPlain(totalMinor, baseCurrency.digits)
            },
            leadingIcon = Icons.Filled.Payments,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
            FilterChip(
                shape = RoundedCornerShape(MzRadius.pill),
                selected = paidMinor == totalMinor && paidText.isNotBlank(),
                onClick = {
                    onPaidChange(
                        MoneyMath.formatPlain(
                            totalMinor,
                            baseCurrency.digits
                        )
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp),
                label = { Text(tr("كامل المبلغ")) }
            )
            }
            item {
            FilterChip(
                shape = RoundedCornerShape(MzRadius.pill),
                selected = false,
                onClick = onOpenCalculator,
                modifier = Modifier.heightIn(min = 48.dp),
                label = { Text(tr("الحاسبة")) }
            )
            }
            if (paidText.isNotBlank()) {
                item {
                FilterChip(
                    shape = RoundedCornerShape(MzRadius.pill),
                    selected = false,
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = { onPaidChange("") },
                    label = { Text(tr("مسح المستلم")) }
                )
                }
            }
        }

        if (paidText.isNotBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            val isChange = method == "cash" && paidMinor >= totalMinor
            Surface(
                shape = RoundedCornerShape(MzRadius.lg),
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
                            isChange -> tr("الباقي للعميل")
                            method == "transfer" &&
                                paidMinor > totalMinor ->
                                tr("التحويل أكبر من الإجمالي — الزيادة لا تُحفظ")
                            method == "credit" -> tr("المتبقي ديناً على العميل")
                            else -> tr("المتبقي على العميل")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    MoneyText(
                        minor = when {
                            isChange -> changeMinor
                            method == "transfer" &&
                                paidMinor > totalMinor ->
                                paidMinor - totalMinor
                            else -> remainingMinor
                        },
                        currency = baseCurrency,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(max = 200.dp),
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
                shape = RoundedCornerShape(MzRadius.sm),
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    it,
                    modifier = Modifier
                        .padding(12.dp)
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        PrimaryButton(
            text = if (completingSale) {
                tr("جارٍ إتمام البيع…")
            } else {
                tr("إتمام البيع")
            },
            onClick = onCompleteSale,
            modifier = Modifier.fillMaxWidth(),
            enabled = cart.isNotEmpty() && !completingSale,
            loading = completingSale,
            icon = Icons.Filled.CheckCircle
        )
        Spacer(modifier = Modifier.height(10.dp))
        SecondaryButton(
            text = tr("تعليق الفاتورة"),
            onClick = onHold,
            modifier = Modifier.fillMaxWidth(),
            enabled = cart.isNotEmpty() && !completingSale,
            icon = Icons.Filled.PauseCircle
        )
    }
}

/** Small pill action for the POS header (v1.10.17 declutter). */
@Composable
private fun PosActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(MzRadius.pill),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.primary,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .widthIn(max = 280.dp)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(MzRadius.pill))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        shape = RoundedCornerShape(MzRadius.pill),
        selected = selected,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp).widthIn(max = 230.dp),
        label = {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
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
    variants: List<ProductVariant>,
    hasAddons: Boolean,
    onClick: () -> Unit
) {
    // Variant products draw on variant stock; weight products are
    // weighed at the counter, so plain stock does not gate them.
    val outOfStock = when {
        product.soldByWeight -> false
        variants.isNotEmpty() -> variants.all { it.stock <= 0 }
        else -> product.stock <= 0
    }
    val lowStock = !outOfStock && !product.soldByWeight &&
        variants.isEmpty() && product.stock <= product.lowStockThreshold
    val selected = quantityInCart > 0
    Card(
        onClick = onClick,
        // Always clickable: an out-of-stock tap must explain itself
        // (manager quantity dialog / clear message), never do
        // nothing silently (Moaz, 2026-12-15).
        enabled = true,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 168.dp)
            .alpha(if (outOfStock) 0.72f else 1f),
        shape = RoundedCornerShape(MzRadius.lg),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (selected) {
                MzElevation.raised
            } else {
                MzElevation.card
            }
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MzColors.Teal
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 148.dp)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                IconBadge(
                    icon = Icons.Filled.Inventory2,
                    color = MaterialTheme.colorScheme.primary,
                    size = 36.dp,
                    iconSize = 20.dp
                )
                Box(contentAlignment = Alignment.Center) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = selected,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut(),
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(MzRadius.pill),
                            color = MzColors.Success,
                            contentColor = Color.White,
                            modifier = Modifier
                                .heightIn(min = 22.dp)
                                .widthIn(min = 22.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 5.dp)
                            ) {
                                Text(
                                    if (quantityInCart > 99) {
                                        "99+"
                                    } else {
                                        quantityInCart.toString()
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                product.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 36.dp)
            )
            // Reserve the category line so cards in a row align even
            // when some products have no category.
            Text(
                product.category.ifBlank { " " },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val expiryStatus = Expiry.status(
                product.expiryDate, System.currentTimeMillis()
            )
            if (expiryStatus == Expiry.Status.EXPIRED ||
                expiryStatus == Expiry.Status.EXPIRING_SOON
            ) {
                Spacer(modifier = Modifier.height(4.dp))
                StatusPill(
                    text = if (expiryStatus == Expiry.Status.EXPIRED) {
                        tr("منتهي الصلاحية")
                    } else {
                        tr("ينتهي قريباً")
                    },
                    color = if (expiryStatus == Expiry.Status.EXPIRED) {
                        MzColors.Danger
                    } else {
                        MzColors.Warning
                    }
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
            if (product.soldByWeight) {
                Text(
                    "\u2066" + trf(
                        "%s / كجم",
                        MoneyMath.format(product.priceMinor, currency)
                    ) + "\u2069",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (variants.isNotEmpty()) {
                // Cheapest variant price, labelled as a starting price.
                Text(
                    trf(
                        "من %s",
                        MoneyMath.format(
                            variants.minOf { it.priceMinor },
                            currency
                        )
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                MoneyText(
                    product.priceMinor,
                    currency,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2
                )
            }
            if (variants.isNotEmpty() || hasAddons) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    when {
                        variants.isNotEmpty() && hasAddons ->
                            tr("أنواع وإضافات")
                        variants.isNotEmpty() -> trf(
                            "%s أنواع",
                            cashierGrouped(variants.size)
                        )
                        else -> tr("إضافات اختيارية")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
            StatusPill(
                text = when {
                    outOfStock -> tr("نفد")
                    product.soldByWeight -> tr("يباع بالوزن")
                    variants.isNotEmpty() -> trf(
                        "متوفر • %s",
                        cashierGrouped(variants.sumOf { it.stock })
                    )
                    lowStock -> trf(
                        "المتبقي %s",
                        cashierGrouped(product.stock)
                    )
                    else -> trf(
                        "متوفر • %s",
                        cashierGrouped(product.stock)
                    )
                },
                color = when {
                    outOfStock -> MzColors.Danger
                    lowStock -> MzColors.Warning
                    else -> MzColors.Success
                }
            )
            Surface(
                shape = CircleShape,
                color = if (outOfStock) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
                contentColor = if (outOfStock) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onPrimary
                },
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = trf("إضافة %s للسلة", product.name),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            }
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
        shadowElevation = MzElevation.raised,
        tonalElevation = MzElevation.card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(MzRadius.md))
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
                        shape = RoundedCornerShape(MzRadius.pill),
                        color = MzColors.Success,
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .heightIn(min = 18.dp)
                            .widthIn(min = 18.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 5.dp)
                        ) {
                            Text(
                                if (itemCount > 99) {
                                    "99+"
                                } else {
                                    itemCount.toString()
                                },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (itemCount == 0) tr("السلة فارغة") else tr("إجمالي السلة"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    totalMinor,
                    currency,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2
                )
            }
            PrimaryButton(
                text = tr("الدفع"),
                onClick = onCheckout,
                enabled = itemCount > 0,
                icon = Icons.Filled.Payments,
                compact = true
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
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(MzRadius.md))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(MzRadius.md),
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
                MzColors.Teal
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
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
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
        MoneyText(
            minor,
            currency,
            maxLines = 2,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 190.dp)
        )
    }
}

/**
 * Variant/addon picker (v1.9.0): one variant (when the product has
 * variants) plus any set of active addons, with prices and variant
 * stock shown. Confirming adds one configured line to the cart.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VariantAddonSheet(
    pending: com.moaz.cashier.ui.PendingCartSelection,
    currency: CurrencyInfo,
    onDismiss: () -> Unit,
    onConfirm: (ProductVariant?, List<ProductAddon>) -> Unit
) {
    var selectedVariantId by remember(
        pending.product.id, pending.preselectedVariantId
    ) {
        mutableStateOf(
            pending.preselectedVariantId
                ?: pending.variants.firstOrNull { it.stock > 0 }?.id
        )
    }
    var selectedAddonIds by remember(pending.product.id) {
        mutableStateOf<Set<Long>>(emptySet())
    }
    val selectedVariant = pending.variants.firstOrNull {
        it.id == selectedVariantId
    }
    val selectedAddons = pending.addons.filter { it.id in selectedAddonIds }
    val unitTotalMinor = (selectedVariant?.priceMinor
        ?: pending.product.priceMinor) +
        selectedAddons.sumOf { it.priceMinor }
    val canConfirm = pending.variants.isEmpty() ||
        (selectedVariant != null && selectedVariant.stock > 0)

    EditorSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialAvatar(pending.product.name, size = 40.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        pending.product.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        tr("اختر النوع والإضافات"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (pending.variants.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(tr("النوع"), style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pending.variants.forEach { variant ->
                        val selected = variant.id == selectedVariantId
                        val available = variant.stock > 0
                        AppCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (available) 1f else 0.72f),
                            contentPadding = PaddingValues(14.dp),
                            onClick = if (available) {
                                { selectedVariantId = variant.id }
                            } else {
                                null
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (selected) {
                                        Icons.Filled.CheckCircle
                                    } else {
                                        Icons.Filled.Add
                                    },
                                    contentDescription = if (selected) {
                                        tr("مختار")
                                    } else {
                                        null
                                    },
                                    tint = if (selected) {
                                        readableSemanticColor(MzColors.Success)
                                    } else {
                                        MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                    },
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        variant.name,
                                        style = MaterialTheme.typography
                                            .titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (available) {
                                            trf(
                                            "متوفر • %s",
                                            cashierGrouped(variant.stock)
                                        )
                                        } else {
                                            tr("نفد من المخزون")
                                        },
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = if (available) {
                                            MaterialTheme.colorScheme
                                                .onSurfaceVariant
                                        } else {
                                            readableSemanticColor(
                                                MzColors.Danger
                                            )
                                        }
                                    )
                                }
                                MoneyText(
                                    variant.priceMinor,
                                    currency,
                                    style = MaterialTheme.typography
                                        .titleMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .widthIn(max = 140.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (pending.addons.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    tr("إضافات اختيارية"),
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pending.addons.forEach { addon ->
                        val checked = addon.id in selectedAddonIds
                        AppCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(
                                horizontal = 8.dp, vertical = 6.dp
                            ),
                            onClick = {
                                selectedAddonIds = if (checked) {
                                    selectedAddonIds - addon.id
                                } else {
                                    selectedAddonIds + addon.id
                                }
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedAddonIds = if (isChecked) {
                                            selectedAddonIds + addon.id
                                        } else {
                                            selectedAddonIds - addon.id
                                        }
                                    }
                                )
                                Text(
                                    addon.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "\u2066" + trf(
                                        "+%s",
                                        MoneyMath.format(
                                            addon.priceMinor, currency
                                        )
                                    ) + "\u2069",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .widthIn(max = 130.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            AmountRow(tr("سعر الوحدة"), unitTotalMinor, currency)
            Spacer(modifier = Modifier.height(14.dp))
            PrimaryButton(
                text = tr("إضافة للسلة"),
                onClick = { onConfirm(selectedVariant, selectedAddons) },
                modifier = Modifier.fillMaxWidth(),
                enabled = canConfirm,
                icon = Icons.Filled.ShoppingCart
            )
            Spacer(modifier = Modifier.height(10.dp))
            SecondaryButton(
                text = tr("إلغاء"),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Zero-stock quantity entry: the manager types the real quantity on
 * hand; it is saved as the product stock and one unit is added to
 * the cart. Cancel/outside/back simply close it.
 */
@Composable
private fun OutOfStockQuantityDialog(
    product: Product,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var quantityText by remember(product.id) { mutableStateOf("") }
    val quantity = quantityText.trim()
        .map { ch ->
            when (ch) {
                in '٠'..'٩' -> '0' + (ch - '٠')
                in '۰'..'۹' -> '0' + (ch - '۰')
                else -> ch
            }
        }
        .joinToString("")
        .toIntOrNull() ?: 0
    val quantityInvalid = quantityText.isNotBlank() && quantity <= 0
    AlertDialog(
        shape = RoundedCornerShape(MzRadius.xl),
        onDismissRequest = onDismiss,
        title = {
            Text(
                trf("نفد من المخزون: %s", product.name),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .imePadding()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    tr(
                        "كمية هذا المنتج في المخزون صفر، لذلك لم يُضف للسلة. اكتب الكمية الموجودة فعلاً وسيُحفظ المخزون ويُضاف المنتج للسلة."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                AppTextField(
                    value = quantityText,
                    onValueChange = { input ->
                        quantityText = input.filter { ch ->
                            ch.isDigit() || ch in '٠'..'٩' ||
                                ch in '۰'..'۹'
                        }
                    },
                    label = tr("الكمية الموجودة في المخزون"),
                    placeholder = "10",
                    isError = quantityInvalid,
                    supportingText = if (quantityInvalid) {
                        tr(
                            "المخزون يجب أن يكون رقماً صحيحاً لا يقل عن صفر"
                        )
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (quantity > 0) onConfirm(quantity)
                        }
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(quantity) },
                enabled = quantity > 0,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(tr("حفظ وإضافة للسلة"))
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
    )
}

/**
 * Weight entry for sold-by-weight products (v1.9.0): grams or
 * kilograms input with the computed line price shown live.
 * [Product.priceMinor] is the price per kilogram.
 */
@Composable
private fun WeightEntryDialog(
    product: Product,
    currency: CurrencyInfo,
    priceForGrams: (Int) -> Long,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var inKilograms by remember(product.id) { mutableStateOf(true) }
    var weightText by remember(product.id) { mutableStateOf("") }
    val parsed = weightText.trim()
        .map { ch ->
            if (ch in '٠'..'٩') '0' + (ch - '٠') else ch
        }
        .joinToString("")
        .replace("٫", ".")
        // In grams mode a comma is a thousands separator
        // (1,250 g), in kilograms a decimal separator (1,250 kg).
        .replace(",", if (inKilograms) "." else "")
        .toDoubleOrNull()
    val weightGrams = when {
        parsed == null || parsed <= 0.0 -> 0
        inKilograms -> kotlin.math.round(parsed * 1000.0)
            .coerceAtMost(10_000_000.0).toInt()
        else -> kotlin.math.round(parsed)
            .coerceAtMost(10_000_000.0).toInt()
    }
    val weightTooLarge = parsed != null &&
        (if (inKilograms) parsed * 1000.0 else parsed) > 10_000_000.0
    val weightInvalid = weightText.isNotBlank() &&
        (weightGrams <= 0 || weightTooLarge)
    val linePriceMinor = priceForGrams(weightGrams)

    AlertDialog(
        shape = RoundedCornerShape(MzRadius.xl),
        onDismissRequest = onDismiss,
        title = {
            Text(
                trf("وزن %s", product.name),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(modifier = Modifier.imePadding().verticalScroll(rememberScrollState())) {
                Text(
                    trf(
                        "السعر: %s / كجم",
                        MoneyMath.format(product.priceMinor, currency)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        selected = inKilograms,
                        onClick = {
                            if (!inKilograms) {
                                // Convert the typed value, do not
                                // reinterpret 1250 g as 1250 kg.
                                if (weightGrams > 0) {
                                    weightText = InvoiceFormatter
                                        .formatWeightKg(weightGrams)
                                }
                                inKilograms = true
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = { Text(tr("كيلوغرام")) }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        selected = !inKilograms,
                        onClick = {
                            if (inKilograms) {
                                if (weightGrams > 0) {
                                    weightText = weightGrams.toString()
                                }
                                inKilograms = false
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = { Text(tr("غرام")) }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                AppTextField(
                    value = weightText,
                    onValueChange = { weightText = sanitizeMoneyInput(it) },
                    label = if (inKilograms) {
                        tr("الوزن بالكيلوغرام")
                    } else {
                        tr("الوزن بالغرام")
                    },
                    placeholder = if (inKilograms) "1.250" else "1250",
                    isError = weightInvalid,
                    supportingText = if (weightInvalid) {
                        tr("أدخل وزناً صحيحاً أكبر من صفر")
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (weightGrams > 0) onConfirm(weightGrams)
                        }
                    )
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (weightGrams > 0) {
                    AmountRow(
                        label = trf(
                            "السعر لـ%s كجم",
                            InvoiceFormatter.formatWeightKg(weightGrams)
                        ),
                        minor = linePriceMinor,
                        currency = currency
                    )
                } else {
                    Text(
                        tr("أدخل الوزن لحساب السعر"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(weightGrams) },
                enabled = weightGrams > 0,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(tr("إضافة للسلة"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("إلغاء"))
            }
        }
    )
}

/**
 * Normalizes text for POS search: trims, lowercases, unifies Arabic
 * letter variants (أ/إ/آ→ا, ة→ه, ى→ي, ؤ→و, ئ→ي), strips diacritics and
 * tatweel, and converts Arabic-Indic digits to Latin so a barcode typed
 * with Arabic digits still matches.
 */
private fun normalizeSearchText(text: String): String {
    val builder = StringBuilder()
    for (ch in text.trim().lowercase()) {
        when {
            ch in '٠'..'٩' -> builder.append('0' + (ch - '٠'))
            ch in '۰'..'۹' -> builder.append('0' + (ch - '۰'))
            ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ' ->
                builder.append('ا')
            ch == 'ة' -> builder.append('ه')
            ch == 'ى' || ch == 'ئ' -> builder.append('ي')
            ch == 'ؤ' -> builder.append('و')
            ch == 'ـ' -> Unit
            ch in '\u064B'..'\u0652' || ch == '\u0670' -> Unit
            else -> builder.append(ch)
        }
    }
    return builder.toString()
}

/**
 * Keeps money fields numeric while typing/pasting: digits (Latin or
 * Arabic-Indic), one decimal separator and thousands commas only.
 * A leading minus or stray letters can no longer reach the parser.
 */
private fun sanitizeMoneyInput(text: String): String {
    val builder = StringBuilder()
    var separatorSeen = false
    for (ch in text) {
        when {
            ch.isDigit() || ch in '٠'..'٩' -> builder.append(ch)
            ch == ',' || ch == '٬' -> builder.append(ch)
            (ch == '.' || ch == '٫') && !separatorSeen -> {
                separatorSeen = true
                builder.append(ch)
            }
        }
    }
    return builder.toString()
}
