package com.moaz.cashier.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moaz.cashier.ui.CashierViewModel

@Composable
fun SettingsScreen(viewModel: CashierViewModel) {
    val shopName by viewModel.shopName.collectAsState()
    val currency by viewModel.currency.collectAsState()
    val phone by viewModel.shopPhone.collectAsState()
    val lowStock by viewModel.lowStockProducts.collectAsState()

    var name by remember(shopName) { mutableStateOf(shopName) }
    var currencyValue by remember(currency) { mutableStateOf(currency) }
    var phoneValue by remember(phone) { mutableStateOf(phone) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp)
    ) {
        Text("إعدادات المحل", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("اسم المحل") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = currencyValue,
            onValueChange = { currencyValue = it },
            label = { Text("العملة") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = phoneValue,
            onValueChange = { phoneValue = it },
            label = { Text("هاتف المحل") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = {
                viewModel.saveSettings(name, currencyValue, phoneValue)
                message = "تم حفظ الإعدادات"
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("حفظ الإعدادات") }

        message?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.primary)
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text("البيانات", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                viewModel.loadDemoData { message = "تم تحميل البيانات التجريبية" }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("تحميل بيانات تجريبية (للعرض)") }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = { showClearConfirm = true },
            modifier = Modifier.fillMaxWidth()
        ) { Text("مسح كل البيانات (بعد البيع)") }

        if (lowStock.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "تنبيه: ${lowStock.size} منتجات قاربت على النفاد",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold
            )
            lowStock.forEach { product ->
                Text("• ${product.name} — المتبقي: ${product.stock}")
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("مسح كل البيانات") },
            text = {
                Text("سيتم مسح كل المنتجات والمبيعات والعملاء والمصروفات نهائياً. " +
                    "تبقى إعدادات المحل (الاسم والعملة والهاتف) كما هي. هل أنت متأكد؟")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllData { message = "تم مسح كل البيانات" }
                    showClearConfirm = false
                }) { Text("نعم، امسح كل شيء", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("إلغاء") }
            }
        )
    }
}
