package com.still.launcher

import android.app.Application
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.still.launcher.data.AppRule
import com.still.launcher.data.ClockStyle
import com.still.launcher.data.ColorPalette
import com.still.launcher.data.DowntimeSchedule
import com.still.launcher.data.FocusBlockSchedule
import com.still.launcher.data.FocusSession
import com.still.launcher.data.InstalledApp
import com.still.launcher.data.LaunchDecision
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.data.LauncherRoute
import com.still.launcher.data.NowPlayingState
import com.still.launcher.data.PomodoroActiveState
import com.still.launcher.data.PomodoroPhase
import com.still.launcher.data.PomodoroPreset
import com.still.launcher.data.PomodoroSessionRecord
import com.still.launcher.data.PomodoroSubject
import com.still.launcher.data.PomodoroTopic
import com.still.launcher.data.ThemeMode
import com.still.launcher.data.WellbeingSnapshot
import com.still.launcher.util.BlockPolicyEngine
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SystemStatus(
    val isDefaultHome: Boolean = false,
    val hasUsagePermission: Boolean = false,
    val isBlockerServiceEnabled: Boolean = false,
    val hasMediaAccess: Boolean = false
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as StillApplication
    private val prefsStore = app.preferencesStore
    private val appRepo = app.appRepository
    private val usageRepo = app.usageStatsRepository
    private val mediaRepo = app.mediaRepository

    val nowPlaying: StateFlow<NowPlayingState> = mediaRepo.nowPlaying

    val preferences: StateFlow<LauncherPreferences> = prefsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, LauncherPreferences())

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _wellbeing = MutableStateFlow(
        WellbeingSnapshot(
            hasUsagePermission = false,
            totalTodayMillis = 0L,
            weeklyTrend = emptyList(),
            perAppToday = emptyMap()
        )
    )
    val wellbeing: StateFlow<WellbeingSnapshot> = _wellbeing.asStateFlow()

    private val _systemStatus = MutableStateFlow(SystemStatus())
    val systemStatus: StateFlow<SystemStatus> = _systemStatus.asStateFlow()

    private val _route = MutableStateFlow<LauncherRoute>(LauncherRoute.Home)
    val route: StateFlow<LauncherRoute> = _route.asStateFlow()

    private val _pendingDecision = MutableStateFlow<LaunchDecision?>(null)
    val pendingDecision: StateFlow<LaunchDecision?> = _pendingDecision.asStateFlow()

    private val _selectedAppForOptions = MutableStateFlow<InstalledApp?>(null)
    val selectedAppForOptions: StateFlow<InstalledApp?> = _selectedAppForOptions.asStateFlow()

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private val iconCache = mutableMapOf<String, Drawable?>()

    init {
        refreshAll()
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                _nowMillis.value = now
                checkPomodoroCompletion(now)
                delay(1_000L)
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            prefsStore.pruneExpiredGrants()
            _installedApps.value = appRepo.loadInstalledApps()
            refreshStatusAndUsage()
        }
    }

    fun refreshStatusAndUsage() {
        viewModelScope.launch {
            mediaRepo.refresh()
            val hasUsage = usageRepo.hasUsageStatsPermission()
            _systemStatus.value = SystemStatus(
                isDefaultHome = appRepo.isDefaultLauncher(),
                hasUsagePermission = hasUsage,
                isBlockerServiceEnabled = appRepo.isBlockerServiceEnabled(),
                hasMediaAccess = mediaRepo.hasMediaAccess()
            )
            _wellbeing.value = usageRepo.loadWellbeingSnapshot()
        }
    }

    fun navigate(target: LauncherRoute) {
        _route.value = target
    }

    fun goHome() {
        _pendingDecision.value = null
        _selectedAppForOptions.value = null
        _route.value = LauncherRoute.Home
    }

    fun displayNameFor(appInfo: InstalledApp, prefs: LauncherPreferences = preferences.value): String {
        return prefs.rules[appInfo.packageName]?.alias?.takeIf { it.isNotBlank() } ?: appInfo.label
    }

    fun getAppIcon(packageName: String): Drawable? {
        return iconCache.getOrPut(packageName) { appRepo.loadAppIcon(packageName) }
    }

    fun openAppOptions(appInfo: InstalledApp) {
        _selectedAppForOptions.value = appInfo
    }

    fun closeAppOptions() {
        _selectedAppForOptions.value = null
    }

    fun requestLaunch(appInfo: InstalledApp) {
        val prefs = preferences.value
        val usage = _wellbeing.value.perAppToday[appInfo.packageName]
        val now = System.currentTimeMillis()
        val displayName = displayNameFor(appInfo, prefs)

        val decision = BlockPolicyEngine.evaluate(
            packageName = appInfo.packageName,
            displayName = displayName,
            preferences = prefs,
            usedTodayMillis = usage?.totalTimeMillis ?: 0L,
            opensToday = usage?.openCount ?: 0,
            nowMillis = now,
            ownPackageName = app.packageName,
            isSystemEssential = appInfo.isSystemEssential,
            extraSafePackages = appRepo.getInstalledHomeLauncherPackages()
        )

        when (decision) {
            is LaunchDecision.Allow -> {
                appRepo.launchApp(appInfo.packageName)
            }
            is LaunchDecision.Pause,
            is LaunchDecision.Block -> {
                _pendingDecision.value = decision
            }
        }
    }

    fun dismissDecision() {
        _pendingDecision.value = null
    }

    fun proceedWithIntention(packageName: String, durationMinutes: Int) {
        viewModelScope.launch {
            prefsStore.grantTemporaryAccess(packageName, durationMinutes)
            _pendingDecision.value = null
            appRepo.launchApp(packageName)
        }
    }

    fun overrideBlockTemporarily(packageName: String, durationMinutes: Int = 5) {
        viewModelScope.launch {
            prefsStore.grantTemporaryAccess(packageName, durationMinutes)
            _pendingDecision.value = null
            appRepo.launchApp(packageName)
        }
    }

    // ---- Rule mutations ----

    fun togglePinned(packageName: String) {
        viewModelScope.launch {
            prefsStore.update { prefs ->
                val existing = prefs.rules[packageName] ?: AppRule(packageName = packageName)
                val nextPinned = !existing.isPinned
                val currentPinnedCount = prefs.rules.values.count { it.isPinned && !it.isHidden }
                if (nextPinned && currentPinnedCount >= MAX_PINNED_APPS) {
                    return@update prefs
                }
                val nextOrder = if (nextPinned) {
                    (prefs.rules.values.maxOfOrNull { it.pinOrder } ?: 0) + 1
                } else {
                    0
                }
                val nextMap = prefs.rules.toMutableMap()
                nextMap[packageName] = existing.copy(
                    isPinned = nextPinned,
                    isHidden = if (nextPinned) false else existing.isHidden,
                    pinOrder = nextOrder
                )
                prefs.copy(rules = nextMap)
            }
        }
    }

    fun toggleHidden(packageName: String) {
        viewModelScope.launch {
            prefsStore.updateRule(packageName) { rule ->
                val nextHidden = !rule.isHidden
                rule.copy(
                    isHidden = nextHidden,
                    isPinned = if (nextHidden) false else rule.isPinned
                )
            }
        }
    }

    fun toggleBlocked(packageName: String) {
        viewModelScope.launch {
            prefsStore.updateRule(packageName) { it.copy(isBlocked = !it.isBlocked) }
        }
    }

    fun toggleMindfulPause(packageName: String) {
        viewModelScope.launch {
            prefsStore.updateRule(packageName) { it.copy(mindfulPauseEnabled = !it.mindfulPauseEnabled) }
        }
    }

    fun toggleAllowedInFocus(packageName: String) {
        viewModelScope.launch {
            prefsStore.updateRule(packageName) { it.copy(allowedInFocus = !it.allowedInFocus) }
        }
    }

    fun setDailyLimit(packageName: String, minutes: Int?) {
        viewModelScope.launch {
            prefsStore.updateRule(packageName) { it.copy(dailyLimitMinutes = minutes?.takeIf { m -> m > 0 }) }
        }
    }

    fun setAlias(packageName: String, alias: String?) {
        viewModelScope.launch {
            prefsStore.updateRule(packageName) { it.copy(alias = alias?.trim()?.takeIf { s -> s.isNotEmpty() }) }
        }
    }

    // ---- Focus & Downtime ----

    fun startFocusSession(label: String, durationMinutes: Int, strictLock: Boolean) {
        val now = System.currentTimeMillis()
        val end = now + durationMinutes.coerceIn(5, 480) * 60_000L
        viewModelScope.launch {
            prefsStore.update { prefs ->
                val allowed = prefs.rules.filterValues { it.allowedInFocus }.keys
                prefs.copy(
                    focusSession = FocusSession(
                        label = label.ifBlank { "Focus" },
                        startEpochMillis = now,
                        endEpochMillis = end,
                        strictLock = strictLock,
                        allowedPackages = allowed
                    )
                )
            }
        }
    }

    fun endFocusSession() {
        viewModelScope.launch {
            prefsStore.update { prefs ->
                if (prefs.focusSession.strictLock && prefs.focusSession.isActive(System.currentTimeMillis())) {
                    prefs
                } else {
                    prefs.copy(focusSession = FocusSession())
                }
            }
        }
    }

    fun updateDowntime(transform: (DowntimeSchedule) -> DowntimeSchedule) {
        viewModelScope.launch {
            prefsStore.update { prefs -> prefs.copy(downtime = transform(prefs.downtime)) }
        }
    }

    fun addCustomFocusPreset(minutes: Int) = viewModelScope.launch {
        val clamped = minutes.coerceIn(1, 480)
        prefsStore.update { prefs ->
            val next = (prefs.customFocusPresets + clamped).distinct().sorted().takeLast(6)
            prefs.copy(customFocusPresets = next)
        }
    }

    fun removeCustomFocusPreset(minutes: Int) = viewModelScope.launch {
        prefsStore.update { prefs ->
            prefs.copy(customFocusPresets = prefs.customFocusPresets.filterNot { it == minutes })
        }
    }

    // ---- Scheduled Daily Focus Blocks ----

    fun saveFocusBlock(block: FocusBlockSchedule) = viewModelScope.launch {
        val cleaned = block.copy(
            id = block.id.ifBlank { "sched_${UUID.randomUUID().toString().take(8)}" },
            title = block.title.trim().ifEmpty { "Focus Block" }.take(32),
            activeDays = block.activeDays.ifEmpty { setOf(1, 2, 3, 4, 5) }
        )
        prefsStore.update { prefs ->
            val exists = prefs.scheduledFocusBlocks.any { it.id == cleaned.id }
            val next = if (exists) {
                prefs.scheduledFocusBlocks.map { if (it.id == cleaned.id) cleaned else it }
            } else {
                prefs.scheduledFocusBlocks + cleaned
            }.sortedBy { it.startMinutesOfDay }
            prefs.copy(scheduledFocusBlocks = next)
        }
    }

    fun toggleFocusBlockEnabled(blockId: String, enabled: Boolean) = viewModelScope.launch {
        prefsStore.update { prefs ->
            val next = prefs.scheduledFocusBlocks.map { block ->
                if (block.id == blockId) {
                    if (block.strictLock && !enabled &&
                        com.still.launcher.util.FocusScheduleEngine.isBlockActiveAt(block, System.currentTimeMillis())
                    ) {
                        block
                    } else {
                        block.copy(enabled = enabled, skippedDateEpochDay = null)
                    }
                } else block
            }
            prefs.copy(scheduledFocusBlocks = next)
        }
    }

    fun skipFocusBlockToday(blockId: String) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val zone = java.time.ZoneId.systemDefault()
        val local = java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), zone)
        val todayEpoch = local.toLocalDate().toEpochDay()
        prefsStore.update { prefs ->
            val next = prefs.scheduledFocusBlocks.map { block ->
                if (block.id == blockId && !block.strictLock) {
                    val minutesNow = local.hour * 60 + local.minute
                    val skipEpoch = if (block.startMinutesOfDay > block.endMinutesOfDay && minutesNow < block.endMinutesOfDay) {
                        todayEpoch - 1
                    } else {
                        todayEpoch
                    }
                    block.copy(skippedDateEpochDay = skipEpoch)
                } else block
            }
            prefs.copy(scheduledFocusBlocks = next)
        }
    }

    fun resumeSkippedFocusBlock(blockId: String) = viewModelScope.launch {
        prefsStore.update { prefs ->
            val next = prefs.scheduledFocusBlocks.map { block ->
                if (block.id == blockId) block.copy(skippedDateEpochDay = null) else block
            }
            prefs.copy(scheduledFocusBlocks = next)
        }
    }

    fun duplicateFocusBlock(blockId: String) = viewModelScope.launch {
        prefsStore.update { prefs ->
            val source = prefs.scheduledFocusBlocks.find { it.id == blockId } ?: return@update prefs
            val copy = source.copy(
                id = "sched_${UUID.randomUUID().toString().take(8)}",
                title = "${source.title.take(26)} (copy)",
                skippedDateEpochDay = null
            )
            prefs.copy(scheduledFocusBlocks = (prefs.scheduledFocusBlocks + copy).sortedBy { it.startMinutesOfDay })
        }
    }

    fun deleteFocusBlock(blockId: String) = viewModelScope.launch {
        prefsStore.update { prefs ->
            val target = prefs.scheduledFocusBlocks.find { it.id == blockId } ?: return@update prefs
            if (target.strictLock &&
                com.still.launcher.util.FocusScheduleEngine.isBlockActiveAt(target, System.currentTimeMillis())
            ) {
                return@update prefs
            }
            prefs.copy(scheduledFocusBlocks = prefs.scheduledFocusBlocks.filterNot { it.id == blockId })
        }
    }

    // ---- Pomodoro Timer & Subject/Topic management ----

    @Volatile
    private var completingPhaseEndMillis: Long = -1L

    private fun checkPomodoroCompletion(nowMillis: Long) {
        val state = preferences.value.pomodoroState
        if (!state.isRunning || state.isPaused || state.phaseEndEpochMillis <= 0L) return
        if (nowMillis < state.phaseEndEpochMillis) return
        if (completingPhaseEndMillis == state.phaseEndEpochMillis) return
        completingPhaseEndMillis = state.phaseEndEpochMillis
        advancePomodoroPhase(completed = true, nowMillis = nowMillis)
    }

    fun selectPomodoroSubject(subjectId: String?, topicId: String? = null) = viewModelScope.launch {
        prefsStore.update { prefs ->
            val subject = prefs.pomodoroSubjects.find { it.id == subjectId }
            val topic = subject?.topics?.find { it.id == topicId } ?: subject?.topics?.firstOrNull()
            prefs.copy(
                pomodoroState = prefs.pomodoroState.copy(
                    subjectId = subject?.id,
                    subjectName = subject?.name ?: "General",
                    topicId = topic?.id,
                    topicName = topic?.name ?: "Focus"
                )
            )
        }
    }

    fun selectPomodoroTopic(subjectId: String?, topicId: String?) = viewModelScope.launch {
        prefsStore.update { prefs ->
            val subject = prefs.pomodoroSubjects.find { it.id == subjectId }
            val topic = subject?.topics?.find { it.id == topicId }
            prefs.copy(
                pomodoroState = prefs.pomodoroState.copy(
                    subjectId = subject?.id,
                    subjectName = subject?.name ?: prefs.pomodoroState.subjectName,
                    topicId = topic?.id,
                    topicName = topic?.name ?: "Focus"
                )
            )
        }
    }

    fun applyPomodoroPreset(preset: PomodoroPreset) = viewModelScope.launch {
        prefsStore.update { prefs ->
            if (prefs.pomodoroState.hasSessionStarted()) return@update prefs
            prefs.copy(
                pomodoroState = prefs.pomodoroState.copy(
                    presetId = preset.id,
                    focusMinutes = preset.focusMinutes.coerceIn(1, 180),
                    shortBreakMinutes = preset.shortBreakMinutes.coerceIn(1, 60),
                    longBreakMinutes = preset.longBreakMinutes.coerceIn(1, 90),
                    cyclesBeforeLongBreak = preset.cyclesBeforeLongBreak.coerceIn(1, 12)
                )
            )
        }
    }

    fun setCustomPomodoroDurations(
        focusMinutes: Int,
        shortBreakMinutes: Int,
        longBreakMinutes: Int,
        cyclesBeforeLongBreak: Int,
        saveAsPresetName: String? = null
    ) = viewModelScope.launch {
        val f = focusMinutes.coerceIn(1, 180)
        val sb = shortBreakMinutes.coerceIn(1, 60)
        val lb = longBreakMinutes.coerceIn(1, 90)
        val cycles = cyclesBeforeLongBreak.coerceIn(1, 12)
        prefsStore.update { prefs ->
            var nextPresets = prefs.pomodoroPresets
            var nextPresetId = "custom"
            val trimmedName = saveAsPresetName?.trim()?.takeIf { it.isNotEmpty() }
            if (trimmedName != null) {
                val created = PomodoroPreset(
                    id = "preset_${UUID.randomUUID().toString().take(8)}",
                    name = trimmedName,
                    focusMinutes = f,
                    shortBreakMinutes = sb,
                    longBreakMinutes = lb,
                    cyclesBeforeLongBreak = cycles
                )
                nextPresets = prefs.pomodoroPresets + created
                nextPresetId = created.id
            }
            prefs.copy(
                pomodoroPresets = nextPresets,
                pomodoroState = prefs.pomodoroState.copy(
                    presetId = nextPresetId,
                    focusMinutes = f,
                    shortBreakMinutes = sb,
                    longBreakMinutes = lb,
                    cyclesBeforeLongBreak = cycles
                )
            )
        }
    }

    fun setPomodoroBlockApps(enabled: Boolean) = viewModelScope.launch {
        prefsStore.update { prefs ->
            prefs.copy(pomodoroState = prefs.pomodoroState.copy(blockAppsDuringFocus = enabled))
        }
    }

    fun startPomodoro() = viewModelScope.launch {
        val now = System.currentTimeMillis()
        completingPhaseEndMillis = -1L
        prefsStore.update { prefs ->
            val current = prefs.pomodoroState
            val durationMillis = if (current.isPaused && current.remainingWhenPausedMillis > 0L) {
                current.remainingWhenPausedMillis
            } else {
                current.currentPhaseDurationMinutes() * 60_000L
            }
            val startMillis = if (current.isPaused && current.phaseStartEpochMillis > 0L) {
                current.phaseStartEpochMillis
            } else {
                now
            }
            val endMillis = now + durationMillis

            val nextFocusSession = if (current.blockAppsDuringFocus && current.phase == PomodoroPhase.FOCUS) {
                val allowed = prefs.rules.filterValues { it.allowedInFocus }.keys
                FocusSession(
                    label = "${current.subjectName} · ${current.topicName}",
                    startEpochMillis = startMillis,
                    endEpochMillis = endMillis,
                    strictLock = false,
                    allowedPackages = allowed
                )
            } else {
                prefs.focusSession
            }

            prefs.copy(
                focusSession = nextFocusSession,
                pomodoroState = current.copy(
                    isRunning = true,
                    isPaused = false,
                    phaseStartEpochMillis = startMillis,
                    phaseEndEpochMillis = endMillis,
                    remainingWhenPausedMillis = 0L
                )
            )
        }
    }

    fun pausePomodoro() = viewModelScope.launch {
        val now = System.currentTimeMillis()
        prefsStore.update { prefs ->
            val current = prefs.pomodoroState
            if (!current.isRunning) return@update prefs
            val remaining = (current.phaseEndEpochMillis - now).coerceAtLeast(1_000L)
            prefs.copy(
                pomodoroState = current.copy(
                    isRunning = false,
                    isPaused = true,
                    remainingWhenPausedMillis = remaining
                )
            )
        }
    }

    fun skipPomodoroPhase() = advancePomodoroPhase(completed = false, nowMillis = System.currentTimeMillis())

    fun completePomodoroRoundEarly() = advancePomodoroPhase(completed = true, nowMillis = System.currentTimeMillis())

    fun resetPomodoro() = viewModelScope.launch {
        completingPhaseEndMillis = -1L
        prefsStore.update { prefs ->
            val current = prefs.pomodoroState
            val clearFocus = current.blockAppsDuringFocus && current.phase == PomodoroPhase.FOCUS
            prefs.copy(
                focusSession = if (clearFocus) FocusSession() else prefs.focusSession,
                pomodoroState = current.copy(
                    phase = PomodoroPhase.FOCUS,
                    isRunning = false,
                    isPaused = false,
                    phaseStartEpochMillis = 0L,
                    phaseEndEpochMillis = 0L,
                    remainingWhenPausedMillis = 0L,
                    completedRoundsInCycle = 0
                )
            )
        }
    }

    private fun advancePomodoroPhase(completed: Boolean, nowMillis: Long) = viewModelScope.launch {
        prefsStore.update { prefs ->
            val current = prefs.pomodoroState
            val wasFocus = current.phase == PomodoroPhase.FOCUS

            // Record focus sessions into history if they actually started
            val nextHistory = if (wasFocus && (current.isRunning || current.isPaused)) {
                val plannedSec = current.focusMinutes * 60
                val elapsedSec = if (completed && !current.isPaused && nowMillis >= current.phaseEndEpochMillis) {
                    plannedSec
                } else {
                    val remaining = current.remainingMillis(nowMillis)
                    ((plannedSec * 1000L - remaining) / 1000L).toInt().coerceIn(0, plannedSec)
                }
                if (completed || elapsedSec >= 30) {
                    val record = PomodoroSessionRecord(
                        id = UUID.randomUUID().toString(),
                        subjectId = current.subjectId,
                        subjectName = current.subjectName.ifBlank { "General" },
                        topicId = current.topicId,
                        topicName = current.topicName.ifBlank { "Focus" },
                        startedAtMillis = current.phaseStartEpochMillis.takeIf { it > 0L } ?: (nowMillis - elapsedSec * 1000L),
                        endedAtMillis = nowMillis,
                        plannedMinutes = current.focusMinutes,
                        actualSeconds = elapsedSec.coerceAtLeast(if (completed) 60 else 0),
                        completed = completed
                    )
                    (prefs.pomodoroHistory + record).takeLast(500)
                } else {
                    prefs.pomodoroHistory
                }
            } else {
                prefs.pomodoroHistory
            }

            val nextPhase: PomodoroPhase
            val nextRounds: Int
            if (wasFocus) {
                val completedInCycle = if (completed) current.completedRoundsInCycle + 1 else current.completedRoundsInCycle
                if (completed && completedInCycle >= current.cyclesBeforeLongBreak) {
                    nextPhase = PomodoroPhase.LONG_BREAK
                    nextRounds = 0
                } else {
                    nextPhase = PomodoroPhase.SHORT_BREAK
                    nextRounds = completedInCycle
                }
            } else {
                nextPhase = PomodoroPhase.FOCUS
                nextRounds = current.completedRoundsInCycle
            }

            val clearFocus = current.blockAppsDuringFocus && wasFocus
            completingPhaseEndMillis = -1L

            prefs.copy(
                focusSession = if (clearFocus) FocusSession() else prefs.focusSession,
                pomodoroHistory = nextHistory,
                pomodoroState = current.copy(
                    phase = nextPhase,
                    isRunning = false,
                    isPaused = false,
                    completedRoundsInCycle = nextRounds,
                    phaseStartEpochMillis = 0L,
                    phaseEndEpochMillis = 0L,
                    remainingWhenPausedMillis = 0L
                )
            )
        }
    }

    fun addPomodoroSubject(name: String) = viewModelScope.launch {
        val trimmed = name.trim().take(32)
        if (trimmed.isEmpty()) return@launch
        prefsStore.update { prefs ->
            val newSubject = PomodoroSubject(
                id = "subj_${UUID.randomUUID().toString().take(8)}",
                name = trimmed,
                topics = emptyList()
            )
            prefs.copy(pomodoroSubjects = prefs.pomodoroSubjects + newSubject)
        }
    }

    fun deletePomodoroSubject(subjectId: String) = viewModelScope.launch {
        prefsStore.update { prefs ->
            val remaining = prefs.pomodoroSubjects.filterNot { it.id == subjectId }
            val current = prefs.pomodoroState
            val nextState = if (current.subjectId == subjectId) {
                val fallback = remaining.firstOrNull()
                val fallbackTopic = fallback?.topics?.firstOrNull()
                current.copy(
                    subjectId = fallback?.id,
                    subjectName = fallback?.name ?: "General",
                    topicId = fallbackTopic?.id,
                    topicName = fallbackTopic?.name ?: "Focus"
                )
            } else current
            prefs.copy(pomodoroSubjects = remaining, pomodoroState = nextState)
        }
    }

    fun addPomodoroTopic(subjectId: String, name: String) = viewModelScope.launch {
        val trimmed = name.trim().take(36)
        if (trimmed.isEmpty()) return@launch
        prefsStore.update { prefs ->
            val newTopic = PomodoroTopic(
                id = "topic_${UUID.randomUUID().toString().take(8)}",
                name = trimmed
            )
            val updatedSubjects = prefs.pomodoroSubjects.map { subject ->
                if (subject.id == subjectId) {
                    subject.copy(topics = subject.topics + newTopic)
                } else {
                    subject
                }
            }
            prefs.copy(pomodoroSubjects = updatedSubjects)
        }
    }

    fun deletePomodoroTopic(subjectId: String, topicId: String) = viewModelScope.launch {
        prefsStore.update { prefs ->
            val updatedSubjects = prefs.pomodoroSubjects.map { subject ->
                if (subject.id == subjectId) {
                    subject.copy(topics = subject.topics.filterNot { it.id == topicId })
                } else {
                    subject
                }
            }
            val current = prefs.pomodoroState
            val nextState = if (current.topicId == topicId) {
                current.copy(topicId = null, topicName = "Focus")
            } else current
            prefs.copy(pomodoroSubjects = updatedSubjects, pomodoroState = nextState)
        }
    }

    fun deletePomodoroHistoryRecord(recordId: String) = viewModelScope.launch {
        prefsStore.update { prefs ->
            prefs.copy(pomodoroHistory = prefs.pomodoroHistory.filterNot { it.id == recordId })
        }
    }

    // ---- Preferences ----

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        prefsStore.update { it.copy(themeMode = mode) }
    }

    fun setPalette(palette: ColorPalette) = viewModelScope.launch {
        prefsStore.update { it.copy(palette = palette) }
    }

    fun setClockStyle(style: ClockStyle) = viewModelScope.launch {
        prefsStore.update { it.copy(clockStyle = style) }
    }

    fun setDailyBudget(minutes: Int) = viewModelScope.launch {
        prefsStore.update { it.copy(dailyBudgetMinutes = minutes.coerceIn(15, 720)) }
    }

    fun setPauseDuration(seconds: Int) = viewModelScope.launch {
        prefsStore.update { it.copy(pauseDurationSeconds = seconds.coerceIn(5, 30)) }
    }

    fun setUse24Hour(use24Hour: Boolean) = viewModelScope.launch {
        prefsStore.update { it.copy(use24HourClock = use24Hour) }
    }

    fun setShowIconsInDrawer(show: Boolean) = viewModelScope.launch {
        prefsStore.update { it.copy(showIconsInDrawer = show) }
    }

    fun setShowScreenTimeOnHome(show: Boolean) = viewModelScope.launch {
        prefsStore.update { it.copy(showScreenTimeOnHome = show) }
    }

    fun setShowMusicWidgetOnHome(show: Boolean) = viewModelScope.launch {
        prefsStore.update { it.copy(showMusicWidgetOnHome = show) }
    }

    fun setOnlyShowMusicWidgetWhenPlaying(onlyWhenPlaying: Boolean) = viewModelScope.launch {
        prefsStore.update { it.copy(onlyShowMusicWidgetWhenPlaying = onlyWhenPlaying) }
    }

    fun mediaPlayPause() = mediaRepo.playPause()
    fun mediaSkipNext() = mediaRepo.skipNext()
    fun mediaSkipPrevious() = mediaRepo.skipPrevious()
    fun openActivePlayer() = mediaRepo.openActivePlayer()
    fun openMediaAccessSettings() = mediaRepo.openNotificationListenerSettings()

    fun setStrictMode(enabled: Boolean) = viewModelScope.launch {
        prefsStore.update { it.copy(strictMode = enabled) }
    }

    fun setVaultPin(pin: String?) = viewModelScope.launch {
        prefsStore.update { it.copy(vaultPin = pin?.takeIf { p -> p.length == 4 }) }
    }

    fun setRequireHoldForVault(required: Boolean) = viewModelScope.launch {
        prefsStore.update { it.copy(requireHoldForVault = required) }
    }

    fun dismissOnboarding() = viewModelScope.launch {
        prefsStore.update { it.copy(onboardingDismissed = true) }
    }

    // ---- Quick launcher actions ----
    fun openDialer() = appRepo.openDialer()
    fun openMessages() = appRepo.openMessages()
    fun openCamera() = appRepo.openCamera()
    fun openClock() = appRepo.openClock()
    fun openCalendar() = appRepo.openCalendar()
    fun openAppInfo(pkg: String) = appRepo.openAppInfo(pkg)
    fun requestUninstall(pkg: String) = appRepo.requestUninstall(pkg)
    fun openUsageAccessSettings() = appRepo.openUsageAccessSettings()
    fun openAccessibilitySettings() = appRepo.openAccessibilitySettings()
    fun openDefaultHomeSettings() = appRepo.openDefaultHomeSettings()

    companion object {
        const val MAX_PINNED_APPS = 6
    }
}
