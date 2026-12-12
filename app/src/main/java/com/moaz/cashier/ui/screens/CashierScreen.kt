package com.moaz.cashier.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.MoneyText
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.theme.MoneyLargeStyle
import com.moaz.cashier.ui.theme.MzColors
import kotlinx.coroutines.launch

@Composable
fun CashierScreen(viewModel: CashierViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val products by viewModel.products.collectAsState()
    val customers by viewModel.customers.collectAsState()
    val cart by viewModel.cart.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val currencies by viewModel.currencies.collectAsState()
    val displayCurrencyCode by viewModel.displayCurrencyCode.collectAsState()

    var query by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("cash") }
    var paidText by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("") }
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var invoiceText by remember { mutableStateOf<String?>(null) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val filtered = if (query.isBlank()) products else products.filter {
        it.name.contains(query, ignoreCase = true) || it.barcode.contains(query)
    }
    val subtotalMinor = viewModel.cartSubtotalMinor()
    val totalMinor = viewModel.cartTotalMinor()
    val paidMinor = MoneyMath.parse(paidText, baseCurrency.digits) ?: 0L
    val changeMinor = SaleCalculator.change(paidMinor, totalMinor)
    val displayCurrency = currencies.firstOrNull { it.code == displayCurrencyCode }
        ?: baseCurrency

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("ابحث بالاسم أو الباركود…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (products.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Inventory,
                message = "لا توجد منتجات بعد — أضف أول منتج من تبويب المنتجات",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.id }) { product ->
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
                                Text(product.name, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MoneyText(product.priceMinor, baseCurrency)
                                    Text(
                                        "  •  المخزون: ${product.stock}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            IconButton(
                                onClick = { viewModel.addToCart(product) },
                                enabled = product.stock > 0,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "أضف للسلة")
                            }
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item { Text("لا توجد منتجات مطابقة", modifier = Modifier.padding(8.dp)) }
                }
            }
        }

        // ---- Cart ----
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("السلة", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                if (cart.isEmpty()) {
                    Text("السلة فارغة — اختر منتجات من القائمة")
                } else {
                    cart.forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                line.product.name,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.changeQuantity(line.product.id, -1) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "ناقص")
                            }
                            Text("${line.quantity}", fontWeight = FontWeight.Bold)
                            IconButton(
                                onClick = { viewModel.changeQuantity(line.product.id, 1) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "زائد")
                            }
                            MoneyText(
                                SaleCalculator.lineTotal(line.product.priceMinor, line.quantity),
                                baseCurrency
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("المجموع الفرعي")
                    MoneyText(subtotalMinor, baseCurrency)
                }
                OutlinedTextField(
                    value = discountText,
                    onValueChange = {
                        discountText = it
                        viewModel.setDiscountMinor(
                            MoneyMath.parse(it, baseCurrency.digits) ?: 0L
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("الخصم (${baseCurrency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الإجمالي", fontWeight = FontWeight.Bold)
                    MoneyText(totalMinor, baseCurrency, style = MoneyLargeStyle)
                }
                // Quick conversion display (spec 4.2): total in another currency.
                if (currencies.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        currencies.forEach { currency ->
                            FilterChip(
                                selected = displayCurrency.code == currency.code,
                                onClick = { viewModel.setDisplayCurrency(currency.code) },
                                label = { Text(currency.code) }
                            )
                        }
                    }
                    if (displayCurrency.code != baseCurrency.code) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("الإجمالي بـ${displayCurrency.nameAr}")
                            MoneyText(
                                MoneyMath.convert(totalMinor, baseCurrency, displayCurrency),
                                displayCurrency
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("cash" to "نقدي", "transfer" to "تحويل", "credit" to "دين")
                        .forEach { (value, label) ->
                            FilterChip(
                                selected = method == value,
                                onClick = { method = value },
                                label = { Text(label) }
                            )
                        }
                }
                if (method == "credit") {
                    OutlinedButton(
                        onClick = { showCustomerPicker = true },
                        modifier = Modifier.height(48.dp)
                    ) {
                        val name = customers.firstOrNull { it.id == selectedCustomerId }?.name
                        Text(name ?: "اختر العميل (للدين)")
                    }
                }
                OutlinedTextField(
                    value = paidText,
                    onValueChange = { paidText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("المستلم (${baseCurrency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                if (method == "cash" && paidText.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("الباقي للزبون", fontWeight = FontWeight.Bold)
                        MoneyText(
                            changeMinor,
                            baseCurrency,
                            style = MoneyLargeStyle,
                            color = MzColors.Success
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                PrimaryButton(
                    text = "إتمام البيع",
                    onClick = {
                        if (cart.isEmpty()) {
                            message = "السلة فارغة"
                            return@PrimaryButton
                        }
                        if (method == "credit" && selectedCustomerId == null) {
                            message = "اختر العميل أولاً لبيع الدين"
                            return@PrimaryButton
                        }
                        val paidAmount = when (method) {
                            "credit" -> paidMinor
                            else -> if (paidText.isBlank()) totalMinor else paidMinor
                        }
                        viewModel.completeSale(selectedCustomerId, method, paidAmount) { saleId ->
                            if (saleId > 0) {
                                paidText = ""
                                discountText = ""
                                selectedCustomerId = null
                                message = null
                                scope.launch {
                                    invoiceText = viewModel.buildInvoiceText(saleId)
                                }
                            } else {
                                message = "تعذر إتمام البيع — تحقق من المخزون"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = cart.isNotEmpty()
                )
                message?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    // ---- Customer picker ----
    if (showCustomerPicker) {
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            title = { Text("اختر العميل") },
            text = {
                LazyColumn {
                    items(customers, key = { it.id }) { customer ->
                        TextButton(onClick = {
                            selectedCustomerId = customer.id
                            showCustomerPicker = false
                        }) { Text(customer.name) }
                    }
                    if (customers.isEmpty()) {
                        item { Text("لا يوجد عملاء — أضف عميلاً من تبويب العملاء أولاً") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomerPicker = false }) { Text("إغلاق") }
            }
        )
    }

    // ---- Invoice dialog (success: share/copy, then new sale) ----
    invoiceText?.let { text ->
        AlertDialog(
            onDismissRequest = { invoiceText = null },
            title = { Text("تم البيع بنجاح ✓") },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = { invoiceText = null }) {
                    Text("بيع جديد")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE)
                                as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("فاتورة", text))
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("نسخ")
                    }
                    TextButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, "مشاركة الفاتورة"))
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("مشاركة")
                    }
                }
            }
        )
    }
}
