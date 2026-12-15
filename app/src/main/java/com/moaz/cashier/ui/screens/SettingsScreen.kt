package com.moaz.cashier.ui.screens

import com.moaz.cashier.ui.displayName
import com.moaz.cashier.ui.displaySymbol
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trRepo
import com.moaz.cashier.ui.trf

import android.util.Patterns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moaz.cashier.CashierApp
import com.moaz.cashier.data.Expiry
import com.moaz.cashier.data.PromoCode
import com.moaz.cashier.data.Roles
import com.moaz.cashier.data.SettingKeys
import com.moaz.cashier.data.User
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.AdaptiveMaxWidth
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.rememberIsExpanded
import com.moaz.cashier.ui.components.AppTextField
import com.moaz.cashier.ui.components.BusinessTypeSelector
import com.moaz.cashier.ui.components.EmptyState
import com.moaz.cashier.ui.components.ExportChoiceHost
import com.moaz.cashier.ui.components.ExportRequest
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.InitialAvatar
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.SecondaryButton
import com.moaz.cashier.ui.components.SearchField
import com.moaz.cashier.ui.components.ScreenHeader
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.components.readableSemanticColor
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.ui.theme.MzSpacing
import com.moaz.cashier.ui.theme.CardShapeOption
import com.moaz.cashier.ui.theme.DashboardLayout
import com.moaz.cashier.ui.theme.DisplayDensity
import com.moaz.cashier.ui.theme.FontScaleOption
import com.moaz.cashier.ui.theme.IconScaleOption
import com.moaz.cashier.ui.theme.StylePreset
import com.moaz.cashier.ui.theme.ThemeMode
import com.moaz.cashier.ui.theme.presetSwatches
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.TimeZone
import java.util.Date
import java.util.Locale

/** Dark-safe semantic colors: the fixed logo palette is too dark on black. */
@Composable
private fun successColor(): Color =
    readableSemanticColor(MzColors.Success)

@Composable
private fun warningColor(): Color =
    readableSemanticColor(MzColors.Warning)

