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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.util.Money
import kotlinx.coroutines.launch

@Composable
fun CashierScreen(viewModel: CashierViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val products by viewModel.products.collectAsState()
    val customers by viewModel.customers.collectAsState()
    val cart by viewModel.cart.collectAsState()
    val discount by viewModel.discount.collectAsState()
    val currency by viewModel.currency.collectAsState()

    var query by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("cash") }
    var paidText by remember { mutableStateOf("") }
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var invoiceText by remember { mutableStateOf<String?>(null) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val filtered = if (query.isBlank()) products else products.filter {
        it.name.contains(query, ignoreCase = true) || it.barcode.contains(query)
    }
    val subtotal = viewModel.cartSubtotal()
    val total = viewModel.cartTotal()
    val paid = paidText.toDoubleOrNull() ?: 0.0
    val change = (paid - total).coerceAtLeast(0.0)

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
                            Text(
                                "${Money.format(product.price, currency)}  •  المخزون: ${product.stock}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(
                            onClick = { viewModel.addToCart(product) },
                            enabled = product.stock > 0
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
                                "${line.product.name} × ${line.quantity}",
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.changeQuantity(line.product.id, -1) }) {
                                Icon(Icons.Filled.Remove, contentDescription = "ناقص")
                            }
                            Text("${line.quantity}")
                            IconButton(onClick = { viewModel.changeQuantity(line.product.id, 1) }) {
                                Icon(Icons.Filled.Add, contentDescription = "زائد")
                            }
                            Text(Money.format(line.product.price * line.quantity, currency))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("المجموع الفرعي")
                    Text(Money.format(subtotal, currency), fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = if (discount == 0.0) "" else discount.toString(),
                    onValueChange = { viewModel.setDiscount(it.toDoubleOrNull() ?: 0.0) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("الخصم") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("الإجمالي", fontWeight = FontWeight.Bold)
                    Text(
                        Money.format(total, currency),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("cash" to "نقدي", "transfer" to "تحويل", "credit" to "دين").forEach { (value, label) ->
                        FilterChip(
                            selected = method == value,
                            onClick = { method = value },
                            label = { Text(label) }
                        )
                    }
                }
                if (method == "credit") {
                    OutlinedButton(onClick = { showCustomerPicker = true }) {
                        val name = customers.firstOrNull { it.id == selectedCustomerId }?.name
                        Text(name ?: "اختر العميل (للدين)")
                    }
                }
                OutlinedTextField(
                    value = paidText,
                    onValueChange = { paidText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("المدفوع") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                if (method == "cash") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("الباقي للزبون")
                        Text(Money.format(change, currency), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (cart.isEmpty()) {
                            message = "السلة فارغة"
                            return@Button
                        }
                        if (method == "credit" && selectedCustomerId == null) {
                            message = "اختر العميل أولاً لبيع الدين"
                            return@Button
                        }
                        val paidAmount = when (method) {
                            "credit" -> paid
                            else -> paidText.toDoubleOrNull() ?: total
                        }
                        viewModel.completeSale(selectedCustomerId, method, paidAmount) { saleId ->
                            if (saleId > 0) {
                                paidText = ""
                                selectedCustomerId = null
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
                ) {
                    Text("إتمام البيع")
                }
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

    // ---- Invoice dialog ----
    invoiceText?.let { text ->
        AlertDialog(
            onDismissRequest = { invoiceText = null },
            title = { Text("الفاتورة") },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = {
                    val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("فاتورة", text))
                    invoiceText = null
                }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("نسخ الفاتورة")
                }
            },
            dismissButton = {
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
        )
    }
}
