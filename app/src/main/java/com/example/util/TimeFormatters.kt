package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

/**
 * Thread-safe date, clock, and duration formatting utilities compatible with API 24+.
 */
object TimeFormatters {

    private val dateKeyFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    private val shortDayLabelFormat = ThreadLocal.withInitial {
        SimpleDateFormat("EEE", Locale.getDefault())
    }

    private val monthDayFormat = ThreadLocal.withInitial {
        SimpleDateFormat("MMM d", Locale.getDefault())
    }

    private val fullDateFormat = ThreadLocal.withInitial {
        SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
    }

    private val mediumDateFormat = ThreadLocal.withInitial {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    }

    private val clockTimeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("h:mm a", Locale.getDefault())
    }

    private val clockTimeWithSecondsFormat = ThreadLocal.withInitial {
        SimpleDateFormat("h:mm:ss a", Locale.getDefault())
    }

    private val dateTimeShortFormat = ThreadLocal.withInitial {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    }

    private val exportFileStampFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
    }

    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String = dateKeyForMillis(nowMs)

    fun dateKeyForMillis(timeMs: Long): String {
        return requireNotNull(dateKeyFormat.get()).format(Date(timeMs))
    }

    fun dateKeyDaysAgo(daysAgo: Int, nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return dateKeyForMillis(cal.timeInMillis)
    }

    fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        val start = dayBoundsForKey(dateKey).first
        val cal = Calendar.getInstance().apply {
            timeInMillis = start
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        return dateKeyForMillis(cal.timeInMillis)
    }

    fun dayBoundsForKey(dateKey: String): Pair<Long, Long> {
        val parsed = runCatching { requireNotNull(dateKeyFormat.get()).parse(dateKey) }.getOrNull()
        val cal = Calendar.getInstance().apply {
            timeInMillis = parsed?.time ?: System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val end = cal.timeInMillis
        return start to end
    }

    fun dateKeysEndingAt(endDateKey: String, count: Int): List<String> {
        if (count <= 0) return emptyList()
        return (count - 1 downTo 0).map { offset -> shiftDateKey(endDateKey, -offset) }
    }

    fun hourOfDayForMillis(timeMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMs }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun nextMidnightAfter(timeMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun nextHourAfter(timeMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.HOUR_OF_DAY, 1)
        }
        return cal.timeInMillis
    }

    fun formatDurationHoursMinutes(durationMs: Long): String {
        val safeMs = max(0L, durationMs)
        if (safeMs == 0L) return "0m"
        val totalSeconds = safeMs / 1000L
        if (totalSeconds < 60L) return "${totalSeconds}s"
        val totalMinutes = totalSeconds / 60L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours == 0L -> "${minutes}m"
            minutes == 0L -> "${hours}h"
            else -> "${hours}h ${minutes}m"
        }
    }

    fun formatDurationDetailed(durationMs: Long): String {
        val safeMs = max(0L, durationMs)
        if (safeMs == 0L) return "0s"
        val totalSeconds = safeMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> "${hours}h ${minutes}m"
            minutes > 0L && seconds > 0L -> "${minutes}m ${seconds}s"
            minutes > 0L -> "${minutes}m"
            else -> "${seconds}s"
        }
    }

    fun formatGoalHours(goalMinutes: Int): String {
        val h = goalMinutes / 60
        val m = goalMinutes % 60
        return if (m == 0) "${h}h" else "${h}h ${m}m"
    }

    fun formatClockTime(timeMs: Long?): String {
        if (timeMs == null || timeMs <= 0L) return "—"
        return requireNotNull(clockTimeFormat.get()).format(Date(timeMs))
    }

    fun formatClockTimePrecise(timeMs: Long?): String {
        if (timeMs == null || timeMs <= 0L) return "—"
        return requireNotNull(clockTimeWithSecondsFormat.get()).format(Date(timeMs))
    }

    fun formatDateTimeShort(timeMs: Long?): String {
        if (timeMs == null || timeMs <= 0L) return "Never"
        return requireNotNull(dateTimeShortFormat.get()).format(Date(timeMs))
    }

    fun formatFullDate(dateKey: String): String {
        val ms = dayBoundsForKey(dateKey).first
        return requireNotNull(fullDateFormat.get()).format(Date(ms))
    }

    fun formatMediumDate(timeMs: Long?): String {
        if (timeMs == null || timeMs <= 0L) return "—"
        return requireNotNull(mediumDateFormat.get()).format(Date(timeMs))
    }

    fun formatShortDayLabel(dateKey: String): String {
        val ms = dayBoundsForKey(dateKey).first
        return requireNotNull(shortDayLabelFormat.get()).format(Date(ms))
    }

    fun formatMonthDay(dateKey: String): String {
        val ms = dayBoundsForKey(dateKey).first
        return requireNotNull(monthDayFormat.get()).format(Date(ms))
    }

    fun formatHourShort(hour: Int): String {
        val normalized = ((hour % 24) + 24) % 24
        return when (normalized) {
            0 -> "12a"
            12 -> "12p"
            in 1..11 -> "${normalized}a"
            else -> "${normalized - 12}p"
        }
    }

    fun formatHourBand(hour: Int): String {
        val start = String.format(Locale.US, "%02d:00", hour.coerceIn(0, 23))
        val end = String.format(Locale.US, "%02d:59", hour.coerceIn(0, 23))
        return "$start – $end"
    }

    fun formatOpensLabel(count: Int, estimated: Boolean = false): String {
        val prefix = if (estimated && count > 0) "~" else ""
        val noun = if (count == 1) "open" else "opens"
        return "$prefix$count $noun"
    }

    fun exportFileName(nowMs: Long = System.currentTimeMillis()): String {
        val stamp = requireNotNull(exportFileStampFormat.get()).format(Date(nowMs))
        return "danzzy_usage_$stamp.csv"
    }

    fun utcPickerMillisToLocalDateKey(utcMillis: Long): String {
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        val localCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return dateKeyForMillis(localCal.timeInMillis)
    }

    fun localDateKeyToUtcPickerMillis(dateKey: String): Long {
        val localStart = dayBoundsForKey(dateKey).first
        val localCal = Calendar.getInstance().apply { timeInMillis = localStart }
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, localCal.get(Calendar.YEAR))
            set(Calendar.MONTH, localCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis
    }
}
