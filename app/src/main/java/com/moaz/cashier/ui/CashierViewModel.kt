package com.moaz.cashier.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moaz.cashier.auth.FirebaseAuthManager
import com.moaz.cashier.auth.FirebaseGateState
import com.moaz.cashier.auth.AccountAccess
import com.moaz.cashier.auth.AccountDecision
import com.moaz.cashier.auth.AccountState
import com.moaz.cashier.auth.ShopInvite
import com.moaz.cashier.auth.ShopMembership
import com.moaz.cashier.auth.ShopMemberships
import com.moaz.cashier.data.AuditActions
import com.moaz.cashier.data.BusinessPreset
import com.moaz.cashier.data.BusinessTypes
import com.moaz.cashier.data.AuditLogEntry
import com.moaz.cashier.data.CartLine
import com.moaz.cashier.data.CashMovement
import com.moaz.cashier.data.EmployeeStats
import com.moaz.cashier.data.LoyaltyMath
import com.moaz.cashier.data.LoyaltySettings
import com.moaz.cashier.data.Stocktake
import com.moaz.cashier.data.StocktakeItem
import com.moaz.cashier.data.HeldCart
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.data.SaleReturn
import com.moaz.cashier.data.Shift
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Defaults
import com.moaz.cashier.data.Expense
import com.moaz.cashier.data.Expiry
import com.moaz.cashier.data.Payment
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.ProductAddon
import com.moaz.cashier.data.ProductVariant
import com.moaz.cashier.data.PromoCode
import com.moaz.cashier.data.Roles
import com.moaz.cashier.data.SettingKeys
import com.moaz.cashier.data.TopSeller
import com.moaz.cashier.data.User
import com.moaz.cashier.data.CashierRepository
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.printer.PrinterConfig
import com.moaz.cashier.printer.PrinterConnection
import com.moaz.cashier.printer.ReceiptRenderer
import com.moaz.cashier.printer.ThermalPrinter
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.sync.MembershipFailureKind
import com.moaz.cashier.sync.MembershipLookup
import com.moaz.cashier.sync.ShopMembershipManager
import com.moaz.cashier.sync.SyncResult
import com.moaz.cashier.ui.theme.AppearanceSettings
import com.moaz.cashier.ui.theme.CardShapeOption
import com.moaz.cashier.ui.theme.DashboardLayout
import com.moaz.cashier.ui.theme.DisplayDensity
import com.moaz.cashier.ui.theme.FontScaleOption
import com.moaz.cashier.ui.theme.IconScaleOption
import com.moaz.cashier.ui.theme.StylePreset
import com.moaz.cashier.ui.theme.ThemeMode
import com.moaz.cashier.util.ScaleBarcode
import com.moaz.cashier.util.ScaleConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * A product tap that needs a choice before it can enter the cart
 * (v1.9.0): the product has variants and/or active addons. The POS
 * screen renders this as a bottom sheet and answers with
 * [CashierViewModel.confirmSelection] or
 * [CashierViewModel.cancelPendingSelection].
 * [preselectedVariantId] is set when a variant barcode was scanned.
 */
data class PendingCartSelection(
    val product: Product,
    val variants: List<ProductVariant>,
    val addons: List<ProductAddon>,
    val preselectedVariantId: Long? = null
)

/**
 * Classified outcome of adding a tapped/scanned product, so the
 * UI never claims success (or "not found") for the wrong reason:
 * [ADDED] really entered the cart, [NEEDS_CHOICE] opened a
 * variant/weight/zero-stock dialog, [EXPIRED_CONFIRMATION] is
 * waiting for the explicit expired-product confirmation,
 * [OUT_OF_STOCK] was refused for stock, [NOT_FOUND] matched no
 * product/variant/scale code, [ERROR] failed unexpectedly.
 */
enum class CartAddResult {
    ADDED, NEEDS_CHOICE, EXPIRED_CONFIRMATION,
    OUT_OF_STOCK, NOT_FOUND, ERROR
}

/**
 * App state + actions.
 *
 * Permissions are enforced HERE, not only by hiding buttons: every
 * manager-only action returns early unless the signed-in user is a manager.
 * Employees can run the cashier, view products, and view/add customers and
 * record debt payments. Reports, expenses, settings, price/cost editing,
 * demo data and clear-all are manager-only.
 *
 * All money values are Long minor units of the base currency.
 */
class CashierViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as com.moaz.cashier.CashierApp).repository

    init {
        viewModelScope.launch {
          try {
            repo.ensureCurrenciesSeeded()
            // Apply the saved UI language as early as possible.
            AppLanguage.current = AppLanguage.resolve(
                repo.getSetting(SettingKeys.LANGUAGE, AppLanguage.AUTO)
            )
            // v1.5.0 one-time cleanup: demo rows the owner never added
            // must never appear in reports again.
            if (repo.getSetting("demo_cleanup_v150", "") != "done") {
                repo.removeDemoData()
                repo.saveSetting("demo_cleanup_v150", "done")
            }
            // v1.10.1 logo self-heal: if the stored path is blank or
            // its file is gone but a copied logo exists in internal
            // storage, adopt it so the logo shows again everywhere.
            val storedLogo = repo.getSetting(
                SettingKeys.SHOP_LOGO_PATH, ""
            )
            if (com.moaz.cashier.data.ShopLogoStore
                    .loadBitmap(storedLogo) == null
            ) {
                val existing = com.moaz.cashier.data.ShopLogoStore
                    .existingLogoPath(getApplication())
                if (existing != null) {
                    repo.saveSetting(
                        SettingKeys.SHOP_LOGO_PATH, existing
                    )
                } else if (storedLogo.isNotBlank()) {
                    repo.saveSetting(SettingKeys.SHOP_LOGO_PATH, "")
                }
            }
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            // Startup seeding/cleanup must never crash the app.
            showRepoError(e, tr("تعذّرت تهيئة بيانات المحل — أعد تشغيل التطبيق"))
          }
        }
    }

    // ---- Lists (Room Flows -> StateFlow) ----
    val products: StateFlow<List<Product>> = repo.products
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<Customer>> = repo.customers
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sales = repo.sales
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<Expense>> = repo.expenses
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Accounting (v1.13.0): derived from existing data, no DB change ----
    val purchases = repo.observePurchases()
        .catch { e -> if (e is CancellationException) throw e; if (e is Exception) showRepoError(e, tr("تعذّرت قراءة بيانات المحل")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val customerPayments = repo.payments
        .catch { e -> if (e is CancellationException) throw e; if (e is Exception) showRepoError(e, tr("تعذّرت قراءة بيانات المحل")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val accountingSaleItems = repo.saleItems
        .catch { e -> if (e is CancellationException) throw e; if (e is Exception) showRepoError(e, tr("تعذّرت قراءة بيانات المحل")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val accountingReturnItems = repo.returnItems
        .catch { e -> if (e is CancellationException) throw e; if (e is Exception) showRepoError(e, tr("تعذّرت قراءة بيانات المحل")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val supplierPaymentsAll = repo.observeSupplierPayments()
        .catch { e -> if (e is CancellationException) throw e; if (e is Exception) showRepoError(e, tr("تعذّرت قراءة بيانات المحل")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lowStockProducts: StateFlow<List<Product>> = repo.lowStockProducts
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Variants / addons / promo codes (v1.9.0) ----
    val variants: StateFlow<List<ProductVariant>> = repo.observeVariants()
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val addons: StateFlow<List<ProductAddon>> = repo.observeAddons()
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val promos: StateFlow<List<PromoCode>> = repo.observePromos()
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun variantsFor(productId: Long): List<ProductVariant> =
        variants.value.filter { it.productId == productId }

    fun addonsFor(productId: Long): List<ProductAddon> =
        addons.value.filter { it.productId == productId && it.active }

    // ---- Settings ----
    private val settingsMap = repo.settingsFlow()
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val shopName: StateFlow<String> = settingsMap
        .map { it[SettingKeys.SHOP_NAME] ?: Defaults.SHOP_NAME }
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Defaults.SHOP_NAME)

    val shopPhone: StateFlow<String> = settingsMap
        .map { it[SettingKeys.PHONE] ?: Defaults.PHONE }
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Defaults.PHONE)

    /** Shop logo image path in internal storage (null = no logo). */
    val shopLogoPath: StateFlow<String?> = settingsMap
        .map { it[SettingKeys.SHOP_LOGO_PATH]?.takeIf { path -> path.isNotBlank() } }
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Manual accounting journal (JSON in settings; no DB migration). */
    val accountingJournalJson: StateFlow<String> = settingsMap
        .map { it[SettingKeys.ACCOUNTING_JOURNAL] ?: "" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val accountingModulesJson: StateFlow<String> = settingsMap
        .map { it[SettingKeys.ACCOUNTING_MODULES] ?: "" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    fun saveAccountingModules(json: String) {
        if (!isManager()) return
        viewModelScope.launch {
            try { repo.saveSetting(SettingKeys.ACCOUNTING_MODULES, json) }
            catch (e: Exception) { showRepoError(e, tr("تعذّر حفظ بيانات المحاسبة — حاول مجدداً")) }
        }
    }

    fun saveAccountingJournal(json: String) {
        if (!isManager()) return
        viewModelScope.launch {
            try { repo.saveSetting(SettingKeys.ACCOUNTING_JOURNAL, json) }
            catch (e: Exception) { showRepoError(e, tr("تعذّر حفظ القيد — حاول مجدداً")) }
        }
    }

    /** Saved language setting: "auto" (default, follows device) or a code. */
    val language: StateFlow<String> = settingsMap
        .map { it[SettingKeys.LANGUAGE] ?: AppLanguage.AUTO }
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000),
            AppLanguage.AUTO
        )

    /** Business-type preset id ("" until onboarding/Settings picks). */
    val businessType: StateFlow<String> = settingsMap
        .map { it[SettingKeys.BUSINESS_TYPE] ?: "" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    /** Active business preset (general until one is chosen). */
    val businessPreset: StateFlow<BusinessPreset> = businessType
        .map { BusinessTypes.preset(it) }
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000),
            BusinessTypes.preset(BusinessTypes.GENERAL)
        )

    /** Suggested categories seeded by the business preset. */
    val suggestedCategories: StateFlow<List<String>> = settingsMap
        .map { map ->
            map[SettingKeys.SUGGESTED_CATEGORIES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
        }
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    /** Manager changes the business type in Settings (no data wipe). */
    fun saveBusinessType(typeId: String) {
        if (!isManager()) return
        viewModelScope.launch {
            try {
                repo.applyBusinessPreset(BusinessTypes.preset(typeId))
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حفظ نوع النشاط — حاول مجدداً"))
                return@launch
            }
            showMessage(tr("تم حفظ نوع النشاط وتطبيق إعداداته المقترحة"))
        }
    }

    /** Loyalty points configuration (manager-set, synced shop-wide). */
    val loyaltySettings: StateFlow<LoyaltySettings> = settingsMap
        .map { LoyaltySettings.fromSettings(it) }
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000),
            LoyaltySettings()
        )

    /**
     * Manager saves the loyalty configuration. Amounts are base
     * currency minor units. Disabling keeps balances intact; they
     * simply stop earning/redeeming until re-enabled.
     */
    fun saveLoyaltySettings(
        enabled: Boolean,
        earnAmountMinor: Long,
        earnPoints: Long,
        pointValueMinor: Long,
        onResult: (String?) -> Unit
    ) {
        if (!isManager()) {
            onResult(tr("إعدادات نقاط الولاء للمدير فقط"))
            return
        }
        if (enabled && (earnAmountMinor <= 0L || earnPoints <= 0L ||
                pointValueMinor <= 0L)
        ) {
            onResult(
                tr("أدخل مبلغ الكسب وعدد النقاط وقيمة النقطة بقيم أكبر من صفر")
            )
            return
        }
        viewModelScope.launch {
            try {
                repo.saveSetting(
                    SettingKeys.LOYALTY_ENABLED,
                    if (enabled) "1" else "0"
                )
                repo.saveSetting(
                    SettingKeys.LOYALTY_EARN_AMOUNT_MINOR,
                    earnAmountMinor.coerceAtLeast(0L).toString()
                )
                repo.saveSetting(
                    SettingKeys.LOYALTY_EARN_POINTS,
                    earnPoints.coerceAtLeast(0L).toString()
                )
                repo.saveSetting(
                    SettingKeys.LOYALTY_POINT_VALUE_MINOR,
                    pointValueMinor.coerceAtLeast(0L).toString()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حفظ إعدادات نقاط الولاء — حاول مجدداً"))
                onResult(tr("تعذّر حفظ إعدادات نقاط الولاء — حاول مجدداً"))
                return@launch
            }
            audit(
                AuditActions.LOYALTY_SETTINGS,
                if (enabled) {
                    earnPoints.toString() + " / " + earnAmountMinor +
                        " = " + pointValueMinor
                } else {
                    tr("إيقاف نقاط الولاء")
                }
            )
            showMessage(tr("تم حفظ إعدادات نقاط الولاء"))
            autoSync()
            onResult(null)
        }
    }

    fun saveLanguage(code: String) {
        AppLanguage.current = AppLanguage.resolve(code)
        viewModelScope.launch {
            try {
                repo.saveSetting(SettingKeys.LANGUAGE, code)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حفظ اللغة — حاول مجدداً"))
            }
        }
    }

    fun saveShopLogoPath(path: String?) {
        if (!isManager()) return
        viewModelScope.launch {
            try {
                repo.saveSetting(SettingKeys.SHOP_LOGO_PATH, path ?: "")
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حفظ شعار المحل — حاول مجدداً"))
                return@launch
            }
            showMessage(
                if (path == null) tr("تمت إزالة شعار المحل") else tr("تم حفظ شعار المحل")
            )
        }
    }

    val themeMode: StateFlow<ThemeMode> = settingsMap
        .map {
            when (it["theme_mode"]) {
                "light" -> ThemeMode.LIGHT
                "dark" -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
        }
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    fun saveSettings(name: String, phone: String) {
        if (!isManager()) return
        viewModelScope.launch {
            try {
                repo.saveSetting(
                    SettingKeys.SHOP_NAME, name.ifBlank { Defaults.SHOP_NAME }
                )
                repo.saveSetting(SettingKeys.PHONE, phone)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حفظ الإعدادات — حاول مجدداً"))
                return@launch
            }
            showMessage(tr("تم حفظ الإعدادات"))
        }
    }

    /**
     * Appearance customization (v1.12.0), persisted in settings.
     * v1.12.3: held in a MutableStateFlow updated optimistically the
     * moment a chip is tapped, so every style choice (including home
     * layout) applies immediately everywhere; the settings flow then
     * confirms the same value from the database, and a failed save
     * reverts to the stored value with an Arabic error.
     */
    private val _appearance = MutableStateFlow(AppearanceSettings())
    val appearance: StateFlow<AppearanceSettings> =
        _appearance.asStateFlow()

    /** True while a defaults reset writes its keys, so the settings
     *  flow does not flicker through half-reset combinations. */
    @Volatile private var resettingAppearance = false

    init {
        viewModelScope.launch {
            try {
                settingsMap.collect {
                    if (!resettingAppearance) {
                        _appearance.value = parseAppearance(it)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّرت قراءة بيانات المحل"))
            }
        }
    }

    /**
     * «الإعدادات الافتراضية» (v1.12.4): resets appearance only —
     * style preset, font size, icon size, display density, card
     * shape, home layout and theme mode (back to system) — applied
     * immediately and persisted. Language and shop data untouched.
     */
    fun resetAppearanceToDefaults() {
        if (!isManager()) return
        val previous = _appearance.value
        _appearance.value = AppearanceSettings()
        resettingAppearance = true
        viewModelScope.launch {
            try {
                repo.saveSetting("style_preset", "teal")
                repo.saveSetting("font_scale", "medium")
                repo.saveSetting("icon_scale", "medium")
                repo.saveSetting("display_density", "comfortable")
                repo.saveSetting("card_shape", "rounded")
                repo.saveSetting("dashboard_layout", "kpi_first")
                repo.saveSetting("theme_mode", "system")
                showMessage(
                    tr("تمت إعادة إعدادات الاستايل إلى الافتراضية")
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _appearance.value = previous
                showRepoError(
                    e,
                    tr("تعذّرت إعادة الإعدادات الافتراضية — حاول مجدداً")
                )
            } finally {
                resettingAppearance = false
                _appearance.value = parseAppearance(settingsMap.value)
            }
        }
    }

    private fun parseAppearance(it: Map<String, String>) =
        AppearanceSettings(
            preset = when (it["style_preset"]) {
                "royal_blue" -> StylePreset.ROYAL_BLUE
                "purple" -> StylePreset.PURPLE
                "warm_orange" -> StylePreset.WARM_ORANGE
                "emerald" -> StylePreset.EMERALD
                "burgundy" -> StylePreset.BURGUNDY
                "gold" -> StylePreset.GOLD
                "dark" -> StylePreset.DARK
                // Removed presets (rose/sky/slate/coffee) fall back to teal.
                else -> StylePreset.TEAL
            },
            fontScale = when (it["font_scale"]) {
                "small" -> FontScaleOption.SMALL
                "large" -> FontScaleOption.LARGE
                else -> FontScaleOption.MEDIUM
            },
            iconScale = when (it["icon_scale"]) {
                "small" -> IconScaleOption.SMALL
                "large" -> IconScaleOption.LARGE
                else -> IconScaleOption.MEDIUM
            },
            density = if (it["display_density"] == "compact") {
                DisplayDensity.COMPACT
            } else {
                DisplayDensity.COMFORTABLE
            },
            cardShape = if (it["card_shape"] == "sharp") {
                CardShapeOption.SHARP
            } else {
                CardShapeOption.ROUNDED
            },
            dashboardLayout = when (it["dashboard_layout"]) {
                "sales_first" -> DashboardLayout.SALES_FIRST
                "compact" -> DashboardLayout.COMPACT
                else -> DashboardLayout.KPI_FIRST
            }
        )

    private fun saveAppearance(
        key: String,
        value: String,
        error: String,
        apply: (AppearanceSettings) -> AppearanceSettings
    ) {
        if (!isManager()) return
        _appearance.value = apply(_appearance.value)
        viewModelScope.launch {
            try {
                repo.saveSetting(key, value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _appearance.value = parseAppearance(settingsMap.value)
                showRepoError(e, tr(error))
            }
        }
    }

    fun saveStylePreset(preset: StylePreset) = saveAppearance(
        "style_preset",
        when (preset) {
            StylePreset.TEAL -> "teal"
            StylePreset.ROYAL_BLUE -> "royal_blue"
            StylePreset.PURPLE -> "purple"
            StylePreset.WARM_ORANGE -> "warm_orange"
            StylePreset.EMERALD -> "emerald"
            StylePreset.BURGUNDY -> "burgundy"
            StylePreset.GOLD -> "gold"
            StylePreset.DARK -> "dark"
        },
        "تعذّر حفظ الاستايل — حاول مجدداً"
    ) { it.copy(preset = preset) }

    fun saveFontScale(option: FontScaleOption) = saveAppearance(
        "font_scale",
        when (option) {
            FontScaleOption.SMALL -> "small"
            FontScaleOption.MEDIUM -> "medium"
            FontScaleOption.LARGE -> "large"
        },
        "تعذّر حفظ حجم الخط — حاول مجدداً"
    ) { it.copy(fontScale = option) }

    fun saveIconScale(option: IconScaleOption) = saveAppearance(
        "icon_scale",
        when (option) {
            IconScaleOption.SMALL -> "small"
            IconScaleOption.MEDIUM -> "medium"
            IconScaleOption.LARGE -> "large"
        },
        "تعذّر حفظ حجم الأيقونات — حاول مجدداً"
    ) { it.copy(iconScale = option) }

    fun saveDisplayDensity(option: DisplayDensity) = saveAppearance(
        "display_density",
        if (option == DisplayDensity.COMPACT) "compact" else "comfortable",
        "تعذّر حفظ كثافة العرض — حاول مجدداً"
    ) { it.copy(density = option) }

    fun saveCardShape(option: CardShapeOption) = saveAppearance(
        "card_shape",
        if (option == CardShapeOption.SHARP) "sharp" else "rounded",
        "تعذّر حفظ شكل البطاقات — حاول مجدداً"
    ) { it.copy(cardShape = option) }

    fun saveDashboardLayout(option: DashboardLayout) = saveAppearance(
        "dashboard_layout",
        when (option) {
            DashboardLayout.KPI_FIRST -> "kpi_first"
            DashboardLayout.SALES_FIRST -> "sales_first"
            DashboardLayout.COMPACT -> "compact"
        },
        "تعذّر حفظ ترتيب الرئيسية — حاول مجدداً"
    ) { it.copy(dashboardLayout = option) }

    fun saveThemeMode(mode: ThemeMode) {
        if (!isManager()) return
        viewModelScope.launch {
          try {
            repo.saveSetting(
                "theme_mode",
                when (mode) {
                    ThemeMode.SYSTEM -> "system"
                    ThemeMode.LIGHT -> "light"
                    ThemeMode.DARK -> "dark"
                }
            )
          } catch (e: Exception) {
            showRepoError(e, tr("تعذّر حفظ المظهر — حاول مجدداً"))
          }
        }
    }

    // ---- Currencies ----
    val currencies: StateFlow<List<CurrencyInfo>> = repo.currencies
        .map { rows -> rows.map { it.toInfo() } }
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** The accounting/base currency; all stored amounts are in its minor units. */
    val baseCurrency: StateFlow<CurrencyInfo> = currencies
        .map { list -> list.firstOrNull { it.isBase } ?: CurrencyInfo.SDG }
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CurrencyInfo.SDG)

    /** Currency used to display a converted total on the cashier screen. */
    private val _displayCurrencyCode = MutableStateFlow<String?>(null)
    val displayCurrencyCode: StateFlow<String?> = _displayCurrencyCode.asStateFlow()

    fun setDisplayCurrency(code: String?) {
        _displayCurrencyCode.value = code
    }

    fun displayCurrency(): CurrencyInfo {
        val code = _displayCurrencyCode.value ?: return baseCurrency.value
        return currencies.value.firstOrNull { it.code == code } ?: baseCurrency.value
    }

    fun saveCurrencyRate(code: String, rateText: String) {
        if (!isManager()) return
        val rateMicros = MoneyMath.rateToMicros(rateText) ?: run {
            showMessage(tr("سعر صرف غير صحيح"))
            return
        }
        val existing = currencies.value.firstOrNull { it.code == code } ?: return
        if (existing.isBase) return // base rate is always 1.0
        viewModelScope.launch {
            val sortOrder = currencies.value.indexOfFirst { it.code == code }
            try {
                repo.saveCurrency(
                    CurrencyRate.fromInfo(
                        existing.copy(rateMicros = rateMicros), sortOrder
                    )
                )
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حفظ سعر الصرف — حاول مجدداً"))
                return@launch
            }
            showMessage(tr("تم حفظ سعر الصرف"))
            autoSync()
        }
    }

    fun setBaseCurrency(code: String) {
        if (!isManager()) return
        _displayCurrencyCode.value = null
        viewModelScope.launch {
            try {
                repo.setBaseCurrency(code)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر تغيير العملة الأساسية — حاول مجدداً"))
                return@launch
            }
            showMessage(tr("تم تغيير العملة الأساسية"))
            autoSync()
        }
    }

    // ---- Accounts & permissions (v1.4.0: real email accounts) ----
    // The manager and every employee sign in with email + password via
    // Firebase Auth (email confirmation + password reset by email). Roles
    // come from the local `users` mapping keyed by Firebase UID. No PIN.
    // A signed-in verified user opens the app offline: the session is
    // persisted by Firebase and the role lookup is purely local.
    private val firebaseAuth = FirebaseAuthManager(application)

    /** Cloud shop membership (memberships/invites in Firestore). */
    private val memberships = ShopMembershipManager()

    /**
     * Result of the online membership check for the signed-in but
     * locally-unmapped account: which UID was checked, and whether
     * the check confirmed "no membership/invite" or could not run.
     * Reset on sign-out / retry so a stale result never decides
     * for a different account.
     */
    private var membershipCheckUid: String? = null
    private var membershipCheckRunning = false
    private var membershipCheckConfirmedNone = false
    private var membershipCheckFailure: String? = null

    /** UID whose membership was already verified this session. */
    private var membershipVerifiedUid: String? = null

    /** Pending shop invites (manager view in Settings). */
    private val _pendingInvites =
        MutableStateFlow<List<ShopInvite>>(emptyList())
    val pendingInvites: StateFlow<List<ShopInvite>> =
        _pendingInvites.asStateFlow()

    /** Null until the first Room emission arrives (avoids gate flash). */
    private val _usersList = MutableStateFlow<List<User>?>(null)

    val users: StateFlow<List<User>> = _usersList
        .map { it ?: emptyList() }
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _accountState =
        MutableStateFlow<AccountState>(AccountState.Loading)
    val accountState: StateFlow<AccountState> = _accountState.asStateFlow()

    fun isManager(): Boolean =
        _currentUser.value?.let { it.isManager && it.active } == true

    /**
     * Clears state that belongs to the signed-in user (cart, report,
     * sync status) so it can never leak to the next user on this device.
     * Called on sign-out and whenever the signed-in user changes.
     */
    private fun clearUserScopedState() {
        clearCartState()
        reportJob?.cancel()
        reportJob = null
        reportGeneration++
        _report.value = null
        _reportLoading.value = false
        _syncStatus.value = null
        _pendingInvites.value = emptyList()
    }

    /** Writes one audit-log row for a sensitive action (v1.6.0). */
    private fun audit(action: String, details: String) {
        val name = _currentUser.value?.name ?: return
        viewModelScope.launch {
            // Auditing must never crash the action it records.
            try {
                repo.audit(name, action, details)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Silent: the main action already succeeded/failed
                // on its own merits.
            }
        }
    }

    /** Signed-in account email, for display in Settings. */
    val firebaseEmail: String?
        get() = firebaseAuth.currentEmail()

    init {
        firebaseAuth.addAuthStateListener { resolveAccountState() }
        // Opportunistic reload when online (verified email / disabled
        // account picked up early); offline entry is never blocked —
        // the gate above is decided from the persisted local session.
        viewModelScope.launch {
            if (firebaseAuth.currentUser() != null &&
                firebaseAuth.reloadQuietly()
            ) {
                resolveAccountState()
            }
        }
        viewModelScope.launch {
            try {
                repo.users.collect { list ->
                    _usersList.value = list
                    resolveAccountState()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّرت قراءة بيانات المحل"))
            }
        }
    }

    /**
     * Recomputes the gate from the persisted Firebase session, the
     * local mappings, and (for unmapped accounts) the cloud shop
     * membership check. Runs on every auth change and every
     * users-table change, so disabling/removing the signed-in
     * employee takes effect immediately.
     *
     * Membership rules (v1.10.15):
     *  - mapped + active: enter immediately, even offline; the
     *    membership is re-verified quietly in the background when
     *    online (disable/role/owner changes land then).
     *  - mapped + disabled: blocked; background re-verification can
     *    unblock if the manager re-enabled the account elsewhere.
     *  - unmapped: check memberships/{uid}, then invites/{email}
     *    (claiming it) online. Found -> local mapping is created
     *    and the user enters with that role/owner. Confirmed none
     *    -> manager setup (no local manager) or not-linked block.
     *    Check could not run (offline/rules) -> clear Arabic
     *    message with retry; manager setup then requires the
     *    explicit new-shop choice, never an accidental empty shop.
     */
    private fun resolveAccountState() {
        when (val gate = firebaseAuth.gateState()) {
            is FirebaseGateState.SignedOut -> {
                if (_currentUser.value != null) clearUserScopedState()
                _currentUser.value = null
                membershipCheckUid = null
                membershipCheckConfirmedNone = false
                membershipCheckFailure = null
                membershipVerifiedUid = null
                _accountState.value = AccountState.SignedOut
            }
            is FirebaseGateState.NeedsVerification -> {
                if (_currentUser.value != null) clearUserScopedState()
                _currentUser.value = null
                _accountState.value = AccountState.NeedsVerification(gate.email)
            }
            is FirebaseGateState.SignedIn -> {
                val list = _usersList.value
                if (list == null) {
                    _accountState.value = AccountState.Loading
                    return
                }
                val mapping = list.firstOrNull { it.uid == gate.uid }
                val managerExists = list.any { it.role == Roles.MANAGER }
                when (val decision = AccountAccess.decide(mapping, managerExists)) {
                    is AccountDecision.Enter -> {
                        val entering = _currentUser.value?.uid != decision.user.uid
                        // Different user than before: nothing of the
                        // previous user's cart/report/sync state carries.
                        if (entering) clearUserScopedState()
                        _currentUser.value = decision.user
                        _accountState.value = AccountState.Ready(decision.user)
                        if (entering) {
                            // Quiet membership verification + member
                            // refresh, then opportunistic sync under
                            // the shop owner UID. Never blocks entry.
                            verifyMembershipOnEnter(decision.user)
                            syncNow(silent = true)
                        }
                    }
                    AccountDecision.Disabled -> {
                        if (_currentUser.value != null) clearUserScopedState()
                        _currentUser.value = null
                        _accountState.value =
                            AccountState.Blocked(tr("تم إيقاف حسابك، راجع المدير"))
                        // The manager may have re-enabled this
                        // account from another phone.
                        if (mapping != null) {
                            verifyMembershipOnEnter(mapping)
                        }
                    }
                    AccountDecision.NotLinked,
                    AccountDecision.FirstManager -> {
                        if (_currentUser.value != null) clearUserScopedState()
                        _currentUser.value = null
                        resolveUnmappedAccount(gate, managerExists)
                    }
                }
            }
        }
    }

    /**
     * Gate for a verified account with no local mapping: run (once
     * per UID) the online membership/invite check, then show
     * checking / setup / blocked according to its result. A found
     * membership creates the local mapping, which re-resolves the
     * gate to Ready through the users flow.
     */
    private fun resolveUnmappedAccount(
        gate: FirebaseGateState.SignedIn,
        managerExists: Boolean
    ) {
        if (membershipCheckUid != gate.uid) {
            membershipCheckUid = gate.uid
            membershipCheckConfirmedNone = false
            membershipCheckFailure = null
            startMembershipCheck(gate)
            _accountState.value = AccountState.CheckingMembership(gate.email)
            return
        }
        when {
            membershipCheckRunning ->
                _accountState.value =
                    AccountState.CheckingMembership(gate.email)
            membershipCheckFailure != null -> {
                val failure = membershipCheckFailure
                _accountState.value = if (managerExists) {
                    AccountState.Blocked(
                        tr("تعذّر التحقق من ربط حسابك بالمحل — ") +
                            (failure ?: "")
                    )
                } else {
                    // No local manager: setup is possible only as
                    // an explicit new-shop choice (screen enforces).
                    AccountState.NeedsManagerSetup(
                        email = gate.email,
                        membershipChecked = false,
                        checkMessage = failure
                    )
                }
            }
            membershipCheckConfirmedNone -> {
                _accountState.value = if (managerExists) {
                    AccountState.Blocked(
                        tr("هذا الحساب غير مرتبط بهذا المحل — اطلب من المدير ربط إيميلك من الإعدادات ← الموظفون")
                    )
                } else {
                    AccountState.NeedsManagerSetup(
                        email = gate.email,
                        membershipChecked = true
                    )
                }
            }
            else ->
                _accountState.value =
                    AccountState.CheckingMembership(gate.email)
        }
    }

    /** Re-runs the membership check (blocked/setup retry button). */
    fun retryMembershipCheck() {
        membershipCheckUid = null
        membershipCheckConfirmedNone = false
        membershipCheckFailure = null
        membershipVerifiedUid = null
        resolveAccountState()
    }

    /** Outcome of looking for and claiming an email invite. */
    private sealed interface InviteClaim {
        data object Claimed : InviteClaim
        data object NoInvite : InviteClaim
        data class Failed(val message: String) : InviteClaim
    }

    /**
     * If the manager linked this account by email, claim the
     * invite (membership write + invite delete in one batch) and
     * create the local mapping. Also used to re-link an employee
     * whose old membership was deactivated: a fresh active invite
     * reactivates them instead of leaving them blocked forever.
     */
    private suspend fun checkAndClaimInvite(
        uid: String,
        email: String
    ): InviteClaim {
        return when (val invite = memberships.fetchInvite(email)) {
            is MembershipLookup.Found -> {
                if (!invite.value.active) {
                    InviteClaim.Failed(
                        tr("تم إيقاف حسابك، راجع المدير")
                    )
                } else {
                    val claimError = memberships.claimInvite(
                        invite.value, uid, email
                    )
                    if (claimError == null) {
                        applyMembershipLocally(
                            ShopMemberships.claim(
                                invite.value, uid, email
                            ),
                            email
                        )
                        InviteClaim.Claimed
                    } else {
                        InviteClaim.Failed(claimError)
                    }
                }
            }
            is MembershipLookup.Failed ->
                InviteClaim.Failed(invite.message)
            MembershipLookup.NotFound -> InviteClaim.NoInvite
        }
    }

    private fun startMembershipCheck(gate: FirebaseGateState.SignedIn) {
        if (membershipCheckRunning) return
        membershipCheckRunning = true
        viewModelScope.launch {
            try {
                when (val found = memberships.fetchMembership(gate.uid)) {
                    is MembershipLookup.Found -> {
                        if (found.value.active) {
                            applyMembershipLocally(
                                found.value, gate.email
                            )
                            membershipCheckConfirmedNone = false
                            membershipCheckFailure = null
                        } else {
                            // Deactivated membership: a fresh
                            // invite from the manager re-links
                            // the account instead of blocking it
                            // forever.
                            when (val claim = checkAndClaimInvite(
                                gate.uid, gate.email
                            )) {
                                InviteClaim.Claimed -> {
                                    membershipCheckConfirmedNone =
                                        false
                                    membershipCheckFailure = null
                                }
                                InviteClaim.NoInvite -> {
                                    applyMembershipLocally(
                                        found.value, gate.email
                                    )
                                    membershipCheckConfirmedNone =
                                        false
                                    membershipCheckFailure = null
                                }
                                is InviteClaim.Failed -> {
                                    membershipCheckFailure =
                                        claim.message
                                }
                            }
                        }
                    }
                    is MembershipLookup.Failed -> {
                        membershipCheckFailure = found.message
                    }
                    MembershipLookup.NotFound -> {
                        // No membership yet: maybe the manager
                        // linked this existing account by email.
                        when (val claim = checkAndClaimInvite(
                            gate.uid, gate.email
                        )) {
                            InviteClaim.Claimed -> {
                                membershipCheckConfirmedNone = false
                                membershipCheckFailure = null
                            }
                            InviteClaim.NoInvite -> {
                                membershipCheckConfirmedNone = true
                                membershipCheckFailure = null
                            }
                            is InviteClaim.Failed -> {
                                membershipCheckFailure = claim.message
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                membershipCheckFailure =
                    tr("تعذّر التحقق من ربط حسابك بالمحل — حاول مجدداً")
            } finally {
                membershipCheckRunning = false
                resolveAccountState()
            }
        }
    }

    /** Creates/updates the local mapping from a cloud membership. */
    private suspend fun applyMembershipLocally(
        membership: ShopMembership,
        signedInEmail: String
    ) {
        repo.upsertUserFromMembership(
            User(
                uid = membership.uid,
                name = membership.name,
                email = membership.email.ifBlank { signedInEmail },
                role = membership.role,
                active = membership.active,
                ownerUid = membership.ownerUid
            )
        )
    }

    /**
     * Background membership verification for a mapped account, once
     * per session. Offline/failure keeps the local mapping exactly
     * as-is (offline entry). A found membership updates role,
     * active flag and owner UID locally — so a manager disabling an
     * employee takes effect on the employee's phone at next online
     * sign-in. For the manager it also migrates legacy local
     * employees to cloud memberships and refreshes the employee
     * list + pending invites from Firestore.
     *
     * v1.10.19: a mapped account is NEVER blocked by this check —
     * entry was already granted from the trusted local mapping
     * before it runs. A failure (unpublished rules / offline /
     * timeout) only marks sync as pending: the reason lands in
     * [syncStatus] and, for the manager, in a one-time message, so
     * «قواعد المزامنة غير منشورة» is no longer mistaken for
     * «لا يوجد اتصال». Retrying is Settings → employee refresh /
     * sync now, or the next sign-in.
     */
    private fun verifyMembershipOnEnter(user: User) {
        if (membershipVerifiedUid == user.uid) return
        membershipVerifiedUid = user.uid
        viewModelScope.launch {
            try {
                if (user.isManager) {
                    // Nobody can disable the manager in-app
                    // (AccountAccess.canModifyEmployee), so an
                    // inactive owner row is stale data, not a
                    // decision: reactivate the trusted local
                    // manager mapping instead of locking the
                    // owner out of their own shop. Employees are
                    // unaffected — a disabled employee stays
                    // blocked below.
                    if (!user.active &&
                        (user.ownerUid.isBlank() ||
                            user.ownerUid == user.uid)
                    ) {
                        repo.updateUser(
                            user.copy(active = true, ownerUid = user.uid)
                        )
                    }
                    val error = ensureManagerMemberships(user)
                        ?: refreshShopMembers(user, silent = true)
                    if (error != null) {
                        _syncStatus.value = error
                        showMessage(
                            tr("دخلت بحسابك المحلي — المزامنة معلّقة: ") +
                                error
                        )
                    }
                } else {
                    when (val found =
                        memberships.fetchMembership(user.uid)) {
                        is MembershipLookup.Found -> {
                            val m = found.value
                            if (!m.active) {
                                // Deactivated: a fresh manager
                                // invite re-links the account.
                                val claim = checkAndClaimInvite(
                                    user.uid, user.email
                                )
                                if (claim !is InviteClaim.Claimed &&
                                    (m.active != user.active ||
                                        m.role != user.role ||
                                        m.ownerUid != user.ownerUid ||
                                        m.name != user.name)
                                ) {
                                    applyMembershipLocally(
                                        m, user.email
                                    )
                                }
                            } else if (m.active != user.active ||
                                m.role != user.role ||
                                m.ownerUid != user.ownerUid ||
                                m.name != user.name
                            ) {
                                applyMembershipLocally(m, user.email)
                            }
                        }
                        MembershipLookup.NotFound -> {
                            // Legacy local-only employee: claim a
                            // manager invite if one is waiting;
                            // otherwise keep the local mapping
                            // (the manager's device creates the
                            // membership on sign-in).
                            checkAndClaimInvite(user.uid, user.email)
                        }
                        is MembershipLookup.Failed -> {
                            // Offline/rules/timeout: keep the
                            // local mapping exactly as-is (entry
                            // already granted); only mark sync
                            // pending with the real reason.
                            _syncStatus.value = found.message
                            if (found.kind ==
                                MembershipFailureKind.RULES_NOT_PUBLISHED
                            ) {
                                showMessage(
                                    tr("دخلت بحسابك المحلي — المزامنة معلّقة: ") +
                                        found.message
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Verification is opportunistic; never block entry.
            }
        }
    }

    /**
     * Manager sign-in: write the manager's own membership row and
     * memberships for legacy local employees (created before cloud
     * membership existed), backfilling their local ownerUid. This
     * is what lets those employees sign in on their own phones.
     * Returns the first failure message (unpublished rules /
     * offline / timeout), or null when every row is written; the
     * caller surfaces it as sync-pending — entry itself is never
     * blocked. Local ownerUid backfills always happen, cloud or
     * not. On a systemic failure the remaining writes are skipped
     * (they would fail the same way, 15s timeout each) and retried
     * on the next sign-in or Settings refresh.
     */
    private suspend fun ensureManagerMemberships(manager: User): String? {
        if (manager.ownerUid != manager.uid || !manager.active) {
            repo.updateUser(
                manager.copy(active = true, ownerUid = manager.uid)
            )
        }
        // Security (v1.10.21): never reassign employees that belong
        // to another shop (shared device), and never overwrite an
        // existing cloud membership from stale local state — that
        // resurrected employees disabled on another phone. Only
        // create memberships that are missing in the cloud.
        val employees = users.value.filter {
            it.role == Roles.EMPLOYEE &&
                (it.ownerUid.isBlank() || it.ownerUid == manager.uid)
        }
        employees.forEach { employee ->
            if (employee.ownerUid.isBlank()) {
                repo.updateUser(
                    employee.copy(ownerUid = manager.uid)
                )
            }
        }
        memberships.writeMembership(
            ShopMembership(
                uid = manager.uid,
                ownerUid = manager.uid,
                role = Roles.MANAGER,
                name = manager.name,
                email = manager.email,
                active = true
            )
        )?.let { return it }
        for (employee in employees) {
            val existing = memberships.fetchMembership(employee.uid)
            if (existing is MembershipLookup.Found) continue
            if (existing is MembershipLookup.Failed) {
                return existing.message
            }
            memberships.writeMembership(
                ShopMembership(
                    uid = employee.uid,
                    ownerUid = manager.uid,
                    role = Roles.EMPLOYEE,
                    name = employee.name,
                    email = employee.email,
                    active = employee.active
                )
            )?.let { return it }
        }
        return null
    }

    /**
     * Manager refresh: merge cloud memberships into the local
     * employee list (claimed invites appear; active-flag changes
     * land) and load pending invites. Inactive memberships do not
     * recreate local rows for removed employees. Returns an Arabic
     * error message, or null on success.
     */
    suspend fun refreshShopMembers(
        manager: User,
        silent: Boolean = false
    ): String? {
        if (!manager.isManager) return null
        val membersResult = memberships.fetchShopMembers(manager.uid)
        val invitesResult = memberships.fetchShopInvites(manager.uid)
        when (membersResult) {
            is MembershipLookup.Found -> {
                val localUids = users.value.map { it.uid }.toSet()
                membersResult.value
                    .filter { it.uid != manager.uid }
                    .filter { it.active || it.uid in localUids }
                    .forEach { applyMembershipLocally(it, it.email) }
            }
            is MembershipLookup.Failed -> {
                if (!silent) showMessage(membersResult.message)
                return membersResult.message
            }
            MembershipLookup.NotFound -> Unit
        }
        when (invitesResult) {
            is MembershipLookup.Found ->
                _pendingInvites.value = invitesResult.value
            is MembershipLookup.Failed -> {
                if (!silent) showMessage(invitesResult.message)
                return invitesResult.message
            }
            MembershipLookup.NotFound ->
                _pendingInvites.value = emptyList()
        }
        return null
    }

    /**
     * Manual employee-list refresh from Settings. Also the retry
     * path after publishing the Firestore rules: re-writes the
     * manager + legacy employee memberships first (they may have
     * failed at sign-in while the rules were unpublished), then
     * refreshes — no sign-out needed.
     */
    fun refreshEmployeesFromCloud() {
        val manager = _currentUser.value
        if (manager == null || !manager.isManager) return
        viewModelScope.launch {
            val error = ensureManagerMemberships(manager)
                ?: refreshShopMembers(manager, silent = true)
            if (error != null) {
                _syncStatus.value = error
            }
            showMessage(
                error ?: tr("تم تحديث قائمة الموظفين من السحابة")
            )
        }
    }

    /**
     * First run: the first verified account on this device becomes the
     * manager. onResult(null) on success, else an Arabic error message.
     */
    fun createFirstManager(
        name: String,
        businessTypeId: String = BusinessTypes.GENERAL,
        onResult: (String?) -> Unit
    ) {
        val gate = firebaseAuth.gateState()
        if (gate !is FirebaseGateState.SignedIn) {
            onResult(tr("سجّل الدخول وأكّد إيميلك أولاً"))
            return
        }
        if (name.isBlank()) {
            onResult(tr("اكتب اسم المدير"))
            return
        }
        if (users.value.any {
                it.name.trim().equals(name.trim(), ignoreCase = true)
            }
        ) {
            onResult(
                trf(
                    "يوجد مستخدم بنفس الاسم %s — اختر اسماً مختلفاً",
                    name.trim()
                )
            )
            return
        }
        viewModelScope.launch {
            if (repo.managerCount() > 0) {
                onResult(tr("يوجد مدير مسجل على هذا الجهاز مسبقاً"))
                resolveAccountState()
                return@launch
            }
            try {
                repo.createUser(
                    User(
                        uid = gate.uid,
                        name = name.trim(),
                        email = gate.email,
                        role = Roles.MANAGER,
                        active = true,
                        ownerUid = gate.uid
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Already mapped (e.g. double tap) counts as success.
                if (repo.userByUid(gate.uid) == null) {
                    onResult(
                        tr("تعذّر حفظ حساب المدير على هذا الجهاز — حاول مجدداً")
                    )
                    return@launch
                }
            }
            // Own cloud membership row (best effort: if Firestore
            // rules are not published yet, manager sign-in retries
            // this automatically — see ensureManagerMemberships).
            memberships.writeMembership(
                ShopMembership(
                    uid = gate.uid,
                    ownerUid = gate.uid,
                    role = Roles.MANAGER,
                    name = name.trim(),
                    email = gate.email,
                    active = true
                )
            )
            // Business-type onboarding preset chosen in setup; a
            // failure here must not block entering the app (it can
            // be changed later in Settings).
            try {
                repo.applyBusinessPreset(
                    BusinessTypes.preset(businessTypeId)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Non-fatal: Settings can apply it later.
            }
            onResult(null)
        }
    }

    /**
     * Manager creates an employee account from inside the app. The Firebase
     * account is created on a secondary FirebaseApp instance so the
     * manager's session is untouched; the employee receives a verification
     * email and signs in with the temporary password.
     * onResult(null) on success, else an Arabic error message.
     */
    fun createEmployee(
        name: String,
        email: String,
        temporaryPassword: String,
        onResult: (String?) -> Unit
    ) {
        if (!AccountAccess.canManageEmployees(_currentUser.value)) {
            onResult(tr("إنشاء حسابات الموظفين للمدير فقط"))
            return
        }
        val cleanEmail = email.trim()
        when {
            name.isBlank() -> { onResult(tr("اكتب اسم الموظف")); return }
            !cleanEmail.contains("@") || !cleanEmail.contains(".") -> {
                onResult(tr("صيغة الإيميل غير صحيحة")); return
            }
            temporaryPassword.length < 6 -> {
                onResult(tr("كلمة السر المؤقتة يجب أن تكون 6 أحرف أو أكثر")); return
            }
            users.value.any { it.email.equals(cleanEmail, ignoreCase = true) } -> {
                onResult(tr("هذا الإيميل مرتبط بمستخدم على هذا الجهاز مسبقاً")); return
            }
            users.value.any {
                it.name.trim().equals(name.trim(), ignoreCase = true)
            } -> {
                onResult(
                    trf(
                        "يوجد مستخدم بنفس الاسم %s — اختر اسماً مختلفاً",
                        name.trim()
                    )
                ); return
            }
        }
        viewModelScope.launch {
            firebaseAuth.createEmployeeAccount(cleanEmail, temporaryPassword)
                .onSuccess { created ->
                    try {
                        repo.createUser(
                            User(
                                uid = created.uid,
                                name = name.trim(),
                                email = created.email,
                                role = Roles.EMPLOYEE,
                                active = true,
                                ownerUid =
                                    _currentUser.value?.uid ?: ""
                            )
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // The Firebase account exists but linking it to
                        // this shop failed. Do not crash and do not tell
                        // the manager to re-create it (same email would
                        // fail as already-in-use); give a recovery path.
                        if (repo.userByUid(created.uid) == null) {
                            onResult(
                                tr("أُنشئ حساب الموظف في Firebase لكن تعذّر ربطه بهذا المحل — ") +
                                    tr("لا تنشئه مجدداً بنفس الإيميل، احتفظ بالإيميل وكلمة السر المؤقتة وراجع الدعم لربطه")
                            )
                            return@onSuccess
                        }
                    }
                    // Cloud membership so the employee finds this
                    // shop when signing in on their own phone.
                    val managerUid = _currentUser.value?.uid ?: ""
                    val membershipError = if (managerUid.isBlank()) {
                        tr("تعذّر ربط الموظف سحابياً بالمحل")
                    } else {
                        memberships.writeMembership(
                            ShopMembership(
                                uid = created.uid,
                                ownerUid = managerUid,
                                role = Roles.EMPLOYEE,
                                name = name.trim(),
                                email = created.email,
                                active = true
                            )
                        )
                    }
                    audit(
                        AuditActions.EMPLOYEE_CREATE,
                        name.trim() + " (" + created.email + ")"
                    )
                    showMessage(
                        when {
                            membershipError != null ->
                                tr("تم إنشاء حساب الموظف محلياً، لكن تعذّر ربطه سحابياً بالمحل — ") +
                                    membershipError +
                                    tr(" سيُعاد الربط تلقائياً عند دخولك التالي كمدير.")
                            created.verificationEmailSent ->
                                tr("تم إنشاء حساب الموظف — أرسلنا رابط التأكيد إلى إيميله، ويقدر يدخل من هاتفه بعد التأكيد")
                            else ->
                                tr("تم إنشاء حساب الموظف، لكن تعذّر إرسال رابط التأكيد — ") +
                                    tr("يقدر يطلب رابطاً جديداً من شاشة تأكيد الإيميل")
                        }
                    )
                    onResult(null)
                }
                .onFailure { onResult(firebaseAuth.arabicError(it)) }
        }
    }

    /**
     * Manager links an EXISTING account by email: writes an invite
     * the employee claims automatically on next sign-in (any
     * phone). No password is set or needed. onResult(null) on
     * success, else an Arabic error message.
     */
    fun linkExistingEmployee(
        name: String,
        email: String,
        onResult: (String?) -> Unit
    ) {
        val manager = _currentUser.value
        if (!AccountAccess.canManageEmployees(manager) ||
            manager == null
        ) {
            onResult(tr("ربط حسابات الموظفين للمدير فقط"))
            return
        }
        val normalized = ShopMemberships.normalizeEmail(email)
        when {
            name.isBlank() -> {
                onResult(tr("اكتب اسم الموظف")); return
            }
            normalized.isEmpty() -> {
                onResult(tr("صيغة الإيميل غير صحيحة")); return
            }
            normalized == ShopMemberships.normalizeEmail(manager.email) -> {
                onResult(tr("هذا إيميل المدير نفسه — لا يمكن ربطه كموظف"))
                return
            }
            users.value.any {
                ShopMemberships.normalizeEmail(it.email) == normalized
            } -> {
                onResult(tr("هذا الإيميل مرتبط بمستخدم في المحل مسبقاً"))
                return
            }
            users.value.any {
                it.name.trim().equals(name.trim(), ignoreCase = true)
            } -> {
                onResult(
                    trf(
                        "يوجد مستخدم بنفس الاسم %s — اختر اسماً مختلفاً",
                        name.trim()
                    )
                ); return
            }
        }
        viewModelScope.launch {
            val error = memberships.writeInvite(
                ShopInvite(
                    email = normalized,
                    ownerUid = manager.uid,
                    role = Roles.EMPLOYEE,
                    name = name.trim(),
                    active = true
                )
            )
            if (error != null) {
                onResult(error)
                return@launch
            }
            audit(
                AuditActions.EMPLOYEE_LINK,
                name.trim() + " (" + normalized + ")"
            )
            refreshShopMembers(manager, silent = true)
            showMessage(
                tr("تم ربط الإيميل — اطلب من الموظف تسجيل الدخول بحسابه من أي هاتف وسيجد المحل تلقائياً")
            )
            onResult(null)
        }
    }

    /** Manager cancels a pending employee invite. */
    fun cancelEmployeeInvite(invite: ShopInvite) {
        val manager = _currentUser.value
        if (!AccountAccess.canManageEmployees(manager) ||
            manager == null
        ) {
            return
        }
        viewModelScope.launch {
            val error = memberships.deleteInvite(invite.email)
            if (error != null) {
                showMessage(error)
                return@launch
            }
            _pendingInvites.value =
                _pendingInvites.value.filterNot {
                    it.email == invite.email
                }
            showMessage(tr("تم إلغاء دعوة ربط الموظف"))
        }
    }

    fun setUserActive(user: User, active: Boolean) {
        if (!AccountAccess.canModifyEmployee(_currentUser.value, user)) return
        audit(
            if (active) AuditActions.EMPLOYEE_ENABLE
            else AuditActions.EMPLOYEE_DISABLE,
            user.name + " (" + user.email + ")"
        )
        viewModelScope.launch {
            try {
                repo.updateUser(user.copy(active = active))
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر تحديث حالة الموظف — حاول مجدداً"))
                return@launch
            }
            // Mirror the flag to the cloud membership so it takes
            // effect on the employee's own phone too.
            val managerUid = _currentUser.value?.uid ?: ""
            val cloudError = if (managerUid.isBlank()) {
                null
            } else {
                memberships.writeMembership(
                    ShopMembership(
                        uid = user.uid,
                        ownerUid = managerUid,
                        role = Roles.EMPLOYEE,
                        name = user.name,
                        email = user.email,
                        active = active
                    )
                )
            }
            showMessage(
                when {
                    cloudError != null ->
                        (if (active) tr("تم تفعيل الموظف على هذا الجهاز، لكن تعذّر التحديث سحابياً — ")
                        else tr("تم إيقاف الموظف على هذا الجهاز، لكن تعذّر التحديث سحابياً — ")) +
                            cloudError
                    active -> tr("تم تفعيل الموظف")
                    else -> tr("تم إيقاف الموظف")
                }
            )
        }
    }

    /**
     * Removes the employee's local mapping (they can no longer enter this
     * shop). Their Firebase account itself is NOT deleted.
     */
    fun removeEmployee(user: User) {
        if (!AccountAccess.canModifyEmployee(_currentUser.value, user)) return
        audit(
            AuditActions.EMPLOYEE_REMOVE,
            user.name + " (" + user.email + ")"
        )
        viewModelScope.launch {
            try {
                repo.deleteUser(user)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّرت إزالة الموظف — حاول مجدداً"))
                return@launch
            }
            // Cloud membership is deactivated (not deleted) so the
            // employee's phone learns they were removed, and any
            // pending invite for their email is cancelled.
            val managerUid = _currentUser.value?.uid ?: ""
            var cloudError: String? = null
            if (managerUid.isNotBlank()) {
                cloudError = memberships.writeMembership(
                    ShopMembership(
                        uid = user.uid,
                        ownerUid = managerUid,
                        role = Roles.EMPLOYEE,
                        name = user.name,
                        email = user.email,
                        active = false
                    )
                )
                memberships.deleteInvite(user.email)
            }
            showMessage(
                if (cloudError != null) {
                    tr("تمت إزالة الموظف من هذا الجهاز، لكن تعذّر التحديث سحابياً — ") +
                        cloudError
                } else {
                    tr("تمت إزالة الموظف من هذا المحل")
                }
            )
        }
    }

    /** onResult(null) on success; otherwise a clear Arabic error message. */
    fun firebaseRegister(
        email: String,
        password: String,
        onResult: (String?) -> Unit
    ) {
        viewModelScope.launch {
            firebaseAuth.register(email.trim(), password)
                .onSuccess {
                    resolveAccountState()
                    onResult(null)
                }
                .onFailure { onResult(firebaseAuth.arabicError(it)) }
        }
    }

    /** onResult(null) on success; otherwise a clear Arabic error message. */
    fun firebaseLogin(
        email: String,
        password: String,
        onResult: (String?) -> Unit
    ) {
        viewModelScope.launch {
            firebaseAuth.login(email.trim(), password)
                .onSuccess {
                    resolveAccountState()
                    onResult(null)
                }
                .onFailure { onResult(firebaseAuth.arabicError(it)) }
        }
    }

    /** onResult(null) on success; otherwise a clear Arabic error message. */
    fun firebaseSendPasswordReset(email: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            firebaseAuth.sendPasswordReset(email.trim())
                .onSuccess { onResult(null) }
                .onFailure { onResult(firebaseAuth.arabicError(it)) }
        }
    }

    /** onResult(null) on success; otherwise a clear Arabic error message. */
    fun firebaseResendVerification(onResult: (String?) -> Unit) {
        viewModelScope.launch {
            firebaseAuth.resendVerification()
                .onSuccess { onResult(null) }
                .onFailure { onResult(firebaseAuth.arabicError(it)) }
        }
    }

    /**
     * "لقد أكدت حسابي": reloads the user and checks verification.
     * onResult(verified, errorMessage) — errorMessage is null unless the
     * check itself failed (e.g. no internet).
     */
    fun firebaseCheckVerified(onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            firebaseAuth.reloadAndCheckVerified()
                .onSuccess { verified ->
                    resolveAccountState()
                    onResult(verified, null)
                }
                .onFailure { onResult(false, firebaseAuth.arabicError(it)) }
        }
    }

    /** Sign out of the Firebase account; shop data stays on the device. */
    fun firebaseSignOut() {
        firebaseAuth.signOut()
        _currentUser.value = null
        clearUserScopedState()
        resolveAccountState()
        showMessage(tr("تم تسجيل الخروج"))
    }

    // ---- Snackbar messages ----
    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    fun showMessage(message: String) {
        _uiMessage.value = message
    }

    fun clearUiMessage() {
        _uiMessage.value = null
    }

    /**
     * Shows a repository failure to the user. The repository throws
     * IllegalStateException/IllegalArgumentException with a specific
     * Arabic message (insufficient stock, invalid promo, duplicate
     * barcode, customer with debt, invalid backup, ...); that message
     * is shown as-is (translated when it is a known string) instead
     * of crashing or failing silently. [fallback] (already translated
     * by the caller via tr) is used only
     * when the exception carries no message.
     */
    private fun showRepoError(e: Exception, fallback: String) {
        if (e is CancellationException) throw e
        val message = e.message?.takeIf { it.isNotBlank() }
        showMessage(if (message != null) trRepo(message) else fallback)
    }

    // ---- Cart (v1.9.0: variants, addons, weight, promo codes) ----
    private val _cart = MutableStateFlow<List<CartLine>>(emptyList())
    val cart: StateFlow<List<CartLine>> = _cart.asStateFlow()

    private val _discountMinor = MutableStateFlow(0L)
    val discountMinor: StateFlow<Long> = _discountMinor.asStateFlow()

    /**
     * Set when a tapped/scanned product needs a variant/addon choice;
     * the POS screen renders it as a bottom sheet. Null otherwise.
     */
    private val _pendingSelection = MutableStateFlow<PendingCartSelection?>(null)
    val pendingSelection: StateFlow<PendingCartSelection?> =
        _pendingSelection.asStateFlow()

    /**
     * Set when a sold-by-weight product is tapped/scanned; the POS
     * screen renders a weight-entry dialog for it. Null otherwise.
     */
    private val _pendingWeightProduct = MutableStateFlow<Product?>(null)
    val pendingWeightProduct: StateFlow<Product?> =
        _pendingWeightProduct.asStateFlow()

    /**
     * Set when a manager taps a plain product whose stock is zero;
     * the POS screen asks for the real quantity, saves it, then adds
     * the product to the cart. Employees never see this (stock edits
     * are manager-only); they get a clear out-of-stock message.
     */
    private val _pendingOutOfStockProduct =
        MutableStateFlow<Product?>(null)
    val pendingOutOfStockProduct: StateFlow<Product?> =
        _pendingOutOfStockProduct.asStateFlow()

    /**
     * Set when an expired product is about to enter the cart: the
     * POS must get an explicit confirmation first (never sell an
     * expired product silently). [expiredRetry] is the exact add
     * action to run if the cashier confirms.
     */
    private val _pendingExpiredProduct =
        MutableStateFlow<Product?>(null)
    val pendingExpiredProduct: StateFlow<Product?> =
        _pendingExpiredProduct.asStateFlow()
    private var expiredRetry: (() -> Unit)? = null

    fun confirmExpiredAdd() {
        val retry = expiredRetry
        expiredRetry = null
        _pendingExpiredProduct.value = null
        retry?.invoke()
    }

    fun cancelExpiredAdd() {
        expiredRetry = null
        _pendingExpiredProduct.value = null
        // A cancelled held-cart resume must still answer its
        // callback, so that path registers a cancellation hook.
        val hook = expiredCancelHook
        expiredCancelHook = null
        hook?.invoke()
    }

    private var expiredCancelHook: (() -> Unit)? = null

    private fun requestExpiredConfirmation(
        product: Product,
        onCancel: (() -> Unit)? = null,
        retry: () -> Unit
    ): CartAddResult {
        expiredRetry = retry
        expiredCancelHook = onCancel
        _pendingExpiredProduct.value = product
        return CartAddResult.EXPIRED_CONFIRMATION
    }

    /** Promo code currently applied to the cart (null = none). */
    private val _appliedPromo = MutableStateFlow<PromoCode?>(null)
    val appliedPromo: StateFlow<PromoCode?> = _appliedPromo.asStateFlow()

    /** Last promo validation error for the checkout sheet (Arabic). */
    private val _promoError = MutableStateFlow<String?>(null)
    val promoError: StateFlow<String?> = _promoError.asStateFlow()

    /**
     * Adds one unit of [product]. Weight products open the weight
     * dialog; products with variants or active addons open the
     * selection sheet; plain products go straight into the cart
     * (merging with an identical plain line). An expired product
     * first asks for explicit confirmation. Returns the
     * classified outcome so callers never claim a false success.
     */
    fun addToCart(product: Product): CartAddResult = proceedAddToCart(
        product = product,
        productVariants = variantsFor(product.id),
        productAddons = addonsFor(product.id),
        expiryConfirmed = false
    )

    private fun proceedAddToCart(
        product: Product,
        productVariants: List<ProductVariant>,
        productAddons: List<ProductAddon>,
        expiryConfirmed: Boolean
    ): CartAddResult {
        if (!expiryConfirmed &&
            Expiry.isExpired(product.expiryDate, System.currentTimeMillis())
        ) {
            return requestExpiredConfirmation(product) {
                proceedAddToCart(
                    product, productVariants, productAddons, true
                )
            }
        }
        if (product.soldByWeight) {
            _pendingWeightProduct.value = product
            return CartAddResult.NEEDS_CHOICE
        }
        // Zero stock must never fail silently (Moaz, 2026-12-15:
        // tapping the product did nothing). A manager is asked for
        // the real quantity and the product is then added; an
        // employee is told clearly to ask the manager. Variant
        // products with every variant empty get the same clear
        // message instead of a dead selection sheet.
        if (productVariants.isNotEmpty() &&
            productVariants.all { it.stock <= 0 }
        ) {
            showMessage(
                if (isManager()) {
                    trf(
                        "نفد من المخزون: %s — عدّل كميات الأنواع من تبويب المنتجات",
                        product.name
                    )
                } else {
                    trf(
                        "نفد من المخزون: %s — راجع المدير لتعديل المخزون",
                        product.name
                    )
                }
            )
            return CartAddResult.OUT_OF_STOCK
        }
        if (productVariants.isEmpty() && product.stock <= 0) {
            return if (isManager()) {
                _pendingOutOfStockProduct.value = product
                CartAddResult.NEEDS_CHOICE
            } else {
                showMessage(
                    trf(
                        "نفد من المخزون: %s — راجع المدير لتعديل المخزون",
                        product.name
                    )
                )
                CartAddResult.OUT_OF_STOCK
            }
        }
        if (productVariants.isNotEmpty() || productAddons.isNotEmpty()) {
            _pendingSelection.value = PendingCartSelection(
                product = product,
                variants = productVariants,
                addons = productAddons
            )
            return CartAddResult.NEEDS_CHOICE
        }
        return if (addLine(CartLine(product, 1))) {
            CartAddResult.ADDED
        } else {
            CartAddResult.OUT_OF_STOCK
        }
    }

    /**
     * Confirms the variant/addon sheet and adds the configured
     * line. The sheet stays open when the add is refused (stock
     * cap reached across cart lines) so the cashier sees the
     * refusal and can pick another variant instead of the sheet
     * closing as if it had worked.
     */
    fun confirmSelection(variant: ProductVariant?, addons: List<ProductAddon>) {
        val pending = _pendingSelection.value ?: return
        if (pending.variants.isNotEmpty() && variant == null) {
            showMessage(tr("اختر نوع المنتج أولاً"))
            return
        }
        val added = addLine(
            CartLine(
                product = pending.product,
                quantity = 1,
                variant = variant,
                addons = addons.filter { it.active }
            )
        )
        if (added) {
            _pendingSelection.value = null
        }
    }

    fun cancelPendingSelection() {
        _pendingSelection.value = null
    }

    fun cancelPendingWeight() {
        _pendingWeightProduct.value = null
    }

    fun cancelPendingOutOfStock() {
        _pendingOutOfStockProduct.value = null
    }

    /**
     * Manager entered the real quantity for a zero-stock product:
     * save it as the product stock, then add one unit to the cart.
     * The sale itself still revalidates stock in the repository, so
     * inventory can never go negative through this path.
     */
    fun confirmOutOfStockQuantity(quantity: Int) {
        val product = _pendingOutOfStockProduct.value ?: return
        if (!isManager()) {
            _pendingOutOfStockProduct.value = null
            showMessage(tr("تعديل المنتجات والأسعار للمدير فقط"))
            return
        }
        if (quantity <= 0) {
            showMessage(
                tr("المخزون يجب أن يكون رقماً صحيحاً لا يقل عن صفر")
            )
            return
        }
        _pendingOutOfStockProduct.value = null
        val updated = product.copy(stock = quantity)
        audit(
            AuditActions.PRODUCT_SAVE,
            product.name + " — stock=" + quantity
        )
        viewModelScope.launch {
            try {
                repo.saveProduct(updated)
            } catch (e: Exception) {
                showRepoError(
                    e,
                    tr("تعذّر حفظ المنتج — حاول مجدداً")
                )
                return@launch
            }
            autoSync()
            // Addons still get their selection sheet; plain products
            // go straight into the cart with the fresh stock.
            val productAddons = addonsFor(updated.id)
            if (productAddons.isNotEmpty()) {
                _pendingSelection.value = PendingCartSelection(
                    product = updated,
                    variants = emptyList(),
                    addons = productAddons
                )
            } else if (addLine(CartLine(updated, 1))) {
                showMessage(trf("تمت إضافة %s", updated.name))
            }
        }
    }

    /**
     * Price of [weightGrams] of a by-weight product whose
     * [Product.priceMinor] is the price per kilogram:
     * round(pricePerKgMinor * grams / 1000), half-up, minor units.
     */
    fun weightPriceMinor(product: Product, weightGrams: Int): Long {
        if (weightGrams <= 0 || product.priceMinor <= 0L) return 0L
        // BigDecimal: price-per-kg * grams can overflow a Long.
        val exact = java.math.BigDecimal(product.priceMinor)
            .multiply(java.math.BigDecimal(weightGrams.toLong()))
            .divide(
                java.math.BigDecimal(1000L), 0,
                java.math.RoundingMode.HALF_UP
            )
        return try {
            exact.longValueExact()
        } catch (e: ArithmeticException) {
            Long.MAX_VALUE
        }
    }

    /**
     * Adds a by-weight line. Weight lines always have quantity 1 and
     * an explicit [CartLine.linePriceMinor]; two weight lines never
     * merge, so each weighed portion stays its own invoice line.
     */
    fun addWeightLine(product: Product, weightGrams: Int): Boolean {
        _pendingWeightProduct.value = null
        if (weightGrams <= 0) {
            showMessage(tr("أدخل وزناً صحيحاً أكبر من صفر"))
            return false
        }
        val line = CartLine(
            product = product,
            quantity = 1,
            weightGrams = weightGrams,
            linePriceMinor = weightPriceMinor(product, weightGrams)
        )
        _cart.value = _cart.value + line
        showMessage(trf("تمت إضافة %s", product.name))
        return true
    }

    /**
     * Adds a scale-barcode line whose price is embedded in the
     * barcode (valueType = price). [weightGrams] may be 0 when the
     * scale label carries only a price.
     */
    private fun addEmbeddedPriceLine(
        product: Product,
        weightGrams: Int,
        embeddedPriceMinor: Long
    ): Boolean {
        val line = CartLine(
            product = product,
            quantity = 1,
            weightGrams = weightGrams.coerceAtLeast(0),
            linePriceMinor = embeddedPriceMinor.coerceAtLeast(0L)
        )
        _cart.value = _cart.value + line
        audit(
            "SCALE_PRICE_LINE",
            product.name + " embedded=" + embeddedPriceMinor
        )
        showMessage(trf("تمت إضافة %s", product.name))
        return true
    }

    /** Stock cap for a line: variant stock, else product stock. */
    private fun stockCap(line: CartLine): Int =
        line.variant?.stock ?: line.product.stock

    /** True when two lines are the same configuration and may merge. */
    private fun sameConfiguration(a: CartLine, b: CartLine): Boolean =
        a.product.id == b.product.id &&
            a.variant?.id == b.variant?.id &&
            a.addons.map { it.id }.sorted() == b.addons.map { it.id }.sorted() &&
            a.weightGrams == 0 && b.weightGrams == 0 &&
            a.linePriceMinor == null && b.linePriceMinor == null

    /**
     * Quantity of [line]'s stock pool already in the cart, across
     * ALL configurations: variant lines draw on that variant's
     * stock, plain/addon lines on the product's stock. The cap is
     * for the pool total, not per configuration — two addon
     * variants of one product must not each take the full stock.
     */
    private fun cartPoolQuantity(line: CartLine): Int =
        _cart.value.filter { existing ->
            existing.weightGrams == 0 &&
                existing.linePriceMinor == null &&
                if (line.variant != null) {
                    existing.variant?.id == line.variant.id
                } else {
                    existing.product.id == line.product.id &&
                        existing.variant == null
                }
        }.sumOf { it.quantity }

    /**
     * Inserts [line], merging quantity into an existing line with
     * the identical variant + addons configuration. Different
     * variants or addon sets stay separate lines, but the stock
     * cap applies to the pool total across lines. Returns true
     * only when something actually entered the cart.
     */
    private fun addLine(line: CartLine): Boolean {
        val cap = stockCap(line)
        if (cap <= 0) {
            showMessage(trf("نفد من المخزون: %s", line.product.name))
            return false
        }
        val alreadyInCart = cartPoolQuantity(line)
        val allowed = cap - alreadyInCart
        if (allowed <= 0) {
            showMessage(
                trf(
                    "بلغت حد المخزون المتاح: %s (%s في السلة)",
                    line.product.name, alreadyInCart
                )
            )
            return false
        }
        val toAdd = minOf(line.quantity, allowed)
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { sameConfiguration(it, line) }
        if (index >= 0) {
            val existing = current[index]
            current[index] = existing.copy(
                quantity = existing.quantity + toAdd
            )
        } else {
            current.add(line.copy(quantity = toAdd))
        }
        _cart.value = current
        return true
    }

    /**
     * Changes the quantity of one exact cart line (variant/addon
     * configuration included). Weight/embedded-price lines keep
     * quantity 1 — remove and re-weigh instead.
     */
    fun changeQuantity(line: CartLine, delta: Int) {
        if (line.weightGrams > 0 || line.linePriceMinor != null) return
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { sameConfiguration(it, line) }
        if (index < 0) return
        val existing = current[index]
        // The cap is the pool total across configurations, so this
        // line may only grow by what the pool still has free.
        val poolFree = stockCap(existing) - cartPoolQuantity(existing)
        val maxQty = existing.quantity + poolFree.coerceAtLeast(0)
        if (delta > 0 && existing.quantity >= maxQty) {
            showMessage(
                trf(
                    "بلغت حد المخزون المتاح: %s (%s في السلة)",
                    existing.product.name, cartPoolQuantity(existing)
                )
            )
            return
        }
        val newQty = (existing.quantity + delta).coerceIn(0, maxQty)
        if (newQty == 0) {
            current.removeAt(index)
        } else {
            current[index] = existing.copy(quantity = newQty)
        }
        _cart.value = current
    }

    /** Legacy product-id stepper: first plain line of the product. */
    fun changeQuantity(productId: Long, delta: Int) {
        val line = _cart.value.firstOrNull {
            it.product.id == productId && it.variant == null &&
                it.addons.isEmpty() && it.linePriceMinor == null
        } ?: return
        changeQuantity(line, delta)
    }

    /** Removes one exact cart line (one configuration). */
    fun removeFromCart(line: CartLine) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst {
            if (line.weightGrams > 0 || line.linePriceMinor != null) {
                it == line
            } else {
                sameConfiguration(it, line)
            }
        }
        if (index < 0) return
        current.removeAt(index)
        _cart.value = current
    }

    /** Legacy product-id removal: every line of the product. */
    fun removeFromCart(productId: Long) {
        _cart.value = _cart.value.filterNot { it.product.id == productId }
    }

    /** Employee manual-discount ceiling: 10% of the subtotal. */
    private fun employeeDiscountCapMinor(): Long = cartSubtotalMinor() / 10L

    fun setDiscountMinor(value: Long) {
        val clean = value.coerceAtLeast(0L)
        // Employees may discount at most 10% manually; managers are
        // uncapped. Promo-code discounts are separate and unaffected.
        // The final check also runs in completeSale (cart may shrink
        // after the discount was typed).
        if (!isManager() && cartSubtotalMinor() > 0L &&
            clean > employeeDiscountCapMinor()
        ) {
            _discountMinor.value = employeeDiscountCapMinor()
            showMessage(
                tr("خصم الموظف اليدوي بحد أقصى 10% من المجموع — راجع المدير لخصم أكبر")
            )
            return
        }
        _discountMinor.value = clean
    }

    fun cartSubtotalMinor(): Long = SaleCalculator.subtotal(
        _cart.value.map { it.unitPriceMinor to it.quantity }
    )

    // ---- Promo codes (v1.9.0; applying is allowed for employees) ----

    /**
     * Validates and applies a promo code. Errors are Arabic, shown in
     * the checkout sheet ([promoError]) and as a snackbar message.
     */
    fun applyPromo(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) {
            _promoError.value = tr("اكتب كود الخصم أولاً")
            return
        }
        if (_cart.value.isEmpty()) {
            _promoError.value = tr("السلة فارغة — اختر منتجاً أولاً")
            return
        }
        viewModelScope.launch {
            val promo = repo.promoByCode(clean)
                ?: if (clean != clean.uppercase()) {
                    repo.promoByCode(clean.uppercase())
                } else {
                    null
                }
            val error = when {
                promo == null -> tr("كود الخصم غير موجود")
                !promo.active -> tr("كود الخصم غير مفعّل")
                promo.expiryAt > 0L &&
                    promo.expiryAt < System.currentTimeMillis() ->
                    tr("انتهت صلاحية كود الخصم")
                promo.usageLimit > 0 && promo.usedCount >= promo.usageLimit ->
                    tr("تم استنفاد عدد مرات استخدام كود الخصم")
                cartSubtotalMinor() < promo.minTotalMinor -> trf(
                    "كود الخصم يحتاج سلة بقيمة %s على الأقل",
                    MoneyMath.format(promo.minTotalMinor, baseCurrency.value)
                )
                else -> null
            }
            if (error != null || promo == null) {
                _promoError.value = error
                if (error != null) showMessage(error)
            } else {
                _appliedPromo.value = promo
                _promoError.value = null
                showMessage(trf("تم تطبيق كود الخصم %s", promo.code))
            }
        }
    }

    fun removePromo() {
        _appliedPromo.value = null
        _promoError.value = null
    }

    /**
     * Discount granted by the applied promo, in minor units.
     * Percent promos take [PromoCode.value] (percent x100) of the
     * subtotal, rounded half-up; fixed promos take the value as
     * minor units. The result is capped so manual discount + promo
     * discount never exceed the subtotal (promo applies after the
     * manual discount). Returns 0 when the promo no longer qualifies
     * (cart shrank below its minimum, expired, exhausted, inactive),
     * so a stale promo never discounts or consumes a use.
     */
    fun promoDiscountMinor(): Long {
        val promo = _appliedPromo.value ?: return 0L
        val subtotal = cartSubtotalMinor()
        if (!promo.active || subtotal <= 0L) return 0L
        if (promo.expiryAt > 0L &&
            promo.expiryAt < System.currentTimeMillis()
        ) {
            return 0L
        }
        if (promo.usageLimit > 0 && promo.usedCount >= promo.usageLimit) {
            return 0L
        }
        if (subtotal < promo.minTotalMinor) return 0L
        return SaleCalculator.promoDiscount(
            promo.type, promo.value, subtotal, _discountMinor.value
        )
    }

    /** Total after manual discount, then promo discount. */
    fun cartTotalMinor(): Long {
        val subtotal = cartSubtotalMinor()
        val afterManual = SaleCalculator.total(subtotal, _discountMinor.value)
        return (afterManual - promoDiscountMinor()).coerceAtLeast(0L)
    }

    /** Clears cart, manual discount, promo and pending POS dialogs. */
    private fun clearCartState() {
        _cart.value = emptyList()
        _discountMinor.value = 0L
        _appliedPromo.value = null
        _promoError.value = null
        _pendingSelection.value = null
        _pendingWeightProduct.value = null
    }

    /**
     * Completes the sale and returns the new sale id (or -1).
     * The cart is cleared on success.
     */
    fun completeSale(
        customerId: Long?,
        paymentMethod: String,
        paidMinor: Long,
        cashPaidMinor: Long = -1L,
        transferPaidMinor: Long = 0L,
        creditMinor: Long = -1L,
        loyaltyPointsRedeemed: Long = 0L,
        onDone: (Long) -> Unit
    ) {
        val lines = _cart.value
        if (lines.isEmpty()) {
            onDone(-1L)
            return
        }
        // Employee manual-discount cap (10% of subtotal), re-checked at
        // sale time because the cart may have shrunk since it was typed.
        if (!isManager() &&
            _discountMinor.value > employeeDiscountCapMinor()
        ) {
            showMessage(
                tr("خصم الموظف اليدوي بحد أقصى 10% من المجموع — راجع المدير لخصم أكبر")
            )
            onDone(-1L)
            return
        }
        // Loyalty redemption preview (the repository re-validates
        // balance/settings inside its transaction): discount is
        // capped by the customer's balance and the amount due.
        val loyaltyCustomer = customers.value.firstOrNull {
            it.id == customerId
        }
        val loyaltyPoints = if (loyaltyCustomer != null) {
            minOf(
                loyaltyPointsRedeemed.coerceAtLeast(0L),
                LoyaltyMath.maxRedeemablePoints(
                    loyaltySettings.value,
                    loyaltyCustomer.loyaltyPoints,
                    cartTotalMinor()
                )
            )
        } else {
            0L
        }
        if (loyaltyPointsRedeemed > 0L && loyaltyPoints <= 0L) {
            showMessage(
                tr("رصيد نقاط العميل لا يكفي للاستبدال — راجع النقاط أو اختر العميل")
            )
            onDone(-1L)
            return
        }
        val loyaltyDiscount = LoyaltyMath.redeemDiscountMinor(
            loyaltySettings.value, loyaltyPoints, cartTotalMinor()
        )
        // Underpayment guard: cash/transfer must cover the total unless
        // the remainder is explicitly assigned to credit for a customer.
        // (Previously the shortfall silently vanished: paid < total with
        // creditMinor = 0.)
        val totalMinor = (cartTotalMinor() - loyaltyDiscount)
            .coerceAtLeast(0L)
        val paidCoverMinor = if (cashPaidMinor >= 0L) {
            cashPaidMinor.coerceAtLeast(0L) +
                transferPaidMinor.coerceAtLeast(0L)
        } else {
            paidMinor.coerceAtLeast(0L)
        }
        // creditMinor = -1 is the legacy "remainder is credit" signal,
        // honoured only for an explicit credit sale; for cash/transfer
        // it is exactly the silent underpayment rejected below.
        val creditCoverMinor = when {
            creditMinor >= 0L -> creditMinor
            paymentMethod == "credit" ->
                (totalMinor - paidCoverMinor).coerceAtLeast(0L)
            else -> 0L
        }
        val underpaid = when (paymentMethod) {
            "cash", "transfer" ->
                paidCoverMinor < totalMinor &&
                    !(creditCoverMinor > 0L && customerId != null &&
                        paidCoverMinor + creditCoverMinor >= totalMinor)
            "credit", "split" ->
                paidCoverMinor + creditCoverMinor < totalMinor ||
                    (creditCoverMinor > 0L && customerId == null) ||
                    (paymentMethod == "credit" &&
                        paidCoverMinor < totalMinor && customerId == null)
            else -> true
        }
        // A transfer (or split/credit allocation) above the total
        // must be rejected explicitly: the excess is not change
        // and must not silently vanish or become credit. Cash
        // overpayment stays allowed as change.
        val overpaidNonCash = when (paymentMethod) {
            "transfer" -> paidCoverMinor > totalMinor
            "credit", "split" ->
                paidCoverMinor + creditCoverMinor > totalMinor
            else -> false
        }
        if (overpaidNonCash) {
            showMessage(
                tr("المبلغ المدفوع بالتحويل أكبر من الإجمالي — راجع المبلغ، الزيادة لا تُحفظ")
            )
            onDone(-1L)
            return
        }
        if (paidMinor < 0L || cashPaidMinor < -1L ||
            transferPaidMinor < 0L || creditMinor < -1L || underpaid
        ) {
            showMessage(
                if (paymentMethod == "credit" || creditCoverMinor > 0L) {
                    tr("اختر العميل أولاً ووزّع كامل المبلغ قبل إتمام البيع")
                } else {
                    tr("المبلغ المستلم أقل من الإجمالي — أكمل المبلغ أو اختر البيع بالدين مع عميل")
                }
            )
            onDone(-1L)
            return
        }
        // Promo snapshot: the code is only sent (and a use consumed)
        // when it actually grants a discount on this cart.
        val promoDiscount = promoDiscountMinor()
        val promoCode = if (promoDiscount > 0L) {
            _appliedPromo.value?.code ?: ""
        } else {
            ""
        }
        val discountSnapshot = _discountMinor.value
        viewModelScope.launch {
            // The repository re-validates stock and the promo inside
            // its transaction and throws an Arabic error when either
            // no longer holds; surface it and always call onDone so
            // the POS saving state can never stick.
            val id = try {
                repo.completeSale(
                    lines = lines,
                    customerId = customerId,
                    paymentMethod = paymentMethod,
                    discountMinor = discountSnapshot,
                    paidMinor = paidMinor,
                    currencyCode = baseCurrency.value.code,
                    soldByName = _currentUser.value?.name ?: "",
                    cashPaidMinor = cashPaidMinor,
                    transferPaidMinor = transferPaidMinor,
                    creditMinor = creditMinor,
                    shiftId = currentShiftId(),
                    promoCode = promoCode,
                    promoDiscountMinor = promoDiscount,
                    loyaltyPointsRedeemed = loyaltyPoints
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر إتمام البيع — حاول مجدداً"))
                onDone(-1L)
                return@launch
            }
            if (id > 0) {
                clearCartState()
                showMessage(tr("تم البيع بنجاح"))
                autoSync()
                // Auto-print on the thermal printer when enabled (v1.8.0).
                // Failure only shows a message; selling is never blocked.
                val config = printerConfig.value
                if (config.autoPrint && config.isConfigured) {
                    printInvoiceThermal(getApplication(), id)
                }
            }
            onDone(id)
        }
    }

    // ---- Stocktake / inventory count (v1.10.15) ----
    // Any signed-in user may count and save a draft; only the
    // manager applies the adjustments to stock.
    val stocktakes: StateFlow<List<Stocktake>> = repo.stocktakes
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun stocktakeItems(stocktakeId: Long): List<StocktakeItem> =
        repo.stocktakeItems(stocktakeId)

    fun saveStocktakeDraft(
        existingId: Long?,
        counts: Map<Long, Int>,
        note: String,
        onResult: (Long?, String?) -> Unit
    ) {
        val user = _currentUser.value
        if (user == null) {
            onResult(null, tr("سجّل الدخول أولاً"))
            return
        }
        viewModelScope.launch {
            try {
                val id = repo.saveStocktakeDraft(
                    existingId, counts, note, user.name
                )
                showMessage(tr("تم حفظ مسودة الجرد"))
                autoSync()
                onResult(id, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.message?.takeIf { it.isNotBlank() }
                    ?.let { trRepo(it) }
                    ?: tr("تعذّر حفظ الجرد — حاول مجدداً")
                showMessage(message)
                onResult(null, message)
            }
        }
    }

    /** Manager-only: apply a stocktake draft's variances to stock. */
    fun applyStocktake(
        stocktakeId: Long,
        onResult: (Boolean) -> Unit
    ) {
        val user = _currentUser.value
        if (user == null || !user.isManager) {
            showMessage(tr("تطبيق الجرد على المخزون للمدير فقط"))
            onResult(false)
            return
        }
        viewModelScope.launch {
            try {
                val (changed, variance) =
                    repo.applyStocktake(stocktakeId, user.name)
                showMessage(
                    trf(
                        "تم تطبيق الجرد: عُدّل مخزون %s منتج (الفارق %s)",
                        changed, variance
                    )
                )
                autoSync()
                onResult(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر تطبيق الجرد — حاول مجدداً"))
                onResult(false)
            }
        }
    }

    // ---- Products (editing is manager-only) ----
    fun saveProduct(
        product: Product,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (!isManager()) {
            showMessage(tr("تعديل المنتجات والأسعار للمدير فقط"))
            onDone(false)
            return
        }
        audit(
            AuditActions.PRODUCT_SAVE,
            product.name + " — " +
                MoneyMath.format(product.priceMinor, baseCurrency.value)
        )
        viewModelScope.launch {
            try {
                repo.saveProduct(product)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حفظ المنتج — حاول مجدداً"))
                onDone(false)
                return@launch
            }
            showMessage(tr("تم حفظ المنتج"))
            autoSync()
            onDone(true)
        }
    }

    fun deleteProduct(
        product: Product,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (!isManager()) {
            onDone(false)
            return
        }
        audit(AuditActions.PRODUCT_DELETE, product.name)
        viewModelScope.launch {
            try {
                // The caller confirmed explicitly, naming any
                // stock that will be lost (see ProductsScreen).
                repo.deleteProduct(product, confirmedWithStock = true)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حذف المنتج — حاول مجدداً"))
                onDone(false)
                return@launch
            }
            showMessage(tr("تم حذف المنتج"))
            autoSync()
            onDone(true)
        }
    }

    fun searchProducts(q: String): StateFlow<List<Product>> =
        repo.searchProducts(q)
            .catch { e ->
                if (e is CancellationException) throw e
                if (e is Exception) showRepoError(
                    e, tr("تعذّرت قراءة بيانات المحل")
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Customers (add + record payment allowed for employees) ----
    fun saveCustomer(customer: Customer, onDone: (Long) -> Unit = {}) {
        // Employees may add new customers but never overwrite an
        // existing customer record; editing customers is manager-only.
        if (!isManager() && customer.id != 0L) {
            showMessage(tr("تعديل بيانات عميل موجود للمدير فقط"))
            onDone(0L)
            return
        }
        if (customer.id != 0L) {
            audit(
                AuditActions.CUSTOMER_EDIT,
                customer.name + " — " + customer.phone
            )
        }
        viewModelScope.launch {
            val id = try {
                repo.saveCustomer(customer)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حفظ العميل — حاول مجدداً"))
                onDone(0L)
                return@launch
            }
            onDone(id)
            autoSync()
        }
    }

    fun deleteCustomer(
        customer: Customer,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (!isManager()) {
            onDone(false)
            return
        }
        audit(AuditActions.CUSTOMER_DELETE, customer.name)
        viewModelScope.launch {
            try {
                // Throws when the customer still owes money.
                repo.deleteCustomer(customer)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حذف العميل — حاول مجدداً"))
                onDone(false)
                return@launch
            }
            showMessage(tr("تم حذف العميل"))
            autoSync()
            onDone(true)
        }
    }

    fun recordPayment(
        payment: Payment,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (payment.amountMinor <= 0L) {
            showMessage(tr("أدخل مبلغاً صحيحاً أكبر من صفر"))
            onDone(false)
            return
        }
        viewModelScope.launch {
            // Overpayment / advance payment becomes a signed
            // credit balance in the customer's favour (applied
            // to their next credit sale) — never rejected. With
            // a signed debt, payment - debt is the new credit.
            val debt = repo.customerDebt(payment.customerId)
            val creditAfter = payment.amountMinor - debt
            audit(
                AuditActions.DEBT_PAYMENT,
                MoneyMath.format(payment.amountMinor, baseCurrency.value) +
                    " — " + payment.method
            )
            try {
                repo.recordPayment(
                    payment.copy(
                        recordedByName = _currentUser.value?.name ?: ""
                    )
                )
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر تسجيل الدفعة — حاول مجدداً"))
                onDone(false)
                return@launch
            }
            if (creditAfter > 0L) {
                showMessage(
                    trf(
                        "تم تسجيل الدفعة — رصيد العميل الدائن الآن (%s)",
                        MoneyMath.format(
                            creditAfter, baseCurrency.value
                        )
                    )
                )
            } else {
                showMessage(tr("تم تسجيل الدفعة"))
            }
            onDone(true)
            autoSync()
        }
    }

    suspend fun customerDebt(customerId: Long): Long = repo.customerDebt(customerId)

    suspend fun customerById(customerId: Long): Customer? =
        repo.getCustomer(customerId)

    fun paymentsForCustomer(customerId: Long) = repo.paymentsForCustomer(customerId)

    // ---- Expenses (manager-only) ----
    fun addExpense(
        expense: Expense,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (!isManager()) {
            onDone(false)
            return
        }
        viewModelScope.launch {
            try {
                repo.addExpense(
                    expense.copy(
                        createdByName = _currentUser.value?.name ?: ""
                    )
                )
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر تسجيل المصروف — حاول مجدداً"))
                onDone(false)
                return@launch
            }
            showMessage(tr("تم تسجيل المصروف"))
            autoSync()
            onDone(true)
        }
    }

    fun deleteExpense(
        expense: Expense,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (!isManager()) {
            onDone(false)
            return
        }
        audit(
            AuditActions.EXPENSE_DELETE,
            expense.title + " — " +
                MoneyMath.format(expense.amountMinor, baseCurrency.value)
        )
        viewModelScope.launch {
            try {
                repo.deleteExpense(expense)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حذف المصروف — حاول مجدداً"))
                onDone(false)
                return@launch
            }
            showMessage(tr("تم حذف المصروف"))
            autoSync()
            onDone(true)
        }
    }

    // ---- Reports (manager-only, minor units) ----
    data class ReportData(
        val salesTotalMinor: Long,
        val profitMinor: Long,
        val expensesTotalMinor: Long,
        val outstandingDebtMinor: Long,
        val topSellers: List<TopSeller>,
        val dailyTotals: List<Pair<Long, Long>>, // day-start millis -> total minor
        val employeeStats: List<EmployeeStats> = emptyList(),
        val returnsTotalMinor: Long = 0L
    )

    private val _report = MutableStateFlow<ReportData?>(null)
    val report: StateFlow<ReportData?> = _report.asStateFlow()

    private val _reportPeriod = MutableStateFlow(ReportPeriod.MONTH)
    val reportPeriod: StateFlow<ReportPeriod> = _reportPeriod.asStateFlow()

    private val _reportLoading = MutableStateFlow(false)
    val reportLoading: StateFlow<Boolean> = _reportLoading.asStateFlow()

    private var reportJob: Job? = null
    private var reportGeneration = 0

    enum class ReportPeriod { TODAY, MONTH, LAST_14_DAYS }

    fun loadReport(period: ReportPeriod) {
        if (!isManager()) {
            _report.value = null
            return
        }
        _reportPeriod.value = period
        // Cancel the previous load so a slow earlier period can never
        // overwrite the period the manager picked last.
        reportJob?.cancel()
        val generation = ++reportGeneration
        _reportLoading.value = true
        reportJob = viewModelScope.launch {
            try {
                val cal = Calendar.getInstance()
                val end = cal.timeInMillis
                val start = when (period) {
                    ReportPeriod.TODAY -> {
                        cal.set(Calendar.HOUR_OF_DAY, 0)
                        cal.set(Calendar.MINUTE, 0)
                        cal.set(Calendar.SECOND, 0)
                        cal.set(Calendar.MILLISECOND, 0)
                        cal.timeInMillis
                    }
                    ReportPeriod.MONTH -> {
                        cal.set(Calendar.DAY_OF_MONTH, 1)
                        cal.set(Calendar.HOUR_OF_DAY, 0)
                        cal.set(Calendar.MINUTE, 0)
                        cal.set(Calendar.SECOND, 0)
                        cal.set(Calendar.MILLISECOND, 0)
                        cal.timeInMillis
                    }
                    ReportPeriod.LAST_14_DAYS -> {
                        // Calendar days: today plus the 13 days
                        // before it, from local midnight — not a
                        // rolling 14x24h window.
                        cal.add(Calendar.DAY_OF_YEAR, -13)
                        cal.set(Calendar.HOUR_OF_DAY, 0)
                        cal.set(Calendar.MINUTE, 0)
                        cal.set(Calendar.SECOND, 0)
                        cal.set(Calendar.MILLISECOND, 0)
                        cal.timeInMillis
                    }
                }
                val salesTotal = repo.totalSalesBetween(start, end)
                val profit = repo.totalProfitBetween(start, end)
                val expensesTotal = repo.totalExpensesBetween(start, end)
                val outstandingDebt = repo.totalOutstandingDebt()
                val top = repo.topSellersBetween(start, end)
                // Daily totals for the chart: the last 14
                // calendar days (today included), each bounded by
                // local midnights so DST-length days stay correct.
                val chartCal = Calendar.getInstance()
                chartCal.timeInMillis = end
                chartCal.set(Calendar.HOUR_OF_DAY, 0)
                chartCal.set(Calendar.MINUTE, 0)
                chartCal.set(Calendar.SECOND, 0)
                chartCal.set(Calendar.MILLISECOND, 0)
                chartCal.add(Calendar.DAY_OF_YEAR, -13)
                val dayStarts = (0 until 14).map {
                    val start = chartCal.timeInMillis
                    chartCal.add(Calendar.DAY_OF_YEAR, 1)
                    start
                }
                val chartEnd = chartCal.timeInMillis
                val salesList = repo.salesBetween(dayStarts.first(), end)
                val daily = dayStarts.mapIndexed { i, dayStart ->
                    val nextStart = if (i + 1 < dayStarts.size) {
                        dayStarts[i + 1]
                    } else {
                        chartEnd
                    }
                    val total = salesList
                        .filter { it.createdAt in dayStart until nextStart }
                        .sumOf { it.totalMinor }
                    dayStart to total
                }
                val data = ReportData(
                    salesTotal, profit, expensesTotal, outstandingDebt, top, daily,
                    employeeStats = repo.employeeStatsBetween(start, end),
                    returnsTotalMinor = repo.totalReturnsBetween(start, end)
                )
                // Only the latest request for the still-selected period wins.
                if (generation == reportGeneration &&
                    _reportPeriod.value == period
                ) {
                    _report.value = data
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation == reportGeneration) {
                    showRepoError(e, tr("تعذّر تحميل التقارير — حاول مجدداً"))
                }
            } finally {
                if (generation == reportGeneration) {
                    _reportLoading.value = false
                }
            }
        }
    }

    private fun startOfDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    // ---- Sync (Firestore, offline-first; never blocks sales) ----
    // Data syncs under the shop owner's (manager) account UID:
    // shops/{uid}/... in Firestore. No URL or key entry — the signed-in
    // account is the configuration. Since v1.10.15 employees sync
    // the same shop copy under the manager's UID via their cloud
    // membership, so shop data never forks into a second copy.
    val pendingSyncCount: StateFlow<Int> = repo.pendingSyncCount
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val lastSyncAt: StateFlow<Long> = settingsMap
        .map { it[SettingKeys.LAST_SYNC_AT]?.toLongOrNull() ?: 0L }
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _syncStatus = MutableStateFlow<String?>(null)
    val syncStatus: StateFlow<String?> = _syncStatus.asStateFlow()

    /** True once a sync has succeeded at least once on this device. */
    val syncEverSucceeded: StateFlow<Boolean> = lastSyncAt
        .map { it > 0L }
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Set when sync is requested again while one is already running;
    // the running loop re-runs once more instead of dropping the request
    // (a change made during a sync would otherwise wait for the next
    // trigger).
    private var pendingSync = false
    private var pendingSyncSilent = true

    /**
     * Shop owner UID sync runs under: the manager's own UID, or
     * for an employee the manager UID from their membership. ""
     * for a legacy employee row not yet linked to the cloud.
     */
    private fun syncOwnerUid(user: User): String =
        user.ownerUid.ifBlank { if (user.isManager) user.uid else "" }

    fun syncNow(silent: Boolean = false) {
        val user = _currentUser.value
        if (user == null || syncOwnerUid(user).isBlank()) {
            if (!silent) {
                showMessage(
                    tr("حسابك غير مرتبط سحابياً بالمحل بعد — اطلب من المدير فتح التطبيق بحسابه مرة واحدة لربطك")
                )
            }
            return
        }
        if (_syncing.value) {
            pendingSync = true
            if (!silent) pendingSyncSilent = false
            return
        }
        // Claim the flag synchronously so two calls in the same frame
        // cannot both start a sync.
        _syncing.value = true
        viewModelScope.launch {
            var runSilent = silent
            try {
                do {
                    pendingSync = false
                    pendingSyncSilent = true
                    val current = _currentUser.value
                    if (current == null ||
                        syncOwnerUid(current).isBlank()
                    ) {
                        break
                    }
                    when (val result =
                        repo.syncNow(syncOwnerUid(current))) {
                        is SyncResult.NotSignedIn -> {
                            _syncStatus.value =
                                tr("سجّل الدخول لتفعيل المزامنة")
                            if (!runSilent) {
                                showMessage(tr("سجّل الدخول أولاً"))
                            }
                        }
                        is SyncResult.Success -> {
                            _syncStatus.value = trf(
                                "تمت المزامنة: رُفع %s ونُزّل %s",
                                result.pushed, result.pulled
                            ) + quarantinedSuffix(result.quarantined)
                            if (!runSilent) showMessage(tr("تمت المزامنة بنجاح"))
                        }
                        is SyncResult.Partial -> {
                            _syncStatus.value = trf(
                                "مزامنة جزئية: رُفع %s — %s",
                                result.pushed, result.error
                            ) + quarantinedSuffix(result.quarantined)
                            if (!runSilent) {
                                showMessage(
                                    tr("تعذرت المزامنة كاملة، ستبقى البيانات محفوظة محلياً")
                                )
                            }
                        }
                        is SyncResult.Failed -> {
                            _syncStatus.value =
                                trf("فشلت المزامنة: %s", result.error)
                            if (!runSilent) {
                                showMessage(
                                    tr("فشلت المزامنة — البيانات محفوظة على الهاتف")
                                )
                            }
                        }
                    }
                    runSilent = pendingSyncSilent
                } while (pendingSync)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _syncStatus.value = trf(
                    "فشلت المزامنة: %s",
                    e.message?.takeIf { it.isNotBlank() } ?: tr("خطأ غير معروف")
                )
                if (!silent) {
                    showMessage(
                        tr("فشلت المزامنة — البيانات محفوظة على الهاتف")
                    )
                }
            } finally {
                pendingSync = false
                _syncing.value = false
            }
        }
    }

    private fun quarantinedSuffix(quarantined: Int): String =
        if (quarantined > 0) {
            trf(" — %s عنصر معزول بعد فشل متكرر", quarantined)
        } else {
            ""
        }

    /** Fire-and-forget sync after a change; silent and never blocking. */
    private fun autoSync() {
        // Employees sync too (under the manager's shop UID) once
        // their membership link exists.
        val user = _currentUser.value
        if (user != null && syncOwnerUid(user).isNotBlank()) {
            syncNow(silent = true)
        }
    }

    // ---- Demo data / wipe (manager-only) ----
    fun loadDemoData(onDone: () -> Unit = {}) {
        if (!isManager()) return
        audit(AuditActions.DEMO_DATA, tr("تحميل البيانات التجريبية"))
        viewModelScope.launch {
            try {
                repo.loadDemoData()
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر تحميل البيانات التجريبية — حاول مجدداً"))
                onDone()
                return@launch
            }
            clearCartState()
            _report.value = null
            showMessage(tr("تم تحميل البيانات التجريبية"))
            onDone()
        }
    }

    /** Removes only the known demo dataset; real shop data is kept. */
    fun removeDemoData(onDone: () -> Unit = {}) {
        if (!isManager()) return
        viewModelScope.launch {
            val removed = try {
                repo.removeDemoData()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حذف البيانات التجريبية — حاول مجدداً"))
                onDone()
                return@launch
            }
            clearCartState()
            _report.value = null
            showMessage(
                if (removed > 0) {
                    tr("تم حذف البيانات التجريبية")
                } else {
                    tr("لا توجد بيانات تجريبية")
                }
            )
            onDone()
        }
    }

    fun clearAllData(onDone: () -> Unit = {}) {
        if (!isManager()) return
        audit(AuditActions.CLEAR_DATA, tr("مسح كل بيانات المحل"))
        viewModelScope.launch {
            try {
                repo.clearAllData()
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر مسح البيانات — حاول مجدداً"))
                onDone()
                return@launch
            }
            clearCartState()
            _report.value = null
            _syncStatus.value = null
            showMessage(tr("تم مسح كل البيانات"))
            onDone()
        }
    }

    /** Prints (or reprints) the invoice for a sale via Android Print. */
    fun printInvoice(context: android.content.Context, saleId: Long) {
        viewModelScope.launch {
          try {
            val (sale, items) = repo.getSaleWithItems(saleId)
            if (sale == null) {
                showMessage(tr("الفاتورة غير موجودة"))
                return@launch
            }
            val invoiceCustomer = sale.customerId?.let { repo.getCustomer(it) }
            val customerName = invoiceCustomer?.name
            com.moaz.cashier.util.InvoicePrinter.print(
                context = context,
                shopName = displayShopName(shopName.value),
                phone = shopPhone.value,
                logoPath = shopLogoPath.value,
                currency = baseCurrency.value,
                sale = sale,
                items = items,
                customerName = customerName,
                customerPointsBalance = invoiceCustomer?.loyaltyPoints
            )
          } catch (e: CancellationException) {
            throw e
          } catch (t: Throwable) {
            showMessage(tr("تعذّرت الطباعة — حاول مجدداً"))
          }
        }
    }


    // ---- Thermal printer (v1.8.0) ----
    val printerConfig: StateFlow<PrinterConfig> = settingsMap
        .map { map ->
            PrinterConfig(
                connection = when (map[SettingKeys.PRINTER_TYPE]) {
                    "bluetooth" -> PrinterConnection.BLUETOOTH
                    "wifi" -> PrinterConnection.WIFI
                    "usb" -> PrinterConnection.USB
                    else -> PrinterConnection.NONE
                },
                bluetoothAddress = map[SettingKeys.PRINTER_BT_ADDRESS] ?: "",
                bluetoothName = map[SettingKeys.PRINTER_BT_NAME] ?: "",
                wifiIp = map[SettingKeys.PRINTER_IP] ?: "",
                wifiPort = map[SettingKeys.PRINTER_PORT]?.toIntOrNull() ?: 9100,
                usbVendorId = map[SettingKeys.PRINTER_USB_VENDOR]?.toIntOrNull() ?: 0,
                usbProductId = map[SettingKeys.PRINTER_USB_PRODUCT]?.toIntOrNull() ?: 0,
                usbName = map[SettingKeys.PRINTER_USB_NAME] ?: "",
                paperWidthMm = if (map[SettingKeys.PRINTER_PAPER] == "58") 58 else 80,
                autoPrint = map[SettingKeys.PRINTER_AUTO] == "1"
            )
        }
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrinterConfig())

    fun savePrinterConfig(config: PrinterConfig) {
        if (!isManager()) return
        viewModelScope.launch {
          try {
            repo.saveSetting(
                SettingKeys.PRINTER_TYPE,
                when (config.connection) {
                    PrinterConnection.BLUETOOTH -> "bluetooth"
                    PrinterConnection.WIFI -> "wifi"
                    PrinterConnection.USB -> "usb"
                    PrinterConnection.NONE -> "none"
                }
            )
            repo.saveSetting(SettingKeys.PRINTER_BT_ADDRESS, config.bluetoothAddress)
            repo.saveSetting(SettingKeys.PRINTER_BT_NAME, config.bluetoothName)
            repo.saveSetting(SettingKeys.PRINTER_IP, config.wifiIp.trim())
            repo.saveSetting(SettingKeys.PRINTER_PORT, config.wifiPort.toString())
            repo.saveSetting(SettingKeys.PRINTER_USB_VENDOR, config.usbVendorId.toString())
            repo.saveSetting(SettingKeys.PRINTER_USB_PRODUCT, config.usbProductId.toString())
            repo.saveSetting(SettingKeys.PRINTER_USB_NAME, config.usbName)
            repo.saveSetting(SettingKeys.PRINTER_PAPER, config.paperWidthMm.toString())
            repo.saveSetting(SettingKeys.PRINTER_AUTO, if (config.autoPrint) "1" else "0")
          } catch (e: Exception) {
            showRepoError(e, tr("تعذّر حفظ إعدادات الطابعة — حاول مجدداً"))
            return@launch
          }
            showMessage(tr("تم حفظ إعدادات الطابعة"))
        }
    }

    /** True when a thermal printer is configured (print buttons use it). */
    fun hasThermalPrinter(): Boolean = printerConfig.value.isConfigured

    // Serializes thermal prints so two jobs can never interleave bytes
    // on the same printer; rendering runs on Dispatchers.Default and
    // ThermalPrinter.printBitmap already converts/sends on Dispatchers.IO.
    private val printMutex = Mutex()

    private val _printing = MutableStateFlow(false)
    val printing: StateFlow<Boolean> = _printing.asStateFlow()

    private suspend fun <T> withPrintLock(block: suspend () -> T): T =
        printMutex.withLock {
            _printing.value = true
            try {
                block()
            } finally {
                _printing.value = false
            }
        }

    /** Prints an invoice on the thermal printer; reports via message. */
    fun printInvoiceThermal(context: android.content.Context, saleId: Long) {
        viewModelScope.launch {
            try {
            withPrintLock {
                val (sale, items) = repo.getSaleWithItems(saleId)
                if (sale == null) return@withPrintLock
                val invoiceCustomer =
                    sale.customerId?.let { repo.getCustomer(it) }
                val customerName = invoiceCustomer?.name
                val config = printerConfig.value
                val bitmap = withContext(Dispatchers.Default) {
                    ReceiptRenderer.renderInvoice(
                        dotsWidth = config.dotsWidth,
                        shopName = displayShopName(shopName.value),
                        phone = shopPhone.value,
                        logoPath = shopLogoPath.value,
                        currency = baseCurrency.value,
                        sale = sale,
                        items = items,
                        customerName = customerName,
                customerPointsBalance = invoiceCustomer?.loyaltyPoints
                    )
                }
                val result = ThermalPrinter.printBitmap(context, config, bitmap)
                showMessage(result.message)
            }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // Rendering a huge receipt can OOM (Error, not
                // Exception): report instead of crashing.
                showMessage(
                    tr("تعذّرت الطباعة — الفاتورة كبيرة جداً على ذاكرة الجهاز، جرّب طباعة PDF")
                )
            }
        }
    }

    /** Prints a return receipt / Z-report on the thermal printer. */
    fun printReceiptThermal(
        context: android.content.Context,
        title: String,
        rows: List<Pair<String, String?>>
    ) {
        viewModelScope.launch {
            try {
            withPrintLock {
                val config = printerConfig.value
                val bitmap = withContext(Dispatchers.Default) {
                    ReceiptRenderer.renderRows(
                        dotsWidth = config.dotsWidth,
                        shopName = displayShopName(shopName.value),
                        phone = shopPhone.value,
                        logoPath = shopLogoPath.value,
                        title = title,
                        rows = rows
                    )
                }
                val result = ThermalPrinter.printBitmap(context, config, bitmap)
                showMessage(result.message)
            }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                showMessage(
                    tr("تعذّرت الطباعة — الإيصال كبير جداً على ذاكرة الجهاز، جرّب طباعة PDF")
                )
            }
        }
    }

    fun testPrintThermal(context: android.content.Context, config: PrinterConfig) {
        viewModelScope.launch {
            try {
            withPrintLock {
                val bitmap = withContext(Dispatchers.Default) {
                    ReceiptRenderer.renderTest(
                        dotsWidth = config.dotsWidth,
                        shopName = displayShopName(shopName.value),
                        paperWidthMm = config.paperWidthMm
                    )
                }
                val result = ThermalPrinter.printBitmap(context, config, bitmap)
                showMessage(result.message)
            }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                showMessage(
                    tr("تعذّرت الطباعة التجريبية — تحقق من الطابعة وحاول مجدداً")
                )
            }
        }
    }

    /**
     * Smart print: thermal printer when configured, otherwise the
     * Android print framework. Used by reprint buttons.
     */
    fun printInvoiceSmart(context: android.content.Context, saleId: Long) {
        if (hasThermalPrinter()) {
            printInvoiceThermal(context, saleId)
        } else {
            printInvoice(context, saleId)
        }
    }

    // ---- Invoice PDF (v1.10.5): save via SAF, share via FileProvider ----

    private fun pdfFailureMessage(base: String): String {
        val detail = com.moaz.cashier.util.InvoicePrinter.lastPdfError
        return if (detail.isNullOrBlank()) base else "$base ($detail)"
    }

    /** Saves the premium A4 invoice as a real PDF at the SAF [uri]. */
    fun saveInvoicePdf(context: android.content.Context, uri: Uri, saleId: Long) {
        viewModelScope.launch {
            val (sale, items) = repo.getSaleWithItems(saleId)
            if (sale == null) {
                showMessage(tr("تعذّر حفظ الفاتورة PDF — حاول مجدداً"))
                return@launch
            }
            val invoiceCustomer = sale.customerId?.let { repo.getCustomer(it) }
            val customerName = invoiceCustomer?.name
            com.moaz.cashier.util.InvoicePrinter.saveInvoicePdf(
                context = context,
                uri = uri,
                shopName = displayShopName(shopName.value),
                phone = shopPhone.value,
                logoPath = shopLogoPath.value,
                currency = baseCurrency.value,
                sale = sale,
                items = items,
                customerName = customerName,
                customerPointsBalance = invoiceCustomer?.loyaltyPoints
            ) { ok ->
                showMessage(
                    if (ok) tr("تم حفظ الفاتورة PDF")
                    else pdfFailureMessage(tr("تعذّر حفظ الفاتورة PDF — حاول مجدداً"))
                )
            }
        }
    }

    /** Shares the invoice as a PDF file through the system share sheet. */
    fun shareInvoicePdf(context: android.content.Context, saleId: Long) {
        viewModelScope.launch {
            val (sale, items) = repo.getSaleWithItems(saleId)
            if (sale == null) {
                showMessage(tr("تعذّرت مشاركة ملف PDF — حاول مجدداً"))
                return@launch
            }
            val invoiceCustomer = sale.customerId?.let { repo.getCustomer(it) }
            val customerName = invoiceCustomer?.name
            com.moaz.cashier.util.InvoicePrinter.shareInvoicePdf(
                context = context,
                shopName = displayShopName(shopName.value),
                phone = shopPhone.value,
                logoPath = shopLogoPath.value,
                currency = baseCurrency.value,
                sale = sale,
                items = items,
                customerName = customerName,
                customerPointsBalance = invoiceCustomer?.loyaltyPoints
            ) { ok ->
                if (!ok) showMessage(pdfFailureMessage(tr("تعذّرت مشاركة ملف PDF — حاول مجدداً")))
            }
        }
    }

    /** Saves the return receipt as a PDF at the SAF [uri]. */
    fun saveReturnReceiptPdf(
        context: android.content.Context,
        uri: Uri,
        returnId: Long
    ) {
        viewModelScope.launch {
            val receipt = returnReceiptRows(returnId)
            if (receipt == null) {
                showMessage(tr("تعذّر حفظ إيصال المرتجع PDF — حاول مجدداً"))
                return@launch
            }
            val (title, rows) = receipt
            com.moaz.cashier.util.InvoicePrinter.saveReceiptPdf(
                context = context,
                uri = uri,
                shopName = displayShopName(shopName.value),
                phone = shopPhone.value,
                logoPath = shopLogoPath.value,
                title = title,
                rows = rows
            ) { ok ->
                showMessage(
                    if (ok) tr("تم حفظ إيصال المرتجع PDF")
                    else pdfFailureMessage(tr("تعذّر حفظ إيصال المرتجع PDF — حاول مجدداً"))
                )
            }
        }
    }

    /** Shares the return receipt as a PDF file. */
    fun shareReturnReceiptPdf(
        context: android.content.Context,
        returnId: Long
    ) {
        viewModelScope.launch {
            val receipt = returnReceiptRows(returnId)
            if (receipt == null) {
                showMessage(tr("تعذّرت مشاركة ملف PDF — حاول مجدداً"))
                return@launch
            }
            val (title, rows) = receipt
            val retCustomerId = (returns.value.firstOrNull { it.id == returnId }
                ?: repo.allReturnsOnce().firstOrNull { it.id == returnId })
                ?.customerId
            val retCustomerName = retCustomerId?.let {
                repo.getCustomer(it)?.name
            }
            com.moaz.cashier.util.InvoicePrinter.shareReceiptPdf(
                context = context,
                shopName = displayShopName(shopName.value),
                phone = shopPhone.value,
                logoPath = shopLogoPath.value,
                title = title,
                rows = rows,
                fileName = com.moaz.cashier.util.InvoicePrinter
                    .returnFileName(retCustomerName, returnId)
            ) { ok ->
                if (!ok) showMessage(pdfFailureMessage(tr("تعذّرت مشاركة ملف PDF — حاول مجدداً")))
            }
        }
    }

    /** Builds the printable/shareable invoice text for a completed sale. */
    suspend fun buildInvoiceText(saleId: Long): String {
        val (sale, items) = repo.getSaleWithItems(saleId)
        if (sale == null) return ""
        val invoiceCustomer = sale.customerId?.let { repo.getCustomer(it) }
            val customerName = invoiceCustomer?.name
        return com.moaz.cashier.util.InvoiceFormatter.format(
            shopName = displayShopName(shopName.value),
            currency = baseCurrency.value,
            phone = shopPhone.value,
            sale = sale,
            items = items,
            customerName = customerName,
                customerPointsBalance = invoiceCustomer?.loyaltyPoints
        )
    }

    // ---- v1.6.0: returns, shifts, held carts, audit, backup/export ----
    val returns: StateFlow<List<SaleReturn>> = repo.returns
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val heldCarts: StateFlow<List<HeldCart>> = repo.heldCarts
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLog: StateFlow<List<AuditLogEntry>> = repo.auditLog
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentShifts: StateFlow<List<Shift>> = repo.recentShifts
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is Exception) showRepoError(
                e, tr("تعذّرت قراءة بيانات المحل")
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _openShift = MutableStateFlow<Shift?>(null)
    val openShift: StateFlow<Shift?> = _openShift.asStateFlow()

    init {
        viewModelScope.launch {
            var shiftJob: kotlinx.coroutines.Job? = null
            _currentUser.collect { user ->
                shiftJob?.cancel()
                if (user == null) {
                    _openShift.value = null
                } else {
                    shiftJob = viewModelScope.launch {
                        try {
                            repo.openShift(user.uid).collect {
                                _openShift.value = it
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            showRepoError(
                                e, tr("تعذّرت قراءة بيانات المحل")
                            )
                        }
                    }
                }
            }
        }
    }

    private fun currentShiftId(): Long? = _openShift.value?.id

    fun cashMovements(shiftId: Long) = repo.cashMovements(shiftId)

    fun openShift(openingCashMinor: Long, onDone: (Boolean) -> Unit = {}) {
        val user = _currentUser.value ?: run { onDone(false); return }
        viewModelScope.launch {
            val result = try {
                repo.openShift(user, openingCashMinor)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر فتح الوردية — حاول مجدداً"))
                onDone(false)
                return@launch
            }
            if (result.created) {
                audit(
                    AuditActions.SHIFT_OPEN,
                    MoneyMath.format(
                        result.openingCashMinor, baseCurrency.value
                    )
                )
                showMessage(tr("تم فتح الوردية"))
            } else {
                // Already open: never announce a fresh opening
                // with the newly typed amount.
                showMessage(
                    trf(
                        "الوردية مفتوحة مسبقاً — النقد الافتتاحي المسجل (%s) لم يتغير",
                        MoneyMath.format(
                            result.openingCashMinor, baseCurrency.value
                        )
                    )
                )
            }
            onDone(true)
        }
    }

    fun addCashMovement(
        type: String,
        amountMinor: Long,
        reason: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val shift = _openShift.value ?: run {
            showMessage(tr("افتح وردية أولاً"))
            onDone(false)
            return
        }
        if (amountMinor <= 0) {
            showMessage(tr("أدخل مبلغاً صحيحاً أكبر من صفر"))
            onDone(false)
            return
        }
        if (reason.isBlank()) {
            showMessage(tr("اكتب سبب حركة الكاش"))
            onDone(false)
            return
        }
        audit(
            AuditActions.CASH_MOVEMENT,
            (if (type == "in") tr("إيداع") else tr("سحب")) + " " +
                MoneyMath.format(amountMinor, baseCurrency.value) +
                if (reason.isNotBlank()) " — " + reason.trim() else ""
        )
        viewModelScope.launch {
            try {
                repo.addCashMovement(
                    CashMovement(
                        shiftId = shift.id,
                        type = type,
                        amountMinor = amountMinor,
                        reason = reason.trim(),
                        createdByName = _currentUser.value?.name ?: ""
                    )
                )
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر تسجيل حركة الكاش — حاول مجدداً"))
                onDone(false)
                return@launch
            }
            showMessage(tr("تم تسجيل حركة الكاش"))
            onDone(true)
        }
    }

    suspend fun shiftSummary(shift: Shift) = repo.shiftSummary(shift)

    fun closeShift(
        countedCashMinor: Long,
        note: String,
        onDone: (CashierRepository.ShiftSummary?) -> Unit
    ) {
        val shift = _openShift.value ?: run { onDone(null); return }
        viewModelScope.launch {
            val summary = try {
                repo.closeShift(shift, countedCashMinor, note)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر إغلاق الوردية — حاول مجدداً"))
                onDone(null)
                return@launch
            }
            audit(
                AuditActions.SHIFT_CLOSE,
                trf(
                    "المتوقع %s — المعدود %s — الفرق %s",
                    MoneyMath.format(summary.expectedCashMinor, baseCurrency.value),
                    MoneyMath.format(countedCashMinor, baseCurrency.value),
                    MoneyMath.format(
                        summary.shift.differenceMinor ?: 0L, baseCurrency.value
                    )
                )
            )
            showMessage(tr("تم إغلاق الوردية"))
            onDone(summary)
        }
    }

    /**
     * Holds the current cart under [label] and clears the POS.
     *
     * Limitation (v1.9.0): the held-cart schema stores only
     * product + quantity per line, so variant/addon/weight
     * configuration and any applied promo code cannot be preserved
     * without a schema change. Such lines are held best-effort as
     * plain product lines and the cashier is warned; the promo is
     * dropped and must be re-applied after resuming.
     */
    fun holdCurrentCart(
        label: String,
        customerId: Long?,
        onDone: (Boolean) -> Unit = {}
    ) {
        val lines = _cart.value
        if (lines.isEmpty()) {
            showMessage(tr("السلة فارغة — اختر منتجاً أولاً"))
            onDone(false)
            return
        }
        val losesConfiguration = lines.any {
            it.variant != null || it.addons.isNotEmpty() ||
                it.weightGrams > 0 || it.linePriceMinor != null
        } || _appliedPromo.value != null
        viewModelScope.launch {
            val id = try {
                repo.holdCart(
                    label = label.ifBlank {
                        trf("فاتورة معلّقة %s", heldCarts.value.size + 1)
                    },
                    lines = lines,
                    customerId = customerId,
                    discountMinor = _discountMinor.value,
                    createdByName = _currentUser.value?.name ?: ""
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر تعليق الفاتورة — حاول مجدداً"))
                onDone(false)
                return@launch
            }
            if (id > 0) {
                clearCartState()
                showMessage(
                    if (losesConfiguration) {
                        tr(
                            "تم تعليق الفاتورة — تنبيه: النوع والإضافات " +
                                "والوزن وكود الخصم لا تُحفظ في الفاتورة " +
                                "المعلّقة، أعد اختيارها عند الاسترجاع"
                        )
                    } else {
                        tr("تم تعليق الفاتورة")
                    }
                )
                onDone(true)
            } else {
                showMessage(tr("تعذّر تعليق الفاتورة — حاول مجدداً"))
                onDone(false)
            }
        }
    }

    /** Employees may only touch their own held carts; managers any. */
    private fun canTouchHeldCart(held: HeldCart): Boolean =
        isManager() ||
            (held.createdByName.isNotBlank() &&
                held.createdByName == _currentUser.value?.name)

    /**
     * Resumes a held cart into the POS (replacing the current
     * cart). [onDone] receives (success, customerId): a failure
     * is (false, null) and must NOT clear the cashier's selected
     * customer or payment fields, while a successful resume of a
     * cart held without a customer is (true, null).
     */
    fun resumeHeldCart(
        held: HeldCart,
        onDone: (Boolean, Long?) -> Unit = { _, _ -> }
    ) = resumeHeldCartInternal(held, expiryConfirmed = false, onDone)

    private fun resumeHeldCartInternal(
        held: HeldCart,
        expiryConfirmed: Boolean,
        onDone: (Boolean, Long?) -> Unit
    ) {
        if (!canTouchHeldCart(held)) {
            showMessage(tr("هذه الفاتورة المعلّقة لموظف آخر — راجع المدير"))
            onDone(false, null)
            return
        }
        viewModelScope.launch {
            val loaded = try {
                repo.heldCartLines(held.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر استرجاع الفاتورة المعلّقة — حاول مجدداً"))
                onDone(false, null)
                return@launch
            }
            // A line whose product is now out of stock comes back
            // with quantity 0; never resume (or sell) a 0-quantity
            // line — drop it and warn the cashier by name.
            val dropped = loaded.filter { it.quantity <= 0 }
            val lines = loaded.filter { it.quantity > 0 }
            if (lines.isEmpty()) {
                showMessage(
                    if (dropped.isNotEmpty()) {
                        trf(
                            "نفد مخزون منتجات الفاتورة المعلّقة: %s — لم يتم استرجاعها",
                            dropped.joinToString("، ") { it.product.name }
                        )
                    } else {
                        tr("منتجات الفاتورة المعلّقة لم تعد موجودة")
                    }
                )
                onDone(false, null)
                return@launch
            }
            // Expired products in a held cart need the same
            // explicit confirmation as a fresh add.
            val expiredLine = lines.firstOrNull {
                Expiry.isExpired(
                    it.product.expiryDate, System.currentTimeMillis()
                )
            }
            if (!expiryConfirmed && expiredLine != null) {
                requestExpiredConfirmation(
                    product = expiredLine.product,
                    onCancel = { onDone(false, null) }
                ) {
                    resumeHeldCartInternal(held, true, onDone)
                }
                return@launch
            }
            _cart.value = lines
            _discountMinor.value = held.discountMinor
            // Held carts carry no promo (see holdCurrentCart).
            _appliedPromo.value = null
            _promoError.value = null
            try {
                repo.deleteHeldCart(held.id)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // The cart is already resumed; a failed delete only
                // leaves the held copy behind, so warn, do not crash.
                showRepoError(e, tr("تعذّر حذف الفاتورة المعلّقة بعد استرجاعها"))
                onDone(true, held.customerId)
                return@launch
            }
            showMessage(
                if (dropped.isNotEmpty()) {
                    trf(
                        "تم استرجاع الفاتورة المعلّقة — حُذفت أصناف نفد مخزونها: %s",
                        dropped.joinToString("، ") { it.product.name }
                    )
                } else {
                    tr("تم استرجاع الفاتورة المعلّقة")
                }
            )
            onDone(true, held.customerId)
        }
    }

    fun deleteHeldCart(held: HeldCart) {
        if (!canTouchHeldCart(held)) {
            showMessage(tr("هذه الفاتورة المعلّقة لموظف آخر — راجع المدير"))
            return
        }
        viewModelScope.launch {
            try {
                repo.deleteHeldCart(held.id)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر حذف الفاتورة المعلّقة — حاول مجدداً"))
                return@launch
            }
            showMessage(tr("تم حذف الفاتورة المعلّقة"))
        }
    }

    suspend fun saleWithItems(saleId: Long): Pair<Sale?, List<SaleItem>> =
        repo.getSaleWithItems(saleId)

    suspend fun returnableQty(item: SaleItem): Int = repo.returnableQty(item)

    fun createReturn(
        sale: Sale,
        lines: List<Triple<SaleItem, Int, Boolean>>,
        refundMethod: String,
        reason: String,
        onDone: (Long) -> Unit
    ) {
        // Employees may only return against their own sales.
        if (!isManager() &&
            (sale.soldByName.isBlank() ||
                sale.soldByName != _currentUser.value?.name)
        ) {
            showMessage(tr("إرجاع فاتورة موظف آخر للمدير فقط"))
            onDone(-1L)
            return
        }
        viewModelScope.launch {
            val id = try {
                repo.createReturn(
                    sale = sale,
                    lines = lines,
                    refundMethod = refundMethod,
                    reason = reason,
                    createdByName = _currentUser.value?.name ?: "",
                    shiftId = currentShiftId()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر تسجيل المرتجع — حاول مجدداً"))
                onDone(-1L)
                return@launch
            }
            if (id > 0) {
                audit(
                    AuditActions.SALE_RETURN,
                    trf("فاتورة %s — %s", sale.id, refundMethod)
                )
                showMessage(tr("تم تسجيل المرتجع"))
                autoSync()
            } else {
                showMessage(tr("اختر كمية صالحة للإرجاع"))
            }
            onDone(id)
        }
    }

    /** Void (cancel) a whole sale — manager only, audited. */
    fun voidSale(
        sale: Sale,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (!isManager()) {
            showMessage(tr("إلغاء الفواتير للمدير فقط"))
            onDone(false)
            return
        }
        audit(
            AuditActions.SALE_VOID,
            trf(
                "فاتورة %s — %s", sale.id,
                MoneyMath.format(sale.totalMinor, baseCurrency.value)
            )
        )
        viewModelScope.launch {
            try {
                // Throws when the sale already has returns recorded.
                repo.voidSale(sale.id)
            } catch (e: Exception) {
                showRepoError(e, tr("تعذّر إلغاء الفاتورة — حاول مجدداً"))
                onDone(false)
                return@launch
            }
            showMessage(tr("تم إلغاء الفاتورة"))
            autoSync()
            onDone(true)
        }
    }

    suspend fun productByBarcode(barcode: String): Product? =
        repo.productByBarcode(barcode)

    /** Scale-barcode configuration from settings (v1.9.0). */
    private fun scaleConfig(): ScaleConfig {
        val map = settingsMap.value
        return ScaleConfig(
            enabled = map[SettingKeys.SCALE_ENABLED] == "1" ||
                map[SettingKeys.SCALE_ENABLED].equals("true", ignoreCase = true),
            prefixes = (map[SettingKeys.SCALE_PREFIXES] ?: "20,21,22")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() },
            codeLength = map[SettingKeys.SCALE_CODE_LENGTH]?.toIntOrNull() ?: 5,
            valueType = map[SettingKeys.SCALE_VALUE_TYPE] ?: "weight",
            decimals = map[SettingKeys.SCALE_DECIMALS]?.toIntOrNull() ?: 3,
            // Price-mode scale labels embed a major-unit amount;
            // convert with the base currency's real minor factor
            // (1 / 100 / 1000), never a hard-coded 100.
            minorPerMajor = MoneyMath.minorPerMajor(baseCurrency.value.digits)
        )
    }

    /**
     * Adds a scanned/typed barcode to the cart and reports the
     * classified [CartAddResult] — success is claimed only when
     * a line really entered the cart (or a choice/confirmation
     * dialog opened). Resolution order (v1.9.0), always against
     * fresh repository data, never a possibly-stale UI snapshot:
     * 1. a product barcode (weight products open the weight
     *    dialog, variant/addon products open the selection sheet),
     * 2. a variant barcode (that variant is preselected/added),
     * 3. a scale barcode, when enabled in settings: decoded to a
     *    product by its scale code, then added as a weight line
     *    or an embedded-price line.
     */
    fun addScannedToCart(
        barcode: String,
        onResult: (CartAddResult) -> Unit
    ) {
        val code = barcode.trim()
        if (code.isEmpty()) {
            onResult(CartAddResult.NOT_FOUND)
            return
        }
        viewModelScope.launch {
            val result = try {
                addScannedInternal(code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(
                    e, tr("تعذّرت قراءة الباركود — حاول مجدداً")
                )
                CartAddResult.ERROR
            }
            onResult(result)
        }
    }

    private suspend fun addScannedInternal(code: String): CartAddResult {
        val product = repo.productByBarcode(code)
        if (product != null) {
            val freshVariants = repo.allVariantsOnce()
                .filter { it.productId == product.id }
            val freshAddons = repo.allAddonsOnce()
                .filter { it.productId == product.id && it.active }
            val result = proceedAddToCart(
                product, freshVariants, freshAddons,
                expiryConfirmed = false
            )
            if (result == CartAddResult.ADDED) {
                showMessage(trf("تمت إضافة %s", product.name))
            }
            return result
        }

        val variant = repo.variantByBarcode(code)
        if (variant != null) {
            val owner = repo.productById(variant.productId)
            if (owner == null) {
                showMessage(trf("لا يوجد منتج بالباركود %s", code))
                return CartAddResult.NOT_FOUND
            }
            if (Expiry.isExpired(
                    owner.expiryDate, System.currentTimeMillis()
                )
            ) {
                return requestExpiredConfirmation(owner) {
                    viewModelScope.launch {
                        addVariantLine(owner, variant)
                    }
                }
            }
            return addVariantLine(owner, variant)
        }

        val config = scaleConfig()
        val decoded = if (config.enabled) {
            ScaleBarcode.decode(code, config)
        } else {
            null
        }
        if (decoded != null) {
            val scaleProduct = repo.productByScaleCode(decoded.itemCode)
                ?: repo.allProductsOnce().firstOrNull {
                    it.scaleCode.isNotBlank() &&
                        it.scaleCode.trim().trimStart('0') ==
                        decoded.itemCode.trim().trimStart('0')
                }
            if (scaleProduct == null) {
                showMessage(
                    trf(
                        "لا يوجد منتج بكود الميزان %s",
                        decoded.itemCode
                    )
                )
                return CartAddResult.NOT_FOUND
            }
            if (Expiry.isExpired(
                    scaleProduct.expiryDate,
                    System.currentTimeMillis()
                )
            ) {
                return requestExpiredConfirmation(scaleProduct) {
                    addScaleLine(scaleProduct, decoded)
                }
            }
            return addScaleLine(scaleProduct, decoded)
        }

        showMessage(trf("لا يوجد منتج بالباركود %s", code))
        return CartAddResult.NOT_FOUND
    }

    private suspend fun addVariantLine(
        owner: Product,
        variant: ProductVariant
    ): CartAddResult {
        if (variant.stock <= 0) {
            showMessage(trf("نفد من المخزون: %s", owner.name))
            return CartAddResult.OUT_OF_STOCK
        }
        val freshAddons = repo.allAddonsOnce()
            .filter { it.productId == owner.id && it.active }
        if (freshAddons.isNotEmpty()) {
            _pendingSelection.value = PendingCartSelection(
                product = owner,
                variants = repo.allVariantsOnce()
                    .filter { it.productId == owner.id },
                addons = freshAddons,
                preselectedVariantId = variant.id
            )
            return CartAddResult.NEEDS_CHOICE
        }
        val added = addLine(
            CartLine(product = owner, quantity = 1, variant = variant)
        )
        if (!added) return CartAddResult.OUT_OF_STOCK
        showMessage(
            trf("تمت إضافة %s", owner.name + " — " + variant.name)
        )
        return CartAddResult.ADDED
    }

    private fun addScaleLine(
        scaleProduct: Product,
        decoded: com.moaz.cashier.util.ScaleDecoded
    ): CartAddResult = when {
        (decoded.embeddedPriceMinor ?: 0L) > 0L -> {
            addEmbeddedPriceLine(
                product = scaleProduct,
                weightGrams = decoded.weightGrams,
                embeddedPriceMinor = decoded.embeddedPriceMinor ?: 0L
            )
            CartAddResult.ADDED
        }
        decoded.weightGrams > 0 -> {
            if (addWeightLine(scaleProduct, decoded.weightGrams)) {
                CartAddResult.ADDED
            } else {
                CartAddResult.ERROR
            }
        }
        else -> {
            showMessage(tr("باركود الميزان لا يحمل وزناً أو سعراً"))
            CartAddResult.NOT_FOUND
        }
    }

    // ---- Backup / export (manager only) ----
    suspend fun buildBackupJson(): String? {
        if (!isManager()) return null
        // backupData() covers every table, including the v1.9 ones
        // (variants, addons, promo codes, suppliers, purchases,
        // supplier payments, held carts, audit log).
        val data = repo.backupData().copy(
            shopLogoBase64 = com.moaz.cashier.data.ShopLogoStore
                .readLogoBase64(shopLogoPath.value)
        )
        audit(AuditActions.BACKUP_EXPORT, shopName.value)
        return com.moaz.cashier.util.BackupManager.export(data, shopName.value)
    }

    // ---- Automatic daily backup (v1.15.2, manager only) ----
    // Inspired by competitor POS auto-backup: once a day, when the
    // manager opens the dashboard, a full backup JSON is written to
    // app-private storage (auto-backups/, newest 3 kept). It never
    // leaves the phone by itself; the manual export in Settings is
    // still how a copy gets off the device.
    private val _lastAutoBackupAt =
        kotlinx.coroutines.flow.MutableStateFlow(0L)
    val lastAutoBackupAt: kotlinx.coroutines.flow.StateFlow<Long> =
        _lastAutoBackupAt

    fun maybeAutoBackup() {
        if (!isManager()) return
        viewModelScope.launch {
            try {
                val last = repo.getSetting("auto_backup_at", "0")
                    .toLongOrNull() ?: 0L
                _lastAutoBackupAt.value = last
                val now = System.currentTimeMillis()
                if (now - last < 24L * 60 * 60 * 1000) return@launch
                val json = buildBackupJson() ?: return@launch
                val dir = java.io.File(
                    getApplication<Application>().filesDir,
                    "auto-backups"
                )
                if (!dir.exists()) dir.mkdirs()
                val stamp = java.text.SimpleDateFormat(
                    "yyyy-MM-dd", java.util.Locale.US
                ).format(java.util.Date(now))
// Atomic write: a crash mid-write must not truncate
                // the only copy of that day's backup.
                val tmpFile = java.io.File(dir, "cashier-auto-$stamp.json.tmp")
                tmpFile.writeText(json)
                val target = java.io.File(dir, "cashier-auto-$stamp.json")
                if (!tmpFile.renameTo(target)) {
                    target.writeText(json)
                    tmpFile.delete()
                }
                dir.listFiles()
                    ?.filter { it.name.startsWith("cashier-auto-") }
                    ?.sortedByDescending { it.lastModified() }
                    ?.drop(3)
                    ?.forEach { it.delete() }
                repo.saveSetting("auto_backup_at", now.toString())
                _lastAutoBackupAt.value = now
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Automatic backup must never disturb selling; the
                // manual export remains available in Settings.
            }
        }
    }

    /** One customer who owes the shop, for the debt reminder. */
    data class DebtReminder(
        val customerName: String,
        val debtMinor: Long,
        val oldestDebtDays: Long
    )

    /**
     * Customers with an outstanding balance, largest first, with
     * the age of their oldest unpaid credit sale (v1.15.2 debt
     * reminder, manager only).
     */
    suspend fun debtReminders(): List<DebtReminder> {
        if (!isManager()) return emptyList()
        val now = System.currentTimeMillis()
        val creditSales = repo.salesBetween(0L, now).filter {
            !it.voided && it.creditMinor > 0 && it.customerId != null
        }
        return repo.allCustomersOnce().mapNotNull { customer ->
            val debt = repo.customerDebt(customer.id)
            if (debt <= 0) return@mapNotNull null
            val settled = repo.allPaymentsOnce()
                .filter { it.customerId == customer.id }
                .sumOf { it.amountMinor } +
                repo.allReturnsOnce().filter {
                    it.customerId == customer.id &&
                        it.refundMethod == "debt"
                }.sumOf { it.totalMinor }
            var remainingSettled = settled
            var oldest: Long? = null
            for (sale in creditSales
                .filter { it.customerId == customer.id }
                .sortedBy { it.createdAt }) {
                if (remainingSettled >= sale.creditMinor) {
                    remainingSettled -= sale.creditMinor
                } else {
                    oldest = sale.createdAt
                    break
                }
            }
            DebtReminder(
                customerName = customer.name,
                debtMinor = debt,
                oldestDebtDays = if (oldest == null) 0L else
                    ((now - oldest) / (24L * 60 * 60 * 1000))
                        .coerceAtLeast(0L)
            )
        }.sortedByDescending { it.debtMinor }
    }

    fun restoreBackupJson(text: String, onDone: (Boolean) -> Unit) {
        if (!isManager()) {
            onDone(false)
            return
        }
        viewModelScope.launch {
            // Parse on IO (a big backup must not freeze the UI) and
            // catch Throwable: deeply nested / huge JSON can throw
            // StackOverflowError or OutOfMemoryError, not just
            // Exception. parseOrThrow gives the specific Arabic
            // reason; nothing is deleted on failure.
            val data = try {
                withContext(Dispatchers.IO) {
                    com.moaz.cashier.util.BackupManager.parseOrThrow(text)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (t is Exception) {
                    showRepoError(
                        t,
                        tr("الملف ليس نسخة احتياطية صالحة من CASHIER")
                    )
                } else {
                    showMessage(
                        tr("الملف كبير جداً أو تالف — تعذّرت قراءته، لم يتم حذف أي بيانات")
                    )
                }
                onDone(false)
                return@launch
            }
            try {
                // restoreBackup re-validates before deleting anything
                // and throws a localized error on a malformed backup.
                repo.restoreBackup(data)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (t is Exception) {
                    showRepoError(
                        t,
                        tr("تعذّرت استعادة النسخة الاحتياطية — لم يتم حذف أي بيانات")
                    )
                } else {
                    showMessage(
                        tr("الملف كبير جداً أو تالف — تعذّرت قراءته، لم يتم حذف أي بيانات")
                    )
                }
                onDone(false)
                return@launch
            }
            // Logo restore is SEPARATE from data restore: a logo
            // failure must not report the whole restore as failed
            // (the data is already restored at this point).
            var logoFailed = false
            try {
                val restoredLogo = com.moaz.cashier.data.ShopLogoStore
                    .writeLogoFromBase64(
                        getApplication(), data.shopLogoBase64
                    )
                if (restoredLogo != null) {
                    repo.saveSetting(
                        SettingKeys.SHOP_LOGO_PATH, restoredLogo
                    )
                } else {
                    val current = repo.getSetting(
                        SettingKeys.SHOP_LOGO_PATH, ""
                    )
                    if (com.moaz.cashier.data.ShopLogoStore
                            .loadBitmap(current) == null
                    ) {
                        repo.saveSetting(SettingKeys.SHOP_LOGO_PATH, "")
                    }
                    // A backup that carried a logo we could not
                    // write back counts as a logo failure.
                    if (!data.shopLogoBase64.isNullOrBlank()) {
                        logoFailed = true
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                logoFailed = true
            }
            clearCartState()
            _report.value = null
            audit(
                AuditActions.BACKUP_RESTORE,
                trf(
                    "%s منتج — %s فاتورة",
                    data.products.size, data.sales.size
                )
            )
            showMessage(
                if (logoFailed) {
                    tr("تمت استعادة النسخة الاحتياطية، لكن تعذّرت استعادة شعار المحل")
                } else {
                    tr("تمت استعادة النسخة الاحتياطية")
                }
            )
            autoSync()
            onDone(true)
        }
    }

    suspend fun buildSalesCsv(): String? {
        if (!isManager()) return null
        return com.moaz.cashier.util.CsvExporter.salesCsv(
            repo.allSalesOnce(),
            repo.allCustomersOnce().associate { it.id to it.name },
            baseCurrency.value
        )
    }

    suspend fun buildProductsCsv(): String? {
        if (!isManager()) return null
        return com.moaz.cashier.util.CsvExporter.productsCsv(
            repo.allProductsOnce(), baseCurrency.value
        )
    }

    suspend fun buildCustomersCsv(): String? {
        if (!isManager()) return null
        val customers = repo.allCustomersOnce()
        val debts = customers.associate { it.id to repo.customerDebt(it.id) }
        return com.moaz.cashier.util.CsvExporter.customersCsv(
            customers, debts, baseCurrency.value
        )
    }

    fun buildEmployeeStatsCsv(): String? {
        if (!isManager()) return null
        return com.moaz.cashier.util.CsvExporter.employeeStatsCsv(
            _report.value?.employeeStats ?: emptyList(),
            baseCurrency.value,
            _reportPeriod.value.name
        )
    }

    /** Printable return receipt rows for InvoicePrinter.printReceipt. */
    suspend fun returnReceiptRows(
        returnId: Long
    ): Pair<String, List<Pair<String, String?>>>? {
        val ret = returns.value.firstOrNull { it.id == returnId }
            ?: repo.allReturnsOnce().firstOrNull { it.id == returnId }
            ?: return null
        val items = repo.returnItems(returnId)
        val sale = repo.getSaleWithItems(ret.saleId).first
        val currency = if (sale != null)
            com.moaz.cashier.util.InvoiceFormatter
                .currencyForSale(baseCurrency.value, sale)
        else baseCurrency.value
        // A split debt+cash refund is two rows created together;
        // the receipt must show both portions and the full total.
        val portions = repo.allReturnsOnce().filter {
            it.saleId == ret.saleId &&
                kotlin.math.abs(it.createdAt - ret.createdAt) <= 2000L
        }.ifEmpty { listOf(ret) }
        val totalAll = portions.sumOf { it.totalMinor }
        val rows = mutableListOf<Pair<String, String?>>()
        rows.add(trf("مرتجع رقم %s", ret.id) to trf("من فاتورة %s", ret.saleId))
        var gross = 0L
        items.forEach { item ->
            val line = SaleCalculator.lineTotal(
                item.priceMinor, item.quantity)
            gross += line
            rows.add(
                item.productName + " × " + item.quantity to
                    MoneyMath.format(line, currency)
            )
        }
        if (gross > totalAll) rows.add(
            tr("خصم متناسب من الفاتورة") to
                MoneyMath.format(-(gross - totalAll), currency)
        )
        rows.add(
            tr("إجمالي المرتجع") to MoneyMath.format(totalAll, currency)
        )
        portions.forEach { portion ->
            rows.add(
                tr("طريقة الرد") to when (portion.refundMethod) {
                    "debt" -> tr("خصم من دين العميل")
                    "transfer" -> tr("تحويل")
                    else -> tr("نقداً")
                } + " " + MoneyMath.format(portion.totalMinor, currency)
            )
        }
        if (ret.reason.isNotBlank()) rows.add(tr("السبب") to ret.reason)
        if (ret.createdByName.isNotBlank()) {
            rows.add(tr("بواسطة") to ret.createdByName)
        }
        return tr("إيصال مرتجع") to rows
    }

    /** Printable Z-report rows for InvoicePrinter.printReceipt. */
    fun zReportRows(
        summary: CashierRepository.ShiftSummary
    ): Pair<String, List<Pair<String, String?>>> {
        val currency = baseCurrency.value
        fun money(minor: Long) = MoneyMath.format(minor, currency)
        val shift = summary.shift
        val rows = mutableListOf<Pair<String, String?>>()
        rows.add(tr("الكاشير") to shift.userName)
        rows.add(tr("عدد الفواتير") to summary.salesCount.toString())
        rows.add(tr("مبيعات نقدية") to money(summary.cashSalesMinor))
        rows.add(tr("مبيعات تحويل") to money(summary.transferSalesMinor))
        rows.add(tr("مبيعات بالدين") to money(summary.creditSalesMinor))
        rows.add(tr("مرتجعات نقدية") to money(summary.cashReturnsMinor))
        rows.add(
            tr("تحصيل ديون نقداً") to money(summary.debtCollectedCashMinor)
        )
        rows.add(
            tr("تحصيل ديون تحويل") to money(summary.debtCollectedTransferMinor)
        )
        rows.add(tr("مصروفات") to money(summary.expensesMinor))
        rows.add(
            tr("مدفوعات نقدية للموردين") to
                money(summary.supplierCashPaymentsMinor)
        )
        rows.add(tr("فكة افتتاحية") to money(shift.openingCashMinor))
        rows.add(tr("إدخال كاش") to money(summary.cashInMinor))
        rows.add(tr("إخراج كاش") to money(summary.cashOutMinor))
        rows.add(tr("الكاش المتوقع") to money(summary.expectedCashMinor))
        shift.countedCashMinor?.let {
            rows.add(tr("الكاش المعدود") to money(it))
        }
        shift.differenceMinor?.let {
            rows.add(tr("الفرق زيادة/نقص") to money(it))
        }
        if (shift.note.isNotBlank()) rows.add(tr("ملاحظة") to shift.note)
        return tr("تقرير إغلاق الوردية Z") to rows
    }
}
