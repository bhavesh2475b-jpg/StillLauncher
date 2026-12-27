package com.still.launcher.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.still.launcher.SystemStatus
import com.still.launcher.data.InstalledApp
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.data.WellbeingSnapshot
import com.still.launcher.ui.components.BackHeader
import com.still.launcher.ui.components.ExpressiveScreenTimeBar
import com.still.launcher.ui.components.ExpressiveShapeBadge
import com.still.launcher.ui.components.SectionHeader
import com.still.launcher.ui.components.StatusPill
import com.still.launcher.util.TimeFormat

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WellbeingScreen(
    wellbeing: WellbeingSnapshot,
    preferences: LauncherPreferences,
    installedApps: List<InstalledApp>,
    systemStatus: SystemStatus,
    onOpenAppOptions: (InstalledApp) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val appByPackage = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val topUsage = remember(wellbeing.perAppToday, appByPackage) {
        wellbeing.perAppToday.values
            .filter { it.totalTimeMillis > 0L || it.openCount > 0 }
            .sortedByDescending { it.totalTimeMillis }
            .take(15)
    }

    val statusPadding = WindowInsets.statusBars.asPaddingValues()
    val navPadding = WindowInsets.navigationBars.asPaddingValues()

    LazyColumn(
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = statusPadding.calculateTopPadding() + 8.dp,
            bottom = navPadding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BackHeader(
                title = "Screen time",
                subtitle = "On-device only · never leaves your phone",
                backIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                onBack = onBack,
                trailing = {
                    TextButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Budget")
                    }
                }
            )
        }

        // Permission setup cards (honest real-state UX)
        if (!wellbeing.hasUsagePermission) {
            item {
                PermissionCard(
                    icon = Icons.Rounded.BarChart,
                    title = "Grant Usage Access",
                    description = "Required so Still can measure real daily screen time, show your 7-day trend, and enforce per-app time limits.",
                    buttonLabel = "Open Settings",
                    onClick = onOpenUsageAccess
                )
            }
        }

        if (!systemStatus.isBlockerServiceEnabled) {
            item {
                PermissionCard(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "Enable Focus Guard (optional)",
                    description = "Blocks distracting apps even when opened via notifications or recent apps. Reads only the package name — never screen content.",
                    buttonLabel = "Enable Guard",
                    onClick = onOpenAccessibility
                )
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Focus Guard is active across all entry points",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Today Hero Summary
        if (wellbeing.hasUsagePermission) {
            item {
                val budgetMillis = preferences.dailyBudgetMinutes.coerceAtLeast(15) * 60_000L
                val progress = (wellbeing.totalTodayMillis.toFloat() / budgetMillis).coerceIn(0f, 1f)
                val over = wellbeing.totalTodayMillis > budgetMillis

                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(22.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "TODAY",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = TimeFormat.formatDuration(wellbeing.totalTodayMillis),
                                    style = MaterialTheme.typography.displayMedium
                                )
                                Text(
                                    text = "Goal ${TimeFormat.formatDuration(budgetMillis)} · ${wellbeing.totalOpensToday} app opens",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ExpressiveShapeBadge(
                                shape = MaterialShapes.Clover4Leaf.toShape(),
                                containerColor = if (over) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (over) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                size = 64.dp
                            ) {
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (over) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        ExpressiveScreenTimeBar(
                            progress = progress,
                            color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 7-day rolling pill chart
            if (wellbeing.weeklyTrend.isNotEmpty()) {
                item {
                    val maxMillis = (wellbeing.weeklyTrend.maxOfOrNull { it.totalTimeMillis } ?: 0L)
                        .coerceAtLeast(preferences.dailyBudgetMinutes * 60_000L)
                        .coerceAtLeast(1L)
                    val weekTotal = wellbeing.weeklyTrend.sumOf { it.totalTimeMillis }
                    val weekAvg = weekTotal / wellbeing.weeklyTrend.size

                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            SectionHeader(
                                title = "Last 7 days",
                                subtitle = "Avg ${TimeFormat.formatDuration(weekAvg)}/day"
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                wellbeing.weeklyTrend.forEach { day ->
                                    val targetFraction = (day.totalTimeMillis.toFloat() / maxMillis).coerceIn(0.06f, 1f)
                                    val animatedFraction by animateFloatAsState(
                                        targetValue = targetFraction,
                                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                        label = "barHeight_${day.dateEpochDay}"
                                    )
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(24.dp)
                                                .height((96f * animatedFraction).dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (day.isToday) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.secondaryContainer
                                                    }
                                                )
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = day.dayLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (day.isToday) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Per-app breakdown
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(
                    title = "Top apps today",
                    subtitle = "Tap any app to curb"
                )
            }

            if (topUsage.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No foreground usage recorded yet today. Enjoy the stillness!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                val maxAppMillis = topUsage.first().totalTimeMillis.coerceAtLeast(1L)
                items(topUsage, key = { it.packageName }) { entry ->
                    val installed = appByPackage[entry.packageName]
                    val rule = preferences.rules[entry.packageName]
                    val label = rule?.alias?.takeIf { it.isNotBlank() }
                        ?: installed?.label
                        ?: entry.packageName.substringAfterLast('.')
                    val barFraction = (entry.totalTimeMillis.toFloat() / maxAppMillis).coerceIn(0.05f, 1f)

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(enabled = installed != null) {
                                installed?.let(onOpenAppOptions)
                            }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = buildString {
                                            append("${entry.openCount} opens")
                                            rule?.dailyLimitMinutes?.let { append(" · ${it}m limit") }
                                            if (rule?.isBlocked == true) append(" · Blocked")
                                            if (rule?.isHidden == true) append(" · Hidden")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    label = TimeFormat.formatDuration(entry.totalTimeMillis),
                                    containerColor = if (rule?.isBlocked == true) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    contentColor = if (rule?.isBlocked == true) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                if (installed != null) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(barFraction)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onClick,
                shape = CircleShape
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(buttonLabel)
            }
        }
    }
}
