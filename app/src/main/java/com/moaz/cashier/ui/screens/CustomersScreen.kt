package com.moaz.cashier.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Payment
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.util.Money

@Composable
fun CustomersScreen(viewModel: CashierViewModel) {
    val customers by viewModel.customers.collectAsState()
    val currency by viewModel.currency.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<Customer?>(null) }
    var toDelete by remember { mutableStateOf<Customer?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Filled.Add, contentDescription = "إضافة عميل")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
            if (customers.isEmpty()) {
                Text("لا يوجد عملاء بعد")
            }
            LazyColumn {
                items(customers, key = { it.id }) { customer ->
                    val debt by produceState(initialValue = 0.0, customer.id) {
                        value = viewModel.customerDebt(customer.id)
                    }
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
                                Text(customer.name, fontWeight = FontWeight.Bold)
                                if (customer.phone.isNotBlank()) {
                                    Text(customer.phone, style = MaterialTheme.typography.bodySmall)
                                }
                                if (customer.note.isNotBlank()) {
                                    Text(customer.note, style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    "الدين: ${Money.format(debt, currency)}",
                                    fontWeight = FontWeight.Bold,
                                    color = if (debt > 0) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (debt > 0) {
                                Button(onClick = { paying = customer }) { Text("تسجيل دفعة") }
                            }
                            IconButton(onClick = { toDelete = customer }) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("إضافة عميل") },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم العميل") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("الهاتف") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("ملاحظة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank()) return@Button
                    viewModel.saveCustomer(Customer(name = name.trim(), phone = phone.trim(), note = note.trim()))
                    showAdd = false
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("إلغاء") }
            }
        )
    }

    paying?.let { customer ->
        var amount by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { paying = null },
            title = { Text("تسجيل دفعة — ${customer.name}") },
            text = {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("المبلغ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val value = amount.toDoubleOrNull() ?: 0.0
                    if (value > 0) {
                        viewModel.recordPayment(Payment(customerId = customer.id, amount = value))
                    }
                    paying = null
                }) { Text("حفظ الدفعة") }
            },
            dismissButton = {
                TextButton(onClick = { paying = null }) { Text("إلغاء") }
            }
        )
    }

    toDelete?.let { customer ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("حذف العميل") },
            text = { Text("هل تريد حذف \"${customer.name}\" نهائياً؟") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteCustomer(customer); toDelete = null }) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("إلغاء") }
            }
        )
    }
}
