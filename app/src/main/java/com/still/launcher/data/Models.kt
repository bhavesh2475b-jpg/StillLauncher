package com.still.launcher.data

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black")
}

@Serializable
enum class ColorPalette(val label: String) {
    DYNAMIC("Wallpaper"),
    SAGE("Sage"),
    CLAY("Clay"),
    SLATE("Slate"),
    MONOCHROME("E-Ink")
}

@Serializable
enum class ClockStyle(val label: String, val subtitle: String) {
    MINIMAL("Minimal", "Light & quiet"),
    STACKED("Stacked", "Bold two-line"),
    ANALOG("Pebble", "Organic analog"),
    EDITORIAL("Editorial", "Warm serif"),
    PILL("Tiles", "Soft pill digits"),
    WORDS("Words", "Poetic time")
}

@Serializable
data class AppRule(
    val packageName: String,
    val alias: String? = null,
    val isPinned: Boolean = false,
    val pinOrder: Int = 0,
    val isHidden: Boolean = false,
    val isBlocked: Boolean = false,
    val mindfulPauseEnabled: Boolean = false,
    val dailyLimitMinutes: Int? = null,
    val allowedInFocus: Boolean = false
)

@Serializable
data class FocusSession(
    val label: String = "Deep Work",
    val startEpochMillis: Long = 0L,
    val endEpochMillis: Long = 0L,
    val strictLock: Boolean = false,
    val allowedPackages: Set<String> = emptySet()
) {
    fun isActive(nowMillis: Long): Boolean = endEpochMillis > nowMillis
    fun remainingMillis(nowMillis: Long): Long = (endEpochMillis - nowMillis).coerceAtLeast(0L)
}

@Serializable
data class DowntimeSchedule(
    val enabled: Boolean = false,
    val startMinutesOfDay: Int = 22 * 60, // 22:00
    val endMinutesOfDay: Int = 7 * 60,    // 07:00
    /** ISO day-of-week values: 1 (Mon) .. 7 (Sun) */
    val activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val dimToMonochrome: Boolean = true
)

@Serializable
data class LauncherPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val palette: ColorPalette = ColorPalette.SAGE,
    val clockStyle: ClockStyle = ClockStyle.MINIMAL,
    val dailyBudgetMinutes: Int = 120,
    val pauseDurationSeconds: Int = 10,
    val use24HourClock: Boolean = false,
    val showIconsInDrawer: Boolean = false,
    val showScreenTimeOnHome: Boolean = true,
    val strictMode: Boolean = false,
    val vaultPin: String? = null,
    val requireHoldForVault: Boolean = true,
    val onboardingDismissed: Boolean = false,
    val focusSession: FocusSession = FocusSession(),
    val downtime: DowntimeSchedule = DowntimeSchedule(),
    val rules: Map<String, AppRule> = emptyMap(),
    /** Temporary intention grants: packageName -> epochMillis when grant expires */
    val temporaryGrants: Map<String, Long> = emptyMap()
)

data class InstalledApp(
    val packageName: String,
    val label: String,
    val isSystemEssential: Boolean = false
)

data class AppUsageEntry(
    val packageName: String,
    val totalTimeMillis: Long,
    val openCount: Int
)

data class DailyUsagePoint(
    val dayLabel: String,
    val dateEpochDay: Long,
    val totalTimeMillis: Long,
    val isToday: Boolean
)

data class WellbeingSnapshot(
    val hasUsagePermission: Boolean,
    val totalTodayMillis: Long,
    val weeklyTrend: List<DailyUsagePoint>,
    val perAppToday: Map<String, AppUsageEntry>
) {
    val totalOpensToday: Int get() = perAppToday.values.sumOf { it.openCount }
}

sealed interface LaunchDecision {
    data object Allow : LaunchDecision

    data class Pause(
        val packageName: String,
        val displayName: String,
        val waitSeconds: Int,
        val usedTodayMillis: Long,
        val opensToday: Int
    ) : LaunchDecision

    data class Block(
        val packageName: String,
        val displayName: String,
        val reason: BlockReason,
        val detail: String,
        val allowOverride: Boolean,
        val unlockAtMillis: Long? = null
    ) : LaunchDecision
}

enum class BlockReason(val title: String) {
    ALWAYS_BLOCKED("App paused"),
    DAILY_LIMIT("Daily limit reached"),
    FOCUS_SESSION("Focus session active"),
    DOWNTIME("Downtime active")
}

sealed interface LauncherRoute {
    data object Home : LauncherRoute
    data object Drawer : LauncherRoute
    data object Wellbeing : LauncherRoute
    data object Focus : LauncherRoute
    data object Settings : LauncherRoute
    data object Vault : LauncherRoute
}
