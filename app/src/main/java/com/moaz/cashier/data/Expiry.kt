package com.moaz.cashier.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Product expiry dates (v1.10.15).
 *
 * [Product.expiryDate] stores the expiry DAY as epoch millis at
 * 00:00 UTC, so the same value renders as the same calendar date on
 * every device and in backup/sync payloads regardless of timezone.
 * A product is expired only AFTER its expiry day has passed (the
 * expiry day itself is still sellable), and "expiring soon" means
 * the expiry day is today or within [EXPIRING_SOON_DAYS] days.
 *
 * Pure JVM logic (no Android, no java.time — minSdk is 24) so it is
 * unit-testable.
 */
object Expiry {

    /** Alert window: expiring today or within this many days. */
    const val EXPIRING_SOON_DAYS = 30L

    private const val DAY_MILLIS = 86_400_000L

    enum class Status { NONE, OK, EXPIRING_SOON, EXPIRED }

    /**
     * Parses a strict yyyy-MM-dd date into epoch millis at 00:00 UTC.
     * Returns null for blank or invalid input (including impossible
     * dates such as 2026-02-30 and years outside 2000..2100).
     * Arabic-Indic digits are accepted and normalized.
     */
    fun parse(text: String): Long? {
        val clean = text.trim().map { ch ->
            when (ch) {
                in '٠'..'٩' -> '0' + (ch - '٠')
                in '۰'..'۹' -> '0' + (ch - '۰')
                else -> ch
            }
        }.joinToString("")
        val match = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").matchEntire(clean)
            ?: return null
        val year = match.groupValues[1].toInt()
        val month = match.groupValues[2].toInt()
        val day = match.groupValues[3].toInt()
        if (year !in 2000..2100 || month !in 1..12 || day !in 1..31) {
            return null
        }
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        calendar.isLenient = false
        calendar.clear()
        calendar.set(year, month - 1, day, 0, 0, 0)
        val millis = try {
            calendar.timeInMillis
        } catch (e: IllegalArgumentException) {
            return null
        }
        // Round-trip check rejects overflow dates (e.g. Feb 30)
        // even on runtimes where lenient=false is not enforced.
        return if (format(millis) == clean) millis else null
    }

    /** Formats stored expiry millis back to yyyy-MM-dd (UTC). */
    fun format(expiryDate: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("UTC")
        return formatter.format(Date(expiryDate))
    }

    /** Epoch day (UTC) containing [millis]. */
    fun epochDay(millis: Long): Long = Math.floorDiv(millis, DAY_MILLIS)

    /**
     * Whole days from today (local calendar day of [nowMillis]) until
     * the expiry day. 0 = expires today, negative = already expired.
     * "Today" follows the device's local date, while the expiry day
     * itself is the stored UTC calendar date.
     */
    fun daysUntil(expiryDate: Long, nowMillis: Long): Long {
        val local = Calendar.getInstance()
        local.timeInMillis = nowMillis
        val todayUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        todayUtc.clear()
        todayUtc.set(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH),
            0, 0, 0
        )
        return epochDay(expiryDate) - epochDay(todayUtc.timeInMillis)
    }

    fun status(expiryDate: Long?, nowMillis: Long): Status {
        if (expiryDate == null) return Status.NONE
        val days = daysUntil(expiryDate, nowMillis)
        return when {
            days < 0L -> Status.EXPIRED
            days <= EXPIRING_SOON_DAYS -> Status.EXPIRING_SOON
            else -> Status.OK
        }
    }

    fun isExpired(expiryDate: Long?, nowMillis: Long): Boolean =
        status(expiryDate, nowMillis) == Status.EXPIRED

    fun isExpiringSoon(expiryDate: Long?, nowMillis: Long): Boolean =
        status(expiryDate, nowMillis) == Status.EXPIRING_SOON

    /** True when the product needs an expiry alert (soon or expired). */
    fun needsAlert(expiryDate: Long?, nowMillis: Long): Boolean {
        val status = status(expiryDate, nowMillis)
        return status == Status.EXPIRED || status == Status.EXPIRING_SOON
    }
}
