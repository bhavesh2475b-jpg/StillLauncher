package com.still.launcher.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.still.launcher.data.InstalledApp
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.ui.components.BackHeader
import com.still.launcher.ui.components.HoldToConfirmButton

@Composable
fun VaultScreen(
    installedApps: List<InstalledApp>,
    preferences: LauncherPreferences,
    onLaunchApp: (InstalledApp) -> Unit,
    onUnhideApp: (String) -> Unit,
    onOpenOptions: (InstalledApp) -> Unit,
    onBack: () -> Unit
) {
    val requiresGate = preferences.vaultPin != null || preferences.requireHoldForVault
    var unlocked by remember { mutableStateOf(!requiresGate) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    val hiddenApps = remember(installedApps, preferences.rules) {
        installedApps
            .filter { preferences.rules[it.packageName]?.isHidden == true }
            .sortedBy { it.label.lowercase() }
    }

    val statusPadding = WindowInsets.statusBars.asPaddingValues()
    val navPadding = WindowInsets.navigationBars.asPaddingValues()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = statusPadding.calculateTopPadding() + 8.dp)
    ) {
        BackHeader(
            title = "Hidden vault",
            subtitle = "${hiddenApps.size} hidden apps",
            backIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onBack = onBack,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        if (!unlocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = navPadding.calculateBottomPadding() + 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (preferences.vaultPin != null) "Enter Vault PIN" else "Intentional unlock",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = if (preferences.vaultPin != null) {
                                "Hidden apps stay invisible until you enter your 4-digit PIN."
                            } else {
                                "Press and hold below to pause muscle memory and reveal hidden apps."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        if (preferences.vaultPin != null) {
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { next ->
                                    pinInput = next.filter { it.isDigit() }.take(4)
                                    pinError = false
                                },
                                label = { Text("4-digit PIN") },
                                singleLine = true,
                                isError = pinError,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                supportingText = if (pinError) {
                                    { Text("Incorrect PIN") }
                                } else null,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (pinInput == preferences.vaultPin) {
                                        unlocked = true
                                    } else {
                                        pinError = true
                                        pinInput = ""
                                    }
                                },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Unlock vault")
                            }
                        } else {
                            HoldToConfirmButton(
                                label = "Hold to unlock vault",
                                holdingLabel = "Opening vault…",
                                holdDurationMillis = 3_500L,
                                onConfirmed = { unlocked = true }
                            )
                        }
                    }
                }
            }
        } else if (hiddenApps.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("No hidden apps", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Long-press any distracting app in the App Drawer and toggle \"Hide from Launcher\" to tuck it away here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    bottom = navPadding.calculateBottomPadding() + 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(hiddenApps, key = { it.packageName }) { app ->
                    val rule = preferences.rules[app.packageName]
                    val displayName = rule?.alias?.takeIf { it.isNotBlank() } ?: app.label
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        onClick = { onOpenOptions(app) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(displayName, style = MaterialTheme.typography.titleMedium)
                                if (rule?.isBlocked == true) {
                                    Text(
                                        "Also blocked",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            TextButton(onClick = { onUnhideApp(app.packageName) }) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Unhide")
                            }
                            IconButton(onClick = { onLaunchApp(app) }) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open ${app.label}")
                            }
                        }
                    }
                }
            }
        }
    }
}
