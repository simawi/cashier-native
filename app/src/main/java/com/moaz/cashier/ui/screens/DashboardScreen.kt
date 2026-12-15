package com.moaz.cashier.ui.screens

import androidx.compose.material3.Icon
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moaz.cashier.data.Expiry
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.data.Sale
import com.moaz.cashier.ui.AdaptiveMaxWidth
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.rememberIsCompact
import com.moaz.cashier.ui.rememberIsExpanded
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.CalculatorDialog
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.InitialAvatar
import com.moaz.cashier.ui.components.LoadingSkeleton
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.SalesBarChart
import com.moaz.cashier.ui.components.SectionHeader
import com.moaz.cashier.ui.components.StatCard
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.theme.MoneyLargeStyle
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.DashboardLayout
import com.moaz.cashier.ui.theme.LocalTopBarColor
import com.moaz.cashier.ui.theme.MzMotion
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.ui.theme.MzSpacing
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** One low-stock row: a product pool or a single variant pool. */
private data class LowStockAlert(
    val key: String,
    val name: String,
    val stock: Int,
    val threshold: Int = 5
)

enum class DashboardAction {
    NEW_SALE,
    ADD_PRODUCT,
    ADD_CUSTOMER,
    ADD_EXPENSE,
    OPEN_PRODUCTS,
    OPEN_CUSTOMERS,
    OPEN_EXPENSES,
    OPEN_REPORTS,
    OPEN_SALES_HISTORY,
    OPEN_SHIFT,
    OPEN_STOCKTAKE,
    OPEN_EXPIRY
}

/**
 * Commercial home dashboard. Managers see today's trading position and
 * alerts; employees get a focused work home without manager-only figures.
 * All values come from existing flows/report data—no business logic here.
 */
