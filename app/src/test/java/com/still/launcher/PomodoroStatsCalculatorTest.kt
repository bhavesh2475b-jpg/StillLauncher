package com.still.launcher

import com.still.launcher.data.PomodoroSessionRecord
import com.still.launcher.util.PomodoroStatsCalculator
import com.still.launcher.util.StatsRange
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class PomodoroStatsCalculatorTest {

    private val utc = ZoneId.of("UTC")

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(utc).toInstant().toEpochMilli()

    private fun record(
        id: String,
        subject: String,
        topic: String,
        endedAt: Long,
        actualSeconds: Int,
        completed: Boolean = true
    ) = PomodoroSessionRecord(
        id = id,
        subjectId = "s_$subject",
        subjectName = subject,
        topicId = "t_$topic",
        topicName = topic,
        startedAtMillis = endedAt - actualSeconds * 1000L,
        endedAtMillis = endedAt,
        plannedMinutes = 25,
        actualSeconds = actualSeconds,
        completed = completed
    )

    @Test
    fun emptyHistoryReturnsZeroMetrics() {
        val now = epoch(2026, 12, 27, 15)
        val snap = PomodoroStatsCalculator.compute(emptyList(), StatsRange.ALL, now, utc)
        assertEquals(0, snap.totalSeconds)
        assertEquals(0, snap.completedRounds)
        assertEquals(0, snap.completionRatePercent)
        assertEquals(0, snap.currentStreakDays)
        assertEquals(0, snap.bestStreakDays)
        assertEquals(7, snap.weeklyTrend.size)
        assertEquals(0, snap.subjectBreakdown.size)
        assertEquals(0, snap.topicBreakdown.size)
    }

    @Test
    fun computesRangeFilteringSubjectTopicBreakdownAndCompletionRate() {
        val now = epoch(2026, 12, 27, 18)
        val history = listOf(
            // Today
            record("1", "Math", "Calculus", epoch(2026, 12, 27, 10), 1500, completed = true),
            record("2", "Math", "Algebra", epoch(2026, 12, 27, 12), 1500, completed = true),
            record("3", "Coding", "Kotlin", epoch(2026, 12, 27, 14), 600, completed = false),
            // 3 days ago (within 7 days, not today)
            record("4", "Coding", "Compose", epoch(2026, 12, 24, 9), 1800, completed = true),
            // 15 days ago (only in ALL)
            record("5", "Reading", "History", epoch(2026, 12, 12, 20), 1200, completed = true)
        )

        val todaySnap = PomodoroStatsCalculator.compute(history, StatsRange.TODAY, now, utc)
        assertEquals(3600, todaySnap.totalSeconds)
        assertEquals(2, todaySnap.completedRounds)
        assertEquals(3, todaySnap.totalSessions)
        assertEquals(66, todaySnap.completionRatePercent)
        assertEquals(20, todaySnap.averageSessionMinutes)
        assertEquals("Math", todaySnap.subjectBreakdown.first().subjectName)
        assertEquals(3000, todaySnap.subjectBreakdown.first().totalSeconds)
        assertEquals(3, todaySnap.topicBreakdown.size)

        val weekSnap = PomodoroStatsCalculator.compute(history, StatsRange.WEEK, now, utc)
        assertEquals(5400, weekSnap.totalSeconds)
        assertEquals(3, weekSnap.completedRounds)

        val allSnap = PomodoroStatsCalculator.compute(history, StatsRange.ALL, now, utc)
        assertEquals(6600, allSnap.totalSeconds)
        assertEquals(4, allSnap.completedRounds)
        assertEquals(3, allSnap.subjectBreakdown.size)
    }

    @Test
    fun computesCurrentAndBestStreaksAccurately() {
        val now = epoch(2026, 12, 27, 18)
        val history = listOf(
            // Old 3-day streak: Dec 10, 11, 12
            record("a", "Study", "Notes", epoch(2026, 12, 10, 10), 1500),
            record("b", "Study", "Notes", epoch(2026, 12, 11, 10), 1500),
            record("c", "Study", "Notes", epoch(2026, 12, 12, 10), 1500),
            // Current 2-day streak ending yesterday (Dec 25, 26)
            record("d", "Work", "Code", epoch(2026, 12, 25, 10), 1500),
            record("e", "Work", "Code", epoch(2026, 12, 26, 10), 1500)
        )
        val snap = PomodoroStatsCalculator.compute(history, StatsRange.ALL, now, utc)
        assertEquals(2, snap.currentStreakDays)
        assertEquals(3, snap.bestStreakDays)
    }
}
