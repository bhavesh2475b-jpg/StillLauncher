package com.still.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Reusable Material 3 Expressive dialog for choosing any custom duration
 * (minutes, seconds, etc.) with numeric input, quick step adjustments,
 * and an optional "Save as preset" toggle.
 */
@Composable
fun CustomDurationDialog(
    title: String,
    subtitle: String? = null,
    unitLabel: String = "min",
    initialValue: Int,
    minValue: Int = 1,
    maxValue: Int = 480,
    steps: List<Int> = listOf(-5, 5, 15),
    allowSavePreset: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (value: Int, saveAsPreset: Boolean) -> Unit
) {
    var text by remember { mutableStateOf(initialValue.coerceIn(minValue, maxValue).toString()) }
    var saveAsPreset by remember { mutableStateOf(false) }

    val parsed = text.toIntOrNull()
    val validValue = parsed?.takeIf { it in minValue..maxValue }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { next ->
                        text = next.filter { it.isDigit() }.take(4)
                    },
                    label = { Text("Duration ($unitLabel)") },
                    supportingText = {
                        Text("Range: $minValue–$maxValue $unitLabel")
                    },
                    isError = text.isNotEmpty() && validValue == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    steps.forEach { delta ->
                        val label = if (delta > 0) "+$delta" else delta.toString()
                        FilledTonalButton(
                            onClick = {
                                val base = text.toIntOrNull() ?: initialValue
                                text = (base + delta).coerceIn(minValue, maxValue).toString()
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(label)
                        }
                    }
                }

                if (allowSavePreset) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = saveAsPreset,
                            onCheckedChange = { saveAsPreset = it }
                        )
                        Text(
                            text = "Save as reusable preset",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = validValue != null,
                onClick = {
                    validValue?.let { onConfirm(it, saveAsPreset) }
                },
                shape = CircleShape
            ) {
                Text("Set")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
