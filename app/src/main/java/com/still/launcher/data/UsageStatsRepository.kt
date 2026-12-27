package com.still.launcher.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

class UsageStatsRepository(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun loadWellbeingSnapshot(zoneId: ZoneId = ZoneId.systemDefault()): WellbeingSnapshot =
        withContext(Dispatchers.IO) {
            if (!hasUsageStatsPermission()) {
                return@withContext WellbeingSnapshot(
                    hasUsagePermission = false,
                    totalTodayMillis = 0L,
                    weeklyTrend = emptyList(),
                    perAppToday = emptyMap()
                )
            }

            val usageManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val today = LocalDate.now(zoneId)
            val nowMillis = System.currentTimeMillis()
            val startOfToday = today.atStartOfDay(zoneId).toInstant().toEpochMilli()

            val perAppToday = computeRangeStats(
                usageManager = usageManager,
                startMillis = startOfToday,
                endMillis = nowMillis,
                excludedPackage = context.packageName
            )
            val totalToday = perAppToday.values.sumOf { it.totalTimeMillis }

            val weekly = (6 downTo 0).map { daysAgo ->
                val day = today.minusDays(daysAgo.toLong())
                val start = day.atStartOfDay(zoneId).toInstant().toEpochMilli()
                val end = if (daysAgo == 0) {
                    nowMillis
                } else {
                    day.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                }
                val dayTotal = if (daysAgo == 0) {
                    totalToday
                } else {
                    computeRangeTotal(usageManager, start, end, context.packageName)
                }
                DailyUsagePoint(
                    dayLabel = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    dateEpochDay = day.toEpochDay(),
                    totalTimeMillis = dayTotal,
                    isToday = daysAgo == 0
                )
            }

            WellbeingSnapshot(
                hasUsagePermission = true,
                totalTodayMillis = totalToday,
                weeklyTrend = weekly,
                perAppToday = perAppToday
            )
        }

    fun getTodayUsageForPackage(packageName: String, zoneId: ZoneId = ZoneId.systemDefault()): AppUsageEntry {
        if (!hasUsageStatsPermission()) return AppUsageEntry(packageName, 0L, 0)
        val usageManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val startOfToday = LocalDate.now(zoneId).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val nowMillis = System.currentTimeMillis()
        val stats = computeRangeStats(usageManager, startOfToday, nowMillis, context.packageName)
        return stats[packageName] ?: AppUsageEntry(packageName, 0L, 0)
    }

    private fun computeRangeTotal(
        usageManager: UsageStatsManager,
        startMillis: Long,
        endMillis: Long,
        excludedPackage: String
    ): Long {
        val map = computeRangeStats(usageManager, startMillis, endMillis, excludedPackage)
        return map.values.sumOf { it.totalTimeMillis }
    }

    private fun computeRangeStats(
        usageManager: UsageStatsManager,
        startMillis: Long,
        endMillis: Long,
        excludedPackage: String
    ): Map<String, AppUsageEntry> {
        val events = usageManager.queryEvents(startMillis, endMillis)
        val event = UsageEvents.Event()

        val activeStarts = mutableMapOf<String, Long>()
        val durations = mutableMapOf<String, Long>()
        val opens = mutableMapOf<String, Int>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg == excludedPackage || pkg == "android" || pkg == "com.android.systemui") continue

            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    activeStarts[pkg] = event.timeStamp
                    opens[pkg] = (opens[pkg] ?: 0) + 1
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = activeStarts.remove(pkg)
                    if (start != null && event.timeStamp > start) {
                        val delta = (event.timeStamp - start).coerceAtMost(4 * 3_600_000L)
                        durations[pkg] = (durations[pkg] ?: 0L) + delta
                    }
                }
            }
        }

        // Close any currently foregrounded app at endMillis
        for ((pkg, start) in activeStarts) {
            if (endMillis > start) {
                val delta = (endMillis - start).coerceAtMost(4 * 3_600_000L)
                durations[pkg] = (durations[pkg] ?: 0L) + delta
            }
        }

        val keys = (durations.keys + opens.keys)
        return keys.associateWith { pkg ->
            AppUsageEntry(
                packageName = pkg,
                totalTimeMillis = durations[pkg] ?: 0L,
                openCount = opens[pkg] ?: 0
            )
        }
    }
}
