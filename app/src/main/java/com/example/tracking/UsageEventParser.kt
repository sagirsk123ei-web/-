package com.example.tracking

import com.example.data.local.UsageSessionEntity
import com.example.util.TimeFormatters

/**
 * Platform-independent representation of a UsageEvents.Event item for pure unit-testable parsing.
 */
data class RawUsageEvent(
    val packageName: String,
    val className: String?,
    val eventType: Int,
    val timestampMs: Long
)

data class ParsedSession(
    val packageName: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val isOngoing: Boolean
) {
    val durationMs: Long get() = (endTimeMs - startTimeMs).coerceAtLeast(0L)
}

/**
 * Reconstructs accurate, deduplicated foreground sessions from Android UsageEvents:
 * - Closes active sessions on ACTIVITY_PAUSED, matching ACTIVITY_STOPPED, switching to another app,
 *   SCREEN_NON_INTERACTIVE, KEYGUARD_SHOWN, and DEVICE_SHUTDOWN so screen-off time is never counted.
 * - Merges rapid intra-app Activity transitions within [INTRA_APP_MERGE_GAP_MS] so moving between
 *   screens inside the same app does not inflate app open counts.
 * - Splits cross-midnight sessions into clean local-day segments while charging the launch count
 *   only to the starting segment.
 */
object UsageEventParser {

    const val EVENT_ACTIVITY_RESUMED = 1       // MOVE_TO_FOREGROUND / ACTIVITY_RESUMED
    const val EVENT_ACTIVITY_PAUSED = 2        // MOVE_TO_BACKGROUND / ACTIVITY_PAUSED
    const val EVENT_SCREEN_NON_INTERACTIVE = 16
    const val EVENT_KEYGUARD_SHOWN = 17
    const val EVENT_ACTIVITY_STOPPED = 23
    const val EVENT_DEVICE_SHUTDOWN = 26
    const val EVENT_DEVICE_STARTUP = 27

    private const val MIN_SESSION_DURATION_MS = 500L
    private const val INTRA_APP_MERGE_GAP_MS = 1_500L
    private const val MAX_SINGLE_SESSION_MS = 8L * 60L * 60L * 1000L

    fun parseToDailySessions(
        events: List<RawUsageEvent>,
        nowMs: Long
    ): List<UsageSessionEntity> {
        val merged = parseSessions(events, nowMs)
        return splitAcrossMidnight(merged)
    }

    fun parseSessions(
        events: List<RawUsageEvent>,
        nowMs: Long
    ): List<ParsedSession> {
        if (events.isEmpty()) return emptyList()
        val ordered = events.sortedBy { it.timestampMs }

        var activePackage: String? = null
        var activeClass: String? = null
        var activeStartMs = 0L

        val rawSessions = mutableListOf<ParsedSession>()

        fun closeActive(endMs: Long, isOngoing: Boolean = false) {
            val pkg = activePackage ?: return
            val clampedEnd = endMs.coerceAtLeast(activeStartMs)
                .coerceAtMost(activeStartMs + MAX_SINGLE_SESSION_MS)
            val duration = clampedEnd - activeStartMs
            if (duration > 0L) {
                rawSessions.add(
                    ParsedSession(
                        packageName = pkg,
                        startTimeMs = activeStartMs,
                        endTimeMs = clampedEnd,
                        isOngoing = isOngoing
                    )
                )
            }
            activePackage = null
            activeClass = null
            activeStartMs = 0L
        }

        for (event in ordered) {
            val ts = event.timestampMs
            when (event.eventType) {
                EVENT_ACTIVITY_RESUMED -> {
                    if (event.packageName.isBlank()) continue
                    if (activePackage == event.packageName) {
                        // Staying inside the same app across an activity switch.
                        activeClass = event.className ?: activeClass
                    } else {
                        closeActive(ts)
                        activePackage = event.packageName
                        activeClass = event.className
                        activeStartMs = ts
                    }
                }

                EVENT_ACTIVITY_PAUSED -> {
                    if (activePackage == event.packageName &&
                        (activeClass == null || event.className == null || activeClass == event.className)
                    ) {
                        closeActive(ts)
                    }
                }

                EVENT_ACTIVITY_STOPPED -> {
                    if (activePackage == event.packageName &&
                        (activeClass != null && activeClass == event.className)
                    ) {
                        closeActive(ts)
                    }
                }

                EVENT_SCREEN_NON_INTERACTIVE,
                EVENT_KEYGUARD_SHOWN,
                EVENT_DEVICE_SHUTDOWN -> {
                    closeActive(ts)
                }

                EVENT_DEVICE_STARTUP -> {
                    // Abandon any dangling state predating a reboot.
                    activePackage = null
                    activeClass = null
                    activeStartMs = 0L
                }
            }
        }

        // Record currently active foreground session up to now if plausible (within 30 min of last resume/now).
        if (activePackage != null && nowMs > activeStartMs && (nowMs - activeStartMs) <= MAX_SINGLE_SESSION_MS) {
            closeActive(nowMs, isOngoing = true)
        }

        // Merge back-to-back segments for the same package caused by fast activity handoffs.
        val merged = mutableListOf<ParsedSession>()
        for (segment in rawSessions) {
            val prev = merged.lastOrNull()
            if (prev != null &&
                prev.packageName == segment.packageName &&
                segment.startTimeMs - prev.endTimeMs in 0L..INTRA_APP_MERGE_GAP_MS
            ) {
                merged[merged.lastIndex] = prev.copy(
                    endTimeMs = maxOf(prev.endTimeMs, segment.endTimeMs),
                    isOngoing = segment.isOngoing
                )
            } else {
                merged.add(segment)
            }
        }

        return merged.filter { it.durationMs >= MIN_SESSION_DURATION_MS }
    }

    fun splitAcrossMidnight(sessions: List<ParsedSession>): List<UsageSessionEntity> {
        val result = mutableListOf<UsageSessionEntity>()
        for (session in sessions) {
            var cursor = session.startTimeMs
            var isFirstSlice = true
            while (cursor < session.endTimeMs) {
                val nextMidnight = TimeFormatters.nextMidnightAfter(cursor)
                val sliceEnd = minOf(session.endTimeMs, nextMidnight)
                val sliceDuration = sliceEnd - cursor
                if (sliceDuration >= MIN_SESSION_DURATION_MS || (isFirstSlice && sliceDuration > 0L)) {
                    val dateKey = TimeFormatters.dateKeyForMillis(cursor)
                    result.add(
                        UsageSessionEntity(
                            sessionKey = "${session.packageName}_$cursor",
                            packageName = session.packageName,
                            dateKey = dateKey,
                            startTimeMs = cursor,
                            endTimeMs = sliceEnd,
                            durationMs = sliceDuration,
                            hourOfDay = TimeFormatters.hourOfDayForMillis(cursor),
                            countsAsLaunch = isFirstSlice,
                            isOngoing = session.isOngoing && sliceEnd == session.endTimeMs
                        )
                    )
                    isFirstSlice = false
                }
                cursor = sliceEnd
            }
        }
        return result
    }
}
