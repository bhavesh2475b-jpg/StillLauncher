package com.still.launcher.ui.screens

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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.still.launcher.data.DowntimeSchedule
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.ui.components.BackHeader
import com.still.launcher.ui.components.SectionHeader
import com.still.launcher.ui.components.StatusPill
import com.still.launcher.util.BlockPolicyEngine
import com.still.launcher.util.TimeFormat

@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class
)
@Composable
fun FocusScreen(
    nowMillis: Long,
    preferences: LauncherPreferences,
    onStartFocus: (label: String, durationMinutes: Int, strictLock: Boolean) -> Unit,
    onEndFocus: () -> Unit,
    onUpdateDowntime: ((DowntimeSchedule) -> DowntimeSchedule) -> Unit,
    onBack: () -> Unit
) {
    val focus = preferences.focusSession
    val focusActive = focus.isActive(nowMillis)
    val downtimeActive = BlockPolicyEngine.isDowntimeActive(preferences.downtime, nowMillis)

    var selectedMinutes by remember { mutableIntStateOf(25) }
    var selectedLabel by remember { mutableStateOf("Deep Work") }
    var strictLock by remember { mutableStateOf(false) }

    var editingStartTime by remember { mutableStateOf(false) }
    var editingEndTime by remember { mutableStateOf(false) }

    val statusPadding = WindowInsets.statusBars.asPaddingValues()
    val navPadding = WindowInsets.navigationBars.asPaddingValues()

    val allowedCount = remember(preferences.rules) {
        preferences.rules.values.count { it.allowedInFocus }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = statusPadding.calculateTopPadding() + 8.dp,
            bottom = navPadding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            BackHeader(
                title = "Focus & Downtime",
                subtitle = "Keep essentials open, pause the noise",
                backIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                onBack = onBack
            )
        }

        // Focus Session hero card
        item {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = if (focusActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (focusActive) {
                        val total = (focus.endEpochMillis - focus.startEpochMillis).coerceAtLeast(1L)
                        val remaining = focus.remainingMillis(nowMillis)
                        val elapsedProgress = (1f - remaining.toFloat() / total).coerceIn(0f, 1f)

                        StatusPill(
                            label = if (focus.strictLock) "${focus.label} · Strict" else focus.label,
                            icon = if (focus.strictLock) Icons.Rounded.Lock else null,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.height(22.dp))
                        Box(contentAlignment = Alignment.Center) {
                            CircularWavyProgressIndicator(
                                progress = { elapsedProgress },
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                                modifier = Modifier.size(168.dp)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = TimeFormat.formatCountdown(remaining),
                                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "remaining",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = "Only Phone, system essentials, and $allowedCount allowed apps stay open.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(16.dp))
                        if (focus.strictLock) {
                            Text(
                                text = "Strict Lock prevents ending early.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            OutlinedButton(
                                onClick = onEndFocus,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("End session")
                            }
                        }
                    } else {
                        SectionHeader(
                            title = "Focus session",
                            subtitle = "$allowedCount apps allowed"
                        )
                        Spacer(Modifier.height(14.dp))

                        val labels = listOf("Deep Work", "Study", "Unplug", "Read")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            labels.forEach { label ->
                                FilterChip(
                                    selected = selectedLabel == label,
                                    onClick = { selectedLabel = label },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        val durations = listOf(15, 25, 45, 60, 90)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            durations.forEach { min ->
                                FilterChip(
                                    selected = selectedMinutes == min,
                                    onClick = { selectedMinutes = min },
                                    label = { Text("${min}m") }
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            onClick = { strictLock = !strictLock },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (strictLock) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Strict Lock", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "No ending early or bypassing",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = strictLock, onCheckedChange = { strictLock = it })
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        Button(
                            onClick = { onStartFocus(selectedLabel, selectedMinutes, strictLock) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(vertical = 16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Start ${selectedMinutes}m $selectedLabel")
                        }
                    }
                }
            }
        }

        // Scheduled Downtime Card
        item {
            val downtime = preferences.downtime
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = if (downtimeActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bedtime Downtime", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (downtimeActive) "Active right now" else "Pause distractions on a schedule",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = downtime.enabled,
                            onCheckedChange = { enabled ->
                                onUpdateDowntime { it.copy(enabled = enabled) }
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            onClick = { editingStartTime = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Starts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    TimeFormat.formatMinutesOfDay(downtime.startMinutesOfDay, preferences.use24HourClock),
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            onClick = { editingEndTime = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Ends", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    TimeFormat.formatMinutesOfDay(downtime.endMinutesOfDay, preferences.use24HourClock),
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                        }
                    }

                    // Active days selector (Mon=1 .. Sun=7)
                    val days = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        days.forEach { (isoDay, label) ->
                            val selected = isoDay in downtime.activeDays
                            Surface(
                                shape = CircleShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                contentColor = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                onClick = {
                                    onUpdateDowntime { current ->
                                        val next = current.activeDays.toMutableSet()
                                        if (isoDay in next) next.remove(isoDay) else next.add(isoDay)
                                        current.copy(activeDays = next)
                                    }
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(label, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Night Calm Monochrome", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Dims launcher into pure black e-ink tones during downtime",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = downtime.dimToMonochrome,
                            onCheckedChange = { dim ->
                                onUpdateDowntime { it.copy(dimToMonochrome = dim) }
                            }
                        )
                    }
                }
            }
        }
    }

    if (editingStartTime) {
        TimePickerDialog(
            title = "Downtime starts",
            initialMinutes = preferences.downtime.startMinutesOfDay,
            is24Hour = preferences.use24HourClock,
            onDismiss = { editingStartTime = false },
            onConfirm = { newMinutes ->
                onUpdateDowntime { it.copy(startMinutesOfDay = newMinutes) }
                editingStartTime = false
            }
        )
    }

    if (editingEndTime) {
        TimePickerDialog(
            title = "Downtime ends",
            initialMinutes = preferences.downtime.endMinutesOfDay,
            is24Hour = preferences.use24HourClock,
            onDismiss = { editingEndTime = false },
            onConfirm = { newMinutes ->
                onUpdateDowntime { it.copy(endMinutesOfDay = newMinutes) }
                editingEndTime = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    title: String,
    initialMinutes: Int,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinutes / 60).coerceIn(0, 23),
        initialMinute = (initialMinutes % 60).coerceIn(0, 59),
        is24Hour = is24Hour
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            Button(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
