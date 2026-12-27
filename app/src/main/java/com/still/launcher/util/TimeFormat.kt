package com.still.launcher.util

import java.util.Locale

object TimeFormat {

    fun formatDuration(millis: Long): String {
        val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            totalMinutes > 0 -> "${totalMinutes}m"
            millis > 0 -> "<1m"
            else -> "0m"
        }
    }

    fun formatCountdown(millis: Long): String {
        val totalSeconds = ((millis + 999L) / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatMinutesOfDay(minutesOfDay: Int, use24Hour: Boolean): String {
        val clamped = ((minutesOfDay % 1440) + 1440) % 1440
        val hour = clamped / 60
        val minute = clamped % 60
        return if (use24Hour) {
            String.format(Locale.US, "%02d:%02d", hour, minute)
        } else {
            val amPm = if (hour < 12) "AM" else "PM"
            val hour12 = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
        }
    }

    /**
     * Converts a 24-hour time into calm poetic phrasing (e.g. "quarter past eight", "ten to five").
     */
    fun formatWordTime(hour24: Int, minute: Int): Pair<String, String> {
        val h = ((hour24 % 24) + 24) % 24
        val m = minute.coerceIn(0, 59)
        val currentHourWord = hourWord12(h)
        val nextHourWord = hourWord12((h + 1) % 24)

        return when {
            m == 0 && h == 0 -> "midnight" to "right now"
            m == 0 && h == 12 -> "noon" to "right now"
            m == 0 -> currentHourWord to "o'clock"
            m == 15 -> "quarter past" to currentHourWord
            m == 30 -> "half past" to currentHourWord
            m == 45 -> "quarter to" to nextHourWord
            m < 30 -> {
                val unit = if (m == 1) "minute" else "minutes"
                "${numberWord(m)} $unit" to "past $currentHourWord"
            }
            else -> {
                val remaining = 60 - m
                val unit = if (remaining == 1) "minute" else "minutes"
                "${numberWord(remaining)} $unit" to "to $nextHourWord"
            }
        }
    }

    private fun hourWord12(hour24: Int): String = when (hour24 % 12) {
        0 -> "twelve"
        1 -> "one"
        2 -> "two"
        3 -> "three"
        4 -> "four"
        5 -> "five"
        6 -> "six"
        7 -> "seven"
        8 -> "eight"
        9 -> "nine"
        10 -> "ten"
        else -> "eleven"
    }

    private fun numberWord(n: Int): String {
        val ones = arrayOf(
            "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
            "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
            "seventeen", "eighteen", "nineteen"
        )
        return when {
            n in 0..19 -> ones[n]
            n == 20 -> "twenty"
            n in 21..29 -> "twenty-${ones[n - 20]}"
            else -> n.toString()
        }
    }
}
