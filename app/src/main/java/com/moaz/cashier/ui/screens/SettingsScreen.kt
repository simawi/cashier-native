package com.moaz.cashier.ui.screens

import android.util.Patterns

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
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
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
    var removeEmployeeFor by remember { mutableStateOf<User?>(null) }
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

        // ---- Signed-in account (Firebase) ----
        item {
            SettingsSection(
                title = "حسابي",
                subtitle = "حسابك الحقيقي بالإيميل وكلمة السر",
                icon = Icons.Filled.Email,
                color = MzColors.Primary
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InitialAvatar(currentUser?.name ?: "؟", size = 46.dp)
                    Spacer(modifier = Modifier.size(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            currentUser?.name ?: "",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            viewModel.firebaseEmail ?: currentUser?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(
                                text = if (currentUser?.isManager == true) {
                                    "مدير"
                                } else {
                                    "موظف"
                                },
                                color = MzColors.Primary,
                                icon = Icons.Filled.AdminPanelSettings
                            )
                            StatusPill(
                                text = "إيميل مؤكد",
                                color = MzColors.Success,
                                icon = Icons.Filled.Email
                            )
                        }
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

        // ---- Employees & permissions ----
        item {
            SettingsSection(title = "الموظفون", subtitle = "حسابات حقيقية بالإيميل ينشئها المدير من داخل التطبيق", icon = Icons.Filled.People, color = Color(0xFF2563EB)) {
                users.forEach { user ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InitialAvatar(user.name, size = 46.dp)
                        Spacer(modifier = Modifier.size(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.name, fontWeight = FontWeight.Bold)
                            Text(
                                user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusPill(
                                text = (if (user.role == Roles.MANAGER) "مدير" else "موظف") +
                                    if (user.active) " • مفعّل" else " • موقوف",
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
                        if (user.role == Roles.EMPLOYEE &&
                            user.uid != currentUser?.uid
                        ) {
                            TextButton(
                                onClick = {
                                    viewModel.setUserActive(user, !user.active)
                                }
                            ) {
                                Text(if (user.active) "إيقاف" else "تفعيل")
                            }
                            TextButton(
                                onClick = { removeEmployeeFor = user }
                            ) {
                                Text("إزالة", color = MzColors.Danger)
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
                    Text("إنشاء حساب موظف")
                }
                Text(
                    "الموظف يقدر يبيع ويشوف المنتجات والعملاء ويسجّل دفعات، " +
                        "وما يقدر يفتح التقارير والمصروفات والإعدادات ولا يعدّل الأسعار. " +
                        "نسيان كلمة السر يُستعاد برابط يصل إيميله.",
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

    // ---- Sign-out confirm ----
    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("تسجيل الخروج من الحساب") },
            text = {
                Text(
                    "سيتم تسجيل خروجك من حسابك (${viewModel.firebaseEmail ?: ""}). " +
                        "للدخول مجدداً ستحتاج الإيميل وكلمة السر واتصالاً " +
                        "بالإنترنت. بيانات المحل لن تُمسح. متأكد؟"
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

    // ---- Create employee account dialog ----
    if (showAddEmployee) {
        var empName by remember { mutableStateOf("") }
        var empEmail by remember { mutableStateOf("") }
        var empPassword by remember { mutableStateOf("") }
        var passwordVisible by remember { mutableStateOf(false) }
        var creating by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (!creating) showAddEmployee = false },
            title = { Text("إنشاء حساب موظف") },
            text = {
                Column {
                    OutlinedTextField(
                        value = empName,
                        onValueChange = { empName = it },
                        label = { Text("اسم الموظف") },
                        singleLine = true,
                        enabled = !creating,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = empEmail,
                        onValueChange = { empEmail = it },
                        label = { Text("إيميل الموظف") },
                        placeholder = { Text("name@example.com") },
                        singleLine = true,
                        enabled = !creating,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            autoCorrect = false
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = empPassword,
                        onValueChange = { empPassword = it },
                        label = { Text("كلمة سر مؤقتة (6 أحرف أو أكثر)") },
                        singleLine = true,
                        enabled = !creating,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrect = false
                        ),
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible }
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) {
                                        Icons.Filled.VisibilityOff
                                    } else {
                                        Icons.Filled.Visibility
                                    },
                                    contentDescription = if (passwordVisible) {
                                        "إخفاء كلمة السر"
                                    } else {
                                        "إظهار كلمة السر"
                                    }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "حيصل الموظف رابط تأكيد على إيميله؛ لازم يدوسه أولاً، " +
                            "وبعدها يسجّل الدخول بكلمة السر المؤقتة دي، " +
                            "ويقدر يغيّرها في أي وقت من «نسيت كلمة السر». " +
                            "إنشاء الحساب يحتاج إنترنت.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    error?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            empName.isBlank() -> error = "اكتب اسم الموظف"
                            !Patterns.EMAIL_ADDRESS.matcher(empEmail.trim())
                                .matches() ->
                                error = "صيغة الإيميل غير صحيحة"
                            empPassword.length < 6 ->
                                error = "كلمة السر المؤقتة يجب أن تكون 6 أحرف أو أكثر"
                            else -> {
                                creating = true
                                error = null
                                viewModel.createEmployee(
                                    empName, empEmail, empPassword
                                ) { message ->
                                    creating = false
                                    if (message == null) {
                                        showAddEmployee = false
                                    } else {
                                        error = message
                                    }
                                }
                            }
                        }
                    },
                    enabled = !creating
                ) { Text(if (creating) "جارٍ الإنشاء…" else "إنشاء الحساب") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddEmployee = false },
                    enabled = !creating
                ) { Text("إلغاء") }
            }
        )
    }

    // ---- Remove employee confirm ----
    removeEmployeeFor?.let { user ->
        AlertDialog(
            onDismissRequest = { removeEmployeeFor = null },
            title = { Text("إزالة الموظف — ${user.name}") },
            text = {
                Text(
                    "سيتم فصل حساب ${user.email} عن هذا المحل ولن يقدر " +
                        "يدخل التطبيق على هذا الجهاز. حسابه بالإيميل نفسه " +
                        "لن يُحذف. متأكد؟"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removeEmployee(user)
                    removeEmployeeFor = null
                }) { Text("نعم، إزالة", color = MzColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { removeEmployeeFor = null }) {
                    Text("إلغاء")
                }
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

    // ---- Clear all: double confirm + typed word (spec 4.7) ----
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
        var confirmWord by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showClearStep2 = false },
            title = { Text("تأكيد المسح النهائي") },
            text = {
                Column {
                    Text("اكتب كلمة «حذف» لتأكيد مسح كل البيانات نهائياً.")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirmWord,
                        onValueChange = { confirmWord = it },
                        label = { Text("اكتب: حذف") },
                        singleLine = true,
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
                    if (confirmWord.trim() == "حذف") {
                        viewModel.clearAllData()
                        showClearStep2 = false
                    } else {
                        error = "اكتب كلمة «حذف» بالضبط للتأكيد"
                    }
                }) { Text("نعم، امسح كل شيء", color = MzColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showClearStep2 = false }) {
                    Text("إلغاء")
                }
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
