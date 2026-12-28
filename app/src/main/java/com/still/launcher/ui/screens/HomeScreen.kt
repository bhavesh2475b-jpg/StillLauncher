package com.still.launcher.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.still.launcher.SystemStatus
import com.still.launcher.data.ClockStyle
import com.still.launcher.data.InstalledApp
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.data.NowPlayingState
import com.still.launcher.data.WellbeingSnapshot
import com.still.launcher.ui.components.ClockStylePickerSheet
import com.still.launcher.ui.components.ExpressiveClock
import com.still.launcher.ui.components.ExpressiveMusicWidget
import com.still.launcher.ui.components.ExpressiveScreenTimeBar
import com.still.launcher.ui.components.ExpressiveShapeBadge
import com.still.launcher.ui.components.FloatingToolbarDock
import com.still.launcher.ui.components.HomeWidgetsSheet
import com.still.launcher.ui.components.StatusPill
import com.still.launcher.util.BlockPolicyEngine
import com.still.launcher.util.FocusScheduleEngine
import com.still.launcher.util.TimeFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    nowMillis: Long,
    preferences: LauncherPreferences,
    installedApps: List<InstalledApp>,
    wellbeing: WellbeingSnapshot,
    nowPlaying: NowPlayingState,
    systemStatus: SystemStatus,
    onLaunchApp: (InstalledApp) -> Unit,
    onAppLongPress: (InstalledApp) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenWellbeing: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenScheduler: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenClock: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenDialer: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenCamera: () -> Unit,
    onRequestDefaultHome: () -> Unit,
    onDismissOnboarding: () -> Unit,
    onSetClockStyle: (ClockStyle) -> Unit,
    onSetShowMusicWidget: (Boolean) -> Unit,
    onSetOnlyShowMusicWhenPlaying: (Boolean) -> Unit,
    onSetShowScreenTimeCard: (Boolean) -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaSkipPrevious: () -> Unit,
    onMediaSkipNext: () -> Unit,
    onOpenActivePlayer: () -> Unit,
    onRequestMediaAccess: () -> Unit
) {
    val localDateTime = remember(nowMillis / 60_000L) {
        LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())
    }
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
    }
    var showClockPicker by remember { mutableStateOf(false) }
    var showWidgetsSheet by remember { mutableStateOf(false) }

    val focusActive = preferences.focusSession.isActive(nowMillis)
    val pomoActive = preferences.pomodoroState.hasSessionStarted()
    val activeScheduled = remember(preferences.scheduledFocusBlocks, nowMillis / 60_000L) {
        FocusScheduleEngine.activeBlockAt(preferences.scheduledFocusBlocks, nowMillis)
    }
    val downtimeActive = BlockPolicyEngine.isDowntimeActive(preferences.downtime, nowMillis)

    val shouldShowMusicWidget = preferences.showMusicWidgetOnHome && (
        !preferences.onlyShowMusicWidgetWhenPlaying ||
            !nowPlaying.hasAccess ||
            nowPlaying.isPlaying
        )

    val pinnedApps = remember(installedApps, preferences.rules) {
        installedApps
            .filter { app ->
                val rule = preferences.rules[app.packageName]
                rule?.isPinned == true && !rule.isHidden
            }
            .sortedBy { preferences.rules[it.packageName]?.pinOrder ?: 0 }
    }

    val scrollState = rememberScrollState()
    val statusPadding = WindowInsets.statusBars.asPaddingValues()
    val navPadding = WindowInsets.navigationBars.asPaddingValues()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .combinedClickable(
                onClick = {},
                onLongClick = { showWidgetsSheet = true },
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            )
            .padding(
                top = statusPadding.calculateTopPadding() + 10.dp,
                bottom = navPadding.calculateBottomPadding() + 12.dp
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            // 1. Pinned Top Bar (always visible)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "still",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (downtimeActive) {
                        StatusPill(
                            label = "Downtime",
                            icon = Icons.Rounded.Bedtime,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    } else if (focusActive) {
                        StatusPill(
                            label = "Focus",
                            icon = Icons.Rounded.SelfImprovement,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenPomodoro) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "Pomodoro timer",
                            tint = if (pomoActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val drawerOverscrollConnection = remember(onOpenDrawer, scrollState) {
                object : NestedScrollConnection {
                    private var overscrollUp = 0f

                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (source == NestedScrollSource.UserInput && available.y > 0f) {
                            overscrollUp = 0f
                        }
                        return Offset.Zero
                    }

                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        if (source == NestedScrollSource.UserInput && available.y < 0f && !scrollState.canScrollForward) {
                            overscrollUp += available.y
                            if (overscrollUp < -110f) {
                                overscrollUp = 0f
                                onOpenDrawer()
                            }
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                        overscrollUp = 0f
                        return Velocity.Zero
                    }
                }
            }

            // 2. Adaptive Scrollable Middle Region (keeps bottom dock strictly inside screen)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(drawerOverscrollConnection)
            ) {
                val minAreaHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minAreaHeight)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Upper section: Clock + Hero status + Music Widget + Onboarding
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Expressive Clock & Date hero (tap = Alarms, long-press = Clock styles)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ExpressiveClock(
                                style = preferences.clockStyle,
                                localDateTime = localDateTime,
                                use24Hour = preferences.use24HourClock,
                                modifier = Modifier.combinedClickable(
                                    onClick = onOpenClock,
                                    onLongClick = { showClockPicker = true }
                                )
                            )
                            Text(
                                text = localDateTime.format(dateFormatter),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.combinedClickable(onClick = onOpenCalendar)
                            )
                        }

                        // Active Pomodoro OR Focus Session OR Scheduled Block OR Screen Time Card
                        when {
                            pomoActive -> {
                                val p = preferences.pomodoroState
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    onClick = onOpenPomodoro,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ExpressiveShapeBadge(
                                            shape = MaterialShapes.Cookie9Sided.toShape(),
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            size = 44.dp
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Timer,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${p.subjectName} · ${p.topicName}",
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${p.phase.label}${if (p.isPaused) " (Paused)" else ""} · ${TimeFormat.formatCountdown(p.remainingMillis(nowMillis))} left",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                            )
                                        }
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                                    }
                                }
                            }

                            focusActive -> {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    onClick = onOpenFocus,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ExpressiveShapeBadge(
                                            shape = MaterialShapes.Sunny.toShape(),
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            size = 44.dp
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.HourglassTop,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = preferences.focusSession.label,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${TimeFormat.formatCountdown(preferences.focusSession.remainingMillis(nowMillis))} left",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            )
                                        }
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                                    }
                                }
                            }

                            activeScheduled != null -> {
                                val b = activeScheduled.block
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    onClick = onOpenScheduler,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ExpressiveShapeBadge(
                                            shape = MaterialShapes.Sunny.toShape(),
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            size = 44.dp
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CalendarMonth,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = b.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Scheduled until ${TimeFormat.formatMinutesOfDay(b.endMinutesOfDay, preferences.use24HourClock)} · ${TimeFormat.formatDuration(activeScheduled.remainingMillis)} left",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                            )
                                        }
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                                    }
                                }
                            }

                            preferences.showScreenTimeOnHome -> {
                                ScreenTimeHeroCard(
                                    wellbeing = wellbeing,
                                    dailyBudgetMinutes = preferences.dailyBudgetMinutes,
                                    onClick = onOpenWellbeing
                                )
                            }
                        }

                        // Music widget (smoothly collapses when "Only show when playing" is active & idle)
                        AnimatedVisibility(
                            visible = shouldShowMusicWidget,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            ExpressiveMusicWidget(
                                state = nowPlaying,
                                onPlayPause = onMediaPlayPause,
                                onSkipPrevious = onMediaSkipPrevious,
                                onSkipNext = onMediaSkipNext,
                                onOpenPlayer = onOpenActivePlayer,
                                onRequestMediaAccess = onRequestMediaAccess,
                                onHideWidget = { showWidgetsSheet = true }
                            )
                        }

                        // Gentle onboarding chip if not default launcher
                        if (!preferences.onboardingDismissed && !systemStatus.isDefaultHome) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Set Still as Home",
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onDismissOnboarding) { Text("Later") }
                                    TextButton(onClick = onRequestDefaultHome) { Text("Set") }
                                }
                            }
                        }
                    }

                    // Lower section: Text-first essential pinned apps (bottom-anchored when space allows)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (pinnedApps.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                onClick = onOpenDrawer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Keep home quiet",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Swipe up or tap here to pin up to 6 essential apps. Long-press any app to block, hide, or limit it.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            pinnedApps.forEach { app ->
                                val rule = preferences.rules[app.packageName]
                                val displayName = rule?.alias?.takeIf { it.isNotBlank() } ?: app.label
                                val usage = wellbeing.perAppToday[app.packageName]
                                val limit = rule?.dailyLimitMinutes
                                val isOverLimit = limit != null && (usage?.totalTimeMillis ?: 0L) >= limit * 60_000L

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = { onLaunchApp(app) },
                                            onLongClick = { onAppLongPress(app) }
                                        )
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontWeight = if (rule?.isBlocked == true || isOverLimit) FontWeight.Normal else FontWeight.Medium
                                        ),
                                        color = if (rule?.isBlocked == true || isOverLimit) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.onBackground
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (rule?.isBlocked == true) {
                                        StatusPill(
                                            label = "Blocked",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    } else if (isOverLimit) {
                                        StatusPill(
                                            label = "Limit hit",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    } else if (limit != null && wellbeing.hasUsagePermission) {
                                        val usedMin = ((usage?.totalTimeMillis ?: 0L) / 60_000L).toInt()
                                        Text(
                                            text = "${usedMin}/${limit}m",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Pinned Bottom Footer (NEVER pushed outside the screen!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .pointerInput(Unit) {
                        var accumulatedDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { accumulatedDrag = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                accumulatedDrag += dragAmount
                                if (accumulatedDrag < -80f) {
                                    accumulatedDrag = 0f
                                    onOpenDrawer()
                                }
                            }
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Swipe up for apps · Hold home for widgets",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )

                FloatingToolbarDock(
                    onPhoneClick = onOpenDialer,
                    onMessagesClick = onOpenMessages,
                    onCameraClick = onOpenCamera,
                    onDrawerClick = onOpenDrawer,
                    onFocusClick = onOpenFocus,
                    focusActive = focusActive,
                    phoneIcon = Icons.Rounded.Call,
                    messagesIcon = Icons.AutoMirrored.Rounded.Message,
                    cameraIcon = Icons.Rounded.CameraAlt,
                    drawerIcon = Icons.Rounded.Apps,
                    focusIcon = Icons.Rounded.SelfImprovement
                )
            }
        }
    }

    if (showClockPicker) {
        ClockStylePickerSheet(
            selectedStyle = preferences.clockStyle,
            localDateTime = localDateTime,
            use24Hour = preferences.use24HourClock,
            onSelect = onSetClockStyle,
            onDismiss = { showClockPicker = false }
        )
    }

    if (showWidgetsSheet) {
        HomeWidgetsSheet(
            showMusicWidget = preferences.showMusicWidgetOnHome,
            onlyShowMusicWhenPlaying = preferences.onlyShowMusicWidgetWhenPlaying,
            showScreenTimeCard = preferences.showScreenTimeOnHome,
            onToggleMusicWidget = onSetShowMusicWidget,
            onToggleOnlyShowMusicWhenPlaying = onSetOnlyShowMusicWhenPlaying,
            onToggleScreenTimeCard = onSetShowScreenTimeCard,
            onOpenClockStyles = { showClockPicker = true },
            onDismiss = { showWidgetsSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScreenTimeHeroCard(
    wellbeing: WellbeingSnapshot,
    dailyBudgetMinutes: Int,
    onClick: () -> Unit
) {
    val budgetMillis = dailyBudgetMinutes.coerceAtLeast(15) * 60_000L
    val progress = if (wellbeing.hasUsagePermission) {
        (wellbeing.totalTodayMillis.toFloat() / budgetMillis).coerceIn(0f, 1f)
    } else {
        0f
    }
    val overBudget = wellbeing.hasUsagePermission && wellbeing.totalTodayMillis > budgetMillis

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExpressiveShapeBadge(
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    containerColor = if (overBudget) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (overBudget) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    size = 44.dp
                ) {
                    Text(
                        text = if (wellbeing.hasUsagePermission) "${(progress * 100).toInt()}%" else "—",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (overBudget) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (wellbeing.hasUsagePermission) {
                            "${TimeFormat.formatDuration(wellbeing.totalTodayMillis)} today"
                        } else {
                            "Enable screen time tracking"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (wellbeing.hasUsagePermission) {
                            val remaining = (budgetMillis - wellbeing.totalTodayMillis).coerceAtLeast(0L)
                            if (overBudget) {
                                "Over ${TimeFormat.formatDuration(dailyBudgetMinutes * 60_000L)} budget"
                            } else {
                                "${TimeFormat.formatDuration(remaining)} left of ${TimeFormat.formatDuration(budgetMillis)} · ${wellbeing.totalOpensToday} opens"
                            }
                        } else {
                            "Tap to grant Usage Access and unlock limits"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (wellbeing.hasUsagePermission) {
                Spacer(Modifier.height(12.dp))
                ExpressiveScreenTimeBar(
                    progress = progress,
                    color = if (overBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
