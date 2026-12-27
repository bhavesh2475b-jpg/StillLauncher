package com.still.launcher.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.still.launcher.data.ClockStyle
import com.still.launcher.util.TimeFormat
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveClock(
    style: ClockStyle,
    localDateTime: LocalDateTime,
    use24Hour: Boolean,
    modifier: Modifier = Modifier
) {
    val effectSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    AnimatedContent(
        targetState = style,
        transitionSpec = {
            (fadeIn(effectSpec) + scaleIn(initialScale = 0.94f, animationSpec = spatialSpec))
                .togetherWith(fadeOut(effectSpec))
        },
        label = "expressiveClock",
        modifier = modifier
    ) { targetStyle ->
        ClockContent(
            style = targetStyle,
            localDateTime = localDateTime,
            use24Hour = use24Hour,
            compact = false
        )
    }
}

@Composable
private fun ClockContent(
    style: ClockStyle,
    localDateTime: LocalDateTime,
    use24Hour: Boolean,
    compact: Boolean
) {
    val hour24 = localDateTime.hour
    val minute = localDateTime.minute
    val hourDisplay = remember(hour24, use24Hour) {
        if (use24Hour) {
            String.format(Locale.US, "%02d", hour24)
        } else {
            val h12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            if (compact) h12.toString() else String.format(Locale.US, "%d", h12)
        }
    }
    val hourPadded = remember(hour24, use24Hour) {
        if (use24Hour) {
            String.format(Locale.US, "%02d", hour24)
        } else {
            val h12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            String.format(Locale.US, "%02d", h12)
        }
    }
    val minuteStr = remember(minute) { String.format(Locale.US, "%02d", minute) }
    val amPm = remember(hour24, use24Hour) {
        if (use24Hour) "" else if (hour24 < 12) "AM" else "PM"
    }

    when (style) {
        ClockStyle.MINIMAL -> MinimalClock(hourDisplay, minuteStr, amPm, compact)
        ClockStyle.STACKED -> StackedClock(hourPadded, minuteStr, amPm, compact)
        ClockStyle.ANALOG -> PebbleAnalogClock(hour24, minute, "$hourDisplay:$minuteStr", amPm, compact)
        ClockStyle.EDITORIAL -> EditorialSerifClock(hourDisplay, minuteStr, amPm, compact)
        ClockStyle.PILL -> PillTileClock(hourPadded, minuteStr, amPm, compact)
        ClockStyle.WORDS -> WordClock(hour24, minute, "$hourDisplay:$minuteStr", amPm, compact)
    }
}

@Composable
private fun MinimalClock(hour: String, minute: String, amPm: String, compact: Boolean) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = "$hour:$minute",
            style = if (compact) {
                MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Light,
                    fontFeatureSettings = "tnum"
                )
            } else {
                MaterialTheme.typography.displayLarge.copy(
                    fontFeatureSettings = "tnum"
                )
            },
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )
        if (amPm.isNotEmpty()) {
            Spacer(Modifier.width(if (compact) 3.dp else 6.dp))
            Text(
                text = amPm,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = if (compact) 3.dp else 12.dp)
            )
        }
    }
}

