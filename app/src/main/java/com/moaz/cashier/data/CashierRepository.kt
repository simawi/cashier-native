package com.moaz.cashier.data

import androidx.room.withTransaction
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.sync.JsonUtil
import com.moaz.cashier.sync.SyncEngine
import com.moaz.cashier.sync.SyncResult
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf
import com.moaz.cashier.util.ImportReport
import com.moaz.cashier.util.ImportedProduct
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Single access point for all data operations. A completed sale is written
 * inside one Room transaction: the sale row, its items, the stock decrement
 * and the sync-outbox entries either all succeed or all fail together.
 *
 * Offline-first: every mutation also records a sync_queue outbox entry in
 * the same transaction. Nothing here touches the network, so sales are
 * never blocked by connectivity. User account mappings are never synced.
 */
class CashierRepository(private val db: AppDatabase) {

    private val syncEngine = SyncEngine(db)

    // ---- Sync outbox helpers ----
    private suspend fun enqueue(
        entityType: String,
        entityId: Long,
        operation: String,
        payload: String
    ) {
        db.syncQueueDao().insert(
            SyncQueueEntry(
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payload = payload
            )
        )
    }

    private suspend fun enqueueUpsert(entityType: String, entityId: Long, payload: String) =
        enqueue(entityType, entityId, SyncOps.UPSERT, payload)

    private suspend fun enqueueDelete(entityType: String, entityId: Long) =
        enqueue(entityType, entityId, SyncOps.DELETE, JsonUtil.obj(listOf("id" to entityId)))

    /** Fiscal closing guard shared by every dated-record mutation,
     *  not only the accounting screen: a closed period's derived
     *  journal entries must not change silently from elsewhere. */
    private suspend fun requirePeriodOpen(at: Long) {
        val raw = db.settingDao().get(SettingKeys.ACCOUNTING_MODULES)
            ?: return
        val closedUntil = try {
            org.json.JSONObject(raw).optLong("closedUntil", 0L)
        } catch (e: Exception) {
            0L
        }
        if (closedUntil > 0L && at <= closedUntil) {
            throw IllegalStateException(
                "هذه الفترة المالية مقفلة — أعد فتحها من المحاسبة أولاً"
            )
        }
    }

    /** round(amount * numerator / denominator), half-up, saturating. */
    private fun proportionalCost(
        amountMinor: Long,
        numerator: Long,
        denominator: Long
    ): Long {
        if (amountMinor <= 0L || numerator <= 0L || denominator <= 0L) {
            return 0L
        }
        val exact = java.math.BigDecimal(amountMinor)
            .multiply(java.math.BigDecimal(numerator))
            .divide(
                java.math.BigDecimal(denominator), 0,
                java.math.RoundingMode.HALF_UP
            )
        return try {
            exact.longValueExact()
        } catch (e: ArithmeticException) {
            Long.MAX_VALUE
        }
    }

    val pendingSyncCount: Flow<Int> = db.syncQueueDao().pendingCount()

    /** Firestore sync under the shop owner's account UID (v1.5.0). */
    suspend fun syncNow(ownerUid: String): SyncResult =
        syncEngine.syncNow(ownerUid)

    // ---- Products ----
    val products: Flow<List<Product>> = db.productDao().getAll()
    fun searchProducts(q: String): Flow<List<Product>> = db.productDao().search(q)
    val lowStockProducts: Flow<List<Product>> = db.productDao().getLowStock()

    /**
     * Saves a product. A non-blank barcode must be unique across
     * products and variants, and a non-blank scale code unique across
     * products (compared ignoring leading zeros, the way scale labels
     * are matched); duplicates throw an Arabic error and save nothing.
     */
    suspend fun saveProduct(product: Product): Long {
        val cleaned = product.copy(
            barcode = product.barcode.trim(),
            scaleCode = product.scaleCode.trim()
        )
        var id = cleaned.id
        db.withTransaction {
            if (cleaned.barcode.isNotEmpty()) {
                val clash = db.productDao()
                    .getByBarcodeExcluding(cleaned.barcode, cleaned.id)
                val variantClash = db.variantDao()
                    .getByBarcode(cleaned.barcode)
                if (clash != null || variantClash != null) {
                    throw IllegalStateException(
                        "الباركود %s مستخدم لمنتج آخر\u0001" + cleaned.barcode
                    )
                }
            }
            if (cleaned.scaleCode.isNotEmpty()) {
                fun normalized(code: String): String =
                    code.trim().trimStart('0').ifEmpty { "0" }
                val clash = db.productDao().getAllOnce().any {
                    it.id != cleaned.id && it.scaleCode.isNotBlank() &&
                        normalized(it.scaleCode) ==
                        normalized(cleaned.scaleCode)
                }
                if (clash) {
                    throw IllegalStateException(
                        "كود الميزان %s مستخدم لمنتج آخر\u0001" + cleaned.scaleCode
                    )
                }
            }
            id = db.productDao().upsert(cleaned)
            enqueueUpsert("products", id, productPayload(cleaned.copy(id = id)))
        }
        return id
    }

    /**
     * Deletes a product with its variants and add-ons (all queued).
     * A product (or any of its variants) still holding stock is
     * refused unless [confirmedWithStock] — the UI sets that only
     * after an explicit confirmation naming the stock that will
     * be lost, so inventory can never vanish on a stray tap.
     */
    suspend fun deleteProduct(
        product: Product,
        confirmedWithStock: Boolean = false
    ) {
        db.withTransaction {
            val stored = db.productDao().getById(product.id)
                ?: return@withTransaction
            val variants = db.variantDao().getByProductOnce(product.id)
            val stockUnits = stored.stock.coerceAtLeast(0).toLong() +
                variants.sumOf { it.stock.coerceAtLeast(0).toLong() }
            if (stockUnits > 0L && !confirmedWithStock) {
                throw IllegalStateException(
                    "لا يمكن حذف منتج لديه مخزون (%s وحدة) — " +
                        "صفّر المخزون أولاً أو أكّد الحذف مع المخزون" +
                        "\u0001" + stockUnits
                )
            }
            val addons = db.addonDao().getByProductOnce(product.id)
            db.variantDao().deleteByProduct(product.id)
            db.addonDao().deleteByProduct(product.id)
            db.productDao().delete(product)
            variants.forEach { enqueueDelete("product_variant", it.id) }
            addons.forEach { enqueueDelete("product_addon", it.id) }
            enqueueDelete("products", product.id)
        }
    }

    // ---- Customers ----
    val customers: Flow<List<Customer>> = db.customerDao().getAll()

    suspend fun saveCustomer(customer: Customer): Long {
        var id = customer.id
        db.withTransaction {
            // Editing a customer must never wipe their loyalty
            // balance: the editor does not own the points field, so
            // an update always keeps the stored balance (points only
            // move through sales, returns and voids).
            val stored = if (customer.id != 0L) {
                db.customerDao().getById(customer.id)
            } else {
                null
            }
            val toSave = if (stored != null) {
                customer.copy(loyaltyPoints = stored.loyaltyPoints)
            } else {
                customer.copy(
                    loyaltyPoints = 0L // security: never caller-supplied on create
                )
            }
            id = db.customerDao().upsert(toSave)
            enqueueUpsert("customers", id, customerPayload(toSave.copy(id = id)))
        }
        return id
    }

    /**
     * Deletes a customer. Sales/payments history is kept, but a
     * customer who still owes money cannot be deleted — that would
     * orphan the debt. Throws an Arabic error in that case.
     */
    suspend fun deleteCustomer(customer: Customer) {
        // Debt/points are re-checked INSIDE the deleting
        // transaction, against the stored row: a credit sale or a
        // loyalty award landing between an outside check and the
        // delete must not be orphaned/erased by a stale decision.
        // Sales/payments history itself is kept (never cascaded).
        db.withTransaction {
            val stored = db.customerDao().getById(customer.id)
                ?: return@withTransaction
            val balance = customerDebt(stored.id)
            if (balance > 0L) {
                throw IllegalStateException(
                    "لا يمكن حذف عميل عليه دين مستحق — سدّد الدين أولاً"
                )
            }
            if (balance < 0L) {
                // A credit balance is the customer's money held by
                // the shop; deleting the customer would lose it.
                throw IllegalStateException(
                    "لا يمكن حذف عميل له رصيد دائن لصالحه — " +
                        "سوِّ الرصيد أولاً حتى لا يضيع"
                )
            }
            if (stored.loyaltyPoints > 0L) {
                throw IllegalStateException(
                    "لا يمكن حذف عميل لديه نقاط ولاء — استبدل النقاط أو أبقِ العميل"
                )
            }
            db.customerDao().delete(stored)
            enqueueDelete("customers", stored.id)
        }
    }

    suspend fun getCustomer(id: Long): Customer? = db.customerDao().getById(id)

    /**
     * Signed customer balance in minor units: positive = debt the
     * customer owes, negative = credit balance in the customer's
     * favour (advance payment / overpayment), zero = settled.
     * The credit part is real money the shop holds: it shows in
     * the UI, blocks customer deletion, and is applied
     * automatically against the customer's next credit sale
     * (payments keep offsetting later credit in this same sum).
     * Callers that need "debt owed" only must coerceAtLeast(0).
     */
    suspend fun customerDebt(customerId: Long): Long {
        val credit = db.saleDao().creditBalanceForCustomer(customerId)
        val paid = db.paymentDao().totalByCustomer(customerId)
        val debtReturns = db.saleReturnDao().getAllOnce()
            .filter { it.customerId == customerId && it.refundMethod == "debt" }
            .sumOf { it.totalMinor }
        return SaleCalculator.signedDebt(credit, paid + debtReturns)
    }

    /** Total outstanding customer debt across all customers (minor units). */
    suspend fun totalOutstandingDebt(): Long {
        val credits = db.saleDao().creditBalancesByCustomer()
        val payments = db.paymentDao().totalsByCustomer()
            .associate { it.customerId to it.totalMinor }
        val debtReturns = db.saleReturnDao().getAllOnce()
            .filter { it.refundMethod == "debt" && it.customerId != null }
            .groupBy { it.customerId!! }
            .mapValues { entry -> entry.value.sumOf { it.totalMinor } }
        return credits.sumOf { credit ->
            SaleCalculator.debtAfterPayment(
                credit.balanceMinor,
                (payments[credit.customerId] ?: 0L) +
                    (debtReturns[credit.customerId] ?: 0L)
            )
        }
    }

    fun paymentsForCustomer(customerId: Long): Flow<List<Payment>> =
        db.paymentDao().getByCustomer(customerId)

    suspend fun recordPayment(payment: Payment): Long {
        // Financial input guard (repository is the last line, the
        // UI checks too): a non-positive amount or a payment with
        // no real customer reference is rejected, never stored —
        // a negative payment would silently inflate the debt and
        // an orphan payment would corrupt drawer/debt totals.
        if (payment.amountMinor <= 0L) {
            throw IllegalStateException(
                "أدخل مبلغاً صحيحاً أكبر من صفر"
            )
        }
        if (payment.method != "cash" && payment.method != "transfer") {
            throw IllegalStateException("طريقة دفع غير صالحة")
        }
        var id = payment.id
        db.withTransaction {
            if (payment.customerId <= 0L ||
                db.customerDao().getById(payment.customerId) == null
            ) {
                throw IllegalStateException(
                    "اختر العميل أولاً — الدفعة بلا مرجع عميل صالح"
                )
            }
            // Overpayment / advance payment is allowed: the excess
            // stays as a signed credit balance in the customer's
            // favour (customerDebt() goes negative) and is applied
            // automatically to their next credit sale.
            id = db.paymentDao().upsert(payment)
            enqueueUpsert("payments", id, paymentPayload(payment.copy(id = id)))
        }
        return id
    }

    // ---- Sales ----
    val sales: Flow<List<Sale>> = db.saleDao().getAllDesc()

