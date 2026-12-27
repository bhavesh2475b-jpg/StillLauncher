package com.still.launcher

import com.still.launcher.data.BlockReason
import com.still.launcher.data.FocusBlockSchedule
import com.still.launcher.data.LaunchDecision
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.util.BlockPolicyEngine
import com.still.launcher.util.FocusScheduleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class FocusScheduleEngineTest {

    private val utc = ZoneId.of("UTC")
    private val ownPkg = "com.still.launcher"
    private val socialPkg = "com.example.social"
    private val notesPkg = "com.example.notes"

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(utc).toInstant().toEpochMilli()

    @Test
    fun sameDayBlockAndSkipTodayWorkCorrectly() {
        // Sunday 2026-12-27 is ISO day 7
        val sunday = LocalDateTime.of(2026, 12, 27, 10, 0).toLocalDate().toEpochDay()
        val block = FocusBlockSchedule(
            id = "b1",
            title = "Morning Study",
            startMinutesOfDay = 9 * 60,
            endMinutesOfDay = 11 * 60,
            activeDays = setOf(7)
        )

        assertTrue(FocusScheduleEngine.isBlockActiveAt(block, epoch(2026, 12, 27, 9, 30), utc))
        assertFalse(FocusScheduleEngine.isBlockActiveAt(block, epoch(2026, 12, 27, 11, 0), utc))
        assertFalse(FocusScheduleEngine.isBlockActiveAt(block, epoch(2026, 12, 28, 9, 30), utc))

        val skipped = block.copy(skippedDateEpochDay = sunday)
        assertFalse(FocusScheduleEngine.isBlockActiveAt(skipped, epoch(2026, 12, 27, 9, 30), utc))
    }

    @Test
    fun overnightBlockEnforcesAcrossMidnightAndNextDay() {
        // Sunday 2026-12-27 (ISO 7) -> Monday 2026-12-28 (ISO 1)
        val overnight = FocusBlockSchedule(
            id = "ov1",
            title = "Late Focus",
            startMinutesOfDay = 23 * 60,
            endMinutesOfDay = 2 * 60,
            activeDays = setOf(7)
        )

        assertTrue(FocusScheduleEngine.isBlockActiveAt(overnight, epoch(2026, 12, 27, 23, 30), utc))
        assertTrue(FocusScheduleEngine.isBlockActiveAt(overnight, epoch(2026, 12, 28, 1, 15), utc))
        assertFalse(FocusScheduleEngine.isBlockActiveAt(overnight, epoch(2026, 12, 28, 2, 0), utc))
        assertFalse(FocusScheduleEngine.isBlockActiveAt(overnight, epoch(2026, 12, 27, 1, 15), utc))
    }

    @Test
    fun overlapDetectionCatchesSameDayAndSundayToMondaySpillover() {
        val sundayNight = FocusBlockSchedule(
            id = "a",
            title = "Sun Late",
            startMinutesOfDay = 23 * 60,
            endMinutesOfDay = 2 * 60,
            activeDays = setOf(7)
        )
        val mondayEarly = FocusBlockSchedule(
            id = "b",
            title = "Mon Early",
            startMinutesOfDay = 1 * 60,
            endMinutesOfDay = 3 * 60,
            activeDays = setOf(1)
        )
        val mondayMidday = FocusBlockSchedule(
            id = "c",
            title = "Mon Noon",
            startMinutesOfDay = 12 * 60,
            endMinutesOfDay = 13 * 60,
            activeDays = setOf(1)
        )

        assertTrue(FocusScheduleEngine.blocksOverlap(sundayNight, mondayEarly))
        assertFalse(FocusScheduleEngine.blocksOverlap(sundayNight, mondayMidday))
        assertEquals(listOf("Mon Early"), FocusScheduleEngine.overlappingBlockTitles(sundayNight, listOf(sundayNight, mondayEarly, mondayMidday)))
    }

    @Test
    fun blockPolicyEnforcesScheduledBlockCustomAllowlistAndStrictLock() {
        val now = epoch(2026, 12, 27, 10, 0) // Sunday 10:00
        val scheduled = FocusBlockSchedule(
            id = "s1",
            title = "Deep Work",
            startMinutesOfDay = 9 * 60,
            endMinutesOfDay = 12 * 60,
            activeDays = setOf(7),
            strictLock = true,
            customAllowedPackages = setOf(notesPkg)
        )
        val prefs = LauncherPreferences(scheduledFocusBlocks = listOf(scheduled))

        val blocked = BlockPolicyEngine.evaluate(socialPkg, "Social", prefs, 0L, 0, now, ownPkg, zoneId = utc)
        assertTrue(blocked is LaunchDecision.Block)
        val blockDecision = blocked as LaunchDecision.Block
        assertEquals(BlockReason.SCHEDULED_FOCUS, blockDecision.reason)
        assertFalse(blockDecision.allowOverride)

        val allowed = BlockPolicyEngine.evaluate(notesPkg, "Notes", prefs, 0L, 0, now, ownPkg, zoneId = utc)
        assertEquals(LaunchDecision.Allow, allowed)
    }

    @Test
    fun nextUpcomingBlockAndDailyTotalWork() {
        val now = epoch(2026, 12, 27, 8, 0) // Sunday 08:00
        val morning = FocusBlockSchedule("1", "Morning", startMinutesOfDay = 9 * 60, endMinutesOfDay = 11 * 60, activeDays = setOf(7))
        val evening = FocusBlockSchedule("2", "Evening", startMinutesOfDay = 19 * 60, endMinutesOfDay = 20 * 60 + 30, activeDays = setOf(7))
        val paused = FocusBlockSchedule("3", "Paused", enabled = false, startMinutesOfDay = 8 * 60 + 15, endMinutesOfDay = 8 * 60 + 45, activeDays = setOf(7))

        val next = FocusScheduleEngine.nextUpcomingBlock(listOf(morning, evening, paused), now, utc)
        assertNotNull(next)
        assertEquals("Morning", next?.block?.title)
        assertEquals(60, next?.startsInMinutes)
        assertTrue(next?.isToday == true)
        assertEquals(210, FocusScheduleEngine.totalScheduledMinutesForDay(listOf(morning, evening, paused), 7))
        assertNull(FocusScheduleEngine.nextUpcomingBlock(listOf(paused), now, utc))
    }
}
