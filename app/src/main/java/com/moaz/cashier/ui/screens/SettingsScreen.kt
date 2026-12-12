package com.moaz.cashier.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.moaz.cashier.auth.PinHasher
import com.moaz.cashier.data.Roles
import com.moaz.cashier.data.User
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Settings — manager only (spec 4.7). */
@Composable
fun SettingsScreen(viewModel: CashierViewModel) {
    val currentUser by viewModel.currentUser.collectAsState()
    if (currentUser?.isManager != true) {
        EmptyState(
            icon = Icons.Filled.Lock,
            message = "الإعدادات للمدير فقط"
        )
        return
    }

    val shopName by viewModel.shopName.collectAsState()
    val phone by viewModel.shopPhone.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val currencies by viewModel.currencies.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val users by viewModel.users.collectAsState()
    val lowStock by viewModel.lowStockProducts.collectAsState()
    val pendingSync by viewModel.pendingSyncCount.collectAsState()
    val syncing by viewModel.syncing.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val syncConfigured by viewModel.syncConfigured.collectAsState()
    val lastSyncAt by viewModel.lastSyncAt.collectAsState()
    val savedUrl by viewModel.supabaseUrl.collectAsState()
    val savedKey by viewModel.supabaseAnonKey.collectAsState()

    var name by remember(shopName) { mutableStateOf(shopName) }
    var phoneValue by remember(phone) { mutableStateOf(phone) }
    var supabaseUrl by remember(savedUrl) { mutableStateOf(savedUrl) }
    var supabaseKey by remember(savedKey) { mutableStateOf(savedKey) }

    var showAddEmployee by remember { mutableStateOf(false) }
    var resetPinFor by remember { mutableStateOf<User?>(null) }
    var showClearStep1 by remember { mutableStateOf(false) }
    var showClearStep2 by remember { mutableStateOf(false) }
    var pendingBaseCode by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Text("الإعدادات", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        }

        // ---- Shop data ----
        item {
            SettingsSection(title = "بيانات المحل") {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المحل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = phoneValue,
                    onValueChange = { phoneValue = it },
                    label = { Text("هاتف المحل") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryButton(
                    text = "حفظ بيانات المحل",
                    onClick = { viewModel.saveSettings(name, phoneValue) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // ---- Appearance ----
        item {
            SettingsSection(title = "المظهر") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { viewModel.saveThemeMode(ThemeMode.SYSTEM) },
                        label = { Text("حسب النظام") }
                    )
                    FilterChip(
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { viewModel.saveThemeMode(ThemeMode.LIGHT) },
                        label = { Text("فاتح") }
                    )
                    FilterChip(
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { viewModel.saveThemeMode(ThemeMode.DARK) },
                        label = { Text("داكن") }
                    )
                }
            }
        }

        // ---- Currencies & rates ----
        item {
            SettingsSection(title = "العملات وأسعار الصرف") {
                Text(
                    "العملة الأساسية: ${baseCurrency.nameAr} (${baseCurrency.symbol}). " +
                        "كل المبالغ محفوظة بها، وباقي العملات للعرض والتحويل. " +
                        "سعر الصرف = كم ${baseCurrency.symbol} يساوي واحد من العملة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                currencies.forEach { currency ->
                    var rateText by remember(currency.code, currency.rateMicros) {
                        mutableStateOf(MoneyMath.microsToRateText(currency.rateMicros))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currency.isBase,
                            onClick = {
                                if (!currency.isBase) pendingBaseCode = currency.code
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${currency.nameAr} (${currency.code})",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (currency.isBase) "العملة الأساسية" else "رمزها ${currency.symbol}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (!currency.isBase) {
                            OutlinedTextField(
                                value = rateText,
                                onValueChange = { rateText = it },
                                label = { Text("السعر") },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal
                                ),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    viewModel.saveCurrencyRate(currency.code, rateText)
                                }
                            ) { Text("حفظ") }
                        }
                    }
                }
            }
        }

        // ---- Users & permissions ----
        item {
            SettingsSection(title = "المستخدمون والصلاحيات") {
                users.forEach { user ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.name, fontWeight = FontWeight.Bold)
                            Text(
                                (if (user.role == Roles.MANAGER) "مدير" else "موظف") +
                                    if (user.active) "" else " — معطّل",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (user.active) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MzColors.Danger
                                }
                            )
                        }
                        TextButton(onClick = { resetPinFor = user }) {
                            Text("تغيير PIN")
                        }
                        if (user.id != currentUser?.id) {
                            TextButton(
                                onClick = {
                                    viewModel.setUserActive(user, !user.active)
                                }
                            ) {
                                Text(if (user.active) "تعطيل" else "تفعيل")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showAddEmployee = true },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("إضافة موظف") }
                Text(
                    "الموظف يقدر يبيع ويشوف المنتجات والعملاء ويسجّل دفعات، " +
                        "وما يقدر يفتح التقارير والمصروفات والإعدادات ولا يعدّل الأسعار.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ---- Cloud sync ----
        item {
            SettingsSection(title = "المزامنة السحابية") {
                Text(
                    when {
                        !syncConfigured ->
                            "غير مفعّلة — التطبيق يعمل دون إنترنت وكل البيانات محفوظة على الهاتف."
                        pendingSync > 0 ->
                            "بانتظار المزامنة: $pendingSync تغيير"
                        else -> "متزامن ✓"
                    },
                    fontWeight = FontWeight.Bold
                )
                if (lastSyncAt > 0) {
                    Text(
                        "آخر مزامنة: " + SimpleDateFormat(
                            "yyyy-MM-dd HH:mm", Locale.getDefault()
                        ).format(Date(lastSyncAt)),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                syncStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = supabaseUrl,
                    onValueChange = { supabaseUrl = it },
                    label = { Text("رابط مشروع Supabase") },
                    placeholder = { Text("https://xxxx.supabase.co") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = supabaseKey,
                    onValueChange = { supabaseKey = it },
                    label = { Text("مفتاح anon key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.saveSyncConfig(supabaseUrl, supabaseKey) },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("حفظ بيانات المزامنة") }
                    PrimaryButton(
                        text = if (syncing) "جارٍ المزامنة…" else "مزامنة الآن",
                        onClick = { viewModel.syncNow() },
                        enabled = !syncing,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // ---- Data ----
        item {
            SettingsSection(title = "البيانات") {
                OutlinedButton(
                    onClick = { viewModel.loadDemoData() },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("تحميل بيانات تجريبية (للعرض)") }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showClearStep1 = true },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("مسح كل البيانات (بعد البيع)", color = MzColors.Danger)
                }
                if (lowStock.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "تنبيه: ${lowStock.size} منتجات قاربت على النفاد",
                        color = MzColors.Warning,
                        fontWeight = FontWeight.Bold
                    )
                    lowStock.forEach { product ->
                        Text("• ${product.name} — المتبقي: ${product.stock}")
                    }
                }
            }
        }
    }

    // ---- Add employee dialog ----
    if (showAddEmployee) {
        var empName by remember { mutableStateOf("") }
        var empPin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddEmployee = false },
            title = { Text("إضافة موظف") },
            text = {
                Column {
                    OutlinedTextField(
                        value = empName,
                        onValueChange = { empName = it },
                        label = { Text("اسم الموظف") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = empPin,
                        onValueChange = { if (it.length <= 8) empPin = it },
                        label = { Text("الرقم السري (4-8 أرقام)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    error?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        empName.isBlank() -> error = "اكتب اسم الموظف"
                        !PinHasher.isValidPin(empPin) ->
                            error = "الرقم السري يجب أن يكون 4-8 أرقام"
                        else -> {
                            viewModel.addEmployee(empName, empPin)
                            showAddEmployee = false
                        }
                    }
                }) { Text("إضافة") }
            },
            dismissButton = {
                TextButton(onClick = { showAddEmployee = false }) { Text("إلغاء") }
            }
        )
    }

    // ---- Reset PIN dialog ----
    resetPinFor?.let { user ->
        var newPin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { resetPinFor = null },
            title = { Text("تغيير الرقم السري — ${user.name}") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 8) newPin = it },
                        label = { Text("الرقم السري الجديد (4-8 أرقام)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    error?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (!PinHasher.isValidPin(newPin)) {
                        error = "الرقم السري يجب أن يكون 4-8 أرقام"
                    } else {
                        viewModel.resetPin(user, newPin)
                        resetPinFor = null
                    }
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { resetPinFor = null }) { Text("إلغاء") }
            }
        )
    }

    // ---- Change base currency confirm ----
    pendingBaseCode?.let { code ->
        val target = currencies.firstOrNull { it.code == code }
        AlertDialog(
            onDismissRequest = { pendingBaseCode = null },
            title = { Text("تغيير العملة الأساسية") },
            text = {
                Text(
                    "حتصبح ${target?.nameAr ?: code} هي العملة الأساسية، " +
                        "وحتتعدل أسعار الصرف تلقائياً. المبالغ المحفوظة قبل كده " +
                        "ما حتتحول — الأفضل تغيير العملة الأساسية قبل إدخال أي بيانات. متأكد؟"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setBaseCurrency(code)
                    pendingBaseCode = null
                }) { Text("نعم، غيّر") }
            },
            dismissButton = {
                TextButton(onClick = { pendingBaseCode = null }) { Text("إلغاء") }
            }
        )
    }

    // ---- Clear all: double confirm + manager PIN (spec 4.7) ----
    if (showClearStep1) {
        AlertDialog(
            onDismissRequest = { showClearStep1 = false },
            title = { Text("مسح كل البيانات") },
            text = {
                Text(
                    "سيتم مسح كل المنتجات والمبيعات والعملاء والمصروفات والدفعات نهائياً. " +
                        "تبقى إعدادات المحل والعملات وحسابات المستخدمين كما هي. هل أنت متأكد؟"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearStep1 = false
                    showClearStep2 = true
                }) { Text("متابعة", color = MzColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showClearStep1 = false }) { Text("إلغاء") }
            }
        )
    }
    if (showClearStep2) {
        var pin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showClearStep2 = false },
            title = { Text("تأكيد برقم المدير السري") },
            text = {
                Column {
                    Text("أدخل رقمك السري كمدير لتأكيد المسح النهائي.")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 8) pin = it },
                        label = { Text("الرقم السري") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    error?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (viewModel.verifyManagerPin(pin)) {
                        viewModel.clearAllData()
                        showClearStep2 = false
                    } else {
                        error = "الرقم السري غير صحيح"
                    }
                }) { Text("نعم، امسح كل شيء", color = MzColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showClearStep2 = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                title,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