    /**
     * Completes a sale in minor units: inserts the sale + items, decrements
     * stock and records sync outbox entries, all in one transaction.
     * Returns the new sale id, or -1 for an empty cart.
     *
     * v1.9.0: line prices come from [CartLine.unitPriceMinor] (variant /
     * add-ons / weighed amount included). [discountMinor] is the manual
     * discount only; the promo is RE-VALIDATED inside the transaction
     * (active, expiry, usage limit, minimum) and its discount recomputed
     * from the stored code — a stale/invalid promo throws an Arabic
     * error and no sale is recorded. Stock is likewise re-validated
     * inside the transaction, aggregated per product/variant across
     * lines; insufficient stock throws instead of going negative.
     * Weighed lines (weightGrams > 0) and scale price-mode lines
     * ([CartLine.isScalePriceLine]) decrement no unit stock.
     */
    suspend fun completeSale(
        lines: List<CartLine>,
        customerId: Long?,
        paymentMethod: String,
        discountMinor: Long,
        paidMinor: Long,
        currencyCode: String,
        soldByName: String,
        cashPaidMinor: Long = -1L,
        transferPaidMinor: Long = 0L,
        creditMinor: Long = -1L,
        shiftId: Long? = null,
        promoCode: String = "",
        promoDiscountMinor: Long = 0L,
        loyaltyPointsRedeemed: Long = 0L
    ): Long {
        if (lines.isEmpty()) return -1L
        if (lines.any { it.quantity <= 0 }) {
            throw IllegalStateException("كمية غير صالحة في السلة")
        }
        val subtotal = SaleCalculator.subtotal(
            lines.map { it.unitPriceMinor to it.quantity }
        )
        val manualDiscount = discountMinor.coerceAtLeast(0L)
        var saleId = -1L
        db.withTransaction {
            // --- Promo revalidation against the stored code ---
            val cleanPromoCode = promoCode.trim()
            var effectivePromoDiscount = 0L
            var storedPromoCode = ""
            if (cleanPromoCode.isNotEmpty()) {
                val promo = db.promoDao().getByCode(cleanPromoCode)
                    ?: throw IllegalStateException("كود الخصم غير موجود")
                val now = System.currentTimeMillis()
                when {
                    !promo.active -> throw IllegalStateException(
                        "كود الخصم غير مفعّل"
                    )
                    promo.expiryAt > 0L && promo.expiryAt < now ->
                        throw IllegalStateException(
                            "انتهت صلاحية كود الخصم"
                        )
                    promo.usageLimit > 0 &&
                        promo.usedCount >= promo.usageLimit ->
                        throw IllegalStateException(
                            "تم استنفاد عدد مرات استخدام كود الخصم"
                        )
                    subtotal < promo.minTotalMinor ->
                        throw IllegalStateException(
                            "كود الخصم لا ينطبق على قيمة هذه السلة"
                        )
                }
                effectivePromoDiscount = SaleCalculator.promoDiscount(
                    promo.type, promo.value, subtotal, manualDiscount
                )
                if (effectivePromoDiscount > 0L) {
                    storedPromoCode = promo.code
                }
            } else if (promoDiscountMinor > 0L) {
                // A discount without a code cannot be honoured.
                throw IllegalStateException("كود الخصم غير موجود")
            }
            // --- Loyalty redemption, re-validated in-transaction ---
            // The customer row and the loyalty settings are re-read
            // here, so a stale balance or a settings change since
            // checkout opened can never over-redeem. Redeeming
            // requires a customer; the discount is capped by the
            // balance and by the amount still due after the manual
            // and promo discounts.
            val loyaltySettings = loyaltySettings()
            val loyaltyCustomer = customerId?.let {
                db.customerDao().getById(it)
            }
            if (creditMinor > 0L && customerId != null &&
                loyaltyCustomer == null
            ) {
                throw IllegalStateException(
                    "العميل غير موجود — لا يمكن البيع بالدين له"
                )
            }
            var effectiveLoyaltyPoints = 0L
            var effectiveLoyaltyDiscount = 0L
            if (loyaltyPointsRedeemed > 0L) {
                if (loyaltyCustomer == null) {
                    throw IllegalStateException(
                        "اختر العميل أولاً لاستبدال نقاط الولاء"
                    )
                }
                if (!loyaltySettings.canRedeem) {
                    throw IllegalStateException(
                        "نقاط الولاء غير مفعّلة في الإعدادات"
                    )
                }
                val dueBeforeLoyalty = SaleCalculator.total(
                    subtotal, manualDiscount + effectivePromoDiscount
                )
                effectiveLoyaltyPoints = minOf(
                    loyaltyPointsRedeemed,
                    LoyaltyMath.maxRedeemablePoints(
                        loyaltySettings,
                        loyaltyCustomer.loyaltyPoints,
                        dueBeforeLoyalty
                    )
                )
                if (effectiveLoyaltyPoints <= 0L) {
                    throw IllegalStateException(
                        "رصيد نقاط العميل لا يكفي للاستبدال"
                    )
                }
                effectiveLoyaltyDiscount =
                    LoyaltyMath.redeemDiscountMinor(
                        loyaltySettings,
                        effectiveLoyaltyPoints,
                        dueBeforeLoyalty
                    )
            }
            val effectiveDiscount = manualDiscount +
                effectivePromoDiscount + effectiveLoyaltyDiscount
            val total = SaleCalculator.total(subtotal, effectiveDiscount)
            // Points are earned on the final total, with a customer.
            val loyaltyPointsEarned = if (loyaltyCustomer != null) {
                LoyaltyMath.earnedPoints(loyaltySettings, total)
            } else {
                0L
            }

            // --- Stock revalidation, aggregated across lines ---
            val variantQty = mutableMapOf<Long, Int>()
            val productQty = mutableMapOf<Long, Int>()
            for (line in lines) {
                when {
                    line.isWeightLine || line.isScalePriceLine -> Unit
                    line.variant != null -> variantQty[line.variant!!.id] =
                        (variantQty[line.variant!!.id] ?: 0) + line.quantity
                    else -> productQty[line.product.id] =
                        (productQty[line.product.id] ?: 0) + line.quantity
                }
            }
            for ((variantId, needed) in variantQty) {
                val variant = db.variantDao().getById(variantId)
                    ?: throw IllegalStateException("نوع منتج غير موجود")
                if (variant.stock < needed) {
                    val owner = db.productDao().getById(variant.productId)
                    throw IllegalStateException(
                        "المخزون غير كافٍ: %s (%s) — المتاح %s والمطلوب %s" +
                            "\u0001" + (owner?.name ?: "") +
                            "\u0001" + variant.name +
                            "\u0001" + variant.stock +
                            "\u0001" + needed
                    )
                }
            }
            for ((productId, needed) in productQty) {
                val product = db.productDao().getById(productId)
                    ?: throw IllegalStateException("منتج غير موجود في المخزون")
                if (product.stock < needed) {
                    throw IllegalStateException(
                        "المخزون غير كافٍ: %s — المتاح %s والمطلوب %s" +
                            "\u0001" + product.name +
                            "\u0001" + product.stock +
                            "\u0001" + needed
                    )
                }
            }

            // A transfer overpayment is never stored as change
            // (only cash overpayment is), so refuse it explicitly
            // instead of silently clamping it away. This mirrors
            // the checkout/ViewModel guard for direct callers.
            val cashForTransferCheck = when {
                cashPaidMinor >= 0 -> cashPaidMinor.coerceIn(0L, total)
                else -> 0L
            }
            val requestedTransfer = when {
                cashPaidMinor >= 0 -> transferPaidMinor
                paymentMethod == "transfer" -> paidMinor
                else -> 0L
            }
            if (requestedTransfer < 0L ||
                requestedTransfer > total - cashForTransferCheck
            ) {
                throw IllegalStateException(
                    "مبلغ التحويل أكبر من الإجمالي — راجع المبلغ، الزيادة لا تُحفظ"
                )
            }

            // Split payment (v1.6.0): cash + transfer + credit must
            // cover the total. Legacy single-method calls derive the
            // split from paymentMethod + paidMinor.
            val cash = when {
                cashPaidMinor >= 0 -> cashPaidMinor
                paymentMethod == "transfer" -> 0L
                else -> paidMinor.coerceIn(0L, total)
            }.coerceIn(0L, total)
            val transfer = when {
                cashPaidMinor >= 0 -> transferPaidMinor
                paymentMethod == "transfer" -> paidMinor.coerceIn(0L, total)
                else -> 0L
            }.coerceIn(0L, total - cash)
            val credit = if (creditMinor >= 0) {
                creditMinor.coerceIn(0L, total - cash - transfer)
            } else {
                (total - cash - transfer).coerceAtLeast(0L)
            }
            val sale = Sale(
                customerId = customerId,
                paymentMethod = paymentMethod,
                subtotalMinor = subtotal,
                discountMinor = effectiveDiscount.coerceIn(0L, subtotal),
                promoCode = storedPromoCode,
                promoDiscountMinor = effectivePromoDiscount
                    .coerceIn(0L, subtotal),
                loyaltyDiscountMinor = effectiveLoyaltyDiscount
                    .coerceIn(0L, subtotal),
                loyaltyPointsRedeemed = effectiveLoyaltyPoints,
                loyaltyPointsEarned = loyaltyPointsEarned,
                totalMinor = total,
                paidMinor = (cash + transfer).coerceIn(0L, total),
                cashPaidMinor = cash,
                transferPaidMinor = transfer,
                creditMinor = credit,
                shiftId = shiftId,
                currencyCode = currencyCode,
                soldByName = soldByName,
                createdAt = System.currentTimeMillis()
            )
            saleId = db.saleDao().insertSale(sale)
            val storedSale = sale.copy(id = saleId)
            val items = lines.map { line ->
                SaleItem(
                    saleId = saleId,
                    productId = line.product.id,
                    productName = line.product.name,
                    priceMinor = line.unitPriceMinor,
                    costMinor = when {
                        // Weighed line: cost scales with grams
                        // (product cost is per kg). BigDecimal so a
                        // huge cost/weight cannot overflow-wrap.
                        line.isWeightLine -> proportionalCost(
                            line.product.costMinor,
                            line.weightGrams.toLong(), 1000L
                        )
                        // Scale price-mode: proportional cost from the
                        // embedded price, never a full kilogram.
                        line.isScalePriceLine ->
                            if (line.product.priceMinor > 0L) {
                                proportionalCost(
                                    line.product.costMinor,
                                    line.unitPriceMinor,
                                    line.product.priceMinor
                                )
                            } else {
                                0L
                            }
                        else -> line.variant?.costMinor
                            ?: line.product.costMinor
                    },
                    quantity = line.quantity,
                    variantId = line.variant?.id,
                    variantName = line.variant?.name ?: "",
                    addonsText = line.addons.joinToString(", ") { addon ->
                        addon.name
                    },
                    weightGrams = if (line.isScalePriceLine) {
                        WEIGHT_GRAMS_SCALE_PRICE
                    } else {
                        line.weightGrams
                    }
                )
            }
            db.saleDao().insertItems(items)
            for ((variantId, qty) in variantQty) {
                db.variantDao().decrementStock(variantId, qty)
            }
            for ((productId, qty) in productQty) {
                db.productDao().decrementStock(productId, qty)
            }
            if (storedPromoCode.isNotEmpty()) {
                db.promoDao().incrementUsed(storedPromoCode)
            }
            // Loyalty balance moves in the same transaction as the
            // sale: -redeemed +earned, never below zero, queued for
            // sync and written to the audit log.
            if (loyaltyCustomer != null &&
                (effectiveLoyaltyPoints > 0L || loyaltyPointsEarned > 0L)
            ) {
                val updatedCustomer = loyaltyCustomer.copy(
                    loyaltyPoints = (loyaltyCustomer.loyaltyPoints -
                        effectiveLoyaltyPoints + loyaltyPointsEarned)
                        .coerceAtLeast(0L)
                )
                db.customerDao().upsert(updatedCustomer)
                enqueueUpsert(
                    "customers", updatedCustomer.id,
                    customerPayload(updatedCustomer)
                )
                if (effectiveLoyaltyPoints > 0L) {
                    db.auditLogDao().insert(
                        AuditLogEntry(
                            userName = soldByName,
                            action = AuditActions.LOYALTY_REDEEM,
                            details = loyaltyCustomer.name + ": -" +
                                effectiveLoyaltyPoints +
                                " (#" + saleId + ")"
                        )
                    )
                }
                if (loyaltyPointsEarned > 0L) {
                    db.auditLogDao().insert(
                        AuditLogEntry(
                            userName = soldByName,
                            action = AuditActions.LOYALTY_EARN,
                            details = loyaltyCustomer.name + ": +" +
                                loyaltyPointsEarned +
                                " (#" + saleId + ")"
                        )
                    )
                }
            }
            enqueueUpsert("sales", saleId, salePayload(storedSale))
            // Items get local ids from Room; re-read them for exact payloads.
            db.saleDao().getItemsForSale(saleId).forEach { item ->
                enqueueUpsert("sale_items", item.id, saleItemPayload(item))
            }
            // Queue every row whose stock/usage changed.
            for (productId in productQty.keys) {
                db.productDao().getById(productId)?.let { updated ->
                    enqueueUpsert("products", updated.id, productPayload(updated))
                }
            }
            for (variantId in variantQty.keys) {
                db.variantDao().getById(variantId)?.let { updated ->
                    enqueueUpsert(
                        "product_variant", updated.id, variantPayload(updated)
                    )
                }
            }
            if (storedPromoCode.isNotEmpty()) {
                db.promoDao().getByCode(storedPromoCode)?.let { updated ->
                    enqueueUpsert(
                        "promo_code", updated.id, promoPayload(updated)
                    )
                }
            }
        }
        return saleId
    }

    suspend fun getSaleWithItems(saleId: Long): Pair<Sale?, List<SaleItem>> {
        return db.saleDao().getById(saleId) to db.saleDao().getItemsForSale(saleId)
    }

    /**
     * Voids a sale: restores stock per item (variant stock for
     * variant lines; weighed and scale price-mode lines restore
     * nothing), gives back the promo use, and queues the changed
     * rows. Refused (Arabic error) when a return already exists for
     * the sale; voiding an already-voided sale is a no-op.
     */
    suspend fun voidSale(saleId: Long) {
        db.withTransaction {
            val sale = db.saleDao().getById(saleId)
                ?: throw IllegalStateException("الفاتورة غير موجودة")
            if (sale.voided) return@withTransaction
            requirePeriodOpen(sale.createdAt)
            if (db.saleReturnDao().getBySale(saleId).isNotEmpty()) {
                throw IllegalStateException(
                    "لا يمكن إلغاء فاتورة لها مرتجعات مسجلة"
                )
            }
            // A credit sale whose debt was (partly) collected later
            // must not be voided: voiding would erase the credit the
            // payments were collected against.
            val voidCustomerId = sale.customerId
            if (voidCustomerId != null && sale.creditMinor > 0L &&
                db.paymentDao().countByCustomerAfter(
                    voidCustomerId, sale.createdAt
                ) > 0
            ) {
                throw IllegalStateException(
                    "لا يمكن إلغاء فاتورة سُدّد جزء من دينها — توجد دفعات لاحقة"
                )
            }
            val touchedProducts = mutableSetOf<Long>()
            val touchedVariants = mutableSetOf<Long>()
            for (item in db.saleDao().getItemsForSale(saleId)) {
                when {
                    item.weightGrams != 0 -> Unit // weighed / scale price
                    item.variantId != null -> {
                        db.variantDao()
                            .incrementStock(item.variantId!!, item.quantity)
                        touchedVariants.add(item.variantId!!)
                    }
                    item.productId > 0 -> {
                        db.productDao()
                            .incrementStock(item.productId, item.quantity)
                        touchedProducts.add(item.productId)
                    }
                }
            }
            db.saleDao().voidSale(saleId)
            // Loyalty reversal: earned points are clawed back and
            // redeemed points given back (void is only allowed with
            // no returns, so this is the full adjustment). The
            // balance never goes below zero.
            val voidCustomer = sale.customerId?.let {
                db.customerDao().getById(it)
            }
            if (voidCustomer != null &&
                (sale.loyaltyPointsEarned > 0L ||
                    sale.loyaltyPointsRedeemed > 0L)
            ) {
                val updatedCustomer = voidCustomer.copy(
                    loyaltyPoints = (voidCustomer.loyaltyPoints -
                        sale.loyaltyPointsEarned +
                        sale.loyaltyPointsRedeemed).coerceAtLeast(0L)
                )
                db.customerDao().upsert(updatedCustomer)
                enqueueUpsert(
                    "customers", updatedCustomer.id,
                    customerPayload(updatedCustomer)
                )
                db.auditLogDao().insert(
                    AuditLogEntry(
                        userName = sale.soldByName,
                        action = AuditActions.LOYALTY_RETURN,
                        details = voidCustomer.name + ": " +
                            (sale.loyaltyPointsRedeemed -
                                sale.loyaltyPointsEarned) +
                            " (#" + saleId + ")"
                    )
                )
            }
            if (sale.promoCode.isNotBlank()) {
                db.promoDao().decrementUsed(sale.promoCode.trim())
                db.promoDao().getByCode(sale.promoCode.trim())?.let { promo ->
                    enqueueUpsert("promo_code", promo.id, promoPayload(promo))
                }
            }
            for (productId in touchedProducts) {
                db.productDao().getById(productId)?.let { updated ->
                    enqueueUpsert("products", updated.id, productPayload(updated))
                }
            }
            for (variantId in touchedVariants) {
                db.variantDao().getById(variantId)?.let { updated ->
                    enqueueUpsert(
                        "product_variant", updated.id, variantPayload(updated)
                    )
                }
            }
            db.saleDao().getById(saleId)?.let { voided ->
                enqueueUpsert("sales", voided.id, salePayload(voided))
            }
        }
    }

    // ---- Expenses ----
    val expenses: Flow<List<Expense>> = db.expenseDao().getAllDesc()

    suspend fun addExpense(expense: Expense): Long {
        // Same financial guard as payments: a non-positive or
        // untitled expense is rejected, never stored — a negative
        // expense would silently inflate profit/drawer figures.
        if (expense.amountMinor <= 0L) {
            throw IllegalStateException(
                "أدخل مبلغاً صحيحاً أكبر من صفر"
            )
        }
        if (expense.title.isBlank()) {
            throw IllegalStateException("اكتب عنوان المصروف")
        }
        if (expense.method != "cash" && expense.method != "transfer") {
            throw IllegalStateException("طريقة دفع غير صالحة")
        }
        val cleaned = expense.copy(title = expense.title.trim())
        var id = cleaned.id
        db.withTransaction {
            id = db.expenseDao().upsert(cleaned)
            enqueueUpsert("expenses", id, expensePayload(cleaned.copy(id = id)))
        }
        return id
    }

    suspend fun deleteExpense(expense: Expense) {
        requirePeriodOpen(expense.createdAt)
        db.withTransaction {
            db.expenseDao().delete(expense)
            enqueueDelete("expenses", expense.id)
        }
    }

    // ---- Reports (all minor units) ----
    suspend fun totalSalesBetween(from: Long, to: Long): Long =
        db.saleDao().totalSalesBetween(from, to)

    suspend fun totalProfitBetween(from: Long, to: Long): Long =
        db.saleDao().totalProfitBetween(from, to) -
            db.saleReturnDao().returnedProfitBetween(from, to)

