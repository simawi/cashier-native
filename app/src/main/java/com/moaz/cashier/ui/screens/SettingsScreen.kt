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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.InitialAvatar
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.StatusPill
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
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var resetPinFor by remember { mutableStateOf<User?>(null) }
    var showClearStep1 by remember { mutableStateOf(false) }
    var showClearStep2 by remember { mutableStateOf(false) }
    var pendingBaseCode by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            ScreenHeader(
                title = "الإعدادات",
                subtitle = "بيانات المحل والعملات والصلاحيات والمزامنة",
                trailing = {
                    StatusPill(
                        text = "مدير",
                        color = MzColors.Primary,
                        icon = Icons.Filled.AdminPanelSettings
                    )
                }
            )
        }

        // ---- Owner account (Firebase) ----
        item {
            SettingsSection(
                title = "حساب صاحب المحل",
                subtitle = "حسابك بالإيميل — الدخول اليومي للموظفين بالرقم السري",
                icon = Icons.Filled.Email,
                color = MzColors.Primary
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InitialAvatar(viewModel.firebaseEmail ?: "؟", size = 46.dp)
                    Spacer(modifier = Modifier.size(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            viewModel.firebaseEmail ?: "غير مسجل الدخول",
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        StatusPill(
                            text = "إيميل مؤكد",
                            color = MzColors.Success,
                            icon = Icons.Filled.Email
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showSignOutConfirm = true },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(
                        Icons.Filled.Logout,
                        contentDescription = null,
                        tint = MzColors.Danger
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("تسجيل الخروج من الحساب", color = MzColors.Danger)
                }
                Text(
                    "تسجيل الخروج يطلب الدخول بالإيميل وكلمة السر من جديد. " +
                        "بيانات المحل تبقى محفوظة على الهاتف كما هي.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ---- Shop data ----
        item {
            SettingsSection(title = "بيانات المحل", subtitle = "الاسم ورقم الهاتف الظاهران في الفواتير", icon = Icons.Filled.Store, color = MzColors.Accent) {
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
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Save
                )
            }
        }

        // ---- Appearance ----
        item {
            SettingsSection(title = "المظهر", subtitle = "اختر الوضع المناسب لعينك وجهازك", icon = Icons.Filled.DarkMode, color = Color(0xFF7C3AED)) {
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
            SettingsSection(title = "العملات وأسعار الصرف", subtitle = "العملة الأساسية وأسعار التحويل للعرض", icon = Icons.Filled.CurrencyExchange, color = Color(0xFF0F766E)) {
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
                        InitialAvatar(currency.code, size = 42.dp)
                        Spacer(modifier = Modifier.size(10.dp))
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
            SettingsSection(title = "المستخدمون والصلاحيات", subtitle = "حسابات المدير والموظفين وأرقامهم السرية", icon = Icons.Filled.People, color = Color(0xFF2563EB)) {
                users.forEach { user ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InitialAvatar(user.name, size = 46.dp)
                        Spacer(modifier = Modifier.size(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.name, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusPill(
                                text = (if (user.role == Roles.MANAGER) "مدير" else "موظف") +
                                    if (user.active) " • مفعّل" else " • معطّل",
                                color = if (!user.active) {
                                    MzColors.Danger
                                } else if (user.role == Roles.MANAGER) {
                                    MzColors.Primary
                                } else {
                                    MzColors.Accent
                                },
                                icon = if (user.role == Roles.MANAGER) {
                                    Icons.Filled.AdminPanelSettings
                                } else {
                                    Icons.Filled.People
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
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("إضافة موظف")
                }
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
            SettingsSection(title = "المزامنة السحابية", subtitle = "اختيارية — البيع يعمل دائماً دون إنترنت", icon = Icons.Filled.CloudSync, color = MzColors.Cyan) {
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    color = when {
                        !syncConfigured -> MaterialTheme.colorScheme.surfaceVariant
                        pendingSync > 0 -> MzColors.Warning.copy(alpha = 0.12f)
                        else -> MzColors.Success.copy(alpha = 0.12f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                !syncConfigured -> Icons.Filled.CloudOff
                                pendingSync > 0 -> Icons.Filled.CloudSync
                                else -> Icons.Filled.CloudDone
                            },
                            contentDescription = null,
                            tint = when {
                                !syncConfigured ->
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                pendingSync > 0 -> MzColors.Warning
                                else -> MzColors.Success
                            }
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            when {
                                !syncConfigured ->
                                    "غير مفعّلة — التطبيق يعمل دون إنترنت وكل البيانات محفوظة على الهاتف."
                                pendingSync > 0 ->
                                    "بانتظار المزامنة: $pendingSync تغيير"
                                else -> "متزامن — كل البيانات محدثة"
                            },
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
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
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("حفظ بيانات المزامنة")
                    }
                    PrimaryButton(
                        text = if (syncing) "جارٍ المزامنة…" else "مزامنة الآن",
                        onClick = { viewModel.syncNow() },
                        enabled = !syncing,
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Sync
                    )
                }
            }
        }

        // ---- Data ----
        item {
            SettingsSection(title = "البيانات", subtitle = "بيانات تجريبية للعرض أو بدء نظيف بعد البيع", icon = Icons.Filled.Settings, color = MzColors.Warning) {
                OutlinedButton(
                    onClick = { viewModel.loadDemoData() },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Filled.Store, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("تحميل بيانات تجريبية (للعرض)")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showClearStep1 = true },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(
                        Icons.Filled.DeleteForever,
                        contentDescription = null,
                        tint = MzColors.Danger
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("مسح كل البيانات (بعد البيع)", color = MzColors.Danger)
                }
                if (lowStock.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = MzColors.Warning
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            "تنبيه: ${lowStock.size} منتجات قاربت على النفاد",
                            color = MzColors.Warning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    lowStock.forEach { product ->
                        Text("• ${product.name} — المتبقي: ${product.stock}")
                    }
                }
            }
        }
    }

    // ---- Full sign-out confirm (Firebase + PIN) ----
    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("تسجيل الخروج من الحساب") },
            text = {
                Text(
                    "سيتم تسجيل خروجك من حساب صاحب المحل (${viewModel.firebaseEmail ?: ""}) " +
                        "ومن جلسة الرقم السري الحالية. للدخول مجدداً ستحتاج الإيميل " +
                        "وكلمة السر واتصالاً بالإنترنت. بيانات المحل لن تُمسح. متأكد؟"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSignOutConfirm = false
                    viewModel.firebaseSignOut()
                }) { Text("نعم، سجّل الخروج", color = MzColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("إلغاء")
                }
            }
        )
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
    subtitle: String,
    icon: ImageVector,
    color: Color,
    content: @Composable () -> Unit
) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon = icon, color = color, size = 46.dp, iconSize = 24.dp)
                Spacer(modifier = Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}
