package com.moaz.cashier.data

/**
 * Customer loyalty points (v1.10.15).
 *
 * The manager configures three numbers in Settings:
 *  - earn rule: [LoyaltySettings.earnPoints] points for every
 *    [LoyaltySettings.earnAmountMinor] of sale total (proportional,
 *    rounded down — a sale below the amount earns nothing);
 *  - redemption value: one point is worth
 *    [LoyaltySettings.pointValueMinor] minor units of discount.
 *
 * Points are earned on the final sale total (after manual, promo
 * and loyalty discounts) when the sale has a customer, redeemed at
 * checkout as a discount capped by the customer's balance and by
 * the amount still due, and clawed back proportionally on returns
 * (redeemed points are given back proportionally too). Balances
 * never go negative.
 *
 * Pure JVM logic so it is unit-testable; all money is Long minor
 * units, all points are Long counts.
 */
data class LoyaltySettings(
    val enabled: Boolean = false,
    /** Sale-total amount (minor units) that earns [earnPoints]. */
    val earnAmountMinor: Long = 0L,
    /** Points earned per [earnAmountMinor] of sale total. */
    val earnPoints: Long = 0L,
    /** Discount value of one point, in minor units. */
    val pointValueMinor: Long = 0L
) {
    /** True when points can be earned (enabled + valid earn rule). */
    val canEarn: Boolean
        get() = enabled && earnAmountMinor > 0L && earnPoints > 0L

    /** True when points can be redeemed (enabled + valid value). */
    val canRedeem: Boolean
        get() = enabled && pointValueMinor > 0L

    companion object {
        /** Parses the settings-table map; missing/invalid = disabled. */
        fun fromSettings(settings: Map<String, String>): LoyaltySettings =
            LoyaltySettings(
                enabled = settings[SettingKeys.LOYALTY_ENABLED] == "1",
                earnAmountMinor =
                    settings[SettingKeys.LOYALTY_EARN_AMOUNT_MINOR]
                        ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                earnPoints =
                    settings[SettingKeys.LOYALTY_EARN_POINTS]
                        ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                pointValueMinor =
                    settings[SettingKeys.LOYALTY_POINT_VALUE_MINOR]
                        ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            )
    }
}

object LoyaltyMath {

    /**
     * Points earned by a sale whose final total is [totalMinor]:
     * proportional to the earn rule, rounded down. Overflow-safe
     * for realistic shop amounts (splits the multiplication).
     */
    fun earnedPoints(settings: LoyaltySettings, totalMinor: Long): Long {
        if (!settings.canEarn || totalMinor <= 0L) return 0L
        // BigDecimal: total * earnPoints can overflow a Long for
        // absurd settings/amounts; saturate instead of wrapping.
        val exact = java.math.BigDecimal(totalMinor)
            .multiply(java.math.BigDecimal(settings.earnPoints))
            .divide(
                java.math.BigDecimal(settings.earnAmountMinor), 0,
                java.math.RoundingMode.FLOOR
            )
        return try {
            exact.longValueExact()
        } catch (e: ArithmeticException) {
            Long.MAX_VALUE
        }
    }

    /**
     * Most points that may be redeemed against [dueMinor] (the total
     * before the loyalty discount): capped by [balance] and by the
     * points needed to cover the amount due. The last point may
     * over-cover by less than one point's value; the discount itself
     * is capped at [dueMinor] by [redeemDiscountMinor].
     */
    fun maxRedeemablePoints(
        settings: LoyaltySettings,
        balance: Long,
        dueMinor: Long
    ): Long {
        if (!settings.canRedeem || balance <= 0L || dueMinor <= 0L) {
            return 0L
        }
        val neededToCover =
            (dueMinor + settings.pointValueMinor - 1L) /
                settings.pointValueMinor
        return minOf(balance, neededToCover)
    }

    /** Discount granted for redeeming [points], capped at [dueMinor]. */
    fun redeemDiscountMinor(
        settings: LoyaltySettings,
        points: Long,
        dueMinor: Long
    ): Long {
        if (!settings.canRedeem || points <= 0L || dueMinor <= 0L) {
            return 0L
        }
        // Cap before multiplying so huge point counts cannot overflow.
        val cappedPoints = minOf(
            points,
            dueMinor / settings.pointValueMinor + 1L
        )
        return minOf(cappedPoints * settings.pointValueMinor, dueMinor)
    }

    /**
     * Points to claw back (or give back) when returns so far cover
     * [cumulativeReturnedMinor] of a sale totalling [saleTotalMinor]
     * that originally moved [originalPoints] points, given
     * [alreadyAdjusted] points were adjusted by earlier returns.
     * Proportional with cumulative rounding, so returning the whole
     * sale always adjusts exactly [originalPoints] in total.
     */
    fun proportionalAdjustment(
        originalPoints: Long,
        saleTotalMinor: Long,
        cumulativeReturnedMinor: Long,
        alreadyAdjusted: Long
    ): Long = proportionalAdjustmentByShare(
        originalPoints = originalPoints,
        cumulativeNumerator = cumulativeReturnedMinor,
        denominator = saleTotalMinor,
        alreadyAdjusted = alreadyAdjusted
    )

    /**
     * Same cumulative proportional adjustment, but the returned
     * share is [cumulativeNumerator] / [denominator] in any unit:
     * returned value over sale total normally, or — for a
     * zero-total sale (100% discount / points covered it all),
     * where the money share is 0/0 — returned gross value over
     * the sale subtotal, or returned quantity over sold quantity
     * when even the subtotal is zero. Returning everything
     * (numerator >= denominator) adjusts exactly [originalPoints]
     * in total across all partial returns, never twice: earlier
     * adjustments are subtracted via [alreadyAdjusted].
     */
    fun proportionalAdjustmentByShare(
        originalPoints: Long,
        cumulativeNumerator: Long,
        denominator: Long,
        alreadyAdjusted: Long
    ): Long {
        if (originalPoints <= 0L || denominator <= 0L ||
            cumulativeNumerator <= 0L
        ) {
            return 0L
        }
        val already = alreadyAdjusted.coerceAtLeast(0L)
        val remaining = (originalPoints - already).coerceAtLeast(0L)
        if (remaining == 0L) return 0L
        val targetTotal = if (cumulativeNumerator >= denominator) {
            originalPoints
        } else {
            // BigDecimal: originalPoints * numerator can overflow.
            val exact = java.math.BigDecimal(originalPoints)
                .multiply(java.math.BigDecimal(cumulativeNumerator))
                .divide(
                    java.math.BigDecimal(denominator), 0,
                    java.math.RoundingMode.FLOOR
                )
            try {
                exact.longValueExact()
            } catch (e: ArithmeticException) {
                originalPoints
            }
        }
        return (targetTotal - already).coerceIn(0L, remaining)
    }
}