    suspend fun totalReturnsBetween(from: Long, to: Long): Long =
        db.saleReturnDao().totalBetween(from, to)

    suspend fun employeeStatsBetween(from: Long, to: Long): List<EmployeeStats> {
        val rows = db.saleDao().salesByEmployeeBetween(from, to)
        val known = rows.map { it.soldByName }.toSet()
        // Employees whose only activity in the period is returns
        // still belong in the table with their deducted profit.
        val returnOnly = db.saleReturnDao()
            .returnEmployeeNamesBetween(from, to)
            .filter { it !in known }
            .map { name -> EmployeeStats(name, 0, 0L, 0L) }
        return (rows + returnOnly).map { row ->
            row.copy(
                profitMinor = db.saleDao()
                    .profitByEmployeeBetween(from, to, row.soldByName) -
                    db.saleReturnDao().returnedProfitByEmployeeBetween(
                        from, to, row.soldByName
                    )
            )
        }
    }

    suspend fun totalExpensesBetween(from: Long, to: Long): Long =
        db.expenseDao().totalBetween(from, to)

    suspend fun topSellersBetween(from: Long, to: Long): List<TopSeller> =
        db.saleDao().topSellersBetween(from, to)

    suspend fun salesBetween(from: Long, to: Long): List<Sale> =
        db.saleDao().getBetween(from, to)

    // ---- Currencies ----
    val currencies: Flow<List<CurrencyRate>> = db.currencyDao().getAll()

    /** Seeds the currency table if it is somehow empty (defensive). */
    suspend fun ensureCurrenciesSeeded() {
        if (db.currencyDao().count() == 0) {
            db.currencyDao().insertIgnore(CurrencySeed.ROWS)
        }
    }

    suspend fun saveCurrency(currency: CurrencyRate) {
        db.withTransaction {
            db.currencyDao().upsert(currency)
            enqueueUpsert("currencies", 0L, currencyPayload(currency))
        }
    }

    /**
     * Changes the base currency: rates are recomputed relative to the new
     * base and the choice is saved in settings. Historical amounts keep
     * their stored minor units (they are not converted) — the manager is
     * warned about this in Settings and the README.
     */
    suspend fun setBaseCurrency(newBaseCode: String) {
        val current = db.currencyDao().getAllOnce()
        if (current.none { it.code == newBaseCode }) return
        val rebased = MoneyMath.rebaseRates(current.map { it.toInfo() }, newBaseCode)
        db.withTransaction {
            rebased.forEach { info ->
                val sortOrder = current.first { it.code == info.code }.sortOrder
                val row = CurrencyRate.fromInfo(info, sortOrder)
                db.currencyDao().upsert(row)
                enqueueUpsert("currencies", 0L, currencyPayload(row))
            }
            db.settingDao().upsert(Setting(SettingKeys.BASE_CURRENCY, newBaseCode))
            enqueueSetting(SettingKeys.BASE_CURRENCY, newBaseCode)
        }
    }

    // ---- Users (local mapping; cloud membership lives in
    // memberships/{uid}, see auth/ShopMembership.kt) ----
    val users: Flow<List<User>> = db.userDao().getAll()

    suspend fun userByUid(uid: String): User? = db.userDao().getByUid(uid)

    suspend fun managerCount(): Int = db.userDao().countByRole(Roles.MANAGER)

    /**
     * Creates a user mapping; names must be unique after trimming /
     * case-folding / collapsing spaces, so audit trails and shift
     * ownership by name stay unambiguous.
     */
    suspend fun createUser(user: User) {
        fun normalized(name: String): String =
            name.trim().lowercase().replace(Regex("\\s+"), " ")
        db.withTransaction {
            val clash = db.userDao().getAllOnce().any {
                it.uid != user.uid &&
                    normalized(it.name) == normalized(user.name)
            }
            if (clash) {
                throw IllegalStateException(
                    "يوجد مستخدم بنفس الاسم %s — اختر اسماً مختلفاً" +
                        "\u0001" + user.name.trim()
                )
            }
            db.userDao().insert(user.copy(name = user.name.trim()))
        }
    }

    suspend fun updateUser(user: User) = db.userDao().update(user)

    suspend fun deleteUser(user: User) = db.userDao().delete(user)

    /**
     * Creates or updates the local mapping from a cloud membership
     * (employee signing in on a new phone, or the manager refreshing
     * the employee list from Firestore). Name uniqueness is kept by
     * suffixing the email when another local user already has the
     * membership name, so audit/shift ownership by name stays
     * unambiguous instead of failing the sign-in.
     */
    suspend fun upsertUserFromMembership(user: User) {
        fun normalized(name: String): String =
            name.trim().lowercase().replace(Regex("\\s+"), " ")
        db.withTransaction {
            val existing = db.userDao().getByUid(user.uid)
            val clash = db.userDao().getAllOnce().any {
                it.uid != user.uid &&
                    normalized(it.name) == normalized(user.name)
            }
            val safeName = if (clash) {
                user.name.trim() + " (" + user.email.trim() + ")"
            } else {
                user.name.trim()
            }
            val toSave = user.copy(
                name = safeName,
                createdAt = existing?.createdAt ?: user.createdAt
            )
            if (existing == null) {
                db.userDao().insert(toSave)
            } else {
                db.userDao().update(toSave)
            }
        }
    }

    // ---- Settings ----
    fun settingsFlow(): Flow<Map<String, String>> =
        db.settingDao().getAll().map { list -> list.associate { it.key to it.value } }

    suspend fun getSetting(key: String, default: String): String =
        db.settingDao().get(key) ?: default

    suspend fun saveSetting(key: String, value: String) {
        db.withTransaction {
            db.settingDao().upsert(Setting(key, value))
            enqueueSetting(key, value)
        }
    }

    /** Current loyalty configuration from the settings table. */
    suspend fun loyaltySettings(): LoyaltySettings =
        LoyaltySettings.fromSettings(
            db.settingDao().getAllOnce().associate { it.key to it.value }
        )

    /**
     * Shop-wide settings that sync to every device of the shop
     * (v1.10.15): shop identity, business-type preset, loyalty and
     * scale-barcode configuration, base currency. Device-local
     * settings (language, theme, printer, logo path, last-sync,
     * cleanup flags) are NEVER synced, so an employee phone keeps
     * its own language/printer while sharing the shop's rules.
     * Synced as shops/{ownerUid}/settings/{key} = {key, value}.
     */
    private suspend fun enqueueSetting(key: String, value: String) {
        if (key !in SettingKeys.SYNCED_KEYS) return
        enqueueUpsert(
            "setting", 0L,
            JsonUtil.obj(listOf("key" to key, "value" to value))
        )
    }

    /**
     * Applies a business-type preset: stores the type, its suggested
     * categories (comma-joined) and option flags in settings.
     * Existing shop data is never touched.
     */
    suspend fun applyBusinessPreset(preset: BusinessPreset) {
        val values = listOf(
            SettingKeys.BUSINESS_TYPE to preset.id,
            SettingKeys.SUGGESTED_CATEGORIES to
                preset.suggestedCategories.joinToString(","),
            SettingKeys.EXPIRY_TRACKING to
                if (preset.expiryTracking) "1" else "0",
            SettingKeys.VARIANTS_EMPHASIS to
                if (preset.variantsEmphasis) "1" else "0",
            SettingKeys.WEIGHT_DEFAULT to
                if (preset.weightDefault) "1" else "0"
        )
        db.withTransaction {
            values.forEach { (key, value) ->
                db.settingDao().upsert(Setting(key, value))
                enqueueSetting(key, value)
            }
        }
    }

    // ---- Demo data / wipe ----
    suspend fun loadDemoData() {
        // Demo rows are intentionally NOT queued for sync. Loading
        // twice would duplicate customers/expenses/sales, so an
        // already-present demo dataset is left untouched.
        db.withTransaction {
            val demoPresent = db.productDao().getAllOnce().any { product ->
                DemoData.products.any {
                    it.name == product.name && it.barcode == product.barcode
                }
            } || db.customerDao().getAllOnce().any { customer ->
                DemoData.customers.any {
                    it.name == customer.name && it.phone == customer.phone
                }
            }
            if (demoPresent) return@withTransaction
            val customerIds = DemoData.customers.map {
                db.customerDao().upsert(it)
            }
            DemoData.expenses.forEach { db.expenseDao().insert(it) }
            // Also inserts all demo products; the credit demo sale
            // links to the demo customer actually created above.
            DemoData.demoSales(db, customerIds.firstOrNull())
        }
    }

    /**
     * Removes ONLY the known demo dataset: demo products matched by
     * exact name + barcode, demo customers by exact name + phone, demo
     * expenses by exact title + category + amount, and sales whose
     * every item is a demo product (with their items and any returns
     * against them). Real shop data is untouched — a real product that
     * merely shares a demo name but has a different barcode is kept.
     * Pending sync entries are cleaned per exact (entityType, id) and
     * a DELETE is queued for every removed row, so a demo row that
     * ever reached the cloud (e.g. through a stock update) is removed
     * there too. Returns how many demo rows were removed in total.
     */
    suspend fun removeDemoData(): Int {
        var removed = 0
        db.withTransaction {
            val sql = db.openHelper.writableDatabase
            fun execCount(statement: String, args: Array<Any?>): Int {
                sql.execSQL(statement, args)
                sql.query("SELECT changes()").use { cursor ->
                    return if (cursor.moveToFirst()) cursor.getInt(0) else 0
                }
            }
            fun queryIds(statement: String, args: Array<Any?>): List<Long> {
                val ids = mutableListOf<Long>()
                sql.query(statement, args).use { cursor ->
                    while (cursor.moveToNext()) ids.add(cursor.getLong(0))
                }
                return ids
            }
            // (entityType, id) of every removed row, for sync cleanup.
            val removedRows = mutableListOf<Pair<String, Long>>()
            fun placeholders(ids: List<Long>): String =
                ids.joinToString(",") { "?" }
            fun argsOf(ids: List<Long>): Array<Any?> =
                ids.map { it as Any? }.toTypedArray()

            // Demo product ids (exact name + barcode pairs from DemoData).
            val demoProductIds = mutableListOf<Long>()
            for (product in DemoData.products) {
                demoProductIds.addAll(
                    queryIds(
                        "SELECT id FROM products WHERE name = ? AND barcode = ?",
                        arrayOf(product.name, product.barcode)
                    )
                )
            }
            if (demoProductIds.isNotEmpty()) {
                val ph = placeholders(demoProductIds)
                val idArgs = argsOf(demoProductIds)
                // Sales made only of demo items are demo sales.
                val demoSaleIds = queryIds(
                    "SELECT saleId FROM sale_items GROUP BY saleId " +
                        "HAVING SUM(CASE WHEN productId IN ($ph) " +
                        "THEN 0 ELSE 1 END) = 0",
                    idArgs
                )
                if (demoSaleIds.isNotEmpty()) {
                    val salePh = placeholders(demoSaleIds)
                    val saleArgs = argsOf(demoSaleIds)
                    // Returns against demo sales go with them.
                    val demoReturnIds = queryIds(
                        "SELECT id FROM sale_returns " +
                            "WHERE saleId IN ($salePh)",
                        saleArgs
                    )
                    if (demoReturnIds.isNotEmpty()) {
                        val retPh = placeholders(demoReturnIds)
                        val retArgs = argsOf(demoReturnIds)
                        val returnItemIds = queryIds(
                            "SELECT id FROM sale_return_items " +
                                "WHERE returnId IN ($retPh)",
                            retArgs
                        )
                        removed += execCount(
                            "DELETE FROM sale_return_items " +
                                "WHERE returnId IN ($retPh)",
                            retArgs
                        )
                        returnItemIds.forEach {
                            removedRows.add("sale_return_items" to it)
                        }
                        removed += execCount(
                            "DELETE FROM sale_returns WHERE id IN ($retPh)",
                            retArgs
                        )
                        demoReturnIds.forEach {
                            removedRows.add("sale_returns" to it)
                        }
                    }
                    val saleItemIds = queryIds(
                        "SELECT id FROM sale_items WHERE saleId IN ($salePh)",
                        saleArgs
                    )
                    removed += execCount(
                        "DELETE FROM sale_items WHERE saleId IN ($salePh)",
                        saleArgs
                    )
                    saleItemIds.forEach { removedRows.add("sale_items" to it) }
                    removed += execCount(
                        "DELETE FROM sales WHERE id IN ($salePh)",
                        saleArgs
                    )
                    demoSaleIds.forEach { removedRows.add("sales" to it) }
                }
                // Any remaining demo items inside mixed sales.
                val mixedItemIds = queryIds(
                    "SELECT id FROM sale_items WHERE productId IN ($ph)",
                    idArgs
                )
                removed += execCount(
                    "DELETE FROM sale_items WHERE productId IN ($ph)",
                    idArgs
                )
                mixedItemIds.forEach { removedRows.add("sale_items" to it) }
                // Variants/add-ons/held lines of demo products.
                val variantIds = queryIds(
                    "SELECT id FROM product_variants WHERE productId IN ($ph)",
                    idArgs
                )
                removed += execCount(
                    "DELETE FROM product_variants WHERE productId IN ($ph)",
                    idArgs
                )
                variantIds.forEach {
                    removedRows.add("product_variant" to it)
                }
                val addonIds = queryIds(
                    "SELECT id FROM product_addons WHERE productId IN ($ph)",
                    idArgs
                )
                removed += execCount(
                    "DELETE FROM product_addons WHERE productId IN ($ph)",
                    idArgs
                )
                addonIds.forEach { removedRows.add("product_addon" to it) }
                execCount(
                    "DELETE FROM held_cart_items WHERE productId IN ($ph)",
                    idArgs
                )
                removed += execCount(
                    "DELETE FROM products WHERE id IN ($ph)",
                    idArgs
                )
                demoProductIds.forEach { removedRows.add("products" to it) }
            }
            // Demo customers not referenced by remaining sales/payments
            // (checked after demo sales are gone).
            for (customer in DemoData.customers) {
                val ids = queryIds(
                    "SELECT id FROM customers WHERE name = ? AND phone = ? " +
                        "AND id NOT IN (SELECT customerId FROM sales " +
                        "WHERE customerId IS NOT NULL) " +
                        "AND id NOT IN (SELECT customerId FROM payments)",
                    arrayOf(customer.name, customer.phone)
                )
                for (id in ids) {
                    removed += execCount(
                        "DELETE FROM customers WHERE id = ?",
                        arrayOf(id)
                    )
                    removedRows.add("customers" to id)
                }
            }
            for (expense in DemoData.expenses) {
                val ids = queryIds(
                    "SELECT id FROM expenses WHERE title = ? " +
                        "AND category = ? AND amountMinor = ?",
                    arrayOf(expense.title, expense.category, expense.amountMinor)
                )
                for (id in ids) {
                    removed += execCount(
                        "DELETE FROM expenses WHERE id = ?",
                        arrayOf(id)
                    )
                    removedRows.add("expenses" to id)
                }
            }
            // Per-row queue cleanup (exact entityType + id, never a
            // cross-table id union), then queue a DELETE for each
            // removed row so the cloud copy is removed as well.
            for ((entityType, entityId) in removedRows) {
                db.syncQueueDao().deletePendingFor(entityType, entityId)
            }
            for ((entityType, entityId) in removedRows) {
                enqueueDelete(entityType, entityId)
            }
        }
        return removed
    }