@Composable
fun DashboardScreen(
    viewModel: CashierViewModel,
    onAction: (DashboardAction) -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val shopName by viewModel.shopName.collectAsState()
    val shopLogoPath by viewModel.shopLogoPath.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val sales by viewModel.sales.collectAsState()
    val expenses by viewModel.expenses.collectAsState()
    val products by viewModel.products.collectAsState()
    val customers by viewModel.customers.collectAsState()
    val variants by viewModel.variants.collectAsState()
    val report by viewModel.report.collectAsState()
    val reportPeriod by viewModel.reportPeriod.collectAsState()
    val appearance by viewModel.appearance.collectAsState()
    var showCalculator by remember { mutableStateOf(false) }

    val user = currentUser
    if (user == null) {
        // Never a blank screen while the account resolves.
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(MzSpacing.md))
                Text(
                    tr("جارٍ تحميل لوحة التحكم…"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }
    val isManager = user.isManager

    var debtReminders by remember {
        mutableStateOf<List<CashierViewModel.DebtReminder>>(emptyList())
    }
    LaunchedEffect(user.uid, isManager) {
        if (isManager) {
            viewModel.loadReport(CashierViewModel.ReportPeriod.TODAY)
            // v1.15.2: daily automatic backup + debt reminders.
            viewModel.maybeAutoBackup()
            debtReminders = viewModel.debtReminders()
        }
    }

    val todayStart = startOfToday()
    val validSales = remember(sales) { sales.filter { !it.voided } }
    val todaySales = remember(validSales, todayStart) {
        validSales.filter { it.createdAt >= todayStart }
    }
    val employeeTodaySales = remember(todaySales, user.name) {
        todaySales.filter { it.soldByName == user.name }
    }
    val heroSales = if (isManager) todaySales else employeeTodaySales
    val recentCount =
        if (appearance.dashboardLayout == DashboardLayout.COMPACT) 3 else 5
    val recentSales = if (isManager) {
        validSales.take(recentCount)
    } else {
        validSales.filter { it.soldByName == user.name }.take(recentCount)
    }
    val todaySalesMinor = heroSales.sumOf { it.totalMinor }
    val todayExpensesMinor = expenses
        .filter { it.createdAt >= todayStart }
        .sumOf { it.amountMinor }
    val todayReport = report?.takeIf {
        reportPeriod == CashierViewModel.ReportPeriod.TODAY
    }
    // Low-stock alerts include variant pools: variant stock is
    // separate from product stock (a variant sale decrements only
    // the variant), and variants have no threshold of their own, so
    // the parent product's threshold applies. A product pool at 0
    // with variants is the unused pool, not an alert; a positive
    // product pool is sellable stock and still alerts when low.
    val lowStockAlerts = remember(products, variants) {
        val variantsByProduct = variants.groupBy { it.productId }
        val alerts = mutableListOf<LowStockAlert>()
        products.forEach { product ->
            val ownVariants = variantsByProduct[product.id].orEmpty()
            if (product.stock <= product.lowStockThreshold &&
                (ownVariants.isEmpty() || product.stock > 0)
            ) {
                alerts += LowStockAlert(
                    key = "p-${product.id}",
                    name = product.name,
                    stock = product.stock,
                    threshold = product.lowStockThreshold
                )
            }
            ownVariants.forEach { variant ->
                if (variant.stock <= product.lowStockThreshold) {
                    alerts += LowStockAlert(
                        key = "v-${variant.id}",
                        name = product.name + " — " + variant.name,
                        stock = variant.stock,
                        threshold = product.lowStockThreshold
                    )
                }
            }
        }
        alerts.sortedWith(
            compareBy<LowStockAlert> { it.stock }.thenBy { it.name }
        )
    }
    // Expiry alerts: expired or expiring within 30 days, counting
    // variant stock as on-hand stock (expiry itself is product
    // level). A product with no stock in any pool needs no alert.
    // Contract: OPEN_EXPIRY must land on a list showing at least
    // these products (expired + expiring soon, i.e.
    // Expiry.needsAlert) — see the alert card below.
    val expiryNow = System.currentTimeMillis()
    val expiryAlerts = remember(products, variants, expiryNow) {
        val variantStockByProduct = variants
            .groupBy { it.productId }
            .mapValues { (_, own) ->
                own.sumOf { it.stock.coerceAtLeast(0) }
            }
        products.filter { product ->
            Expiry.needsAlert(product.expiryDate, expiryNow) &&
                product.stock.coerceAtLeast(0) +
                (variantStockByProduct[product.id] ?: 0) > 0
        }.sortedBy { it.expiryDate }
    }
    val expiredCount = expiryAlerts.count {
        Expiry.isExpired(it.expiryDate, expiryNow)
    }
    val dateText = SimpleDateFormat(
        if (com.moaz.cashier.ui.AppLanguage.isArabic) {
            "EEEE، d MMMM yyyy"
        } else {
            "EEEE, d MMMM yyyy"
        },
        arabicLatinLocale()
    ).format(Date())
    val greeting = run {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour < 12) tr("صباح الخير") else tr("مساء الخير")
    }

    // Adaptive layout (v1.7.0): Compact keeps the current layout; Medium
    // widens the action/KPI grids; Expanded also puts the 7-day chart and
    // recent sales side by side. Content is centered at a max width.
    val isCompactWidth = rememberIsCompact()
    val isExpandedWidth = rememberIsExpanded()
    val actionColumns = if (isCompactWidth) 2 else 3
    val kpiColumns = if (isCompactWidth) 2 else 4
    val chartBesideRecent = isManager && isExpandedWidth &&
        appearance.dashboardLayout == DashboardLayout.KPI_FIRST
    val context = androidx.compose.ui.platform.LocalContext.current


    // v1.12.3: home sections as composable blocks so the chosen
    // layout truly reorders them (previously «مؤشرات أولاً» still put
    // quick actions before the indicators, so the buttons looked
    // broken). Manager and employee both get the same ordering.
    val quickActionsSection: @Composable () -> Unit = {
            SectionHeader(
                title = tr("إجراءات سريعة"),
                subtitle = tr("ابدأ أهم عملية في ثوانٍ")
            )
            Spacer(modifier = Modifier.height(MzSpacing.sm))
            // Same actions/callbacks as before; only the column count
            // changes with width (2 Compact, 3 Medium/Expanded).
            val roleActions: List<@Composable (Modifier) -> Unit> =
                if (isManager) {
                    listOf(
                        { modifier ->
                            QuickActionCard(
                                title = tr("بيع جديد"),
                                subtitle = tr("فتح الكاشير"),
                                icon = Icons.Filled.ShoppingCart,
                                color = MzColors.Accent,
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.NEW_SALE) }
                            )
                        },
                        { modifier ->
                            QuickActionCard(
                                title = tr("منتج جديد"),
                                subtitle = tr("إضافة للمخزون"),
                                icon = Icons.Filled.Add,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.ADD_PRODUCT) }
                            )
                        },
                        { modifier ->
                            QuickActionCard(
                                title = tr("عميل جديد"),
                                subtitle = tr("تسجيل عميل"),
                                icon = Icons.Filled.PersonAdd,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.ADD_CUSTOMER) }
                            )
                        },
                        { modifier ->
                            QuickActionCard(
                                title = tr("مصروف جديد"),
                                subtitle = tr("تسجيل مصروف"),
                                icon = Icons.Filled.ReceiptLong,
                                color = MzColors.IconPurple,
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.ADD_EXPENSE) }
                            )
                        }
                    )
                } else {
                    listOf(
                        { modifier ->
                            QuickActionCard(
                                title = tr("بيع جديد"),
                                subtitle = tr("فتح الكاشير"),
                                icon = Icons.Filled.ShoppingCart,
                                color = MzColors.Accent,
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.NEW_SALE) }
                            )
                        },
                        { modifier ->
                            QuickActionCard(
                                title = tr("عميل جديد"),
                                subtitle = tr("تسجيل عميل"),
                                icon = Icons.Filled.PersonAdd,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.ADD_CUSTOMER) }
                            )
                        },
                        { modifier ->
                            QuickActionCard(
                                title = tr("المنتجات"),
                                subtitle = trf("%s منتج", cashierGrouped(products.size)),
                                icon = Icons.Filled.Inventory,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.OPEN_PRODUCTS) }
                            )
                        },
                        { modifier ->
                            QuickActionCard(
                                title = tr("العملاء"),
                                subtitle = trf("%s عميل", cashierGrouped(customers.size)),
                                icon = Icons.Filled.People,
                                color = MzColors.Accent,
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.OPEN_CUSTOMERS) }
                            )
                        }
                    )
                }
            val allActions = roleActions + listOf<@Composable (Modifier) -> Unit>(
                { modifier ->
                    QuickActionCard(
                        title = tr("الفواتير والمرتجعات"),
                        subtitle = tr("سجل البيع والإرجاع"),
                        icon = Icons.Filled.AssignmentReturn,
                        color = MzColors.Accent,
                        modifier = modifier,
                        onClick = { onAction(DashboardAction.OPEN_SALES_HISTORY) }
                    )
                },
                { modifier ->
                    QuickActionCard(
                        title = tr("الحاسبة"),
                        subtitle = tr("حساب سريع"),
                        icon = Icons.Filled.Calculate,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = modifier,
                        onClick = { showCalculator = true }
                    )
                },
                { modifier ->
                    QuickActionCard(
                        title = tr("جرد المخزون"),
                        subtitle = tr("عدّ الكميات والفروقات"),
                        icon = Icons.Filled.FactCheck,
                        color = MzColors.Warning,
                        modifier = modifier,
                        onClick = {
                            onAction(DashboardAction.OPEN_STOCKTAKE)
                        }
                    )
                },
                { modifier ->
                    QuickActionCard(
                        title = tr("الوردية والصندوق"),
                        subtitle = tr("فتح وإغلاق وتقرير Z"),
                        icon = Icons.Filled.PointOfSale,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = modifier,
                        onClick = { onAction(DashboardAction.OPEN_SHIFT) }
                    )
                }
            )
            Column {
                allActions.chunked(actionColumns)
                    .forEachIndexed { rowIndex, rowActions ->
                    if (rowIndex > 0) {
                        // Compact keeps the original 18.dp gap before the
                        // invoices/shift row (previously a separate item).
                        Spacer(
                            modifier = Modifier.height(
                                if (isCompactWidth && rowIndex == 2) MzSpacing.lg else MzSpacing.sm
                            )
                        )
                    }
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(MzSpacing.sm)
                    ) {
                        rowActions.forEach { action ->
                            action(Modifier.weight(1f).fillMaxHeight())
                        }
                        repeat(actionColumns - rowActions.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            }
    val summarySection: @Composable () -> Unit = {
        if (isManager) {
                SectionHeader(
                    title = tr("نظرة اليوم"),
                    subtitle = tr("أهم مؤشرات المحل الآن"),
                    actionLabel = tr("التقارير"),
                    onAction = { onAction(DashboardAction.OPEN_REPORTS) }
                )
                Spacer(modifier = Modifier.height(MzSpacing.sm))
                if (todayReport == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(MzSpacing.sm)) {
                        (0 until 4).chunked(kpiColumns).forEach { rowIndexes ->
                            Row(
                                modifier = Modifier.height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(MzSpacing.sm)
                            ) {
                                rowIndexes.forEach {
                                    LoadingSkeleton(
                                        modifier = Modifier.weight(1f),
                                        height = 132.dp
                                    )
                                }
                                repeat(kpiColumns - rowIndexes.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    // Same four KPI cards/callbacks; 2 across on Compact,
                    // 4 across on Medium/Expanded.
                    val kpiCards: List<@Composable (Modifier) -> Unit> = listOf(
                        { modifier ->
                            StatCard(
                                label = tr("ربح اليوم"),
                                minor = todayReport.profitMinor,
                                currency = baseCurrency,
                                icon = Icons.Filled.TrendingUp,
                                color = MzColors.IconTeal,
                                subtitle = tr("بعد تكلفة المنتجات"),
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.OPEN_REPORTS) }
                            )
                        },
                        { modifier ->
                            StatCard(
                                label = tr("مصروفات اليوم"),
                                minor = todayExpensesMinor,
                                currency = baseCurrency,
                                icon = Icons.Filled.ReceiptLong,
                                color = MzColors.IconPurple,
                                subtitle = tr("كل مصروفات اليوم"),
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.OPEN_EXPENSES) }
                            )
                        },
                        { modifier ->
                            StatCard(
                                label = tr("ديون العملاء"),
                                minor = todayReport.outstandingDebtMinor,
                                currency = baseCurrency,
                                icon = Icons.Filled.People,
                                color = MzColors.IconBlue,
                                subtitle = tr("مبالغ مستحقة للمحل"),
                                valueColor = if (todayReport.outstandingDebtMinor > 0) {
                                    MzColors.Danger
                                } else {
                                    Color.Unspecified
                                },
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.OPEN_CUSTOMERS) }
                            )
                        },
                        { modifier ->
                            // Real net profit for today: profitMinor is
                            // already sales minus COGS minus returned
                            // profit, so only expenses remain to
                            // deduct. (Previously sales - expenses,
                            // ignoring COGS and returns.) Expenses use
                            // the same report window as the profit.
                            StatCard(
                                label = tr("صافي ربح اليوم"),
                                minor = todayReport.profitMinor -
                                    todayReport.expensesTotalMinor,
                                currency = baseCurrency,
                                icon = Icons.Filled.BarChart,
                                color = MzColors.IconOrange,
                                subtitle = tr("الربح بعد التكلفة والمرتجعات ناقص المصروفات"),
                                modifier = modifier,
                                onClick = { onAction(DashboardAction.OPEN_REPORTS) }
                            )
                        }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(MzSpacing.sm)) {
                        kpiCards.chunked(kpiColumns).forEach { rowCards ->
                            Row(
                                modifier = Modifier.height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(MzSpacing.sm)
                            ) {
                                rowCards.forEach { card ->
                                    card(Modifier.weight(1f).fillMaxHeight())
                                }
                                repeat(kpiColumns - rowCards.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                    } else {
                SectionHeader(
                    title = tr("ملخص عملك"),
                    subtitle = tr("ما تحتاجه لإكمال يومك بسرعة")
                )
                Spacer(modifier = Modifier.height(MzSpacing.sm))
                Row(
                    modifier = Modifier.height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(MzSpacing.sm)
                ) {
                    SummaryCountCard(
                        label = tr("عملياتك اليوم"),
                        value = cashierGrouped(employeeTodaySales.size),
                        subtitle = tr("عملية بيع"),
                        icon = Icons.Filled.ShoppingCart,
                        color = MzColors.Accent,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    SummaryCountCard(
                        label = tr("قرب النفاد"),
                        value = cashierGrouped(lowStockAlerts.size),
                        subtitle = tr("منتج يحتاج انتباه"),
                        icon = Icons.Filled.WarningAmber,
                        color = MzColors.Warning,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onAction(DashboardAction.OPEN_PRODUCTS) }
                    )
                }
                    }
    }
    val chartSection: @Composable () -> Unit = {
        if (isManager &&
            appearance.dashboardLayout != DashboardLayout.COMPACT
        ) {
                if (chartBesideRecent) {
                    // Expanded (manager): chart and recent sales side by
                    // side; the recent-sales section below is then skipped.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MzSpacing.md),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1.2f)) {
                            SevenDayChartCard(
                                dailyTotals = todayReport?.dailyTotals
                                    ?.takeLast(7),
                                currency = baseCurrency,
                                onOpenReports = {
                                    onAction(DashboardAction.OPEN_REPORTS)
                                }
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            RecentSalesColumn(
                                recentSales = recentSales,
                                currency = baseCurrency,
                                isManager = isManager,
                                onOpenReports = {
                                    onAction(DashboardAction.OPEN_REPORTS)
                                },
                                onPrint = { sale ->
                                    viewModel.printInvoiceSmart(context, sale.id)
                                }
                            )
                        }
                    }
                } else {
                    SevenDayChartCard(
                        dailyTotals = todayReport?.dailyTotals?.takeLast(7),
                        currency = baseCurrency,
                        onOpenReports = {
                            onAction(DashboardAction.OPEN_REPORTS)
                        }
                    )
                }
                    }
    }

    AdaptiveMaxWidth(maxWidth = 1200.dp) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = MzSpacing.screen, end = MzSpacing.screen, top = MzSpacing.md, bottom = MzSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(
            if (appearance.dashboardLayout == DashboardLayout.COMPACT) {
                MzSpacing.md
            } else {
                MzSpacing.lg
            }
        )
    ) {
        item {
            DashboardHero(
                greeting = greeting,
                userName = user.name,
                shopName = shopName,
                dateText = dateText,
                salesLabel = if (isManager) tr("مبيعات اليوم") else tr("مبيعاتك اليوم"),
                salesMinor = todaySalesMinor,
                salesCount = heroSales.size,
                currency = baseCurrency,
                shopLogoPath = shopLogoPath
            )
        }

        if (appearance.dashboardLayout == DashboardLayout.SALES_FIRST) {
            recentSalesItems(
                recentSales, baseCurrency, isManager,
                onOpenReports = { onAction(DashboardAction.OPEN_REPORTS) },
                onPrint = { sale ->
                    viewModel.printInvoiceSmart(context, sale.id)
                }
            )
        }

        // v1.12.3 ordering: indicators first really puts the
        // indicators/summary first; sales first puts recent sales
        // under the hero (above); compact is actions + summary +
        // alerts + 3 recent sales, no chart, tighter spacing.
        when (appearance.dashboardLayout) {
            DashboardLayout.KPI_FIRST -> {
                item { summarySection() }
                item { quickActionsSection() }
                if (isManager) item { chartSection() }
            }
            DashboardLayout.SALES_FIRST -> {
                item { quickActionsSection() }
                item { summarySection() }
                if (isManager) item { chartSection() }
            }
            DashboardLayout.COMPACT -> {
                item { quickActionsSection() }
                item { summarySection() }
            }
        }


        if (lowStockAlerts.isNotEmpty()) {
            item {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    onClick = { onAction(DashboardAction.OPEN_PRODUCTS) }
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(
                                icon = Icons.Filled.WarningAmber,
                                color = MzColors.Warning,
                                size = 44.dp
                            )
                            Spacer(modifier = Modifier.size(MzSpacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    tr("تنبيه مخزون"),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    trf("%s منتجات وصلت حد التنبيه أو أقل", cashierGrouped(lowStockAlerts.size)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = tr("مراجعة"),
                                color = MzColors.Warning
                            )
                        }
                        Spacer(modifier = Modifier.height(MzSpacing.md))
                        lowStockAlerts.take(3).forEach { alert ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InitialAvatar(alert.name, size = 38.dp)
                                Spacer(modifier = Modifier.size(MzSpacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        alert.name,
                                        style = MaterialTheme.typography
                                            .titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    // Reorder suggestion (competitor
                                    // reorder-point idea, adapted):
                                    // bring stock back to twice the
                                    // alert threshold.
                                    Text(
                                        trf(
                                            "كمية مقترحة للطلب: %s",
                                            cashierGrouped(
                                                (alert.threshold * 2 -
                                                    alert.stock)
                                                    .coerceAtLeast(
                                                        alert.threshold
                                                    )
                                            )
                                        ),
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    modifier = Modifier
                                        .widthIn(max = 150.dp),
                                    text = if (alert.stock <= 0) {
                                        tr("نفد")
                                    } else {
                                        trf(
                                            "المتبقي %s",
                                            cashierGrouped(alert.stock)
                                        )
                                    },
                                    color = if (alert.stock <= 0) {
                                        MzColors.Danger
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

        // Debt reminder (v1.15.2, manager only): who owes the
        // shop and how old the oldest unpaid credit sale is; tap
        // opens Customers where the WhatsApp reminder lives.
        if (isManager && debtReminders.isNotEmpty()) {
            item {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme
                        .errorContainer.copy(alpha = 0.55f),
                    onClick = { onAction(DashboardAction.OPEN_CUSTOMERS) }
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(
                                icon = Icons.Filled.People,
                                color = MzColors.Danger,
                                size = 44.dp
                            )
                            Spacer(modifier = Modifier.size(MzSpacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    tr("تذكير ديون العملاء"),
                                    style = MaterialTheme.typography
                                        .titleMedium
                                )
                                Text(
                                    trf(
                                        "%s عميل عليهم ديون — اضغط للمتابعة والتذكير",
                                        cashierGrouped(debtReminders.size)
                                    ),
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = tr("مراجعة"),
                                color = MzColors.Danger
                            )
                        }
                        Spacer(modifier = Modifier.height(MzSpacing.md))
                        debtReminders.take(3).forEach { reminder ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InitialAvatar(
                                    reminder.customerName, size = 38.dp
                                )
                                Spacer(modifier = Modifier.size(MzSpacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        reminder.customerName,
                                        style = MaterialTheme.typography
                                            .titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (reminder.oldestDebtDays > 0) {
                                            trf(
                                                "أقدم دين منذ %s يوم",
                                                cashierGrouped(
                                                    reminder.oldestDebtDays
                                                )
                                            )
                                        } else {
                                            tr("دين جديد اليوم")
                                        },
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                    )
                                }
                                MoneyText(
                                    minor = reminder.debtMinor,
                                    currency = baseCurrency,
                                    color = MzColors.Danger
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick daily report (v1.15.2, manager only): one tap
        // shares today's position as plain text (competitor
        // end-of-day summary idea, adapted to WhatsApp sharing).
        if (isManager) {
            item {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val reportText = buildString {
                            appendLine(
                                tr("تقرير اليوم السريع") + " — " + shopName
                            )
                            appendLine(dateText)
                            appendLine(
                                tr("مبيعات اليوم") + ": " +
                                    MoneyMath.format(
                                        todaySalesMinor, baseCurrency
                                    ) + " (" +
                                    cashierGrouped(todaySales.size) +
                                    " " + tr("عملية بيع") + ")"
                            )
                            appendLine(
                                tr("مصروفات اليوم") + ": " +
                                    MoneyMath.format(
                                        todayExpensesMinor, baseCurrency
                                    )
                            )
                            todayReport?.let { r ->
                                appendLine(
                                    tr("صافي ربح اليوم") + ": " +
                                        MoneyMath.format(
                                            r.profitMinor -
                                                r.expensesTotalMinor,
                                            baseCurrency
                                        )
                                )
                                appendLine(
                                    tr("ديون العملاء") + ": " +
                                        MoneyMath.format(
                                            r.outstandingDebtMinor,
                                            baseCurrency
                                        )
                                )
                            }
                            appendLine(
                                tr("قرب النفاد") + ": " +
                                    cashierGrouped(lowStockAlerts.size) +
                                    " " + tr("منتج يحتاج انتباه")
                            )
                        }
                        val sendIntent =
                            android.content.Intent(
                                android.content.Intent.ACTION_SEND
                            ).apply {
                                type = "text/plain"
                                putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    reportText
                                )
                            }
                        runCatching {
                            context.startActivity(
                                android.content.Intent.createChooser(
                                    sendIntent,
                                    tr("تقرير اليوم السريع")
                                )
                            )
                        }.onFailure {
                            viewModel.showMessage(
                                tr("تعذّرت مشاركة التقرير — حاول مجدداً")
                            )
                        }
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            icon = Icons.Filled.Share,
                            color = MzColors.IconTeal,
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.size(MzSpacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("تقرير اليوم السريع"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                tr("مبيعات وربح وديون وتنبيهات اليوم في رسالة واحدة"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = tr("مشاركة"),
                            color = MzColors.IconTeal
                        )
                    }
                }
            }
        }

        // Expiry alert (computed above): expired or expiring within
        // 30 days, variant stock included. Destination contract:
        // OPEN_EXPIRY must show expired + expiring-soon together
        // (Expiry.needsAlert); an EXPIRING_SOON-only destination
        // filter shows an empty list when everything alerted here
        // is already expired.
        if (expiryAlerts.isNotEmpty()) {
            item {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme
                        .errorContainer.copy(alpha = 0.55f),
                    onClick = { onAction(DashboardAction.OPEN_EXPIRY) }
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(
                                icon = Icons.Filled.EventBusy,
                                color = if (expiredCount > 0) {
                                    MzColors.Danger
                                } else {
                                    MzColors.Warning
                                },
                                size = 44.dp
                            )
                            Spacer(modifier = Modifier.size(MzSpacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    tr("تنبيه صلاحية"),
                                    style = MaterialTheme.typography
                                        .titleMedium
                                )
                                Text(
                                    trf(
                                        "%s منتج منتهي الصلاحية أو ينتهي خلال 30 يوماً",
                                        cashierGrouped(expiryAlerts.size)
                                    ),
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = tr("مراجعة"),
                                color = MzColors.Warning
                            )
                        }
                        Spacer(modifier = Modifier.height(MzSpacing.md))
                        expiryAlerts.take(3).forEach { product ->
                            val expiry = product.expiryDate ?: 0L
                            val days = Expiry.daysUntil(
                                expiry, expiryNow
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InitialAvatar(product.name, size = 38.dp)
                                Spacer(modifier = Modifier.size(MzSpacing.sm))
                                Text(
                                    product.name,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography
                                        .titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                StatusPill(
                                    modifier = Modifier
                                        .widthIn(max = 160.dp),
                                    text = when {
                                        days < 0L -> trf(
                                            "منتهية منذ %s يوم",
                                            cashierGrouped(-days)
                                        )
                                        days == 0L -> tr("تنتهي اليوم")
                                        else -> trf(
                                            "تنتهي خلال %s يوم",
                                            cashierGrouped(days)
                                        )
                                    },
                                    color = if (days < 0L) {
                                        MzColors.Danger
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

        if (!chartBesideRecent &&
            appearance.dashboardLayout != DashboardLayout.SALES_FIRST
        ) {
            item {
                RecentSalesHeader(
                    recentEmpty = recentSales.isEmpty(),
                    isManager = isManager,
                    onOpenReports = { onAction(DashboardAction.OPEN_REPORTS) }
                )
            }
            if (recentSales.isEmpty()) {
                item {
                    EmptyRecentSalesCard()
                }
            } else {
                items(recentSales, key = { it.id }) { sale ->
                    RecentSaleCard(
                        sale = sale,
                        currency = baseCurrency,
                        onPrint = { viewModel.printInvoiceSmart(context, sale.id) }
                    )
                }
            }
        }
    }
    }

    if (showCalculator) {
        CalculatorDialog(
            onDismiss = { showCalculator = false },
            onMessage = { viewModel.showMessage(it) }
        )
    }
}

@Composable
private fun DashboardHero(
    greeting: String,
    userName: String,
    shopName: String,
    dateText: String,
    salesLabel: String,
    salesMinor: Long,
    salesCount: Int,
    currency: com.moaz.cashier.money.CurrencyInfo,
    shopLogoPath: String? = null
) {
    // Animated counter: counts up to today's total on entry and
    // tweens smoothly when a new sale lands. Float precision is
    // guarded below so the settled value is the exact minor amount.
    val animatedSales by animateFloatAsState(
        targetValue = salesMinor.toFloat(),
        animationSpec = tween(
            durationMillis = MzMotion.slow * 2,
            easing = FastOutSlowInEasing
        ),
        label = "heroSalesCounter"
    )
    val displayedSalesMinor =
        if (animatedSales == salesMinor.toFloat()) {
            salesMinor
        } else {
            animatedSales.toLong()
        }
    // Hero follows the chosen style preset (v1.12.0).
    val heroBrush = Brush.linearGradient(
        colors = listOf(
            LocalTopBarColor.current,
            MaterialTheme.colorScheme.primary
        )
    )
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzRadius.xl))
            .background(heroBrush)
    ) {
        // On narrow phones the CASHIER pill would squeeze the
        // greeting/shop/date column; the hero keeps its identity
        // from the gradient and logo there.
        val narrowHero = maxWidth < 400.dp
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 42.dp, y = (-54).dp)
                .size(168.dp)
                .clip(CircleShape)
                .background(MzColors.Cyan.copy(alpha = 0.20f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-38).dp, y = 58.dp)
                .size(132.dp)
                .clip(CircleShape)
                .background(MzColors.CardSurface.copy(alpha = 0.10f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 56.dp, y = 72.dp)
                .size(190.dp)
                .clip(CircleShape)
                .border(
                    width = 1.5.dp,
                    color = MzColors.CardSurface.copy(alpha = 0.16f),
                    shape = CircleShape
                )
        )
        Column(modifier = Modifier.padding(MzSpacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (com.moaz.cashier.ui.components
                        .rememberHasShopLogo(shopLogoPath)
                ) {
                    Surface(
                        shape = RoundedCornerShape(MzRadius.lg),
                        color = MzColors.CardSurface,
                        modifier = Modifier.size(56.dp)
                    ) {
                        com.moaz.cashier.ui.components.ShopLogoImage(
                            logoPath = shopLogoPath,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(MzSpacing.md))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trf("%s، %s", greeting, userName),
                        style = MaterialTheme.typography.titleLarge,
                        color = MzColors.CardSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${com.moaz.cashier.ui.displayShopName(shopName)}  •  $dateText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MzColors.CardSurface.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!narrowHero) {
                    StatusPill(
                        text = "CASHIER",
                        color = MzColors.CardSurface,
                        onDarkBackground = true
                    )
                }
            }
            Spacer(modifier = Modifier.height(MzSpacing.xl))
            Text(
                salesLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MzColors.CardSurface.copy(alpha = 0.88f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            MoneyText(
                minor = displayedSalesMinor,
                currency = currency,
                style = MoneyLargeStyle.copy(fontSize = 34.sp),
                color = MzColors.CardSurface,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusPill(
                text = trf("%s عملية بيع اليوم", cashierGrouped(salesCount)),
                color = MzColors.CardSurface,
                icon = Icons.Filled.ShoppingCart,
                onDarkBackground = true
            )
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    AppCard(
        modifier = modifier,
        contentPadding = PaddingValues(MzSpacing.md),
        onClick = onClick
    ) {
        Column {
            IconBadge(icon = icon, color = color, size = 40.dp, iconSize = 20.dp)
            Spacer(modifier = Modifier.height(MzSpacing.md))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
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
private fun SummaryCountCard(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    AppCard(
        modifier = modifier,
        contentPadding = PaddingValues(MzSpacing.md),
        onClick = onClick
    ) {
        Column {
            IconBadge(icon = icon, color = color, size = 40.dp, iconSize = 21.dp)
            Spacer(modifier = Modifier.height(MzSpacing.md))
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFeatureSettings = "tnum"
                ),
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
private fun RecentSaleCard(
    sale: Sale,
    currency: com.moaz.cashier.money.CurrencyInfo,
    onPrint: () -> Unit = {}
) {
    val (label, icon, color) = when (sale.paymentMethod) {
        "transfer" -> Triple(tr("تحويل"), Icons.Filled.SwapHoriz, MzColors.Accent)
        "credit" -> Triple(tr("دين"), Icons.Filled.CreditCard, MzColors.Warning)
        "split" -> Triple(
            tr("دفع مقسّم"),
            Icons.Filled.AccountBalanceWallet,
            MaterialTheme.colorScheme.primary
        )
        else -> Triple(tr("نقداً"), Icons.Filled.Payments, MzColors.Success)
    }
    val time = remember(sale.createdAt, com.moaz.cashier.ui.AppLanguage.current) {
        SimpleDateFormat(
            "d/M  •  hh:mm a",
            arabicLatinLocale()
        ).format(Date(sale.createdAt))
    }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = MzSpacing.md, vertical = MzSpacing.sm)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon = icon, color = color, size = 44.dp)
            Spacer(modifier = Modifier.size(MzSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    trf("عملية بيع #%s", sale.id),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        append(time)
                        if (sale.soldByName.isNotBlank()) {
                            append("  •  ")
                            append(sale.soldByName)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.widthIn(max = 150.dp)
            ) {
                MoneyText(
                    sale.totalMinor,
                    currency,
                    maxLines = 2,
                    textAlign = TextAlign.End
                )
                Spacer(modifier = Modifier.height(4.dp))
                StatusPill(text = label, color = color)
            }
            Spacer(modifier = Modifier.size(MzSpacing.xs))
            androidx.compose.material3.IconButton(onClick = onPrint) {
                Icon(
                    Icons.Filled.Print,
                    contentDescription = tr("طباعة الفاتورة"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SevenDayChartCard(
    dailyTotals: List<Pair<Long, Long>>?,
    currency: com.moaz.cashier.money.CurrencyInfo,
    onOpenReports: () -> Unit
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            SectionHeader(
                title = tr("مبيعات آخر 7 أيام"),
                subtitle = tr("اليوم مميّز باللون السماوي"),
                actionLabel = tr("عرض الكل"),
                onAction = onOpenReports
            )
            Spacer(modifier = Modifier.height(MzSpacing.md))
            if (dailyTotals == null) {
                LoadingSkeleton(height = 176.dp)
            } else {
                SalesBarChart(
                    daily = dailyTotals,
                    currency = currency,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun RecentSalesHeader(
    recentEmpty: Boolean,
    isManager: Boolean,
    onOpenReports: () -> Unit
) {
    SectionHeader(
        title = tr("أحدث المبيعات"),
        subtitle = if (recentEmpty) {
            tr("ستظهر هنا بعد أول عملية بيع")
        } else {
            tr("آخر العمليات المسجلة في المحل")
        },
        actionLabel = if (isManager) tr("التقارير") else null,
        onAction = if (isManager) onOpenReports else null
    )
}

@Composable
private fun EmptyRecentSalesCard() {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Filled.Store,
                color = MzColors.Accent,
                size = 40.dp,
                iconSize = 20.dp
            )
            Spacer(modifier = Modifier.size(MzSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tr("جاهز لأول عملية بيع"),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    tr("أضف منتجاتك ثم افتح الكاشير لبدء البيع."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Recent sales as a plain column, for the Expanded side-by-side row. */
@Composable
private fun RecentSalesColumn(
    recentSales: List<Sale>,
    currency: com.moaz.cashier.money.CurrencyInfo,
    isManager: Boolean,
    onOpenReports: () -> Unit,
    onPrint: (Sale) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MzSpacing.md)) {
        RecentSalesHeader(
            recentEmpty = recentSales.isEmpty(),
            isManager = isManager,
            onOpenReports = onOpenReports
        )
        if (recentSales.isEmpty()) {
            EmptyRecentSalesCard()
        } else {
            recentSales.forEach { sale ->
                RecentSaleCard(
                    sale = sale,
                    currency = currency,
                    onPrint = { onPrint(sale) }
                )
            }
        }
    }
}

private fun startOfToday(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

/**
 * Arabic month/day names with Latin digits, matching the digits used for
 * money and quantities everywhere else in the app.
 */
private fun arabicLatinLocale(): Locale =
    if (com.moaz.cashier.ui.AppLanguage.isArabic) {
        Locale.Builder().setLanguage("ar")
            .setExtension('u', "nu-latn").build()
    } else {
        Locale.ENGLISH
    }

/** Recent-sales section, reused at top (sales-first) or bottom. */
private fun LazyListScope.recentSalesItems(
    recentSales: List<Sale>,
    currency: com.moaz.cashier.money.CurrencyInfo,
    isManager: Boolean,
    onOpenReports: () -> Unit,
    onPrint: (Sale) -> Unit
) {
    item {
        RecentSalesHeader(
            recentEmpty = recentSales.isEmpty(),
            isManager = isManager,
            onOpenReports = onOpenReports
        )
    }
    if (recentSales.isEmpty()) {
        item { EmptyRecentSalesCard() }
    } else {
        items(recentSales, key = { it.id }) { sale ->
            RecentSaleCard(
                sale = sale,
                currency = currency,
                onPrint = { onPrint(sale) }
            )
        }
    }
}
