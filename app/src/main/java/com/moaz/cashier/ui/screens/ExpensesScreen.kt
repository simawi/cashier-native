package com.moaz.cashier.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.Expense
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.MoneyText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Expenses — manager only (spec 4.5). */
@Composable
fun ExpensesScreen(viewModel: CashierViewModel) {
    val currentUser by viewModel.currentUser.collectAsState()
    if (currentUser?.isManager != true) {
        EmptyState(
            icon = Icons.Filled.Lock,
            message = "المصروفات للمدير فقط"
        )
        return
    }

    val expenses by viewModel.expenses.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Expense?>(null) }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val todayTotalMinor = expenses
        .filter { it.createdAt >= startOfDay() }
        .sumOf { it.amountMinor }
    val monthTotalMinor = expenses
        .filter { it.createdAt >= startOfMonth() }
        .sumOf { it.amountMinor }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Filled.Add, contentDescription = "إضافة مصروف")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("مصروفات اليوم", style = MaterialTheme.typography.bodySmall)
                        MoneyText(todayTotalMinor, baseCurrency)
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("مصروفات الشهر", style = MaterialTheme.typography.bodySmall)
                        MoneyText(monthTotalMinor, baseCurrency)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (expenses.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.ReceiptLong,
                    message = "لا توجد مصروفات بعد — سجّل أول مصروف",
                    actionLabel = "إضافة مصروف",
                    onAction = { showAdd = true }
                )
            }
            LazyColumn {
                items(expenses, key = { it.id }) { expense ->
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
                                Text(expense.title, fontWeight = FontWeight.Bold)
                                Text(
                                    "${expense.category}  •  ${dateFormat.format(Date(expense.createdAt))}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (expense.note.isNotBlank()) {
                                    Text(expense.note, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            MoneyText(expense.amountMinor, baseCurrency)
                            IconButton(
                                onClick = { toDelete = expense },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("إضافة مصروف") },
            text = {
                Column {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان المصروف") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("الفئة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("المبلغ (${baseCurrency.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("ملاحظة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    error?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amountMinor = MoneyMath.parse(amount, baseCurrency.digits)
                    when {
                        title.isBlank() -> error = "اكتب عنوان المصروف"
                        amountMinor == null || amountMinor <= 0 ->
                            error = "أدخل مبلغاً صحيحاً أكبر من صفر"
                        else -> {
                            viewModel.addExpense(
                                Expense(
                                    title = title.trim(),
                                    category = category.trim(),
                                    amountMinor = amountMinor,
                                    note = note.trim()
                                )
                            )
                            showAdd = false
                        }
                    }
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("إلغاء") }
            }
        )
    }

    toDelete?.let { expense ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("حذف المصروف") },
            text = { Text("هل تريد حذف \"${expense.title}\" نهائياً؟") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteExpense(expense); toDelete = null }) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("إلغاء") }
            }
        )
    }
}

private fun startOfDay(): Long {
    val cal = java.util.Calendar.getInstance()
    cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
    cal.set(java.util.Calendar.MINUTE, 0)
    cal.set(java.util.Calendar.SECOND, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun startOfMonth(): Long {
    val cal = java.util.Calendar.getInstance()
    cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
    cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
    cal.set(java.util.Calendar.MINUTE, 0)
    cal.set(java.util.Calendar.SECOND, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}
