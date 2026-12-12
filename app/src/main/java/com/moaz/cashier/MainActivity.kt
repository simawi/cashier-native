package com.moaz.cashier

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.screens.CashierScreen
import com.moaz.cashier.ui.screens.CustomersScreen
import com.moaz.cashier.ui.screens.ExpensesScreen
import com.moaz.cashier.ui.screens.ProductsScreen
import com.moaz.cashier.ui.screens.ReportsScreen
import com.moaz.cashier.ui.screens.SettingsScreen
import com.moaz.cashier.ui.theme.CashierTheme

class MainActivity : ComponentActivity() {

    private val viewModel: CashierViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CashierTheme {
                // Force RTL layout for the Arabic interface.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val navController = rememberNavController()
                    val shopName by viewModel.shopName.collectAsState()
                    val backStack by navController.currentBackStackEntryAsState()
                    val currentRoute = backStack?.destination?.route

                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text(shopName) },
                                actions = {
                                    IconButton(onClick = { navController.navigate("settings") }) {
                                        Icon(Icons.Filled.Settings, contentDescription = "الإعدادات")
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            NavigationBar {
                                listOf(
                                    Triple("cashier", "الكاشير", Icons.Filled.ShoppingCart),
                                    Triple("products", "المنتجات", Icons.Filled.Inventory),
                                    Triple("customers", "العملاء", Icons.Filled.People),
                                    Triple("expenses", "المصروفات", Icons.Filled.ReceiptLong),
                                    Triple("reports", "التقارير", Icons.Filled.BarChart)
                                ).forEach { (route, label, icon) ->
                                    NavigationBarItem(
                                        selected = currentRoute == route,
                                        onClick = {
                                            navController.navigate(route) {
                                                popUpTo("cashier") { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(icon, contentDescription = label) },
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
