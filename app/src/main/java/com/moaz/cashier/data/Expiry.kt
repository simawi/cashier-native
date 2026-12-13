package com.moaz.cashier.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Product expiry dates (v1.10.15; day-month-year display v1.10.19).
 *
 * [Product.expiryDate] stores the expiry DAY as epoch millis at
 * 00:00 UTC, so the same value renders as the same calendar date on
 * every device and in backup/sync payloads regardless of timezone.
 * Storage is unchanged: only input/display use dd-MM-yyyy
 * (e.g. 31-12-2026); legacy ISO yyyy-MM-dd text is still accepted
 * by [parse] so anything typed or imported in the old format keeps
 * working, and it is re-displayed in day-month-year order.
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
     * Parses an expiry date into epoch millis at 00:00 UTC.
     *
     * Primary format (v1.10.19) is day-month-year: dd-MM-yyyy, e.g.
     * 31-12-2026 (single-digit day/month also accepted). The legacy
     * ISO order yyyy-MM-dd is still accepted for backward
     * compatibility; the two are told apart by which part has four
     * digits, so there is no ambiguity. Returns null for blank or
     * invalid input (including impossible dates such as 30-02-2026
     * and years outside 2000..2100). Arabic-Indic digits are
     * accepted and normalized.
     */
    fun parse(text: String): Long? {
        val clean = text.trim().map { ch ->
            when (ch) {
                in '٠'..'٩' -> '0' + (ch - '٠')
                in '۰'..'۹' -> '0' + (ch - '۰')
                else -> ch
            }
        }.joinToString("")
        val dayFirst = Regex("""^(\d{1,2})-(\d{1,2})-(\d{4})$""")
            .matchEntire(clean)
        val yearFirst = if (dayFirst == null) {
            Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""")
                .matchEntire(clean)
        } else {
            null
        }
        val (day, month, year) = when {
            dayFirst != null -> Triple(
                dayFirst.groupValues[1].toInt(),
                dayFirst.groupValues[2].toInt(),
                dayFirst.groupValues[3].toInt()
            )
            yearFirst != null -> Triple(
                yearFirst.groupValues[3].toInt(),
                yearFirst.groupValues[2].toInt(),
                yearFirst.groupValues[1].toInt()
            )
            else -> return null
        }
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
        // Locale.US: default-locale digits could be Arabic-Indic.
        val canonical = String.format(
            Locale.US, "%02d-%02d-%04d", day, month, year
        )
        return if (format(millis) == canonical) millis else null
    }

    /** Formats stored expiry millis as dd-MM-yyyy (UTC), e.g. 31-12-2026. */
    fun format(expiryDate: Long): String {
        val formatter = SimpleDateFormat("dd-MM-yyyy", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("UTC")
        return formatter.format(Date(expiryDate))
    }

    /**
     * UTC-midnight millis of the local calendar day containing
     * [nowMillis] — the same representation as a stored expiry day,
     * so it can seed the Material date picker (which works in UTC
     * millis) with "today" as the user sees it.
     */
    fun todayUtcMillis(nowMillis: Long): Long {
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
        return todayUtc.timeInMillis
    }

    /** Epoch day (UTC) containing [millis]. */
    fun epochDay(millis: Long): Long = Math.floorDiv(millis, DAY_MILLIS)

    /**
     * Whole days from today (local calendar day of [nowMillis]) until
     * the expiry day. 0 = expires today, negative = already expired.
     * "Today" follows the device's local date, while the expiry day
     * itself is the stored UTC calendar date.
     */
    fun daysUntil(expiryDate: Long, nowMillis: Long): Long =
        epochDay(expiryDate) - epochDay(todayUtcMillis(nowMillis))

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
