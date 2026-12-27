package com.still.launcher.util

import com.still.launcher.data.PomodoroSessionRecord
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class DailyFocusPoint(
    val dayLabel: String,
    val dateEpochDay: Long,
    val totalSeconds: Int,
    val completedRounds: Int,
    val isToday: Boolean
)

data class SubjectStatEntry(
    val subjectName: String,
    val totalSeconds: Int,
    val completedRounds: Int,
    val totalSessions: Int,
    val shareFraction: Float
)

data class TopicStatEntry(
    val subjectName: String,
    val topicName: String,
    val totalSeconds: Int,
    val completedRounds: Int,
    val totalSessions: Int,
    val shareFraction: Float
)

enum class StatsRange(val label: String) {
    TODAY("Today"),
    WEEK("7 Days"),
    ALL("All Time")
}

data class PomodoroStatsSnapshot(
    val range: StatsRange,
    val totalSeconds: Int,
    val completedRounds: Int,
    val totalSessions: Int,
    val completionRatePercent: Int,
    val averageSessionMinutes: Int,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val weeklyTrend: List<DailyFocusPoint>,
    val subjectBreakdown: List<SubjectStatEntry>,
    val topicBreakdown: List<TopicStatEntry>,
    val recentSessions: List<PomodoroSessionRecord>
)

object PomodoroStatsCalculator {

    fun compute(
        history: List<PomodoroSessionRecord>,
        range: StatsRange,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): PomodoroStatsSnapshot {
        val today = LocalDate.ofInstant(Instant.ofEpochMilli(nowMillis), zoneId)
        val startOfToday = today.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val startOfWeek = today.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val filtered = when (range) {
            StatsRange.TODAY -> history.filter { it.endedAtMillis >= startOfToday }
            StatsRange.WEEK -> history.filter { it.endedAtMillis >= startOfWeek }
            StatsRange.ALL -> history
        }

        val totalSeconds = filtered.sumOf { it.actualSeconds.coerceAtLeast(0) }
        val completedRounds = filtered.count { it.completed }
        val totalSessions = filtered.size
        val completionRate = if (totalSessions > 0) {
            ((completedRounds * 100f) / totalSessions).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val avgMinutes = if (totalSessions > 0) {
            ((totalSeconds / totalSessions) / 60f).toInt().coerceAtLeast(0)
        } else {
            0
        }

        // Streaks across all completed sessions
        val completedDays = history
            .filter { it.completed && it.actualSeconds > 0 }
            .map { LocalDate.ofInstant(Instant.ofEpochMilli(it.endedAtMillis), zoneId).toEpochDay() }
            .toSet()
            .sorted()

        val (currentStreak, bestStreak) = computeStreaks(completedDays, today.toEpochDay())

        // 7-day rolling focus trend (always last 7 days)
        val byDay = history.groupBy {
            LocalDate.ofInstant(Instant.ofEpochMilli(it.endedAtMillis), zoneId).toEpochDay()
        }
        val weekly = (6 downTo 0).map { daysAgo ->
            val day = today.minusDays(daysAgo.toLong())
            val entries = byDay[day.toEpochDay()].orEmpty()
            DailyFocusPoint(
                dayLabel = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                dateEpochDay = day.toEpochDay(),
                totalSeconds = entries.sumOf { it.actualSeconds.coerceAtLeast(0) },
                completedRounds = entries.count { it.completed },
                isToday = daysAgo == 0
            )
        }

        val totalForShare = totalSeconds.coerceAtLeast(1)

        val subjectBreakdown = filtered
            .groupBy { it.subjectName.ifBlank { "General" } }
            .map { (subject, records) ->
                val sec = records.sumOf { it.actualSeconds.coerceAtLeast(0) }
                SubjectStatEntry(
                    subjectName = subject,
                    totalSeconds = sec,
                    completedRounds = records.count { it.completed },
                    totalSessions = records.size,
                    shareFraction = (sec.toFloat() / totalForShare).coerceIn(0f, 1f)
                )
            }
            .sortedByDescending { it.totalSeconds }

        val topicBreakdown = filtered
            .groupBy {
                val subj = it.subjectName.ifBlank { "General" }
                val topic = it.topicName.ifBlank { "Focus" }
                subj to topic
            }
            .map { (key, records) ->
                val sec = records.sumOf { it.actualSeconds.coerceAtLeast(0) }
                TopicStatEntry(
                    subjectName = key.first,
                    topicName = key.second,
                    totalSeconds = sec,
                    completedRounds = records.count { it.completed },
                    totalSessions = records.size,
                    shareFraction = (sec.toFloat() / totalForShare).coerceIn(0f, 1f)
                )
            }
            .sortedByDescending { it.totalSeconds }

        return PomodoroStatsSnapshot(
            range = range,
            totalSeconds = totalSeconds,
            completedRounds = completedRounds,
            totalSessions = totalSessions,
            completionRatePercent = completionRate,
            averageSessionMinutes = avgMinutes,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            weeklyTrend = weekly,
            subjectBreakdown = subjectBreakdown,
            topicBreakdown = topicBreakdown,
            recentSessions = filtered.sortedByDescending { it.endedAtMillis }.take(30)
        )
    }

    private fun computeStreaks(sortedEpochDays: List<Long>, todayEpochDay: Long): Pair<Int, Int> {
        if (sortedEpochDays.isEmpty()) return 0 to 0

        var best = 1
        var run = 1
        for (i in 1 until sortedEpochDays.size) {
            if (sortedEpochDays[i] == sortedEpochDays[i - 1] + 1) {
                run += 1
                if (run > best) best = run
            } else if (sortedEpochDays[i] != sortedEpochDays[i - 1]) {
                run = 1
            }
        }

        val daySet = sortedEpochDays.toSet()
        val startDay = when {
            todayEpochDay in daySet -> todayEpochDay
            (todayEpochDay - 1) in daySet -> todayEpochDay - 1
            else -> return 0 to best
        }
        var current = 0
        var cursor = startDay
        while (cursor in daySet) {
            current += 1
            cursor -= 1
        }
        return current to best
    }
}
