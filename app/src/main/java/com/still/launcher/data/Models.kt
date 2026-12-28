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
data class FocusBlockSchedule(
    val id: String,
    val title: String,
    val enabled: Boolean = true,
    val startMinutesOfDay: Int = 9 * 60,   // 09:00
    val endMinutesOfDay: Int = 11 * 60,    // 11:00
    /** ISO day-of-week values: 1 (Mon) .. 7 (Sun) */
    val activeDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val strictLock: Boolean = false,
    val dimToMonochrome: Boolean = false,
    /** If empty, falls back to global allowedInFocus apps + system essentials. */
    val customAllowedPackages: Set<String> = emptySet(),
    val linkedSubjectName: String? = null,
    val linkedTopicName: String? = null,
    /** Optional epochDay when user chose to skip this block just for today. */
    val skippedDateEpochDay: Long? = null
) {
    fun durationMinutes(): Int {
        val diff = endMinutesOfDay - startMinutesOfDay
        return if (diff > 0) diff else (1440 + diff).coerceAtLeast(0)
    }
}

@Serializable
enum class PomodoroPhase(val label: String) {
    FOCUS("Focus"),
    SHORT_BREAK("Short Break"),
    LONG_BREAK("Long Break")
}

@Serializable
data class PomodoroTopic(
    val id: String,
    val name: String
)

@Serializable
data class PomodoroSubject(
    val id: String,
    val name: String,
    val topics: List<PomodoroTopic> = emptyList()
)

@Serializable
data class PomodoroPreset(
    val id: String,
    val name: String,
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val cyclesBeforeLongBreak: Int = 4
)

@Serializable
data class PomodoroActiveState(
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val subjectId: String? = null,
    val subjectName: String = "General",
    val topicId: String? = null,
    val topicName: String = "Focus",
    val presetId: String = "classic",
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val cyclesBeforeLongBreak: Int = 4,
    val completedRoundsInCycle: Int = 0,
    val phaseStartEpochMillis: Long = 0L,
    val phaseEndEpochMillis: Long = 0L,
    val remainingWhenPausedMillis: Long = 0L,
    val blockAppsDuringFocus: Boolean = false
) {
    fun hasSessionStarted(): Boolean = isRunning || isPaused
    fun remainingMillis(nowMillis: Long): Long = when {
        isPaused -> remainingWhenPausedMillis.coerceAtLeast(0L)
        isRunning -> (phaseEndEpochMillis - nowMillis).coerceAtLeast(0L)
        else -> currentPhaseDurationMinutes() * 60_000L
    }
    fun currentPhaseDurationMinutes(): Int = when (phase) {
        PomodoroPhase.FOCUS -> focusMinutes.coerceAtLeast(1)
        PomodoroPhase.SHORT_BREAK -> shortBreakMinutes.coerceAtLeast(1)
        PomodoroPhase.LONG_BREAK -> longBreakMinutes.coerceAtLeast(1)
    }
}

@Serializable
data class PomodoroSessionRecord(
    val id: String,
    val subjectId: String?,
    val subjectName: String,
    val topicId: String?,
    val topicName: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val plannedMinutes: Int,
    val actualSeconds: Int,
    val completed: Boolean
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
    val showMusicWidgetOnHome: Boolean = true,
    val onlyShowMusicWidgetWhenPlaying: Boolean = false,
    val strictMode: Boolean = false,
    val vaultPin: String? = null,
    val requireHoldForVault: Boolean = true,
    val onboardingDismissed: Boolean = false,
    val focusSession: FocusSession = FocusSession(),
    val scheduledFocusBlocks: List<FocusBlockSchedule> = emptyList(),
    val downtime: DowntimeSchedule = DowntimeSchedule(),
    val rules: Map<String, AppRule> = emptyMap(),
    /** Temporary intention grants: packageName -> epochMillis when grant expires */
    val temporaryGrants: Map<String, Long> = emptyMap(),
    /** Saved custom focus timer presets in minutes */
    val customFocusPresets: List<Int> = emptyList(),
    /** Pomodoro configuration & history */
    val pomodoroSubjects: List<PomodoroSubject> = defaultPomodoroSubjects(),
    val pomodoroPresets: List<PomodoroPreset> = defaultPomodoroPresets(),
    val pomodoroState: PomodoroActiveState = PomodoroActiveState(),
    val pomodoroHistory: List<PomodoroSessionRecord> = emptyList()
)

fun defaultPomodoroSubjects(): List<PomodoroSubject> = listOf(
    PomodoroSubject(
        id = "subj_general",
        name = "General",
        topics = listOf(
            PomodoroTopic(id = "topic_deep_work", name = "Deep Work"),
            PomodoroTopic(id = "topic_planning", name = "Planning")
        )
    ),
    PomodoroSubject(
        id = "subj_study",
        name = "Study",
        topics = listOf(
            PomodoroTopic(id = "topic_reading", name = "Reading"),
            PomodoroTopic(id = "topic_revision", name = "Revision"),
            PomodoroTopic(id = "topic_practice", name = "Practice")
        )
    ),
    PomodoroSubject(
        id = "subj_work",
        name = "Work",
        topics = listOf(
            PomodoroTopic(id = "topic_coding", name = "Coding"),
            PomodoroTopic(id = "topic_writing", name = "Writing")
        )
    )
)

fun defaultPomodoroPresets(): List<PomodoroPreset> = listOf(
    PomodoroPreset(
        id = "classic",
        name = "Classic",
        focusMinutes = 25,
        shortBreakMinutes = 5,
        longBreakMinutes = 15,
        cyclesBeforeLongBreak = 4
    ),
    PomodoroPreset(
        id = "deep",
        name = "Deep 50",
        focusMinutes = 50,
        shortBreakMinutes = 10,
        longBreakMinutes = 20,
        cyclesBeforeLongBreak = 3
    ),
    PomodoroPreset(
        id = "sprint",
        name = "Sprint",
        focusMinutes = 15,
        shortBreakMinutes = 3,
        longBreakMinutes = 10,
        cyclesBeforeLongBreak = 4
    )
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
    SCHEDULED_FOCUS("Scheduled focus"),
    DOWNTIME("Downtime active")
}

sealed interface LauncherRoute {
    data object Home : LauncherRoute
    data object Drawer : LauncherRoute
    data object Wellbeing : LauncherRoute
    data object Focus : LauncherRoute
    data object Scheduler : LauncherRoute
    data object Pomodoro : LauncherRoute
    data object Settings : LauncherRoute
    data object Vault : LauncherRoute
}
