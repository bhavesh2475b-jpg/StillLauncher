package com.still.launcher.util

import com.still.launcher.data.AppRule
import com.still.launcher.data.BlockReason
import com.still.launcher.data.DowntimeSchedule
import com.still.launcher.data.LaunchDecision
import com.still.launcher.data.LauncherPreferences
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Pure, deterministic policy evaluator shared by MainActivity and AppBlockerService
 * so blocking, daily limits, Focus Sessions, Downtime, and Mindful Pauses behave identically.
 */
object BlockPolicyEngine {

    /** Essential package keywords/prefixes that remain reachable during Focus/Downtime/Schedules. */
    private val alwaysSafePrefixes = listOf(
        "com.android.settings",
        "com.android.phone",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.emergency",
        "com.google.android.emergency",
        "com.android.server.telecom",
        "com.android.systemui",
        // System & OEM home launchers (Pixel Launcher, AOSP Launcher3, Samsung, OnePlus, etc.)
        "com.google.android.apps.nexuslauncher",
        "com.android.launcher",
        "com.sec.android.app.launcher",
        "com.oneplus.launcher",
        "com.miui.home",
        "com.oppo.launcher",
        "com.nothing.launcher",
        "com.motorola.launcher3",
        "com.huawei.android.launcher",
        "com.android.quickstep"
    )

    fun isAlwaysSafePackage(
        packageName: String,
        ownPackageName: String,
        extraSafePackages: Set<String> = emptySet()
    ): Boolean {
        if (packageName == ownPackageName) return true
        if (packageName in extraSafePackages) return true
        return alwaysSafePrefixes.any { packageName.startsWith(it) }
    }

    fun isDowntimeActive(
        schedule: DowntimeSchedule,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (!schedule.enabled || schedule.activeDays.isEmpty()) return false
        val local = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zoneId)
        val minutesNow = local.hour * 60 + local.minute
        val start = schedule.startMinutesOfDay
        val end = schedule.endMinutesOfDay

        return if (start == end) {
            false
        } else if (start < end) {
            local.dayOfWeek.value in schedule.activeDays && minutesNow in start until end
        } else {
            // Overnight window (e.g., 22:00 -> 07:00)
            if (minutesNow >= start) {
                local.dayOfWeek.value in schedule.activeDays
            } else if (minutesNow < end) {
                val previousDay = local.dayOfWeek.minus(1).value
                previousDay in schedule.activeDays
            } else {
                false
            }
        }
    }

    fun evaluate(
        packageName: String,
        displayName: String,
        preferences: LauncherPreferences,
        usedTodayMillis: Long,
        opensToday: Int,
        nowMillis: Long,
        ownPackageName: String,
        isSystemEssential: Boolean = false,
        extraSafePackages: Set<String> = emptySet(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LaunchDecision {
        if (isAlwaysSafePackage(packageName, ownPackageName, extraSafePackages)) return LaunchDecision.Allow

        val rule: AppRule? = preferences.rules[packageName]
        val grantUntil = preferences.temporaryGrants[packageName] ?: 0L
        val hasActiveGrant = grantUntil > nowMillis

        // 1. Always-blocked rule
        if (rule?.isBlocked == true && !hasActiveGrant) {
            return LaunchDecision.Block(
                packageName = packageName,
                displayName = displayName,
                reason = BlockReason.ALWAYS_BLOCKED,
                detail = "You chose to keep $displayName blocked to protect your attention.",
                allowOverride = !preferences.strictMode
            )
        }

        // 2. Active Focus Session
        val focus = preferences.focusSession
        if (focus.isActive(nowMillis)) {
            val allowed = isSystemEssential ||
                rule?.allowedInFocus == true ||
                packageName in focus.allowedPackages
            if (!allowed && (!hasActiveGrant || focus.strictLock)) {
                return LaunchDecision.Block(
                    packageName = packageName,
                    displayName = displayName,
                    reason = BlockReason.FOCUS_SESSION,
                    detail = "${focus.label} is running. ${TimeFormat.formatDuration(focus.remainingMillis(nowMillis))} remaining.",
                    allowOverride = !focus.strictLock && !preferences.strictMode,
                    unlockAtMillis = focus.endEpochMillis
                )
            }
        }

        // 2b. Scheduled Daily Focus Block
        val activeScheduled = FocusScheduleEngine.activeBlockAt(
            blocks = preferences.scheduledFocusBlocks,
            nowMillis = nowMillis,
            zoneId = zoneId
        )
        if (activeScheduled != null) {
            val block = activeScheduled.block
            val usesCustomList = block.customAllowedPackages.isNotEmpty()
            val allowed = isSystemEssential || if (usesCustomList) {
                packageName in block.customAllowedPackages
            } else {
                rule?.allowedInFocus == true
            }
            if (!allowed && (!hasActiveGrant || block.strictLock)) {
                return LaunchDecision.Block(
                    packageName = packageName,
                    displayName = displayName,
                    reason = BlockReason.SCHEDULED_FOCUS,
                    detail = "${block.title} runs until ${TimeFormat.formatMinutesOfDay(block.endMinutesOfDay, preferences.use24HourClock)} (${TimeFormat.formatDuration(activeScheduled.remainingMillis)} left).",
                    allowOverride = !block.strictLock && !preferences.strictMode,
                    unlockAtMillis = activeScheduled.endEpochMillis
                )
            }
        }

        // 3. Scheduled Downtime
        if (isDowntimeActive(preferences.downtime, nowMillis, zoneId)) {
            val allowedDuringDowntime = isSystemEssential || rule?.allowedInFocus == true
            if (!allowedDuringDowntime && !hasActiveGrant) {
                return LaunchDecision.Block(
                    packageName = packageName,
                    displayName = displayName,
                    reason = BlockReason.DOWNTIME,
                    detail = "Wind down — apps stay paused until ${TimeFormat.formatMinutesOfDay(preferences.downtime.endMinutesOfDay, preferences.use24HourClock)}.",
                    allowOverride = !preferences.strictMode
                )
            }
        }

        // 4. Daily time limit
        val limitMinutes = rule?.dailyLimitMinutes
        if (limitMinutes != null && limitMinutes > 0 && !hasActiveGrant) {
            val limitMillis = limitMinutes * 60_000L
            if (usedTodayMillis >= limitMillis) {
                return LaunchDecision.Block(
                    packageName = packageName,
                    displayName = displayName,
                    reason = BlockReason.DAILY_LIMIT,
                    detail = "Used ${TimeFormat.formatDuration(usedTodayMillis)} of your ${limitMinutes}m daily budget.",
                    allowOverride = !preferences.strictMode
                )
            }
        }

        // 5. Mindful breathing pause before launch
        if (rule?.mindfulPauseEnabled == true && !hasActiveGrant) {
            return LaunchDecision.Pause(
                packageName = packageName,
                displayName = displayName,
                waitSeconds = preferences.pauseDurationSeconds.coerceIn(3, 60),
                usedTodayMillis = usedTodayMillis,
                opensToday = opensToday
            )
        }

        return LaunchDecision.Allow
    }
}
