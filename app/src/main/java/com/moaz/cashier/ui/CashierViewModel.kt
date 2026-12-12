package com.moaz.cashier.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moaz.cashier.data.CartLine
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Defaults
import com.moaz.cashier.data.Expense
import com.moaz.cashier.data.Payment
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.SettingKeys
import com.moaz.cashier.data.TopSeller
import com.moaz.cashier.data.CashierRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class CashierViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as com.moaz.cashier.CashierApp).repository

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

    val currency: StateFlow<String> = settingsMap
        .map { it[SettingKeys.CURRENCY] ?: Defaults.CURRENCY }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Defaults.CURRENCY)

    val shopPhone: StateFlow<String> = settingsMap
        .map { it[SettingKeys.PHONE] ?: Defaults.PHONE }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Defaults.PHONE)

    fun saveSettings(name: String, currencyValue: String, phone: String) {
        viewModelScope.launch {
            repo.saveSetting(SettingKeys.SHOP_NAME, name.ifBlank { Defaults.SHOP_NAME })
            repo.saveSetting(SettingKeys.CURRENCY, currencyValue.ifBlank { Defaults.CURRENCY })
            repo.saveSetting(SettingKeys.PHONE, phone)
        }
    }

    // ---- Cart ----
    private val _cart = MutableStateFlow<List<CartLine>>(emptyList())
    val cart: StateFlow<List<CartLine>> = _cart.asStateFlow()

    private val _discount = MutableStateFlow(0.0)
    val discount: StateFlow<Double> = _discount.asStateFlow()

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

    fun setDiscount(value: Double) {
        _discount.value = value.coerceAtLeast(0.0)
    }

    fun cartSubtotal(): Double = _cart.value.sumOf { it.product.price * it.quantity }
    fun cartTotal(): Double = (cartSubtotal() - _discount.value).coerceAtLeast(0.0)

    /**
     * Completes the sale and returns the new sale id (or -1).
     * The cart is cleared on success.
     */
    fun completeSale(
        customerId: Long?,
        paymentMethod: String,
        paid: Double,
        onDone: (Long) -> Unit
    ) {
        val lines = _cart.value
        if (lines.isEmpty()) return
        viewModelScope.launch {
            val id = repo.completeSale(
                lines = lines,
                customerId = customerId,
                paymentMethod = paymentMethod,
                discount = _discount.value,
                paid = paid
            )
            if (id > 0) {
                _cart.value = emptyList()
                _discount.value = 0.0
            }
            onDone(id)
        }
    }

    // ---- Products ----
    fun saveProduct(product: Product) {
        viewModelScope.launch { repo.saveProduct(product) }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch { repo.deleteProduct(product) }
    }

    fun searchProducts(q: String): StateFlow<List<Product>> =
        repo.searchProducts(q)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Customers ----
    fun saveCustomer(customer: Customer, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch { onDone(repo.saveCustomer(customer)) }
    }

    fun deleteCustomer(customer: Customer) {
        viewModelScope.launch { repo.deleteCustomer(customer) }
    }

    fun recordPayment(payment: Payment) {
        viewModelScope.launch { repo.recordPayment(payment) }
    }

    suspend fun customerDebt(customerId: Long): Double = repo.customerDebt(customerId)

    fun paymentsForCustomer(customerId: Long) = repo.paymentsForCustomer(customerId)

    // ---- Expenses ----
    fun addExpense(expense: Expense) {
        viewModelScope.launch { repo.addExpense(expense) }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch { repo.deleteExpense(expense) }
    }

    // ---- Reports ----
    data class ReportData(
        val salesTotal: Double,
        val profit: Double,
        val expensesTotal: Double,
        val topSellers: List<TopSeller>,
        val dailyTotals: List<Pair<Long, Double>> // day-start millis -> total
    )

    private val _report = MutableStateFlow<ReportData?>(null)
    val report: StateFlow<ReportData?> = _report.asStateFlow()

    private val _reportPeriod = MutableStateFlow(ReportPeriod.MONTH)
    val reportPeriod: StateFlow<ReportPeriod> = _reportPeriod.asStateFlow()

    enum class ReportPeriod { TODAY, MONTH, LAST_14_DAYS }

    fun loadReport(period: ReportPeriod) {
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
            val top = repo.topSellersBetween(start, end)
            // Daily totals for the chart (last 14 days).
            val day = 24L * 60 * 60 * 1000
            val salesList = repo.salesBetween(end - 14 * day, end)
            val daily = (0 until 14).map { i ->
                val dayStart = startOfDay(end - (13 - i) * day)
                val total = salesList
                    .filter { it.createdAt in dayStart until dayStart + day }
                    .sumOf { it.total }
                dayStart to total
            }
            _report.value = ReportData(salesTotal, profit, expensesTotal, top, daily)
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

    // ---- Demo data / wipe ----
    fun loadDemoData(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.loadDemoData()
            onDone()
        }
    }

    fun clearAllData(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.clearAllData()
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
            currency = currency.value,
            phone = shopPhone.value,
            sale = sale,
            items = items,
            customerName = customerName
        )
    }
}
