package com.moaz.cashier.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moaz.cashier.auth.FirebaseAuthManager
import com.moaz.cashier.auth.FirebaseGateState
import com.moaz.cashier.auth.AccountAccess
import com.moaz.cashier.auth.AccountDecision
import com.moaz.cashier.auth.AccountState
import com.moaz.cashier.data.AuditActions
import com.moaz.cashier.data.AuditLogEntry
import com.moaz.cashier.data.BackupData
import com.moaz.cashier.data.CartLine
import com.moaz.cashier.data.CashMovement
import com.moaz.cashier.data.EmployeeStats
import com.moaz.cashier.data.HeldCart
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.data.SaleReturn
import com.moaz.cashier.data.Shift
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Defaults
import com.moaz.cashier.data.Expense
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
import com.moaz.cashier.sync.SyncResult
import com.moaz.cashier.ui.theme.ThemeMode
import com.moaz.cashier.util.ScaleBarcode
import com.moaz.cashier.util.ScaleConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
            repo.ensureCurrenciesSeeded()
            // Apply the saved UI language as early as possible.
            AppLanguage.current =
                repo.getSetting(SettingKeys.LANGUAGE, AppLanguage.ARABIC)
            // v1.5.0 one-time cleanup: demo rows the owner never added
            // must never appear in reports again.
            if (repo.getSetting("demo_cleanup_v150", "") != "done") {
                repo.removeDemoData()
                repo.saveSetting("demo_cleanup_v150", "done")
            }
        }
    }

    // ---- Lists (Room Flows -> StateFlow) ----
    val products: StateFlow<List<Product>> = repo.products
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<Customer>> = repo.customers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sales = repo.sales
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<Expense>> = repo.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lowStockProducts: StateFlow<List<Product>> = repo.lowStockProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Variants / addons / promo codes (v1.9.0) ----
    val variants: StateFlow<List<ProductVariant>> = repo.observeVariants()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val addons: StateFlow<List<ProductAddon>> = repo.observeAddons()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val promos: StateFlow<List<PromoCode>> = repo.observePromos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun variantsFor(productId: Long): List<ProductVariant> =
        variants.value.filter { it.productId == productId }

    fun addonsFor(productId: Long): List<ProductAddon> =
        addons.value.filter { it.productId == productId && it.active }

    // ---- Settings ----
    private val settingsMap = repo.settingsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val shopName: StateFlow<String> = settingsMap
        .map { it[SettingKeys.SHOP_NAME] ?: Defaults.SHOP_NAME }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Defaults.SHOP_NAME)

    val shopPhone: StateFlow<String> = settingsMap
        .map { it[SettingKeys.PHONE] ?: Defaults.PHONE }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Defaults.PHONE)

    /** Shop logo image path in internal storage (null = no logo). */
    val shopLogoPath: StateFlow<String?> = settingsMap
        .map { it[SettingKeys.SHOP_LOGO_PATH]?.takeIf { path -> path.isNotBlank() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** UI language: "ar" (default) or "en". */
    val language: StateFlow<String> = settingsMap
        .map { it[SettingKeys.LANGUAGE] ?: AppLanguage.ARABIC }
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000),
            AppLanguage.ARABIC
        )

    fun saveLanguage(code: String) {
        AppLanguage.current = code
        viewModelScope.launch { repo.saveSetting(SettingKeys.LANGUAGE, code) }
    }

    fun saveShopLogoPath(path: String?) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.saveSetting(SettingKeys.SHOP_LOGO_PATH, path ?: "")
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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    fun saveSettings(name: String, phone: String) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.saveSetting(SettingKeys.SHOP_NAME, name.ifBlank { Defaults.SHOP_NAME })
            repo.saveSetting(SettingKeys.PHONE, phone)
            showMessage(tr("تم حفظ الإعدادات"))
        }
    }

    fun saveThemeMode(mode: ThemeMode) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.saveSetting(
                "theme_mode",
                when (mode) {
                    ThemeMode.SYSTEM -> "system"
                    ThemeMode.LIGHT -> "light"
                    ThemeMode.DARK -> "dark"
                }
            )
        }
    }

    // ---- Currencies ----
    val currencies: StateFlow<List<CurrencyInfo>> = repo.currencies
        .map { rows -> rows.map { it.toInfo() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** The accounting/base currency; all stored amounts are in its minor units. */
    val baseCurrency: StateFlow<CurrencyInfo> = currencies
        .map { list -> list.firstOrNull { it.isBase } ?: CurrencyInfo.SDG }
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
            repo.saveCurrency(
                CurrencyRate.fromInfo(existing.copy(rateMicros = rateMicros), sortOrder)
            )
            showMessage(tr("تم حفظ سعر الصرف"))
        }
    }

    fun setBaseCurrency(code: String) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.setBaseCurrency(code)
            showMessage(tr("تم تغيير العملة الأساسية"))
        }
    }

    // ---- Accounts & permissions (v1.4.0: real email accounts) ----
    // The manager and every employee sign in with email + password via
    // Firebase Auth (email confirmation + password reset by email). Roles
    // come from the local `users` mapping keyed by Firebase UID. No PIN.
    // A signed-in verified user opens the app offline: the session is
    // persisted by Firebase and the role lookup is purely local.
    private val firebaseAuth = FirebaseAuthManager(application)

    /** Null until the first Room emission arrives (avoids gate flash). */
    private val _usersList = MutableStateFlow<List<User>?>(null)

    val users: StateFlow<List<User>> = _usersList
        .map { it ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _accountState =
        MutableStateFlow<AccountState>(AccountState.Loading)
    val accountState: StateFlow<AccountState> = _accountState.asStateFlow()

    fun isManager(): Boolean = _currentUser.value?.isManager == true

    /** Writes one audit-log row for a sensitive action (v1.6.0). */
    private fun audit(action: String, details: String) {
        val name = _currentUser.value?.name ?: return
        viewModelScope.launch { repo.audit(name, action, details) }
    }

    /** Signed-in account email, for display in Settings. */
    val firebaseEmail: String?
        get() = firebaseAuth.currentEmail()

    init {
        firebaseAuth.addAuthStateListener { resolveAccountState() }
        viewModelScope.launch {
            repo.users.collect { list ->
                _usersList.value = list
                resolveAccountState()
            }
        }
    }

    /**
     * Recomputes the gate from the persisted Firebase session + local
     * mappings. Runs on every auth change and every users-table change, so
     * disabling/removing the signed-in employee takes effect immediately.
     */
    private fun resolveAccountState() {
        when (val gate = firebaseAuth.gateState()) {
            is FirebaseGateState.SignedOut -> {
                _currentUser.value = null
                _accountState.value = AccountState.SignedOut
            }
            is FirebaseGateState.NeedsVerification -> {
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
                        _currentUser.value = decision.user
                        _accountState.value = AccountState.Ready(decision.user)
                        if (entering) {
                            // Opportunistic background sync; never blocks.
                            syncNow(silent = true)
                        }
                    }
                    AccountDecision.Disabled -> {
                        _currentUser.value = null
                        _accountState.value =
                            AccountState.Blocked(tr("تم إيقاف حسابك، راجع المدير"))
                    }
                    AccountDecision.NotLinked -> {
                        _currentUser.value = null
                        _accountState.value = AccountState.Blocked(
                            tr("هذا الحساب غير مرتبط بهذا المحل")
                        )
                    }
                    AccountDecision.FirstManager -> {
                        _currentUser.value = null
                        _accountState.value =
                            AccountState.NeedsManagerSetup(gate.email)
                    }
                }
            }
        }
    }

    /**
     * First run: the first verified account on this device becomes the
     * manager. onResult(null) on success, else an Arabic error message.
     */
    fun createFirstManager(name: String, onResult: (String?) -> Unit) {
        val gate = firebaseAuth.gateState()
        if (gate !is FirebaseGateState.SignedIn) {
            onResult(tr("سجّل الدخول وأكّد إيميلك أولاً"))
            return
        }
        if (name.isBlank()) {
            onResult(tr("اكتب اسم المدير"))
            return
        }
        viewModelScope.launch {
            if (repo.managerCount() > 0) {
                onResult(tr("يوجد مدير مسجل على هذا الجهاز مسبقاً"))
                resolveAccountState()
                return@launch
            }
            repo.createUser(
                User(
                    uid = gate.uid,
                    name = name.trim(),
                    email = gate.email,
                    role = Roles.MANAGER,
                    active = true
                )
            )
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
        }
        viewModelScope.launch {
            firebaseAuth.createEmployeeAccount(cleanEmail, temporaryPassword)
                .onSuccess { created ->
                    repo.createUser(
                        User(
                            uid = created.uid,
                            name = name.trim(),
                            email = created.email,
                            role = Roles.EMPLOYEE,
                            active = true
                        )
                    )
                    audit(
                        AuditActions.EMPLOYEE_CREATE,
                        name.trim() + " (" + created.email + ")"
                    )
                    showMessage(
                        if (created.verificationEmailSent) {
                            tr("تم إنشاء حساب الموظف — أرسلنا رابط التأكيد إلى إيميله")
                        } else {
                            tr("تم إنشاء حساب الموظف، لكن تعذّر إرسال رابط التأكيد — ") +
                                tr("يقدر يطلب رابطاً جديداً من شاشة تأكيد الإيميل")
                        }
                    )
                    onResult(null)
                }
                .onFailure { onResult(firebaseAuth.arabicError(it)) }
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
            repo.updateUser(user.copy(active = active))
            showMessage(if (active) tr("تم تفعيل الموظف") else tr("تم إيقاف الموظف"))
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
            repo.deleteUser(user)
            showMessage(tr("تمت إزالة الموظف من هذا المحل"))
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
        clearCartState()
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
     * (merging with an identical plain line).
     */
    fun addToCart(product: Product) {
        if (product.soldByWeight) {
            _pendingWeightProduct.value = product
            return
        }
        val productVariants = variantsFor(product.id)
        val productAddons = addonsFor(product.id)
        if (productVariants.isNotEmpty() || productAddons.isNotEmpty()) {
            _pendingSelection.value = PendingCartSelection(
                product = product,
                variants = productVariants,
                addons = productAddons
            )
            return
        }
        addLine(CartLine(product, 1))
    }

    /** Confirms the variant/addon sheet and adds the configured line. */
    fun confirmSelection(variant: ProductVariant?, addons: List<ProductAddon>) {
        val pending = _pendingSelection.value ?: return
        _pendingSelection.value = null
        if (pending.variants.isNotEmpty() && variant == null) {
            showMessage(tr("اختر نوع المنتج أولاً"))
            return
        }
        addLine(
            CartLine(
                product = pending.product,
                quantity = 1,
                variant = variant,
                addons = addons.filter { it.active }
            )
        )
    }

    fun cancelPendingSelection() {
        _pendingSelection.value = null
    }

    fun cancelPendingWeight() {
        _pendingWeightProduct.value = null
    }

    /**
     * Price of [weightGrams] of a by-weight product whose
     * [Product.priceMinor] is the price per kilogram:
     * round(pricePerKgMinor * grams / 1000), half-up, minor units.
     */
    fun weightPriceMinor(product: Product, weightGrams: Int): Long {
        if (weightGrams <= 0) return 0L
        return (product.priceMinor * weightGrams.toLong() + 500L) / 1000L
    }

    /**
     * Adds a by-weight line. Weight lines always have quantity 1 and
     * an explicit [CartLine.linePriceMinor]; two weight lines never
     * merge, so each weighed portion stays its own invoice line.
     */
    fun addWeightLine(product: Product, weightGrams: Int) {
        _pendingWeightProduct.value = null
        if (weightGrams <= 0) {
            showMessage(tr("أدخل وزناً صحيحاً أكبر من صفر"))
            return
        }
        val line = CartLine(
            product = product,
            quantity = 1,
            weightGrams = weightGrams,
            linePriceMinor = weightPriceMinor(product, weightGrams)
        )
        _cart.value = _cart.value + line
        showMessage(trf("تمت إضافة %s", product.name))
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
    ) {
        val line = CartLine(
            product = product,
            quantity = 1,
            weightGrams = weightGrams.coerceAtLeast(0),
            linePriceMinor = embeddedPriceMinor.coerceAtLeast(0L)
        )
        _cart.value = _cart.value + line
        showMessage(trf("تمت إضافة %s", product.name))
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
     * Inserts [line], merging quantity into an existing line with the
     * identical variant + addons configuration. Different variants or
     * addon sets stay separate lines. Quantity never exceeds stock.
     */
    private fun addLine(line: CartLine) {
        val cap = stockCap(line)
        if (cap <= 0) {
            showMessage(trf("نفد من المخزون: %s", line.product.name))
            return
        }
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { sameConfiguration(it, line) }
        if (index >= 0) {
            val existing = current[index]
            if (existing.quantity < cap) {
                current[index] = existing.copy(
                    quantity = minOf(cap, existing.quantity + line.quantity)
                )
            } else {
                showMessage(trf("نفد من المخزون: %s", line.product.name))
                return
            }
        } else {
            current.add(line.copy(quantity = line.quantity.coerceIn(1, cap)))
        }
        _cart.value = current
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
        val newQty = (existing.quantity + delta).coerceIn(0, stockCap(existing))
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

    fun setDiscountMinor(value: Long) {
        _discountMinor.value = value.coerceAtLeast(0L)
    }

    fun cartSubtotalMinor(): Long = _cart.value.sumOf { it.lineTotalMinor }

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
        val raw = when (promo.type) {
            "percent" -> (subtotal * promo.value + 5000L) / 10000L
            "fixed" -> promo.value
            else -> 0L
        }
        val manual = _discountMinor.value.coerceIn(0L, subtotal)
        return raw.coerceIn(0L, subtotal - manual)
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
        onDone: (Long) -> Unit
    ) {
        val lines = _cart.value
        if (lines.isEmpty()) return
        // Promo snapshot: the code is only sent (and a use consumed)
        // when it actually grants a discount on this cart.
        val promoDiscount = promoDiscountMinor()
        val promoCode = if (promoDiscount > 0L) {
            _appliedPromo.value?.code ?: ""
        } else {
            ""
        }
        viewModelScope.launch {
            val id = repo.completeSale(
                lines = lines,
                customerId = customerId,
                paymentMethod = paymentMethod,
                discountMinor = _discountMinor.value,
                paidMinor = paidMinor,
                currencyCode = baseCurrency.value.code,
                soldByName = _currentUser.value?.name ?: "",
                cashPaidMinor = cashPaidMinor,
                transferPaidMinor = transferPaidMinor,
                creditMinor = creditMinor,
                shiftId = currentShiftId(),
                promoCode = promoCode,
                promoDiscountMinor = promoDiscount
            )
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

    // ---- Products (editing is manager-only) ----
    fun saveProduct(product: Product) {
        if (!isManager()) {
            showMessage(tr("تعديل المنتجات والأسعار للمدير فقط"))
            return
        }
        audit(
            AuditActions.PRODUCT_SAVE,
            product.name + " — " +
                MoneyMath.format(product.priceMinor, baseCurrency.value)
        )
        viewModelScope.launch {
            repo.saveProduct(product)
            showMessage(tr("تم حفظ المنتج"))
            autoSync()
        }
    }

    fun deleteProduct(product: Product) {
        if (!isManager()) return
        audit(AuditActions.PRODUCT_DELETE, product.name)
        viewModelScope.launch {
            repo.deleteProduct(product)
            showMessage(tr("تم حذف المنتج"))
        }
    }

    fun searchProducts(q: String): StateFlow<List<Product>> =
        repo.searchProducts(q)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Customers (add + record payment allowed for employees) ----
    fun saveCustomer(customer: Customer, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch { onDone(repo.saveCustomer(customer)) }
    }

    fun deleteCustomer(customer: Customer) {
        if (!isManager()) return
        audit(AuditActions.CUSTOMER_DELETE, customer.name)
        viewModelScope.launch {
            repo.deleteCustomer(customer)
            showMessage(tr("تم حذف العميل"))
        }
    }

    fun recordPayment(payment: Payment) {
        audit(
            AuditActions.DEBT_PAYMENT,
            MoneyMath.format(payment.amountMinor, baseCurrency.value) +
                " — " + payment.method
        )
        viewModelScope.launch {
            repo.recordPayment(
                payment.copy(
                    recordedByName = _currentUser.value?.name ?: ""
                )
            )
            showMessage(tr("تم تسجيل الدفعة"))
            autoSync()
        }
    }

    suspend fun customerDebt(customerId: Long): Long = repo.customerDebt(customerId)

    fun paymentsForCustomer(customerId: Long) = repo.paymentsForCustomer(customerId)

    // ---- Expenses (manager-only) ----
    fun addExpense(expense: Expense) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.addExpense(
                expense.copy(createdByName = _currentUser.value?.name ?: "")
            )
            showMessage(tr("تم تسجيل المصروف"))
            autoSync()
        }
    }

    fun deleteExpense(expense: Expense) {
        if (!isManager()) return
        audit(
            AuditActions.EXPENSE_DELETE,
            expense.title + " — " +
                MoneyMath.format(expense.amountMinor, baseCurrency.value)
        )
        viewModelScope.launch {
            repo.deleteExpense(expense)
            showMessage(tr("تم حذف المصروف"))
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

    enum class ReportPeriod { TODAY, MONTH, LAST_14_DAYS }

    fun loadReport(period: ReportPeriod) {
        if (!isManager()) return
        _reportPeriod.value = period
        viewModelScope.launch {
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
                ReportPeriod.LAST_14_DAYS -> end - 14L * 24 * 60 * 60 * 1000
            }
            val salesTotal = repo.totalSalesBetween(start, end)
            val profit = repo.totalProfitBetween(start, end)
            val expensesTotal = repo.totalExpensesBetween(start, end)
            val outstandingDebt = repo.totalOutstandingDebt()
            val top = repo.topSellersBetween(start, end)
            // Daily totals for the chart (last 14 days).
            val day = 24L * 60 * 60 * 1000
            val salesList = repo.salesBetween(end - 14 * day, end)
            val daily = (0 until 14).map { i ->
                val dayStart = startOfDay(end - (13 - i) * day)
                val total = salesList
                    .filter { it.createdAt in dayStart until dayStart + day }
                    .sumOf { it.totalMinor }
                dayStart to total
            }
            _report.value = ReportData(
                salesTotal, profit, expensesTotal, outstandingDebt, top, daily,
                employeeStats = repo.employeeStatsBetween(start, end),
                returnsTotalMinor = repo.totalReturnsBetween(start, end)
            )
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
    // account is the configuration. Employees do not sync (their changes
    // stay on this device until the manager signs in), so shop data can
    // never fork into a second cloud copy.
    val pendingSyncCount: StateFlow<Int> = repo.pendingSyncCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val lastSyncAt: StateFlow<Long> = settingsMap
        .map { it[SettingKeys.LAST_SYNC_AT]?.toLongOrNull() ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _syncStatus = MutableStateFlow<String?>(null)
    val syncStatus: StateFlow<String?> = _syncStatus.asStateFlow()

    /** True once a sync has succeeded at least once on this device. */
    val syncEverSucceeded: StateFlow<Boolean> = lastSyncAt
        .map { it > 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun syncNow(silent: Boolean = false) {
        if (_syncing.value) return
        val user = _currentUser.value
        if (user == null || !user.isManager) {
            if (!silent) {
                showMessage(tr("المزامنة السحابية تتم من حساب المدير"))
            }
            return
        }
        viewModelScope.launch {
            _syncing.value = true
            try {
                when (val result = repo.syncNow(user.uid)) {
                    is SyncResult.NotSignedIn -> {
                        _syncStatus.value = tr("سجّل الدخول بحساب المدير لتفعيل المزامنة")
                        if (!silent) showMessage(tr("سجّل الدخول بحساب المدير أولاً"))
                    }
                    is SyncResult.Success -> {
                        _syncStatus.value =
                            trf("تمت المزامنة: رُفع %s ونُزّل %s", result.pushed, result.pulled)
                        if (!silent) showMessage(tr("تمت المزامنة بنجاح"))
                    }
                    is SyncResult.Partial -> {
                        _syncStatus.value =
                            trf("مزامنة جزئية: رُفع %s — %s", result.pushed, result.error)
                        if (!silent) {
                            showMessage(
                                tr("تعذرت المزامنة كاملة، ستبقى البيانات محفوظة محلياً")
                            )
                        }
                    }
                    is SyncResult.Failed -> {
                        _syncStatus.value = trf("فشلت المزامنة: %s", result.error)
                        if (!silent) {
                            showMessage(tr("فشلت المزامنة — البيانات محفوظة على الهاتف"))
                        }
                    }
                }
            } finally {
                _syncing.value = false
            }
        }
    }

    /** Fire-and-forget sync after a change; silent and never blocking. */
    private fun autoSync() {
        if (_currentUser.value?.isManager == true) syncNow(silent = true)
    }

    // ---- Demo data / wipe (manager-only) ----
    fun loadDemoData(onDone: () -> Unit = {}) {
        if (!isManager()) return
        audit(AuditActions.DEMO_DATA, tr("تحميل البيانات التجريبية"))
        viewModelScope.launch {
            repo.loadDemoData()
            showMessage(tr("تم تحميل البيانات التجريبية"))
            onDone()
        }
    }

    /** Removes only the known demo dataset; real shop data is kept. */
    fun removeDemoData(onDone: () -> Unit = {}) {
        if (!isManager()) return
        viewModelScope.launch {
            val removed = repo.removeDemoData()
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
            repo.clearAllData()
            showMessage(tr("تم مسح كل البيانات"))
            onDone()
        }
    }

    /** Prints (or reprints) the invoice for a sale via Android Print. */
    fun printInvoice(context: android.content.Context, saleId: Long) {
        viewModelScope.launch {
            val (sale, items) = repo.getSaleWithItems(saleId)
            if (sale == null) return@launch
            val customerName = sale.customerId?.let { repo.getCustomer(it)?.name }
            com.moaz.cashier.util.InvoicePrinter.print(
                context = context,
                shopName = shopName.value,
                phone = shopPhone.value,
                logoPath = shopLogoPath.value,
                currency = baseCurrency.value,
                sale = sale,
                items = items,
                customerName = customerName
            )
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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrinterConfig())

    fun savePrinterConfig(config: PrinterConfig) {
        if (!isManager()) return
        viewModelScope.launch {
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
            showMessage(tr("تم حفظ إعدادات الطابعة"))
        }
    }

    /** True when a thermal printer is configured (print buttons use it). */
    fun hasThermalPrinter(): Boolean = printerConfig.value.isConfigured

    /** Prints an invoice on the thermal printer; reports via message. */
    fun printInvoiceThermal(context: android.content.Context, saleId: Long) {
        viewModelScope.launch {
            val (sale, items) = repo.getSaleWithItems(saleId)
            if (sale == null) return@launch
            val customerName = sale.customerId?.let { repo.getCustomer(it)?.name }
            val config = printerConfig.value
            val bitmap = ReceiptRenderer.renderInvoice(
                dotsWidth = config.dotsWidth,
                shopName = shopName.value,
                phone = shopPhone.value,
                logoPath = shopLogoPath.value,
                currency = baseCurrency.value,
                sale = sale,
                items = items,
                customerName = customerName
            )
            val result = ThermalPrinter.printBitmap(context, config, bitmap)
            showMessage(result.message)
        }
    }

    /** Prints a return receipt / Z-report on the thermal printer. */
    fun printReceiptThermal(
        context: android.content.Context,
        title: String,
        rows: List<Pair<String, String?>>
    ) {
        viewModelScope.launch {
            val config = printerConfig.value
            val bitmap = ReceiptRenderer.renderRows(
                dotsWidth = config.dotsWidth,
                shopName = shopName.value,
                phone = shopPhone.value,
                logoPath = shopLogoPath.value,
                title = title,
                rows = rows
            )
            val result = ThermalPrinter.printBitmap(context, config, bitmap)
            showMessage(result.message)
        }
    }

    fun testPrintThermal(context: android.content.Context, config: PrinterConfig) {
        viewModelScope.launch {
            val bitmap = ReceiptRenderer.renderTest(
                dotsWidth = config.dotsWidth,
                shopName = shopName.value,
                paperWidthMm = config.paperWidthMm
            )
            val result = ThermalPrinter.printBitmap(context, config, bitmap)
            showMessage(result.message)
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

    /** Builds the printable/shareable invoice text for a completed sale. */
    suspend fun buildInvoiceText(saleId: Long): String {
        val (sale, items) = repo.getSaleWithItems(saleId)
        if (sale == null) return ""
        val customerName = sale.customerId?.let { repo.getCustomer(it)?.name }
        return com.moaz.cashier.util.InvoiceFormatter.format(
            shopName = shopName.value,
            currency = baseCurrency.value,
            phone = shopPhone.value,
            sale = sale,
            items = items,
            customerName = customerName
        )
    }

    // ---- v1.6.0: returns, shifts, held carts, audit, backup/export ----
    val returns: StateFlow<List<SaleReturn>> = repo.returns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val heldCarts: StateFlow<List<HeldCart>> = repo.heldCarts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLog: StateFlow<List<AuditLogEntry>> = repo.auditLog
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentShifts: StateFlow<List<Shift>> = repo.recentShifts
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
                        repo.openShift(user.uid).collect {
                            _openShift.value = it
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
            repo.openShift(user, openingCashMinor)
            audit(
                AuditActions.SHIFT_OPEN,
                MoneyMath.format(openingCashMinor, baseCurrency.value)
            )
            showMessage(tr("تم فتح الوردية"))
            onDone(true)
        }
    }

    fun addCashMovement(type: String, amountMinor: Long, reason: String) {
        val shift = _openShift.value ?: run {
            showMessage(tr("افتح وردية أولاً"))
            return
        }
        if (amountMinor <= 0) {
            showMessage(tr("أدخل مبلغاً صحيحاً أكبر من صفر"))
            return
        }
        audit(
            AuditActions.CASH_MOVEMENT,
            type + " " + MoneyMath.format(amountMinor, baseCurrency.value) +
                " — " + reason
        )
        viewModelScope.launch {
            repo.addCashMovement(
                CashMovement(
                    shiftId = shift.id,
                    type = type,
                    amountMinor = amountMinor,
                    reason = reason.trim(),
                    createdByName = _currentUser.value?.name ?: ""
                )
            )
            showMessage(tr("تم تسجيل حركة الكاش"))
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
            val summary = repo.closeShift(shift, countedCashMinor, note)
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
    fun holdCurrentCart(label: String, customerId: Long?) {
        val lines = _cart.value
        if (lines.isEmpty()) {
            showMessage(tr("السلة فارغة — اختر منتجاً أولاً"))
            return
        }
        val losesConfiguration = lines.any {
            it.variant != null || it.addons.isNotEmpty() ||
                it.weightGrams > 0 || it.linePriceMinor != null
        } || _appliedPromo.value != null
        viewModelScope.launch {
            val id = repo.holdCart(
                label = label.ifBlank {
                    trf("فاتورة معلّقة %s", heldCarts.value.size + 1)
                },
                lines = lines,
                customerId = customerId,
                discountMinor = _discountMinor.value,
                createdByName = _currentUser.value?.name ?: ""
            )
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
            }
        }
    }

    /** Resumes a held cart into the POS (replacing the current cart). */
    fun resumeHeldCart(held: HeldCart, onDone: (Long?) -> Unit = {}) {
        viewModelScope.launch {
            val lines = repo.heldCartLines(held.id)
            if (lines.isEmpty()) {
                showMessage(tr("منتجات الفاتورة المعلّقة لم تعد موجودة"))
                onDone(null)
                return@launch
            }
            _cart.value = lines
            _discountMinor.value = held.discountMinor
            // Held carts carry no promo (see holdCurrentCart).
            _appliedPromo.value = null
            _promoError.value = null
            repo.deleteHeldCart(held.id)
            showMessage(tr("تم استرجاع الفاتورة المعلّقة"))
            onDone(held.customerId)
        }
    }

    fun deleteHeldCart(held: HeldCart) {
        viewModelScope.launch {
            repo.deleteHeldCart(held.id)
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
        viewModelScope.launch {
            val id = repo.createReturn(
                sale = sale,
                lines = lines,
                refundMethod = refundMethod,
                reason = reason,
                createdByName = _currentUser.value?.name ?: "",
                shiftId = currentShiftId()
            )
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
    fun voidSale(sale: Sale) {
        if (!isManager()) {
            showMessage(tr("إلغاء الفواتير للمدير فقط"))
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
            repo.voidSale(sale.id)
            showMessage(tr("تم إلغاء الفاتورة"))
            autoSync()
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
            decimals = map[SettingKeys.SCALE_DECIMALS]?.toIntOrNull() ?: 3
        )
    }

    /**
     * Adds a scanned/typed barcode to the cart; false when unknown
     * or out of stock. Resolution order (v1.9.0):
     * 1. a product barcode (weight products open the weight dialog,
     *    variant/addon products open the selection sheet),
     * 2. a variant barcode (that variant is preselected/added),
     * 3. a scale barcode, when enabled in settings: decoded to a
     *    product by its scale code, then added as a weight line or
     *    an embedded-price line.
     */
    fun addScannedToCart(barcode: String, onResult: (Boolean) -> Unit) {
        val code = barcode.trim()
        if (code.isEmpty()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val product = repo.productByBarcode(code)
            if (product != null) {
                val productVariants = variantsFor(product.id)
                val available = when {
                    product.soldByWeight -> true
                    productVariants.isNotEmpty() ->
                        productVariants.any { it.stock > 0 }
                    else -> product.stock > 0
                }
                if (!available) {
                    showMessage(trf("نفد من المخزون: %s", product.name))
                    onResult(false)
                } else {
                    addToCart(product)
                    if (!product.soldByWeight &&
                        productVariants.isEmpty() &&
                        addonsFor(product.id).isEmpty()
                    ) {
                        showMessage(trf("تمت إضافة %s", product.name))
                    }
                    onResult(true)
                }
                return@launch
            }

            val variant = variants.value.firstOrNull {
                it.barcode.isNotBlank() && it.barcode.trim() == code
            }
            if (variant != null) {
                val owner = products.value.firstOrNull {
                    it.id == variant.productId
                }
                when {
                    owner == null -> {
                        showMessage(trf("لا يوجد منتج بالباركود %s", code))
                        onResult(false)
                    }
                    variant.stock <= 0 -> {
                        showMessage(trf("نفد من المخزون: %s", owner.name))
                        onResult(false)
                    }
                    addonsFor(owner.id).isNotEmpty() -> {
                        _pendingSelection.value = PendingCartSelection(
                            product = owner,
                            variants = variantsFor(owner.id),
                            addons = addonsFor(owner.id),
                            preselectedVariantId = variant.id
                        )
                        onResult(true)
                    }
                    else -> {
                        addLine(
                            CartLine(product = owner, quantity = 1, variant = variant)
                        )
                        showMessage(
                            trf("تمت إضافة %s", owner.name + " — " + variant.name)
                        )
                        onResult(true)
                    }
                }
                return@launch
            }

            val config = scaleConfig()
            val decoded = if (config.enabled) {
                ScaleBarcode.decode(code, config)
            } else {
                null
            }
            if (decoded != null) {
                val scaleProduct = products.value.firstOrNull {
                    it.scaleCode.isNotBlank() &&
                        it.scaleCode.trim() == decoded.itemCode.trim()
                } ?: products.value.firstOrNull {
                    it.scaleCode.isNotBlank() &&
                        it.scaleCode.trim().trimStart('0') ==
                        decoded.itemCode.trim().trimStart('0')
                }
                when {
                    scaleProduct == null -> {
                        showMessage(
                            trf(
                                "لا يوجد منتج بكود الميزان %s",
                                decoded.itemCode
                            )
                        )
                        onResult(false)
                    }
                    (decoded.embeddedPriceMinor ?: 0L) > 0L -> {
                        addEmbeddedPriceLine(
                            product = scaleProduct,
                            weightGrams = decoded.weightGrams,
                            embeddedPriceMinor = decoded.embeddedPriceMinor ?: 0L
                        )
                        onResult(true)
                    }
                    decoded.weightGrams > 0 -> {
                        addWeightLine(scaleProduct, decoded.weightGrams)
                        onResult(true)
                    }
                    else -> {
                        showMessage(tr("باركود الميزان لا يحمل وزناً أو سعراً"))
                        onResult(false)
                    }
                }
                return@launch
            }

            showMessage(trf("لا يوجد منتج بالباركود %s", code))
            onResult(false)
        }
    }

    // ---- Backup / export (manager only) ----
    suspend fun buildBackupJson(): String? {
        if (!isManager()) return null
        val data = BackupData(
            products = repo.allProductsOnce(),
            customers = repo.allCustomersOnce(),
            sales = repo.allSalesOnce(),
            saleItems = repo.allSaleItemsOnce(),
            expenses = repo.allExpensesOnce(),
            payments = repo.allPaymentsOnce(),
            returns = repo.allReturnsOnce(),
            returnItems = repo.allReturnItemsOnce(),
            shifts = repo.allShiftsOnce(),
            cashMovements = repo.allCashMovementsOnce(),
            currencies = repo.allCurrenciesOnce(),
            settings = repo.allSettingsOnce().associate { it.key to it.value }
        )
        audit(AuditActions.BACKUP_EXPORT, shopName.value)
        return com.moaz.cashier.util.BackupManager.export(data, shopName.value)
    }

    fun restoreBackupJson(text: String, onDone: (Boolean) -> Unit) {
        if (!isManager()) {
            onDone(false)
            return
        }
        val data = com.moaz.cashier.util.BackupManager.parse(text)
        if (data == null) {
            showMessage(tr("الملف ليس نسخة احتياطية صالحة من CASHIER by MZ"))
            onDone(false)
            return
        }
        viewModelScope.launch {
            repo.restoreBackup(data)
            audit(
                AuditActions.BACKUP_RESTORE,
                trf(
                    "%s منتج — %s فاتورة",
                    data.products.size, data.sales.size
                )
            )
            showMessage(tr("تمت استعادة النسخة الاحتياطية"))
            autoSync()
            onDone(true)
        }
    }

    suspend fun buildSalesCsv(): String =
        com.moaz.cashier.util.CsvExporter.salesCsv(
            repo.allSalesOnce(),
            repo.allCustomersOnce().associate { it.id to it.name },
            baseCurrency.value
        )

    suspend fun buildProductsCsv(): String =
        com.moaz.cashier.util.CsvExporter.productsCsv(
            repo.allProductsOnce(), baseCurrency.value
        )

    suspend fun buildCustomersCsv(): String {
        val customers = repo.allCustomersOnce()
        val debts = customers.associate { it.id to repo.customerDebt(it.id) }
        return com.moaz.cashier.util.CsvExporter.customersCsv(
            customers, debts, baseCurrency.value
        )
    }

    fun buildEmployeeStatsCsv(): String =
        com.moaz.cashier.util.CsvExporter.employeeStatsCsv(
            _report.value?.employeeStats ?: emptyList(), baseCurrency.value
        )

    /** Printable return receipt rows for InvoicePrinter.printReceipt. */
    suspend fun returnReceiptRows(
        returnId: Long
    ): Pair<String, List<Pair<String, String?>>>? {
        val ret = returns.value.firstOrNull { it.id == returnId }
            ?: repo.allReturnsOnce().firstOrNull { it.id == returnId }
            ?: return null
        val items = repo.returnItems(returnId)
        val currency = baseCurrency.value
        val rows = mutableListOf<Pair<String, String?>>()
        rows.add(trf("مرتجع رقم %s", ret.id) to trf("من فاتورة %s", ret.saleId))
        items.forEach { item ->
            rows.add(
                item.productName + " × " + item.quantity to
                    MoneyMath.format(
                        SaleCalculator.lineTotal(item.priceMinor, item.quantity),
                        currency
                    )
            )
        }
        rows.add(
            tr("إجمالي المرتجع") to MoneyMath.format(ret.totalMinor, currency)
        )
        rows.add(
            tr("طريقة الرد") to if (ret.refundMethod == "debt") {
                tr("خصم من دين العميل")
            } else {
                tr("نقداً")
            }
        )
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
