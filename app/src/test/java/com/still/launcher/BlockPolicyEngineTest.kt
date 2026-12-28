package com.still.launcher

import com.still.launcher.data.AppRule
import com.still.launcher.data.BlockReason
import com.still.launcher.data.DowntimeSchedule
import com.still.launcher.data.FocusSession
import com.still.launcher.data.LaunchDecision
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.util.BlockPolicyEngine
import com.still.launcher.util.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class BlockPolicyEngineTest {

    private val ownPkg = "com.still.launcher"
    private val socialPkg = "com.example.social"
    private val utc = ZoneId.of("UTC")

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(utc).toInstant().toEpochMilli()

    @Test
    fun alwaysSafePackagesBypassBlocks() {
        val prefs = LauncherPreferences(
            strictMode = true,
            focusSession = FocusSession(
                label = "Strict Focus",
                startEpochMillis = epoch(2026, 12, 27, 13, 0),
                endEpochMillis = epoch(2026, 12, 27, 16, 0),
                strictLock = true
            ),
            rules = mapOf(
                "com.android.dialer" to AppRule("com.android.dialer", isBlocked = true),
                "com.google.android.apps.nexuslauncher" to AppRule("com.google.android.apps.nexuslauncher", isBlocked = true),
                "com.sec.android.app.launcher" to AppRule("com.sec.android.app.launcher", isBlocked = true),
                ownPkg to AppRule(ownPkg, isBlocked = true)
            )
        )
        val now = epoch(2026, 12, 27, 14, 0)
        assertEquals(
            LaunchDecision.Allow,
            BlockPolicyEngine.evaluate("com.android.dialer", "Phone", prefs, 999_999, 10, now, ownPkg, zoneId = utc)
        )
        assertEquals(
            LaunchDecision.Allow,
            BlockPolicyEngine.evaluate("com.google.android.apps.nexuslauncher", "Pixel Launcher", prefs, 0, 0, now, ownPkg, zoneId = utc)
        )
        assertEquals(
            LaunchDecision.Allow,
            BlockPolicyEngine.evaluate("com.sec.android.app.launcher", "One UI Home", prefs, 0, 0, now, ownPkg, zoneId = utc)
        )
        assertEquals(
            LaunchDecision.Allow,
            BlockPolicyEngine.evaluate(
                "ch.deletescape.lawnchair",
                "Lawnchair",
                prefs,
                0,
                0,
                now,
                ownPkg,
                extraSafePackages = setOf("ch.deletescape.lawnchair"),
                zoneId = utc
            )
        )
        assertEquals(
            LaunchDecision.Allow,
            BlockPolicyEngine.evaluate(ownPkg, "Still", prefs, 0, 0, now, ownPkg, zoneId = utc)
        )
    }

    @Test
    fun blockedAppRespectsStrictModeAndTemporaryGrant() {
        val now = epoch(2026, 12, 27, 14, 0)
        val rule = AppRule(socialPkg, isBlocked = true)

        val flexible = LauncherPreferences(strictMode = false, rules = mapOf(socialPkg to rule))
        val blockFlexible = BlockPolicyEngine.evaluate(socialPkg, "Social", flexible, 0, 0, now, ownPkg, zoneId = utc)
        assertTrue(blockFlexible is LaunchDecision.Block)
        assertEquals(BlockReason.ALWAYS_BLOCKED, (blockFlexible as LaunchDecision.Block).reason)
        assertTrue(blockFlexible.allowOverride)

        val strict = flexible.copy(strictMode = true)
        val blockStrict = BlockPolicyEngine.evaluate(socialPkg, "Social", strict, 0, 0, now, ownPkg, zoneId = utc)
        assertTrue(blockStrict is LaunchDecision.Block)
        assertFalse((blockStrict as LaunchDecision.Block).allowOverride)

        val granted = strict.copy(temporaryGrants = mapOf(socialPkg to now + 60_000L))
        assertEquals(
            LaunchDecision.Allow,
            BlockPolicyEngine.evaluate(socialPkg, "Social", granted, 0, 0, now, ownPkg, zoneId = utc)
        )
    }

    @Test
    fun dailyLimitBlocksWhenUsageMeetsOrExceedsBudget() {
        val now = epoch(2026, 12, 27, 18, 0)
        val prefs = LauncherPreferences(
            rules = mapOf(socialPkg to AppRule(socialPkg, dailyLimitMinutes = 15))
        )
        assertEquals(
            LaunchDecision.Allow,
            BlockPolicyEngine.evaluate(socialPkg, "Social", prefs, 14 * 60_000L, 2, now, ownPkg, zoneId = utc)
        )
        val over = BlockPolicyEngine.evaluate(socialPkg, "Social", prefs, 15 * 60_000L, 3, now, ownPkg, zoneId = utc)
        assertTrue(over is LaunchDecision.Block)
        assertEquals(BlockReason.DAILY_LIMIT, (over as LaunchDecision.Block).reason)
    }

    @Test
    fun focusSessionBlocksNonAllowedAppsAndRespectsStrictLock() {
        val now = epoch(2026, 12, 27, 10, 0)
        val focus = FocusSession(
            label = "Deep Work",
            startEpochMillis = now - 5 * 60_000L,
            endEpochMillis = now + 20 * 60_000L,
            strictLock = true,
            allowedPackages = setOf("com.example.notes")
        )
        val prefs = LauncherPreferences(
            focusSession = focus,
            temporaryGrants = mapOf(socialPkg to now + 10 * 60_000L)
        )

        val blocked = BlockPolicyEngine.evaluate(socialPkg, "Social", prefs, 0, 0, now, ownPkg, zoneId = utc)
        assertTrue(blocked is LaunchDecision.Block)
        assertEquals(BlockReason.FOCUS_SESSION, (blocked as LaunchDecision.Block).reason)
        assertFalse(blocked.allowOverride)

        val allowed = BlockPolicyEngine.evaluate("com.example.notes", "Notes", prefs, 0, 0, now, ownPkg, zoneId = utc)
        assertEquals(LaunchDecision.Allow, allowed)
    }

    @Test
    fun overnightDowntimeEvaluatesPreviousDayCorrectly() {
        // Sunday 2026-12-27 is ISO day 7; Monday 2026-12-28 is ISO day 1
        val schedule = DowntimeSchedule(
            enabled = true,
            startMinutesOfDay = 22 * 60,
            endMinutesOfDay = 7 * 60,
            activeDays = setOf(7) // Only Sunday night -> Monday morning
        )
        val sundayNight = epoch(2026, 12, 27, 23, 30)
        val mondayEarly = epoch(2026, 12, 28, 6, 15)
        val mondayMorning = epoch(2026, 12, 28, 7, 0)
        val sundayMorning = epoch(2026, 12, 27, 6, 15) // Saturday night wasn't enabled

        assertTrue(BlockPolicyEngine.isDowntimeActive(schedule, sundayNight, utc))
        assertTrue(BlockPolicyEngine.isDowntimeActive(schedule, mondayEarly, utc))
        assertFalse(BlockPolicyEngine.isDowntimeActive(schedule, mondayMorning, utc))
        assertFalse(BlockPolicyEngine.isDowntimeActive(schedule, sundayMorning, utc))
    }

    @Test
    fun mindfulPauseTriggersWhenNotBlockedAndNoGrant() {
        val now = epoch(2026, 12, 27, 12, 0)
        val prefs = LauncherPreferences(
            pauseDurationSeconds = 12,
            rules = mapOf(socialPkg to AppRule(socialPkg, mindfulPauseEnabled = true))
        )
        val decision = BlockPolicyEngine.evaluate(socialPkg, "Feed", prefs, 5 * 60_000L, 4, now, ownPkg, zoneId = utc)
        assertTrue(decision is LaunchDecision.Pause)
        val pause = decision as LaunchDecision.Pause
        assertEquals(12, pause.waitSeconds)
        assertEquals(4, pause.opensToday)
        assertEquals("Feed", pause.displayName)
    }

    @Test
    fun timeFormattingCoversEdgeCases() {
        assertEquals("0m", TimeFormat.formatDuration(0L))
        assertEquals("<1m", TimeFormat.formatDuration(15_000L))
        assertEquals("45m", TimeFormat.formatDuration(45 * 60_000L))
        assertEquals("1h", TimeFormat.formatDuration(60 * 60_000L))
        assertEquals("2h 15m", TimeFormat.formatDuration(135 * 60_000L))
        assertEquals("05:03", TimeFormat.formatCountdown(302_100L))
        assertEquals("1:00:05", TimeFormat.formatCountdown(3_605_000L))
        assertEquals("10:00 PM", TimeFormat.formatMinutesOfDay(22 * 60, use24Hour = false))
        assertEquals("22:00", TimeFormat.formatMinutesOfDay(22 * 60, use24Hour = true))
        assertEquals("12:30 AM", TimeFormat.formatMinutesOfDay(30, use24Hour = false))
    }

    @Test
    fun wordClockFormatsKeyTimesAndClockStyleCount() {
        assertEquals(6, com.still.launcher.data.ClockStyle.entries.size)
        assertEquals("midnight" to "right now", TimeFormat.formatWordTime(0, 0))
        assertEquals("noon" to "right now", TimeFormat.formatWordTime(12, 0))
        assertEquals("eight" to "o'clock", TimeFormat.formatWordTime(20, 0))
        assertEquals("one minute" to "past eight", TimeFormat.formatWordTime(8, 1))
        assertEquals("quarter past" to "eight", TimeFormat.formatWordTime(8, 15))
        assertEquals("half past" to "seven", TimeFormat.formatWordTime(19, 30))
        assertEquals("quarter to" to "nine", TimeFormat.formatWordTime(8, 45))
        assertEquals("twenty-two minutes" to "to one", TimeFormat.formatWordTime(12, 38))
        assertEquals("one minute" to "to twelve", TimeFormat.formatWordTime(23, 59))
    }
}