    /**
     * Wipes all shop data (settings, currencies and user account
     * mappings are kept). A DELETE is queued for every cloud-synced
     * row BEFORE wiping and the pending queue is kept, so the next
     * sync deletes the cloud copies instead of resurrecting them.
     */
    suspend fun clearAllData() {
        db.withTransaction {
            // Queue cloud deletes first, while the rows still exist.
            db.productDao().getAllOnce().forEach {
                enqueueDelete("products", it.id)
            }
            db.customerDao().getAllOnce().forEach {
                enqueueDelete("customers", it.id)
            }
            db.saleDao().getAllOnce().forEach {
                enqueueDelete("sales", it.id)
            }
            db.saleDao().getAllItemsOnce().forEach {
                enqueueDelete("sale_items", it.id)
            }
            db.expenseDao().getAllOnce().forEach {
                enqueueDelete("expenses", it.id)
            }
            db.paymentDao().getAllOnce().forEach {
                enqueueDelete("payments", it.id)
            }
            db.saleReturnDao().getAllOnce().forEach {
                enqueueDelete("sale_returns", it.id)
            }
            db.saleReturnDao().getAllItemsOnce().forEach {
                enqueueDelete("sale_return_items", it.id)
            }
            db.variantDao().getAllOnce().forEach {
                enqueueDelete("product_variant", it.id)
            }
            db.addonDao().getAllOnce().forEach {
                enqueueDelete("product_addon", it.id)
            }
            db.promoDao().getAllOnce().forEach {
                enqueueDelete("promo_code", it.id)
            }
            db.supplierDao().getAllOnce().forEach {
                enqueueDelete("supplier", it.id)
            }
            db.purchaseDao().getAllOnce().forEach {
                enqueueDelete("purchase", it.id)
            }
            db.purchaseDao().getAllItemsOnce().forEach {
                enqueueDelete("purchase_item", it.id)
            }
            db.purchaseDao().getAllPaymentsOnce().forEach {
                enqueueDelete("supplier_payment", it.id)
            }
            db.stocktakeDao().getAllOnce().forEach {
                enqueueDelete("stocktake", it.id)
            }
            db.stocktakeDao().getAllItemsOnce().forEach {
                enqueueDelete("stocktake_item", it.id)
            }
            val sql = db.openHelper.writableDatabase
            listOf(
                "sale_return_items", "sale_returns", "cash_movements",
                "shifts", "held_cart_items", "held_carts",
                "sale_items", "sales", "payments", "expenses",
                "customers", "products", "purchase_items", "purchases",
                "supplier_payments", "suppliers", "promo_codes",
                "product_addons", "product_variants",
                "stocktake_items", "stocktakes"
                // sync_queue is NOT cleared: the DELETE entries above
                // (and any older pending entries) must still sync.
            ).forEach { sql.execSQL("DELETE FROM $it") }
            // Manual accounting entries/modules belong to the wiped
            // shop data — clear them too, or the journal would keep
            // entries for sales/purchases that no longer exist.
            // Other settings, currencies and user mappings are kept.
            db.settingDao().delete(SettingKeys.ACCOUNTING_JOURNAL)
            db.settingDao().delete(SettingKeys.ACCOUNTING_MODULES)
            // Queue empty accounting docs so the next sync does not
            // pull the wiped journal/zakat back from the cloud.
            enqueueSetting(SettingKeys.ACCOUNTING_JOURNAL, "")
            enqueueSetting(SettingKeys.ACCOUNTING_MODULES, "")
        }
    }


    // ---- Returns / exchange (v1.6.0) ----
    val returns: Flow<List<SaleReturn>> = db.saleReturnDao().getAllDesc()
    val saleItems: Flow<List<SaleItem>> = db.saleDao().getAllItems()
    val returnItems: Flow<List<SaleReturnItem>> =
        db.saleReturnDao().getAllItems()

    suspend fun returnsForSale(saleId: Long): List<SaleReturn> =
        db.saleReturnDao().getBySale(saleId)

    suspend fun returnItems(returnId: Long): List<SaleReturnItem> =
        db.saleReturnDao().getItems(returnId)

    /** Quantity of one sale item that can still be returned. */
    suspend fun returnableQty(item: SaleItem): Int =
        (item.quantity - db.saleReturnDao().returnedQtyForItem(item.id))
            .coerceAtLeast(0)

    /**
     * Records a return against [sale]. Everything is validated and
     * written inside one transaction: the sale and its items are
     * re-read, returnable quantities are checked against what was
     * sold minus what was already returned (duplicate lines for the
     * same item are aggregated), and restocking goes to the variant
     * for variant lines while weighed / scale price-mode lines
     * restock nothing. [lines] = (saleItem, qty, restock).
     *
     * The refund is proportional to what was actually paid: list
     * price scaled by total/subtotal, so discount and promo are
     * reflected; cumulatively it can never exceed the sale total
     * minus previous returns. Returns the new return id, or -1 when
     * nothing valid was selected (or the sale is voided/missing).
     * Refund "debt" only reduces the customer's balance (no cash
     * moves); "cash" is money handed back from the drawer.
     */
    suspend fun createReturn(
        sale: Sale,
        lines: List<Triple<SaleItem, Int, Boolean>>,
        refundMethod: String,
        reason: String,
        createdByName: String,
        shiftId: Long?
    ): Long {
        if (refundMethod != "cash" && refundMethod != "transfer" &&
            refundMethod != "debt"
        ) {
            throw IllegalStateException("طريقة رد غير صالحة")
        }
        var returnId = -1L
        db.withTransaction {
            val freshSale = db.saleDao().getById(sale.id)
                ?: return@withTransaction
            if (freshSale.voided) return@withTransaction
            // Validate inside the transaction, aggregating duplicates.
            val valid = mutableListOf<Triple<SaleItem, Int, Boolean>>()
            val takenByItem = mutableMapOf<Long, Int>()
            for ((lineItem, qty, restock) in lines) {
                if (qty <= 0) continue
                val item = db.saleDao().getItemById(lineItem.id)
                    ?: continue
                if (item.saleId != freshSale.id) continue
                val alreadyReturned =
                    db.saleReturnDao().returnedQtyForItem(item.id)
                val alreadyTaken = takenByItem[item.id] ?: 0
                val allowed = (item.quantity - alreadyReturned -
                    alreadyTaken).coerceAtLeast(0)
                val take = qty.coerceAtMost(allowed)
                if (take > 0) {
                    valid.add(Triple(item, take, restock))
                    takenByItem[item.id] = alreadyTaken + take
                }
            }
            if (valid.isEmpty()) return@withTransaction
            val gross = valid.sumOf { (item, qty, _) ->
                SaleCalculator.lineTotal(item.priceMinor, qty)
            }
            val proportional = SaleCalculator.proportionalAmount(
                gross, freshSale.totalMinor, freshSale.subtotalMinor
            )
            val previousReturns = db.saleReturnDao()
                .getBySale(freshSale.id).sumOf { it.totalMinor }
            val total = proportional.coerceAtMost(
                (freshSale.totalMinor - previousReturns).coerceAtLeast(0L)
            )
            // Split a debt refund at the customer's ACTUAL current
            // debt (recomputed inside this transaction): the debt
            // part can never exceed what is still owed, and any
            // remainder is handed back in cash. A split is stored
            // as two rows (debt + cash) whose totals sum to [total],
            // so debt math, drawer cash and reports stay exact with
            // no schema change. Items attach to the first row.
            // Signed balance: a customer already in credit has no
            // debt for a "debt" refund to reduce.
            val debtPortion = if (
                refundMethod == "debt" && freshSale.customerId != null
            ) {
                total.coerceAtMost(
                    customerDebt(freshSale.customerId).coerceAtLeast(0L)
                )
            } else {
                0L
            }
            val remainderPortion = total - debtPortion
            // The chosen method is stored as-is ("transfer" stays
            // transfer, never silently cash); only the remainder
            // of a debt refund beyond the actual debt is handed
            // back in cash, as the UI states.
            val portions = when {
                total <= 0L -> listOf(refundMethod to total)
                debtPortion > 0L && remainderPortion > 0L ->
                    listOf(
                        "debt" to debtPortion,
                        "cash" to remainderPortion
                    )
                debtPortion > 0L -> listOf("debt" to debtPortion)
                else -> listOf(refundMethod to remainderPortion)
            }
            // Loyalty adjustment for this return: earned points are
            // clawed back and redeemed points given back, both
            // proportional to the cumulative returned share of the
            // sale total (see LoyaltyMath.proportionalAdjustment),
            // so partial returns never over-adjust. The amounts ride
            // on the first return row only when the refund splits.
            val previousReturnRows =
                db.saleReturnDao().getBySale(freshSale.id)
            // Zero-total sale (100% discount, or points covered it
            // all): the money share is 0/0, so redeemed points
            // would never come back. Fall back to the returned
            // gross-value share of the subtotal, then to the
            // returned-quantity share when even that is zero, so a
            // full return restores exactly the redeemed points
            // once and partial returns restore their share.
            val loyaltyShare: Pair<Long, Long> =
                if (freshSale.totalMinor > 0L) {
                    (previousReturns + total) to freshSale.totalMinor
                } else if (freshSale.subtotalMinor > 0L) {
                    val previousGross = previousReturnRows.sumOf { row ->
                        db.saleReturnDao().getItems(row.id).sumOf { item ->
                            SaleCalculator.lineTotal(
                                item.priceMinor, item.quantity
                            )
                        }
                    }
                    (previousGross + gross) to freshSale.subtotalMinor
                } else {
                    val soldQty = db.saleDao()
                        .getItemsForSale(freshSale.id)
                        .sumOf { it.quantity.toLong() }
                    val previousQty = previousReturnRows.sumOf { row ->
                        db.saleReturnDao().getItems(row.id)
                            .sumOf { it.quantity.toLong() }
                    }
                    val currentQty = valid.sumOf { it.second.toLong() }
                    (previousQty + currentQty) to soldQty
                }
            val loyaltyDeducted = LoyaltyMath
                .proportionalAdjustmentByShare(
                    originalPoints = freshSale.loyaltyPointsEarned,
                    cumulativeNumerator = loyaltyShare.first,
                    denominator = loyaltyShare.second,
                    alreadyAdjusted = previousReturnRows
                        .sumOf { it.loyaltyPointsDeducted }
                )
            val loyaltyRestored = LoyaltyMath
                .proportionalAdjustmentByShare(
                    originalPoints = freshSale.loyaltyPointsRedeemed,
                    cumulativeNumerator = loyaltyShare.first,
                    denominator = loyaltyShare.second,
                    alreadyAdjusted = previousReturnRows
                        .sumOf { it.loyaltyPointsRestored }
                )
            val portionIds = mutableListOf<Long>()
            portions.forEachIndexed { index, (method, amount) ->
                portionIds += db.saleReturnDao().insert(
                    SaleReturn(
                        saleId = freshSale.id,
                        customerId = freshSale.customerId,
                        totalMinor = amount,
                        refundMethod = method,
                        reason = reason.trim(),
                        createdByName = createdByName,
                        shiftId = shiftId,
                        loyaltyPointsDeducted =
                            if (index == 0) loyaltyDeducted else 0L,
                        loyaltyPointsRestored =
                            if (index == 0) loyaltyRestored else 0L
                    )
                )
            }
            returnId = portionIds.first()
            val items = valid.map { (item, qty, restock) ->
                SaleReturnItem(
                    returnId = returnId,
                    saleItemId = item.id,
                    productId = item.productId,
                    productName = item.productName,
                    priceMinor = item.priceMinor,
                    costMinor = item.costMinor,
                    quantity = qty,
                    restocked = restock
                )
            }
            db.saleReturnDao().insertItems(items)
            val touchedProducts = mutableSetOf<Long>()
            val touchedVariants = mutableSetOf<Long>()
            valid.forEach { (item, qty, restock) ->
                if (!restock) return@forEach
                when {
                    // Weighed / scale price-mode: no unit stock.
                    item.weightGrams != 0 -> Unit
                    item.variantId != null -> {
                        db.variantDao().incrementStock(item.variantId!!, qty)
                        touchedVariants.add(item.variantId!!)
                    }
                    item.productId > 0 -> {
                        db.productDao().incrementStock(item.productId, qty)
                        touchedProducts.add(item.productId)
                    }
                }
            }
            for (productId in touchedProducts) {
                db.productDao().getById(productId)?.let { updated ->
                    enqueueUpsert("products", updated.id, productPayload(updated))
                }
            }
            for (variantId in touchedVariants) {
                db.variantDao().getById(variantId)?.let { updated ->
                    enqueueUpsert(
                        "product_variant", updated.id, variantPayload(updated)
                    )
                }
            }
            db.saleReturnDao().getBySale(freshSale.id)
                .filter { it.id in portionIds }
                .forEach { stored ->
                    enqueueUpsert(
                        "sale_returns", stored.id, returnPayload(stored)
                    )
                }
            db.saleReturnDao().getItems(returnId).forEach { item ->
                enqueueUpsert("sale_return_items", item.id, returnItemPayload(item))
            }
            // Apply the loyalty adjustment to the customer balance
            // in the same transaction (never below zero), queue it
            // for sync and audit it.
            val returnCustomer = freshSale.customerId?.let {
                db.customerDao().getById(it)
            }
            if (returnCustomer != null &&
                (loyaltyDeducted > 0L || loyaltyRestored > 0L)
            ) {
                val updatedCustomer = returnCustomer.copy(
                    loyaltyPoints = (returnCustomer.loyaltyPoints -
                        loyaltyDeducted + loyaltyRestored)
                        .coerceAtLeast(0L)
                )
                db.customerDao().upsert(updatedCustomer)
                enqueueUpsert(
                    "customers", updatedCustomer.id,
                    customerPayload(updatedCustomer)
                )
                db.auditLogDao().insert(
                    AuditLogEntry(
                        userName = createdByName,
                        action = AuditActions.LOYALTY_RETURN,
                        details = returnCustomer.name + ": " +
                            (loyaltyRestored - loyaltyDeducted) +
                            " (#" + freshSale.id + ")"
                    )
                )
            }
        }
        return returnId
    }

    // ---- Shifts & drawer (v1.6.0) ----
    fun openShift(uid: String): Flow<Shift?> = db.shiftDao().openShiftForUser(uid)
    val recentShifts: Flow<List<Shift>> = db.shiftDao().recentShifts()
    fun cashMovements(shiftId: Long): Flow<List<CashMovement>> =
        db.cashMovementDao().getByShift(shiftId)

    /** Result of opening a shift: [created] false = already open. */
    data class OpenShiftResult(
        val shiftId: Long,
        val created: Boolean,
        val openingCashMinor: Long
    )

    suspend fun openShift(
        user: User,
        openingCashMinor: Long
    ): OpenShiftResult {
        // Check + insert in one transaction: a double tap / race can
        // never open two shifts for the same user. An already-open
        // shift is returned as-is (created = false) so the caller
        // never announces a fresh opening with the new amount —
        // the stored opening cash is the one that counts.
        lateinit var result: OpenShiftResult
        db.withTransaction {
            val existing = db.shiftDao().openShiftForUserOnce(user.uid)
            result = if (existing != null) {
                OpenShiftResult(
                    existing.id, false, existing.openingCashMinor
                )
            } else {
                val opening = openingCashMinor.coerceAtLeast(0L)
                OpenShiftResult(
                    db.shiftDao().insert(
                        Shift(
                            userUid = user.uid,
                            userName = user.name,
                            openingCashMinor = opening
                        )
                    ),
                    true,
                    opening
                )
            }
        }
        return result
    }

