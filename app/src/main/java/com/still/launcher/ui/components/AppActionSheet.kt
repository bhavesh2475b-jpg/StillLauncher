package com.still.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.still.launcher.data.AppRule
import com.still.launcher.data.InstalledApp
import com.still.launcher.util.TimeFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppActionSheet(
    app: InstalledApp,
    rule: AppRule,
    usedTodayMillis: Long,
    opensToday: Int,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleHidden: () -> Unit,
    onToggleBlocked: () -> Unit,
    onToggleMindfulPause: () -> Unit,
    onToggleAllowedInFocus: () -> Unit,
    onSetDailyLimit: (Int?) -> Unit,
    onSetAlias: (String?) -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstall: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showRenameDialog by remember { mutableStateOf(false) }
    var showCustomLimitDialog by remember { mutableStateOf(false) }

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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.alias?.takeIf { it.isNotBlank() } ?: app.label,
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = buildString {
                            if (!rule.alias.isNullOrBlank()) append("${app.label} · ")
                            append("${TimeFormat.formatDuration(usedTodayMillis)} today")
                            if (opensToday > 0) append(" · $opensToday opens")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { showRenameDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Rename")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Toggle Controls
            RuleToggleRow(
                icon = Icons.Rounded.PushPin,
                title = "Pin to Home",
                subtitle = "Keep among your 6 essentials",
                checked = rule.isPinned,
                onCheckedChange = { onTogglePin() }
            )

            RuleToggleRow(
                icon = Icons.Rounded.SelfImprovement,
                title = "Mindful Pause",
                subtitle = "Take a breath before opening",
                checked = rule.mindfulPauseEnabled,
                onCheckedChange = { onToggleMindfulPause() }
            )

            RuleToggleRow(
                icon = Icons.Rounded.Block,
                title = "Block App",
                subtitle = "Stop launches to protect your focus",
                checked = rule.isBlocked,
                onCheckedChange = { onToggleBlocked() }
            )

            RuleToggleRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Hide from Launcher",
                subtitle = "Move to the protected Hidden Apps Vault",
                checked = rule.isHidden,
                onCheckedChange = { onToggleHidden() }
            )

            RuleToggleRow(
                icon = Icons.Rounded.Workspaces,
                title = "Allow in Focus & Downtime",
                subtitle = "Keep reachable when blocking distractions",
                checked = rule.allowedInFocus,
                onCheckedChange = { onToggleAllowedInFocus() }
            )

            // Daily time limit picker
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Daily time limit", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = rule.dailyLimitMinutes?.let { "${TimeFormat.formatDuration(it * 60_000L)} per day" } ?: "No daily limit",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val presets = listOf<Int?>(null, 5, 10, 15, 30, 45, 60)
                    val isCustomLimit = rule.dailyLimitMinutes != null && rule.dailyLimitMinutes !in presets
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = rule.dailyLimitMinutes == preset,
                                onClick = { onSetDailyLimit(preset) },
                                label = { Text(preset?.let { "${it}m" } ?: "Off") }
                            )
                        }
                        if (isCustomLimit) {
                            FilterChip(
                                selected = true,
                                onClick = { showCustomLimitDialog = true },
                                label = { Text("${rule.dailyLimitMinutes}m") }
                            )
                        }
                        InputChip(
                            selected = false,
                            onClick = { showCustomLimitDialog = true },
                            label = { Text("Custom") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                            }
                        )
                    }
                }
            }

            // System actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    onClick = {
                        onDismiss()
                        onOpenAppInfo()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("App Info", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = {
                        onDismiss()
                        onUninstall()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Uninstall", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (showCustomLimitDialog) {
        CustomDurationDialog(
            title = "Custom daily limit",
            subtitle = "Set a daily budget for ${app.label} (1–720 minutes).",
            unitLabel = "min",
            initialValue = rule.dailyLimitMinutes ?: 20,
            minValue = 1,
            maxValue = 720,
            steps = listOf(-5, 5, 15),
            onDismiss = { showCustomLimitDialog = false },
            onConfirm = { minutes, _ ->
                onSetDailyLimit(minutes)
                showCustomLimitDialog = false
            }
        )
    }

    if (showRenameDialog) {
        var aliasText by remember { mutableStateOf(rule.alias ?: "") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename alias") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Give ${app.label} a calmer, neutral label (e.g. \"Feed\" or \"Short video\"). Leave blank to restore default.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = aliasText,
                        onValueChange = { aliasText = it.take(28) },
                        singleLine = true,
                        placeholder = { Text(app.label) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetAlias(aliasText)
                    showRenameDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RuleToggleRow(
    icon: ImageVector,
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
