package com.still.launcher

import android.app.Application
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.still.launcher.data.AppRule
import com.still.launcher.data.ClockStyle
import com.still.launcher.data.ColorPalette
import com.still.launcher.data.DowntimeSchedule
import com.still.launcher.data.FocusSession
import com.still.launcher.data.InstalledApp
import com.still.launcher.data.LaunchDecision
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.data.LauncherRoute
import com.still.launcher.data.ThemeMode
import com.still.launcher.data.WellbeingSnapshot
import com.still.launcher.util.BlockPolicyEngine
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
    val isBlockerServiceEnabled: Boolean = false
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as StillApplication
    private val prefsStore = app.preferencesStore
    private val appRepo = app.appRepository
    private val usageRepo = app.usageStatsRepository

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
                _nowMillis.value = System.currentTimeMillis()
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
            val hasUsage = usageRepo.hasUsageStatsPermission()
            _systemStatus.value = SystemStatus(
                isDefaultHome = appRepo.isDefaultLauncher(),
                hasUsagePermission = hasUsage,
                isBlockerServiceEnabled = appRepo.isBlockerServiceEnabled()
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
            isSystemEssential = appInfo.isSystemEssential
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