@Composable
private fun StackedClock(hour: String, minute: String, amPm: String, compact: Boolean) {
    val size = if (compact) 28.sp else 64.sp
    val line = if (compact) 26.sp else 58.sp
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else (-4).dp)) {
        Text(
            text = hour,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = size,
                lineHeight = line,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-2).sp,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = minute,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = size,
                    lineHeight = line,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-2).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            if (amPm.isNotEmpty() && !compact) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = amPm,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PebbleAnalogClock(
    hour24: Int,
    minute: Int,
    digitalFallback: String,
    amPm: String,
    compact: Boolean
) {
    val dialSize: Dp = if (compact) 58.dp else 132.dp
    val handColor = MaterialTheme.colorScheme.onPrimaryContainer
    val minuteColor = MaterialTheme.colorScheme.primary
    val tickColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.28f)
    val bgColor = MaterialTheme.colorScheme.primaryContainer

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 18.dp)
    ) {
        Box(
            modifier = Modifier
                .size(dialSize)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(dialSize * 0.84f)) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Subtle 12 / 3 / 6 / 9 index dots
                for (i in 0 until 12) {
                    val angle = (i * 30.0 - 90.0) * PI / 180.0
                    val dotRadius = if (i % 3 == 0) {
                        if (compact) 1.6.dp.toPx() else 2.8.dp.toPx()
                    } else {
                        if (compact) 0.8.dp.toPx() else 1.4.dp.toPx()
                    }
                    val dist = radius * 0.82f
                    drawCircle(
                        color = if (i % 3 == 0) handColor.copy(alpha = 0.5f) else tickColor,
                        radius = dotRadius,
                        center = Offset(
                            x = center.x + (dist * cos(angle)).toFloat(),
                            y = center.y + (dist * sin(angle)).toFloat()
                        )
                    )
                }

                // Hour hand
                val hourFraction = (hour24 % 12) + minute / 60f
                val hourAngle = (hourFraction * 30.0 - 90.0) * PI / 180.0
                val hourLen = radius * 0.46f
                drawLine(
                    color = handColor,
                    start = center,
                    end = Offset(
                        x = center.x + (hourLen * cos(hourAngle)).toFloat(),
                        y = center.y + (hourLen * sin(hourAngle)).toFloat()
                    ),
                    strokeWidth = if (compact) 3.dp.toPx() else 6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Minute hand
                val minuteAngle = (minute * 6.0 - 90.0) * PI / 180.0
                val minuteLen = radius * 0.68f
                drawLine(
                    color = minuteColor,
                    start = center,
                    end = Offset(
                        x = center.x + (minuteLen * cos(minuteAngle)).toFloat(),
                        y = center.y + (minuteLen * sin(minuteAngle)).toFloat()
                    ),
                    strokeWidth = if (compact) 2.dp.toPx() else 4.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Center pebble dot
                drawCircle(
                    color = bgColor,
                    radius = if (compact) 2.dp.toPx() else 4.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = minuteColor,
                    radius = if (compact) 1.dp.toPx() else 2.2.dp.toPx(),
                    center = center
                )
            }
        }

        if (!compact) {
            Column {
                Text(
                    text = digitalFallback,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (amPm.isNotEmpty()) {
                    Text(
                        text = amPm,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialSerifClock(hour: String, minute: String, amPm: String, compact: Boolean) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = hour,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = FontFamily.Serif,
                fontSize = if (compact) 29.sp else 70.sp,
                lineHeight = if (compact) 32.sp else 74.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = (-1.5).sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )
        Text(
            text = " · ",
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = FontFamily.Serif,
                fontSize = if (compact) 24.sp else 54.sp,
                lineHeight = if (compact) 30.sp else 68.sp
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
        Text(
            text = minute,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontSize = if (compact) 29.sp else 70.sp,
                lineHeight = if (compact) 32.sp else 74.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1.5).sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )
        if (amPm.isNotEmpty() && !compact) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = amPm.lowercase(Locale.getDefault()),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun PillTileClock(hour: String, minute: String, amPm: String, compact: Boolean) {
    val tileShape = RoundedCornerShape(if (compact) 12.dp else 24.dp)
    val hPad = if (compact) 9.dp else 18.dp
    val vPad = if (compact) 6.dp else 12.dp
    val fontSize = if (compact) 22.sp else 52.sp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
    ) {
        Surface(
            shape = tileShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ) {
            Text(
                text = hour,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = fontSize,
                    lineHeight = fontSize,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                modifier = Modifier.padding(horizontal = hPad, vertical = vPad)
            )
        }
        Surface(
            shape = tileShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Text(
                text = minute,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = fontSize,
                    lineHeight = fontSize,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                modifier = Modifier.padding(horizontal = hPad, vertical = vPad)
            )
        }
        if (amPm.isNotEmpty() && !compact) {
            Text(
                text = amPm,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp)
            )
        }
    }
}

@Composable
private fun WordClock(
    hour24: Int,
    minute: Int,
    digitalSubtext: String,
    amPm: String,
    compact: Boolean
) {
    val (firstLine, secondLine) = remember(hour24, minute) {
        TimeFormat.formatWordTime(hour24, minute)
    }

    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp)) {
        Text(
            text = firstLine,
            style = if (compact) {
                MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 16.sp
                )
            } else {
                MaterialTheme.typography.displaySmall.copy(
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.8).sp
                )
            },
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = secondLine,
            style = if (compact) {
                MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 16.sp
                )
            } else {
                MaterialTheme.typography.displaySmall.copy(
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.8).sp
                )
            },
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!compact) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (amPm.isNotEmpty()) "$digitalSubtext $amPm" else digitalSubtext,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ClockStylePickerGrid(
    selectedStyle: ClockStyle,
    localDateTime: LocalDateTime,
    use24Hour: Boolean,
    onSelect: (ClockStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember { ClockStyle.entries.chunked(2) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { style ->
                    val selected = style == selectedStyle
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        onClick = { onSelect(style) },
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (selected) 2.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(22.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                ClockContent(
                                    style = style,
                                    localDateTime = localDateTime,
                                    use24Hour = use24Hour,
                                    compact = true
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = style.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockStylePickerSheet(
    selectedStyle: ClockStyle,
    localDateTime: LocalDateTime,
    use24Hour: Boolean,
    onSelect: (ClockStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text("Clock style", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Long-press the clock anytime on Home to switch",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ClockStylePickerGrid(
                selectedStyle = selectedStyle,
                localDateTime = localDateTime,
                use24Hour = use24Hour,
                onSelect = { style ->
                    onSelect(style)
                    onDismiss()
                }
            )
        }
    }
}