    suspend fun addCashMovement(movement: CashMovement): Long {
        // Repository is the last line: a cash movement must carry
        // a positive amount, a known direction, a stated reason,
        // and belong to a shift that is still open.
        if (movement.amountMinor <= 0L) {
            throw IllegalStateException(
                "أدخل مبلغاً صحيحاً أكبر من صفر"
            )
        }
        if (movement.type != "in" && movement.type != "out") {
            throw IllegalStateException("نوع حركة الكاش غير صالح")
        }
        if (movement.reason.isBlank()) {
            throw IllegalStateException(
                "اكتب سبب حركة الكاش"
            )
        }
        val shift = db.shiftDao().getById(movement.shiftId)
        if (shift == null || shift.closedAt != null) {
            throw IllegalStateException(
                "الوردية غير مفتوحة — افتح وردية أولاً"
            )
        }
        return db.cashMovementDao().insert(
            movement.copy(reason = movement.reason.trim())
        )
    }

    /** Drawer math for one shift, all minor units. */
    data class ShiftSummary(
        val shift: Shift,
        val cashSalesMinor: Long,
        val transferSalesMinor: Long,
        val creditSalesMinor: Long,
        val salesCount: Int,
        val cashReturnsMinor: Long,
        val debtCollectedCashMinor: Long,
        val debtCollectedTransferMinor: Long,
        val expensesMinor: Long,
        val cashInMinor: Long,
        val cashOutMinor: Long,
        /** Cash paid to suppliers during the shift (cash out). */
        val supplierCashPaymentsMinor: Long = 0L,
        val expectedCashMinor: Long
    )

    /**
     * Drawer math scoped to this shift: sales stamped with the shift
     * (or, for legacy rows without a shift, sold by the shift user in
     * the window); cash returns of this shift/user; debt payments,
     * expenses and supplier cash payments recorded by the shift user
     * inside the window; cash movements of this shift recorded by
     * its user. Other users' activity never enters the drawer math.
     */
    suspend fun shiftSummary(shift: Shift): ShiftSummary {
        val from = shift.openedAt
        val to = shift.closedAt ?: System.currentTimeMillis()
        val sales = db.saleDao().getBetween(from, to).filter {
            it.shiftId == shift.id ||
                (it.shiftId == null && it.soldByName == shift.userName)
        }
        val cashReturns = db.saleReturnDao()
            .cashTotalForShift(shift.id, shift.userName, from, to)
        val debtCash = db.paymentDao()
            .totalBetweenByMethodAndUser(from, to, "cash", shift.userName)
        val debtTransfer = db.paymentDao()
            .totalBetweenByMethodAndUser(from, to, "transfer", shift.userName)
        // Only cash expenses leave the drawer; transfer expenses
        // are reported in expensesMinor but excluded from expected.
        val expenses = db.expenseDao()
            .totalBetweenByUser(from, to, shift.userName)
        val cashExpenses = db.expenseDao()
            .cashTotalBetweenByUser(from, to, shift.userName)
        val supplierCash = db.purchaseDao()
            .totalSupplierPaymentsBetweenByMethodAndUser(
                from, to, "cash", shift.userName
            ) + db.purchaseDao()
            .cashPaidOnPurchasesBetweenByUser(from, to, shift.userName)
        val cashIn = db.cashMovementDao()
            .totalByShiftTypeAndUser(shift.id, "in", shift.userName)
        val cashOut = db.cashMovementDao()
            .totalByShiftTypeAndUser(shift.id, "out", shift.userName)
        val cashSales = sales.sumOf { it.cashPaidMinor }
        val expected = shift.openingCashMinor + cashSales + debtCash +
            cashIn - cashReturns - cashExpenses - cashOut - supplierCash
        return ShiftSummary(
            shift = shift,
            cashSalesMinor = cashSales,
            transferSalesMinor = sales.sumOf { it.transferPaidMinor },
            creditSalesMinor = sales.sumOf { it.creditMinor },
            salesCount = sales.size,
            cashReturnsMinor = cashReturns,
            debtCollectedCashMinor = debtCash,
            debtCollectedTransferMinor = debtTransfer,
            expensesMinor = expenses,
            cashInMinor = cashIn,
            cashOutMinor = cashOut,
            supplierCashPaymentsMinor = supplierCash,
            expectedCashMinor = expected
        )
    }

    /**
     * Closes the shift with the counted cash; returns the Z summary.
     * Re-reads the shift inside one transaction and refuses to close
     * a shift that is not open (already closed / missing), so a
     * double close can never overwrite the first Z figures.
     */
    suspend fun closeShift(
        shift: Shift,
        countedCashMinor: Long,
        note: String
    ): ShiftSummary {
        lateinit var result: ShiftSummary
        db.withTransaction {
            val fresh = db.shiftDao().getById(shift.id)
            if (fresh == null || fresh.closedAt != null) {
                throw IllegalStateException("الوردية مغلقة مسبقاً")
            }
            val closed = fresh.copy(
                closedAt = System.currentTimeMillis(),
                countedCashMinor = countedCashMinor.coerceAtLeast(0L),
                note = note.trim()
            )
            val summary = shiftSummary(closed)
            val finalShift = closed.copy(
                expectedCashMinor = summary.expectedCashMinor,
                differenceMinor =
                    closed.countedCashMinor!! - summary.expectedCashMinor
            )
            db.shiftDao().update(finalShift)
            result = summary.copy(shift = finalShift)
        }
        return result
    }

    // ---- Held carts (v1.6.0) ----
    val heldCarts: Flow<List<HeldCart>> = db.heldCartDao().getAllDesc()

    suspend fun holdCart(
        label: String,
        lines: List<CartLine>,
        customerId: Long?,
        discountMinor: Long,
        createdByName: String
    ): Long {
        if (lines.isEmpty()) return -1L
        var id = -1L
        db.withTransaction {
            id = db.heldCartDao().insert(
                HeldCart(
                    label = label.trim(),
                    customerId = customerId,
                    discountMinor = discountMinor.coerceAtLeast(0L),
                    createdByName = createdByName
                )
            )
            db.heldCartDao().insertItems(
                lines.map {
                    HeldCartItem(
                        heldCartId = id,
                        productId = it.product.id,
                        quantity = it.quantity
                    )
                }
            )
        }
        return id
    }

    /**
     * Loads a held cart back into cart lines (fresh product
     * rows/prices). Quantity is capped at current stock; a product
     * that is out of stock comes back with quantity 0 (never a
     * phantom 1 the shop does not have).
     */
    suspend fun heldCartLines(heldCartId: Long): List<CartLine> =
        db.heldCartDao().getItems(heldCartId).mapNotNull { item ->
            db.productDao().getById(item.productId)?.let { product ->
                CartLine(
                    product,
                    item.quantity.coerceIn(0, product.stock.coerceAtLeast(0))
                )
            }
        }

    suspend fun deleteHeldCart(id: Long) {
        db.withTransaction {
            db.heldCartDao().deleteItems(id)
            db.heldCartDao().delete(id)
        }
    }

    // ---- Audit log (v1.6.0) ----
    val auditLog: Flow<List<AuditLogEntry>> = db.auditLogDao().recent()

    suspend fun audit(userName: String, action: String, details: String) {
        db.auditLogDao().insert(
            AuditLogEntry(userName = userName, action = action, details = details)
        )
    }

    suspend fun productByBarcode(barcode: String): Product? =
        db.productDao().getByBarcode(barcode.trim())

    suspend fun productById(id: Long): Product? =
        db.productDao().getById(id)

    // ---- Stocktake / inventory count (v1.10.15) ----
    val stocktakes: Flow<List<Stocktake>> = db.stocktakeDao().getAll()

    suspend fun stocktakeItems(stocktakeId: Long): List<StocktakeItem> =
        db.stocktakeDao().getItems(stocktakeId)

    /**
     * Saves a stocktake draft: [counts] maps productId -> counted
     * quantity for the products actually counted. The expected
     * quantity is snapshotted when a product FIRST enters the
     * session (the start of its count) and then pinned: editing
     * the draft later never re-snapshots it from current stock,
     * so sales/purchases between draft saves cannot move the
     * variance baseline and hide or invent shrinkage. Passing
     * [existingId] updates that draft (refused once applied).
     * Returns the session id.
     */
    suspend fun saveStocktakeDraft(
        existingId: Long?,
        counts: Map<Long, Int>,
        note: String,
        createdByName: String
    ): Long {
        if (counts.isEmpty()) {
            throw IllegalStateException(
                "أدخل الكمية المعدودة لمنتج واحد على الأقل"
            )
        }
        if (counts.values.any { it < 0 }) {
            throw IllegalStateException(
                "الكمية المعدودة لا يمكن أن تكون سالبة"
            )
        }
        var sessionId = existingId ?: 0L
        db.withTransaction {
            val existing = existingId?.let {
                db.stocktakeDao().getById(it)
            }
            if (existingId != null && existing == null) {
                throw IllegalStateException("جلسة الجرد غير موجودة")
            }
            if (existing?.isApplied == true) {
                throw IllegalStateException(
                    "هذا الجرد مطبّق مسبقاً ولا يمكن تعديله"
                )
            }
            val session = Stocktake(
                id = existing?.id ?: 0L,
                createdByName = existing?.createdByName
                    ?.takeIf { it.isNotBlank() } ?: createdByName,
                note = note.trim(),
                createdAt = existing?.createdAt
                    ?: System.currentTimeMillis()
            )
            sessionId = db.stocktakeDao().upsert(session)
            val storedSession = session.copy(id = sessionId)
            // Rebuild items reusing existing row ids and WITHOUT any
            // cloud DELETE (v1.14.3): employees may upsert stocktake
            // items but Firestore rules deny them DELETE, and one
            // denied delete used to poison the whole sync queue.
            // Products dropped from the count keep their row (no
            // cloud DELETE, see above) but marked NOT COUNTED:
            // countedQty = -1 (and expectedQty = -1 so variance
            // stays 0 for apply/accounting). The UI shows them as
            // «غير معدود» instead of pretending they were counted
            // and matched. No schema change: -1 is impossible for
            // a real count, which is validated non-negative.
            val oldItems = db.stocktakeDao().getItems(sessionId)
            val oldByProduct = oldItems.associateBy { it.productId }
            val countedProductIds = counts.keys
            val dropped = oldItems
                .filter {
                    it.productId !in countedProductIds &&
                        it.countedQty >= 0
                }
                .map {
                    it.copy(countedQty = -1, expectedQty = -1)
                }
            val items = counts.entries.mapNotNull { (productId, counted) ->
                val product = db.productDao().getById(productId)
                    ?: return@mapNotNull null
                StocktakeItem(
                    id = oldByProduct[productId]?.id ?: 0L,
                    stocktakeId = sessionId,
                    productId = product.id,
                    productName = product.name,
                    // Pinned at first entry into the session; only
                    // a product counted for the first time snapshots
                    // the current stock as its expected quantity.
                    // A previously dropped row (expected -1) does
                    // not pin a baseline; recounting snapshots
                    // the current stock afresh.
                    expectedQty = oldByProduct[productId]?.expectedQty
                        ?.takeIf { it >= 0 } ?: product.stock,
                    countedQty = counted
                )
            } + dropped
            if (items.isEmpty()) {
                throw IllegalStateException(
                    "المنتجات المعدودة غير موجودة في المخزون"
                )
            }
            db.stocktakeDao().upsertItems(items)
            enqueueUpsert(
                "stocktake", sessionId, stocktakePayload(storedSession)
            )
            db.stocktakeDao().getItems(sessionId).forEach { item ->
                enqueueUpsert(
                    "stocktake_item", item.id, stocktakeItemPayload(item)
                )
            }
            db.auditLogDao().insert(
                AuditLogEntry(
                    userName = createdByName,
                    action = AuditActions.STOCKTAKE_SAVE,
                    details = "#" + sessionId + ": " + items.size +
                        " (" + items.sumOf { it.variance } + ")"
                )
            )
        }
        return sessionId
    }

    /**
     * Applies a stocktake draft (manager action, enforced by the
     * caller): each item's variance is ADDED to the product's
     * current stock (floored at zero), so sales recorded after the
     * count are preserved. Product updates, the applied stamp, the
     * sync queue and the audit entry commit together. Applying an
     * already-applied session throws instead of double-adjusting.
     * Returns (changedProducts, totalVarianceUnits).
     */
    suspend fun applyStocktake(
        stocktakeId: Long,
        appliedByName: String
    ): Pair<Int, Int> {
        var changed = 0
        var totalVariance = 0
        db.withTransaction {
            val session = db.stocktakeDao().getById(stocktakeId)
                ?: throw IllegalStateException("جلسة الجرد غير موجودة")
            if (session.isApplied) {
                throw IllegalStateException(
                    "هذا الجرد مطبّق مسبقاً ولا يمكن تطبيقه مجدداً"
                )
            }
            val items = db.stocktakeDao().getItems(stocktakeId)
            if (items.isEmpty()) {
                throw IllegalStateException(
                    "لا توجد منتجات معدودة في جلسة الجرد"
                )
            }
            for (item in items) {
                // Not-counted rows (countedQty -1) never adjust.
                if (item.countedQty < 0 || item.variance == 0) {
                    continue
                }
                val product = db.productDao().getById(item.productId)
                    ?: continue
                val newStock = (product.stock + item.variance)
                    .coerceAtLeast(0)
                // Report the variance ACTUALLY applied: when the
                // shortage exceeds today's stock the floor at
                // zero applies less than the counted variance,
                // and the message must say so, not the draft diff.
                val actualDelta = newStock - product.stock
                if (actualDelta == 0) continue
                totalVariance += actualDelta
                db.productDao().setStock(product.id, newStock)
                changed++
                db.productDao().getById(product.id)?.let { updated ->
                    enqueueUpsert(
                        "products", updated.id, productPayload(updated)
                    )
                }
            }
            val applied = session.copy(
                appliedAt = System.currentTimeMillis(),
                appliedByName = appliedByName
            )
            db.stocktakeDao().upsert(applied)
            enqueueUpsert(
                "stocktake", applied.id, stocktakePayload(applied)
            )
            db.auditLogDao().insert(
                AuditLogEntry(
                    userName = appliedByName,
                    action = AuditActions.STOCKTAKE_APPLY,
                    details = "#" + stocktakeId + ": " + changed +
                        " (" + totalVariance + ")"
                )
            )
        }
        return changed to totalVariance
    }

    // ---- Variants / add-ons / promos / suppliers (v1.9.0) ----
    // These tables queue sync entries like the rest (entityTypes:
    // product_variant, product_addon, promo_code, supplier, purchase,
    // purchase_item, supplier_payment) and are part of backup v2.

    fun observeVariants(): Flow<List<ProductVariant>> =
        db.variantDao().getAll()

    fun observeAddons(): Flow<List<ProductAddon>> = db.addonDao().getAll()

    fun observePromos(): Flow<List<PromoCode>> = db.promoDao().getAll()

    fun observeSuppliers(): Flow<List<Supplier>> = db.supplierDao().getAll()

    fun observePurchases(): Flow<List<Purchase>> =
        db.purchaseDao().getAllDesc()

    val payments: Flow<List<Payment>> = db.paymentDao().getAllDesc()

    fun observeSupplierPayments(): Flow<List<SupplierPayment>> =
        db.purchaseDao().allSupplierPayments()

    fun variantsForProduct(productId: Long): Flow<List<ProductVariant>> =
        db.variantDao().getByProduct(productId)

    fun addonsForProduct(productId: Long): Flow<List<ProductAddon>> =
        db.addonDao().getByProduct(productId)

    fun purchasesForSupplier(supplierId: Long): Flow<List<Purchase>> =
        db.purchaseDao().getBySupplier(supplierId)

    fun supplierPayments(supplierId: Long): Flow<List<SupplierPayment>> =
        db.purchaseDao().paymentsBySupplier(supplierId)

