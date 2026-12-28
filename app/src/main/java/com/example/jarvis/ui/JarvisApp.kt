package com.example.jarvis.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jarvis.data.AssistantLanguage
import com.example.jarvis.data.AssistantPhase
import com.example.jarvis.ui.components.SensitiveConfirmationDialog
import com.example.jarvis.ui.screens.AppsAndResearchScreen
import com.example.jarvis.ui.screens.CoreAssistantScreen
import com.example.jarvis.ui.screens.MemoryScreen
import com.example.jarvis.ui.screens.SystemSettingsScreen
import com.example.jarvis.ui.screens.TasksScreen
import com.example.jarvis.viewmodel.JarvisViewModel
import com.example.ui.theme.JarvisTheme

enum class JarvisTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CORE("Core", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_core"),
    TASKS("Tasks", Icons.Rounded.TaskAlt, Icons.Outlined.TaskAlt, "nav_tasks"),
    MEMORY("Memory", Icons.Rounded.Memory, Icons.Outlined.Memory, "nav_memory"),
    APPS("Apps", Icons.Rounded.Apps, Icons.Outlined.Apps, "nav_apps"),
    SYSTEM("System", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_system"),
}

@Composable
fun JarvisApp(
    wakeTriggered: Boolean = false,
    viewModel: JarvisViewModel = viewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val phase by viewModel.phase.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val aliases by viewModel.aliases.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val activePlan by viewModel.activePlan.collectAsStateWithLifecycle()
    val ambiguousPrompt by viewModel.ambiguousPrompt.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val researchState by viewModel.researchState.collectAsStateWithLifecycle()
    val wakeWordRunning by viewModel.wakeWordRunning.collectAsStateWithLifecycle()
    val wakeWordStatus by viewModel.wakeWordStatus.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(JarvisTab.CORE) }

    // Return to Core tab when back is pressed on secondary tabs
    BackHandler(enabled = currentTab != JarvisTab.CORE) {
        currentTab = JarvisTab.CORE
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshSystemStatus()
        if (granted) {
            viewModel.startVoiceInput()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshSystemStatus()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            currentTab = JarvisTab.CORE
            viewModel.analyzeSelectedImage(uri)
        }
    }

    LaunchedEffect(wakeTriggered) {
        if (wakeTriggered) {
            currentTab = JarvisTab.CORE
            if (permissions.micGranted) {
                viewModel.startVoiceInput()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val onMicToggle = {
        viewModel.refreshSystemStatus()
        when {
            voiceState.isListening -> viewModel.stopVoiceInput()
            phase == AssistantPhase.SPEAKING -> {
                viewModel.stopSpeaking()
                if (permissions.micGranted) viewModel.startVoiceInput()
            }
            !permissions.micGranted -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            else -> viewModel.startVoiceInput()
        }
    }

    JarvisTheme(darkTheme = settings.darkTheme) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 700.dp

                val tabContent: @Composable (Modifier) -> Unit = { contentModifier ->
                    when (currentTab) {
                        JarvisTab.CORE -> CoreAssistantScreen(
                            phase = phase,
                            settings = settings,
                            voiceState = voiceState,
                            messages = messages,
                            activePlan = activePlan,
                            ambiguousPrompt = ambiguousPrompt,
                            errorMessage = errorMessage,
                            statusBanner = statusBanner,
                            onMicToggle = onMicToggle,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onSendCommand = viewModel::submitCommand,
                            onPickImage = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onToggleTheme = viewModel::toggleTheme,
                            onToggleCodingMode = viewModel::toggleCodingMode,
                            onLanguageSelected = viewModel::setLanguage,
                            onCancelPlan = viewModel::cancelActiveTask,
                            onSelectAmbiguousApp = viewModel::launchSpecificApp,
                            onDismissAmbiguous = viewModel::dismissAmbiguousPrompt,
                            onDismissError = viewModel::dismissError,
                            onSpeakMessage = viewModel::speakText,
                            modifier = contentModifier,
                        )
                        JarvisTab.TASKS -> TasksScreen(
                            tasks = tasks,
                            onAddTask = viewModel::addTaskItem,
                            onToggleTask = viewModel::toggleTaskItem,
                            onDeleteTask = viewModel::deleteTaskItem,
                            onAskJarvis = { prompt ->
                                currentTab = JarvisTab.CORE
                                viewModel.submitCommand(prompt)
                            },
                            modifier = contentModifier,
                        )
                        JarvisTab.MEMORY -> MemoryScreen(
                            memoryEnabled = settings.memoryEnabled,
                            memories = memories,
                            logs = logs,
                            onToggleMemoryEnabled = viewModel::toggleMemoryEnabled,
                            onAddMemory = viewModel::addMemoryItem,
                            onUpdateMemory = viewModel::updateMemoryItem,
                            onDeleteMemory = viewModel::deleteMemoryItem,
                            onClearHistory = viewModel::clearAllHistory,
                            onClearLogs = viewModel::clearExecutionLogs,
                            modifier = contentModifier,
                        )
                        JarvisTab.APPS -> AppsAndResearchScreen(
                            installedApps = installedApps,
                            aliases = aliases,
                            researchState = researchState,
                            onRefreshApps = viewModel::refreshInstalledApps,
                            onLaunchApp = { app ->
                                viewModel.launchSpecificApp(app)
                                currentTab = JarvisTab.CORE
                            },
                            onOpenUrl = viewModel::openExternalUrl,
                            onAddAlias = viewModel::addAppAlias,
                            onDeleteAlias = viewModel::deleteAppAlias,
                            onRunSearch = viewModel::runWebResearch,
                            onSummarizeUrl = viewModel::summarizeUrlInResearch,
                            onOpenBrowserSearch = viewModel::openBrowserSearch,
                            modifier = contentModifier,
                        )
                        JarvisTab.SYSTEM -> SystemSettingsScreen(
                            settings = settings,
                            voiceState = voiceState,
                            permissions = permissions,
                            telemetry = telemetry,
                            wakeWordRunning = wakeWordRunning,
                            wakeWordStatus = wakeWordStatus,
                            installedAppCount = installedApps.size,
                            onToggleTheme = viewModel::toggleTheme,
                            onLanguageSelected = viewModel::setLanguage,
                            onToggleAutoSpeak = viewModel::toggleAutoSpeak,
                            onToggleContinuous = viewModel::toggleContinuousMode,
                            onVoiceTuningChanged = viewModel::setVoiceTuning,
                            onVoiceSelected = viewModel::setSelectedVoice,
                            onTestVoice = {
                                val sample = if (settings.language == AssistantLanguage.HINDI) {
                                    "नमस्ते, मैं जार्विस एक्स हूँ। मैं आपकी सहायता के लिए तैयार हूँ।"
                                } else {
                                    "Jarvis X systems online. Ready for your command."
                                }
                                viewModel.speakText(sample)
                            },
                            onToggleWakeWord = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.notificationsGranted) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                if (enabled && !permissions.micGranted) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.setWakeWordEnabled(enabled)
                                }
                            },
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onOpenSettings = viewModel::openSystemSettings,
                            onRefreshStatus = viewModel::refreshSystemStatus,
                            modifier = contentModifier,
                        )
                    }
                }

                if (useNavRail) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            JarvisTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            tabContent(Modifier.fillMaxSize())
                        }
                    }
                } else {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                JarvisTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                            )
                                        },
                                        label = { Text(tab.label, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        ),
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        tabContent(
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        )
                    }
                }
            }

            pendingConfirmation?.let { req ->
                SensitiveConfirmationDialog(
                    confirmation = req,
                    onConfirm = { viewModel.resolveConfirmation(true) },
                    onDeny = { viewModel.resolveConfirmation(false) },
                )
            }
        }
    }
}
