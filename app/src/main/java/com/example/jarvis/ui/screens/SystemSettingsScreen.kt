package com.example.jarvis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarvis.actions.DeviceTelemetry
import com.example.jarvis.data.AssistantLanguage
import com.example.jarvis.data.JarvisSettings
import com.example.jarvis.security.PermissionSnapshot
import com.example.jarvis.ui.components.StatusPill
import com.example.jarvis.voice.VoiceUiState
import com.example.ui.theme.LocalJarvisColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemSettingsScreen(
    settings: JarvisSettings,
    voiceState: VoiceUiState,
    permissions: PermissionSnapshot,
    telemetry: DeviceTelemetry,
    wakeWordRunning: Boolean,
    wakeWordStatus: String,
    installedAppCount: Int,
    onToggleTheme: () -> Unit,
    onLanguageSelected: (AssistantLanguage) -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onToggleContinuous: () -> Unit,
    onVoiceTuningChanged: (rate: Float, pitch: Float, volume: Float) -> Unit,
    onVoiceSelected: (String) -> Unit,
    onTestVoice: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenSettings: (String) -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current
    var voiceDropdownOpen by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Text("SYSTEM & SERVICES", style = MaterialTheme.typography.headlineSmall, color = cs.onBackground)
            Text(
                "Voice engine, wake word, permissions, device telemetry & integrations.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }

        // Appearance & Language
        item {
            SectionCard(title = "Appearance & Language") {
                SwitchRow(
                    title = "Dark Navy Command Theme",
                    subtitle = if (settings.darkTheme) "Active: Arc-Reactor Dark" else "Active: Arctic Light",
                    checked = settings.darkTheme,
                    onCheckedChange = { onToggleTheme() },
                )
                Spacer(Modifier.height(6.dp))
                Text("Assistant Language", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    AssistantLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { onLanguageSelected(lang) },
                            label = { Text(lang.label) },
                        )
                    }
                }
            }
        }

        // Voice Engine
        item {
            SectionCard(title = "Voice Engine (STT & TTS)") {
                SwitchRow(
                    title = "Auto-Speak Responses",
                    subtitle = "Automatically read Gemini answers aloud",
                    checked = settings.autoSpeak,
                    onCheckedChange = { onToggleAutoSpeak() },
                )
                SwitchRow(
                    title = "Continuous Conversation",
                    subtitle = "Re-open microphone after Jarvis finishes speaking",
                    checked = settings.continuousMode,
                    onCheckedChange = { onToggleContinuous() },
                )

                if (voiceState.availableVoices.isNotEmpty()) {
                    val selectedLabel = voiceState.availableVoices
                        .firstOrNull { it.name == settings.selectedVoiceName }
                        ?.displayLabel ?: "System Default (Auto EN/HI)"
                    ExposedDropdownMenuBox(
                        expanded = voiceDropdownOpen,
                        onExpandedChange = { voiceDropdownOpen = !voiceDropdownOpen },
                    ) {
                        OutlinedTextField(
                            value = selectedLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("TTS Voice") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = voiceDropdownOpen) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = voiceDropdownOpen,
                            onDismissRequest = { voiceDropdownOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("System Default (Auto EN/HI)") },
                                onClick = {
                                    onVoiceSelected("")
                                    voiceDropdownOpen = false
                                },
                            )
                            voiceState.availableVoices.take(15).forEach { v ->
                                DropdownMenuItem(
                                    text = { Text(v.displayLabel) },
                                    onClick = {
                                        onVoiceSelected(v.name)
                                        voiceDropdownOpen = false
                                    },
                                )
                            }
                        }
                    }
                }

                Text(
                    "Speed: ${String.format(Locale.US, "%.2fx", settings.speechRate)}",
                    style = MaterialTheme.typography.labelMedium,
                )
                Slider(
                    value = settings.speechRate,
                    onValueChange = { onVoiceTuningChanged(it, settings.speechPitch, settings.speechVolume) },
                    valueRange = 0.6f..1.8f,
                )
                Text(
                    "Volume: ${(settings.speechVolume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                )
                Slider(
                    value = settings.speechVolume,
                    onValueChange = { onVoiceTuningChanged(settings.speechRate, settings.speechPitch, it) },
                    valueRange = 0.1f..1.0f,
                )
                OutlinedButton(
                    onClick = onTestVoice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_voice_button"),
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Test Assistant Voice")
                }
            }
        }

        // Optional Wake Word Service
        item {
            SectionCard(title = "Wake Word (“Hey Jarvis”)") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Foreground Listening Service", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(wakeWordStatus, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Switch(
                        checked = wakeWordRunning || settings.wakeWordEnabled,
                        onCheckedChange = onToggleWakeWord,
                        modifier = Modifier.testTag("wake_word_switch"),
                    )
                }
                Text(
                    "Note: Android restricts continuous background microphones and shows a persistent notification while active. Manual microphone activation always works as fallback.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Permissions & Telemetry Dashboard
        item {
            SectionCard(title = "Permissions & Device Telemetry") {
                PermissionRow(
                    icon = Icons.Rounded.Mic,
                    label = "Microphone (RECORD_AUDIO)",
                    granted = permissions.micGranted,
                    onAction = onRequestMicPermission,
                )
                if (permissions.requiresNotificationPermission) {
                    PermissionRow(
                        icon = Icons.Rounded.Notifications,
                        label = "Notifications (POST_NOTIFICATIONS)",
                        granted = permissions.notificationsGranted,
                        onAction = onRequestNotificationPermission,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    StatusPill(
                        text = if (voiceState.speechRecognizerAvailable) "STT READY" else "STT MISSING",
                        accent = if (voiceState.speechRecognizerAvailable) ext.verified else ext.warning,
                    )
                    StatusPill(
                        text = if (voiceState.isTtsReady) "TTS READY" else "TTS INIT",
                        accent = if (voiceState.isTtsReady) ext.verified else ext.warning,
                    )
                    StatusPill(text = "$installedAppCount APPS", accent = cs.primary)
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = ext.verified, modifier = Modifier.size(18.dp))
                    Text(
                        text = "${if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "N/A"}${if (telemetry.isCharging) " (Charging)" else ""} • ${telemetry.deviceModel}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Text("${telemetry.networkStatus} • ${telemetry.androidVersion}", style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onRefreshStatus, modifier = Modifier.weight(1f)) {
                        Text("Refresh Status")
                    }
                    OutlinedButton(onClick = { onOpenSettings("settings") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("OS Settings")
                    }
                }
            }
        }

        // Connected Services & Security Notice
        item {
            SectionCard(title = "Connected Services") {
                ServiceStatusRow("Google Gemini (Firebase AI Logic)", "CONNECTED", ext.verified)
                ServiceStatusRow("Live Web Search (DDG / Wikipedia)", "READY", ext.verified)
                ServiceStatusRow("Native App Launcher (<queries>)", "ACTIVE", ext.verified)
                ServiceStatusRow("Screenshot / Vision Analyzer (Photo Picker)", "USER-CONTROLLED", cs.primary)
                ServiceStatusRow("Accessibility / Screen Reader", "OPT-IN ONLY", ext.warning)
                ServiceStatusRow("Smart Home / IoT Webhooks", "NOT LINKED", cs.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onOpenSettings("accessibility") },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Accessibility")
                    }
                    OutlinedButton(
                        onClick = { onOpenSettings("battery") },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Battery")
                    }
                }
                Text(
                    "No arbitrary shell commands, no hidden recording, and no client-embedded API keys. Sensitive actions always require your explicit confirmation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
        border = BorderStroke(1.dp, ext.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.primary, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    granted: Boolean,
    onAction: () -> Unit,
) {
    val ext = LocalJarvisColors.current
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = if (granted) ext.verified else ext.warning, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
        if (granted) {
            StatusPill(text = "GRANTED", accent = ext.verified)
        } else {
            TextButton(onClick = onAction) {
                Text("Grant", color = cs.primary)
            }
        }
    }
}

@Composable
private fun ServiceStatusRow(name: String, badge: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(name, style = MaterialTheme.typography.bodySmall)
        }
        StatusPill(text = badge, accent = color)
    }
}
