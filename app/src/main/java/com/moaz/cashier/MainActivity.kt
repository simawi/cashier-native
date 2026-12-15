package com.moaz.cashier

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.moaz.cashier.auth.AccountState
import com.moaz.cashier.sync.MembershipLookup
import com.moaz.cashier.sync.ShopMembershipManager
import com.moaz.cashier.data.Roles
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.LocalWindowWidthClass
import com.moaz.cashier.ui.rememberIsCompact
import com.moaz.cashier.ui.screens.AuthScreen
import com.moaz.cashier.ui.screens.CashierScreen
import com.moaz.cashier.ui.screens.CustomersScreen
import com.moaz.cashier.ui.screens.DashboardAction
import com.moaz.cashier.ui.screens.DashboardScreen
import com.moaz.cashier.ui.screens.ExpensesScreen
import com.moaz.cashier.ui.screens.BlockedAccountScreen
import com.moaz.cashier.ui.screens.CheckingMembershipScreen
import com.moaz.cashier.ui.screens.ManagerSetupScreen
import com.moaz.cashier.ui.screens.ProductsScreen
import com.moaz.cashier.ui.screens.ReportsScreen
import com.moaz.cashier.ui.screens.AccountingScreen
import com.moaz.cashier.ui.screens.SalesHistoryScreen
import com.moaz.cashier.ui.screens.ShiftScreen
import com.moaz.cashier.ui.screens.SettingsScreen
import com.moaz.cashier.ui.screens.StocktakeScreen
import com.moaz.cashier.ui.screens.SplashScreen
import com.moaz.cashier.ui.screens.VerifyEmailScreen
import com.moaz.cashier.ui.theme.CashierTheme
import com.moaz.cashier.ui.theme.LocalIconScale
import com.moaz.cashier.ui.theme.LocalTopBarColor
import com.moaz.cashier.ui.theme.ThemeMode
import com.moaz.cashier.ui.components.readableSemanticColor
import com.moaz.cashier.ui.components.OfficialCashierLogo
import com.moaz.cashier.ui.components.CalculatorDialog
import com.moaz.cashier.ui.components.VoiceMicButton
import com.moaz.cashier.ui.ExpenseVoiceDraft
import com.moaz.cashier.ui.ParsedVoiceCommand
import com.moaz.cashier.ui.VoiceAction
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzElevation
import com.moaz.cashier.ui.theme.MzMotion
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.ui.theme.MzSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {

    private val viewModel: CashierViewModel by viewModels()

    @OptIn(
        ExperimentalMaterial3Api::class,
        ExperimentalMaterial3WindowSizeClassApi::class
    )
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge-to-edge (v1.10.15): the app background/top bar extend
        // under transparent status and navigation bars on every
        // screen — no grey system strip. Bar icon contrast is then
        // driven by the app theme (CashierTheme SideEffect) and by
        // the splash while it shows, so light/dark overrides and
        // the black splash all keep readable icons. Content insets
        // are handled by the Material3 bars/Scaffolds below
        // (TopAppBar statusBars, NavigationBar navigationBars).
        // No system contrast scrim: on 3-button navigation Android
        // otherwise paints a white/grey strip over the transparent
        // navigation bar (the "white edge" the owner reported),
        // even though our bar colour already extends underneath.
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT
            )
        )
        setContent {
            // Adaptive UI (v1.7.0): the window width class drives the
            // layout of every screen (Compact = phone, Medium = foldable /
            // small tablet, Expanded = tablet / large landscape). It is
            // provided below to the whole app, account gate included.
            val windowSizeClass = calculateWindowSizeClass(this)
            val themeMode by viewModel.themeMode.collectAsState()
            val appearance by viewModel.appearance.collectAsState()
            CashierTheme(themeMode = themeMode, appearance = appearance) {
                // Layout direction follows the app language:
                // Arabic = RTL (default), English = LTR.
                val language by viewModel.language.collectAsState()
                CompositionLocalProvider(
                    LocalWindowWidthClass provides windowSizeClass.widthSizeClass,
                    LocalLayoutDirection provides
                        if (!com.moaz.cashier.ui.AppLanguage.isRtl) {
                            LayoutDirection.Ltr
                        } else {
                            LayoutDirection.Rtl
                        }
                ) {
                    val accountState by viewModel.accountState.collectAsState()
                    val snackbarHostState = remember { SnackbarHostState() }
                    val uiMessage by viewModel.uiMessage.collectAsState()

                    // Clear immediately and show from a separate
                    // scope: an identical message arriving while one
                    // is showing would otherwise be conflated by the
                    // StateFlow and never appear. Each emission now
                    // queues its own snackbar.
                    val snackbarScope =
                        androidx.compose.runtime.rememberCoroutineScope()
                    LaunchedEffect(uiMessage) {
                        uiMessage?.let { message ->
                            viewModel.clearUiMessage()
                            snackbarScope.launch {
                                snackbarHostState.showSnackbar(message)
                            }
                        }
                    }

                    // Account gate (v1.4.0): real email accounts for the
                    // manager and employees. A signed-in verified user
                    // passes offline from the persisted Firebase session;
                    // the role comes from the local UID mapping. No PIN.
                    // Branded splash (v1.10.13): the official logo
                    // animates in over the real content, which keeps
                    // composing underneath, so the animation never
                    // delays loading. It fades out once it has played
                    // (tap to skip) and the account state has resolved.
                    var splashDone by rememberSaveable {
                        mutableStateOf(false)
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                    when (val state = accountState) {
                        AccountState.Loading -> LoadingScreen()
                        AccountState.SignedOut -> {
                            GateScaffold(snackbarHostState) {
                                AuthScreen(viewModel)
                            }
                        }
                        is AccountState.NeedsVerification -> {
                            GateScaffold(snackbarHostState) {
                                VerifyEmailScreen(viewModel, state.email)
                            }
                        }
                        is AccountState.CheckingMembership -> {
                            GateScaffold(snackbarHostState) {
                                CheckingMembershipScreen(
                                    viewModel, state.email
                                )
                            }
                        }
                        is AccountState.NeedsManagerSetup -> {
                            GateScaffold(snackbarHostState) {
                                ManagerSetupScreen(
                                    viewModel,
                                    state.email,
                                    membershipChecked =
                                        state.membershipChecked,
                                    checkMessage = state.checkMessage
                                )
                            }
                        }
                        is AccountState.Blocked -> {
                            GateScaffold(snackbarHostState) {
                                BlockedAccountScreen(
                                    viewModel,
                                    state.message,
                                    canRetry = state.canRetry
                                )
                            }
                        }
                        is AccountState.Ready -> {
                            val user = state.user
                            val isManager = user.isManager
                            // Live employee-disable check: an
                            // employee already inside the app
                            // re-verifies their cloud membership
                            // on resume (throttled) and every
                            // 5 minutes. A confirmed inactive
                            // membership deactivates the local
                            // mapping, which re-resolves the gate
                            // to Blocked. Offline/failed checks
                            // change nothing (entry was already
                            // granted locally).
                            if (!isManager &&
                                user.ownerUid.isNotBlank()
                            ) {
                                val membershipScope =
                                    rememberCoroutineScope()
                                val membershipContext =
                                    LocalContext.current
                                val lastMembershipCheck =
                                    remember(user.uid) {
                                        longArrayOf(0L)
                                    }
                                fun recheckMembership() {
                                    val now =
                                        System.currentTimeMillis()
                                    if (now -
                                        lastMembershipCheck[0] <
                                        60_000L
                                    ) {
                                        return
                                    }
                                    lastMembershipCheck[0] = now
                                    membershipScope.launch {
                                        try {
                                            val found =
                                                ShopMembershipManager()
                                                    .fetchMembership(
                                                        user.uid
                                                    )
                                            if (found is
                                                MembershipLookup.Found &&
                                                !found.value.active &&
                                                found.value.ownerUid ==
                                                user.ownerUid
                                            ) {
                                                val repo = (
                                                    membershipContext
                                                        .applicationContext
                                                        as CashierApp
                                                    ).repository
                                                repo.updateUser(
                                                    user.copy(
                                                        active = false
                                                    )
                                                )
                                            }
                                        } catch (
                                            e: Exception
                                        ) {
                                            // Opportunistic only;
                                            // never block selling.
                                        }
                                    }
                                }
                                val lifecycleOwner =
                                    LocalLifecycleOwner.current
                                DisposableEffect(
                                    lifecycleOwner, user.uid
                                ) {
                                    val observer =
                                        LifecycleEventObserver {
                                                _, event ->
                                            if (event ==
                                                Lifecycle.Event
                                                    .ON_RESUME
                                            ) {
                                                recheckMembership()
                                            }
                                        }
                                    lifecycleOwner.lifecycle
                                        .addObserver(observer)
                                    onDispose {
                                        lifecycleOwner.lifecycle
                                            .removeObserver(observer)
                                    }
                                }
                                LaunchedEffect(user.uid) {
                                    while (true) {
                                        delay(5 * 60_000L)
                                        recheckMembership()
                                    }
                                }
                            }
                            val navController = rememberNavController()
                            val shopName by viewModel.shopName.collectAsState()
                            val pendingSync by
                                viewModel.pendingSyncCount.collectAsState()
                            val syncing by viewModel.syncing.collectAsState()
                            val shopLogoPath by
                                viewModel.shopLogoPath.collectAsState()
                            val backStack by
                                navController.currentBackStackEntryAsState()
                            val currentRoute = backStack?.destination?.route

                            var productEditorSignal by rememberSaveable {
                                mutableIntStateOf(0)
                            }
                            var customerAddSignal by rememberSaveable {
                                mutableIntStateOf(0)
                            }
                            var expenseAddSignal by rememberSaveable {
                                mutableIntStateOf(0)
                            }
                            var expiryFilterSignal by rememberSaveable {
                                mutableIntStateOf(0)
                            }
                            var showLogoutConfirm by rememberSaveable {
                                mutableStateOf(false)
                            }
                            // Top-bar sync pill -> Settings sync
                            // section (manager only; Settings itself
                            // is manager-only).
                            var settingsSyncSignal by rememberSaveable {
                                mutableIntStateOf(0)
                            }
                            // Voice control (v1.14.7): expense
                            // prefill from speech, accounting
                            // module/manual-entry targets, and the
                            // voice-opened calculator.
                            var expenseVoiceDraft by remember {
                                mutableStateOf<ExpenseVoiceDraft?>(null)
                            }
                            var accountingModule by rememberSaveable {
                                mutableIntStateOf(0)
                            }
                            var accountingManualSignal by rememberSaveable {
                                mutableIntStateOf(0)
                            }
                            var showVoiceCalculator by rememberSaveable {
                                mutableStateOf(false)
                            }

                            // Employee route guard remains in place even
                            // though manager destinations are not registered
                            // for employees below.
                            LaunchedEffect(isManager, currentRoute) {
                                if (!isManager && currentRoute in
                                    listOf("expenses", "reports", "settings", "accounting")
                                ) {
                                    navController.navigate("home") {
                                        popUpTo("home") { inclusive = true }
                                    }
                                }
                            }

                            var accountingTab by rememberSaveable {
                                mutableIntStateOf(0)
                            }
                            val inAccounting = currentRoute == "accounting"
                            val tabs = if (inAccounting) {
                                // Balance sheet (tab 5) and modules
                                // (tab 6, incl. zakat) have no fixed
                                // bottom slot; when one of them is
                                // open it takes the last accounting
                                // slot so the bottom bar always
                                // shows a selected indicator,
                                // without crowding in 8 tabs.
                                val lastAccTab = when (accountingTab) {
                                    5 -> MainTab("acc5", tr("الميزانية"), Icons.Filled.PieChart, Icons.Filled.PieChart)
                                    6 -> MainTab("acc6", tr("الوحدات"), Icons.Filled.Widgets, Icons.Filled.Widgets)
                                    else -> MainTab("acc4", tr("الدخل"), Icons.Filled.TrendingUp, Icons.Filled.TrendingUp)
                                }
                                listOf(
                                    MainTab("acc0", tr("الحسابات"), Icons.Filled.AccountBalance, Icons.Filled.AccountBalance),
                                    MainTab("acc1", tr("القيود"), Icons.Filled.ReceiptLong, Icons.Filled.ReceiptLong),
                                    MainTab("acc2", tr("الأستاذ"), Icons.Filled.Description, Icons.Filled.Description),
                                    MainTab("acc3", tr("الميزان"), Icons.Filled.Scale, Icons.Filled.Scale),
                                    lastAccTab,
                                    MainTab("cashier", tr("البيع"), Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart)
                                )
                            } else if (isManager) {
                                listOf(
                                    MainTab(
                                        "home",
                                        tr("الرئيسية"),
                                        Icons.Filled.Home,
                                        Icons.Outlined.Home
                                    ),
                                    MainTab(
                                        "cashier",
                                        tr("الكاشير"),
                                        Icons.Filled.ShoppingCart,
                                        Icons.Outlined.ShoppingCart
                                    ),
                                    MainTab(
                                        "products",
                                        tr("المنتجات"),
                                        Icons.Filled.Inventory,
                                        Icons.Outlined.Inventory
                                    ),
                                    MainTab(
                                        "customers",
                                        tr("العملاء"),
                                        Icons.Filled.People,
                                        Icons.Outlined.People
                                    ),
                                    MainTab(
                                        "reports",
                                        tr("التقارير"),
                                        Icons.Filled.BarChart,
                                        Icons.Outlined.BarChart
                                    )
                                )
                            } else {
                                listOf(
                                    MainTab(
                                        "home",
                                        tr("الرئيسية"),
                                        Icons.Filled.Home,
                                        Icons.Outlined.Home
                                    ),
                                    MainTab(
                                        "cashier",
                                        tr("الكاشير"),
                                        Icons.Filled.ShoppingCart,
                                        Icons.Outlined.ShoppingCart
                                    ),
                                    MainTab(
                                        "products",
                                        tr("المنتجات"),
                                        Icons.Filled.Inventory,
                                        Icons.Outlined.Inventory
                                    ),
                                    MainTab(
                                        "customers",
                                        tr("العملاء"),
                                        Icons.Filled.People,
                                        Icons.Outlined.People
                                    )
                                )
                            }

                            fun navigateTo(route: String) {
                                navController.navigate(route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }

                            // Voice commands only open screens or
                            // prefill a form for review; manager-only
                            // destinations stay manager-only.
                            fun handleVoiceCommand(command: ParsedVoiceCommand) {
                                fun managerOnly(block: () -> Unit) {
                                    if (isManager) block()
                                    else viewModel.showMessage(
                                        tr("هذا القسم للمدير فقط")
                                    )
                                }
                                when (command.action) {
                                    VoiceAction.NEW_SALE -> navigateTo("cashier")
                                    VoiceAction.ADD_PRODUCT -> {
                                        navigateTo("products")
                                        productEditorSignal++
                                    }
                                    VoiceAction.ADD_CUSTOMER -> {
                                        navigateTo("customers")
                                        customerAddSignal++
                                    }
                                    VoiceAction.NEW_EXPENSE -> managerOnly {
                                        expenseVoiceDraft = command.expenseDraft
                                        navigateTo("expenses")
                                        expenseAddSignal++
                                    }
                                    VoiceAction.EXPENSES -> managerOnly {
                                        navigateTo("expenses")
                                    }
                                    VoiceAction.CALCULATOR ->
                                        showVoiceCalculator = true
                                    VoiceAction.SALES_HISTORY ->
                                        navigateTo("sales")
                                    VoiceAction.STOCKTAKE ->
                                        navigateTo("stocktake")
                                    VoiceAction.SHIFT -> navigateTo("shift")
                                    VoiceAction.PRODUCTS -> navigateTo("products")
                                    VoiceAction.CUSTOMERS -> navigateTo("customers")
                                    VoiceAction.REPORTS -> managerOnly {
                                        navigateTo("reports")
                                    }
                                    VoiceAction.SETTINGS -> managerOnly {
                                        navigateTo("settings")
                                    }
                                    VoiceAction.HOME -> navigateTo("home")
                                    VoiceAction.ACCOUNTING -> managerOnly {
                                        if (command.accountingTab >= 0) {
                                            accountingTab = command.accountingTab
                                        }
                                        if (command.accountingModule >= 0) {
                                            accountingModule =
                                                command.accountingModule
                                        }
                                        navigateTo("accounting")
                                        if (command.openManualEntry) {
                                            accountingManualSignal++
                                        }
                                    }
                                }
                            }

                            // Compact (phone): bottom navigation bar.
                            // Medium / Expanded: navigation rail on the
                            // start side instead (see Scaffold content).
                            val isCompact = rememberIsCompact()

                            if (showLogoutConfirm) {
                                AlertDialog(
                                    onDismissRequest = {
                                        showLogoutConfirm = false
                                    },
                                    title = { Text(tr("تسجيل الخروج")) },
                                    text = {
                                        Text(
                                            tr("هل أنت متأكد من تسجيل الخروج؟ ستحتاج إلى البريد الإلكتروني وكلمة السر لتسجيل الدخول مجدداً.")
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(
                                            onClick = {
                                                showLogoutConfirm = false
                                                viewModel.firebaseSignOut()
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                tr("تسجيل الخروج"),
                                                color = MaterialTheme
                                                    .colorScheme.error
                                            )
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(
                                            onClick = {
                                                showLogoutConfirm = false
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(tr("إلغاء"))
                                        }
                                    }
                                )
                            }

                            Scaffold(
                                containerColor = MaterialTheme.colorScheme.background,
                                snackbarHost = {
                                    AppSnackbarHost(snackbarHostState)
                                },
                                topBar = {
                                  Column {
                                    // Custom compact top bar (60dp content,
                                    // equal to the bottom bar content):
                                    // Material TopAppBar is fixed at
                                    // 64dp in this version.
                                    Surface(color = LocalTopBarColor.current, contentColor = Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .height(60.dp)
                                            .padding(horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment =
                                                    Alignment.CenterVertically
                                            ) {
                                                // Compact brand mark: neat
                                                // and balanced with the
                                                // shop name beside it.
                                                // On a phone that also has
                                                // a shop logo the brand
                                                // tile is dropped, or the
                                                // shop name is squeezed
                                                // to a few characters by
                                                // logo + sync + 2 actions.
                                                val hasShopLogo =
                                                    com.moaz.cashier.ui
                                                        .components
                                                        .rememberHasShopLogo(
                                                            shopLogoPath
                                                        )
                                                if (!isCompact ||
                                                    !hasShopLogo
                                                ) {
                                                OfficialCashierLogo(
                                                    modifier = Modifier.width(46.dp)
                                                )
                                                }
                                                if (hasShopLogo) {
                                                    Spacer(
                                                        modifier =
                                                            Modifier.width(MzSpacing.sm)
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(
                                                            MzRadius.md
                                                        ),
                                                        color = MaterialTheme
                                                            .colorScheme
                                                            .surfaceVariant,
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                    ) {
                                                        com.moaz.cashier.ui
                                                            .components
                                                            .ShopLogoImage(
                                                                logoPath =
                                                                    shopLogoPath,
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .padding(2.dp)
                                                            )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(MzSpacing.md))
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                ) {
                                                    Text(
                                                        com.moaz.cashier.ui.displayShopName(shopName),
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme
                                                            .typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        user.name + "  •  " +
                                                            if (
                                                                user.role ==
                                                                Roles.MANAGER
                                                            ) {
                                                                tr("مدير")
                                                            } else {
                                                                tr("موظف")
                                                            },
                                                        style = MaterialTheme
                                                            .typography.bodySmall,
                                                        color = Color.White
                                                            .copy(alpha = 0.75f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            // Accounting entry in the
                                            // free space beside the shop
                                            // name (manager only).
                                            if (isManager) {
                                                TopBarIconButton(
                                                    icon = Icons.Filled.AccountBalance,
                                                    description = tr("المحاسبة"),
                                                    selected = currentRoute == "accounting",
                                                    onClick = { navigateTo("accounting") }
                                                )
                                            }
                                            SyncStatusPill(
                                                syncing = syncing,
                                                pendingCount = pendingSync,
                                                isManager = isManager ||
                                                    user.ownerUid.isNotBlank(),
                                                compact = isCompact,
                                                onClick = {
                                                    if (isManager) {
                                                        settingsSyncSignal++
                                                        if (currentRoute != "settings") {
                                                            navigateTo("settings")
                                                        }
                                                    } else {
                                                        viewModel.showMessage(
                                                            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                                                "المزامنة تتم تلقائياً — إعدادات المزامنة للمدير فقط"
                                                            } else {
                                                                "Sync runs automatically — sync settings are for the manager only"
                                                            }
                                                        )
                                                    }
                                                }
                                            )
                                            if (isManager) {
                                                TopBarIconButton(
                                                    icon = Icons.Filled.Settings,
                                                    description = tr("الإعدادات"),
                                                    selected =
                                                        currentRoute == "settings",
                                                    onClick = {
                                                        navigateTo("settings")
                                                    }
                                                )
                                            }
                                            TopBarIconButton(
                                                icon = Icons.Filled.Logout,
                                                description = tr("تسجيل الخروج"),
                                                selected = false,
                                                onClick = { showLogoutConfirm = true }
                                            )
                                            Spacer(modifier = Modifier.width(MzSpacing.xs))
                                        }
                                    }
                                    }
                                  }
                                },
                                bottomBar = {
                                    // Bottom bar only on Compact; wider
                                    // windows use the navigation rail.
                                    if (isCompact) {
                                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, contentColor = MaterialTheme.colorScheme.onSurface, tonalElevation = 0.dp, shadowElevation = 0.dp) {
                                      // v1.12.1 root-cause fix: the old
                                      // NavigationBar had a fixed total
                                      // height INCLUDING the system
                                      // navigation-bar inset it pads
                                      // internally, so on 3-button
                                      // navigation (~48dp inset) only a
                                      // few dp remained and icons/labels
                                      // were clipped/hidden. Now the
                                      // 60dp content row (equal to the
                                      // top bar content) sits ABOVE the
                                      // inset (navigationBarsPadding
                                      // once, inside the coloured
                                      // Surface so its colour extends
                                      // under the system bar with no
                                      // white strip).
                                      Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .navigationBarsPadding()
                                                .height(60.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            tabs.forEach { tab ->
                                                val selected =
                                                    if (tab.route.startsWith("acc"))
                                                        accountingTab == tab.route.drop(3).toInt()
                                                    else currentRoute == tab.route
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = {
                                                        if (tab.route.startsWith("acc"))
                                                            accountingTab = tab.route.drop(3).toInt()
                                                        else navigateTo(tab.route)
                                                    },
                                                    icon = {
                                                        val iconScale by animateFloatAsState(
                                                            targetValue = if (selected) 1.08f else 1f,
                                                            animationSpec = tween(
                                                                MzMotion.fast,
                                                                easing = FastOutSlowInEasing
                                                            ),
                                                            label = "navIconScale"
                                                        )
                                                        Icon(
                                                            imageVector = if (selected) {
                                                                tab.selectedIcon
                                                            } else {
                                                                tab.unselectedIcon
                                                            },
                                                            contentDescription = tab.label,
                                                            modifier = Modifier
                                                                .size(20.dp * LocalIconScale.current)
                                                                .graphicsLayer {
                                                                    scaleX = iconScale
                                                                    scaleY = iconScale
                                                                }
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            tab.label,
                                                            style = MaterialTheme
                                                                .typography.labelSmall,
                                                            fontWeight = if (selected) {
                                                                FontWeight.Bold
                                                            } else {
                                                                FontWeight.Medium
                                                            },
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    colors =
                                                        NavigationBarItemDefaults.colors(
                                                            selectedIconColor =
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .primary,
                                                            selectedTextColor =
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .primary,
                                                            indicatorColor =
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .secondaryContainer,
                                                            unselectedIconColor =
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .onSurfaceVariant,
                                                            unselectedTextColor =
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .onSurfaceVariant
                                                        )
                                                )
                                            }
                                      }
                                    }
                                    }
                                }
                            ) { padding ->
                                // Scaffold padding (top bar, bottom bar on
                                // Compact, insets) is applied once here;
                                // the rail and the NavHost share the rest.
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(padding)
                                ) {
                                    if (!isCompact) {
                                        // Medium / Expanded: navigation rail
                                        // on the start side. Inside a Row it
                                        // is RTL-correct automatically (right
                                        // side in Arabic, left in English),
                                        // with the same permission-filtered
                                        // destinations as the bottom bar.
                                        NavigationRail(
                                            containerColor =
                                                MaterialTheme.colorScheme.surfaceContainerLow,
                                            // Already inside the
                                            // Scaffold padding (below
                                            // the top bar): a status-bar
                                            // inset here only added a
                                            // dead gap at the rail top.
                                            windowInsets =
                                                WindowInsets(0, 0, 0, 0)
                                        ) {
                                            Spacer(modifier = Modifier.height(MzSpacing.sm))
                                            tabs.forEach { tab ->
                                                val selected =
                                                    if (tab.route.startsWith("acc"))
                                                        accountingTab == tab.route.drop(3).toInt()
                                                    else currentRoute == tab.route
                                                NavigationRailItem(
                                                    selected = selected,
                                                    onClick = {
                                                        if (tab.route.startsWith("acc"))
                                                            accountingTab = tab.route.drop(3).toInt()
                                                        else navigateTo(tab.route)
                                                    },
                                                    icon = {
                                                        val iconScale by animateFloatAsState(
                                                            targetValue = if (selected) 1.08f else 1f,
                                                            animationSpec = tween(
                                                                MzMotion.fast,
                                                                easing = FastOutSlowInEasing
                                                            ),
                                                            label = "navIconScale"
                                                        )
                                                        Icon(
                                                            imageVector = if (selected) {
                                                                tab.selectedIcon
                                                            } else {
                                                                tab.unselectedIcon
                                                            },
                                                            contentDescription = tab.label,
                                                            modifier = Modifier
                                                                .size(20.dp * LocalIconScale.current)
                                                                .graphicsLayer {
                                                                    scaleX = iconScale
                                                                    scaleY = iconScale
                                                                }
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            tab.label,
                                                            style = MaterialTheme
                                                                .typography.labelSmall,
                                                            fontWeight = if (selected) {
                                                                FontWeight.Bold
                                                            } else {
                                                                FontWeight.Medium
                                                            },
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    colors =
                                                        NavigationRailItemDefaults.colors(
                                                            selectedIconColor =
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .primary,
                                                            selectedTextColor =
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .primary,
                                                            indicatorColor =
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .secondaryContainer,
                                                            unselectedIconColor =
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .onSurfaceVariant,
                                                            unselectedTextColor =
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .onSurfaceVariant
                                                        )
                                                )
                                            }
                                        }
                                        VerticalDivider(
                                            color = MaterialTheme.colorScheme
                                                .outlineVariant.copy(alpha = 0.6f)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                    ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = "home",
                                    modifier = Modifier.fillMaxSize(),
                                    enterTransition = {
                                        val sign = if (
                                            com.moaz.cashier.ui.AppLanguage.isArabic
                                        ) -1 else 1
                                        fadeIn(tween(MzMotion.medium, easing = FastOutSlowInEasing)) +
                                            scaleIn(tween(MzMotion.medium, easing = FastOutSlowInEasing), initialScale = 0.985f) +
                                            slideInHorizontally(tween(MzMotion.medium, easing = FastOutSlowInEasing)) {
                                                sign * it / 14
                                            }
                                    },
                                    exitTransition = {
                                        val sign = if (
                                            com.moaz.cashier.ui.AppLanguage.isArabic
                                        ) -1 else 1
                                        fadeOut(tween(MzMotion.fast + 30, easing = FastOutSlowInEasing)) +
                                            scaleOut(tween(MzMotion.fast + 30, easing = FastOutSlowInEasing), targetScale = 0.99f) +
                                            slideOutHorizontally(tween(MzMotion.fast + 30, easing = FastOutSlowInEasing)) {
                                                -sign * it / 18
                                            }
                                    },
                                    popEnterTransition = {
                                        val sign = if (
                                            com.moaz.cashier.ui.AppLanguage.isArabic
                                        ) -1 else 1
                                        fadeIn(tween(MzMotion.medium, easing = FastOutSlowInEasing)) +
                                            scaleIn(tween(MzMotion.medium, easing = FastOutSlowInEasing), initialScale = 0.985f) +
                                            slideInHorizontally(tween(MzMotion.medium, easing = FastOutSlowInEasing)) {
                                                -sign * it / 14
                                            }
                                    },
                                    popExitTransition = {
                                        val sign = if (
                                            com.moaz.cashier.ui.AppLanguage.isArabic
                                        ) -1 else 1
                                        fadeOut(tween(MzMotion.fast + 30, easing = FastOutSlowInEasing)) +
                                            scaleOut(tween(MzMotion.fast + 30, easing = FastOutSlowInEasing), targetScale = 0.99f) +
                                            slideOutHorizontally(tween(MzMotion.fast + 30, easing = FastOutSlowInEasing)) {
                                                sign * it / 18
                                            }
                                    }
                                ) {
                                    composable("home") {
                                        DashboardScreen(
                                            viewModel = viewModel,
                                            onAction = { action ->
                                                when (action) {
                                                    DashboardAction.NEW_SALE ->
                                                        navigateTo("cashier")
                                                    DashboardAction.ADD_PRODUCT -> {
                                                        navigateTo("products")
                                                        productEditorSignal++
                                                    }
                                                    DashboardAction.ADD_CUSTOMER -> {
                                                        navigateTo("customers")
                                                        customerAddSignal++
                                                    }
                                                    DashboardAction.ADD_EXPENSE -> {
                                                        if (isManager) {
                                                            navigateTo("expenses")
                                                            expenseAddSignal++
                                                        }
                                                    }
                                                    DashboardAction.OPEN_PRODUCTS ->
                                                        navigateTo("products")
                                                    DashboardAction.OPEN_CUSTOMERS ->
                                                        navigateTo("customers")
                                                    DashboardAction.OPEN_EXPENSES -> {
                                                        if (isManager) {
                                                            navigateTo("expenses")
                                                        }
                                                    }
                                                    DashboardAction.OPEN_REPORTS -> {
                                                        if (isManager) {
                                                            navigateTo("reports")
                                                        }
                                                    }
                                                    DashboardAction.OPEN_SALES_HISTORY ->
                                                        navigateTo("sales")
                                                    DashboardAction.OPEN_SHIFT ->
                                                        navigateTo("shift")
                                                    DashboardAction.OPEN_STOCKTAKE ->
                                                        navigateTo("stocktake")
                                                    DashboardAction.OPEN_EXPIRY -> {
                                                        navigateTo("products")
                                                        expiryFilterSignal++
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    composable("cashier") {
                                        CashierScreen(
                                            viewModel = viewModel,
                                            onOpenSalesHistory = {
                                                navigateTo("sales")
                                            },
                                            onOpenShift = {
                                                navigateTo("shift")
                                            }
                                        )
                                    }
                                    composable("sales") {
                                        SalesHistoryScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateTo("cashier") }
                                        )
                                    }
                                    composable("shift") {
                                        ShiftScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateTo("home") }
                                        )
                                    }
                                    composable("products") {
                                        ProductsScreen(
                                            viewModel = viewModel,
                                            openEditorSignal = productEditorSignal,
                                            onOpenEditorConsumed = {
                                                productEditorSignal = 0
                                            },
                                            onOpenStocktake = {
                                                navigateTo("stocktake")
                                            },
                                            openExpirySignal =
                                                expiryFilterSignal,
                                            onOpenExpiryConsumed = {
                                                expiryFilterSignal = 0
                                            }
                                        )
                                    }
                                    composable("stocktake") {
                                        StocktakeScreen(
                                            viewModel = viewModel,
                                            onBack = {
                                                navigateTo("products")
                                            }
                                        )
                                    }
                                    composable("customers") {
                                        CustomersScreen(
                                            viewModel = viewModel,
                                            openAddSignal = customerAddSignal,
                                            onOpenAddConsumed = {
                                                customerAddSignal = 0
                                            }
                                        )
                                    }
                                    if (isManager) {
                                        composable("expenses") {
                                            ExpensesScreen(
                                                viewModel = viewModel,
                                                openAddSignal = expenseAddSignal,
                                                onOpenAddConsumed = {
                                                    expenseAddSignal = 0
                                                },
                                                voiceDraft = expenseVoiceDraft,
                                                onVoiceDraftConsumed = {
                                                    expenseVoiceDraft = null
                                                }
                                            )
                                        }
                                        composable("reports") {
                                            ReportsScreen(viewModel, onOpenAccounting = { navigateTo("accounting") })
                                        }
                                        composable("accounting") {
                                            AccountingScreen(viewModel, tab = accountingTab, onTabChange = { accountingTab = it }, onBack = { navigateTo("cashier") }, module = accountingModule, onModuleChange = { accountingModule = it }, openManualSignal = accountingManualSignal, onOpenManualConsumed = { accountingManualSignal = 0 })
                                        }
                                        composable("settings") {
                                            SettingsScreen(
                                                viewModel,
                                                openSyncSignal = settingsSyncSignal,
                                                onOpenSyncConsumed = {
                                                    settingsSyncSignal = 0
                                                }
                                            )
                                        }
                                    }
                                }
                                    // Voice control (v1.14.7): clear mic
                                    // button above the bottom bar and
                                    // clear of each screen's own action
                                    // button (start side, raised).
                                    VoiceMicButton(
                                        onCommand = { handleVoiceCommand(it) },
                                        onMessage = { viewModel.showMessage(it) },
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(start = 12.dp, bottom = 76.dp)
                                    )
                                    if (showVoiceCalculator) {
                                        CalculatorDialog(
                                            onDismiss = {
                                                showVoiceCalculator = false
                                            },
                                            onMessage = {
                                                viewModel.showMessage(it)
                                            }
                                        )
                                    }
                                }
                                }
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = !splashDone ||
                            accountState is AccountState.Loading,
                        enter = EnterTransition.None,
                        exit = fadeOut(tween(MzMotion.slow))
                    ) {
                        SplashScreen(
                            restoreLightSystemBars = when (themeMode) {
                                ThemeMode.SYSTEM -> !isSystemInDarkTheme()
                                ThemeMode.LIGHT -> true
                                ThemeMode.DARK -> false
                            },
                            onFinished = { splashDone = true }
                        )
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = MzSpacing.xxl)
        ) {
            OfficialCashierLogo(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .widthIn(max = 240.dp)
            )
            Spacer(modifier = Modifier.height(MzSpacing.xl))
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(MzSpacing.md))
            Text(
                tr("جارٍ تجهيز CASHIER…"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun AppSnackbarHost(hostState: SnackbarHostState) {
    SnackbarHost(hostState = hostState) { data ->
        Snackbar(
            modifier = Modifier.padding(horizontal = MzSpacing.md, vertical = MzSpacing.sm),
            shape = RoundedCornerShape(MzRadius.lg),
            containerColor = MzColors.PrimaryDark,
            contentColor = MzColors.CardSurface
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Info,
                    contentDescription = null,
                    tint = MzColors.Cyan,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(modifier = Modifier.width(MzSpacing.sm))
                Text(
                    data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SyncStatusPill(
    syncing: Boolean,
    pendingCount: Int,
    isManager: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit = {}
) {
    // Firestore sync runs under the manager's shop UID; a linked
    // employee syncs the same copy from their own phone. Only a
    // legacy unlinked employee sees the quiet offline pill.
    val icon = when {
        syncing -> Icons.Filled.CloudUpload
        !isManager -> Icons.Filled.CloudOff
        pendingCount > 0 -> Icons.Filled.CloudUpload
        else -> Icons.Filled.CloudDone
    }
    val label = when {
        syncing -> tr("جارٍ المزامنة")
        !isManager -> tr("غير مرتبط سحابياً بعد")
        pendingCount > 0 -> trf("%s بانتظار المزامنة", pendingCount)
        else -> tr("متزامن")
    }
    val color = readableSemanticColor(
        when {
            syncing -> MzColors.Accent
            !isManager -> MaterialTheme.colorScheme.onSurfaceVariant
            pendingCount > 0 -> MzColors.Warning
            else -> MzColors.Success
        },
        onDarkBackground = true
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(MzRadius.pill),
        color = color.copy(alpha = 0.20f),
        contentColor = color,
        modifier = Modifier
            .padding(horizontal = MzSpacing.xs)
            .widthIn(max = 190.dp)
            .semantics { contentDescription = label }
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .padding(horizontal = MzSpacing.sm, vertical = MzSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            // On phones the pill is icon-only so the shop name and the
            // settings/logout actions keep their space; the full status
            // stays available as the icon's content description.
            if (!compact) {
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TopBarIconButton(
    icon: ImageVector,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.White.copy(alpha = 0.14f)
        },
        contentColor = Color.White,
        modifier = Modifier.padding(horizontal = MzSpacing.xs)
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(19.dp * LocalIconScale.current))
        }
    }
}

/** Full-screen account gate with snackbars. */
@Composable
private fun GateScaffold(
    snackbarHostState: SnackbarHostState,
    content: @Composable () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
        // Edge-to-edge: the auth gradient fills the whole screen
        // (under both transparent bars); AuthScaffold applies
        // status/navigation padding to its scrolling content, and
        // the snackbar host still respects the bottom inset via
        // Scaffold's own placement. No double padding.
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            content()
        }
    }
}
