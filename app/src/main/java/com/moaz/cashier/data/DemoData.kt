package com.moaz.cashier.data

import com.moaz.cashier.money.SaleCalculator

/**
 * Sample data shown when the shop owner taps "تحميل بيانات تجريبية"
 * (Load demo data) while demonstrating the app to a customer.
 * The demo sales are spread over the last 14 days so the reports
 * chart is not empty during a demo.
 *
 * All amounts are minor units (piasters): 120_000 = 1,200.00 SDG.
 */
object DemoData {

    val products = listOf(
        Product(name = "سكر 1 كيلو", barcode = "1001", category = "مواد غذائية", costMinor = 90_000, priceMinor = 120_000, stock = 40, lowStockThreshold = 5),
        Product(name = "أرز 5 كيلو", barcode = "1002", category = "مواد غذائية", costMinor = 450_000, priceMinor = 550_000, stock = 25, lowStockThreshold = 5),
        Product(name = "زيت طعام 1 لتر", barcode = "1003", category = "مواد غذائية", costMinor = 280_000, priceMinor = 350_000, stock = 30, lowStockThreshold = 5),
        Product(name = "شاي الغزالتين 100غ", barcode = "1004", category = "مشروبات", costMinor = 70_000, priceMinor = 100_000, stock = 60, lowStockThreshold = 10),
        Product(name = "صابون غسيل", barcode = "1005", category = "منظفات", costMinor = 35_000, priceMinor = 50_000, stock = 4, lowStockThreshold = 10),
        Product(name = "عصير مانجو 1 لتر", barcode = "1006", category = "مشروبات", costMinor = 110_000, priceMinor = 150_000, stock = 50, lowStockThreshold = 5),
        Product(name = "دقيق 1 كيلو", barcode = "1007", category = "مواد غذائية", costMinor = 80_000, priceMinor = 110_000, stock = 35, lowStockThreshold = 5),
        Product(name = "معجون أسنان", barcode = "1008", category = "عناية", costMinor = 90_000, priceMinor = 130_000, stock = 20, lowStockThreshold = 5)
    )

    val customers = listOf(
        Customer(name = "أحمد محمد", phone = "0912345678", note = "زبون دائم"),
        Customer(name = "فاطمة علي", phone = "0923456789"),
        Customer(name = "خالد حسن", phone = "0934567890", note = "يدفع آخر الشهر")
    )

    val expenses = listOf(
        Expense(title = "كهرباء المحل", category = "خدمات", amountMinor = 1_500_000),
        Expense(title = "إيجار المحل", category = "إيجار", amountMinor = 12_000_000),
        Expense(title = "نظافة", category = "خدمات", amountMinor = 500_000)
    )

    /**
     * Inserts a few demo sales (with items) spread over the last 14
     * days. [creditCustomerId] must be the id of the demo customer
     * actually created by the caller, so the credit demo sale links
     * to that customer instead of a guessed id.
     */
    suspend fun demoSales(db: AppDatabase, creditCustomerId: Long?) {
        val day = 24L * 60 * 60 * 1000
        val now = System.currentTimeMillis()
        val saleDao = db.saleDao()
        val productDao = db.productDao()
        // Insert all demo products once; the first 6 are used in demo sales.
        val stored = products.map { p ->
            val id = productDao.upsert(p)
            p.copy(id = id)
        }
        val demoProducts = stored.take(6)
        val plan = listOf(
            Triple(0, listOf(0 to 2, 3 to 3), "cash"),
            Triple(1, listOf(1 to 1, 5 to 2), "cash"),
            Triple(2, listOf(2 to 2, 0 to 1), "transfer"),
            Triple(4, listOf(3 to 5, 4 to 2), "cash"),
            Triple(6, listOf(1 to 2, 2 to 1, 5 to 3), "credit"),
            Triple(9, listOf(0 to 3, 3 to 2), "cash"),
            Triple(12, listOf(4 to 4, 5 to 2), "transfer")
        )
        for ((daysAgo, picks, method) in plan) {
            val lines = picks.map { (idx, qty) -> demoProducts[idx] to qty }
            val subtotal = SaleCalculator.subtotal(
                lines.map { (p, q) -> p.priceMinor to q }
            )
            val customerId = if (method == "credit") {
                creditCustomerId
            } else {
                null
            }
            val saleId = saleDao.insertSale(
                Sale(
                    customerId = customerId,
                    paymentMethod = method,
                    subtotalMinor = subtotal,
                    discountMinor = 0,
                    totalMinor = subtotal,
                    paidMinor = if (method == "credit") 0 else subtotal,
                    // Split fields consistent with the method, exactly
                    // like a real sale: paid = cash + transfer.
                    cashPaidMinor = if (method == "cash") subtotal else 0,
                    transferPaidMinor = if (method == "transfer") {
                        subtotal
                    } else {
                        0
                    },
                    creditMinor = if (method == "credit") subtotal else 0,
                    currencyCode = "SDG",
                    createdAt = now - daysAgo * day
                )
            )
            saleDao.insertItems(
                lines.map { (p, q) ->
                    SaleItem(
                        saleId = saleId,
                        productId = p.id,
                        productName = p.name,
                        priceMinor = p.priceMinor,
                        costMinor = p.costMinor,
                        quantity = q
                    )
                }
            )
        }
    }
}