    /**
     * Saves a variant; a non-blank barcode must be unique across
     * variants and products (Arabic error otherwise).
     */
    suspend fun saveVariant(v: ProductVariant): Long {
        val cleaned = v.copy(barcode = v.barcode.trim())
        var id = cleaned.id
        db.withTransaction {
            if (cleaned.barcode.isNotEmpty()) {
                val clash = db.variantDao()
                    .getByBarcodeExcluding(cleaned.barcode, cleaned.id)
                val productClash = db.productDao()
                    .getByBarcode(cleaned.barcode)
                if (clash != null || productClash != null) {
                    throw IllegalStateException(
                        "الباركود %s مستخدم لمنتج آخر\u0001" + cleaned.barcode
                    )
                }
            }
            id = db.variantDao().upsert(cleaned)
            enqueueUpsert(
                "product_variant", id, variantPayload(cleaned.copy(id = id))
            )
        }
        return id
    }

    suspend fun deleteVariant(
        v: ProductVariant,
        confirmedWithStock: Boolean = false
    ) {
        db.withTransaction {
            val stored = db.variantDao().getById(v.id)
                ?: return@withTransaction
            if (stored.stock > 0 && !confirmedWithStock) {
                throw IllegalStateException(
                    "لا يمكن حذف متغير لديه مخزون (%s وحدة) — " +
                        "صفّر المخزون أولاً أو أكّد الحذف مع المخزون" +
                        "\u0001" + stored.stock
                )
            }
            db.variantDao().delete(stored)
            enqueueDelete("product_variant", stored.id)
        }
    }

    suspend fun saveAddon(a: ProductAddon): Long {
        var id = a.id
        db.withTransaction {
            id = db.addonDao().upsert(a)
            enqueueUpsert("product_addon", id, addonPayload(a.copy(id = id)))
        }
        return id
    }

    suspend fun deleteAddon(a: ProductAddon) {
        db.withTransaction {
            db.addonDao().delete(a)
            enqueueDelete("product_addon", a.id)
        }
    }

    /**
     * Saves a promo code; the code must be unique ignoring case
     * (Arabic error otherwise).
     */
    suspend fun savePromo(p: PromoCode): Long {
        val cleaned = p.copy(code = p.code.trim())
        if (cleaned.code.isEmpty()) {
            throw IllegalStateException("اكتب كود الخصم أولاً")
        }
        var id = cleaned.id
        db.withTransaction {
            val clash = db.promoDao().getByCode(cleaned.code)
            if (clash != null && clash.id != cleaned.id) {
                throw IllegalStateException(
                    "كود الخصم %s مستخدم مسبقاً\u0001" + cleaned.code
                )
            }
            id = db.promoDao().upsert(cleaned)
            enqueueUpsert("promo_code", id, promoPayload(cleaned.copy(id = id)))
        }
        return id
    }

    suspend fun deletePromo(p: PromoCode) {
        db.withTransaction {
            db.promoDao().delete(p)
            enqueueDelete("promo_code", p.id)
        }
    }

    /** Case-insensitive lookup; validation (active/expiry/limit) is UI-side. */
    suspend fun promoByCode(code: String): PromoCode? =
        db.promoDao().getByCode(code.trim())

    suspend fun saveSupplier(s: Supplier): Long {
        var id = s.id
        db.withTransaction {
            id = db.supplierDao().upsert(s)
            enqueueUpsert("supplier", id, supplierPayload(s.copy(id = id)))
        }
        return id
    }

    /**
     * Deletes a supplier ONLY when it has no financial record at
     * all. Purchases, purchase items and supplier payments are
     * history and are NEVER cascade-deleted with the supplier:
     * if any such record exists the delete is refused outright.
     * The record check runs INSIDE the deleting transaction, so a
     * purchase/payment landing between an outside check and the
     * delete cannot be erased by a stale decision.
     */
    suspend fun deleteSupplier(s: Supplier) {
        db.withTransaction {
            val stored = db.supplierDao().getById(s.id)
                ?: return@withTransaction
            val purchases =
                db.purchaseDao().getBySupplierOnce(stored.id)
            val payments =
                db.purchaseDao().paymentsBySupplierOnce(stored.id)
            if (purchases.isNotEmpty() || payments.isNotEmpty()) {
                val balance = supplierBalance(stored.id)
                throw IllegalStateException(
                    if (balance != 0L) {
                        "لا يمكن حذف المورد: عليه مستحق/رصيد قائم — " +
                            "سوِّ الحساب أولاً، وسجل المشتريات والمدفوعات " +
                            "يبقى محفوظاً"
                    } else {
                        "لا يمكن حذف المورد: له سجل مشتريات/مدفوعات " +
                            "مالي يجب أن يبقى محفوظاً"
                    }
                )
            }
            db.supplierDao().delete(stored)
            enqueueDelete("supplier", stored.id)
        }
    }

    /**
     * Amount still owed to the supplier, minor units:
     * purchases total - paid at receiving - later payments.
     * Negative means the supplier was overpaid.
     */
    suspend fun supplierBalance(supplierId: Long): Long =
        db.purchaseDao().totalPurchases(supplierId) -
            db.purchaseDao().totalPaidOnPurchases(supplierId) -
            db.purchaseDao().totalPayments(supplierId)

    suspend fun recordSupplierPayment(p: SupplierPayment): Long {
        // Rejected, not silently coerced to a zero row: a
        // non-positive amount or a payment with no real supplier
        // reference must never enter the supplier ledger/drawer.
        if (p.amountMinor <= 0L) {
            throw IllegalStateException(
                "أدخل مبلغاً صحيحاً أكبر من صفر"
            )
        }
        if (p.method != "cash" && p.method != "transfer") {
            throw IllegalStateException("طريقة دفع غير صالحة")
        }
        val cleaned = p
        var id = cleaned.id
        db.withTransaction {
            if (cleaned.supplierId <= 0L ||
                db.supplierDao().getById(cleaned.supplierId) == null
            ) {
                throw IllegalStateException(
                    "اختر المورد أولاً — الدفعة بلا مرجع مورد صالح"
                )
            }
            id = db.purchaseDao().insertPayment(cleaned)
            enqueueUpsert(
                "supplier_payment", id,
                supplierPaymentPayload(cleaned.copy(id = id))
            )
        }
        return id
    }

    suspend fun purchaseItems(purchaseId: Long): List<PurchaseItem> =
        db.purchaseDao().getItems(purchaseId)

    suspend fun variantByBarcode(barcode: String): ProductVariant? =
        db.variantDao().getByBarcode(barcode.trim())

    suspend fun productByScaleCode(scaleCode: String): Product? =
        db.productDao().getByScaleCode(scaleCode.trim())

    /**
     * Receives stock from a supplier in one transaction: inserts the
     * purchase + items, increases product stock and sets each product's
     * cost to the latest received cost. [lines] carry productId,
     * costMinor (unit) and quantity; purchaseId/productName are filled
     * in here. Lines with quantity <= 0 or unknown product are ignored.
     * Returns the purchase id, or -1 when no valid line was given.
     */
    suspend fun receivePurchase(
        supplierId: Long,
        lines: List<PurchaseItem>,
        paidMinor: Long,
        note: String,
        createdByName: String,
        paidMethod: String = "cash"
    ): Long {
        val valid = mutableListOf<Pair<Product, PurchaseItem>>()
        for (line in lines) {
            if (line.quantity <= 0) continue
            val product = db.productDao().getById(line.productId) ?: continue
            valid.add(product to line)
        }
        if (valid.isEmpty()) return -1L
        val total = try {
            valid.fold(0L) { acc, (_, line) ->
                Math.addExact(
                    acc,
                    Math.multiplyExact(
                        line.costMinor.coerceAtLeast(0L),
                        line.quantity.toLong()
                    )
                )
            }
        } catch (e: ArithmeticException) {
            throw IllegalStateException("قيمة المشتريات كبيرة جداً — راجع الكميات والتكلفة")
        }
        // Stock is Int: refuse receiving that would overflow it.
        valid.forEach { (product, line) ->
            if (line.quantity > 1_000_000 ||
                product.stock > Int.MAX_VALUE - line.quantity
            ) {
                throw IllegalStateException("الكمية كبيرة جداً لهذا المنتج — راجع الكمية")
            }
        }
        var purchaseId = -1L
        db.withTransaction {
            if (db.supplierDao().getById(supplierId) == null) {
                throw IllegalStateException("المورد غير موجود")
            }
            purchaseId = db.purchaseDao().insertPurchase(
                Purchase(
                    supplierId = supplierId,
                    totalMinor = total,
                    paidMinor = paidMinor.coerceIn(0L, total),
                    paidMethod = if (paidMethod == "transfer") {
                        "transfer"
                    } else {
                        "cash"
                    },
                    note = note.trim(),
                    createdByName = createdByName
                )
            )
            db.purchaseDao().insertItems(
                valid.map { (product, line) ->
                    PurchaseItem(
                        purchaseId = purchaseId,
                        productId = product.id,
                        productName = product.name,
                        costMinor = line.costMinor.coerceAtLeast(0L),
                        quantity = line.quantity
                    )
                }
            )
            valid.forEach { (product, line) ->
                db.productDao().incrementStock(product.id, line.quantity)
                db.productDao().updateCost(
                    product.id, line.costMinor.coerceAtLeast(0L)
                )
                db.productDao().getById(product.id)?.let { updated ->
                    enqueueUpsert("products", updated.id, productPayload(updated))
                }
            }
            db.purchaseDao().getBySupplierOnce(supplierId)
                .firstOrNull { it.id == purchaseId }?.let { stored ->
                    enqueueUpsert("purchase", stored.id, purchasePayload(stored))
                }
            db.purchaseDao().getItems(purchaseId).forEach { item ->
                enqueueUpsert(
                    "purchase_item", item.id, purchaseItemPayload(item)
                )
            }
        }
        return purchaseId
    }

    /**
     * Imports products (CSV/XLSX rows parsed by util/ProductImporter).
     * A row whose barcode matches an existing product updates it (name,
     * price, cost, stock set to the file quantity, category when given;
     * low-stock threshold and weighed settings are kept). Other rows are
     * inserted. Invalid rows are skipped with a reason in the report.
     */
    suspend fun importProducts(rows: List<ImportedProduct>): ImportReport {
        var added = 0
        var updated = 0
        var skipped = 0
        val messages = mutableListOf<String>()
        fun note(message: String) {
            if (messages.size < 50) messages.add(message)
        }
        db.withTransaction {
            rows.forEachIndexed { index, row ->
                val rowNo = index + 1
                when {
                    row.name.isBlank() -> {
                        skipped++
                        note("السطر %s: الاسم فارغ\u0001" + rowNo)
                    }
                    row.priceMinor <= 0 || row.costMinor < 0 -> {
                        // Same rule as the product editor: a zero
                        // selling price is never a real product.
                        skipped++
                        note("السطر %s (%s): سعر البيع صفر أو سالب، تم التخطي\u0001" + rowNo + "\u0001" + row.name)
                    }
                    row.quantity < 0 -> {
                        skipped++
                        note("السطر %s (%s): كمية سالبة\u0001" + rowNo + "\u0001" + row.name)
                    }
                    else -> {
                        val barcode = row.barcode.trim()
                        // A barcode owned by a VARIANT must not be
                        // imported as a product: scanning it would
                        // resolve ambiguously. Skip and report.
                        val variantClash = if (barcode.isNotEmpty()) {
                            db.variantDao().getByBarcode(barcode)
                        } else {
                            null
                        }
                        if (variantClash != null) {
                            skipped++
                            note(
                                "السطر %s (%s): الباركود مستخدم لمتغير منتج، تم التخطي\u0001" +
                                    rowNo + "\u0001" + row.name
                            )
                            return@forEachIndexed
                        }
                        val existing = if (barcode.isNotEmpty()) {
                            db.productDao().getByBarcode(barcode)
                        } else {
                            null
                        }
                        if (existing != null) {
                            val merged = existing.copy(
                                name = row.name.trim(),
                                category = row.category.trim()
                                    .ifEmpty { existing.category },
                                costMinor = row.costMinor,
                                priceMinor = row.priceMinor,
                                stock = row.quantity
                            )
                            db.productDao().upsert(merged)
                            enqueueUpsert(
                                "products", merged.id, productPayload(merged)
                            )
                            updated++
                        } else {
                            val product = Product(
                                name = row.name.trim(),
                                barcode = barcode,
                                category = row.category.trim(),
                                costMinor = row.costMinor,
                                priceMinor = row.priceMinor,
                                stock = row.quantity
                            )
                            val id = db.productDao().upsert(product)
                            enqueueUpsert(
                                "products", id,
                                productPayload(product.copy(id = id))
                            )
                            added++
                        }
                    }
                }
            }
        }
        if (messages.size == 50 && skipped > 50) {
            messages.add("…والمزيد من الأسطر المتخطاة")
        }
        return ImportReport(added, updated, skipped, messages)
    }

    // ---- Backup / export raw access (v1.6.0) ----
    suspend fun allProductsOnce() = db.productDao().getAllOnce()
    suspend fun allCustomersOnce() = db.customerDao().getAllOnce()
    suspend fun allSalesOnce() = db.saleDao().getAllOnce()
    suspend fun allSaleItemsOnce() = db.saleDao().getAllItemsOnce()
    suspend fun allExpensesOnce() = db.expenseDao().getAllOnce()
    suspend fun allPaymentsOnce() = db.paymentDao().getAllOnce()
    suspend fun allReturnsOnce() = db.saleReturnDao().getAllOnce()
    suspend fun allReturnItemsOnce() = db.saleReturnDao().getAllItemsOnce()
    suspend fun allShiftsOnce() = db.shiftDao().getAllOnce()
    suspend fun allCashMovementsOnce() = db.cashMovementDao().getAllOnce()
    suspend fun allAuditOnce() = db.auditLogDao().getAllOnce()
    suspend fun allCurrenciesOnce() = db.currencyDao().getAllOnce()
    suspend fun allSettingsOnce() = db.settingDao().getAllOnce()
    suspend fun allVariantsOnce() = db.variantDao().getAllOnce()
    suspend fun allAddonsOnce() = db.addonDao().getAllOnce()
    suspend fun allPromoCodesOnce() = db.promoDao().getAllOnce()
    suspend fun allSuppliersOnce() = db.supplierDao().getAllOnce()
    suspend fun allPurchasesOnce() = db.purchaseDao().getAllOnce()
    suspend fun allPurchaseItemsOnce() = db.purchaseDao().getAllItemsOnce()
    suspend fun allSupplierPaymentsOnce() =
        db.purchaseDao().getAllPaymentsOnce()
    suspend fun allHeldCartsOnce() = db.heldCartDao().getAllOnce()
    suspend fun allHeldCartItemsOnce() = db.heldCartDao().getAllItemsOnce()
    suspend fun allStocktakesOnce() = db.stocktakeDao().getAllOnce()
    suspend fun allStocktakeItemsOnce() =
        db.stocktakeDao().getAllItemsOnce()

