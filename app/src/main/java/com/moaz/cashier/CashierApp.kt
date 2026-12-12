package com.moaz.cashier

import android.app.Application
import com.moaz.cashier.data.AppDatabase
import com.moaz.cashier.data.CashierRepository

class CashierApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: CashierRepository by lazy { CashierRepository(database) }
}
