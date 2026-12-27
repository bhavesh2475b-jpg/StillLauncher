package com.still.launcher.util

import com.still.launcher.data.FocusBlockSchedule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class ActiveScheduledBlock(
    val block: FocusBlockSchedule,
    val endEpochMillis: Long,
    val remainingMillis: Long
)

data class UpcomingScheduledBlock(
    val block: FocusBlockSchedule,
    val startsAtMillis: Long,
    val startsInMinutes: Int,
    val isToday: Boolean
)

/**
 * Pure, deterministic scheduling engine for recurring daily Focus Blocks.
 * Supports same-day blocks, overnight blocks, per-day skipping, overlap detection,
 * and next-block lookahead.
 */
object FocusScheduleEngine {

    fun isBlockActiveAt(
        block: FocusBlockSchedule,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (!block.enabled || block.activeDays.isEmpty()) return false
        val start = block.startMinutesOfDay
        val end = block.endMinutesOfDay
        if (start == end) return false

        val local = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zoneId)
        val minutesNow = local.hour * 60 + local.minute
        val todayEpochDay = local.toLocalDate().toEpochDay()

        return if (start < end) {
            if (block.skippedDateEpochDay == todayEpochDay) return false
            local.dayOfWeek.value in block.activeDays && minutesNow in start until end
        } else {
            // Overnight block (e.g., 23:00 -> 02:00)
            if (minutesNow >= start) {
                if (block.skippedDateEpochDay == todayEpochDay) return false
                local.dayOfWeek.value in block.activeDays
            } else if (minutesNow < end) {
                val startDate = local.toLocalDate().minusDays(1)
                if (block.skippedDateEpochDay == startDate.toEpochDay()) return false
                startDate.dayOfWeek.value in block.activeDays
            } else {
                false
            }
        }
    }

    fun activeBlockAt(
        blocks: List<FocusBlockSchedule>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ActiveScheduledBlock? {
        val local = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zoneId)
        val minutesNow = local.hour * 60 + local.minute

        val matching = blocks
            .filter { isBlockActiveAt(it, nowMillis, zoneId) }
            // Prefer strict-lock blocks first, then shortest remaining window
            .sortedWith(
                compareByDescending<FocusBlockSchedule> { it.strictLock }
                    .thenBy { remainingMinutes(it, minutesNow) }
            )
            .firstOrNull() ?: return null

        val endEpoch = computeEndEpochMillis(matching, local, zoneId)
        return ActiveScheduledBlock(
            block = matching,
            endEpochMillis = endEpoch,
            remainingMillis = (endEpoch - nowMillis).coerceAtLeast(0L)
        )
    }

    private fun remainingMinutes(block: FocusBlockSchedule, minutesNow: Int): Int {
        return if (block.startMinutesOfDay < block.endMinutesOfDay) {
            (block.endMinutesOfDay - minutesNow).coerceAtLeast(0)
        } else if (minutesNow >= block.startMinutesOfDay) {
            (1440 - minutesNow + block.endMinutesOfDay).coerceAtLeast(0)
        } else {
            (block.endMinutesOfDay - minutesNow).coerceAtLeast(0)
        }
    }

    private fun computeEndEpochMillis(
        block: FocusBlockSchedule,
        localNow: LocalDateTime,
        zoneId: ZoneId
    ): Long {
        val minutesNow = localNow.hour * 60 + localNow.minute
        val endDate: LocalDate = if (block.startMinutesOfDay > block.endMinutesOfDay && minutesNow >= block.startMinutesOfDay) {
            localNow.toLocalDate().plusDays(1)
        } else {
            localNow.toLocalDate()
        }
        val endHour = (block.endMinutesOfDay / 60).coerceIn(0, 23)
        val endMinute = (block.endMinutesOfDay % 60).coerceIn(0, 59)
        return endDate.atTime(endHour, endMinute).atZone(zoneId).toInstant().toEpochMilli()
    }

    fun nextUpcomingBlock(
        blocks: List<FocusBlockSchedule>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): UpcomingScheduledBlock? {
        val localNow = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zoneId)
        val today = localNow.toLocalDate()

        var best: UpcomingScheduledBlock? = null
        for (block in blocks) {
            if (!block.enabled || block.activeDays.isEmpty()) continue
            if (block.startMinutesOfDay == block.endMinutesOfDay) continue

            val startHour = (block.startMinutesOfDay / 60).coerceIn(0, 23)
            val startMin = (block.startMinutesOfDay % 60).coerceIn(0, 59)

            for (dayOffset in 0..7) {
                val candidateDate = today.plusDays(dayOffset.toLong())
                if (candidateDate.dayOfWeek.value !in block.activeDays) continue
                if (block.skippedDateEpochDay == candidateDate.toEpochDay()) continue

                val startDateTime = candidateDate.atTime(startHour, startMin)
                val startEpoch = startDateTime.atZone(zoneId).toInstant().toEpochMilli()
                if (startEpoch <= nowMillis) continue

                val startsInMin = ((startEpoch - nowMillis) / 60_000L).toInt().coerceAtLeast(1)
                if (best == null || startEpoch < best.startsAtMillis) {
                    best = UpcomingScheduledBlock(
                        block = block,
                        startsAtMillis = startEpoch,
                        startsInMinutes = startsInMin,
                        isToday = dayOffset == 0
                    )
                }
                break
            }
        }
        return best
    }

    fun blocksForDay(
        blocks: List<FocusBlockSchedule>,
        isoDayOfWeek: Int
    ): List<FocusBlockSchedule> {
        return blocks
            .filter { isoDayOfWeek in it.activeDays }
            .sortedBy { it.startMinutesOfDay }
    }

    fun totalScheduledMinutesForDay(
        blocks: List<FocusBlockSchedule>,
        isoDayOfWeek: Int
    ): Int {
        return blocks
            .filter { it.enabled && isoDayOfWeek in it.activeDays }
            .sumOf { it.durationMinutes() }
    }

    /**
     * Checks if two focus blocks overlap in time anywhere during the week,
     * including overnight blocks spilling into the next day (and Sun -> Mon).
     */
    fun blocksOverlap(a: FocusBlockSchedule, b: FocusBlockSchedule): Boolean {
        if (a.id == b.id || !a.enabled || !b.enabled) return false
        val aRanges = weeklyRanges(a)
        val bRanges = weeklyRanges(b)
        return aRanges.any { (aStart, aEnd) ->
            bRanges.any { (bStart, bEnd) -> aStart < bEnd && bStart < aEnd }
        }
    }

    fun overlappingBlockTitles(
        candidate: FocusBlockSchedule,
        existing: List<FocusBlockSchedule>
    ): List<String> {
        return existing
            .filter { blocksOverlap(candidate, it) }
            .map { it.title }
    }

    private fun weeklyRanges(block: FocusBlockSchedule): List<Pair<Int, Int>> {
        val s = block.startMinutesOfDay
        val e = block.endMinutesOfDay
        if (s == e || block.activeDays.isEmpty()) return emptyList()
        val weekMinutes = 7 * 1440
        val out = mutableListOf<Pair<Int, Int>>()
        for (day in block.activeDays) {
            val dayOffset = (day - 1) * 1440
            val start = dayOffset + s
            val end = if (s < e) dayOffset + e else dayOffset + 1440 + e
            if (end <= weekMinutes) {
                out.add(start to end)
            } else {
                // Wrap Sunday night spillover onto Monday morning
                out.add(start to weekMinutes)
                out.add(0 to (end - weekMinutes))
            }
        }
        return out
    }
}