    /**
     * Complete snapshot of every shop table, for backup export.
     * All reads run in ONE transaction so a concurrent sale cannot
     * produce a torn snapshot (e.g. sale without its items).
     */
    suspend fun backupData(): BackupData = db.withTransaction {
        BackupData(
        products = allProductsOnce(),
        customers = allCustomersOnce(),
        sales = allSalesOnce(),
        saleItems = allSaleItemsOnce(),
        expenses = allExpensesOnce(),
        payments = allPaymentsOnce(),
        returns = allReturnsOnce(),
        returnItems = allReturnItemsOnce(),
        shifts = allShiftsOnce(),
        cashMovements = allCashMovementsOnce(),
        currencies = allCurrenciesOnce(),
        settings = allSettingsOnce().associate { it.key to it.value },
        variants = allVariantsOnce(),
        addons = allAddonsOnce(),
        promoCodes = allPromoCodesOnce(),
        suppliers = allSuppliersOnce(),
        purchases = allPurchasesOnce(),
        purchaseItems = allPurchaseItemsOnce(),
        supplierPayments = allSupplierPaymentsOnce(),
        heldCarts = allHeldCartsOnce(),
            heldCartItems = allHeldCartItemsOnce(),
            auditLog = allAuditOnce(),
            stocktakes = allStocktakesOnce(),
            stocktakeItems = allStocktakeItemsOnce()
        )
    }

    /**
     * Replaces ALL shop data from a backup inside one transaction.
     * The backup is fully validated first ([BackupValidator]); a
     * malformed backup throws a localized error and deletes nothing.
     * Currencies are replaced; settings present in the backup win,
     * but local settings ABSENT from the backup are preserved, so
     * restoring an old backup (made before e.g. the accounting
     * journal/modules existed) can never wipe them. Sync: a
     * DELETE is queued for every pre-restore cloud row that is not
     * in the backup, and an UPSERT for every restored row, so the
     * cloud copy ends up matching the restore. The pending queue is
     * kept (older entries sync first, these entries last).
     */
    suspend fun restoreBackup(data: BackupData) {
        BackupValidator.validate(data)
        db.withTransaction {
            // Pre-restore cloud rows, for DELETE queueing.
            val before = mapOf(
                "products" to db.productDao().getAllOnce().map { it.id },
                "customers" to db.customerDao().getAllOnce().map { it.id },
                "sales" to db.saleDao().getAllOnce().map { it.id },
                "sale_items" to db.saleDao().getAllItemsOnce().map { it.id },
                "expenses" to db.expenseDao().getAllOnce().map { it.id },
                "payments" to db.paymentDao().getAllOnce().map { it.id },
                "sale_returns" to db.saleReturnDao().getAllOnce()
                    .map { it.id },
                "sale_return_items" to db.saleReturnDao().getAllItemsOnce()
                    .map { it.id },
                "product_variant" to db.variantDao().getAllOnce()
                    .map { it.id },
                "product_addon" to db.addonDao().getAllOnce().map { it.id },
                "promo_code" to db.promoDao().getAllOnce().map { it.id },
                "supplier" to db.supplierDao().getAllOnce().map { it.id },
                "purchase" to db.purchaseDao().getAllOnce().map { it.id },
                "purchase_item" to db.purchaseDao().getAllItemsOnce()
                    .map { it.id },
                "supplier_payment" to db.purchaseDao().getAllPaymentsOnce()
                    .map { it.id },
                "stocktake" to db.stocktakeDao().getAllOnce()
                    .map { it.id },
                "stocktake_item" to db.stocktakeDao().getAllItemsOnce()
                    .map { it.id }
            )
            val beforeCurrencyCodes =
                db.currencyDao().getAllOnce().map { it.code }
            val restoredIds = mapOf(
                "products" to data.products.map { it.id }.toSet(),
                "customers" to data.customers.map { it.id }.toSet(),
                "sales" to data.sales.map { it.id }.toSet(),
                "sale_items" to data.saleItems.map { it.id }.toSet(),
                "expenses" to data.expenses.map { it.id }.toSet(),
                "payments" to data.payments.map { it.id }.toSet(),
                "sale_returns" to data.returns.map { it.id }.toSet(),
                "sale_return_items" to data.returnItems.map { it.id }.toSet(),
                "product_variant" to data.variants.map { it.id }.toSet(),
                "product_addon" to data.addons.map { it.id }.toSet(),
                "promo_code" to data.promoCodes.map { it.id }.toSet(),
                "supplier" to data.suppliers.map { it.id }.toSet(),
                "purchase" to data.purchases.map { it.id }.toSet(),
                "purchase_item" to data.purchaseItems.map { it.id }.toSet(),
                "supplier_payment" to data.supplierPayments
                    .map { it.id }.toSet(),
                "stocktake" to data.stocktakes.map { it.id }.toSet(),
                "stocktake_item" to data.stocktakeItems
                    .map { it.id }.toSet()
            )

            // Clear every data table (user accounts are kept).
            val sql = db.openHelper.writableDatabase
            listOf(
                "sale_return_items", "sale_returns", "cash_movements",
                "shifts", "held_cart_items", "held_carts", // audit_log preserved (security)
                "sale_items", "sales", "payments", "expenses",
                "customers", "purchase_items", "purchases",
                "supplier_payments", "suppliers", "promo_codes",
                "product_addons", "product_variants", "products",
                "stocktake_items", "stocktakes"
            ).forEach { sql.execSQL("DELETE FROM $it") }
            // Local settings snapshot BEFORE the wipe: keys the
            // backup does not carry (old backup predating the
            // accounting journal/modules, device prefs...) are
            // restored back below instead of being erased.
            val localSettings = db.settingDao().getAllOnce()
            db.settingDao().deleteAll()
            db.currencyDao().deleteAll()

            data.products.forEach { db.productDao().upsert(it) }
            data.customers.forEach { db.customerDao().upsert(it) }
            data.sales.forEach { db.saleDao().upsertSale(it) }
            if (data.saleItems.isNotEmpty()) {
                db.saleDao().upsertItems(data.saleItems)
            }
            data.expenses.forEach { db.expenseDao().upsert(it) }
            data.payments.forEach { db.paymentDao().upsert(it) }
            data.returns.forEach { db.saleReturnDao().upsert(it) }
            if (data.returnItems.isNotEmpty()) {
                db.saleReturnDao().upsertItems(data.returnItems)
            }
            data.shifts.forEach { db.shiftDao().upsert(it) }
            data.cashMovements.forEach { db.cashMovementDao().upsert(it) }
            data.variants.forEach { db.variantDao().upsert(it) }
            data.addons.forEach { db.addonDao().upsert(it) }
            data.promoCodes.forEach { db.promoDao().upsert(it) }
            data.suppliers.forEach { db.supplierDao().upsert(it) }
            data.purchases.forEach { db.purchaseDao().upsertPurchase(it) }
            if (data.purchaseItems.isNotEmpty()) {
                db.purchaseDao().upsertItems(data.purchaseItems)
            }
            data.supplierPayments.forEach {
                db.purchaseDao().upsertPayment(it)
            }
            data.heldCarts.forEach { db.heldCartDao().upsert(it) }
            if (data.heldCartItems.isNotEmpty()) {
                db.heldCartDao().upsertItems(data.heldCartItems)
            }
            // Security (v1.10.21): audit log is NOT restored from a
            // file — a doctored backup must not fabricate/erase
            // history. Local log is preserved; caller appends the
            // BACKUP_RESTORE entry after restore.
            data.stocktakes.forEach { db.stocktakeDao().upsert(it) }
            if (data.stocktakeItems.isNotEmpty()) {
                db.stocktakeDao().upsertItems(data.stocktakeItems)
            }
            data.currencies.forEach { db.currencyDao().upsert(it) }
            // Restore ALL settings from the backup (v1.14.3) —
            // manual accounting journal/modules, language, theme,
            // printer and scale settings included. Only the local
            // shop-logo file path is skipped: it points at a file
            // on the device that made the backup.
            data.settings.forEach { (key, value) ->
                // Never restore device state keys: a doctored/future
                // auto_backup_at would disable auto-backup and a fake
                // last_sync_at would misreport sync health.
                if (key != SettingKeys.SHOP_LOGO_PATH &&
                    key != SettingKeys.LAST_SYNC_AT &&
                    key != "auto_backup_at"
                ) {
                    db.settingDao().upsert(Setting(key, value))
                }
            }
            // Preserve local settings the backup does not carry:
            // an old backup has no accounting_manual_journal /
            // accounting_modules_v1 (and may lack newer device
            // prefs), and restoring it must not erase the local
            // accounting data or settings. Keys present in the
            // backup already won above; the local shop-logo path
            // is preserved too (the backup's is skipped). Nothing
            // here is queued for sync: preserved keys are local
            // state the backup never claimed to replace.
            localSettings.forEach { local ->
                if (local.key == SettingKeys.SHOP_LOGO_PATH ||
                    local.key !in data.settings
                ) {
                    db.settingDao().upsert(local)
                }
            }

            // Cloud deletes for pre-restore rows not in the backup.
            for ((entityType, ids) in before) {
                val keep = restoredIds[entityType] ?: emptySet()
                ids.filter { it !in keep }.forEach { entityId ->
                    enqueueDelete(entityType, entityId)
                }
            }
            val restoredCurrencyCodes = data.currencies.map { it.code }.toSet()
            beforeCurrencyCodes
                .filter { it !in restoredCurrencyCodes }
                .forEach { code ->
                    enqueue(
                        "currencies", 0L, SyncOps.DELETE,
                        JsonUtil.obj(listOf("id" to 0L, "code" to code))
                    )
                }
            // Queue everything restored for sync.
            data.products.forEach {
                enqueueUpsert("products", it.id, productPayload(it))
            }
            data.customers.forEach {
                enqueueUpsert("customers", it.id, customerPayload(it))
            }
            data.sales.forEach { enqueueUpsert("sales", it.id, salePayload(it)) }
            data.saleItems.forEach {
                enqueueUpsert("sale_items", it.id, saleItemPayload(it))
            }
            data.expenses.forEach {
                enqueueUpsert("expenses", it.id, expensePayload(it))
            }
            data.payments.forEach {
                enqueueUpsert("payments", it.id, paymentPayload(it))
            }
            data.returns.forEach {
                enqueueUpsert("sale_returns", it.id, returnPayload(it))
            }
            data.returnItems.forEach {
                enqueueUpsert("sale_return_items", it.id, returnItemPayload(it))
            }
            data.variants.forEach {
                enqueueUpsert("product_variant", it.id, variantPayload(it))
            }
            data.addons.forEach {
                enqueueUpsert("product_addon", it.id, addonPayload(it))
            }
            data.promoCodes.forEach {
                enqueueUpsert("promo_code", it.id, promoPayload(it))
            }
            data.suppliers.forEach {
                enqueueUpsert("supplier", it.id, supplierPayload(it))
            }
            data.purchases.forEach {
                enqueueUpsert("purchase", it.id, purchasePayload(it))
            }
            data.purchaseItems.forEach {
                enqueueUpsert("purchase_item", it.id, purchaseItemPayload(it))
            }
            data.supplierPayments.forEach {
                enqueueUpsert(
                    "supplier_payment", it.id, supplierPaymentPayload(it)
                )
            }
            data.currencies.forEach {
                enqueueUpsert("currencies", 0L, currencyPayload(it))
            }
            data.stocktakes.forEach {
                enqueueUpsert("stocktake", it.id, stocktakePayload(it))
            }
            data.stocktakeItems.forEach {
                enqueueUpsert(
                    "stocktake_item", it.id, stocktakeItemPayload(it)
                )
            }
            // Restored shop-wide settings sync to the other devices;
            // device-local settings (language/theme/printer/journal)
            // are restored locally only, never pushed to the cloud.
            data.settings.forEach { (key, value) ->
                if (key in SettingKeys.SYNCED_KEYS) {
                    enqueueSetting(key, value)
                }
            }
        }
    }

    private fun returnPayload(r: SaleReturn): String = JsonUtil.obj(
        listOf(
            "id" to r.id, "saleId" to r.saleId, "customerId" to r.customerId,
            "totalMinor" to r.totalMinor, "refundMethod" to r.refundMethod,
            "reason" to r.reason, "createdByName" to r.createdByName,
            "shiftId" to r.shiftId,
            "loyaltyPointsDeducted" to r.loyaltyPointsDeducted,
            "loyaltyPointsRestored" to r.loyaltyPointsRestored,
            "createdAt" to r.createdAt
        )
    )

    private fun returnItemPayload(i: SaleReturnItem): String = JsonUtil.obj(
        listOf(
            "id" to i.id, "returnId" to i.returnId, "saleItemId" to i.saleItemId,
            "productId" to i.productId, "productName" to i.productName,
            "priceMinor" to i.priceMinor, "costMinor" to i.costMinor,
            "quantity" to i.quantity, "restocked" to i.restocked
        )
    )

    // ---- Sync payloads (JSON, minor units) ----
    private fun productPayload(p: Product): String = JsonUtil.obj(
        listOf(
            "id" to p.id, "name" to p.name, "barcode" to p.barcode,
            "category" to p.category, "costMinor" to p.costMinor,
            "priceMinor" to p.priceMinor, "stock" to p.stock,
            "lowStockThreshold" to p.lowStockThreshold,
            "soldByWeight" to p.soldByWeight, "scaleCode" to p.scaleCode,
            "expiryDate" to p.expiryDate
        )
    )

    private fun customerPayload(c: Customer): String = JsonUtil.obj(
        listOf(
            "id" to c.id, "name" to c.name, "phone" to c.phone,
            "note" to c.note, "loyaltyPoints" to c.loyaltyPoints
        )
    )

    private fun salePayload(s: Sale): String = JsonUtil.obj(
        listOf(
            "id" to s.id, "customerId" to s.customerId,
            "paymentMethod" to s.paymentMethod,
            "subtotalMinor" to s.subtotalMinor, "discountMinor" to s.discountMinor,
            "totalMinor" to s.totalMinor, "paidMinor" to s.paidMinor,
            "cashPaidMinor" to s.cashPaidMinor,
            "transferPaidMinor" to s.transferPaidMinor,
            "creditMinor" to s.creditMinor, "shiftId" to s.shiftId,
            "promoCode" to s.promoCode,
            "promoDiscountMinor" to s.promoDiscountMinor,
            "loyaltyDiscountMinor" to s.loyaltyDiscountMinor,
            "loyaltyPointsRedeemed" to s.loyaltyPointsRedeemed,
            "loyaltyPointsEarned" to s.loyaltyPointsEarned,
            "currencyCode" to s.currencyCode, "soldByName" to s.soldByName,
            "voided" to s.voided, "createdAt" to s.createdAt
        )
    )

    private fun saleItemPayload(i: SaleItem): String = JsonUtil.obj(
        listOf(
            "id" to i.id, "saleId" to i.saleId, "productId" to i.productId,
            "productName" to i.productName, "priceMinor" to i.priceMinor,
            "costMinor" to i.costMinor, "quantity" to i.quantity,
            "variantId" to i.variantId, "variantName" to i.variantName,
            "addonsText" to i.addonsText, "weightGrams" to i.weightGrams
        )
    )

    private fun expensePayload(e: Expense): String = JsonUtil.obj(
        listOf(
            "id" to e.id, "title" to e.title, "category" to e.category,
            "amountMinor" to e.amountMinor, "method" to e.method,
            "note" to e.note,
            "createdByName" to e.createdByName,
            "createdAt" to e.createdAt
        )
    )

    private fun paymentPayload(p: Payment): String = JsonUtil.obj(
        listOf(
            "id" to p.id, "customerId" to p.customerId,
            "amountMinor" to p.amountMinor, "note" to p.note,
            "method" to p.method, "recordedByName" to p.recordedByName,
            "createdAt" to p.createdAt
        )
    )

    private fun variantPayload(v: ProductVariant): String = JsonUtil.obj(
        listOf(
            "id" to v.id, "productId" to v.productId, "name" to v.name,
            "priceMinor" to v.priceMinor, "costMinor" to v.costMinor,
            "stock" to v.stock, "barcode" to v.barcode
        )
    )

    private fun addonPayload(a: ProductAddon): String = JsonUtil.obj(
        listOf(
            "id" to a.id, "productId" to a.productId, "name" to a.name,
            "priceMinor" to a.priceMinor, "active" to a.active
        )
    )

