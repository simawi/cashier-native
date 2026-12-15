package com.moaz.cashier.money

/**
 * Pure sale arithmetic in minor units. Kept free of Android/Room types so it
 * is covered by JVM unit tests (app/src/test). The repository and ViewModel
 * must use these functions instead of re-implementing the math inline.
 */
object SaleCalculator {

    // Exact arithmetic with saturation: absurd inputs (a price or
    // quantity typed with too many digits) must never wrap around
    // into a small or negative total that could be sold/charged.
    private fun saturate(value: java.math.BigDecimal): Long = try {
        value.longValueExact()
    } catch (e: ArithmeticException) {
        if (value.signum() < 0) Long.MIN_VALUE else Long.MAX_VALUE
    }

    private fun addSaturating(a: Long, b: Long): Long = try {
        Math.addExact(a, b)
    } catch (e: ArithmeticException) {
        if ((a xor b) < 0L) a else if (a < 0L) Long.MIN_VALUE else Long.MAX_VALUE
    }

    private fun subtractSaturating(a: Long, b: Long): Long = try {
        Math.subtractExact(a, b)
    } catch (e: ArithmeticException) {
        if (a < 0L) Long.MIN_VALUE else Long.MAX_VALUE
    }

    /** One cart line total: unit price (minor) x quantity. */
    fun lineTotal(priceMinor: Long, quantity: Int): Long = saturate(
        java.math.BigDecimal(priceMinor)
            .multiply(java.math.BigDecimal(quantity.toLong()))
    )

    /** Cart subtotal from (unitPriceMinor, quantity) pairs. */
    fun subtotal(lines: List<Pair<Long, Int>>): Long =
        lines.fold(0L) { acc, (priceMinor, quantity) ->
            addSaturating(acc, lineTotal(priceMinor, quantity))
        }

    /**
     * Sale total after discount. The discount is clamped to [0, subtotal]
     * so a total can never go negative.
     */
    fun total(subtotalMinor: Long, discountMinor: Long): Long =
        subtractSaturating(
            subtotalMinor,
            discountMinor.coerceIn(0L, subtotalMinor.coerceAtLeast(0L))
        )

    /** Change to hand back to the customer (never negative). */
    fun change(paidMinor: Long, totalMinor: Long): Long =
        subtractSaturating(paidMinor, totalMinor).coerceAtLeast(0L)

    /** Amount still owed on a sale (never negative). */
    fun remaining(totalMinor: Long, paidMinor: Long): Long =
        subtractSaturating(totalMinor, paidMinor).coerceAtLeast(0L)

    /** Customer debt after recording a payment (never negative). */
    fun debtAfterPayment(debtMinor: Long, paymentMinor: Long): Long =
        subtractSaturating(debtMinor, paymentMinor.coerceAtLeast(0L))
            .coerceAtLeast(0L)

    /**
     * Signed customer balance: positive = debt owed by the
     * customer, negative = credit balance in the customer's
     * favour (advance / overpayment), zero = settled.
     */
    fun signedDebt(debtMinor: Long, paymentMinor: Long): Long =
        subtractSaturating(debtMinor, paymentMinor.coerceAtLeast(0L))

    /** Gross profit from (priceMinor, costMinor, quantity) triples. */
    fun profit(lines: List<Triple<Long, Long, Int>>): Long =
        lines.fold(0L) { acc, (priceMinor, costMinor, quantity) ->
            addSaturating(
                acc,
                saturate(
                    java.math.BigDecimal(
                        subtractSaturating(priceMinor, costMinor)
                    ).multiply(java.math.BigDecimal(quantity.toLong()))
                )
            )
        }

    /**
     * The part of [grossMinor] (a pre-discount amount, e.g. returned
     * goods at list price) that was actually paid on a sale whose
     * [subtotalMinor] was discounted to [totalMinor]:
     * gross * total / subtotal, rounded half-up. With no discount this
     * is the gross amount; a 100%-discounted sale refunds 0.
     */
    fun proportionalAmount(
        grossMinor: Long,
        totalMinor: Long,
        subtotalMinor: Long
    ): Long {
        if (grossMinor <= 0L || totalMinor <= 0L) return 0L
        if (subtotalMinor <= 0L) return grossMinor
        if (totalMinor >= subtotalMinor) return grossMinor
        // BigDecimal: gross * total can overflow a Long on huge sales.
        return java.math.BigDecimal(grossMinor)
            .multiply(java.math.BigDecimal(totalMinor))
            .divide(
                java.math.BigDecimal(subtotalMinor), 0,
                java.math.RoundingMode.HALF_UP
            )
            .let {
                try {
                    it.longValueExact()
                } catch (e: ArithmeticException) {
                    Long.MAX_VALUE
                }
            }
    }

    /**
     * Discount a promo code grants on [subtotalMinor] after a manual
     * discount of [manualDiscountMinor]. Percent promos store
     * [value] as percent x100 (10% = 1000); fixed promos store minor
     * units. Capped so manual + promo never exceed the subtotal.
     * Unknown types grant 0.
     */
    fun promoDiscount(
        type: String,
        value: Long,
        subtotalMinor: Long,
        manualDiscountMinor: Long
    ): Long {
        if (subtotalMinor <= 0L || value <= 0L) return 0L
        val raw = when (type) {
            "percent" -> java.math.BigDecimal(subtotalMinor)
                .multiply(java.math.BigDecimal(value))
                .divide(
                    java.math.BigDecimal(10000L), 0,
                    java.math.RoundingMode.HALF_UP
                )
                .let {
                    try {
                        it.longValueExact()
                    } catch (e: ArithmeticException) {
                        Long.MAX_VALUE
                    }
                }
            "fixed" -> value
            else -> 0L
        }
        val manual = manualDiscountMinor.coerceIn(0L, subtotalMinor)
        return raw.coerceIn(0L, subtotalMinor - manual)
    }
}
