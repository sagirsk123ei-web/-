package com.example

import com.example.tracking.RawUsageEvent
import com.example.tracking.UsageEventParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class UsageEventParserTest {

    @Test
    fun mergesRapidIntraAppActivitySwitchesIntoSingleLaunch() {
        val base = 1_700_000_000_000L
        val events = listOf(
            RawUsageEvent("com.game.alpha", "MainActivity", UsageEventParser.EVENT_ACTIVITY_RESUMED, base),
            RawUsageEvent("com.game.alpha", "MainActivity", UsageEventParser.EVENT_ACTIVITY_PAUSED, base + 30_000L),
            RawUsageEvent("com.game.alpha", "MatchActivity", UsageEventParser.EVENT_ACTIVITY_RESUMED, base + 30_400L),
            RawUsageEvent("com.game.alpha", "MatchActivity", UsageEventParser.EVENT_ACTIVITY_PAUSED, base + 90_400L)
        )

        val sessions = UsageEventParser.parseSessions(events, nowMs = base + 120_000L)
        assertEquals(1, sessions.size)
        assertEquals("com.game.alpha", sessions[0].packageName)
        assertEquals(90_400L, sessions[0].durationMs)
    }

    @Test
    fun closesActiveSessionOnScreenOffAndAppSwitch() {
        val base = 1_700_000_000_000L
        val events = listOf(
            RawUsageEvent("com.app.one", "A", UsageEventParser.EVENT_ACTIVITY_RESUMED, base),
            // Implicit switch straight to app two without pause for app one
            RawUsageEvent("com.app.two", "B", UsageEventParser.EVENT_ACTIVITY_RESUMED, base + 20_000L),
            RawUsageEvent("android", null, UsageEventParser.EVENT_SCREEN_NON_INTERACTIVE, base + 55_000L)
        )

        val sessions = UsageEventParser.parseSessions(events, nowMs = base + 500_000L)
        assertEquals(2, sessions.size)
        assertEquals("com.app.one", sessions[0].packageName)
        assertEquals(20_000L, sessions[0].durationMs)
        assertEquals("com.app.two", sessions[1].packageName)
        assertEquals(35_000L, sessions[1].durationMs)
        assertFalse(sessions[1].isOngoing)
    }

    @Test
    fun splitsCrossMidnightSessionAcrossTwoLocalDates() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 10, 23, 50, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        val end = start + 25L * 60L * 1000L // 00:15 next day

        val events = listOf(
            RawUsageEvent("com.media.player", "Player", UsageEventParser.EVENT_ACTIVITY_RESUMED, start),
            RawUsageEvent("com.media.player", "Player", UsageEventParser.EVENT_ACTIVITY_PAUSED, end)
        )

        val slices = UsageEventParser.parseToDailySessions(events, nowMs = end + 1_000L)
        assertEquals(2, slices.size)
        assertEquals("2026-12-10", slices[0].dateKey)
        assertEquals(10L * 60L * 1000L, slices[0].durationMs)
        assertTrue(slices[0].countsAsLaunch)
        assertEquals("2026-12-11", slices[1].dateKey)
        assertEquals(15L * 60L * 1000L, slices[1].durationMs)
        assertFalse(slices[1].countsAsLaunch)
    }

    @Test
    fun dropsDanglingSessionWhenDeviceStartupOccurs() {
        val base = 1_700_000_000_000L
        val events = listOf(
            RawUsageEvent("com.app.stale", "Main", UsageEventParser.EVENT_ACTIVITY_RESUMED, base),
            RawUsageEvent("android", null, UsageEventParser.EVENT_DEVICE_STARTUP, base + 3_600_000L),
            RawUsageEvent("com.app.fresh", "Main", UsageEventParser.EVENT_ACTIVITY_RESUMED, base + 3_610_000L),
            RawUsageEvent("com.app.fresh", "Main", UsageEventParser.EVENT_ACTIVITY_PAUSED, base + 3_640_000L)
        )

        val sessions = UsageEventParser.parseSessions(events, nowMs = base + 3_700_000L)
        assertEquals(1, sessions.size)
        assertEquals("com.app.fresh", sessions[0].packageName)
        assertEquals(30_000L, sessions[0].durationMs)
    }
}