/** Settings — manager only (spec 4.7). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: CashierViewModel,
    openSyncSignal: Int = 0,
    onOpenSyncConsumed: () -> Unit = {}
) {
    val currentUser by viewModel.currentUser.collectAsState()
    if (currentUser?.isManager != true) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            EmptyState(
                icon = Icons.Filled.Lock,
                title = tr("الإعدادات للمدير فقط"),
                message = tr("هذه الشاشة غير متاحة لحساب الموظف.")
            )
        }
        return
    }

    val shopName by viewModel.shopName.collectAsState()
    val phone by viewModel.shopPhone.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val appearance by viewModel.appearance.collectAsState()
    val currencies by viewModel.currencies.collectAsState()
    val baseCurrency by viewModel.baseCurrency.collectAsState()
    val users by viewModel.users.collectAsState()
    val lowStock by viewModel.lowStockProducts.collectAsState()
    val pendingSync by viewModel.pendingSyncCount.collectAsState()
    val syncing by viewModel.syncing.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val syncEverSucceeded by viewModel.syncEverSucceeded.collectAsState()
    val lastSyncAt by viewModel.lastSyncAt.collectAsState()
    val shopLogoPath by viewModel.shopLogoPath.collectAsState()
    val language by viewModel.language.collectAsState()
    val businessType by viewModel.businessType.collectAsState()
    val businessPreset by viewModel.businessPreset.collectAsState()
    val auditLog by viewModel.auditLog.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsListState = rememberLazyListState()
    // Same repository instance the ViewModel uses (exposed by the
    // Application); v1.9.0 sections call it directly. This whole screen
    // is already manager-only (guard at the top).
    val repository = remember(context) {
        (context.applicationContext as CashierApp).repository
    }
    var pendingRestoreText by remember { mutableStateOf<String?>(null) }
    var exportRequest by remember { mutableStateOf<ExportRequest?>(null) }
    ExportChoiceHost(
        request = exportRequest,
        onDismiss = { exportRequest = null },
        onMessage = viewModel::showMessage
    )
    var auditShown by remember { mutableStateOf(10) }
    var auditExpanded by rememberSaveable { mutableStateOf(false) }
    var auditQuery by rememberSaveable { mutableStateOf("") }
    var auditSelectedId by remember { mutableStateOf<Long?>(null) }
    val restorePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                var tooLarge = false
                val text = try {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val bytes = com.moaz.cashier.ui.components
                            .readBytesCapped(input)
                        if (bytes == null) tooLarge = true
                        bytes?.toString(Charsets.UTF_8)
                    }
                } catch (e: Exception) {
                    null
                }
                kotlinx.coroutines.withContext(
                    kotlinx.coroutines.Dispatchers.Main
                ) {
                    when {
                        text != null -> pendingRestoreText = text
                        tooLarge -> viewModel.showMessage(
                            tr("الملف كبير جداً — الحد الأقصى 25 ميغابايت")
                        )
                        else -> viewModel.showMessage(
                            tr("تعذّرت قراءة ملف النسخة الاحتياطية — اختر ملفاً صالحاً وحاول مجدداً")
                        )
                    }
                }
            }
        }
    }

    var name by remember(shopName) { mutableStateOf(shopName) }
    var phoneValue by remember(phone) { mutableStateOf(phone) }

    var showAddEmployee by rememberSaveable { mutableStateOf(false) }
    var showLinkEmployee by rememberSaveable { mutableStateOf(false) }
    val pendingInvites by viewModel.pendingInvites.collectAsState()
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showResetAppearanceConfirm by remember { mutableStateOf(false) }
    var removeEmployeeFor by remember { mutableStateOf<User?>(null) }
    var showClearStep1 by remember { mutableStateOf(false) }
    var showClearStep2 by remember { mutableStateOf(false) }
    var pendingBaseCode by remember { mutableStateOf<String?>(null) }

    // Adaptive layout (v1.7.0): each section below is a composable lambda
    // with its controls/callbacks unchanged, so Expanded can arrange the
    // same sections in two columns (Expanded only) while Compact/Medium keep one centered
    // column (max 720.dp).
    val useTwoColumns = rememberIsExpanded()

    // Sync pill in the top bar: expand the cloud-sync section (via
    // expandSignal below) and scroll it into view, then consume the
    // signal so returning to Settings does not re-scroll. Item index:
    // single column sync is item 6; two-column it is in item 2.
    LaunchedEffect(openSyncSignal, useTwoColumns) {
        if (openSyncSignal > 0) {
            settingsListState.animateScrollToItem(
                if (useTwoColumns) 2 else 6
            )
            onOpenSyncConsumed()
        }
    }

    val settingsHeader: @Composable () -> Unit = {
            ScreenHeader(
                title = tr("الإعدادات"),
                subtitle = tr("بيانات المحل والعملات والصلاحيات والمزامنة"),
                trailing = {
                    StatusPill(
                        text = tr("مدير"),
                        color = MaterialTheme.colorScheme.primary,
                        icon = Icons.Filled.AdminPanelSettings
                    )
                }
            )
        }

        // ---- Signed-in account (Firebase) ----
    val settingsAccount: @Composable () -> Unit = {
            SettingsSection(
                title = tr("حسابي"), sectionKey = "account",
                subtitle = tr("حسابك الحقيقي بالإيميل وكلمة السر"),
                icon = Icons.Filled.Email,
                color = MaterialTheme.colorScheme.primary
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InitialAvatar(currentUser?.name ?: "؟", size = 40.dp)
                    Spacer(modifier = Modifier.size(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            currentUser?.name ?: "",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            viewModel.firebaseEmail ?: currentUser?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = if (currentUser?.isManager == true) {
                                    tr("مدير")
                                } else {
                                    tr("موظف")
                                },
                                color = MaterialTheme.colorScheme.primary,
                                icon = Icons.Filled.AdminPanelSettings
                            )
                            StatusPill(
                                text = tr("إيميل مؤكد"),
                                color = successColor(),
                                icon = Icons.Filled.Email
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showSignOutConfirm = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(
                        Icons.Filled.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("تسجيل الخروج من الحساب"), color = MaterialTheme.colorScheme.error)
                }
                Text(
                    tr("تسجيل الخروج يطلب الدخول بالإيميل وكلمة السر من جديد. ") +
                        tr("بيانات المحل تبقى محفوظة على الهاتف كما هي."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ---- Shop data ----
    val settingsShop: @Composable () -> Unit = {
            SettingsSection(title = tr("بيانات المحل"), sectionKey = "shop", subtitle = tr("الاسم والهاتف والشعار الظاهرة في الفواتير"), icon = Icons.Filled.Store, color = MzColors.Accent) {
                ShopLogoPicker(
                    logoPath = shopLogoPath,
                    onPicked = { path -> viewModel.saveShopLogoPath(path) },
                    onRemoved = { viewModel.saveShopLogoPath(null) },
                    onError = { message -> viewModel.showMessage(message) }
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr("اسم المحل")) },
                    singleLine = true,
                    isError = name.isBlank(),
                    supportingText = if (name.isBlank()) {
                        { Text(tr("اسم المحل لا يمكن أن يكون فارغاً")) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = phoneValue,
                    onValueChange = { phoneValue = it },
                    label = { Text(tr("هاتف المحل")) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryButton(
                    text = tr("حفظ بيانات المحل"),
                    enabled = name.isNotBlank(),
                    onClick = { viewModel.saveSettings(name, phoneValue) },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Save
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    tr("نوع النشاط"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    tr("يضبط تصنيفات مقترحة وخيارات افتراضية لنشاطك، دون حذف أي بيانات موجودة."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                BusinessTypeSelector(
                    selectedId = businessType.ifBlank {
                        com.moaz.cashier.data.BusinessTypes.GENERAL
                    },
                    onSelect = { viewModel.saveBusinessType(it) }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    trf(
                        "التصنيفات المقترحة: %s",
                        businessPreset.suggestedCategories
                            .joinToString("، ") { tr(it) }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ---- Appearance & language ----
    val settingsAppearance: @Composable () -> Unit = {
            SettingsSection(title = tr("تظبيط الاستايل"), sectionKey = "appearance", subtitle = tr("الاستايل وحجم الخط والأيقونات حسب مزاجك"), icon = Icons.Filled.DarkMode, color = MaterialTheme.colorScheme.primary) {
                Text(
                    tr("استايلات جاهزة"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        StylePreset.TEAL to tr("تركوازي"),
                        StylePreset.ROYAL_BLUE to tr("أزرق ملكي"),
                        StylePreset.PURPLE to tr("بنفسجي"),
                        StylePreset.WARM_ORANGE to tr("برتقالي دافئ"),
                        StylePreset.EMERALD to tr("أخضر زمردي"),
                        StylePreset.BURGUNDY to tr("أحمر عنابي"),
                        StylePreset.GOLD to tr("ذهبي"),
                        StylePreset.DARK to tr("داكن")
                    ).forEach { (preset, label) ->
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = appearance.preset == preset,
                            onClick = { viewModel.saveStylePreset(preset) },
                            leadingIcon = {
                                Row(
                                    horizontalArrangement =
                                        Arrangement.spacedBy(2.dp)
                                ) {
                                    presetSwatches(preset).forEach { swatch ->
                                        Box(
                                            modifier = Modifier.size(10.dp)
                                                .background(
                                                    swatch,
                                                    RoundedCornerShape(3.dp)
                                                )
                                        )
                                    }
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                // Live preview of the chosen style, font and icon size.
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp * appearance.density.factor),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Filled.Store,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("معاينة الاستايل"),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                tr("هكذا سيظهر التطبيق بالاستايل المختار"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(MzRadius.pill),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Text(
                                tr("بيع"),
                                modifier = Modifier.padding(
                                    horizontal = 14.dp, vertical = 7.dp
                                ),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    tr("حجم الخط"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        FontScaleOption.SMALL to tr("صغير"),
                        FontScaleOption.MEDIUM to tr("متوسط"),
                        FontScaleOption.LARGE to tr("كبير")
                    ).forEach { (option, label) ->
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = appearance.fontScale == option,
                            onClick = { viewModel.saveFontScale(option) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    tr("حجم الأيقونات"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        IconScaleOption.SMALL to tr("صغير"),
                        IconScaleOption.MEDIUM to tr("متوسط"),
                        IconScaleOption.LARGE to tr("كبير")
                    ).forEach { (option, label) ->
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = appearance.iconScale == option,
                            onClick = { viewModel.saveIconScale(option) },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    tr("كثافة العرض"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        DisplayDensity.COMPACT to tr("مضغوط"),
                        DisplayDensity.COMFORTABLE to tr("مريح")
                    ).forEach { (option, label) ->
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = appearance.density == option,
                            onClick = { viewModel.saveDisplayDensity(option) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    tr("شكل البطاقات"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        CardShapeOption.ROUNDED to tr("مستديرة"),
                        CardShapeOption.SHARP to tr("حادة")
                    ).forEach { (option, label) ->
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = appearance.cardShape == option,
                            onClick = { viewModel.saveCardShape(option) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    tr("ترتيب الشاشة الرئيسية"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        DashboardLayout.KPI_FIRST to tr("مؤشرات أولاً"),
                        DashboardLayout.SALES_FIRST to tr("مبيعات أولاً"),
                        DashboardLayout.COMPACT to tr("مختصر")
                    ).forEach { (option, label) ->
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = appearance.dashboardLayout == option,
                            onClick = { viewModel.saveDashboardLayout(option) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                // v1.12.3: live mini-preview of the home order, so the
                // effect of each layout button is visible immediately.
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val layoutOrder = when (
                            appearance.dashboardLayout
                        ) {
                            DashboardLayout.KPI_FIRST -> listOf(
                                tr("مؤشرات اليوم"),
                                tr("إجراءات سريعة"),
                                tr("أحدث المبيعات")
                            )
                            DashboardLayout.SALES_FIRST -> listOf(
                                tr("أحدث المبيعات"),
                                tr("إجراءات سريعة"),
                                tr("مؤشرات اليوم")
                            )
                            DashboardLayout.COMPACT -> listOf(
                                tr("إجراءات سريعة"),
                                tr("مؤشرات اليوم"),
                                tr("أحدث المبيعات")
                            )
                        }
                        layoutOrder.forEachIndexed { index, label ->
                            Surface(
                                shape = RoundedCornerShape(MzRadius.pill),
                                color = if (index == 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme
                                        .primaryContainer
                                },
                                contentColor = if (index == 0) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme
                                        .onPrimaryContainer
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    label,
                                    modifier = Modifier.padding(
                                        horizontal = 14.dp,
                                        vertical = 7.dp
                                    ),
                                    style = MaterialTheme.typography
                                        .labelMedium
                                )
                            }
                        }
                        Text(
                            when (appearance.dashboardLayout) {
                                DashboardLayout.KPI_FIRST -> tr(
                                    "المؤشرات في الأعلى ثم الإجراءات والمبيعات"
                                )
                                DashboardLayout.SALES_FIRST -> tr(
                                    "أحدث المبيعات في الأعلى ثم الإجراءات والمؤشرات"
                                )
                                DashboardLayout.COMPACT -> tr(
                                    "بدون رسم بياني وثلاث مبيعات حديثة فقط"
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    tr("المظهر"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { viewModel.saveThemeMode(ThemeMode.SYSTEM) },
                        label = { Text(tr("حسب النظام")) }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { viewModel.saveThemeMode(ThemeMode.LIGHT) },
                        label = { Text(tr("فاتح")) }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { viewModel.saveThemeMode(ThemeMode.DARK) },
                        label = { Text(tr("داكن")) }
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(tr("لغة التطبيق"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(6.dp))
                var showLanguages by remember { mutableStateOf(false) }
                val currentLang = com.moaz.cashier.ui.WorldCatalog.languages.firstOrNull { it.code == language }
                OutlinedButton(onClick = { showLanguages = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(
                        if (language == com.moaz.cashier.ui.AppLanguage.AUTO)
                            tr("تلقائي حسب لغة الجهاز")
                        else (currentLang?.nativeName ?: language) + "  •  " + language.uppercase()
                    )
                }
                Text(tr("العربية والإنجليزية مترجمتان بالكامل. الفرنسية والإسبانية والبرتغالية والألمانية والتركية والأردية والفارسية والهندية والصينية والروسية والأمهرية والسواحيلية مترجمة للواجهة الأساسية، وما لم يُترجم بعد يظهر بالإنجليزية. باقي اللغات تُحفظ مع اتجاه الواجهة حتى تصل ترجمتها."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (showLanguages) {
                    var query by remember { mutableStateOf("") }
                    val filtered = com.moaz.cashier.ui.WorldCatalog.languages.filter {
                        query.isBlank() || it.nativeName.contains(query, true) || it.englishName.contains(query, true) || it.code.contains(query, true)
                    }
                    AlertDialog(onDismissRequest = { showLanguages = false },
                        title = { Text(tr("لغة التطبيق")) },
                        text = { Column {
                            OutlinedTextField(query, { query = it }, label = { Text(tr("ابحث")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                                item {
                                    Row(Modifier.fillMaxWidth().clickable {
                                        viewModel.saveLanguage(com.moaz.cashier.ui.AppLanguage.AUTO)
                                        showLanguages = false
                                    }.padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(
                                            language == com.moaz.cashier.ui.AppLanguage.AUTO,
                                            {
                                                viewModel.saveLanguage(com.moaz.cashier.ui.AppLanguage.AUTO)
                                                showLanguages = false
                                            }
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(tr("تلقائي حسب لغة الجهاز"), fontWeight = FontWeight.Bold)
                                            Text(tr("يتبع لغة الهاتف عند فتح التطبيق"),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                items(filtered.size) { i -> val item = filtered[i]
                                    Row(Modifier.fillMaxWidth().clickable { viewModel.saveLanguage(item.code); showLanguages = false }.padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(language == item.code, { viewModel.saveLanguage(item.code); showLanguages = false })
                                        Column(Modifier.weight(1f)) {
                                            Text(item.nativeName, fontWeight = FontWeight.Bold)
                                            Text(item.englishName + " • " + item.code.uppercase(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        } },
                        confirmButton = { TextButton(onClick = { showLanguages = false }) { Text(tr("إغلاق")) } })
                }
                Spacer(modifier = Modifier.height(16.dp))
                SecondaryButton(
                    text = tr("الإعدادات الافتراضية"),
                    onClick = { showResetAppearanceConfirm = true },
                    icon = Icons.Filled.Restore,
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
            }
        }

        // ---- Currencies & rates ----
    val settingsCurrencies: @Composable () -> Unit = {
            SettingsSection(title = tr("العملات وأسعار الصرف"), sectionKey = "currencies", subtitle = tr("عملة التطبيق للبيع والشراء في كل الأقسام"), icon = Icons.Filled.CurrencyExchange, color = MaterialTheme.colorScheme.tertiary) {
                var showPicker by remember { mutableStateOf(false) }
                Surface(shape = RoundedCornerShape(MzRadius.lg), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        InitialAvatar(baseCurrency.code, size = 44.dp)
                        Spacer(Modifier.size(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(baseCurrency.displayName() + " (" + baseCurrency.code + ")", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tr("عملة التطبيق الحالية — نقطة البيع والسلة والفواتير والمنتجات والتقارير والعملاء"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(baseCurrency.displaySymbol(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(tr("تغيير عملة التطبيق"))
                }
                // Rates for existing non-base currencies, compact
                currencies.filter { !it.isBase }.forEach { currency ->
                    var rateText by remember(currency.code, currency.rateMicros) { mutableStateOf(MoneyMath.formatRateDisplay(currency.rateMicros)) }
                    val initialRate = remember(currency.code, currency.rateMicros) { MoneyMath.formatRateDisplay(currency.rateMicros) }
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(currency.displayName() + " (" + currency.code + ")", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(currency.displaySymbol(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedTextField(rateText, { rateText = it }, label = { Text(tr("السعر")) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                        OutlinedButton(onClick = { viewModel.saveCurrencyRate(currency.code, rateText) },
                            enabled = rateText != initialRate && MoneyMath.rateToMicros(rateText) != null,
                            modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("حفظ")) }
                    }
                }
                if (showPicker) {
                    var query by remember { mutableStateOf("") }
                    var region by remember { mutableStateOf("all") }
                    val filtered = com.moaz.cashier.ui.WorldCatalog.currencies.filter { opt ->
                        (region == "all" || opt.region == region) &&
                        (query.isBlank() || opt.name.contains(query, true) || opt.code.contains(query, true))
                    }
                    AlertDialog(onDismissRequest = { showPicker = false },
                        title = { Text(tr("اختر عملة التطبيق")) },
                        text = { Column {
                            OutlinedTextField(query, { query = it }, label = { Text(tr("ابحث عن عملة")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("all" to tr("الكل"), "arab" to tr("عربية"), "africa" to tr("أفريقية"), "europe" to tr("أوروبية"), "asia" to tr("آسيوية"), "other" to tr("أخرى")).forEach { (key, label) ->
                                    FilterChip(selected = region == key, onClick = { region = key }, label = { Text(label) })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                                items(filtered.size) { i -> val opt = filtered[i]
                                    Row(Modifier.fillMaxWidth().clickable { pendingBaseCode = opt.code; showPicker = false }.padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(baseCurrency.code == opt.code, { pendingBaseCode = opt.code; showPicker = false })
                                        InitialAvatar(opt.code, size = 36.dp)
                                        Spacer(Modifier.size(8.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(opt.name + " (" + opt.code + ")", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(opt.symbol, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        } },
                        confirmButton = { TextButton(onClick = { showPicker = false }) { Text(tr("إغلاق")) } })
                }
            }
        }

        // ---- Employees & permissions ----
    val settingsEmployees: @Composable () -> Unit = {
            SettingsSection(title = tr("الموظفون"), sectionKey = "employees", subtitle = tr("حسابات حقيقية بالإيميل — يدخل الموظف من أي هاتف ويجد المحل"), icon = Icons.Filled.People, color = MaterialTheme.colorScheme.secondary) {
                Text(
                    trf("%s حساب", users.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                users.forEach { user ->
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InitialAvatar(user.name, size = 40.dp)
                        Spacer(modifier = Modifier.size(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                user.name,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusPill(
                                text = (if (user.role == Roles.MANAGER) tr("مدير") else tr("موظف")) +
                                    if (user.active) tr(" • مفعّل") else tr(" • موقوف"),
                                color = if (!user.active) {
                                    MaterialTheme.colorScheme.error
                                } else if (user.role == Roles.MANAGER) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                icon = if (user.role == Roles.MANAGER) {
                                    Icons.Filled.AdminPanelSettings
                                } else {
                                    Icons.Filled.People
                                }
                            )
                        }
                    }
                    // Never offer disable/remove for an employee
                    // mapping that belongs to another shop
                    // (ownerUid set and not this manager): acting
                    // on it would rewrite that shop's cloud
                    // membership. Legacy rows with blank ownerUid
                    // are this shop's own.
                    if (user.role == Roles.EMPLOYEE &&
                        user.uid != currentUser?.uid &&
                        (user.ownerUid.isBlank() ||
                            user.ownerUid == currentUser?.uid)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    viewModel.setUserActive(user, !user.active)
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (user.active) tr("إيقاف") else tr("تفعيل"))
                            }
                            TextButton(
                                onClick = { removeEmployeeFor = user },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(tr("إزالة"), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    }
                }
                if (pendingInvites.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        tr("دعوات ربط بانتظار دخول الموظف:"),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    pendingInvites.forEach { invite ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    invite.name,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    invite.email,
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = {
                                    viewModel.cancelEmployeeInvite(
                                        invite
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    tr("إلغاء الدعوة"),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showAddEmployee = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("إنشاء حساب موظف"))
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showLinkEmployee = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("ربط حساب موجود بالإيميل"))
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.refreshEmployeesFromCloud() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("تحديث قائمة الموظفين من السحابة"))
                }
                Text(
                    tr("يستطيع الموظف البيع وعرض المنتجات والعملاء وتسجيل الدفعات، ") +
                        tr("ولا يستطيع فتح التقارير والمصروفات والإعدادات ولا تعديل الأسعار. ") +
                        tr("نسيان كلمة السر يُستعاد برابط يصل إيميله. ") +
                        tr("يدخل الموظف بحسابه من أي هاتف فيجد المحل تلقائياً، ") +
                        tr("وتتم مزامنة مبيعاته مع المحل. يتطلب ذلك نشر قواعد ") +
                        tr("Firestore الجديدة مرة واحدة (موجودة في ملف README)."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ---- Cloud sync (Firestore, tied to the manager account) ----
    val settingsSync: @Composable () -> Unit = {
            SettingsSection(title = tr("المزامنة السحابية"), sectionKey = "sync", subtitle = tr("نسخة احتياطية تلقائية مرتبطة بحساب المدير — البيع يعمل دائماً دون إنترنت"), icon = Icons.Filled.CloudSync, color = MzColors.Cyan, expandSignal = openSyncSignal) {
                Surface(
                    shape = RoundedCornerShape(MzRadius.md),
                    color = when {
                        syncing -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                        pendingSync > 0 -> warningColor().copy(alpha = 0.12f)
                        syncEverSucceeded -> successColor().copy(alpha = 0.12f)
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                syncing -> Icons.Filled.CloudSync
                                pendingSync > 0 -> Icons.Filled.CloudSync
                                syncEverSucceeded -> Icons.Filled.CloudDone
                                else -> Icons.Filled.CloudOff
                            },
                            contentDescription = null,
                            tint = when {
                                syncing -> MaterialTheme.colorScheme.secondary
                                pendingSync > 0 -> warningColor()
                                syncEverSucceeded -> successColor()
                                else ->
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            when {
                                syncing -> tr("جارٍ المزامنة…")
                                pendingSync > 0 ->
                                    trf(
                                        "بانتظار المزامنة: %s تغيير (يشمل المعزول بعد فشل متكرر إن وجد)",
                                        pendingSync
                                    )
                                syncEverSucceeded ->
                                    tr("متزامن — بيانات المحل محفوظة سحابياً")
                                else ->
                                    tr("المزامنة تتم تلقائياً بحسابك عند توفر الإنترنت")
                            },
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    tr("تُحفظ بيانات المحل سحابياً تحت حساب المدير، فإذا فُقد الهاتف ") +
                        tr("أو استُبدل أمكن استرجاعها بتسجيل الدخول بالبريد الإلكتروني نفسه. ") +
                        tr("الموظفون المرتبطون يزامنون نفس بيانات المحل من هواتفهم. ") +
                        tr("لا يوجد أي رابط أو مفتاح تُدخله — حسابك هو الإعداد كله."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (lastSyncAt > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        tr("آخر مزامنة: ") + SimpleDateFormat(
                            "yyyy-MM-dd HH:mm",
                            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                Locale.forLanguageTag("ar-u-nu-latn")
                            } else {
                                Locale.ENGLISH
                            }
                        ).format(Date(lastSyncAt)),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                syncStatus?.let {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryButton(
                    text = if (syncing) tr("جارٍ المزامنة…") else tr("مزامنة الآن"),
                    onClick = { viewModel.syncNow() },
                    enabled = !syncing,
                    loading = syncing,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Sync
                )
            }
        }


        // ---- Backup & export (v1.6.0) ----
    val settingsBackup: @Composable () -> Unit = {
            SettingsSection(title = tr("النسخ الاحتياطي والتصدير"), sectionKey = "backup", subtitle = tr("احفظ نسخة من بيانات المحل أو صدّرها لملفات Excel"), icon = Icons.Filled.Backup, color = MzColors.Cyan) {
                PrimaryButton(
                    text = tr("تصدير نسخة احتياطية"),
                    onClick = {
                        exportRequest = ExportRequest(
                            title = tr("تصدير نسخة احتياطية"),
                            fileName = "cashier-backup-" +
                                SimpleDateFormat(
                                    "yyyy-MM-dd", Locale.US
                                ).format(Date()) + ".json",
                            mimeType = "application/json",
                            failureMessage = tr("تعذّر إنشاء النسخة الاحتياطية — حاول مجدداً")
                        ) { viewModel.buildBackupJson() }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Backup
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        runCatching {
                            restorePicker.launch(
                                arrayOf("application/json", "*/*")
                            )
                        }.onFailure {
                            viewModel.showMessage(
                                if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                    "تعذّر فتح منتقي الملفات — حاول مجدداً"
                                } else {
                                    "Could not open the file picker — try again"
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("استعادة نسخة احتياطية"), maxLines = 1)
                }
                // Automatic daily backup status (v1.15.2): written
                // to app-private storage when the manager opens the
                // dashboard, newest 3 kept on the phone.
                val lastAutoBackupAt by viewModel.lastAutoBackupAt
                    .collectAsState()
                Text(
                    if (lastAutoBackupAt > 0L) {
                        trf(
                            "النسخ الاحتياطي التلقائي يعمل يومياً — آخر نسخة: %s",
                            SimpleDateFormat(
                                "yyyy-MM-dd HH:mm", Locale.US
                            ).format(Date(lastAutoBackupAt))
                        )
                    } else {
                        tr("النسخ الاحتياطي التلقائي يعمل يومياً عند فتح الرئيسية — لم تُنشأ نسخة بعد")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    tr("الاستعادة تستبدل بيانات المحل الحالية ببيانات النسخة المختارة."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    tr("تنبيه: ملف النسخة الاحتياطية غير مشفّر ويحتوي بيانات المحل كاملة — احفظه في مكان آمن ولا ترسله لأي شخص."),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = warningColor()
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(tr("تصدير لملفات Excel / CSV"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        exportRequest = ExportRequest(
                            title = tr("تصدير المبيعات Excel/CSV"),
                            fileName = "cashier-sales.csv",
                            mimeType = "text/csv"
                        ) { viewModel.buildSalesCsv() }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("تصدير المبيعات Excel/CSV"), maxLines = 1)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        exportRequest = ExportRequest(
                            title = tr("تصدير المنتجات"),
                            fileName = "cashier-products.csv",
                            mimeType = "text/csv"
                        ) { viewModel.buildProductsCsv() }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("تصدير المنتجات"), maxLines = 1)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        exportRequest = ExportRequest(
                            title = tr("تصدير العملاء والديون"),
                            fileName = "cashier-customers.csv",
                            mimeType = "text/csv"
                        ) { viewModel.buildCustomersCsv() }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("تصدير العملاء والديون"), maxLines = 1)
                }
            }
        }

        // ---- Data ----
    val settingsData: @Composable () -> Unit = {
            SettingsSection(title = tr("البيانات"), sectionKey = "data", subtitle = tr("بيانات تجريبية للعرض أو بدء نظيف بعد البيع"), icon = Icons.Filled.Settings, color = warningColor()) {
                OutlinedButton(
                    onClick = { viewModel.loadDemoData() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.Store, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("تحميل بيانات تجريبية (للعرض)"), maxLines = 1)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.removeDemoData() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("حذف البيانات التجريبية فقط"), maxLines = 1)
                }
                Text(
                    tr("حذف البيانات التجريبية يزيل منتجات ومبيعات العرض فقط، ") +
                        tr("وبيانات محلك الحقيقية تبقى كما هي."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showClearStep1 = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(
                        Icons.Filled.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("مسح كل البيانات (بعد البيع)"), color = MaterialTheme.colorScheme.error)
                }
                if (lowStock.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = warningColor()
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            trf("تنبيه: %s منتجات قاربت على النفاد", lowStock.size),
                            color = warningColor(),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    lowStock.forEach { product ->
                        Text(trf("• %s — المتبقي: %s", product.name, product.stock))
                    }
                }
            }
        }


        // ---- Audit log (v1.6.0, compact v1.10.7) ----
    val settingsAudit: @Composable () -> Unit = {
            val filteredAudit = if (auditQuery.isBlank()) auditLog else {
                val q = auditQuery.trim().lowercase()
                auditLog.filter { entry ->
                    auditActionLabel(entry.action).lowercase().contains(q) ||
                        entry.userName.lowercase().contains(q) ||
                        cleanAuditDetails(entry.details).lowercase().contains(q)
                }
            }
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = MzSpacing.md, vertical = MzSpacing.sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { auditExpanded = !auditExpanded }
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBadge(
                        icon = Icons.Filled.History,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 38.dp, iconSize = 20.dp
                    )
                    Spacer(modifier = Modifier.size(MzSpacing.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("سجل التدقيق"),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            if (auditLog.isEmpty()) tr("لا توجد عمليات مسجلة بعد.")
                            else trf(
                                "%s عملية — آخر نشاط %s",
                                auditLog.size,
                                auditRelativeTime(auditLog.first().createdAt)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        if (auditExpanded) Icons.Filled.ExpandLess
                        else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (auditExpanded && auditLog.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(MzSpacing.md))
                    SearchField(
                        value = auditQuery,
                        onValueChange = { auditQuery = it; auditShown = 10 },
                        placeholder = tr("ابحث بالعملية أو المستخدم أو التفاصيل")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (filteredAudit.isEmpty()) {
                        Text(
                            tr("لا نتائج مطابقة"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    filteredAudit.take(auditShown).forEachIndexed { index, entry ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(1.dp)
                                    .background(
                                        MaterialTheme.colorScheme.outlineVariant
                                            .copy(alpha = 0.5f)
                                    )
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { auditSelectedId = entry.id }
                                .heightIn(min = 48.dp)
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            InitialAvatar(entry.userName.ifBlank { "؟" }, size = 32.dp)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                auditActionLabel(entry.action) +
                                    if (entry.userName.isNotBlank())
                                        " • " + entry.userName else "",
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                auditRelativeTime(entry.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 90.dp)
                            )
                        }
                    }
                    if (filteredAudit.size > auditShown) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { auditShown += 10 },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(trf("عرض المزيد (%s متبقي)", filteredAudit.size - auditShown))
                        }
                    }
                }
            }
            auditLog.firstOrNull { it.id == auditSelectedId }?.let { entry ->
                AlertDialog(
                    onDismissRequest = { auditSelectedId = null },
                    title = { Text(auditActionLabel(entry.action)) },
                    text = {
                        Column {
                            if (entry.details.isNotBlank()) {
                                Text(cleanAuditDetails(entry.details))
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            Text(
                                trf("المستخدم: %s", entry.userName),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                trf("الوقت: %s", auditFullTime(entry.createdAt)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { auditSelectedId = null }) {
                            Text(tr("إغلاق"))
                        }
                    }
                )
            }
        }

        // ---- Thermal printers (v1.8.0) ----
    val settingsPrinters: @Composable () -> Unit = {
            val savedConfig by viewModel.printerConfig.collectAsState()
            var draft by remember(savedConfig) { mutableStateOf(savedConfig) }
            // Port kept as text so clearing the field does not snap
            // back to 9100 while typing.
            var portText by remember(savedConfig) {
                mutableStateOf(savedConfig.wifiPort.toString())
            }
            val portValue = portText.toIntOrNull()
            val ipValid = draft.wifiIp.split(".").let { parts ->
                parts.size == 4 && parts.all { part ->
                    part.isNotEmpty() && part.all { it.isDigit() } &&
                        (part.toIntOrNull() ?: -1) in 0..255
                }
            }
            val printerDraftValid = when (draft.connection) {
                com.moaz.cashier.printer.PrinterConnection.NONE -> true
                com.moaz.cashier.printer.PrinterConnection.BLUETOOTH ->
                    draft.bluetoothAddress.isNotBlank()
                com.moaz.cashier.printer.PrinterConnection.WIFI ->
                    ipValid && portValue != null && portValue in 1..65535
                com.moaz.cashier.printer.PrinterConnection.USB ->
                    draft.usbVendorId != 0
            }
            var btDevices by remember {
                mutableStateOf(
                    com.moaz.cashier.printer.ThermalPrinter
                        .pairedBluetoothDevices(context)
                )
            }
            var usbDevices by remember {
                mutableStateOf(
                    com.moaz.cashier.printer.ThermalPrinter.usbDevices(context)
                )
            }
            var btRefreshing by remember { mutableStateOf(false) }
            var usbRefreshing by remember { mutableStateOf(false) }
            var btStatus by remember { mutableStateOf<String?>(null) }
            var usbStatus by remember { mutableStateOf<String?>(null) }
            val printerScope = rememberCoroutineScope()
            fun reportBtRefresh() {
                btDevices = com.moaz.cashier.printer.ThermalPrinter
                    .pairedBluetoothDevices(context)
                btStatus = if (btDevices.isEmpty()) {
                    tr("تم التحديث — لا توجد أجهزة مقترنة")
                } else {
                    trf("تم التحديث — وُجد %s جهاز مقترن", btDevices.size)
                }
                viewModel.showMessage(btStatus!!)
            }
            fun reportUsbRefresh() {
                usbDevices = com.moaz.cashier.printer.ThermalPrinter
                    .usbDevices(context)
                usbStatus = if (usbDevices.isEmpty()) {
                    tr("تم التحديث — لا توجد طابعة USB موصلة")
                } else {
                    trf("تم التحديث — وُجد %s جهاز USB", usbDevices.size)
                }
                viewModel.showMessage(usbStatus!!)
            }
            val btEnableLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                val adapter = com.moaz.cashier.printer.ThermalPrinter
                    .bluetoothAdapter(context)
                if (adapter?.isEnabled == true) {
                    reportBtRefresh()
                } else {
                    btStatus = tr("البلوتوث متوقف — شغّله وحاول مجدداً")
                    viewModel.showMessage(btStatus!!)
                }
            }
            val btPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    val adapter = com.moaz.cashier.printer.ThermalPrinter
                        .bluetoothAdapter(context)
                    when {
                        adapter == null -> {
                            btStatus = tr("هذا الجهاز لا يدعم البلوتوث")
                            viewModel.showMessage(btStatus!!)
                        }
                        !adapter.isEnabled -> runCatching {
                            btEnableLauncher.launch(
                                android.content.Intent(
                                    android.bluetooth.BluetoothAdapter
                                        .ACTION_REQUEST_ENABLE
                                )
                            )
                        }.onFailure {
                            btStatus = if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                "تعذّر فتح إعدادات البلوتوث — شغّله من إعدادات الهاتف وحاول مجدداً"
                            } else {
                                "Could not open Bluetooth settings — turn it on in phone settings and try again"
                            }
                            viewModel.showMessage(btStatus!!)
                        }
                        else -> reportBtRefresh()
                    }
                } else {
                    btStatus = tr(
                        "إذن البلوتوث مرفوض — اسمح للتطبيق بالبلوتوث من إعدادات الهاتف"
                    )
                    viewModel.showMessage(btStatus!!)
                }
            }
            fun refreshBluetooth() {
                if (btRefreshing) return
                btRefreshing = true
                btStatus = tr("جارٍ تحديث قائمة البلوتوث…")
                printerScope.launch {
                    delay(500)
                    btRefreshing = false
                    val adapter = com.moaz.cashier.printer.ThermalPrinter
                        .bluetoothAdapter(context)
                    when {
                        adapter == null -> {
                            btStatus = tr("هذا الجهاز لا يدعم البلوتوث")
                            viewModel.showMessage(btStatus!!)
                        }
                        android.os.Build.VERSION.SDK_INT >=
                            android.os.Build.VERSION_CODES.S &&
                            !com.moaz.cashier.printer.ThermalPrinter
                                .hasBluetoothPermission(context) ->
                            runCatching {
                                btPermissionLauncher.launch(
                                    android.Manifest.permission.BLUETOOTH_CONNECT
                                )
                            }.onFailure {
                                btStatus = if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                    "تعذّر فتح إعدادات البلوتوث — شغّله من إعدادات الهاتف وحاول مجدداً"
                                } else {
                                    "Could not open Bluetooth settings — turn it on in phone settings and try again"
                                }
                                viewModel.showMessage(btStatus!!)
                            }
                        !adapter.isEnabled -> runCatching {
                            btEnableLauncher.launch(
                                android.content.Intent(
                                    android.bluetooth.BluetoothAdapter
                                        .ACTION_REQUEST_ENABLE
                                )
                            )
                        }.onFailure {
                            btStatus = if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                "تعذّر فتح إعدادات البلوتوث — شغّله من إعدادات الهاتف وحاول مجدداً"
                            } else {
                                "Could not open Bluetooth settings — turn it on in phone settings and try again"
                            }
                            viewModel.showMessage(btStatus!!)
                        }
                        else -> reportBtRefresh()
                    }
                }
            }
            fun refreshUsb() {
                if (usbRefreshing) return
                usbRefreshing = true
                usbStatus = tr("جارٍ تحديث قائمة USB…")
                printerScope.launch {
                    delay(500)
                    usbRefreshing = false
                    reportUsbRefresh()
                }
            }
            SettingsSection(
                title = tr("الطابعات"), sectionKey = "printers",
                subtitle = tr("طابعة حرارية بلوتوث أو WiFi أو USB — الفاتورة العربية تتطبع كصورة سليمة"),
                icon = Icons.Filled.Print,
                color = MaterialTheme.colorScheme.primary
            ) {
                // Connection type
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = draft.connection ==
                            com.moaz.cashier.printer.PrinterConnection.NONE,
                        onClick = {
                            draft = draft.copy(
                                connection =
                                    com.moaz.cashier.printer.PrinterConnection.NONE
                            )
                        },
                        label = { Text(tr("بدون")) }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = draft.connection ==
                            com.moaz.cashier.printer.PrinterConnection.BLUETOOTH,
                        onClick = {
                            draft = draft.copy(
                                connection =
                                    com.moaz.cashier.printer.PrinterConnection.BLUETOOTH
                            )
                            refreshBluetooth()
                        },
                        label = { Text(tr("بلوتوث")) }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = draft.connection ==
                            com.moaz.cashier.printer.PrinterConnection.WIFI,
                        onClick = {
                            draft = draft.copy(
                                connection =
                                    com.moaz.cashier.printer.PrinterConnection.WIFI
                            )
                        },
                        label = { Text("WiFi") }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = draft.connection ==
                            com.moaz.cashier.printer.PrinterConnection.USB,
                        onClick = {
                            draft = draft.copy(
                                connection =
                                    com.moaz.cashier.printer.PrinterConnection.USB
                            )
                            refreshUsb()
                        },
                        label = { Text("USB") }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                when (draft.connection) {
                    com.moaz.cashier.printer.PrinterConnection.BLUETOOTH -> {
                        Text(
                            tr("اختر طابعة مقترنة بالهاتف (الاقتران من إعدادات بلوتوث الهاتف أولاً)"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (btDevices.isEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                tr("لا توجد أجهزة مقترنة — اقرن الطابعة من إعدادات الهاتف ثم حدّث القائمة"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = warningColor()
                            )
                        }
                        btDevices.forEach { device ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable {
                                        draft = draft.copy(
                                            bluetoothAddress = device.address,
                                            bluetoothName = device.name
                                        )
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = draft.bluetoothAddress ==
                                        device.address,
                                    onClick = {
                                        draft = draft.copy(
                                            bluetoothAddress = device.address,
                                            bluetoothName = device.name
                                        )
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        device.name,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        device.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { refreshBluetooth() },
                            enabled = !btRefreshing,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            if (btRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                            }
                            Text(
                                if (btRefreshing) {
                                    tr("جارٍ تحديث قائمة البلوتوث…")
                                } else {
                                    tr("تحديث قائمة البلوتوث")
                                }
                            )
                        }
                        btStatus?.let { status ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                status,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                    }
                    com.moaz.cashier.printer.PrinterConnection.WIFI -> {
                        OutlinedTextField(
                            value = draft.wifiIp,
                            onValueChange = {
                                draft = draft.copy(wifiIp = it.trim())
                            },
                            label = { Text(tr("عنوان IP الطابعة")) },
                            placeholder = { Text("192.168.1.100") },
                            singleLine = true,
                            isError = draft.wifiIp.isNotBlank() && !ipValid,
                            supportingText = if (
                                draft.wifiIp.isNotBlank() && !ipValid
                            ) {
                                { Text(tr("عنوان IP غير صحيح")) }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(
                                // Decimal keeps the dot key available.
                                keyboardType = KeyboardType.Decimal,
                                autoCorrect = false,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { value ->
                                portText = value.filter { it.isDigit() }
                                    .take(5)
                                portText.toIntOrNull()?.let { port ->
                                    draft = draft.copy(wifiPort = port)
                                }
                            },
                            label = { Text(tr("المنفذ (غالباً 9100)")) },
                            singleLine = true,
                            isError = portValue == null ||
                                portValue !in 1..65535,
                            supportingText = if (
                                portValue == null || portValue !in 1..65535
                            ) {
                                {
                                    Text(
                                        tr("المنفذ يجب أن يكون بين 1 و65535")
                                    )
                                }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    com.moaz.cashier.printer.PrinterConnection.USB -> {
                        Text(
                            tr("صِل الطابعة بكابل USB (OTG) ثم اخترها"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (usbDevices.isEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                tr("لا توجد طابعة USB موصلة حالياً"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = warningColor()
                            )
                        }
                        usbDevices.forEach { device ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable {
                                        draft = draft.copy(
                                            usbVendorId = device.vendorId,
                                            usbProductId = device.productId,
                                            usbName = device.name
                                        )
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = draft.usbVendorId ==
                                        device.vendorId &&
                                        draft.usbProductId == device.productId,
                                    onClick = {
                                        draft = draft.copy(
                                            usbVendorId = device.vendorId,
                                            usbProductId = device.productId,
                                            usbName = device.name
                                        )
                                    }
                                )
                                Text(
                                    device.name,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { refreshUsb() },
                            enabled = !usbRefreshing,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            if (usbRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                            }
                            Text(
                                if (usbRefreshing) {
                                    tr("جارٍ تحديث قائمة USB…")
                                } else {
                                    tr("تحديث قائمة USB")
                                }
                            )
                        }
                        usbStatus?.let { status ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                status,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                    }
                    com.moaz.cashier.printer.PrinterConnection.NONE -> {
                        Text(
                            tr("ستكون الطباعة عبر نظام أندرويد (اختيار الطابعة من نافذة النظام)"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    tr("عرض الورق"),
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = draft.paperWidthMm == 58,
                        onClick = { draft = draft.copy(paperWidthMm = 58) },
                        label = { Text("58mm") }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = draft.paperWidthMm == 80,
                        onClick = { draft = draft.copy(paperWidthMm = 80) },
                        label = { Text("80mm") }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable {
                            draft = draft.copy(autoPrint = !draft.autoPrint)
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("طباعة تلقائية بعد كل بيع"),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            tr("إذا لم تستجب الطابعة، يكتمل البيع كالمعتاد وتظهر رسالة تنبيه"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = draft.autoPrint,
                        onCheckedChange = {
                            draft = draft.copy(autoPrint = it)
                        }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(MzRadius.sm),
                    color = (if (savedConfig.isConfigured) {
                        successColor()
                    } else {
                        warningColor()
                    }).copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = 12.dp, vertical = 10.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Print,
                            contentDescription = null,
                            tint = if (savedConfig.isConfigured) {
                                successColor()
                            } else {
                                warningColor()
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            if (savedConfig.isConfigured) {
                                tr("طابعة مُعدّة") + ": " +
                                    when (savedConfig.connection) {
                                        com.moaz.cashier.printer
                                            .PrinterConnection.BLUETOOTH ->
                                            savedConfig.bluetoothName
                                        com.moaz.cashier.printer
                                            .PrinterConnection.WIFI ->
                                            savedConfig.wifiIp
                                        com.moaz.cashier.printer
                                            .PrinterConnection.USB ->
                                            savedConfig.usbName
                                        com.moaz.cashier.printer
                                            .PrinterConnection.NONE -> ""
                                    }
                            } else {
                                tr("لا توجد طابعة حرارية مُعدّة")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (draft != savedConfig) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        tr("تغييرات غير محفوظة"),
                        style = MaterialTheme.typography.bodySmall,
                        color = warningColor(),
                        fontWeight = FontWeight.Bold
                    )
                }
                if (!printerDraftValid) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        tr("اختر الطابعة أولاً"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryButton(
                    text = tr("حفظ إعدادات الطابعة"),
                    icon = Icons.Filled.Save,
                    enabled = printerDraftValid,
                    onClick = { viewModel.savePrinterConfig(draft) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.testPrintThermal(context, draft) },
                    enabled = draft.isConfigured && printerDraftValid,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    // The test uses the on-screen draft, saved or
                    // not — say so when it differs from saved.
                    Text(
                        if (draft != savedConfig) {
                            tr("اختبار الاختيارات الحالية قبل الحفظ")
                        } else {
                            tr("اختبار طباعة")
                        },
                        maxLines = 1
                    )
                }
                if (!draft.isConfigured) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        tr("اختر طابعة أولاً لتفعيل اختبار الطباعة"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // ---- Scale barcode (v1.9.0) ----
    val settingsScale: @Composable () -> Unit = {
            val settingsMap by repository.settingsFlow()
                .catch { e ->
                    if (e is CancellationException) throw e
                    viewModel.showMessage(
                        tr("تعذّرت قراءة بيانات المحل")
                    )
                    emit(emptyMap())
                }
                .collectAsState(initial = emptyMap())
            var enabled by remember(settingsMap[SettingKeys.SCALE_ENABLED]) {
                mutableStateOf(settingsMap[SettingKeys.SCALE_ENABLED] == "1")
            }
            var prefixes by remember(settingsMap[SettingKeys.SCALE_PREFIXES]) {
                mutableStateOf(
                    settingsMap[SettingKeys.SCALE_PREFIXES] ?: "20,21,22"
                )
            }
            var codeLength by remember(
                settingsMap[SettingKeys.SCALE_CODE_LENGTH]
            ) {
                mutableStateOf(
                    settingsMap[SettingKeys.SCALE_CODE_LENGTH] ?: "5"
                )
            }
            var valueType by remember(
                settingsMap[SettingKeys.SCALE_VALUE_TYPE]
            ) {
                mutableStateOf(
                    settingsMap[SettingKeys.SCALE_VALUE_TYPE] ?: "weight"
                )
            }
            var decimals by remember(settingsMap[SettingKeys.SCALE_DECIMALS]) {
                mutableStateOf(settingsMap[SettingKeys.SCALE_DECIMALS] ?: "3")
            }
            var scaleError by remember { mutableStateOf<String?>(null) }
            SettingsSection(
                title = tr("باركود الميزان"), sectionKey = "scale",
                subtitle = tr("بيع الأصناف الموزونة بباركود الميزان مباشرة"),
                icon = Icons.Filled.Scale,
                color = warningColor()
            ) {
                Text(
                    tr("يطبع الميزان باركوداً فيه كود الصنف والوزن أو السعر. ") +
                        tr("فعّل هذا الخيار واضبط الأرقام كما هي في ميزانك، ") +
                        tr("وعيّن كل صنف موزون من «يباع بالوزن» في تعديل المنتج، ") +
                        tr("وبعدها يضيف مسح الباركود في الكاشير الصنف بوزنه تلقائياً."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { enabled = !enabled },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("تفعيل باركود الميزان"),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            tr("التعرّف على باركودات الميزان عند المسح في الكاشير"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it }
                    )
                }
                if (enabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = prefixes,
                        onValueChange = { prefixes = it },
                        label = { Text(tr("بادئات الميزان")) },
                        placeholder = { Text("20,21,22") },
                        supportingText = {
                            Text(
                                tr("أول رقمين في باركود الميزان، مفصولة بفاصلة")
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            // Decimal keeps comma/dot keys available.
                            keyboardType = KeyboardType.Decimal,
                            autoCorrect = false,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = codeLength,
                            onValueChange = { value ->
                                codeLength = value.filter { it.isDigit() }
                            },
                            label = { Text(tr("طول كود الصنف")) },
                            supportingText = {
                                Text(tr("عدد أرقام كود الصنف بعد البادئة"))
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = decimals,
                            onValueChange = { value ->
                                decimals = value.filter { it.isDigit() }
                            },
                            label = { Text(tr("الخانات العشرية")) },
                            supportingText = {
                                Text(tr("خانات الكسر في الوزن أو السعر"))
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        tr("القيمة المطبوعة في الباركود"),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = valueType != "price",
                            onClick = { valueType = "weight" },
                            label = { Text(tr("الوزن")) }
                        )
                        FilterChip(
                            shape = RoundedCornerShape(MzRadius.pill),
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = valueType == "price",
                            onClick = { valueType = "price" },
                            label = { Text(tr("السعر")) }
                        )
                    }
                    Text(
                        if (valueType == "price") {
                            tr("الميزان بيطبع السعر النهائي، والكاشير بيحسب الوزن من سعر الكيلو.")
                        } else {
                            tr("الميزان بيطبع الوزن، والكاشير بيحسب السعر من سعر الكيلو.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                scaleError?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryButton(
                    text = tr("حفظ إعدادات الميزان"),
                    icon = Icons.Filled.Save,
                    onClick = {
                        val cleanPrefixes = prefixes.split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        val lengthValue = codeLength.toIntOrNull()
                        val decimalsValue = decimals.toIntOrNull()
                        when {
                            enabled && (cleanPrefixes.isEmpty() ||
                                cleanPrefixes.any { part ->
                                    part.any { ch -> !ch.isDigit() }
                                }) ->
                                scaleError = tr(
                                    "اكتب بادئات الميزان أرقاماً مفصولة بفاصلة، مثال: 20,21,22"
                                )
                            enabled && (lengthValue == null ||
                                lengthValue !in 1..10) ->
                                scaleError = tr(
                                    "طول كود الصنف يجب أن يكون بين 1 و10 أرقام"
                                )
                            enabled && (decimalsValue == null ||
                                decimalsValue !in 0..5) ->
                                scaleError = tr(
                                    "الخانات العشرية يجب أن تكون بين 0 و5"
                                )
                            else -> {
                                scaleError = null
                                scope.launch {
                                  try {
                                    repository.saveSetting(
                                        SettingKeys.SCALE_ENABLED,
                                        if (enabled) "1" else "0"
                                    )
                                    repository.saveSetting(
                                        SettingKeys.SCALE_PREFIXES,
                                        cleanPrefixes.joinToString(",")
                                            .ifBlank { "20,21,22" }
                                    )
                                    repository.saveSetting(
                                        SettingKeys.SCALE_CODE_LENGTH,
                                        (lengthValue ?: 5).toString()
                                    )
                                    repository.saveSetting(
                                        SettingKeys.SCALE_VALUE_TYPE,
                                        if (valueType == "price") {
                                            "price"
                                        } else {
                                            "weight"
                                        }
                                    )
                                    repository.saveSetting(
                                        SettingKeys.SCALE_DECIMALS,
                                        (decimalsValue ?: 3).toString()
                                    )
                                    viewModel.showMessage(
                                        tr("تم حفظ إعدادات الميزان")
                                    )
                                  } catch (e: CancellationException) {
                                    throw e
                                  } catch (e: Exception) {
                                    viewModel.showMessage(
                                        e.message?.takeIf { it.isNotBlank() }
                                            ?.let { trRepo(it) }
                                            ?: tr("تعذّر حفظ إعدادات الميزان — حاول مجدداً")
                                    )
                                  }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // ---- Promo codes (v1.9.0, manager only) ----
    val settingsPromos: @Composable () -> Unit = {
            val promos by repository.observePromos()
                .catch { e ->
                    if (e is CancellationException) throw e
                    viewModel.showMessage(
                        tr("تعذّرت قراءة بيانات المحل")
                    )
                    emit(emptyList())
                }
                .collectAsState(initial = emptyList())
            var editingPromo by remember { mutableStateOf<PromoCode?>(null) }
            var showPromoEditor by remember { mutableStateOf(false) }
            var promoToDelete by remember { mutableStateOf<PromoCode?>(null) }
            SettingsSection(
                title = tr("أكواد العروض"), sectionKey = "promos",
                subtitle = tr("أكواد خصم بنسبة أو مبلغ، بحد أدنى وانتهاء وعدد استخدامات"),
                icon = Icons.Filled.LocalOffer,
                color = MzColors.Accent
            ) {
                if (promos.isEmpty()) {
                    Text(
                        tr("لا توجد أكواد عروض بعد — أنشئ أول كود ليستخدمه الكاشير عند الدفع."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                promos.forEach { promo ->
                    // expiryAt 0 = no expiry (data-layer contract).
                    val expired = promo.expiryAt > 0L &&
                        promo.expiryAt < System.currentTimeMillis()
                    val exhausted = promo.usageLimit > 0 &&
                        promo.usedCount >= promo.usageLimit
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(
                            icon = Icons.Filled.LocalOffer,
                            color = if (promo.active && !expired &&
                                !exhausted
                            ) {
                                successColor()
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            size = 42.dp,
                            iconSize = 21.dp
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    promo.code,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                StatusPill(
                                    text = when {
                                        !promo.active -> tr("موقوف")
                                        expired -> tr("منتهي")
                                        exhausted -> tr("استُنفد")
                                        else -> tr("مفعّل")
                                    },
                                    color = when {
                                        !promo.active ->
                                            MaterialTheme.colorScheme
                                                .onSurfaceVariant
                                        expired || exhausted ->
                                            MaterialTheme.colorScheme.error
                                        else -> successColor()
                                    }
                                )
                            }
                            Text(
                                promoValueLabel(promo, baseCurrency) +
                                    if (promo.minTotalMinor > 0) {
                                        "  •  " + trf(
                                            "حد أدنى %s",
                                            MoneyMath.format(
                                                promo.minTotalMinor,
                                                baseCurrency
                                            )
                                        )
                                    } else {
                                        ""
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                            Text(
                                trf(
                                    "الاستخدام: %s",
                                    if (promo.usageLimit > 0) {
                                        promo.usedCount.toString() + "/" +
                                            promo.usageLimit.toString()
                                    } else {
                                        promo.usedCount.toString() +
                                            " (" + tr("بدون حد") + ")"
                                    }
                                ) + if (promo.expiryAt > 0L) {
                                    "  •  " + trf(
                                        "ينتهي %s",
                                        SimpleDateFormat(
                                            "dd-MM-yyyy", Locale.US
                                        ).format(Date(promo.expiryAt))
                                    )
                                } else {
                                    ""
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                    }
                    // Edit/delete under the details: beside them
                    // the code/value/usage column was squeezed to
                    // a sliver on narrow phones.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = {
                                editingPromo = promo
                                showPromoEditor = true
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = trf(
                                    "تعديل %s", promo.code
                                ),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(
                            onClick = { promoToDelete = promo },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = trf(
                                    "حذف %s", promo.code
                                ),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        editingPromo = null
                        showPromoEditor = true
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(tr("إنشاء كود عرض"))
                }
            }

            if (showPromoEditor) {
                PromoEditorDialog(
                    promo = editingPromo,
                    currency = baseCurrency,
                    onDismiss = { showPromoEditor = false },
                    onSave = { promo ->
                        if (viewModel.isManager()) {
                            scope.launch {
                                try {
                                    // Throws on blank/duplicate code;
                                    // also the active-toggle path.
                                    repository.savePromo(promo)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    viewModel.showMessage(
                                        e.message?.takeIf { it.isNotBlank() }
                                            ?.let { trRepo(it) }
                                            ?: tr("تعذّر حفظ كود العرض — حاول مجدداً")
                                    )
                                    return@launch
                                }
                                viewModel.showMessage(
                                    tr("تم حفظ كود العرض")
                                )
                                viewModel.syncNow(silent = true)
                            }
                        }
                        showPromoEditor = false
                    }
                )
            }
            promoToDelete?.let { promo ->
                AlertDialog(
                    shape = RoundedCornerShape(MzRadius.xl),
                    onDismissRequest = { promoToDelete = null },
                    title = { Text(tr("حذف كود العرض")) },
                    text = {
                        Text(
                            trf(
                                "هل تريد حذف الكود \"%s\" نهائياً؟ لن يستطيع الكاشير استخدامه بعد ذلك.",
                                promo.code
                            )
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                if (viewModel.isManager()) {
                                    scope.launch {
                                        try {
                                            repository.deletePromo(promo)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            viewModel.showMessage(
                                                e.message
                                                    ?.takeIf { it.isNotBlank() }
                                                    ?.let { trRepo(it) }
                                                    ?: tr("تعذّر حذف كود العرض — حاول مجدداً")
                                            )
                                            return@launch
                                        }
                                        viewModel.showMessage(
                                            tr("تم حذف كود العرض")
                                        )
                                        viewModel.syncNow(silent = true)
                                    }
                                }
                                promoToDelete = null
                            }
                        ) {
                            Text(
                                tr("حذف نهائياً"),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { promoToDelete = null }
                        ) { Text(tr("إلغاء")) }
                    }
                )
            }
        }

        // ---- About (discreet developer info) ----
    val settingsLoyalty: @Composable () -> Unit = {
            val loyalty by viewModel.loyaltySettings.collectAsState()
            var loyaltyEnabled by remember(loyalty) {
                mutableStateOf(loyalty.enabled)
            }
            var earnAmountText by remember(loyalty, baseCurrency) {
                mutableStateOf(
                    if (loyalty.earnAmountMinor > 0) {
                        MoneyMath.formatPlain(
                            loyalty.earnAmountMinor,
                            baseCurrency.digits
                        )
                    } else {
                        ""
                    }
                )
            }
            var earnPointsText by remember(loyalty) {
                mutableStateOf(
                    if (loyalty.earnPoints > 0) {
                        loyalty.earnPoints.toString()
                    } else {
                        ""
                    }
                )
            }
            var pointValueText by remember(loyalty, baseCurrency) {
                mutableStateOf(
                    if (loyalty.pointValueMinor > 0) {
                        MoneyMath.formatPlain(
                            loyalty.pointValueMinor,
                            baseCurrency.digits
                        )
                    } else {
                        ""
                    }
                )
            }
            var loyaltyError by remember { mutableStateOf<String?>(null) }
            SettingsSection(
                title = tr("نقاط الولاء"), sectionKey = "loyalty",
                subtitle = tr("يكسب العميل نقاطاً مع كل شراء ويستبدلها خصماً"),
                icon = Icons.Filled.Stars,
                color = MzColors.Accent
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("تفعيل نقاط الولاء"),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            tr("عند الإيقاف لا تُكسب نقاط جديدة ولا تُستبدل، ويبقى رصيد العملاء محفوظاً."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = loyaltyEnabled,
                        onCheckedChange = { loyaltyEnabled = it }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = earnAmountText,
                    onValueChange = { earnAmountText = it },
                    label = {
                        Text(
                            trf(
                                "مبلغ الكسب (%s)",
                                baseCurrency.displayName()
                            )
                        )
                    },
                    placeholder = { Text("100") },
                    singleLine = true,
                    enabled = loyaltyEnabled,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = earnPointsText,
                    onValueChange = { earnPointsText = it },
                    label = { Text(tr("النقاط المكتسبة مقابل المبلغ")) },
                    placeholder = { Text("1") },
                    singleLine = true,
                    enabled = loyaltyEnabled,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = pointValueText,
                    onValueChange = { pointValueText = it },
                    label = {
                        Text(
                            trf(
                                "قيمة النقطة عند الاستبدال (%s)",
                                baseCurrency.displayName()
                            )
                        )
                    },
                    placeholder = { Text("1") },
                    singleLine = true,
                    enabled = loyaltyEnabled,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    tr("مثال: مبلغ كسب 100 ونقاط 1 وقيمة نقطة 1 يعني نقطة لكل 100 من قيمة الفاتورة النهائية، ") +
                        tr("وكل نقطة تساوي 1 خصماً عند الاستبدال. الكسب تناسبي مع التقريب لأسفل، ") +
                        tr("والاستبدال لا يتجاوز رصيد العميل ولا مبلغ الفاتورة، والمرتجعات تخصم النقاط المكتسبة تناسبياً."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                loyaltyError?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryButton(
                    text = tr("حفظ إعدادات نقاط الولاء"),
                    icon = Icons.Filled.Save,
                    onClick = {
                        val earnAmount = MoneyMath.parse(
                            earnAmountText, baseCurrency.digits
                        )
                        val earnPoints = earnPointsText.trim()
                            .toLongOrNull()
                        val pointValue = MoneyMath.parse(
                            pointValueText, baseCurrency.digits
                        )
                        if (loyaltyEnabled &&
                            (earnAmount == null || earnAmount <= 0 ||
                                earnPoints == null || earnPoints <= 0 ||
                                pointValue == null || pointValue <= 0)
                        ) {
                            loyaltyError = tr(
                                "أدخل مبلغ كسب ونقاطاً وقيمة نقطة أكبر من صفر"
                            )
                        } else {
                            loyaltyError = null
                            viewModel.saveLoyaltySettings(
                                enabled = loyaltyEnabled,
                                earnAmountMinor = earnAmount ?: 0L,
                                earnPoints = earnPoints ?: 0L,
                                pointValueMinor = pointValue ?: 0L
                            ) { message -> loyaltyError = message }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

    val settingsAbout: @Composable () -> Unit = {
            SettingsSection(
                title = tr("حول CASHIER"), sectionKey = "about",
                subtitle = tr("الإصدار والدعم ومعلومات المطوّر"),
                icon = Icons.Filled.Info,
                color = MaterialTheme.colorScheme.primary
            ) {
                AboutSection()
            }
        }

    AdaptiveMaxWidth(
        maxWidth = if (useTwoColumns) 1100.dp else 720.dp
    ) {
    LazyColumn(
        state = settingsListState,
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { settingsHeader() }
        if (useTwoColumns) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        settingsAccount()
                        settingsShop()
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        settingsAppearance()
                        settingsCurrencies()
                    }
                }
            }
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        settingsEmployees()
                        settingsSync()
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        settingsBackup()
                        settingsData()
                    }
                }
            }
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        settingsPrinters()
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        settingsAudit()
                    }
                }
            }
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        settingsScale()
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        settingsPromos()
                        settingsLoyalty()
                    }
                }
            }
            item { settingsAbout() }
        } else {
            item { settingsAccount() }
            item { settingsShop() }
            item { settingsAppearance() }
            item { settingsCurrencies() }
            item { settingsEmployees() }
            item { settingsSync() }
            item { settingsBackup() }
            item { settingsData() }
            item { settingsPrinters() }
            item { settingsScale() }
            item { settingsPromos() }
            item { settingsLoyalty() }
            item { settingsAudit() }
            item { settingsAbout() }
        }
    }
    }

    // ---- Reset appearance to defaults confirm (v1.12.4) ----
    if (showResetAppearanceConfirm) {
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { showResetAppearanceConfirm = false },
            title = { Text(tr("الإعدادات الافتراضية")) },
            text = {
                Text(
                    tr("سيعود الاستايل وحجم الخط والأيقونات وكثافة العرض ") +
                        tr("وشكل البطاقات وترتيب الشاشة الرئيسية والمظهر ") +
                        tr("إلى الافتراضي. لغة التطبيق وبيانات المحل لن تتغير. متأكد؟")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetAppearanceConfirm = false
                    viewModel.resetAppearanceToDefaults()
                }) { Text(tr("نعم، إعادة الافتراضي")) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetAppearanceConfirm = false }
                ) { Text(tr("إلغاء")) }
            }
        )
    }

    // ---- Restore backup confirm ----
    pendingRestoreText?.let { text ->
        // Header/counts only; full validation still runs inside
        // the restore before anything is deleted.
        val summary = remember(text) {
            com.moaz.cashier.util.BackupManager.summaryOrNull(text)
        }
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { pendingRestoreText = null },
            title = { Text(tr("استعادة نسخة احتياطية")) },
            text = {
                Column {
                    if (summary != null) {
                        if (summary.shopName.isNotBlank()) {
                            Text(
                                trf("المحل: %s", summary.shopName),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (summary.exportedAt > 0) {
                            Text(
                                tr("تاريخ النسخة: ") +
                                    SimpleDateFormat(
                                        "yyyy-MM-dd HH:mm",
                                        Locale.US
                                    ).format(Date(summary.exportedAt))
                            )
                        }
                        Text(
                            trf(
                                "تحتوي: %s منتج، %s عميل، %s فاتورة، %s مصروف",
                                summary.products, summary.customers,
                                summary.sales, summary.expenses
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    } else {
                        Text(
                            tr("تعذّرت قراءة ملخص هذه النسخة — قد لا تكون ملف نسخة احتياطية صالحاً."),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        tr("تحذير: ستستبدل الاستعادة بيانات المحل الحالية ") +
                            tr("(المنتجات والمبيعات والعملاء والمصروفات) ببيانات النسخة المختارة، ") +
                            tr("ولا يمكن التراجع عنها. هل أنت متأكد؟")
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestoreText = null
                    viewModel.restoreBackupJson(text) {}
                }) { Text(tr("نعم، استعد النسخة"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreText = null }) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }

    // ---- Sign-out confirm ----
    if (showSignOutConfirm) {
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text(tr("تسجيل الخروج من الحساب")) },
            text = {
                Text(
                    trf("سيتم تسجيل خروجك من حسابك (%s). ", viewModel.firebaseEmail ?: "") +
                        tr("للدخول مجدداً ستحتاج الإيميل وكلمة السر واتصالاً ") +
                        tr("بالإنترنت. بيانات المحل لن تُمسح. متأكد؟")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSignOutConfirm = false
                    viewModel.firebaseSignOut()
                }) { Text(tr("نعم، سجّل الخروج"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }

    // ---- Create employee account dialog ----
    if (showAddEmployee) {
        var empName by rememberSaveable { mutableStateOf("") }
        var empEmail by rememberSaveable { mutableStateOf("") }
        var empPassword by remember { mutableStateOf("") }
        var passwordVisible by remember { mutableStateOf(false) }
        var creating by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            modifier = Modifier.imePadding(),
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { if (!creating) showAddEmployee = false },
            title = { Text(tr("إنشاء حساب موظف")) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = empName,
                        onValueChange = { empName = it },
                        label = { Text(tr("اسم الموظف")) },
                        singleLine = true,
                        enabled = !creating,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = empEmail,
                        onValueChange = { empEmail = it },
                        label = { Text(tr("إيميل الموظف")) },
                        placeholder = { Text("name@example.com") },
                        singleLine = true,
                        enabled = !creating,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            autoCorrect = false,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = empPassword,
                        onValueChange = { empPassword = it },
                        label = { Text(tr("كلمة سر مؤقتة (6 أحرف أو أكثر)")) },
                        singleLine = true,
                        enabled = !creating,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrect = false,
                            imeAction = ImeAction.Done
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
                                        tr("إخفاء كلمة السر")
                                    } else {
                                        tr("إظهار كلمة السر")
                                    }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        tr("سيصل الموظف رابط تأكيد على بريده الإلكتروني؛ يجب أن يضغطه أولاً، ") +
                            tr("ثم يسجّل الدخول بكلمة السر المؤقتة هذه، ") +
                            tr("ويستطيع تغييرها في أي وقت من «نسيت كلمة السر». ") +
                            tr("إنشاء الحساب يحتاج إنترنت."),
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
                            empName.isBlank() -> error = tr("اكتب اسم الموظف")
                            !Patterns.EMAIL_ADDRESS.matcher(empEmail.trim())
                                .matches() ->
                                error = tr("صيغة الإيميل غير صحيحة")
                            empPassword.length < 6 ->
                                error = tr("كلمة السر المؤقتة يجب أن تكون 6 أحرف أو أكثر")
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
                ) { Text(if (creating) tr("جارٍ الإنشاء…") else tr("إنشاء الحساب")) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddEmployee = false },
                    enabled = !creating
                ) { Text(tr("إلغاء")) }
            }
        )
    }

    // ---- Link existing employee account dialog ----
    if (showLinkEmployee) {
        var linkName by rememberSaveable { mutableStateOf("") }
        var linkEmail by rememberSaveable { mutableStateOf("") }
        var linking by remember { mutableStateOf(false) }
        var linkError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            modifier = Modifier.imePadding(),
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { if (!linking) showLinkEmployee = false },
            title = { Text(tr("ربط حساب موجود")) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        tr("إن كان للموظف حساب مسجل مسبقاً، اربط إيميله هنا. ") +
                            tr("عند تسجيل دخوله بهذا الإيميل من أي هاتف سيجد المحل ") +
                            tr("تلقائياً بصلاحية موظف. لا حاجة لكلمة سر جديدة."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = linkName,
                        onValueChange = { linkName = it },
                        label = { Text(tr("اسم الموظف")) },
                        singleLine = true,
                        enabled = !linking,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = linkEmail,
                        onValueChange = { linkEmail = it },
                        label = { Text(tr("إيميل الموظف")) },
                        placeholder = { Text("name@example.com") },
                        singleLine = true,
                        enabled = !linking,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            autoCorrect = false,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    linkError?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            linkName.isBlank() ->
                                linkError = tr("اكتب اسم الموظف")
                            !Patterns.EMAIL_ADDRESS
                                .matcher(linkEmail.trim()).matches() ->
                                linkError = tr("صيغة الإيميل غير صحيحة")
                            else -> {
                                linking = true
                                linkError = null
                                viewModel.linkExistingEmployee(
                                    linkName, linkEmail
                                ) { message ->
                                    linking = false
                                    if (message == null) {
                                        showLinkEmployee = false
                                    } else {
                                        linkError = message
                                    }
                                }
                            }
                        }
                    },
                    enabled = !linking
                ) {
                    Text(
                        if (linking) tr("جارٍ الربط…")
                        else tr("ربط الحساب")
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLinkEmployee = false },
                    enabled = !linking
                ) { Text(tr("إلغاء")) }
            }
        )
    }

    // ---- Remove employee confirm ----
    removeEmployeeFor?.let { user ->
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { removeEmployeeFor = null },
            title = { Text(trf("إزالة الموظف — %s", user.name)) },
            text = {
                Text(
                    trf("سيتم فصل حساب %s عن هذا المحل ولن يستطيع ", user.email) +
                        tr("الدخول من أي هاتف بعد تحققه التالي عبر الإنترنت. ") +
                        tr("حسابه بالإيميل نفسه لن يُحذف. هل أنت متأكد؟")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removeEmployee(user)
                    removeEmployeeFor = null
                }) { Text(tr("نعم، إزالة"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { removeEmployeeFor = null }) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }

    // ---- Change base currency confirm ----
    pendingBaseCode?.let { code ->
        val target = currencies.firstOrNull { it.code == code }
        val catalogTarget = com.moaz.cashier.ui.WorldCatalog.currencies.firstOrNull { it.code == code }
        // A catalog currency has no real rate yet (it used to be
        // added at a fake 1:1, corrupting every rebased rate).
        // It may only become base after the manager enters its
        // real rate against the current base currency. An
        // existing non-base row still sitting at exactly 1:1 is
        // treated the same way.
        val needsRate = (catalogTarget != null && target == null) ||
            (target != null && !target.isBase &&
                target.rateMicros == MoneyMath.RATE_SCALE)
        val targetDigits = target?.digits ?: catalogTarget?.digits ?: 2
        var rateText by remember(code) { mutableStateOf("") }
        val rateMicros = MoneyMath.rateToMicros(rateText)
        AlertDialog(
            modifier = Modifier.imePadding(),
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { pendingBaseCode = null },
            title = { Text(tr("تغيير العملة الأساسية")) },
            text = {
                Column {
                    Text(
                        trf(
                            "ستصبح %s هي العملة الأساسية، وستُعاد حساب أسعار بقية العملات مقابلها من أسعارها الحالية. المبالغ المحفوظة سابقاً لن تتحول — يُفضّل تغيير العملة الأساسية قبل إدخال أي بيانات.",
                            target?.displayName()
                                ?: catalogTarget?.name ?: code
                        )
                    )
                    if (targetDigits != baseCurrency.digits) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            trf(
                                "تنبيه خانات الكسر: %s لها %s خانة كسر مقابل %s في %s — المبالغ المحفوظة ستُقرأ بخانات العملة الجديدة دون أي تحويل.",
                                code, targetDigits,
                                baseCurrency.digits, baseCurrency.code
                            ),
                            color = warningColor(),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (needsRate) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            tr("هذه العملة ليس لها سعر صرف حقيقي بعد، ولن تُبدَّل بسعر وهمي 1:1. أدخل سعرها الحقيقي مقابل العملة الأساسية الحالية:")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = {
                                Text(
                                    trf(
                                        "كم %s يساوي 1 %s؟",
                                        baseCurrency.code, code
                                    )
                                )
                            },
                            singleLine = true,
                            isError = rateText.isNotBlank() &&
                                rateMicros == null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingBaseCode = null
                        if (!needsRate && target != null) {
                            viewModel.setBaseCurrency(code)
                        } else if (rateMicros != null) {
                            // Save the currency with its real rate
                            // first, then rebase onto it.
                            scope.launch {
                                try {
                                    val row = if (target != null) {
                                        com.moaz.cashier.data
                                            .CurrencyRate.fromInfo(
                                                target.copy(
                                                    rateMicros =
                                                        rateMicros
                                                ),
                                                currencies.indexOfFirst {
                                                    it.code == code
                                                }.coerceAtLeast(0)
                                            )
                                    } else if (catalogTarget != null) {
                                        com.moaz.cashier.data
                                            .CurrencyRate(
                                                catalogTarget.code,
                                                catalogTarget.nameAr,
                                                catalogTarget.symbolAr,
                                                catalogTarget.digits
                                                    .coerceIn(0, 3),
                                                rateMicros,
                                                false,
                                                currencies.size
                                            )
                                    } else {
                                        return@launch
                                    }
                                    repository.saveCurrency(row)
                                    repository.setBaseCurrency(code)
                                    viewModel.showMessage(
                                        tr("تم تغيير العملة الأساسية")
                                    )
                                    viewModel.syncNow(silent = true)
                                } catch (e: Exception) {
                                    viewModel.showMessage(
                                        tr("تعذّر تغيير العملة الأساسية — حاول مجدداً")
                                    )
                                }
                            }
                        }
                    },
                    enabled = !needsRate || rateMicros != null
                ) { Text(tr("نعم، غيّر")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingBaseCode = null }) { Text(tr("إلغاء")) }
            }
        )
    }

    // ---- Clear all: double confirm + typed word (spec 4.7) ----
    if (showClearStep1) {
        AlertDialog(
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { showClearStep1 = false },
            title = { Text(tr("مسح كل البيانات")) },
            text = {
                Text(
                    tr("سيتم مسح كل المنتجات والمبيعات والعملاء والمصروفات والدفعات نهائياً، ") +
                        tr("ومسح قيود المحاسبة اليدوية ووحداتها (الأصول والرواتب والضرائب والموازنات والزكاة). ") +
                        tr("يبقى سجل التدقيق كما هو، وتبقى إعدادات المحل والعملات وحسابات المستخدمين. هل أنت متأكد؟")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearStep1 = false
                    showClearStep2 = true
                }) { Text(tr("متابعة"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearStep1 = false }) { Text(tr("إلغاء")) }
            }
        )
    }
    if (showClearStep2) {
        var confirmWord by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            modifier = Modifier.imePadding(),
            shape = RoundedCornerShape(MzRadius.xl),
            onDismissRequest = { showClearStep2 = false },
            title = { Text(tr("تأكيد المسح النهائي")) },
            text = {
                Column {
                    Text(
                        if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                            "اكتب كلمة «حذف» أو DELETE لتأكيد مسح كل البيانات نهائياً."
                        } else {
                            "Type DELETE or «حذف» to confirm permanently deleting all data."
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirmWord,
                        onValueChange = { confirmWord = it },
                        label = {
                            Text(
                                if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                    "اكتب: حذف أو DELETE"
                                } else {
                                    "Type: DELETE or حذف"
                                }
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            autoCorrect = false,
                            imeAction = ImeAction.Done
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
                    val typedWord = confirmWord.trim()
                    if (typedWord == "حذف" ||
                        typedWord.equals("DELETE", ignoreCase = true)
                    ) {
                        showClearStep2 = false
                        // Accounting now syncs: queue empty
                        // accounting documents first so the cloud
                        // copy is overwritten and a later pull
                        // cannot resurrect the cleared journal/
                        // modules (clearAllData deletes the local
                        // rows but queues no settings delete).
                        scope.launch {
                            try {
                                repository.saveSetting(
                                    SettingKeys.ACCOUNTING_JOURNAL, ""
                                )
                                repository.saveSetting(
                                    SettingKeys.ACCOUNTING_MODULES, ""
                                )
                            } catch (e: Exception) {
                                // Local clear still proceeds; the
                                // cloud copy is overwritten on the
                                // next accounting save/sync.
                            }
                            viewModel.clearAllData()
                        }
                    } else {
                        error =
                            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                "اكتب كلمة «حذف» أو DELETE بالضبط للتأكيد"
                            } else {
                                "Type DELETE or «حذف» exactly to confirm"
                            }
                    }
                }) { Text(tr("نعم، امسح كل شيء"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearStep2 = false }) {
                    Text(tr("إلغاء"))
                }
            }
        )
    }
}


/** Old cash-movement details stored raw "in"/"out" — show Arabic (v1.10.7). */
private fun cleanAuditDetails(details: String): String = when {
    details.startsWith("in ") -> tr("إيداع") + details.removePrefix("in")
    details.startsWith("out ") -> tr("سحب") + details.removePrefix("out")
    else -> details
}

private fun auditLocale(): Locale =
    if (com.moaz.cashier.ui.AppLanguage.isArabic)
        Locale.forLanguageTag("ar-u-nu-latn") else Locale.ENGLISH

/** Short relative time for compact audit rows (v1.10.7). */
private fun auditRelativeTime(createdAt: Long): String {
    val diffMin = (System.currentTimeMillis() - createdAt) / 60_000L
    return when {
        diffMin < 1 -> tr("الآن")
        diffMin < 60 -> trf("قبل %s دقيقة", diffMin)
        diffMin < 60 * 24 -> trf("قبل %s ساعة", diffMin / 60)
        diffMin < 60 * 24 * 7 -> trf("قبل %s يوم", diffMin / (60 * 24))
        else -> SimpleDateFormat("yyyy-MM-dd", auditLocale())
            .format(Date(createdAt))
    }
}

private fun auditFullTime(createdAt: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", auditLocale()).format(Date(createdAt))

/** Arabic label for an audit action key (v1.6.0). */
private fun auditActionLabel(action: String): String = when (action) {
    "SALE_RETURN" -> tr("مرتجع")
    "SALE_VOID" -> tr("إلغاء فاتورة")
    "PRODUCT_SAVE" -> tr("حفظ منتج/سعر")
    "PRODUCT_DELETE" -> tr("حذف منتج")
    "CUSTOMER_DELETE" -> tr("حذف عميل")
    "CUSTOMER_EDIT" -> tr("تعديل عميل")
    "DEBT_PAYMENT" -> tr("دفعة دين")
    "EXPENSE_DELETE" -> tr("حذف مصروف")
    "SHIFT_OPEN" -> tr("فتح وردية")
    "SHIFT_CLOSE" -> tr("إغلاق وردية")
    "CASH_MOVEMENT" -> tr("حركة كاش")
    "EMPLOYEE_CREATE" -> tr("إنشاء موظف")
    "EMPLOYEE_DISABLE" -> tr("إيقاف موظف")
    "EMPLOYEE_ENABLE" -> tr("تفعيل موظف")
    "EMPLOYEE_REMOVE" -> tr("إزالة موظف")
    "EMPLOYEE_LINK" -> tr("ربط حساب موظف")
    "STOCKTAKE_SAVE" -> tr("حفظ جرد")
    "STOCKTAKE_APPLY" -> tr("اعتماد جرد")
    "LOYALTY_EARN" -> tr("كسب نقاط ولاء")
    "LOYALTY_REDEEM" -> tr("استبدال نقاط ولاء")
    "LOYALTY_RETURN" -> tr("تسوية نقاط ولاء")
    "LOYALTY_SETTINGS" -> tr("إعدادات نقاط الولاء")
    "CLEAR_DATA" -> tr("مسح البيانات")
    "BACKUP_EXPORT" -> tr("تصدير نسخة احتياطية")
    "BACKUP_RESTORE" -> tr("استعادة نسخة احتياطية")
    "DEMO_DATA" -> tr("بيانات تجريبية")
    else -> action
}

/**
 * Settings list row (v1.11.1): white rounded row with a small teal
 * icon, title and chevron, exactly like the owner's reference.
 * Tapping expands the section in place; every control inside is the
 * same as before, only hidden until opened so Settings reads as a
 * clean list instead of one long page of open cards.
 */
@Composable
private fun SettingsSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    expandSignal: Int = 0,
    // Stable identity for the collapsed/expanded state: never the
    // translated title, so switching language keeps sections as
    // the manager left them.
    sectionKey: String = "section",
    content: @Composable () -> Unit
) {
    var expanded by rememberSaveable(sectionKey) {
        mutableStateOf(false)
    }
    // External open request (top-bar sync pill): expand in place.
    // Consuming the signal (back to 0) never collapses the section.
    LaunchedEffect(expandSignal) {
        if (expandSignal > 0) expanded = true
    }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = MzSpacing.md,
            vertical = MzSpacing.sm
        )
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(icon = icon, color = color, size = 38.dp, iconSize = 20.dp)
                Spacer(modifier = Modifier.size(MzSpacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.size(MzSpacing.sm))
                Icon(
                    if (expanded) Icons.Filled.ExpandLess
                    else Icons.Filled.ExpandMore,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (expanded) {
                Spacer(modifier = Modifier.height(MzSpacing.md))
                content()
                Spacer(modifier = Modifier.height(MzSpacing.sm))
            }
        }
    }
}

/**
 * Shop logo picker (v1.5.0, fixed v1.10.1): the owner picks his own
 * logo image; it is copied into internal storage exactly as chosen
 * (no redesign) and shown immediately here, in the top app bar, on
 * the dashboard and on printed invoices. A failed pick now shows a
 * clear error instead of silently doing nothing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShopLogoPicker(
    logoPath: String?,
    onPicked: (String) -> Unit,
    onRemoved: () -> Unit,
    onError: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Immediate local preview: updated the moment a pick succeeds,
    // without waiting for the settings flow to round-trip.
    var localPath by remember(logoPath) { mutableStateOf(logoPath) }
    var saving by remember { mutableStateOf(false) }
    val hasLogo = com.moaz.cashier.ui.components
        .rememberHasShopLogo(localPath)
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts
            .GetContent()
    ) { uri ->
        if (uri != null) {
            saving = true
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val path = com.moaz.cashier.data.ShopLogoStore
                    .saveLogo(context, uri)
                kotlinx.coroutines.withContext(
                    kotlinx.coroutines.Dispatchers.Main
                ) {
                    saving = false
                    if (path != null) {
                        localPath = path
                        onPicked(path)
                    } else {
                        onError(
                            tr(
                                "تعذّر قراءة هذه الصورة كشعار — " +
                                    "اختر صورة JPG أو PNG وحاول مجدداً"
                            )
                        )
                    }
                }
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(MzRadius.md),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(72.dp)
        ) {
            if (hasLogo) {
                com.moaz.cashier.ui.components.ShopLogoImage(
                    logoPath = localPath,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Store,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(tr("شعار المحل"), fontWeight = FontWeight.Bold)
            Text(
                if (hasLogo) {
                    tr("يظهر أعلى التطبيق وفي الرئيسية والفواتير")
                } else {
                    tr("أضف شعار محلك ليظهر في الفواتير")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            picker.launch("image/*")
                        }.onFailure {
                            onError(
                                if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                    "تعذّر فتح منتقي الصور — حاول مجدداً"
                                } else {
                                    "Could not open the image picker — try again"
                                }
                            )
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        when {
                            saving -> tr("جارٍ حفظ الشعار…")
                            hasLogo -> tr("تغيير الشعار")
                            else -> tr("اختيار شعار")
                        },
                        maxLines = 1
                    )
                }
                if (hasLogo) {
                    TextButton(
                        onClick = {
                            com.moaz.cashier.data.ShopLogoStore
                                .deleteAllLogos(context)
                            localPath = null
                            onRemoved()
                        },
                        enabled = !saving,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            tr("إزالة"),
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}


private fun openSupportLink(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(
            android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(url)
            )
        )
    }.onFailure {
        android.widget.Toast.makeText(
            context,
            if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                "تعذّر فتح الرابط — لا يوجد تطبيق متاح لفتحه"
            } else {
                "Could not open the link — no app is available to open it"
            },
            android.widget.Toast.LENGTH_LONG
        ).show()
    }
}

/** Discreet developer info at the very bottom of Settings. */
@Composable
private fun AboutSection() {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "CASHIER by MZ",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        val versionName = remember(context) {
            try {
                context.packageManager
                    .getPackageInfo(context.packageName, 0)
                    .versionName ?: ""
            } catch (e: Exception) {
                ""
            }
        }
        Text(
            trf("الإصدار %s — تطوير MZ", versionName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // Last crash report (v1.10.14): shown only when a crash was
        // recorded, so the owner can copy/share it for diagnosis.
        var crashReport by remember {
            mutableStateOf(com.moaz.cashier.util.CrashLog.read(context))
        }
        var showCrash by remember { mutableStateOf(false) }
        var crashShareError by remember { mutableStateOf<String?>(null) }
        if (crashReport != null) {
            TextButton(onClick = { showCrash = true }) {
                Text(
                    tr("آخر خطأ — اضغط للعرض والإرسال"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        if (showCrash && crashReport != null) {
            val report = crashReport!!
            val clipboard =
                androidx.compose.ui.platform.LocalClipboardManager.current
            AlertDialog(
                onDismissRequest = { showCrash = false },
                title = { Text(tr("آخر خطأ")) },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 400.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            report,
                            style = MaterialTheme.typography.bodySmall
                        )
                        // Copy/clear live here, not in the button
                        // row: four actions clipped on narrow
                        // screens.
                        TextButton(
                            onClick = {
                                clipboard.setText(
                                    androidx.compose.ui.text
                                        .AnnotatedString(report)
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                        ) {
                            Text(tr("نسخ"))
                        }
                        TextButton(
                            onClick = {
                                com.moaz.cashier.util.CrashLog
                                    .clear(context)
                                crashReport = null
                                showCrash = false
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                        ) {
                            Text(tr("حذف السجل"))
                        }
                        crashShareError?.let { shareError ->
                            Text(
                                shareError,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        crashShareError = null
                        runCatching {
                            val send = android.content.Intent(
                                android.content.Intent.ACTION_SEND
                            ).apply {
                                type = "text/plain"
                                putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    report
                                )
                            }
                            context.startActivity(
                                android.content.Intent.createChooser(
                                    send, tr("آخر خطأ")
                                )
                            )
                        }.onFailure {
                            // No share target; copy still works.
                            crashShareError =
                                if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                                    "تعذّرت المشاركة — لا يوجد تطبيق متاح، انسخ السجل بدلاً من ذلك"
                                } else {
                                    "Could not share — no app is available, copy the report instead"
                                }
                        }
                    }) { Text(tr("مشاركة")) }
                },
                dismissButton = {
                    TextButton(onClick = { showCrash = false }) {
                        Text(tr("إغلاق"))
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // WhatsApp support (v1.10.23)
            IconButton(onClick = { openSupportLink(context, "https://wa.me/249999699906") }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Chat, contentDescription = tr("دعم واتساب"), tint = Color(0xFF25D366), modifier = Modifier.size(22.dp))
            }
            IconButton(onClick = { openSupportLink(context, "https://t.me/Mzth3Bot") }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Send, contentDescription = tr("دعم تيليجرام"), tint = Color(0xFF229ED9), modifier = Modifier.size(22.dp))
            }
            IconButton(onClick = { openSupportLink(context, "mailto:moazth3.0@gmail.com") }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Email, contentDescription = tr("دعم بالبريد الإلكتروني"))
            }
        }
        Text("+249999699906", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("moazth3.0@gmail.com", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------
// v1.9.0: promo code editor
// ---------------------------------------------------------------------------

/** Human label for a promo value: "خصم 10%" or "خصم 500 ج.س". */
private fun promoValueLabel(
    promo: PromoCode,
    currency: com.moaz.cashier.money.CurrencyInfo
): String {
    return if (promo.type == "percent") {
        trf(
            "خصم %s%%",
            MoneyMath.formatPlain(promo.value, 2)
        )
    } else {
        trf("خصم %s", MoneyMath.format(promo.value, currency))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromoEditorDialog(
    promo: PromoCode?,
    currency: com.moaz.cashier.money.CurrencyInfo,
    onDismiss: () -> Unit,
    onSave: (PromoCode) -> Unit
) {
    var code by rememberSaveable(promo?.id) { mutableStateOf(promo?.code ?: "") }
    var type by rememberSaveable(promo?.id) {
        mutableStateOf(promo?.type ?: "percent")
    }
    var valueText by rememberSaveable(promo?.id) {
        mutableStateOf(
            promo?.let {
                if (it.type == "percent") {
                    MoneyMath.formatPlain(it.value, 2)
                } else {
                    MoneyMath.formatPlain(it.value, currency.digits)
                }
            } ?: ""
        )
    }
    var minTotalText by rememberSaveable(promo?.id) {
        mutableStateOf(
            promo?.takeIf { it.minTotalMinor > 0 }?.let {
                MoneyMath.formatPlain(it.minTotalMinor, currency.digits)
            } ?: ""
        )
    }
    var hasExpiry by rememberSaveable(promo?.id) {
        mutableStateOf((promo?.expiryAt ?: 0L) > 0L)
    }
    var expiryText by rememberSaveable(promo?.id) {
        mutableStateOf(
            promo?.expiryAt?.takeIf { it > 0L }?.let {
                // Day-month-year, matching product expiry.
                SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(it))
            } ?: ""
        )
    }
    var usageLimitText by rememberSaveable(promo?.id) {
        mutableStateOf(
            promo?.takeIf { it.usageLimit > 0 }?.usageLimit?.toString() ?: ""
        )
    }
    var active by rememberSaveable(promo?.id) { mutableStateOf(promo?.active ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        modifier = Modifier.imePadding(),
        shape = RoundedCornerShape(MzRadius.xl),
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (promo == null) tr("إنشاء كود عرض")
                else tr("تعديل كود العرض")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = tr("الكود"),
                    placeholder = tr("مثال: RAMADAN10"),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrect = false,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(tr("نوع الخصم"), fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = type != "fixed",
                        onClick = { type = "percent" },
                        label = { Text(tr("نسبة مئوية")) }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = type == "fixed",
                        onClick = { type = "fixed" },
                        label = { Text(tr("مبلغ ثابت")) }
                    )
                }
                AppTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = if (type == "fixed") {
                        trf("قيمة الخصم (%s)", currency.displaySymbol())
                    } else {
                        tr("نسبة الخصم (%)")
                    },
                    placeholder = if (type == "fixed") "500" else "10",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
                    value = minTotalText,
                    onValueChange = { minTotalText = it },
                    label = trf(
                        "الحد الأدنى للإجمالي (%s) — اختياري",
                        currency.displaySymbol()
                    ),
                    supportingText = tr("لا يعمل الكود إذا كان إجمالي الفاتورة أقل من ذلك"),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { hasExpiry = !hasExpiry },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("له تاريخ انتهاء"),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            tr("بعد التاريخ ده الكود بيوقف تلقائياً"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = hasExpiry,
                        onCheckedChange = { hasExpiry = it }
                    )
                }
                if (hasExpiry) {
                    AppTextField(
                        value = expiryText,
                        onValueChange = { expiryText = it },
                        label = tr("تاريخ الانتهاء"),
                        placeholder = "31-12-2026",
                        supportingText = tr("مثال: 31-12-2026"),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            autoCorrect = false,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                AppTextField(
                    value = usageLimitText,
                    onValueChange = { value ->
                        usageLimitText = value.filter { it.isDigit() }
                    },
                    label = tr("حد الاستخدام — اختياري"),
                    supportingText = tr("عدد مرات استخدام الكود، واتركه فارغاً لاستخدام بلا حد"),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { active = !active },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr("مفعّل"), fontWeight = FontWeight.SemiBold)
                        Text(
                            tr("يستطيع الكاشير استخدام الكود عند الدفع"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = active,
                        onCheckedChange = { active = it }
                    )
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    // Percent is stored x100 (10% -> 1000) so two
                    // decimal places stay exact; fixed is minor units.
                    val value = if (type == "fixed") {
                        MoneyMath.parse(valueText, currency.digits)
                    } else {
                        MoneyMath.parse(valueText, 2)
                    }
                    val minTotal = if (minTotalText.isBlank()) {
                        0L
                    } else {
                        MoneyMath.parse(minTotalText, currency.digits)
                    }
                    // expiryAt 0 = no expiry (data-layer contract).
                    val expiryAt: Long = if (!hasExpiry) {
                        0L
                    } else {
                        parseExpiryDate(expiryText) ?: -1L
                    }
                    val usageLimit = if (usageLimitText.isBlank()) {
                        0
                    } else {
                        usageLimitText.toIntOrNull()
                    }
                    when {
                        code.isBlank() -> error = tr("اكتب كود العرض")
                        value == null || value <= 0L ->
                            error = tr("اكتب قيمة خصم صحيحة أكبر من صفر")
                        type != "fixed" && (value ?: 0L) > 10_000L ->
                            error = tr("نسبة الخصم لا يمكن أن تتجاوز 100%")
                        minTotal == null || (minTotal ?: 0L) < 0L ->
                            error = tr("الحد الأدنى للإجمالي غير صحيح")
                        hasExpiry && expiryAt < 0L ->
                            error = tr(
                                "تاريخ انتهاء الصلاحية غير صحيح — اكتبه بصيغة 31-12-2026"
                            )
                        usageLimit == null || (usageLimit ?: 0) < 0 ->
                            error = tr("حد الاستخدام غير صحيح")
                        else -> onSave(
                            PromoCode(
                                id = promo?.id ?: 0L,
                                code = code.trim().uppercase(Locale.US),
                                type = if (type == "fixed") {
                                    "fixed"
                                } else {
                                    "percent"
                                },
                                value = value ?: 0L,
                                minTotalMinor = minTotal ?: 0L,
                                expiryAt = expiryAt,
                                usageLimit = usageLimit ?: 0,
                                usedCount = promo?.usedCount ?: 0,
                                active = active
                            )
                        )
                    }
                }
            ) { Text(tr("حفظ")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("إلغاء")) }
        }
    )
}

/**
 * Parses a promo expiry date to end-of-day local millis, or null
 * when invalid. Input is day-month-year (31-12-2026) via
 * [Expiry.parse], which also still accepts the legacy ISO order
 * (2026-12-31) and Arabic-Indic digits. Storage is unchanged:
 * [PromoCode.expiryAt] stays end-of-day local millis (0 = none),
 * so existing codes keep expiring at the same moment; only the
 * typed/displayed order changed.
 */
private fun parseExpiryDate(text: String): Long? {
    // Expiry.parse yields the calendar day at 00:00 UTC.
    val utcMidnight = Expiry.parse(text) ?: return null
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.timeInMillis = utcMidnight
    val local = Calendar.getInstance()
    local.clear()
    local.set(
        utc.get(Calendar.YEAR),
        utc.get(Calendar.MONTH),
        utc.get(Calendar.DAY_OF_MONTH),
        23, 59, 59
    )
    local.set(Calendar.MILLISECOND, 999)
    return local.timeInMillis
}
