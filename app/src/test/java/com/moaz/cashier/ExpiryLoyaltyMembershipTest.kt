package com.moaz.cashier

import com.moaz.cashier.auth.ShopInvite
import com.moaz.cashier.auth.ShopMembership
import com.moaz.cashier.auth.ShopMemberships
import com.moaz.cashier.data.Expiry
import com.moaz.cashier.data.LoyaltyMath
import com.moaz.cashier.data.LoyaltySettings
import com.moaz.cashier.data.Roles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** JVM tests for v1.10.15 pure logic: expiry, loyalty, membership. */
class ExpiryLoyaltyMembershipTest {

    // ---- Expiry ----

    @Test
    fun expiry_parseValidAndRoundTrip() {
        // v1.10.19: day-month-year is the input/display format.
        val millis = Expiry.parse("31-12-2026")
        assertTrue(millis != null)
        assertEquals("31-12-2026", Expiry.format(millis!!))
        // Arabic-Indic digits are normalized.
        assertEquals(millis, Expiry.parse("٣١-١٢-٢٠٢٦"))
        // Single-digit day/month accepted, displayed padded.
        assertEquals(
            "05-01-2027",
            Expiry.format(Expiry.parse("5-1-2027")!!)
        )
        // Legacy ISO yyyy-MM-dd still parses to the same stored day
        // (storage is epoch millis, unchanged) and re-displays DMY.
        assertEquals(millis, Expiry.parse("2026-12-31"))
        assertEquals(millis, Expiry.parse("٢٠٢٦-١٢-٣١"))
    }

    @Test
    fun expiry_parseRejectsInvalid() {
        assertNull(Expiry.parse(""))
        assertNull(Expiry.parse("30-02-2026"))
        assertNull(Expiry.parse("31-13-2026"))
        assertNull(Expiry.parse("31-12-1999"))
        assertNull(Expiry.parse("31/12/2026"))
        assertNull(Expiry.parse("2026-02-30"))
        assertNull(Expiry.parse("2026-13-01"))
        assertNull(Expiry.parse("1999-12-31"))
        assertNull(Expiry.parse("2026/12/31"))
    }

    @Test
    fun expiry_statusBoundaries() {
        val today = Expiry.parse("13-12-2026")!!
        // "Now" on the expiry day itself (midday UTC-ish; daysUntil
        // uses the local calendar day of now, so use the stored
        // midnight + 12h and a same-day expiry).
        val now = today + 12L * 60 * 60 * 1000
        assertEquals(
            Expiry.Status.EXPIRING_SOON,
            Expiry.status(today, now)
        )
        assertEquals(
            Expiry.Status.EXPIRED,
            Expiry.status(Expiry.parse("12-12-2026"), now)
        )
        assertEquals(
            Expiry.Status.EXPIRING_SOON,
            Expiry.status(Expiry.parse("12-01-2027"), now)
        )
        assertEquals(
            Expiry.Status.OK,
            Expiry.status(Expiry.parse("13-01-2027"), now)
        )
        assertEquals(Expiry.Status.NONE, Expiry.status(null, now))
        assertTrue(Expiry.needsAlert(today, now))
        assertFalse(
            Expiry.needsAlert(Expiry.parse("01-06-2027"), now)
        )
        // Picker seed: local today as UTC-midnight millis, and the
        // stored day round-trips through format/parse.
        val seed = Expiry.todayUtcMillis(now)
        assertEquals(seed, Expiry.parse(Expiry.format(seed)))
        assertEquals(0L, seed % 86_400_000L)
    }

    // ---- Loyalty ----

    private val loyalty = LoyaltySettings(
        enabled = true,
        earnAmountMinor = 10_000L, // 100.00
        earnPoints = 1L,
        pointValueMinor = 100L // 1.00 per point
    )

    @Test
    fun loyalty_earnProportionalFloor() {
        assertEquals(0L, LoyaltyMath.earnedPoints(loyalty, 9_999L))
        assertEquals(1L, LoyaltyMath.earnedPoints(loyalty, 10_000L))
        assertEquals(2L, LoyaltyMath.earnedPoints(loyalty, 25_000L))
        assertEquals(
            0L,
            LoyaltyMath.earnedPoints(
                loyalty.copy(enabled = false), 100_000L
            )
        )
    }

    @Test
    fun loyalty_redeemCappedByBalanceAndDue() {
        // Balance caps.
        assertEquals(
            5L, LoyaltyMath.maxRedeemablePoints(loyalty, 5L, 100_000L)
        )
        // Due caps (ceil to cover): 250 minor needs 3 points of 100.
        assertEquals(
            3L, LoyaltyMath.maxRedeemablePoints(loyalty, 50L, 250L)
        )
        // Discount itself never exceeds the due amount.
        assertEquals(
            250L, LoyaltyMath.redeemDiscountMinor(loyalty, 3L, 250L)
        )
        assertEquals(
            0L, LoyaltyMath.redeemDiscountMinor(loyalty, 0L, 250L)
        )
    }

    @Test
    fun loyalty_returnAdjustmentCumulativeExact() {
        // 10 points on a 1000 sale; return 300 then the rest.
        val first = LoyaltyMath.proportionalAdjustment(
            originalPoints = 10L,
            saleTotalMinor = 1_000L,
            cumulativeReturnedMinor = 300L,
            alreadyAdjusted = 0L
        )
        assertEquals(3L, first)
        val second = LoyaltyMath.proportionalAdjustment(
            originalPoints = 10L,
            saleTotalMinor = 1_000L,
            cumulativeReturnedMinor = 1_000L,
            alreadyAdjusted = first
        )
        assertEquals(7L, second)
        // Already over-adjusted never throws or goes negative.
        assertEquals(
            0L,
            LoyaltyMath.proportionalAdjustment(10L, 1_000L, 1_000L, 99L)
        )
    }

    // ---- Membership ----

    @Test
    fun membership_emailNormalization() {
        assertEquals(
            "a@b.com", ShopMemberships.normalizeEmail("  A@B.com ")
        )
        assertEquals("", ShopMemberships.normalizeEmail("not-an-email"))
        assertEquals("", ShopMemberships.normalizeEmail("a@b"))
        assertEquals("", ShopMemberships.normalizeEmail("a/b@c.com"))
    }

    @Test
    fun membership_claimAndValidity() {
        val invite = ShopInvite(
            email = "emp@shop.com",
            ownerUid = "manager-uid",
            role = Roles.EMPLOYEE,
            name = "Emp",
            active = true
        )
        val claimed = ShopMemberships.claim(
            invite, "emp-uid", "EMP@shop.com"
        )
        assertEquals("manager-uid", claimed.ownerUid)
        assertEquals(Roles.EMPLOYEE, claimed.role)
        assertEquals("emp@shop.com", claimed.email)
        assertTrue(claimed.isValid)
        // A manager membership must own itself.
        assertFalse(
            ShopMembership(
                uid = "x", ownerUid = "y", role = Roles.MANAGER,
                name = "X", email = "x@shop.com", active = true
            ).isValid
        )
        assertTrue(
            ShopMembership(
                uid = "x", ownerUid = "x", role = Roles.MANAGER,
                name = "X", email = "x@shop.com", active = true
            ).isValid
        )
        // Invites never grant manager.
        assertFalse(invite.copy(role = Roles.MANAGER).isValid)
    }
}
