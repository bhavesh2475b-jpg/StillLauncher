package com.still.launcher.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.still.launcher.data.FocusBlockSchedule
import com.still.launcher.data.InstalledApp
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.ui.components.BackHeader
import com.still.launcher.ui.components.ExpressiveShapeBadge
import com.still.launcher.ui.components.SectionHeader
import com.still.launcher.ui.components.StatusPill
import com.still.launcher.util.FocusScheduleEngine
import com.still.launcher.util.TimeFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

private data class ScheduleTemplate(
    val title: String,
    val startMin: Int,
    val endMin: Int,
    val days: Set<Int>
)

private val quickTemplates = listOf(
    ScheduleTemplate("Morning Deep Work", 9 * 60, 11 * 60 + 30, setOf(1, 2, 3, 4, 5)),
    ScheduleTemplate("Phone-Free Lunch", 12 * 60 + 30, 13 * 60 + 30, setOf(1, 2, 3, 4, 5, 6, 7)),
    ScheduleTemplate("Afternoon Study", 14 * 60, 16 * 60, setOf(1, 2, 3, 4, 5)),
    ScheduleTemplate("Evening Reading", 20 * 60, 21 * 60, setOf(1, 2, 3, 4, 5, 6, 7))
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun SchedulerScreen(
    nowMillis: Long,
    preferences: LauncherPreferences,
    installedApps: List<InstalledApp>,
    onSaveBlock: (FocusBlockSchedule) -> Unit,
    onToggleBlock: (String, Boolean) -> Unit,
    onSkipToday: (String) -> Unit,
    onResumeToday: (String) -> Unit,
    onDuplicateBlock: (String) -> Unit,
    onDeleteBlock: (String) -> Unit,
    onStartLinkedPomodoro: (subjectName: String?) -> Unit,
    onBack: () -> Unit
) {
    val localNow = remember(nowMillis / 60_000L) {
        LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())
    }
    val todayIso = localNow.dayOfWeek.value
    val todayEpochDay = localNow.toLocalDate().toEpochDay()
    val minutesNow = localNow.hour * 60 + localNow.minute

    var selectedDayIso by remember { mutableIntStateOf(todayIso) }
    var editingBlock by remember { mutableStateOf<FocusBlockSchedule?>(null) }

    val activeNow = remember(preferences.scheduledFocusBlocks, nowMillis / 60_000L) {
        FocusScheduleEngine.activeBlockAt(preferences.scheduledFocusBlocks, nowMillis)
    }
    val nextBlock = remember(preferences.scheduledFocusBlocks, nowMillis / 60_000L) {
        FocusScheduleEngine.nextUpcomingBlock(preferences.scheduledFocusBlocks, nowMillis)
    }
    val dayBlocks = remember(preferences.scheduledFocusBlocks, selectedDayIso) {
        FocusScheduleEngine.blocksForDay(preferences.scheduledFocusBlocks, selectedDayIso)
    }
    val totalDayMinutes = remember(preferences.scheduledFocusBlocks, selectedDayIso) {
        FocusScheduleEngine.totalScheduledMinutesForDay(preferences.scheduledFocusBlocks, selectedDayIso)
    }

    val statusPadding = WindowInsets.statusBars.asPaddingValues()
    val navPadding = WindowInsets.navigationBars.asPaddingValues()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingBlock = FocusBlockSchedule(
                        id = "",
                        title = "",
                        startMinutesOfDay = ((minutesNow / 30 + 1) * 30).coerceAtMost(22 * 60),
                        endMinutesOfDay = ((minutesNow / 30 + 3) * 30).coerceAtMost(23 * 60 + 30),
                        activeDays = setOf(selectedDayIso)
                    )
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Schedule focus block")
            }
        }
    ) { _ ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = statusPadding.calculateTopPadding() + 8.dp,
                bottom = navPadding.calculateBottomPadding() + 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                BackHeader(
                    title = "Daily Scheduler",
                    subtitle = "Plan automatic focus blocks every day",
                    backIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onBack = onBack
                )
            }

            // Active or Next Block Banner
            if (activeNow != null) {
                item {
                    val b = activeNow.block
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ExpressiveShapeBadge(
                                    shape = MaterialShapes.Sunny.toShape(),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    size = 44.dp
                                ) {
                                    Icon(
                                        imageVector = if (b.strictLock) Icons.Rounded.Lock else Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Active now · ${b.title}", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Until ${TimeFormat.formatMinutesOfDay(b.endMinutesOfDay, preferences.use24HourClock)} (${TimeFormat.formatDuration(activeNow.remainingMillis)} left)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!b.strictLock) {
                                    OutlinedButton(
                                        onClick = { onSkipToday(b.id) },
                                        shape = CircleShape
                                    ) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Skip today")
                                    }
                                }
                                if (b.linkedSubjectName != null) {
                                    Button(
                                        onClick = { onStartLinkedPomodoro(b.linkedSubjectName) },
                                        shape = CircleShape
                                    ) {
                                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Pomodoro")
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (nextBlock != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Next: ${nextBlock.block.title}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    buildString {
                                        append(if (nextBlock.isToday) "Today" else dayShortName(LocalDateTime.ofInstant(Instant.ofEpochMilli(nextBlock.startsAtMillis), ZoneId.systemDefault()).dayOfWeek.value))
                                        append(" at ")
                                        append(TimeFormat.formatMinutesOfDay(nextBlock.block.startMinutesOfDay, preferences.use24HourClock))
                                        append(" · in ")
                                        append(TimeFormat.formatDuration(nextBlock.startsInMinutes * 60_000L))
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            // Weekday selector + 24h visual timeline
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SectionHeader(
                            title = if (selectedDayIso == todayIso) "Today's timeline" else "${dayFullName(selectedDayIso)} timeline",
                            subtitle = if (totalDayMinutes > 0) "${TimeFormat.formatDuration(totalDayMinutes * 60_000L)} scheduled" else "Open day"
                        )

                        // Day tabs
                        val days = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            days.forEach { (isoDay, label) ->
                                val selected = isoDay == selectedDayIso
                                val hasBlocks = preferences.scheduledFocusBlocks.any { it.enabled && isoDay in it.activeDays }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Surface(
                                        shape = CircleShape,
                                        color = when {
                                            selected -> MaterialTheme.colorScheme.primary
                                            isoDay == todayIso -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                        contentColor = when {
                                            selected -> MaterialTheme.colorScheme.onPrimary
                                            isoDay == todayIso -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        onClick = { selectedDayIso = isoDay },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(label, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (hasBlocks) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceContainerLow
                                            )
                                    )
                                }
                            }
                        }

                        // 24-hour visual day strip
                        DailyTimelineBar(
                            blocks = dayBlocks,
                            showNowMarker = selectedDayIso == todayIso,
                            minutesNow = minutesNow
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            listOf("12a", "6a", "12p", "6p", "12a").forEach { tick ->
                                Text(
                                    text = tick,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Quick templates row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = "Quick templates", subtitle = "Tap to add")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickTemplates.forEach { tpl ->
                            InputChip(
                                selected = false,
                                onClick = {
                                    onSaveBlock(
                                        FocusBlockSchedule(
                                            id = "sched_${UUID.randomUUID().toString().take(8)}",
                                            title = tpl.title,
                                            startMinutesOfDay = tpl.startMin,
                                            endMinutesOfDay = tpl.endMin,
                                            activeDays = tpl.days
                                        )
                                    )
                                },
                                label = {
                                    Text("${tpl.title} (${TimeFormat.formatMinutesOfDay(tpl.startMin, preferences.use24HourClock)})")
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }
            }

            // Blocks for selected day
            item {
                Spacer(Modifier.height(2.dp))
                SectionHeader(
                    title = "${dayFullName(selectedDayIso)} blocks",
                    subtitle = "${dayBlocks.size} scheduled"
                )
            }

            if (dayBlocks.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("No blocks on ${dayFullName(selectedDayIso)}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Tap + below or pick a quick template above to automate distraction blocking during your study or work hours.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(dayBlocks, key = { it.id }) { block ->
                    val isActive = activeNow?.block?.id == block.id
                    val isSkippedToday = block.skippedDateEpochDay == todayEpochDay ||
                        (block.startMinutesOfDay > block.endMinutesOfDay && block.skippedDateEpochDay == todayEpochDay - 1)
                    val overlaps = remember(block, preferences.scheduledFocusBlocks) {
                        FocusScheduleEngine.overlappingBlockTitles(block, preferences.scheduledFocusBlocks)
                    }

                    FocusBlockCard(
                        block = block,
                        use24Hour = preferences.use24HourClock,
                        isActive = isActive,
                        isSkippedToday = isSkippedToday,
                        overlappingTitles = overlaps,
                        onToggleEnabled = { enabled -> onToggleBlock(block.id, enabled) },
                        onEdit = { editingBlock = block },
                        onDuplicate = { onDuplicateBlock(block.id) },
                        onDelete = { onDeleteBlock(block.id) },
                        onSkipOrResumeToday = {
                            if (isSkippedToday) onResumeToday(block.id) else onSkipToday(block.id)
                        },
                        onOpenPomodoro = { onStartLinkedPomodoro(block.linkedSubjectName) }
                    )
                }
            }

            // Show other blocks scheduled on different days for easy management
            val otherDayBlocks = preferences.scheduledFocusBlocks.filter { selectedDayIso !in it.activeDays }
            if (otherDayBlocks.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(title = "Other days", subtitle = "${otherDayBlocks.size} blocks")
                }
                items(otherDayBlocks, key = { "other_${it.id}" }) { block ->
                    FocusBlockCard(
                        block = block,
                        use24Hour = preferences.use24HourClock,
                        isActive = activeNow?.block?.id == block.id,
                        isSkippedToday = block.skippedDateEpochDay == todayEpochDay,
                        overlappingTitles = emptyList(),
                        onToggleEnabled = { enabled -> onToggleBlock(block.id, enabled) },
                        onEdit = { editingBlock = block },
                        onDuplicate = { onDuplicateBlock(block.id) },
                        onDelete = { onDeleteBlock(block.id) },
                        onSkipOrResumeToday = {
                            if (block.skippedDateEpochDay == todayEpochDay) onResumeToday(block.id)
                            else onSkipToday(block.id)
                        },
                        onOpenPomodoro = { onStartLinkedPomodoro(block.linkedSubjectName) }
                    )
                }
            }
        }
    }

    val targetBlock = editingBlock
    if (targetBlock != null) {
        FocusBlockEditorSheet(
            initialBlock = targetBlock,
            existingBlocks = preferences.scheduledFocusBlocks,
            subjects = preferences.pomodoroSubjects,
            installedApps = installedApps,
            use24Hour = preferences.use24HourClock,
            onDismiss = { editingBlock = null },
            onSave = { updated ->
                onSaveBlock(updated)
                editingBlock = null
            }
        )
    }
}

@Composable
private fun DailyTimelineBar(
    blocks: List<FocusBlockSchedule>,
    showNowMarker: Boolean,
    minutesNow: Int
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeColor = MaterialTheme.colorScheme.primary
    val disabledColor = MaterialTheme.colorScheme.outlineVariant
    val nowColor = MaterialTheme.colorScheme.error

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .clip(CircleShape)
    ) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = trackColor,
            size = Size(w, h),
            cornerRadius = CornerRadius(h / 2f, h / 2f)
        )

        for (block in blocks) {
            val s = block.startMinutesOfDay.coerceIn(0, 1440)
            val e = block.endMinutesOfDay.coerceIn(0, 1440)
            if (s == e) continue
            val color = if (block.enabled) activeColor.copy(alpha = 0.85f) else disabledColor
            if (s < e) {
                val x = w * (s / 1440f)
                val bw = (w * ((e - s) / 1440f)).coerceAtLeast(6f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, 2f),
                    size = Size(bw, h - 4f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
            } else {
                // Overnight: start..24:00 and 00:00..end
                val x1 = w * (s / 1440f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x1, 2f),
                    size = Size((w - x1).coerceAtLeast(6f), h - 4f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(0f, 2f),
                    size = Size((w * (e / 1440f)).coerceAtLeast(6f), h - 4f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
            }
        }

        if (showNowMarker) {
            val nx = w * (minutesNow.coerceIn(0, 1440) / 1440f)
            drawLine(
                color = nowColor,
                start = Offset(nx, 0f),
                end = Offset(nx, h),
                strokeWidth = 3.dp.toPx()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusBlockCard(
    block: FocusBlockSchedule,
    use24Hour: Boolean,
    isActive: Boolean,
    isSkippedToday: Boolean,
    overlappingTitles: List<String>,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onSkipOrResumeToday: () -> Unit,
    onOpenPomodoro: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        onClick = onEdit,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(block.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${TimeFormat.formatMinutesOfDay(block.startMinutesOfDay, use24Hour)} – ${TimeFormat.formatMinutesOfDay(block.endMinutesOfDay, use24Hour)} · ${TimeFormat.formatDuration(block.durationMinutes() * 60_000L)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = block.enabled,
                    onCheckedChange = onToggleEnabled,
                    enabled = !(block.strictLock && isActive)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusPill(label = formatDaysSummary(block.activeDays))
                if (isActive) {
                    StatusPill(
                        label = "Active now",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                }
                if (isSkippedToday) {
                    StatusPill(
                        label = "Skipped today",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (block.strictLock) {
                    StatusPill(
                        label = "Strict",
                        icon = Icons.Rounded.Lock,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                if (block.dimToMonochrome) {
                    StatusPill(label = "E-Ink", icon = Icons.Rounded.Bedtime)
                }
                if (block.customAllowedPackages.isNotEmpty()) {
                    StatusPill(label = "${block.customAllowedPackages.size} apps allowed")
                }
                if (block.linkedSubjectName != null) {
                    StatusPill(
                        label = block.linkedTopicName?.let { "${block.linkedSubjectName} · $it" } ?: block.linkedSubjectName,
                        icon = Icons.Rounded.Timer
                    )
                }
            }

            if (overlappingTitles.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Overlaps: ${overlappingTitles.joinToString()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (!block.strictLock && block.enabled) {
                        TextButton(onClick = onSkipOrResumeToday) {
                            Text(if (isSkippedToday) "Resume today" else "Skip today")
                        }
                    }
                    if (block.linkedSubjectName != null) {
                        IconButton(onClick = onOpenPomodoro) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Open Pomodoro")
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit block", modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate block", modifier = Modifier.size(19.dp))
                    }
                    IconButton(
                        enabled = !(block.strictLock && isActive),
                        onClick = onDelete
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete block",
                            tint = if (block.strictLock && isActive) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FocusBlockEditorSheet(
    initialBlock: FocusBlockSchedule,
    existingBlocks: List<FocusBlockSchedule>,
    subjects: List<com.still.launcher.data.PomodoroSubject>,
    installedApps: List<InstalledApp>,
    use24Hour: Boolean,
    onDismiss: () -> Unit,
    onSave: (FocusBlockSchedule) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initialBlock.title) }
    var startMin by remember { mutableIntStateOf(initialBlock.startMinutesOfDay) }
    var endMin by remember { mutableIntStateOf(initialBlock.endMinutesOfDay) }
    var activeDays by remember { mutableStateOf(initialBlock.activeDays) }
    var strictLock by remember { mutableStateOf(initialBlock.strictLock) }
    var dimMono by remember { mutableStateOf(initialBlock.dimToMonochrome) }
    var linkedSubject by remember { mutableStateOf(initialBlock.linkedSubjectName) }
    var useCustomApps by remember { mutableStateOf(initialBlock.customAllowedPackages.isNotEmpty()) }
    var customAllowed by remember { mutableStateOf(initialBlock.customAllowedPackages) }

    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }

    val draft = FocusBlockSchedule(
        id = initialBlock.id.ifBlank { "draft" },
        title = title.trim().ifEmpty { "Focus Block" },
        enabled = true,
        startMinutesOfDay = startMin,
        endMinutesOfDay = endMin,
        activeDays = activeDays,
        strictLock = strictLock,
        dimToMonochrome = dimMono,
        customAllowedPackages = if (useCustomApps) customAllowed else emptySet(),
        linkedSubjectName = linkedSubject
    )
    val overlaps = remember(startMin, endMin, activeDays, existingBlocks) {
        FocusScheduleEngine.overlappingBlockTitles(draft, existingBlocks)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialBlock.id.isBlank()) "Schedule focus block" else "Edit focus block",
                style = MaterialTheme.typography.headlineMedium
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(32) },
                label = { Text("Block name") },
                placeholder = { Text("e.g., Morning Deep Work") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Start & End time pickers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { pickStart = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Starts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(TimeFormat.formatMinutesOfDay(startMin, use24Hour), style = MaterialTheme.typography.titleLarge)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { pickEnd = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Ends", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(TimeFormat.formatMinutesOfDay(endMin, use24Hour), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }

            Text(
                text = if (startMin == endMin) {
                    "Start and end time must differ"
                } else {
                    "Duration: ${TimeFormat.formatDuration(draft.durationMinutes() * 60_000L)}${if (startMin > endMin) " (overnight)" else ""}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (startMin == endMin) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )

            if (overlaps.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                        Text(
                            "Overlaps with ${overlaps.joinToString()}. Both will still enforce cleanly.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Repeat days + quick shortcuts
            SectionHeader(title = "Repeat days", subtitle = formatDaysSummary(activeDays))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = activeDays.size == 7,
                    onClick = { activeDays = setOf(1, 2, 3, 4, 5, 6, 7) },
                    label = { Text("Every day") }
                )
                FilterChip(
                    selected = activeDays == setOf(1, 2, 3, 4, 5),
                    onClick = { activeDays = setOf(1, 2, 3, 4, 5) },
                    label = { Text("Weekdays") }
                )
                FilterChip(
                    selected = activeDays == setOf(6, 7),
                    onClick = { activeDays = setOf(6, 7) },
                    label = { Text("Weekends") }
                )
            }
            val days = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                days.forEach { (isoDay, label) ->
                    val selected = isoDay in activeDays
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = {
                            val next = activeDays.toMutableSet()
                            if (isoDay in next) {
                                if (next.size > 1) next.remove(isoDay)
                            } else {
                                next.add(isoDay)
                            }
                            activeDays = next
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Linked Pomodoro Subject
            if (subjects.isNotEmpty()) {
                SectionHeader(title = "Link Pomodoro subject", subtitle = "Optional")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = linkedSubject == null,
                        onClick = { linkedSubject = null },
                        label = { Text("None") }
                    )
                    subjects.forEach { subject ->
                        FilterChip(
                            selected = linkedSubject == subject.name,
                            onClick = { linkedSubject = subject.name },
                            label = { Text(subject.name) }
                        )
                    }
                }
            }

            // Toggles
            EditorToggleRow(
                title = "Strict Lock",
                subtitle = "Disable Skip today, delete, and temporary overrides during this block",
                checked = strictLock,
                onCheckedChange = { strictLock = it }
            )
            EditorToggleRow(
                title = "Night Calm Monochrome",
                subtitle = "Dim launcher into pure black e-ink tones while active",
                checked = dimMono,
                onCheckedChange = { dimMono = it }
            )
            EditorToggleRow(
                title = "Custom allowed apps",
                subtitle = if (useCustomApps) "${customAllowed.size} selected (plus system essentials)" else "Uses global Focus essentials",
                checked = useCustomApps,
                onCheckedChange = {
                    useCustomApps = it
                    if (it && customAllowed.isEmpty()) showAppPicker = true
                }
            )
            if (useCustomApps) {
                OutlinedButton(
                    onClick = { showAppPicker = true },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Pick allowed apps (${customAllowed.size})")
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                enabled = startMin != endMin && activeDays.isNotEmpty(),
                onClick = {
                    onSave(
                        draft.copy(
                            id = initialBlock.id.ifBlank { "sched_${UUID.randomUUID().toString().take(8)}" },
                            enabled = initialBlock.enabled
                        )
                    )
                },
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (initialBlock.id.isBlank()) "Save focus block" else "Update block")
            }
        }
    }

    if (pickStart) {
        val state = rememberTimePickerState(
            initialHour = (startMin / 60).coerceIn(0, 23),
            initialMinute = (startMin % 60).coerceIn(0, 59),
            is24Hour = use24Hour
        )
        AlertDialog(
            onDismissRequest = { pickStart = false },
            title = { Text("Block starts") },
            text = { TimePicker(state = state) },
            confirmButton = {
                Button(onClick = {
                    startMin = state.hour * 60 + state.minute
                    pickStart = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { pickStart = false }) { Text("Cancel") } }
        )
    }

    if (pickEnd) {
        val state = rememberTimePickerState(
            initialHour = (endMin / 60).coerceIn(0, 23),
            initialMinute = (endMin % 60).coerceIn(0, 59),
            is24Hour = use24Hour
        )
        AlertDialog(
            onDismissRequest = { pickEnd = false },
            title = { Text("Block ends") },
            text = { TimePicker(state = state) },
            confirmButton = {
                Button(onClick = {
                    endMin = state.hour * 60 + state.minute
                    pickEnd = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { pickEnd = false }) { Text("Cancel") } }
        )
    }

    if (showAppPicker) {
        var search by remember { mutableStateOf("") }
        val filtered = remember(installedApps, search) {
            if (search.isBlank()) installedApps
            else installedApps.filter { it.label.contains(search, ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            title = { Text("Allowed apps for block") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search apps…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            val checked = app.packageName in customAllowed
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { nextChecked ->
                                        val next = customAllowed.toMutableSet()
                                        if (nextChecked) next.add(app.packageName) else next.remove(app.packageName)
                                        customAllowed = next
                                    }
                                )
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showAppPicker = false }, shape = CircleShape) {
                    Text("Done (${customAllowed.size})")
                }
            }
        )
    }
}

@Composable
private fun EditorToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

private fun formatDaysSummary(days: Set<Int>): String = when {
    days.size == 7 -> "Every day"
    days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
    days == setOf(6, 7) -> "Weekends"
    days.isEmpty() -> "No days"
    else -> days.sorted().joinToString(", ") { dayShortName(it) }
}

private fun dayShortName(iso: Int): String = when (iso) {
    1 -> "Mon"
    2 -> "Tue"
    3 -> "Wed"
    4 -> "Thu"
    5 -> "Fri"
    6 -> "Sat"
    else -> "Sun"
}

private fun dayFullName(iso: Int): String = when (iso) {
    1 -> "Monday"
    2 -> "Tuesday"
    3 -> "Wednesday"
    4 -> "Thursday"
    5 -> "Friday"
    6 -> "Saturday"
    else -> "Sunday"
}
