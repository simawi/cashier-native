package com.moaz.cashier.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moaz.cashier.auth.FirebaseAuthManager
import com.moaz.cashier.auth.FirebaseGateState
import com.moaz.cashier.auth.PinHasher
import com.moaz.cashier.data.CartLine
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Defaults
import com.moaz.cashier.data.Expense
import com.moaz.cashier.data.Payment
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.Roles
import com.moaz.cashier.data.SettingKeys
import com.moaz.cashier.data.TopSeller
import com.moaz.cashier.data.User
import com.moaz.cashier.data.CashierRepository
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.sync.SyncResult
import com.moaz.cashier.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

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
        viewModelScope.launch { repo.ensureCurrenciesSeeded() }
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

    // ---- Settings ----
    private val settingsMap = repo.settingsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val shopName: StateFlow<String> = settingsMap
        .map { it[SettingKeys.SHOP_NAME] ?: Defaults.SHOP_NAME }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Defaults.SHOP_NAME)

    val shopPhone: StateFlow<String> = settingsMap
        .map { it[SettingKeys.PHONE] ?: Defaults.PHONE }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Defaults.PHONE)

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
            showMessage("تم حفظ الإعدادات")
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
            showMessage("سعر صرف غير صحيح")
            return
        }
        val existing = currencies.value.firstOrNull { it.code == code } ?: return
        if (existing.isBase) return // base rate is always 1.0
        viewModelScope.launch {
            val sortOrder = currencies.value.indexOfFirst { it.code == code }
            repo.saveCurrency(
                CurrencyRate.fromInfo(existing.copy(rateMicros = rateMicros), sortOrder)
            )
            showMessage("تم حفظ سعر الصرف")
        }
    }

    fun setBaseCurrency(code: String) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.setBaseCurrency(code)
            showMessage("تم تغيير العملة الأساسية")
        }
    }

    // ---- Auth & permissions ----
    val users: StateFlow<List<User>> = repo.users
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** False until the first users emission arrives (avoids login flash). */
    private val _authChecked = MutableStateFlow(false)
    val authChecked: StateFlow<Boolean> = _authChecked.asStateFlow()

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    val needsSetup: StateFlow<Boolean> = users
        .map { it.isEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun isManager(): Boolean = _currentUser.value?.isManager == true

    // Login lockout: 5 wrong attempts lock login for one minute (spec 4.1).
    private var failedAttempts = 0
    private val _lockUntilMillis = MutableStateFlow(0L)
    val lockUntilMillis: StateFlow<Long> = _lockUntilMillis.asStateFlow()

    init {
        viewModelScope.launch {
            repo.users.collect { list ->
                _authChecked.value = true
                // If the signed-in user was disabled/deleted, sign them out.
                val current = _currentUser.value
                if (current != null) {
                    val fresh = list.firstOrNull { it.id == current.id }
                    if (fresh == null || !fresh.active) {
                        _currentUser.value = null
                    } else {
                        _currentUser.value = fresh
                    }
                }
            }
        }
    }

    /** First-run: creates the manager account and signs in. */
    fun createManager(name: String, pin: String, onDone: (Boolean) -> Unit) {
        if (name.isBlank() || !PinHasher.isValidPin(pin)) {
            onDone(false)
            return
        }
        viewModelScope.launch {
            if (repo.userCount() > 0) {
                onDone(false)
                return@launch
            }
            val salt = PinHasher.newSalt()
            val manager = User(
                name = name.trim(),
                role = Roles.MANAGER,
                pinHash = PinHasher.hash(PinHasher.normalizePin(pin), salt),
                pinSalt = salt,
                active = true
            )
            val id = repo.createUser(manager)
            _currentUser.value = manager.copy(id = id)
            failedAttempts = 0
            onDone(true)
        }
    }

    fun login(user: User, pin: String, onDone: (Boolean) -> Unit) {
        if (System.currentTimeMillis() < _lockUntilMillis.value) {
            onDone(false)
            return
        }
        val ok = user.active && PinHasher.verify(
            PinHasher.normalizePin(pin), user.pinSalt, user.pinHash
        )
        if (ok) {
            failedAttempts = 0
            _currentUser.value = user
            // Opportunistic background sync; never blocks the cashier.
            syncNow(silent = true)
        } else {
            failedAttempts++
            if (failedAttempts >= 5) {
                failedAttempts = 0
                _lockUntilMillis.value = System.currentTimeMillis() + 60_000L
            }
        }
        onDone(ok)
    }

    fun logout() {
        _currentUser.value = null
        _cart.value = emptyList()
        _discountMinor.value = 0L
    }

    fun addEmployee(name: String, pin: String) {
        if (!isManager()) return
        if (name.isBlank() || !PinHasher.isValidPin(pin)) {
            showMessage("الاسم أو الرقم السري غير صحيح (4-8 أرقام)")
            return
        }
        viewModelScope.launch {
            val salt = PinHasher.newSalt()
            repo.createUser(
                User(
                    name = name.trim(),
                    role = Roles.EMPLOYEE,
                    pinHash = PinHasher.hash(PinHasher.normalizePin(pin), salt),
                    pinSalt = salt,
                    active = true
                )
            )
            showMessage("تمت إضافة الموظف")
        }
    }

    fun setUserActive(user: User, active: Boolean) {
        if (!isManager()) return
        if (user.id == _currentUser.value?.id) return // cannot disable self
        viewModelScope.launch {
            repo.updateUser(user.copy(active = active))
            showMessage(if (active) "تم تفعيل المستخدم" else "تم تعطيل المستخدم")
        }
    }

    fun resetPin(user: User, newPin: String) {
        if (!isManager()) return
        if (!PinHasher.isValidPin(newPin)) {
            showMessage("الرقم السري يجب أن يكون 4-8 أرقام")
            return
        }
        viewModelScope.launch {
            val salt = PinHasher.newSalt()
            repo.updateUser(
                user.copy(
                    pinSalt = salt,
                    pinHash = PinHasher.hash(PinHasher.normalizePin(newPin), salt)
                )
            )
            showMessage("تم تغيير الرقم السري")
        }
    }

    /** Verifies the current manager's PIN (e.g. before clear-all). */
    fun verifyManagerPin(pin: String): Boolean {
        val user = _currentUser.value ?: return false
        if (!user.isManager) return false
        return PinHasher.verify(PinHasher.normalizePin(pin), user.pinSalt, user.pinHash)
    }

    // ---- Owner account (Firebase Auth, spec 4.1.1) ----
    // The owner signs in once with email + password and confirms the email
    // via the link Firebase sends; employees keep using the PIN above.
    // The gate is decided from the locally persisted session, so a signed-in
    // verified owner opens the app offline. Only auth actions need internet.
    private val firebaseAuth = FirebaseAuthManager()

    private val _firebaseGate =
        MutableStateFlow<FirebaseGateState>(firebaseAuth.gateState())
    val firebaseGate: StateFlow<FirebaseGateState> = _firebaseGate.asStateFlow()

    /** Signed-in owner email, for display in Settings. */
    val firebaseEmail: String?
        get() = firebaseAuth.currentEmail()

    init {
        firebaseAuth.addAuthStateListener {
            _firebaseGate.value = firebaseAuth.gateState()
        }
    }

    private fun refreshFirebaseGate() {
        _firebaseGate.value = firebaseAuth.gateState()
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
                    refreshFirebaseGate()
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
                    refreshFirebaseGate()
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
                    refreshFirebaseGate()
                    onResult(verified, null)
                }
                .onFailure { onResult(false, firebaseAuth.arabicError(it)) }
        }
    }

    /** Full sign-out: Firebase session + local PIN session. */
    fun firebaseSignOut() {
        firebaseAuth.signOut()
        logout()
        refreshFirebaseGate()
        showMessage("تم تسجيل الخروج من حساب صاحب المحل")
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

    // ---- Cart ----
    private val _cart = MutableStateFlow<List<CartLine>>(emptyList())
    val cart: StateFlow<List<CartLine>> = _cart.asStateFlow()

    private val _discountMinor = MutableStateFlow(0L)
    val discountMinor: StateFlow<Long> = _discountMinor.asStateFlow()

    fun addToCart(product: Product) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == product.id }
        if (index >= 0) {
            val line = current[index]
            if (line.quantity < line.product.stock) {
                current[index] = line.copy(quantity = line.quantity + 1)
            }
        } else if (product.stock > 0) {
            current.add(CartLine(product, 1))
        }
        _cart.value = current
    }

    fun changeQuantity(productId: Long, delta: Int) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId }
        if (index < 0) return
        val line = current[index]
        val newQty = (line.quantity + delta).coerceIn(0, line.product.stock)
        if (newQty == 0) current.removeAt(index) else current[index] = line.copy(quantity = newQty)
        _cart.value = current
    }

    fun removeFromCart(productId: Long) {
        _cart.value = _cart.value.filterNot { it.product.id == productId }
    }

    fun setDiscountMinor(value: Long) {
        _discountMinor.value = value.coerceAtLeast(0L)
    }

    fun cartSubtotalMinor(): Long = SaleCalculator.subtotal(
        _cart.value.map { it.product.priceMinor to it.quantity }
    )

    fun cartTotalMinor(): Long =
        SaleCalculator.total(cartSubtotalMinor(), _discountMinor.value)

    /**
     * Completes the sale and returns the new sale id (or -1).
     * The cart is cleared on success.
     */
    fun completeSale(
        customerId: Long?,
        paymentMethod: String,
        paidMinor: Long,
        onDone: (Long) -> Unit
    ) {
        val lines = _cart.value
        if (lines.isEmpty()) return
        viewModelScope.launch {
            val id = repo.completeSale(
                lines = lines,
                customerId = customerId,
                paymentMethod = paymentMethod,
                discountMinor = _discountMinor.value,
                paidMinor = paidMinor,
                currencyCode = baseCurrency.value.code,
                soldByName = _currentUser.value?.name ?: ""
            )
            if (id > 0) {
                _cart.value = emptyList()
                _discountMinor.value = 0L
                showMessage("تم البيع بنجاح")
            }
            onDone(id)
        }
    }

    // ---- Products (editing is manager-only) ----
    fun saveProduct(product: Product) {
        if (!isManager()) {
            showMessage("تعديل المنتجات والأسعار للمدير فقط")
            return
        }
        viewModelScope.launch {
            repo.saveProduct(product)
            showMessage("تم حفظ المنتج")
        }
    }

    fun deleteProduct(product: Product) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.deleteProduct(product)
            showMessage("تم حذف المنتج")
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
        viewModelScope.launch {
            repo.deleteCustomer(customer)
            showMessage("تم حذف العميل")
        }
    }

    fun recordPayment(payment: Payment) {
        viewModelScope.launch {
            repo.recordPayment(payment)
            showMessage("تم تسجيل الدفعة")
        }
    }

    suspend fun customerDebt(customerId: Long): Long = repo.customerDebt(customerId)

    fun paymentsForCustomer(customerId: Long) = repo.paymentsForCustomer(customerId)

    // ---- Expenses (manager-only) ----
    fun addExpense(expense: Expense) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.addExpense(expense)
            showMessage("تم تسجيل المصروف")
        }
    }

    fun deleteExpense(expense: Expense) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.deleteExpense(expense)
            showMessage("تم حذف المصروف")
        }
    }

    // ---- Reports (manager-only, minor units) ----
    data class ReportData(
        val salesTotalMinor: Long,
        val profitMinor: Long,
        val expensesTotalMinor: Long,
        val outstandingDebtMinor: Long,
        val topSellers: List<TopSeller>,
        val dailyTotals: List<Pair<Long, Long>> // day-start millis -> total minor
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
                salesTotal, profit, expensesTotal, outstandingDebt, top, daily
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

    // ---- Sync (offline-first; never blocks sales) ----
    val pendingSyncCount: StateFlow<Int> = repo.pendingSyncCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val supabaseUrl: StateFlow<String> = settingsMap
        .map { it[SettingKeys.SUPABASE_URL] ?: "" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val supabaseAnonKey: StateFlow<String> = settingsMap
        .map { it[SettingKeys.SUPABASE_ANON_KEY] ?: "" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val lastSyncAt: StateFlow<Long> = settingsMap
        .map { it[SettingKeys.LAST_SYNC_AT]?.toLongOrNull() ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val syncConfigured: StateFlow<Boolean> = settingsMap
        .map {
            !it[SettingKeys.SUPABASE_URL].isNullOrBlank() &&
                !it[SettingKeys.SUPABASE_ANON_KEY].isNullOrBlank()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _syncStatus = MutableStateFlow<String?>(null)
    val syncStatus: StateFlow<String?> = _syncStatus.asStateFlow()

    fun saveSyncConfig(url: String, anonKey: String) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.saveSetting(SettingKeys.SUPABASE_URL, url.trim())
            repo.saveSetting(SettingKeys.SUPABASE_ANON_KEY, anonKey.trim())
            showMessage("تم حفظ إعدادات المزامنة")
        }
    }

    fun syncNow(silent: Boolean = false) {
        if (_syncing.value) return
        viewModelScope.launch {
            _syncing.value = true
            try {
                when (val result = repo.syncNow()) {
                    is SyncResult.NotConfigured -> {
                        _syncStatus.value = "المزامنة غير مفعّلة — التطبيق يعمل دون إنترنت"
                        if (!silent) showMessage("أدخل بيانات Supabase أولاً لتفعيل المزامنة")
                    }
                    is SyncResult.Success -> {
                        _syncStatus.value =
                            "تمت المزامنة: رُفع ${result.pushed} ونُزّل ${result.pulled}"
                        if (!silent) showMessage("تمت المزامنة بنجاح")
                    }
                    is SyncResult.Partial -> {
                        _syncStatus.value =
                            "مزامنة جزئية: رُفع ${result.pushed} — ${result.error}"
                        if (!silent) showMessage("تعذرت المزامنة كاملة، ستبقى البيانات محفوظة محلياً")
                    }
                    is SyncResult.Failed -> {
                        _syncStatus.value = "فشلت المزامنة: ${result.error}"
                        if (!silent) showMessage("فشلت المزامنة — تحقق من الاتصال والبيانات")
                    }
                }
            } finally {
                _syncing.value = false
            }
        }
    }

    // ---- Demo data / wipe (manager-only) ----
    fun loadDemoData(onDone: () -> Unit = {}) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.loadDemoData()
            showMessage("تم تحميل البيانات التجريبية")
            onDone()
        }
    }

    fun clearAllData(onDone: () -> Unit = {}) {
        if (!isManager()) return
        viewModelScope.launch {
            repo.clearAllData()
            showMessage("تم مسح كل البيانات")
            onDone()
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
}
