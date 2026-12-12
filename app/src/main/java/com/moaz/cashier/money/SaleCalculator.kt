package com.moaz.cashier.money

/**
 * Pure sale arithmetic in minor units. Kept free of Android/Room types so it
 * is covered by JVM unit tests (app/src/test). The repository and ViewModel
 * must use these functions instead of re-implementing the math inline.
 */
object SaleCalculator {

    /** One cart line total: unit price (minor) x quantity. */
    fun lineTotal(priceMinor: Long, quantity: Int): Long =
        priceMinor * quantity.toLong()

    /** Cart subtotal from (unitPriceMinor, quantity) pairs. */
    fun subtotal(lines: List<Pair<Long, Int>>): Long =
        lines.sumOf { (priceMinor, quantity) -> lineTotal(priceMinor, quantity) }

    /**
     * Sale total after discount. The discount is clamped to [0, subtotal]
     * so a total can never go negative.
     */
    fun total(subtotalMinor: Long, discountMinor: Long): Long =
        subtotalMinor - discountMinor.coerceIn(0L, subtotalMinor.coerceAtLeast(0L))

    /** Change to hand back to the customer (never negative). */
    fun change(paidMinor: Long, totalMinor: Long): Long =
        (paidMinor - totalMinor).coerceAtLeast(0L)

    /** Amount still owed on a sale (never negative). */
    fun remaining(totalMinor: Long, paidMinor: Long): Long =
        (totalMinor - paidMinor).coerceAtLeast(0L)

    /** Customer debt after recording a payment (never negative). */
    fun debtAfterPayment(debtMinor: Long, paymentMinor: Long): Long =
        (debtMinor - paymentMinor.coerceAtLeast(0L)).coerceAtLeast(0L)

    /** Gross profit from (priceMinor, costMinor, quantity) triples. */
    fun profit(lines: List<Triple<Long, Long, Int>>): Long =
        lines.sumOf { (priceMinor, costMinor, quantity) ->
            (priceMinor - costMinor) * quantity.toLong()
        }
}
