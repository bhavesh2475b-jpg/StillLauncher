package com.still.launcher.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.still.launcher.data.LaunchDecision
import com.still.launcher.ui.components.CustomDurationDialog
import com.still.launcher.ui.components.HoldToConfirmButton
import com.still.launcher.ui.components.StatusPill
import com.still.launcher.util.TimeFormat
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MindfulPauseOverlay(
    decision: LaunchDecision.Pause,
    onCancel: () -> Unit,
    onProceed: (durationMinutes: Int) -> Unit
) {
    var secondsLeft by remember(decision.packageName) { mutableIntStateOf(decision.waitSeconds) }
    var chosenMinutes by remember(decision.packageName) { mutableIntStateOf(5) }
    var showCustomIntention by remember { mutableStateOf(false) }

    LaunchedEffect(decision.packageName) {
        while (secondsLeft > 0) {
            delay(1_000L)
            secondsLeft -= 1
        }
    }

    val breathingTransition = rememberInfiniteTransition(label = "breathing")
    val breathScale by breathingTransition.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathScale"
    )
    val breathText = if (breathScale > 0.96f) "Inhale slowly…" else "Exhale gently…"

    val statusPadding = WindowInsets.statusBars.asPaddingValues()
    val navPadding = WindowInsets.navigationBars.asPaddingValues()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(
                top = statusPadding.calculateTopPadding() + 28.dp,
                bottom = navPadding.calculateBottomPadding() + 24.dp,
                start = 24.dp,
                end = 24.dp
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                StatusPill(
                    label = "Mindful Pause",
                    icon = Icons.Rounded.SelfImprovement,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Do you really need\n${decision.displayName}?",
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center
                )
                if (decision.usedTodayMillis > 0L || decision.opensToday > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = buildString {
                            if (decision.opensToday > 0) append("Opened ${decision.opensToday} times today")
                            if (decision.opensToday > 0 && decision.usedTodayMillis > 0L) append(" · ")
                            if (decision.usedTodayMillis > 0L) append("${TimeFormat.formatDuration(decision.usedTodayMillis)} used")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Breathing expressive shape
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(220.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(196.dp)
                            .scale(breathScale)
                            .clip(MaterialShapes.Cookie9Sided.toShape())
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(116.dp)
                            .scale(0.9f + (breathScale - 0.84f) * 0.4f)
                            .clip(MaterialShapes.SoftBurst.toShape())
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Text(
                            text = if (secondsLeft > 0) "$secondsLeft" else "Ready",
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (secondsLeft > 0) breathText else "Set your intention before entering",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(18.dp))

                // Intention timer chips + Custom
                val defaultIntentions = listOf(2, 5, 10)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    defaultIntentions.forEach { minutes ->
                        FilterChip(
                            selected = chosenMinutes == minutes,
                            onClick = { chosenMinutes = minutes },
                            label = { Text("${minutes}m") }
                        )
                    }
                    if (chosenMinutes !in defaultIntentions) {
                        FilterChip(
                            selected = true,
                            onClick = { showCustomIntention = true },
                            label = { Text("${chosenMinutes}m") }
                        )
                    }
                    InputChip(
                        selected = false,
                        onClick = { showCustomIntention = true },
                        label = { Text("Custom") },
                        leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp)) }
                    )
                }
            }

            // Action buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCancel,
                    shape = CircleShape,
                    contentPadding = PaddingValues(vertical = 18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Stay calm & go back", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = { onProceed(chosenMinutes) },
                    enabled = secondsLeft == 0,
                    shape = CircleShape,
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (secondsLeft > 0) {
                            "Wait ${secondsLeft}s to open"
                        } else {
                            "Open for ${TimeFormat.formatDuration(chosenMinutes * 60_000L)}"
                        }
                    )
                }
            }
        }
    }

    if (showCustomIntention) {
        CustomDurationDialog(
            title = "Custom intention timer",
            subtitle = "How many minutes do you intend to spend in ${decision.displayName}?",
            unitLabel = "min",
            initialValue = chosenMinutes,
            minValue = 1,
            maxValue = 120,
            steps = listOf(-1, 5, 10),
            onDismiss = { showCustomIntention = false },
            onConfirm = { minutes, _ ->
                chosenMinutes = minutes
                showCustomIntention = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BlockedAppOverlay(
    decision: LaunchDecision.Block,
    onGoHome: () -> Unit,
    onOverride: () -> Unit
) {
    val statusPadding = WindowInsets.statusBars.asPaddingValues()
    val navPadding = WindowInsets.navigationBars.asPaddingValues()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(
                top = statusPadding.calculateTopPadding() + 28.dp,
                bottom = navPadding.calculateBottomPadding() + 24.dp,
                start = 24.dp,
                end = 24.dp
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            StatusPill(
                label = decision.reason.title,
                icon = if (decision.allowOverride) Icons.Rounded.Block else Icons.Rounded.Lock,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(148.dp)
                        .clip(MaterialShapes.Clover4Leaf.toShape())
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = if (decision.allowOverride) Icons.Rounded.Block else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(54.dp)
                    )
                }

                Text(
                    text = decision.displayName,
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = decision.detail,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = onGoHome,
                    shape = CircleShape,
                    contentPadding = PaddingValues(vertical = 18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Return to Still", style = MaterialTheme.typography.labelLarge)
                }

                if (decision.allowOverride) {
                    HoldToConfirmButton(
                        label = "Hold to allow 5 min",
                        holdingLabel = "Release to stay focused…",
                        holdDurationMillis = 4_000L,
                        onConfirmed = onOverride
                    )
                } else {
                    Text(
                        text = "Strict Mode is keeping this app paused.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
