package com.still.launcher.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.data.PomodoroPhase
import com.still.launcher.data.PomodoroPreset
import com.still.launcher.data.PomodoroSubject
import com.still.launcher.ui.components.BackHeader
import com.still.launcher.ui.components.ExpressiveShapeBadge
import com.still.launcher.ui.components.SectionHeader
import com.still.launcher.ui.components.StatusPill
import com.still.launcher.util.PomodoroStatsCalculator
import com.still.launcher.util.StatsRange
import com.still.launcher.util.TimeFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class PomodoroTab(val label: String) {
    TIMER("Timer"),
    SUBJECTS("Subjects"),
    STATS("Stats")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PomodoroScreen(
    nowMillis: Long,
    preferences: LauncherPreferences,
    onSelectSubject: (subjectId: String?, topicId: String?) -> Unit,
    onSelectTopic: (subjectId: String?, topicId: String?) -> Unit,
    onApplyPreset: (PomodoroPreset) -> Unit,
    onSetCustomDurations: (focusMin: Int, shortMin: Int, longMin: Int, cycles: Int, saveName: String?) -> Unit,
    onSetBlockApps: (Boolean) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onSkip: () -> Unit,
    onCompleteEarly: () -> Unit,
    onReset: () -> Unit,
    onAddSubject: (String) -> Unit,
    onDeleteSubject: (String) -> Unit,
    onAddTopic: (subjectId: String, name: String) -> Unit,
    onDeleteTopic: (subjectId: String, topicId: String) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onBack: () -> Unit
) {
    var activeTab by remember { mutableStateOf(PomodoroTab.TIMER) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var addTopicForSubject by remember { mutableStateOf<PomodoroSubject?>(null) }

    val statusPadding = WindowInsets.statusBars.asPaddingValues()
    val navPadding = WindowInsets.navigationBars.asPaddingValues()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = statusPadding.calculateTopPadding() + 8.dp)
    ) {
        BackHeader(
            title = "Pomodoro",
            subtitle = "Subject & topic-wise deep focus",
            backIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onBack = onBack,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(10.dp))

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            PomodoroTab.entries.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = PomodoroTab.entries.size
                    ),
                    label = { Text(tab.label) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                fadeIn(effectsSpec).togetherWith(fadeOut(effectsSpec))
            },
            label = "pomodoroTab",
            modifier = Modifier.weight(1f)
        ) { tab ->
            val contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = navPadding.calculateBottomPadding() + 32.dp
            )
            when (tab) {
                PomodoroTab.TIMER -> PomodoroTimerTab(
                    nowMillis = nowMillis,
                    preferences = preferences,
                    contentPadding = contentPadding,
                    onSelectSubject = { onSelectSubject(it, null) },
                    onSelectTopic = onSelectTopic,
                    onApplyPreset = onApplyPreset,
                    onOpenCustomDurations = { showCustomDialog = true },
                    onSetBlockApps = onSetBlockApps,
                    onStart = onStart,
                    onPause = onPause,
                    onSkip = onSkip,
                    onCompleteEarly = onCompleteEarly,
                    onReset = onReset,
                    onAddSubjectClick = { showAddSubjectDialog = true },
                    onAddTopicClick = { addTopicForSubject = it }
                )

                PomodoroTab.SUBJECTS -> PomodoroSubjectsTab(
                    nowMillis = nowMillis,
                    preferences = preferences,
                    contentPadding = contentPadding,
                    onAddSubjectClick = { showAddSubjectDialog = true },
                    onDeleteSubject = onDeleteSubject,
                    onAddTopicClick = { addTopicForSubject = it },
                    onDeleteTopic = onDeleteTopic,
                    onQuickFocus = { subjId, topicId ->
                        onSelectSubject(subjId, topicId)
                        activeTab = PomodoroTab.TIMER
                    }
                )

                PomodoroTab.STATS -> PomodoroStatsTab(
                    nowMillis = nowMillis,
                    preferences = preferences,
                    contentPadding = contentPadding,
                    onDeleteRecord = onDeleteRecord
                )
            }
        }
    }

    if (showCustomDialog) {
        val state = preferences.pomodoroState
        CustomPomodoroDialog(
            initialFocus = state.focusMinutes,
            initialShortBreak = state.shortBreakMinutes,
            initialLongBreak = state.longBreakMinutes,
            initialCycles = state.cyclesBeforeLongBreak,
            onDismiss = { showCustomDialog = false },
            onConfirm = { f, sb, lb, c, name ->
                onSetCustomDurations(f, sb, lb, c, name)
                showCustomDialog = false
            }
        )
    }

    if (showAddSubjectDialog) {
        AddNameDialog(
            title = "New subject",
            placeholder = "e.g., Mathematics, Design, History",
            onDismiss = { showAddSubjectDialog = false },
            onConfirm = { name ->
                onAddSubject(name)
                showAddSubjectDialog = false
            }
        )
    }

    val topicTarget = addTopicForSubject
    if (topicTarget != null) {
        AddNameDialog(
            title = "New topic in ${topicTarget.name}",
            placeholder = "e.g., Calculus, Wireframes, Chapter 4",
            onDismiss = { addTopicForSubject = null },
            onConfirm = { name ->
                onAddTopic(topicTarget.id, name)
                addTopicForSubject = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun PomodoroTimerTab(
    nowMillis: Long,
    preferences: LauncherPreferences,
    contentPadding: PaddingValues,
    onSelectSubject: (String?) -> Unit,
    onSelectTopic: (String?, String?) -> Unit,
    onApplyPreset: (PomodoroPreset) -> Unit,
    onOpenCustomDurations: () -> Unit,
    onSetBlockApps: (Boolean) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onSkip: () -> Unit,
    onCompleteEarly: () -> Unit,
    onReset: () -> Unit,
    onAddSubjectClick: () -> Unit,
    onAddTopicClick: (PomodoroSubject) -> Unit
) {
    val state = preferences.pomodoroState
    val totalMillis = (state.currentPhaseDurationMinutes() * 60_000L).coerceAtLeast(1L)
    val remainingMillis = state.remainingMillis(nowMillis)
    val elapsedProgress = (1f - remainingMillis.toFloat() / totalMillis).coerceIn(0f, 1f)

    val selectedSubject = preferences.pomodoroSubjects.find { it.id == state.subjectId }
        ?: preferences.pomodoroSubjects.firstOrNull()

    val todayStats = remember(preferences.pomodoroHistory, nowMillis / 60_000L) {
        PomodoroStatsCalculator.compute(preferences.pomodoroHistory, StatsRange.TODAY, nowMillis)
    }

    val phaseContainer = when (state.phase) {
        PomodoroPhase.FOCUS -> if (state.isRunning) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
        PomodoroPhase.SHORT_BREAK -> MaterialTheme.colorScheme.secondaryContainer
        PomodoroPhase.LONG_BREAK -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val phaseAccent = when (state.phase) {
        PomodoroPhase.FOCUS -> MaterialTheme.colorScheme.primary
        PomodoroPhase.SHORT_BREAK -> MaterialTheme.colorScheme.secondary
        PomodoroPhase.LONG_BREAK -> MaterialTheme.colorScheme.tertiary
    }
    val phaseOnContainer = when (state.phase) {
        PomodoroPhase.FOCUS -> if (state.isRunning) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        PomodoroPhase.SHORT_BREAK -> MaterialTheme.colorScheme.onSecondaryContainer
        PomodoroPhase.LONG_BREAK -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Living Timer Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = phaseContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = state.phase.label + if (state.isPaused) " · Paused" else "",
                            containerColor = phaseAccent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                        StatusPill(
                            label = "${state.subjectName} · ${state.topicName}",
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            contentColor = phaseOnContainer
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    Box(contentAlignment = Alignment.Center) {
                        CircularWavyProgressIndicator(
                            progress = { elapsedProgress },
                            color = phaseAccent,
                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                            modifier = Modifier.size(196.dp)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = TimeFormat.formatCountdown(remainingMillis),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = phaseOnContainer
                            )
                            Text(
                                text = "${state.currentPhaseDurationMinutes()}m ${state.phase.label.lowercase(Locale.getDefault())}",
                                style = MaterialTheme.typography.labelMedium,
                                color = phaseOnContainer.copy(alpha = 0.75f)
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Cycle dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(state.cyclesBeforeLongBreak.coerceIn(1, 12)) { idx ->
                            val filled = idx < state.completedRoundsInCycle
                            Box(
                                modifier = Modifier
                                    .size(if (filled) 11.dp else 9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (filled) phaseAccent else phaseOnContainer.copy(alpha = 0.22f)
                                    )
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    // Primary controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.isRunning) {
                            Button(
                                onClick = onPause,
                                shape = CircleShape,
                                contentPadding = PaddingValues(vertical = 15.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Pause")
                            }
                        } else {
                            Button(
                                onClick = onStart,
                                shape = CircleShape,
                                contentPadding = PaddingValues(vertical = 15.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (state.isPaused) "Resume" else "Start ${state.phase.label}")
                            }
                        }

                        if (state.hasSessionStarted() && state.phase == PomodoroPhase.FOCUS) {
                            FilledTonalButton(
                                onClick = onCompleteEarly,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 15.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Finish round")
                            }
                        }

                        FilledTonalButton(
                            onClick = onSkip,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 15.dp)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Skip phase")
                        }

                        if (state.hasSessionStarted() || state.phase != PomodoroPhase.FOCUS) {
                            OutlinedButton(
                                onClick = onReset,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 15.dp)
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = "Reset")
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Today: ${todayStats.completedRounds} done · ${TimeFormat.formatDuration(todayStats.totalSeconds * 1000L)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = phaseOnContainer.copy(alpha = 0.78f)
                    )
                }
            }
        }

        // Subject & Topic Picker
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "Subject & topic",
                        subtitle = state.subjectName
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        preferences.pomodoroSubjects.forEach { subject ->
                            FilterChip(
                                selected = selectedSubject?.id == subject.id,
                                onClick = { onSelectSubject(subject.id) },
                                label = { Text(subject.name) }
                            )
                        }
                        InputChip(
                            selected = false,
                            onClick = onAddSubjectClick,
                            label = { Text("Subject") },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }

                    if (selectedSubject != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            selectedSubject.topics.forEach { topic ->
                                FilterChip(
                                    selected = state.topicId == topic.id,
                                    onClick = { onSelectTopic(selectedSubject.id, topic.id) },
                                    label = { Text(topic.name) }
                                )
                            }
                            InputChip(
                                selected = false,
                                onClick = { onAddTopicClick(selectedSubject) },
                                label = { Text("Topic") },
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                    }
                }
            }
        }

        // Presets + Custom durations
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "Timer preset",
                        subtitle = "${state.focusMinutes}/${state.shortBreakMinutes}/${state.longBreakMinutes}m · ×${state.cyclesBeforeLongBreak}"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        preferences.pomodoroPresets.forEach { preset ->
                            FilterChip(
                                selected = state.presetId == preset.id,
                                enabled = !state.hasSessionStarted(),
                                onClick = { onApplyPreset(preset) },
                                label = { Text("${preset.name} (${preset.focusMinutes}/${preset.shortBreakMinutes})") }
                            )
                        }
                        InputChip(
                            selected = state.presetId == "custom",
                            enabled = !state.hasSessionStarted(),
                            onClick = onOpenCustomDurations,
                            label = { Text("Custom") },
                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }
        }

        // Distraction blocking toggle
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                onClick = { onSetBlockApps(!state.blockAppsDuringFocus) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (state.blockAppsDuringFocus) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Block distractions during Focus", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Pauses non-essential apps while a focus round is running",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = state.blockAppsDuringFocus, onCheckedChange = onSetBlockApps)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PomodoroSubjectsTab(
    nowMillis: Long,
    preferences: LauncherPreferences,
    contentPadding: PaddingValues,
    onAddSubjectClick: () -> Unit,
    onDeleteSubject: (String) -> Unit,
    onAddTopicClick: (PomodoroSubject) -> Unit,
    onDeleteTopic: (String, String) -> Unit,
    onQuickFocus: (subjectId: String, topicId: String?) -> Unit
) {
    val allStats = remember(preferences.pomodoroHistory, nowMillis / 60_000L) {
        PomodoroStatsCalculator.compute(preferences.pomodoroHistory, StatsRange.ALL, nowMillis)
    }
    val subjectSeconds = remember(allStats) {
        allStats.subjectBreakdown.associate { it.subjectName to it.totalSeconds }
    }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${preferences.pomodoroSubjects.size} subjects",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FilledTonalButton(onClick = onAddSubjectClick, shape = CircleShape) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add subject")
                }
            }
        }

        if (preferences.pomodoroSubjects.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No subjects yet. Add subjects like Mathematics, Coding, or Reading, then nest topics inside them to track your focus precisely.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(preferences.pomodoroSubjects, key = { it.id }) { subject ->
                val sec = subjectSeconds[subject.name] ?: 0
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(subject.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = buildString {
                                        append("${subject.topics.size} topics")
                                        if (sec > 0) append(" · ${TimeFormat.formatDuration(sec * 1000L)} focused")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onQuickFocus(subject.id, subject.topics.firstOrNull()?.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Focus on ${subject.name}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onDeleteSubject(subject.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete ${subject.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            subject.topics.forEach { topic ->
                                InputChip(
                                    selected = false,
                                    onClick = { onQuickFocus(subject.id, topic.id) },
                                    label = { Text(topic.name) },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { onDeleteTopic(subject.id, topic.id) },
                                            modifier = Modifier.size(18.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove ${topic.name}",
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                )
                            }
                            InputChip(
                                selected = false,
                                onClick = { onAddTopicClick(subject) },
                                label = { Text("Add topic") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PomodoroStatsTab(
    nowMillis: Long,
    preferences: LauncherPreferences,
    contentPadding: PaddingValues,
    onDeleteRecord: (String) -> Unit
) {
    var range by remember { mutableStateOf(StatsRange.WEEK) }
    var selectedSubjectFilter by remember { mutableStateOf<String?>(null) }

    val stats = remember(preferences.pomodoroHistory, range, nowMillis / 60_000L) {
        PomodoroStatsCalculator.compute(preferences.pomodoroHistory, range, nowMillis)
    }

    val filteredTopics = remember(stats.topicBreakdown, selectedSubjectFilter) {
        if (selectedSubjectFilter == null) stats.topicBreakdown
        else stats.topicBreakdown.filter { it.subjectName == selectedSubjectFilter }
    }

    val dateTimeFmt = remember {
        DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())
    }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Range selector
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsRange.entries.forEach { entry ->
                    FilterChip(
                        selected = range == entry,
                        onClick = { range = entry },
                        label = { Text(entry.label) }
                    )
                }
            }
        }

        // Hero stats card
        item {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = range.label.uppercase(Locale.getDefault()),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = TimeFormat.formatDuration(stats.totalSeconds * 1000L),
                                style = MaterialTheme.typography.displayMedium
                            )
                            Text(
                                text = "${stats.completedRounds} completed · ${stats.totalSessions} sessions",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ExpressiveShapeBadge(
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            size = 64.dp
                        ) {
                            Text(
                                text = "${stats.completionRatePercent}%",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniStatTile(
                            label = "Streak",
                            value = "${stats.currentStreakDays}d",
                            icon = Icons.Rounded.LocalFireDepartment,
                            modifier = Modifier.weight(1f)
                        )
                        MiniStatTile(
                            label = "Best",
                            value = "${stats.bestStreakDays}d",
                            modifier = Modifier.weight(1f)
                        )
                        MiniStatTile(
                            label = "Avg round",
                            value = "${stats.averageSessionMinutes}m",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 7-day focus trend chart
        item {
            val maxSec = (stats.weeklyTrend.maxOfOrNull { it.totalSeconds } ?: 0)
                .coerceAtLeast(25 * 60)
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    val weekSum = stats.weeklyTrend.sumOf { it.totalSeconds }
                    SectionHeader(
                        title = "Last 7 days focus",
                        subtitle = "${TimeFormat.formatDuration(weekSum * 1000L)} total"
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(128.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        stats.weeklyTrend.forEach { day ->
                            val frac = (day.totalSeconds.toFloat() / maxSec).coerceIn(0.05f, 1f)
                            val animFrac by animateFloatAsState(
                                targetValue = frac,
                                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                label = "pomoBar_${day.dateEpochDay}"
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(24.dp)
                                        .height((94f * animFrac).dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                day.isToday -> MaterialTheme.colorScheme.primary
                                                day.totalSeconds > 0 -> MaterialTheme.colorScheme.secondaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                            }
                                        )
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = day.dayLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (day.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Empty state hint if no history yet
        if (stats.totalSessions == 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("No sessions logged yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Complete a Pomodoro focus round in the Timer tab to unlock detailed subject-wise and topic-wise stats, streaks, and history.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // Subject-wise breakdown
            item {
                Spacer(Modifier.height(2.dp))
                SectionHeader(
                    title = "Subject breakdown",
                    subtitle = "${stats.subjectBreakdown.size} subjects"
                )
            }
            items(stats.subjectBreakdown, key = { "subj_${it.subjectName}" }) { entry ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    onClick = {
                        selectedSubjectFilter = if (selectedSubjectFilter == entry.subjectName) null else entry.subjectName
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.subjectName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${entry.completedRounds}/${entry.totalSessions} completed · ${(entry.shareFraction * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = TimeFormat.formatDuration(entry.totalSeconds * 1000L),
                                containerColor = if (selectedSubjectFilter == entry.subjectName) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (selectedSubjectFilter == entry.subjectName) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(entry.shareFraction.coerceIn(0.04f, 1f))
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }

            // Topic-wise breakdown
            item {
                Spacer(Modifier.height(2.dp))
                SectionHeader(
                    title = "Topic breakdown",
                    subtitle = selectedSubjectFilter?.let { "Filtered: $it" } ?: "Tap a subject above to filter"
                )
            }
            items(filteredTopics, key = { "topic_${it.subjectName}_${it.topicName}" }) { entry ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.topicName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${entry.subjectName} · ${entry.completedRounds} completed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(label = TimeFormat.formatDuration(entry.totalSeconds * 1000L))
                    }
                }
            }

            // Recent session log
            item {
                Spacer(Modifier.height(2.dp))
                SectionHeader(
                    title = "Recent sessions",
                    subtitle = "${stats.recentSessions.size} shown"
                )
            }
            items(stats.recentSessions, key = { it.id }) { record ->
                val formattedDate = remember(record.endedAtMillis) {
                    LocalDateTime.ofInstant(Instant.ofEpochMilli(record.endedAtMillis), ZoneId.systemDefault())
                        .format(dateTimeFmt)
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${record.subjectName} · ${record.topicName}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "$formattedDate · ${TimeFormat.formatDuration(record.actualSeconds * 1000L)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = if (record.completed) "Done" else "Partial",
                            containerColor = if (record.completed) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (record.completed) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        IconButton(onClick = { onDeleteRecord(record.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete record",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}

@Composable
private fun AddNameDialog(
    title: String,
    placeholder: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it.take(36) },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                enabled = value.trim().isNotEmpty(),
                onClick = { onConfirm(value.trim()) },
                shape = CircleShape
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CustomPomodoroDialog(
    initialFocus: Int,
    initialShortBreak: Int,
    initialLongBreak: Int,
    initialCycles: Int,
    onDismiss: () -> Unit,
    onConfirm: (focusMin: Int, shortMin: Int, longMin: Int, cycles: Int, saveName: String?) -> Unit
) {
    var focusText by remember { mutableStateOf(initialFocus.toString()) }
    var shortText by remember { mutableStateOf(initialShortBreak.toString()) }
    var longText by remember { mutableStateOf(initialLongBreak.toString()) }
    var cyclesText by remember { mutableStateOf(initialCycles.toString()) }
    var presetName by remember { mutableStateOf("") }

    val f = focusText.toIntOrNull()?.takeIf { it in 1..180 }
    val sb = shortText.toIntOrNull()?.takeIf { it in 1..60 }
    val lb = longText.toIntOrNull()?.takeIf { it in 1..90 }
    val cy = cyclesText.toIntOrNull()?.takeIf { it in 1..12 }
    val valid = f != null && sb != null && lb != null && cy != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Pomodoro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = focusText,
                        onValueChange = { focusText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Focus (m)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = shortText,
                        onValueChange = { shortText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Short (m)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = longText,
                        onValueChange = { longText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Long (m)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cyclesText,
                        onValueChange = { cyclesText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Rounds") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it.take(20) },
                    label = { Text("Save preset name (optional)") },
                    placeholder = { Text("e.g., Exam Prep") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = { onConfirm(f!!, sb!!, lb!!, cy!!, presetName.takeIf { it.isNotBlank() }) },
                shape = CircleShape
            ) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
