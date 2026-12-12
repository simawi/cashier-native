package com.moaz.cashier

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.moaz.cashier.data.Roles
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.screens.CashierScreen
import com.moaz.cashier.ui.screens.CustomersScreen
import com.moaz.cashier.ui.screens.ExpensesScreen
import com.moaz.cashier.ui.screens.LoginScreen
import com.moaz.cashier.ui.screens.ProductsScreen
import com.moaz.cashier.ui.screens.ReportsScreen
import com.moaz.cashier.ui.screens.SettingsScreen
import com.moaz.cashier.ui.theme.CashierTheme
import com.moaz.cashier.ui.theme.MzColors

class MainActivity : ComponentActivity() {

    private val viewModel: CashierViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            CashierTheme(themeMode = themeMode) {
                // Force RTL layout for the Arabic interface.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val authChecked by viewModel.authChecked.collectAsState()
                    val currentUser by viewModel.currentUser.collectAsState()
                    val snackbarHostState = remember { SnackbarHostState() }
                    val uiMessage by viewModel.uiMessage.collectAsState()

                    LaunchedEffect(uiMessage) {
                        uiMessage?.let { message ->
                            snackbarHostState.showSnackbar(message)
                            viewModel.clearUiMessage()
                        }
                    }

                    when {
                        !authChecked -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("جارٍ التحميل…")
                            }
                        }
                        currentUser == null -> {
                            // First-run manager setup or PIN login (spec 4.1).
                            Scaffold(
                                snackbarHost = { SnackbarHost(snackbarHostState) }
                            ) { padding ->
                                Box(modifier = Modifier.padding(padding)) {
                                    LoginScreen(viewModel)
                                }
                            }
                        }
                        else -> {
                            val user = currentUser!!
                            val isManager = user.isManager
                            val navController = rememberNavController()
                            val shopName by viewModel.shopName.collectAsState()
                            val pendingSync by viewModel.pendingSyncCount.collectAsState()
                            val syncConfigured by viewModel.syncConfigured.collectAsState()
                            val backStack by navController.currentBackStackEntryAsState()
                            val currentRoute = backStack?.destination?.route

                            // If an employee somehow lands on a manager route
                            // (e.g. after switching user), send them back.
                            LaunchedEffect(isManager, currentRoute) {
                                if (!isManager && currentRoute in
                                    listOf("expenses", "reports", "settings")
                                ) {
                                    navController.navigate("cashier") {
                                        popUpTo("cashier") { inclusive = true }
                                    }
                                }
                            }

                            val tabs = if (isManager) {
                                listOf(
                                    Triple("cashier", "الكاشير", Icons.Filled.ShoppingCart),
                                    Triple("products", "المنتجات", Icons.Filled.Inventory),
                                    Triple("customers", "العملاء", Icons.Filled.People),
                                    Triple("expenses", "المصروفات", Icons.Filled.ReceiptLong),
                                    Triple("reports", "التقارير", Icons.Filled.BarChart)
                                )
                            } else {
                                // Employee: cashier / products / customers only.
                                listOf(
                                    Triple("cashier", "الكاشير", Icons.Filled.ShoppingCart),
                                    Triple("products", "المنتجات", Icons.Filled.Inventory),
                                    Triple("customers", "العملاء", Icons.Filled.People)
                                )
                            }

                            Scaffold(
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                topBar = {
                                    TopAppBar(
                                        title = {
                                            Column {
                                                Text(
                                                    shopName,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    user.name + " — " +
                                                        if (user.role == Roles.MANAGER) {
                                                            "مدير"
                                                        } else {
                                                            "موظف"
                                                        },
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        },
                                        actions = {
                                            // Sync status indicator (spec 3).
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = when {
                                                        !syncConfigured ->
                                                            Icons.Filled.CloudOff
                                                        pendingSync > 0 ->
                                                            Icons.Filled.CloudUpload
                                                        else -> Icons.Filled.CloudDone
                                                    },
                                                    contentDescription = when {
                                                        !syncConfigured -> "دون اتصال"
                                                        pendingSync > 0 ->
                                                            "بانتظار المزامنة"
                                                        else -> "متزامن"
                                                    },
                                                    tint = when {
                                                        !syncConfigured ->
                                                            MaterialTheme.colorScheme
                                                                .onSurfaceVariant
                                                        pendingSync > 0 -> MzColors.Warning
                                                        else -> MzColors.Success
                                                    }
                                                )
                                                if (syncConfigured && pendingSync > 0) {
                                                    Text(
                                                        "$pendingSync",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                            if (isManager) {
                                                IconButton(
                                                    onClick = {
                                                        navController.navigate("settings")
                                                    }
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Settings,
                                                        contentDescription = "الإعدادات"
                                                    )
                                                }
                                            }
                                            // Switch user without closing the app.
                                            IconButton(onClick = { viewModel.logout() }) {
                                                Icon(
                                                    Icons.Filled.Logout,
                                                    contentDescription = "تبديل المستخدم"
                                                )
                                            }
                                        }
                                    )
                                },
                                bottomBar = {
                                    NavigationBar {
                                        tabs.forEach { (route, label, icon) ->
                                            NavigationBarItem(
                                                selected = currentRoute == route,
                                                onClick = {
                                                    navController.navigate(route) {
                                                        popUpTo("cashier") { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                },
                                                icon = {
                                                    Icon(icon, contentDescription = label)
                                                },
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                }
                            ) { padding ->
                                NavHost(
                                    navController = navController,
                                    startDestination = "cashier",
                                    modifier = Modifier.padding(padding)
                                ) {
                                    composable("cashier") { CashierScreen(viewModel) }
                                    composable("products") { ProductsScreen(viewModel) }
                                    composable("customers") { CustomersScreen(viewModel) }
                                    if (isManager) {
                                        composable("expenses") { ExpensesScreen(viewModel) }
                                        composable("reports") { ReportsScreen(viewModel) }
                                        composable("settings") { SettingsScreen(viewModel) }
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
