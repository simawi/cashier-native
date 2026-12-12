package com.moaz.cashier.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.Product
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.theme.MzColors

@Composable
fun ProductsScreen(viewModel: CashierViewModel) {
    val products by viewModel.products.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isManager = currentUser?.isManager == true
    var query by remember { mutableStateOf("") }
    var lowStockOnly by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Product?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Product?>(null) }

    val filtered = products.filter { product ->
        val matchesQuery = query.isBlank() ||
            product.name.contains(query, ignoreCase = true) ||
            product.barcode.contains(query)
        val matchesStock = !lowStockOnly ||
            product.stock <= product.lowStockThreshold
        matchesQuery && matchesStock
    }

    Scaffold(
        floatingActionButton = {
            // Adding/editing products (and prices/cost) is manager-only.
            if (isManager) {
                FloatingActionButton(onClick = {
                    editing = null
                    showEditor = true
                }) { Icon(Icons.Filled.Add, contentDescription = "إضافة منتج") }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ابحث بالاسم أو الباركود…") },
                singleLine = true
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row {
                FilterChip(
                    selected = !lowStockOnly,
                    onClick = { lowStockOnly = false },
                    label = { Text("الكل") }
                )
                Spacer(modifier = Modifier.size(8.dp))
                FilterChip(
                    selected = lowStockOnly,
                    onClick = { lowStockOnly = true },
                    label = { Text("منخفض المخزون") }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (products.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.Inventory,
                    message = "لا توجد منتجات بعد — أضف أول منتج",
                    actionLabel = if (isManager) "إضافة منتج" else null,
                    onAction = if (isManager) {
                        {
                            editing = null
                            showEditor = true
                        }
                    } else {
                        null
                    }
                )
            } else if (filtered.isEmpty()) {
                Text("لا توجد منتجات مطابقة")
            }
            LazyColumn {
                items(filtered, key = { it.id }) { product ->
                    val low = product.stock <= product.lowStockThreshold
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(product.name, fontWeight = FontWeight.Bold)
                                    if (low) {
                                        Icon(
                                            Icons.Filled.WarningAmber,
                                            contentDescription = "قرب النفاد",
                                            tint = MzColors.Warning,
                                            modifier = Modifier
                                                .padding(start = 4.dp)
                                                .size(18.dp)
                                        )
                                        Text(
                                            "قرب النفاد",
                                            color = MzColors.Warning,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("البيع: ", style = MaterialTheme.typography.bodySmall)
                                    MoneyText(product.priceMinor, baseCurrency)
                                    if (isManager) {
                                        Text(
                                            "  •  التكلفة: ",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        MoneyText(product.costMinor, baseCurrency)
                                    }
                                }
                                Text(
                                    "المخزون: ${product.stock}" +
                                        if (product.barcode.isNotBlank()) {
                                            "  •  ${product.barcode}"
                                        } else {
                                            ""
                                        },
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (product.category.isNotBlank()) {
                                    Text(product.category, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (isManager) {
                                IconButton(
                                    onClick = {
                                        editing = product
                                        showEditor = true
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) { Icon(Icons.Filled.Edit, contentDescription = "تعديل") }
                                IconButton(
                                    onClick = { toDelete = product },
                                    modifier = Modifier.size(48.dp)
                                ) { Icon(Icons.Filled.Delete, contentDescription = "حذف") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor && isManager) {
        ProductEditorDialog(
            product = editing,
            currency = baseCurrency,
            onDismiss = { showEditor = false },
            onSave = { viewModel.saveProduct(it); showEditor = false }
        )
    }

    toDelete?.let { product ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("حذف المنتج") },
            text = { Text("هل تريد حذف \"${product.name}\" نهائياً؟") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteProduct(product); toDelete = null }) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    product: Product?,
    currency: CurrencyInfo,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var name by remember { mutableStateOf(product?.name ?: "") }
    var barcode by remember { mutableStateOf(product?.barcode ?: "") }
    var category by remember { mutableStateOf(product?.category ?: "") }
    var cost by remember {
        mutableStateOf(
            product?.let { MoneyMath.formatPlain(it.costMinor, currency.digits) } ?: ""
        )
    }
    var price by remember {
        mutableStateOf(
            product?.let { MoneyMath.formatPlain(it.priceMinor, currency.digits) } ?: ""
        )
    }
    var stock by remember { mutableStateOf(product?.stock?.toString() ?: "") }
    var threshold by remember { mutableStateOf(product?.lowStockThreshold?.toString() ?: "5") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (product == null) "إضافة منتج" else "تعديل منتج") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المنتج") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("الباركود") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("الفئة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("سعر التكلفة (${currency.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("سعر البيع (${currency.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = stock, onValueChange = { stock = it }, label = { Text("المخزون") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = threshold, onValueChange = { threshold = it }, label = { Text("حد التنبيه للنفاد") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                error?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val costMinor = MoneyMath.parse(cost, currency.digits)
                    val priceMinor = MoneyMath.parse(price, currency.digits)
                    when {
                        name.isBlank() -> error = "اكتب اسم المنتج"
                        cost.isNotBlank() && costMinor == null ->
                            error = "سعر التكلفة غير صحيح"
                        price.isNotBlank() && priceMinor == null ->
                            error = "سعر البيع غير صحيح"
                        else -> onSave(
                            (product ?: Product(name = name)).copy(
                                name = name.trim(),
                                barcode = barcode.trim(),
                                category = category.trim(),
                                costMinor = costMinor ?: 0L,
                                priceMinor = priceMinor ?: 0L,
                                stock = stock.toIntOrNull() ?: 0,
                                lowStockThreshold = threshold.toIntOrNull() ?: 5
                            )
                        )
                    }
                }
            ) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
