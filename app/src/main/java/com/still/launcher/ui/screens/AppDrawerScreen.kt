package com.still.launcher.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.still.launcher.data.InstalledApp
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.data.WellbeingSnapshot
import com.still.launcher.ui.components.BackHeader
import com.still.launcher.ui.components.MonochromeAppIcon
import com.still.launcher.ui.components.StatusPill
import com.still.launcher.util.TimeFormat

private enum class DrawerFilter(val label: String) {
    ALL("All"),
    ESSENTIALS("Essentials"),
    PINNED("Pinned"),
    LIMITED("Limited"),
    BLOCKED("Blocked")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerScreen(
    installedApps: List<InstalledApp>,
    preferences: LauncherPreferences,
    wellbeing: WellbeingSnapshot,
    getIcon: (String) -> Drawable?,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenOptions: (InstalledApp) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DrawerFilter.ALL) }

    val visibleApps = remember(installedApps, preferences.rules, query, filter) {
        installedApps
            .filter { app ->
                val rule = preferences.rules[app.packageName]
                // Hidden apps NEVER appear in the drawer
                if (rule?.isHidden == true) return@filter false

                val matchesFilter = when (filter) {
                    DrawerFilter.ALL -> true
                    DrawerFilter.ESSENTIALS -> app.isSystemEssential || rule?.allowedInFocus == true
                    DrawerFilter.PINNED -> rule?.isPinned == true
                    DrawerFilter.LIMITED -> (rule?.dailyLimitMinutes ?: 0) > 0 || rule?.mindfulPauseEnabled == true
                    DrawerFilter.BLOCKED -> rule?.isBlocked == true
                }
                if (!matchesFilter) return@filter false

                if (query.isBlank()) true else {
                    val display = rule?.alias?.takeIf { it.isNotBlank() } ?: app.label
                    display.contains(query, ignoreCase = true) || app.label.contains(query, ignoreCase = true)
                }
            }
            .sortedBy { app ->
                (preferences.rules[app.packageName]?.alias?.takeIf { it.isNotBlank() } ?: app.label).lowercase()
            }
    }

    val grouped = remember(visibleApps, preferences.rules) {
        visibleApps.groupBy { app ->
            val display = preferences.rules[app.packageName]?.alias?.takeIf { it.isNotBlank() } ?: app.label
            val first = display.firstOrNull()?.uppercaseChar() ?: '#'
            if (first.isLetter()) first.toString() else "#"
        }.toSortedMap()
    }

    val hiddenCount = remember(preferences.rules) {
        preferences.rules.values.count { it.isHidden }
    }

    val statusPadding = WindowInsets.statusBars.asPaddingValues()
    val navPadding = WindowInsets.navigationBars.asPaddingValues()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = statusPadding.calculateTopPadding() + 8.dp)
    ) {
        BackHeader(
            title = "All apps",
            subtitle = buildString {
                append("${visibleApps.size} visible")
                if (hiddenCount > 0) append(" · $hiddenCount hidden in vault")
            },
            backIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onBack = onBack,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(10.dp))

        // Expressive pill search bar
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search apps calmly…") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )

        Spacer(Modifier.height(10.dp))

        // Expressive filter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DrawerFilter.entries.forEach { entry ->
                FilterChip(
                    selected = filter == entry,
                    onClick = { filter = entry },
                    label = { Text(entry.label) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (visibleApps.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Text("No apps match", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Try another filter or clear your search. Hidden apps stay tucked away inside Settings → Hidden Apps Vault.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = navPadding.calculateBottomPadding() + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                grouped.forEach { (letter, appsInLetter) ->
                    item(key = "header_$letter") {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 14.dp, bottom = 4.dp, start = 4.dp)
                        )
                    }
                    items(appsInLetter, key = { it.packageName }) { app ->
                        val rule = preferences.rules[app.packageName]
                        val displayName = rule?.alias?.takeIf { it.isNotBlank() } ?: app.label
                        val usage = wellbeing.perAppToday[app.packageName]
                        val limit = rule?.dailyLimitMinutes

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { onOpenOptions(app) }
                                )
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (preferences.showIconsInDrawer) {
                                MonochromeAppIcon(
                                    drawable = getIcon(app.packageName),
                                    contentDescription = displayName,
                                    size = 34.dp
                                )
                                Spacer(Modifier.width(12.dp))
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (rule?.isBlocked == true) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.onBackground
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (wellbeing.hasUsagePermission && (usage?.totalTimeMillis ?: 0L) > 0L) {
                                    Text(
                                        text = buildString {
                                            append(TimeFormat.formatDuration(usage?.totalTimeMillis ?: 0L))
                                            if (limit != null) append(" / ${limit}m limit")
                                            if ((usage?.openCount ?: 0) > 0) append(" · ${usage?.openCount} opens")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (rule?.isBlocked == true) {
                                    StatusPill(
                                        label = "Blocked",
                                        icon = Icons.Rounded.Block,
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                } else if (rule?.mindfulPauseEnabled == true) {
                                    StatusPill(
                                        label = "Pause",
                                        icon = Icons.Rounded.SelfImprovement
                                    )
                                } else if (limit != null) {
                                    StatusPill(
                                        label = "${limit}m",
                                        icon = Icons.Rounded.Timer
                                    )
                                } else if (rule?.isPinned == true) {
                                    StatusPill(
                                        label = "Home",
                                        icon = Icons.Rounded.PushPin,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }

                                IconButton(onClick = { onOpenOptions(app) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "App controls",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
