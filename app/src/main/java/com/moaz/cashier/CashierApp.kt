package com.moaz.cashier

import android.app.Application
import com.moaz.cashier.data.AppDatabase
import com.moaz.cashier.data.CashierRepository

class CashierApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Record the last crash before anything else can fail, so a
        // silent close leaves a report in Settings -> About.
        com.moaz.cashier.util.CrashLog.install(this)
    }

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: CashierRepository by lazy { CashierRepository(database) }
}
