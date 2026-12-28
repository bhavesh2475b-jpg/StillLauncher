package com.still.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.still.launcher.data.AppRule
import com.still.launcher.data.LaunchDecision
import com.still.launcher.data.LauncherRoute
import com.still.launcher.ui.components.AppActionSheet
import com.still.launcher.ui.screens.AppDrawerScreen
import com.still.launcher.ui.screens.BlockedAppOverlay
import com.still.launcher.ui.screens.FocusScreen
import com.still.launcher.ui.screens.HomeScreen
import com.still.launcher.ui.screens.MindfulPauseOverlay
import com.still.launcher.ui.screens.PomodoroScreen
import com.still.launcher.ui.screens.SchedulerScreen
import com.still.launcher.ui.screens.SettingsScreen
import com.still.launcher.ui.screens.VaultScreen
import com.still.launcher.ui.screens.WellbeingScreen
import com.still.launcher.ui.theme.StillTheme
import com.still.launcher.util.BlockPolicyEngine
import com.still.launcher.util.FocusScheduleEngine

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StillLauncherRoot(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAll()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.goHome()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StillLauncherRoot(viewModel: LauncherViewModel) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val wellbeing by viewModel.wellbeing.collectAsStateWithLifecycle()
    val nowPlaying by viewModel.nowPlaying.collectAsStateWithLifecycle()
    val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()
    val route by viewModel.route.collectAsStateWithLifecycle()
    val pendingDecision by viewModel.pendingDecision.collectAsStateWithLifecycle()
    val selectedApp by viewModel.selectedAppForOptions.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()

    val activeScheduled = FocusScheduleEngine.activeBlockAt(preferences.scheduledFocusBlocks, nowMillis)
    val nightCalmActive = (preferences.downtime.dimToMonochrome &&
        BlockPolicyEngine.isDowntimeActive(preferences.downtime, nowMillis)) ||
        (activeScheduled?.block?.dimToMonochrome == true)

    // Handle back button intentionally: always return home instead of exiting a launcher
    BackHandler(enabled = pendingDecision != null || route != LauncherRoute.Home) {
        when {
            pendingDecision != null -> viewModel.dismissDecision()
            route == LauncherRoute.Vault -> viewModel.navigate(LauncherRoute.Settings)
            route == LauncherRoute.Scheduler -> viewModel.navigate(LauncherRoute.Focus)
            else -> viewModel.goHome()
        }
    }

    StillTheme(
        themeMode = preferences.themeMode,
        palette = preferences.palette,
        nightCalmActive = nightCalmActive
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
                val effectSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        (slideInVertically(animationSpec = spatialSpec) { it / 16 } +
                            fadeIn(animationSpec = effectSpec))
                            .togetherWith(
                                slideOutVertically(animationSpec = spatialSpec) { -it / 24 } +
                                    fadeOut(animationSpec = effectSpec)
                            )
                    },
                    label = "launcherRoute"
                ) { currentRoute ->
                    when (currentRoute) {
                        LauncherRoute.Home -> HomeScreen(
                            nowMillis = nowMillis,
                            preferences = preferences,
                            installedApps = installedApps,
                            wellbeing = wellbeing,
                            nowPlaying = nowPlaying,
                            systemStatus = systemStatus,
                            onLaunchApp = viewModel::requestLaunch,
                            onAppLongPress = viewModel::openAppOptions,
                            onOpenDrawer = { viewModel.navigate(LauncherRoute.Drawer) },
                            onOpenWellbeing = { viewModel.navigate(LauncherRoute.Wellbeing) },
                            onOpenFocus = { viewModel.navigate(LauncherRoute.Focus) },
                            onOpenScheduler = { viewModel.navigate(LauncherRoute.Scheduler) },
                            onOpenPomodoro = { viewModel.navigate(LauncherRoute.Pomodoro) },
                            onOpenSettings = { viewModel.navigate(LauncherRoute.Settings) },
                            onOpenClock = viewModel::openClock,
                            onOpenCalendar = viewModel::openCalendar,
                            onOpenDialer = viewModel::openDialer,
                            onOpenMessages = viewModel::openMessages,
                            onOpenCamera = viewModel::openCamera,
                            onRequestDefaultHome = viewModel::openDefaultHomeSettings,
                            onDismissOnboarding = viewModel::dismissOnboarding,
                            onSetClockStyle = viewModel::setClockStyle,
                            onSetShowMusicWidget = viewModel::setShowMusicWidgetOnHome,
                            onSetOnlyShowMusicWhenPlaying = viewModel::setOnlyShowMusicWidgetWhenPlaying,
                            onSetShowScreenTimeCard = viewModel::setShowScreenTimeOnHome,
                            onMediaPlayPause = viewModel::mediaPlayPause,
                            onMediaSkipPrevious = viewModel::mediaSkipPrevious,
                            onMediaSkipNext = viewModel::mediaSkipNext,
                            onOpenActivePlayer = viewModel::openActivePlayer,
                            onRequestMediaAccess = viewModel::openMediaAccessSettings
                        )

                        LauncherRoute.Drawer -> AppDrawerScreen(
                            installedApps = installedApps,
                            preferences = preferences,
                            wellbeing = wellbeing,
                            getIcon = viewModel::getAppIcon,
                            onLaunchApp = viewModel::requestLaunch,
                            onOpenOptions = viewModel::openAppOptions,
                            onBack = viewModel::goHome
                        )

                        LauncherRoute.Wellbeing -> WellbeingScreen(
                            wellbeing = wellbeing,
                            preferences = preferences,
                            installedApps = installedApps,
                            systemStatus = systemStatus,
                            onOpenAppOptions = viewModel::openAppOptions,
                            onOpenUsageAccess = viewModel::openUsageAccessSettings,
                            onOpenAccessibility = viewModel::openAccessibilitySettings,
                            onOpenSettings = { viewModel.navigate(LauncherRoute.Settings) },
                            onBack = viewModel::goHome
                        )

                        LauncherRoute.Focus -> FocusScreen(
                            nowMillis = nowMillis,
                            preferences = preferences,
                            onStartFocus = viewModel::startFocusSession,
                            onEndFocus = viewModel::endFocusSession,
                            onUpdateDowntime = viewModel::updateDowntime,
                            onAddCustomPreset = viewModel::addCustomFocusPreset,
                            onRemoveCustomPreset = viewModel::removeCustomFocusPreset,
                            onOpenPomodoro = { viewModel.navigate(LauncherRoute.Pomodoro) },
                            onOpenScheduler = { viewModel.navigate(LauncherRoute.Scheduler) },
                            onBack = viewModel::goHome
                        )

                        LauncherRoute.Scheduler -> SchedulerScreen(
                            nowMillis = nowMillis,
                            preferences = preferences,
                            installedApps = installedApps,
                            onSaveBlock = viewModel::saveFocusBlock,
                            onToggleBlock = viewModel::toggleFocusBlockEnabled,
                            onSkipToday = viewModel::skipFocusBlockToday,
                            onResumeToday = viewModel::resumeSkippedFocusBlock,
                            onDuplicateBlock = viewModel::duplicateFocusBlock,
                            onDeleteBlock = viewModel::deleteFocusBlock,
                            onStartLinkedPomodoro = { subjectName ->
                                val match = preferences.pomodoroSubjects.find { it.name == subjectName }
                                if (match != null) viewModel.selectPomodoroSubject(match.id)
                                viewModel.navigate(LauncherRoute.Pomodoro)
                            },
                            onBack = { viewModel.navigate(LauncherRoute.Focus) }
                        )

                        LauncherRoute.Pomodoro -> PomodoroScreen(
                            nowMillis = nowMillis,
                            preferences = preferences,
                            onSelectSubject = viewModel::selectPomodoroSubject,
                            onSelectTopic = viewModel::selectPomodoroTopic,
                            onApplyPreset = viewModel::applyPomodoroPreset,
                            onSetCustomDurations = viewModel::setCustomPomodoroDurations,
                            onSetBlockApps = viewModel::setPomodoroBlockApps,
                            onStart = viewModel::startPomodoro,
                            onPause = viewModel::pausePomodoro,
                            onSkip = viewModel::skipPomodoroPhase,
                            onCompleteEarly = viewModel::completePomodoroRoundEarly,
                            onReset = viewModel::resetPomodoro,
                            onAddSubject = viewModel::addPomodoroSubject,
                            onDeleteSubject = viewModel::deletePomodoroSubject,
                            onAddTopic = viewModel::addPomodoroTopic,
                            onDeleteTopic = viewModel::deletePomodoroTopic,
                            onDeleteRecord = viewModel::deletePomodoroHistoryRecord,
                            onBack = viewModel::goHome
                        )

                        LauncherRoute.Settings -> SettingsScreen(
                            nowMillis = nowMillis,
                            preferences = preferences,
                            systemStatus = systemStatus,
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetPalette = viewModel::setPalette,
                            onSetClockStyle = viewModel::setClockStyle,
                            onSetDailyBudget = viewModel::setDailyBudget,
                            onSetPauseDuration = viewModel::setPauseDuration,
                            onSetUse24Hour = viewModel::setUse24Hour,
                            onSetShowIconsInDrawer = viewModel::setShowIconsInDrawer,
                            onSetShowScreenTimeOnHome = viewModel::setShowScreenTimeOnHome,
                            onSetShowMusicWidgetOnHome = viewModel::setShowMusicWidgetOnHome,
                            onSetOnlyShowMusicWidgetWhenPlaying = viewModel::setOnlyShowMusicWidgetWhenPlaying,
                            onSetStrictMode = viewModel::setStrictMode,
                            onSetVaultPin = viewModel::setVaultPin,
                            onSetRequireHoldForVault = viewModel::setRequireHoldForVault,
                            onOpenVault = { viewModel.navigate(LauncherRoute.Vault) },
                            onOpenPomodoro = { viewModel.navigate(LauncherRoute.Pomodoro) },
                            onOpenScheduler = { viewModel.navigate(LauncherRoute.Scheduler) },
                            onOpenDefaultHome = viewModel::openDefaultHomeSettings,
                            onOpenUsageAccess = viewModel::openUsageAccessSettings,
                            onOpenAccessibility = viewModel::openAccessibilitySettings,
                            onOpenMediaAccess = viewModel::openMediaAccessSettings,
                            onBack = viewModel::goHome
                        )

                        LauncherRoute.Vault -> VaultScreen(
                            installedApps = installedApps,
                            preferences = preferences,
                            onLaunchApp = viewModel::requestLaunch,
                            onUnhideApp = viewModel::toggleHidden,
                            onOpenOptions = viewModel::openAppOptions,
                            onBack = { viewModel.navigate(LauncherRoute.Settings) }
                        )
                    }
                }

                // Active mindful pause or block interception overlay
                when (val decision = pendingDecision) {
                    is LaunchDecision.Pause -> MindfulPauseOverlay(
                        decision = decision,
                        onCancel = viewModel::dismissDecision,
                        onProceed = { minutes -> viewModel.proceedWithIntention(decision.packageName, minutes) }
                    )
                    is LaunchDecision.Block -> BlockedAppOverlay(
                        decision = decision,
                        onGoHome = viewModel::dismissDecision,
                        onOverride = { viewModel.overrideBlockTemporarily(decision.packageName, 5) }
                    )
                    LaunchDecision.Allow, null -> Unit
                }

                // Per-app rule bottom sheet
                val activeApp = selectedApp
                if (activeApp != null) {
                    val rule = preferences.rules[activeApp.packageName] ?: AppRule(activeApp.packageName)
                    val usage = wellbeing.perAppToday[activeApp.packageName]
                    AppActionSheet(
                        app = activeApp,
                        rule = rule,
                        usedTodayMillis = usage?.totalTimeMillis ?: 0L,
                        opensToday = usage?.openCount ?: 0,
                        onDismiss = viewModel::closeAppOptions,
                        onTogglePin = { viewModel.togglePinned(activeApp.packageName) },
                        onToggleHidden = { viewModel.toggleHidden(activeApp.packageName) },
                        onToggleBlocked = { viewModel.toggleBlocked(activeApp.packageName) },
                        onToggleMindfulPause = { viewModel.toggleMindfulPause(activeApp.packageName) },
                        onToggleAllowedInFocus = { viewModel.toggleAllowedInFocus(activeApp.packageName) },
                        onSetDailyLimit = { minutes -> viewModel.setDailyLimit(activeApp.packageName, minutes) },
                        onSetAlias = { alias -> viewModel.setAlias(activeApp.packageName, alias) },
                        onOpenAppInfo = { viewModel.openAppInfo(activeApp.packageName) },
                        onUninstall = { viewModel.requestUninstall(activeApp.packageName) }
                    )
                }
            }
        }
    }
}