    private fun promoPayload(p: PromoCode): String = JsonUtil.obj(
        listOf(
            "id" to p.id, "code" to p.code, "type" to p.type,
            "value" to p.value, "minTotalMinor" to p.minTotalMinor,
            "expiryAt" to p.expiryAt, "usageLimit" to p.usageLimit,
            "usedCount" to p.usedCount, "active" to p.active
        )
    )

    private fun supplierPayload(s: Supplier): String = JsonUtil.obj(
        listOf(
            "id" to s.id, "name" to s.name, "phone" to s.phone,
            "note" to s.note
        )
    )

    private fun purchasePayload(p: Purchase): String = JsonUtil.obj(
        listOf(
            "id" to p.id, "supplierId" to p.supplierId,
            "totalMinor" to p.totalMinor, "paidMinor" to p.paidMinor,
            "paidMethod" to p.paidMethod,
            "note" to p.note, "createdByName" to p.createdByName,
            "createdAt" to p.createdAt
        )
    )

    private fun purchaseItemPayload(i: PurchaseItem): String = JsonUtil.obj(
        listOf(
            "id" to i.id, "purchaseId" to i.purchaseId,
            "productId" to i.productId, "productName" to i.productName,
            "costMinor" to i.costMinor, "quantity" to i.quantity
        )
    )

    private fun supplierPaymentPayload(p: SupplierPayment): String =
        JsonUtil.obj(
            listOf(
                "id" to p.id, "supplierId" to p.supplierId,
                "amountMinor" to p.amountMinor, "method" to p.method,
                "note" to p.note, "recordedByName" to p.recordedByName,
                "createdAt" to p.createdAt
            )
        )

    private fun stocktakePayload(t: Stocktake): String = JsonUtil.obj(
        listOf(
            "id" to t.id, "createdByName" to t.createdByName,
            "note" to t.note, "createdAt" to t.createdAt,
            "appliedAt" to t.appliedAt,
            "appliedByName" to t.appliedByName
        )
    )

    private fun stocktakeItemPayload(i: StocktakeItem): String =
        JsonUtil.obj(
            listOf(
                "id" to i.id, "stocktakeId" to i.stocktakeId,
                "productId" to i.productId,
                "productName" to i.productName,
                "expectedQty" to i.expectedQty,
                "countedQty" to i.countedQty
            )
        )

    private fun currencyPayload(c: CurrencyRate): String = JsonUtil.obj(
        listOf(
            "code" to c.code, "nameAr" to c.nameAr, "symbol" to c.symbol,
            "digits" to c.digits, "rateMicros" to c.rateMicros,
            "isBase" to c.isBase, "sortOrder" to c.sortOrder
        )
    )
}


/**
 * Full shop-data snapshot for backup export/restore. The v1.9 tables
 * default to empty so older callers/backups (format v1) still work.
 */
data class BackupData(
    val products: List<Product>,
    val customers: List<Customer>,
    val sales: List<Sale>,
    val saleItems: List<SaleItem>,
    val expenses: List<Expense>,
    val payments: List<Payment>,
    val returns: List<SaleReturn>,
    val returnItems: List<SaleReturnItem>,
    val shifts: List<Shift>,
    val cashMovements: List<CashMovement>,
    val currencies: List<CurrencyRate>,
    val settings: Map<String, String>,
    val variants: List<ProductVariant> = emptyList(),
    val addons: List<ProductAddon> = emptyList(),
    val promoCodes: List<PromoCode> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val purchases: List<Purchase> = emptyList(),
    val purchaseItems: List<PurchaseItem> = emptyList(),
    val supplierPayments: List<SupplierPayment> = emptyList(),
    val heldCarts: List<HeldCart> = emptyList(),
    val heldCartItems: List<HeldCartItem> = emptyList(),
    val auditLog: List<AuditLogEntry> = emptyList(),
    val stocktakes: List<Stocktake> = emptyList(),
    val stocktakeItems: List<StocktakeItem> = emptyList(),
    /** Shop logo image (base64), so restore brings the logo back too. */
    val shopLogoBase64: String? = null
)

/**
 * Structural validation of a parsed backup, run BEFORE any restore
 * deletes data. Throws an [IllegalArgumentException] in the
 * current app language on the first problem: duplicate/
 * non-positive ids, negative money, non-positive quantities,
 * blank required names/codes, broken references, or an unusable
 * currency table. Messages go through tr/trf (same pattern as
 * BackupManager) so English never shows the composed Arabic
 * sentence; every reason/label below is a Translations key.
 * No Android/Room calls, so it stays unit-testable.
 */
object BackupValidator {

    fun validate(data: BackupData) {
        fun fail(reason: String): Nothing = throw IllegalArgumentException(
            trf(
                "ملف النسخة الاحتياطية غير صالح: %s — لم يتم حذف أي بيانات",
                tr(reason)
            )
        )
        fun checkIds(label: String, ids: List<Long>) {
            if (ids.any { it <= 0L }) {
                fail(trf("معرّف غير صالح في %s", tr(label)))
            }
            if (ids.size != ids.toSet().size) {
                fail(trf("معرّفات مكررة في %s", tr(label)))
            }
        }
        fun checkMoney(label: String, values: List<Long>) {
            if (values.any { it < 0L }) {
                fail(trf("مبلغ سالب في %s", tr(label)))
            }
        }

        checkIds("المنتجات", data.products.map { it.id })
        checkIds("العملاء", data.customers.map { it.id })
        checkIds("الفواتير", data.sales.map { it.id })
        checkIds("بنود الفواتير", data.saleItems.map { it.id })
        checkIds("المصروفات", data.expenses.map { it.id })
        checkIds("المدفوعات", data.payments.map { it.id })
        checkIds("المرتجعات", data.returns.map { it.id })
        checkIds("بنود المرتجعات", data.returnItems.map { it.id })
        checkIds("الورديات", data.shifts.map { it.id })
        checkIds("حركات الكاش", data.cashMovements.map { it.id })
        checkIds("أنواع المنتجات", data.variants.map { it.id })
        checkIds("الإضافات", data.addons.map { it.id })
        checkIds("أكواد الخصم", data.promoCodes.map { it.id })
        checkIds("الموردين", data.suppliers.map { it.id })
        checkIds("المشتريات", data.purchases.map { it.id })
        checkIds("بنود المشتريات", data.purchaseItems.map { it.id })
        checkIds("مدفوعات الموردين", data.supplierPayments.map { it.id })
        checkIds("الفواتير المعلقة", data.heldCarts.map { it.id })
        checkIds("بنود الفواتير المعلقة", data.heldCartItems.map { it.id })
        checkIds("سجل التدقيق", data.auditLog.map { it.id })
        checkIds("جلسات الجرد", data.stocktakes.map { it.id })
        checkIds("بنود الجرد", data.stocktakeItems.map { it.id })

        // Security caps (v1.10.21): bounded restore work and values.
        val rowCounts = listOf(
            data.products.size, data.customers.size, data.sales.size,
            data.saleItems.size, data.expenses.size, data.payments.size,
            data.returns.size, data.returnItems.size, data.variants.size,
            data.addons.size, data.promoCodes.size, data.suppliers.size,
            data.purchases.size, data.purchaseItems.size,
            data.heldCarts.size, data.heldCartItems.size,
            data.stocktakes.size, data.stocktakeItems.size
        )
        if (rowCounts.any { it > 100_000 }) fail("عدد صفوف كبير جداً")
        if (data.products.any {
                it.name.length > 500 || it.barcode.length > 128 ||
                    it.stock < 0 || it.stock > 10_000_000 ||
                    it.lowStockThreshold < 0 ||
                    it.priceMinor > 1_000_000_000_000L ||
                    it.costMinor > 1_000_000_000_000L
            } || data.customers.any {
                it.name.length > 500 || it.phone.length > 64 ||
                    it.loyaltyPoints > 1_000_000_000L
            } || data.variants.any { it.stock < 0 || it.name.length > 500 }
        ) {
            fail("قيم خارج الحدود الآمنة")
        }
        val barcodes = data.products.map { it.barcode.trim() }
            .filter { it.isNotEmpty() }
        if (barcodes.size != barcodes.toSet().size) {
            fail("باركود مكرر في المنتجات")
        }
        val promoCodes = data.promoCodes.map { it.code.trim().lowercase() }
        if (promoCodes.size != promoCodes.toSet().size ||
            data.promoCodes.any {
                (it.type == "percent" && it.value > 10_000L) ||
                    it.type !in setOf("percent", "fixed")
            }
        ) {
            fail("أكواد خصم مكررة أو غير صالحة")
        }

        checkMoney(
            "المنتجات",
            data.products.flatMap { listOf(it.costMinor, it.priceMinor) }
        )
        checkMoney(
            "الفواتير",
            data.sales.flatMap {
                listOf(
                    it.subtotalMinor, it.discountMinor, it.totalMinor,
                    it.paidMinor, it.cashPaidMinor, it.transferPaidMinor,
                    it.creditMinor, it.promoDiscountMinor,
                    it.loyaltyDiscountMinor, it.loyaltyPointsRedeemed,
                    it.loyaltyPointsEarned
                )
            }
        )
        checkMoney(
            "بنود الفواتير",
            data.saleItems.flatMap { listOf(it.priceMinor, it.costMinor) }
        )
        checkMoney("المصروفات", data.expenses.map { it.amountMinor })
        checkMoney("المدفوعات", data.payments.map { it.amountMinor })
        checkMoney("المرتجعات", data.returns.map { it.totalMinor })
        checkMoney(
            "بنود المرتجعات",
            data.returnItems.flatMap { listOf(it.priceMinor, it.costMinor) }
        )
        checkMoney(
            "الورديات",
            data.shifts.flatMap {
                listOfNotNull(
                    it.openingCashMinor, it.countedCashMinor,
                    it.expectedCashMinor
                )
            }
        )
        checkMoney("حركات الكاش", data.cashMovements.map { it.amountMinor })
        checkMoney(
            "أنواع المنتجات",
            data.variants.flatMap { listOf(it.priceMinor, it.costMinor) }
        )
        checkMoney("الإضافات", data.addons.map { it.priceMinor })
        checkMoney(
            "أكواد الخصم",
            data.promoCodes.flatMap { listOf(it.value, it.minTotalMinor) }
        )
        checkMoney(
            "المشتريات",
            data.purchases.flatMap { listOf(it.totalMinor, it.paidMinor) }
        )
        checkMoney("بنود المشتريات", data.purchaseItems.map { it.costMinor })
        checkMoney(
            "مدفوعات الموردين", data.supplierPayments.map { it.amountMinor }
        )
        checkMoney("الفواتير المعلقة", data.heldCarts.map { it.discountMinor })

        if (data.saleItems.any { it.quantity <= 0 || it.weightGrams < -1 }) {
            fail("كمية غير صالحة في بنود الفواتير")
        }
        if (data.returnItems.any { it.quantity <= 0 }) {
            fail("كمية غير صالحة في بنود المرتجعات")
        }
        if (data.purchaseItems.any { it.quantity <= 0 }) {
            fail("كمية غير صالحة في بنود المشتريات")
        }
        if (data.heldCartItems.any { it.quantity < 0 }) {
            fail("كمية غير صالحة في الفواتير المعلقة")
        }
        if (data.promoCodes.any {
                it.usageLimit < 0 || it.usedCount < 0 || it.expiryAt < 0L
            }
        ) {
            fail("قيم غير صالحة في أكواد الخصم")
        }
        if (data.products.any { it.name.isBlank() } ||
            data.customers.any { it.name.isBlank() } ||
            data.suppliers.any { it.name.isBlank() } ||
            data.variants.any { it.name.isBlank() } ||
            data.addons.any { it.name.isBlank() } ||
            data.promoCodes.any { it.code.isBlank() }
        ) {
            fail("اسم أو كود فارغ في النسخة الاحتياطية")
        }
        if (data.settings.keys.any { it.isBlank() }) {
            fail("مفتاح إعدادات فارغ")
        }

        // Currencies must be usable as a complete replacement table.
        if (data.currencies.isEmpty()) fail("جدول العملات فارغ")
        val currencyCodes = data.currencies.map { it.code }
        if (currencyCodes.any { it.isBlank() } ||
            currencyCodes.size != currencyCodes.toSet().size
        ) {
            fail("رموز عملات فارغة أو مكررة")
        }
        if (data.currencies.count { it.isBase } != 1) {
            fail("يجب أن توجد عملة أساسية واحدة بالضبط")
        }
        if (data.currencies.any {
                it.digits !in 0..6 || it.rateMicros <= 0L
            }
        ) {
            fail("قيم عملة غير صالحة")
        }

        // References that must resolve inside the backup. (Sale items
        // may reference deleted products/customers: their snapshots
        // are kept, so those are intentionally not checked.)
        val saleIds = data.sales.map { it.id }.toSet()
        val returnIds = data.returns.map { it.id }.toSet()
        val productIds = data.products.map { it.id }.toSet()
        val supplierIds = data.suppliers.map { it.id }.toSet()
        val purchaseIds = data.purchases.map { it.id }.toSet()
        val shiftIds = data.shifts.map { it.id }.toSet()
        val heldCartIds = data.heldCarts.map { it.id }.toSet()
        if (data.saleItems.any { it.saleId !in saleIds }) {
            fail("بند فاتورة يشير إلى فاتورة غير موجودة")
        }
        if (data.returns.any { it.saleId !in saleIds }) {
            fail("مرتجع يشير إلى فاتورة غير موجودة")
        }
        if (data.returnItems.any { it.returnId !in returnIds }) {
            fail("بند مرتجع يشير إلى مرتجع غير موجود")
        }
        if (data.variants.any { it.productId !in productIds } ||
            data.addons.any { it.productId !in productIds }
        ) {
            fail("نوع أو إضافة يشير إلى منتج غير موجود")
        }
        if (data.purchases.any { it.supplierId !in supplierIds } ||
            data.supplierPayments.any { it.supplierId !in supplierIds }
        ) {
            fail("مشتريات أو دفعة تشير إلى مورد غير موجود")
        }
        if (data.purchaseItems.any { it.purchaseId !in purchaseIds }) {
            fail("بند مشتريات يشير إلى عملية شراء غير موجودة")
        }
        if (data.cashMovements.any { it.shiftId !in shiftIds }) {
            fail("حركة كاش تشير إلى وردية غير موجودة")
        }
        if (data.heldCartItems.any { it.heldCartId !in heldCartIds }) {
            fail("بند فاتورة معلقة يشير إلى فاتورة غير موجودة")
        }
        // Loyalty / expiry / stocktake sanity (v1.10.15).
        if (data.customers.any { it.loyaltyPoints < 0L }) {
            fail("نقاط ولاء سالبة في العملاء")
        }
        if (data.products.any {
                it.expiryDate != null && it.expiryDate <= 0L
            }
        ) {
            fail("تاريخ صلاحية غير صالح في المنتجات")
        }
        if (data.returns.any {
                it.loyaltyPointsDeducted < 0L ||
                    it.loyaltyPointsRestored < 0L
            }
        ) {
            fail("نقاط ولاء سالبة في المرتجعات")
        }
        if (data.stocktakeItems.any {
                it.expectedQty < 0 || it.countedQty < 0
            }
        ) {
            fail("كمية سالبة في بنود الجرد")
        }
        val stocktakeIds = data.stocktakes.map { it.id }.toSet()
        if (data.stocktakeItems.any { it.stocktakeId !in stocktakeIds }) {
            fail("بند جرد يشير إلى جلسة جرد غير موجودة")
        }
    }
}
