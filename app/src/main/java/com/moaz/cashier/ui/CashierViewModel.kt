package com.moaz.cashier.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moaz.cashier.auth.FirebaseAuthManager
import com.moaz.cashier.auth.FirebaseGateState
import com.moaz.cashier.auth.AccountAccess
import com.moaz.cashier.auth.AccountDecision
import com.moaz.cashier.auth.AccountState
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
                            AccountState.Blocked("تم إيقاف حسابك، راجع المدير")
                    }
                    AccountDecision.NotLinked -> {
                        _currentUser.value = null
                        _accountState.value = AccountState.Blocked(
                            "هذا الحساب غير مرتبط بهذا المحل"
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
            onResult("سجّل الدخول وأكّد إيميلك أولاً")
            return
        }
        if (name.isBlank()) {
            onResult("اكتب اسم المدير")
            return
        }
        viewModelScope.launch {
            if (repo.managerCount() > 0) {
                onResult("يوجد مدير مسجل على هذا الجهاز مسبقاً")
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
            onResult("إنشاء حسابات الموظفين للمدير فقط")
            return
        }
        val cleanEmail = email.trim()
        when {
            name.isBlank() -> { onResult("اكتب اسم الموظف"); return }
            !cleanEmail.contains("@") || !cleanEmail.contains(".") -> {
                onResult("صيغة الإيميل غير صحيحة"); return
            }
            temporaryPassword.length < 6 -> {
                onResult("كلمة السر المؤقتة يجب أن تكون 6 أحرف أو أكثر"); return
            }
            users.value.any { it.email.equals(cleanEmail, ignoreCase = true) } -> {
                onResult("هذا الإيميل مرتبط بمستخدم على هذا الجهاز مسبقاً"); return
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
                    showMessage(
                        if (created.verificationEmailSent) {
                            "تم إنشاء حساب الموظف — أرسلنا رابط التأكيد إلى إيميله"
                        } else {
                            "تم إنشاء حساب الموظف، لكن تعذّر إرسال رابط التأكيد — " +
                                "يقدر يطلب رابطاً جديداً من شاشة تأكيد الإيميل"
                        }
                    )
                    onResult(null)
                }
                .onFailure { onResult(firebaseAuth.arabicError(it)) }
        }
    }

    fun setUserActive(user: User, active: Boolean) {
        if (!AccountAccess.canModifyEmployee(_currentUser.value, user)) return
        viewModelScope.launch {
            repo.updateUser(user.copy(active = active))
            showMessage(if (active) "تم تفعيل الموظف" else "تم إيقاف الموظف")
        }
    }

    /**
     * Removes the employee's local mapping (they can no longer enter this
     * shop). Their Firebase account itself is NOT deleted.
     */
    fun removeEmployee(user: User) {
        if (!AccountAccess.canModifyEmployee(_currentUser.value, user)) return
        viewModelScope.launch {
            repo.deleteUser(user)
            showMessage("تمت إزالة الموظف من هذا المحل")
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
        _cart.value = emptyList()
        _discountMinor.value = 0L
        resolveAccountState()
        showMessage("تم تسجيل الخروج")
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
