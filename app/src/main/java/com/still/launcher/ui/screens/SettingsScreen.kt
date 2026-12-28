package com.still.launcher.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.still.launcher.SystemStatus
import com.still.launcher.data.ClockStyle
import com.still.launcher.data.ColorPalette
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.data.ThemeMode
import com.still.launcher.ui.components.BackHeader
import com.still.launcher.ui.components.ClockStylePickerGrid
import com.still.launcher.ui.components.CustomDurationDialog
import com.still.launcher.ui.components.SectionHeader
import com.still.launcher.util.TimeFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    nowMillis: Long,
    preferences: LauncherPreferences,
    systemStatus: SystemStatus,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetPalette: (ColorPalette) -> Unit,
    onSetClockStyle: (ClockStyle) -> Unit,
    onSetDailyBudget: (Int) -> Unit,
    onSetPauseDuration: (Int) -> Unit,
    onSetUse24Hour: (Boolean) -> Unit,
    onSetShowIconsInDrawer: (Boolean) -> Unit,
    onSetShowScreenTimeOnHome: (Boolean) -> Unit,
    onSetShowMusicWidgetOnHome: (Boolean) -> Unit,
    onSetOnlyShowMusicWidgetWhenPlaying: (Boolean) -> Unit,
    onSetStrictMode: (Boolean) -> Unit,
    onSetVaultPin: (String?) -> Unit,
    onSetRequireHoldForVault: (Boolean) -> Unit,
    onOpenVault: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onOpenScheduler: () -> Unit,
    onOpenDefaultHome: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenMediaAccess: () -> Unit,
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }
    var showCustomBudgetDialog by remember { mutableStateOf(false) }
    var showCustomPauseDialog by remember { mutableStateOf(false) }

    val q = searchQuery.trim().lowercase()
    fun matches(vararg keywords: String): Boolean {
        if (q.isEmpty()) return true
        return keywords.any { it.lowercase().contains(q) }
    }

    val showVault = matches("hidden", "vault", "hide", "distraction", "secret", "apps", "pin")
    val showPomodoro = matches("pomodoro", "study", "subject", "topic", "stats", "timer", "focus")
    val showScheduler = matches("schedule", "scheduler", "routine", "timetable", "focus block", "calendar", "daily", "plan", "focus")
    val showTheme = matches("theme", "dark", "light", "amoled", "black", "palette", "color", "wallpaper", "sage", "clay", "slate", "monochrome", "e-ink", "appearance", "expressive")
    val showClockStyle = matches("clock", "style", "minimal", "stacked", "pebble", "analog", "editorial", "serif", "tiles", "words", "home", "appearance")
    val showDrawerIcons = matches("icons", "drawer", "grayscale", "text", "appearance", "apps")
    val showScreenTimeCard = matches("screen time", "home", "card", "budget", "bar", "wavy", "widget", "appearance")
    val showMusicWidget = matches("music", "media", "player", "widget", "now playing", "playing", "idle", "auto", "hide", "spotify", "song", "home", "controls", "appearance")
    val show24Hour = matches("24-hour", "clock", "time", "format", "am", "pm", "downtime")
    val showAppearanceHeader = showTheme || showClockStyle || showDrawerIcons || showScreenTimeCard || showMusicWidget || show24Hour

    val showBudgetAndPause = matches("budget", "daily", "goal", "screen time", "pause", "breathing", "delay", "custom", "time", "duration", "friction")
    val showStrictMode = matches("strict", "block", "override", "bypass", "lock", "friction")
    val showHoldVault = matches("hold", "vault", "unlock", "hidden", "friction")
    val showVaultPin = matches("pin", "vault", "lock", "password", "hidden", "security")
    val showFrictionHeader = showBudgetAndPause || showStrictMode || showHoldVault || showVaultPin

    val showDefaultHome = matches("default", "home", "launcher", "android", "setup", "permission")
    val showUsageAccess = matches("usage", "access", "screen time", "permission", "android", "setup")
    val showFocusGuard = matches("focus guard", "accessibility", "blocker", "service", "permission", "android", "setup")
    val showMediaAccess = matches("media", "music", "notification", "listener", "access", "permission", "android", "setup", "widget")
    val showSetupHeader = showDefaultHome || showUsageAccess || showFocusGuard || showMediaAccess

    val anyVisible = showVault || showPomodoro || showScheduler || showAppearanceHeader || showFrictionHeader || showSetupHeader

    val hiddenCount = remember(preferences.rules) {
        preferences.rules.values.count { it.isHidden }
    }

    val statusPadding = WindowInsets.statusBars.asPaddingValues()
    val navPadding = WindowInsets.navigationBars.asPaddingValues()

    LazyColumn(
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = statusPadding.calculateTopPadding() + 8.dp,
            bottom = navPadding.calculateBottomPadding() + 36.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BackHeader(
                title = "Settings",
                subtitle = "Material 3 Expressive · calm by default",
                backIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                onBack = onBack
            )
        }

        // Expressive Pill Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search settings (e.g. clock, pin, timer)…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (!anyVisible) {
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No settings match \"$searchQuery\"", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Try searching for clock, theme, pomodoro, budget, pause, pin, or permissions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { searchQuery = "" }) {
                            Text("Clear search")
                        }
                    }
                }
            }
        }

        // Quick entries
        if (showVault) {
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onOpenVault,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, contentDescription = null)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hidden Apps Vault", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (hiddenCount == 0) {
                                    "No hidden apps yet"
                                } else {
                                    "$hiddenCount hidden · ${if (preferences.vaultPin != null) "PIN protected" else "Hold to unlock"}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
            }
        }

        if (showPomodoro) {
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onOpenPomodoro,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pomodoro & Study Stats", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${preferences.pomodoroSubjects.size} subjects · ${preferences.pomodoroHistory.count { it.completed }} rounds completed",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
            }
        }

        if (showScheduler) {
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = onOpenScheduler,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Focus Scheduler", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${preferences.scheduledFocusBlocks.count { it.enabled }} active scheduled blocks",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
            }
        }

        // Appearance
        if (showAppearanceHeader) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(title = "Appearance")
            }
        }

        if (showTheme) {
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Theme mode", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = preferences.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        Text("Expressive palette", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ColorPalette.entries.forEach { palette ->
                                FilterChip(
                                    selected = preferences.palette == palette,
                                    onClick = { onSetPalette(palette) },
                                    label = { Text(palette.label) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showClockStyle) {
            item {
                val localDateTime = remember(nowMillis / 60_000L) {
                    LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())
                }
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column {
                            Text("Clock style", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "6 expressive styles — also available by long-pressing the clock on Home",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ClockStylePickerGrid(
                            selectedStyle = preferences.clockStyle,
                            localDateTime = localDateTime,
                            use24Hour = preferences.use24HourClock,
                            onSelect = onSetClockStyle
                        )
                    }
                }
            }
        }

        if (showDrawerIcons) {
            item {
                SettingToggleCard(
                    title = "Show icons in App Drawer",
                    subtitle = "Subtle grayscale icons (off = pure text-only)",
                    checked = preferences.showIconsInDrawer,
                    onCheckedChange = onSetShowIconsInDrawer
                )
            }
        }

        if (showScreenTimeCard) {
            item {
                SettingToggleCard(
                    title = "Screen time card on Home",
                    subtitle = "Show today's wavy budget bar above essentials",
                    checked = preferences.showScreenTimeOnHome,
                    onCheckedChange = onSetShowScreenTimeOnHome
                )
            }
        }

        if (showMusicWidget) {
            item {
                SettingToggleCard(
                    title = "Music widget on Home",
                    subtitle = "Control currently playing music, podcasts, or audio on Home",
                    checked = preferences.showMusicWidgetOnHome,
                    onCheckedChange = onSetShowMusicWidgetOnHome
                )
            }
            if (preferences.showMusicWidgetOnHome) {
                item {
                    SettingToggleCard(
                        title = "Only show music widget when playing",
                        subtitle = "Hide automatically when nothing is actively playing",
                        checked = preferences.onlyShowMusicWidgetWhenPlaying,
                        onCheckedChange = onSetOnlyShowMusicWidgetWhenPlaying
                    )
                }
            }
        }

        if (show24Hour) {
            item {
                SettingToggleCard(
                    title = "24-hour clock",
                    subtitle = "Use 24-hour format for clock and downtime",
                    checked = preferences.use24HourClock,
                    onCheckedChange = onSetUse24Hour
                )
            }
        }

        // Mindful Friction & Budget
        if (showFrictionHeader) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(title = "Mindful friction & budget")
            }
        }

        if (showBudgetAndPause) {
            item {
                val budgetPresets = listOf(60, 90, 120, 150, 180, 240)
                val isCustomBudget = preferences.dailyBudgetMinutes !in budgetPresets
                val pausePresets = listOf(5, 10, 15, 20)
                val isCustomPause = preferences.pauseDurationSeconds !in pausePresets

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Daily screen time goal (${TimeFormat.formatDuration(preferences.dailyBudgetMinutes * 60_000L)})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            budgetPresets.forEach { budget ->
                                FilterChip(
                                    selected = preferences.dailyBudgetMinutes == budget,
                                    onClick = { onSetDailyBudget(budget) },
                                    label = { Text(if (budget % 60 == 0) "${budget / 60}h" else "${budget}m") }
                                )
                            }
                            if (isCustomBudget) {
                                FilterChip(
                                    selected = true,
                                    onClick = { showCustomBudgetDialog = true },
                                    label = { Text(TimeFormat.formatDuration(preferences.dailyBudgetMinutes * 60_000L)) }
                                )
                            }
                            InputChip(
                                selected = false,
                                onClick = { showCustomBudgetDialog = true },
                                label = { Text("Custom") },
                                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp)) }
                            )
                        }

                        Text(
                            "Breathing pause length (${preferences.pauseDurationSeconds}s)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pausePresets.forEach { sec ->
                                FilterChip(
                                    selected = preferences.pauseDurationSeconds == sec,
                                    onClick = { onSetPauseDuration(sec) },
                                    label = { Text("${sec}s") }
                                )
                            }
                            if (isCustomPause) {
                                FilterChip(
                                    selected = true,
                                    onClick = { showCustomPauseDialog = true },
                                    label = { Text("${preferences.pauseDurationSeconds}s") }
                                )
                            }
                            InputChip(
                                selected = false,
                                onClick = { showCustomPauseDialog = true },
                                label = { Text("Custom") },
                                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp)) }
                            )
                        }
                    }
                }
            }
        }

        if (showStrictMode) {
            item {
                SettingToggleCard(
                    title = "Strict Mode",
                    subtitle = "Remove the hold-to-override button on blocked apps and limits",
                    checked = preferences.strictMode,
                    onCheckedChange = onSetStrictMode
                )
            }
        }

        if (showHoldVault) {
            item {
                SettingToggleCard(
                    title = "Hold to unlock Vault",
                    subtitle = "Add a 3.5-second hold when no Vault PIN is set",
                    checked = preferences.requireHoldForVault,
                    onCheckedChange = onSetRequireHoldForVault
                )
            }
        }

        if (showVaultPin) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    onClick = { showPinDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Vault PIN lock", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (preferences.vaultPin != null) "4-digit PIN set" else "Not set — tap to configure",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
            }
        }

        // System Permissions
        if (showSetupHeader) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(title = "Android setup")
            }
        }

        if (showDefaultHome) {
            item {
                PermissionStatusRow(
                    icon = Icons.Rounded.Home,
                    title = "Default Home launcher",
                    granted = systemStatus.isDefaultHome,
                    onClick = onOpenDefaultHome
                )
            }
        }

        if (showUsageAccess) {
            item {
                PermissionStatusRow(
                    icon = Icons.Rounded.BarChart,
                    title = "Usage Access (screen time)",
                    granted = systemStatus.hasUsagePermission,
                    onClick = onOpenUsageAccess
                )
            }
        }

        if (showFocusGuard) {
            item {
                PermissionStatusRow(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "Focus Guard (Accessibility)",
                    granted = systemStatus.isBlockerServiceEnabled,
                    onClick = onOpenAccessibility
                )
            }
        }

        if (showMediaAccess) {
            item {
                PermissionStatusRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Media Access (Music widget)",
                    granted = systemStatus.hasMediaAccess,
                    onClick = onOpenMediaAccess
                )
            }
        }
    }

    if (showCustomBudgetDialog) {
        CustomDurationDialog(
            title = "Custom daily goal",
            subtitle = "Target screen time budget per day (15–960 minutes).",
            unitLabel = "min",
            initialValue = preferences.dailyBudgetMinutes,
            minValue = 15,
            maxValue = 960,
            steps = listOf(-15, 15, 30),
            onDismiss = { showCustomBudgetDialog = false },
            onConfirm = { minutes, _ ->
                onSetDailyBudget(minutes)
                showCustomBudgetDialog = false
            }
        )
    }

    if (showCustomPauseDialog) {
        CustomDurationDialog(
            title = "Custom pause duration",
            subtitle = "Seconds to breathe before launching flagged apps (3–120s).",
            unitLabel = "sec",
            initialValue = preferences.pauseDurationSeconds,
            minValue = 3,
            maxValue = 120,
            steps = listOf(-5, 5, 10),
            onDismiss = { showCustomPauseDialog = false },
            onConfirm = { seconds, _ ->
                onSetPauseDuration(seconds)
                showCustomPauseDialog = false
            }
        )
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf(preferences.vaultPin ?: "") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Vault 4-digit PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter 4 digits to lock hidden apps, or leave empty to remove the PIN.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { next -> newPin = next.filter { it.isDigit() }.take(4) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        placeholder = { Text("••••") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newPin.isEmpty() || newPin.length == 4,
                    onClick = {
                        onSetVaultPin(newPin.takeIf { it.length == 4 })
                        showPinDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (granted) "Active" else "Tap to enable",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Active",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
            }
        }
    }
}
