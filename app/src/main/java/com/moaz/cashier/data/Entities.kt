package com.moaz.cashier.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entities — these 7 tables mirror the delivered Cashier web version
 * (server/src/schema.ts) exactly, so the Android app and the web app share
 * the same data model.
 */

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val barcode: String = "",
    val category: String = "",
    val cost: Double = 0.0,
    val price: Double = 0.0,
    val stock: Int = 0,
    val lowStockThreshold: Int = 5
)

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val note: String = ""
)

@Entity(tableName = "sales")
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long? = null,
    /** cash | transfer | credit */
    val paymentMethod: String = "cash",
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val total: Double = 0.0,
    val paid: Double = 0.0,
    val voided: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sale_items")
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long = 0,
    val productId: Long = 0,
    val productName: String = "",
    val price: Double = 0.0,
    val cost: Double = 0.0,
    val quantity: Int = 1
)

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String = "",
    val amount: Double = 0.0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "payments")
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long = 0,
    val amount: Double = 0.0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class Setting(
    @PrimaryKey val key: String,
    val value: String = ""
)

/** One line in the shopping cart (kept in memory, not a table). */
data class CartLine(
    val product: Product,
    val quantity: Int
)

/** Top-sellers report row. */
data class TopSeller(
    val productName: String,
    val totalQty: Int,
    val totalAmount: Double
)

object SettingKeys {
    const val SHOP_NAME = "shop_name"
    const val CURRENCY = "currency"
    const val PHONE = "phone"
}

object Defaults {
    const val SHOP_NAME = "محلي"
    const val CURRENCY = "ج.س"
    const val PHONE = ""
}
