package com.example.jarvis.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.jarvis.automation.ActivePlanState
import com.example.jarvis.data.AssistantLanguage
import com.example.jarvis.data.AssistantPhase
import com.example.jarvis.data.ConversationMessageEntity
import com.example.jarvis.data.JarvisSettings
import com.example.jarvis.launcher.InstalledAppInfo
import com.example.jarvis.ui.components.ActivePlanCard
import com.example.jarvis.ui.components.AmbiguousAppPickerCard
import com.example.jarvis.ui.components.ArcReactorOrb
import com.example.jarvis.ui.components.ConversationBubble
import com.example.jarvis.ui.components.LiveWaveformBars
import com.example.jarvis.ui.components.StatusPill
import com.example.jarvis.viewmodel.AmbiguousAppPrompt
import com.example.jarvis.voice.VoiceUiState
import com.example.ui.theme.LocalJarvisColors

private val STARTER_COMMANDS = listOf(
    "Open YouTube",
    "Wi-Fi settings kholo",
    "Set alarm 7 AM",
    "Check battery status",
    "Search latest AI news",
    "Kotlin Flow समझाओ",
)

@Composable
fun CoreAssistantScreen(
    phase: AssistantPhase,
    settings: JarvisSettings,
    voiceState: VoiceUiState,
    messages: List<ConversationMessageEntity>,
    activePlan: ActivePlanState?,
    ambiguousPrompt: AmbiguousAppPrompt?,
    errorMessage: String?,
    statusBanner: String?,
    onMicToggle: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSendCommand: (String) -> Unit,
    onPickImage: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleCodingMode: () -> Unit,
    onLanguageSelected: (AssistantLanguage) -> Unit,
    onCancelPlan: () -> Unit,
    onSelectAmbiguousApp: (InstalledAppInfo) -> Unit,
    onDismissAmbiguous: () -> Unit,
    onDismissError: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current
    var commandText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle ambient radar background in dark theme
        if (ext.isDark) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_jarvis_backdrop_1798428058655)
            } else null
            AsyncImage(
                model = R.drawable.img_jarvis_backdrop_1798428058655,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.45f),
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            CoreHeaderBar(
                phase = phase,
                settings = settings,
                onToggleTheme = onToggleTheme,
                onToggleCodingMode = onToggleCodingMode,
                onLanguageSelected = onLanguageSelected,
                onStopSpeaking = onStopSpeaking,
            )

            // Error or status alert strip
            AnimatedVisibility(visible = !errorMessage.isNullOrBlank() || !voiceState.lastError.isNullOrBlank()) {
                val msg = errorMessage ?: voiceState.lastError.orEmpty()
                Surface(
                    color = cs.errorContainer,
                    border = BorderStroke(1.dp, cs.error.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = "Alert",
                            tint = cs.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onDismissError) {
                            Text("OK", color = cs.error)
                        }
                    }
                }
            }

            if (!statusBanner.isNullOrBlank()) {
                Text(
                    text = statusBanner,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val isWide = maxWidth >= 720.dp

                if (isWide) {
                    // Tablet / Foldable Split Command Deck
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .padding(bottom = 12.dp),
                        ) {
                            OrbHudPanel(
                                phase = phase,
                                voiceState = voiceState,
                                onMicToggle = onMicToggle,
                                orbSize = 210.dp,
                            )
                            Spacer(Modifier.height(16.dp))
                            StarterChipsRow(onSendCommand = onSendCommand)
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight(),
                        ) {
                            if (activePlan != null) {
                                ActivePlanCard(
                                    plan = activePlan,
                                    onCancel = onCancelPlan,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                            if (ambiguousPrompt != null) {
                                AmbiguousAppPickerCard(
                                    prompt = ambiguousPrompt,
                                    onSelect = onSelectAmbiguousApp,
                                    onDismiss = onDismissAmbiguous,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                            ConversationStream(
                                messages = messages,
                                listState = listState,
                                onSpeakMessage = onSpeakMessage,
                                onSendCommand = onSendCommand,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    // Phone Layout
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            OrbHudPanel(
                                phase = phase,
                                voiceState = voiceState,
                                onMicToggle = onMicToggle,
                                orbSize = if (messages.isEmpty()) 184.dp else 132.dp,
                            )
                        }

                        if (activePlan != null && !activePlan.isFinished) {
                            ActivePlanCard(
                                plan = activePlan,
                                onCancel = onCancelPlan,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }

                        if (ambiguousPrompt != null) {
                            AmbiguousAppPickerCard(
                                prompt = ambiguousPrompt,
                                onSelect = onSelectAmbiguousApp,
                                onDismiss = onDismissAmbiguous,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }

                        ConversationStream(
                            messages = messages,
                            listState = listState,
                            onSpeakMessage = onSpeakMessage,
                            onSendCommand = onSendCommand,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 16.dp),
                        )

                        StarterChipsRow(
                            onSendCommand = onSendCommand,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            CommandInputDock(
                text = commandText,
                onTextChange = { commandText = it },
                isListening = voiceState.isListening,
                isSpeaking = voiceState.isSpeaking,
                onSend = {
                    val toSend = commandText
                    commandText = ""
                    onSendCommand(toSend)
                },
                onMicToggle = onMicToggle,
                onStopSpeaking = onStopSpeaking,
                onPickImage = onPickImage,
            )
        }
    }
}

@Composable
private fun CoreHeaderBar(
    phase: AssistantPhase,
    settings: JarvisSettings,
    onToggleTheme: () -> Unit,
    onToggleCodingMode: () -> Unit,
    onLanguageSelected: (AssistantLanguage) -> Unit,
    onStopSpeaking: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current
    var langMenuOpen by remember { mutableStateOf(false) }

    val phaseColor = when (phase) {
        AssistantPhase.STANDBY -> cs.primary
        AssistantPhase.LISTENING -> ext.reactorGlow
        AssistantPhase.THINKING -> cs.tertiary
        AssistantPhase.EXECUTING -> ext.verified
        AssistantPhase.SPEAKING -> cs.primary
        AssistantPhase.AWAITING_CONFIRM -> ext.warning
        AssistantPhase.ERROR -> cs.error
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "JARVIS X",
                    style = MaterialTheme.typography.headlineSmall,
                    color = cs.onBackground,
                    maxLines = 1,
                )
                StatusPill(text = phase.badge, accent = phaseColor)
            }
            if (settings.codingMode) {
                Text(
                    text = "DEV & CODING MODE ACTIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.tertiary,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (phase == AssistantPhase.SPEAKING) {
                IconButton(
                    onClick = onStopSpeaking,
                    modifier = Modifier.testTag("header_stop_speaking"),
                ) {
                    Icon(
                        Icons.Rounded.StopCircle,
                        contentDescription = stringResource(R.string.cd_stop_speaking),
                        tint = cs.error,
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { langMenuOpen = true },
                    modifier = Modifier.testTag("language_picker_button"),
                ) {
                    Icon(
                        Icons.Rounded.Translate,
                        contentDescription = "Select language",
                        tint = cs.primary,
                    )
                }
                DropdownMenu(
                    expanded = langMenuOpen,
                    onDismissRequest = { langMenuOpen = false },
                ) {
                    AssistantLanguage.entries.forEach { lang ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = lang.label,
                                    fontWeight = if (settings.language == lang) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                langMenuOpen = false
                                onLanguageSelected(lang)
                            },
                        )
                    }
                }
            }
            FilterChip(
                selected = settings.codingMode,
                onClick = onToggleCodingMode,
                label = {
                    Icon(
                        Icons.Rounded.Code,
                        contentDescription = stringResource(R.string.cd_toggle_coding),
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier.testTag("coding_mode_chip"),
            )
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("theme_toggle_button"),
            ) {
                Icon(
                    imageVector = if (settings.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = stringResource(R.string.cd_toggle_theme),
                    tint = cs.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun OrbHudPanel(
    phase: AssistantPhase,
    voiceState: VoiceUiState,
    onMicToggle: () -> Unit,
    orbSize: androidx.compose.ui.unit.Dp,
) {
    val cs = MaterialTheme.colorScheme
    ArcReactorOrb(
        phase = phase,
        rmsLevel = voiceState.rmsLevel,
        onClick = onMicToggle,
        orbSize = orbSize,
    )
    Spacer(Modifier.height(6.dp))
    LiveWaveformBars(
        active = voiceState.isListening || voiceState.isSpeaking,
        level = if (voiceState.isListening) voiceState.rmsLevel else 0.55f,
    )
    val hint = when {
        voiceState.isListening && voiceState.partialTranscript.isNotBlank() ->
            "“${voiceState.partialTranscript}”"
        voiceState.isListening -> "Listening… Speak in English, Hindi, or Hinglish"
        phase == AssistantPhase.THINKING -> "Analyzing intent & planning steps…"
        phase == AssistantPhase.EXECUTING -> "Executing verified Android action…"
        phase == AssistantPhase.SPEAKING -> "Speaking response… Tap orb to interrupt"
        phase == AssistantPhase.AWAITING_CONFIRM -> "Awaiting your confirmation"
        else -> "Tap the core orb or type a command"
    }
    Text(
        text = hint,
        style = MaterialTheme.typography.bodySmall,
        color = if (voiceState.isListening) cs.primary else cs.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun ConversationStream(
    messages: List<ConversationMessageEntity>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onSpeakMessage: (String) -> Unit,
    onSendCommand: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    if (messages.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.fillMaxWidth(),
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer.copy(alpha = 0.85f)),
                border = BorderStroke(1.dp, cs.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp),
                ) {
                    Text(
                        text = "At your service.",
                        style = MaterialTheme.typography.titleLarge,
                        color = cs.primary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Speak or type to launch apps, set alarms, open system settings, search the live web, manage notes & reminders, analyze screenshots, or debug code in Hindi, English & Hinglish.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = modifier.fillMaxWidth(),
        ) {
            items(messages, key = { it.id }) { msg ->
                ConversationBubble(
                    message = msg,
                    onSpeak = onSpeakMessage,
                )
            }
        }
    }
}

@Composable
private fun StarterChipsRow(
    onSendCommand: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        STARTER_COMMANDS.forEach { sample ->
            AssistChip(
                onClick = { onSendCommand(sample) },
                label = { Text(sample, maxLines = 1) },
                modifier = Modifier.testTag("starter_chip_${sample.take(10).lowercase().replace(" ", "_")}"),
            )
        }
    }
}

@Composable
private fun CommandInputDock(
    text: String,
    onTextChange: (String) -> Unit,
    isListening: Boolean,
    isSpeaking: Boolean,
    onSend: () -> Unit,
    onMicToggle: () -> Unit,
    onStopSpeaking: () -> Unit,
    onPickImage: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surface,
        tonalElevation = 3.dp,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            IconButton(
                onClick = onPickImage,
                modifier = Modifier.testTag("analyze_screen_button"),
            ) {
                Icon(
                    Icons.Rounded.ImageSearch,
                    contentDescription = stringResource(R.string.cd_analyze_screen),
                    tint = cs.primary,
                )
            }
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = {
                    Text(
                        stringResource(R.string.hint_command_input),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = cs.primary,
                    unfocusedBorderColor = cs.outline,
                    focusedContainerColor = cs.surfaceContainer,
                    unfocusedContainerColor = cs.surfaceContainer,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (text.isNotBlank()) onSend() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("command_input_field"),
            )
            if (text.isNotBlank()) {
                FilledIconButton(
                    onClick = onSend,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_command_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_send_command),
                    )
                }
            } else if (isSpeaking) {
                FilledIconButton(
                    onClick = onStopSpeaking,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = cs.error,
                        contentColor = cs.onError,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("interrupt_speech_button"),
                ) {
                    Icon(
                        Icons.Rounded.StopCircle,
                        contentDescription = stringResource(R.string.cd_stop_speaking),
                    )
                }
            } else {
                FilledIconButton(
                    onClick = onMicToggle,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListening) cs.error else cs.primary,
                        contentColor = if (isListening) cs.onError else cs.onPrimary,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mic_command_button"),
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.cd_mic_button),
                    )
                }
            }
        }
    }
}
