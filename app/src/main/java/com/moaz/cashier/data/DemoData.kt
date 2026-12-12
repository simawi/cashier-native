package com.moaz.cashier.data

/**
 * Sample data shown when the shop owner taps "تحميل بيانات تجريبية"
 * (Load demo data) while demonstrating the app to a customer.
 * The demo sales are spread over the last 14 days so the reports
 * chart is not empty during a demo.
 */
object DemoData {

    val products = listOf(
        Product(name = "سكر 1 كيلو", barcode = "1001", category = "مواد غذائية", cost = 900.0, price = 1200.0, stock = 40, lowStockThreshold = 5),
        Product(name = "أرز 5 كيلو", barcode = "1002", category = "مواد غذائية", cost = 4500.0, price = 5500.0, stock = 25, lowStockThreshold = 5),
        Product(name = "زيت طعام 1 لتر", barcode = "1003", category = "مواد غذائية", cost = 2800.0, price = 3500.0, stock = 30, lowStockThreshold = 5),
        Product(name = "شاي الغزالتين 100غ", barcode = "1004", category = "مشروبات", cost = 700.0, price = 1000.0, stock = 60, lowStockThreshold = 10),
        Product(name = "صابون غسيل", barcode = "1005", category = "منظفات", cost = 350.0, price = 500.0, stock = 4, lowStockThreshold = 10),
        Product(name = "عصير مانجو 1 لتر", barcode = "1006", category = "مشروبات", cost = 1100.0, price = 1500.0, stock = 50, lowStockThreshold = 5),
        Product(name = "دقيق 1 كيلو", barcode = "1007", category = "مواد غذائية", cost = 800.0, price = 1100.0, stock = 35, lowStockThreshold = 5),
        Product(name = "معجون أسنان", barcode = "1008", category = "عناية", cost = 900.0, price = 1300.0, stock = 20, lowStockThreshold = 5)
    )

    val customers = listOf(
        Customer(name = "أحمد محمد", phone = "0912345678", note = "زبون دائم"),
        Customer(name = "فاطمة علي", phone = "0923456789"),
        Customer(name = "خالد حسن", phone = "0934567890", note = "يدفع آخر الشهر")
    )

    val expenses = listOf(
        Expense(title = "كهرباء المحل", category = "خدمات", amount = 15000.0),
        Expense(title = "إيجار المحل", category = "إيجار", amount = 120000.0),
        Expense(title = "نظافة", category = "خدمات", amount = 5000.0)
    )

    /** Inserts a few demo sales (with items) spread over the last 14 days. */
    suspend fun demoSales(db: AppDatabase) {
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
            val lines = picks.map { (idx, qty) -> stored[idx] to qty }
            val subtotal = lines.sumOf { (p, q) -> p.price * q }
            val customerId = if (method == "credit") 1L else null
            val saleId = saleDao.insertSale(
                Sale(
                    customerId = customerId,
                    paymentMethod = method,
                    subtotal = subtotal,
                    discount = 0.0,
                    total = subtotal,
                    paid = if (method == "credit") 0.0 else subtotal,
                    createdAt = now - daysAgo * day
                )
            )
            saleDao.insertItems(
                lines.map { (p, q) ->
                    SaleItem(
                        saleId = saleId,
                        productId = p.id,
                        productName = p.name,
                        price = p.price,
                        cost = p.cost,
                        quantity = q
                    )
                }
            )
        }
    }
}
