package com.example.jarvis.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarvis.actions.ActionResult
import com.example.jarvis.actions.AndroidActionEngine
import com.example.jarvis.actions.DeviceTelemetry
import com.example.jarvis.ai.JarvisAiEngine
import com.example.jarvis.ai.PlannedToolCall
import com.example.jarvis.automation.ActivePlanState
import com.example.jarvis.automation.ExecutionStepState
import com.example.jarvis.automation.StepRunStatus
import com.example.jarvis.data.AppAliasEntity
import com.example.jarvis.data.AssistantLanguage
import com.example.jarvis.data.AssistantPhase
import com.example.jarvis.data.ConversationMessageEntity
import com.example.jarvis.data.ExecutionLogEntity
import com.example.jarvis.data.ExecutionStatus
import com.example.jarvis.data.JarvisDatabase
import com.example.jarvis.data.JarvisPreferences
import com.example.jarvis.data.JarvisRepository
import com.example.jarvis.data.JarvisSettings
import com.example.jarvis.data.MemoryEntryEntity
import com.example.jarvis.data.TaskItemEntity
import com.example.jarvis.data.TaskType
import com.example.jarvis.launcher.AppLaunchResult
import com.example.jarvis.launcher.AppLauncher
import com.example.jarvis.launcher.InstalledAppInfo
import com.example.jarvis.security.PendingConfirmation
import com.example.jarvis.security.PermissionSnapshot
import com.example.jarvis.security.SecurityManager
import com.example.jarvis.voice.VoiceEngine
import com.example.jarvis.voice.VoiceUiState
import com.example.jarvis.voice.WakeWordService
import com.example.jarvis.web.WebResearchEngine
import com.example.jarvis.web.WebSearchHit
import com.example.jarvis.web.WebSearchOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

private const val TAG = "JarvisViewModel"

data class AmbiguousAppPrompt(
    val query: String,
    val candidates: List<InstalledAppInfo>,
)

data class ResearchUiState(
    val isLoading: Boolean = false,
    val query: String = "",
    val hits: List<WebSearchHit> = emptyList(),
    val summary: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx = application.applicationContext
    private val db = JarvisDatabase.getInstance(ctx)
    private val repository = JarvisRepository(db.jarvisDao())
    val preferences = JarvisPreferences(ctx)
    val voiceEngine = VoiceEngine(ctx)
    val appLauncher = AppLauncher(ctx)
    val actionEngine = AndroidActionEngine(ctx)
    private val aiEngine = JarvisAiEngine()
    private val webResearch = WebResearchEngine()

    val settings: StateFlow<JarvisSettings> = preferences.settings
    val voiceState: StateFlow<VoiceUiState> = voiceEngine.state
    val wakeWordRunning: StateFlow<Boolean> = WakeWordService.isRunning
    val wakeWordStatus: StateFlow<String> = WakeWordService.statusNote

    val messages: StateFlow<List<ConversationMessageEntity>> =
        repository.messages.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val memories: StateFlow<List<MemoryEntryEntity>> =
        repository.memories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tasks: StateFlow<List<TaskItemEntity>> =
        repository.tasks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val aliases: StateFlow<List<AppAliasEntity>> =
        repository.aliases.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val logs: StateFlow<List<ExecutionLogEntity>> =
        repository.logs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _phase = MutableStateFlow(AssistantPhase.STANDBY)
    val phase: StateFlow<AssistantPhase> = _phase.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _activePlan = MutableStateFlow<ActivePlanState?>(null)
    val activePlan: StateFlow<ActivePlanState?> = _activePlan.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _ambiguousPrompt = MutableStateFlow<AmbiguousAppPrompt?>(null)
    val ambiguousPrompt: StateFlow<AmbiguousAppPrompt?> = _ambiguousPrompt.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _permissions = MutableStateFlow(SecurityManager.getPermissionSnapshot(ctx))
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _telemetry = MutableStateFlow(actionEngine.getDeviceTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _researchState = MutableStateFlow(ResearchUiState())
    val researchState: StateFlow<ResearchUiState> = _researchState.asStateFlow()

    private var activeJob: Job? = null
    private var confirmationDeferred: CompletableDeferred<Boolean>? = null
    private var streamingMessageId: Long? = null

    init {
        voiceEngine.onFinalTranscript = { transcript ->
            submitCommand(transcript)
        }
        voiceEngine.onSpeechFinished = {
            if (_phase.value == AssistantPhase.SPEAKING) {
                _phase.value = AssistantPhase.STANDBY
            }
            if (settings.value.continuousMode && SecurityManager.getPermissionSnapshot(ctx).micGranted) {
                voiceEngine.startListening(settings.value.language)
                _phase.value = AssistantPhase.LISTENING
            }
        }
        refreshInstalledApps()
        refreshSystemStatus()
        observeVoicePhase()
    }

    private fun observeVoicePhase() {
        viewModelScope.launch {
            voiceEngine.state.collect { vs ->
                when {
                    vs.isListening -> _phase.value = AssistantPhase.LISTENING
                    vs.isSpeaking -> _phase.value = AssistantPhase.SPEAKING
                    _phase.value == AssistantPhase.LISTENING || _phase.value == AssistantPhase.SPEAKING -> {
                        if (activeJob?.isActive != true && _pendingConfirmation.value == null) {
                            _phase.value = AssistantPhase.STANDBY
                        }
                    }
                }
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = appLauncher.getInstalledApps()
            _installedApps.value = apps
        }
    }

    fun refreshSystemStatus() {
        _permissions.value = SecurityManager.getPermissionSnapshot(ctx)
        _telemetry.value = actionEngine.getDeviceTelemetry()
    }

    fun startVoiceInput() {
        refreshSystemStatus()
        if (!_permissions.value.micGranted) {
            _errorMessage.value = "Microphone permission is required for voice commands."
            _phase.value = AssistantPhase.ERROR
            return
        }
        _errorMessage.value = null
        voiceEngine.startListening(settings.value.language)
        _phase.value = AssistantPhase.LISTENING
    }

    fun stopVoiceInput() {
        voiceEngine.stopListening()
        if (_phase.value == AssistantPhase.LISTENING) {
            _phase.value = AssistantPhase.STANDBY
        }
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
        if (_phase.value == AssistantPhase.SPEAKING) {
            _phase.value = AssistantPhase.STANDBY
        }
    }

    fun cancelActiveTask() {
        confirmationDeferred?.complete(false)
        confirmationDeferred = null
        _pendingConfirmation.value = null
        activeJob?.cancel()
        activeJob = null
        _activePlan.value = _activePlan.value?.let { plan ->
            plan.copy(
                isFinished = true,
                steps = plan.steps.map { step ->
                    if (step.status == StepRunStatus.PENDING || step.status == StepRunStatus.RUNNING || step.status == StepRunStatus.AWAITING_CONFIRM) {
                        step.copy(status = StepRunStatus.CANCELLED, resultDetail = "Cancelled by user")
                    } else step
                },
            )
        }
        _phase.value = AssistantPhase.STANDBY
        _statusBanner.value = "Task cancelled."
    }

    fun resolveConfirmation(approved: Boolean) {
        _pendingConfirmation.value = null
        confirmationDeferred?.complete(approved)
        confirmationDeferred = null
    }

    fun dismissAmbiguousPrompt() {
        _ambiguousPrompt.value = null
    }

    fun dismissError() {
        _errorMessage.value = null
        voiceEngine.clearError()
        if (_phase.value == AssistantPhase.ERROR) {
            _phase.value = AssistantPhase.STANDBY
        }
    }

    fun launchSpecificApp(app: InstalledAppInfo) {
        _ambiguousPrompt.value = null
        val result = appLauncher.launchByPackage(app.packageName, app.label)
        viewModelScope.launch {
            val status = if (result is AppLaunchResult.Launched) ExecutionStatus.SUCCESS else ExecutionStatus.FAILED
            val msg = when (result) {
                is AppLaunchResult.Launched -> "Opened ${result.appName}."
                is AppLaunchResult.NotInstalled -> "${result.query} is not installed."
                is AppLaunchResult.Error -> result.message
                is AppLaunchResult.Ambiguous -> "Multiple matches found."
            }
            repository.addMessage(
                ConversationMessageEntity(
                    role = "assistant",
                    text = msg,
                    actionTag = "open_app",
                    statusBadge = status.label,
                )
            )
            repository.logExecution(
                command = "Open ${app.label}",
                intent = "open_app",
                toolName = "open_app",
                argumentsJson = JSONObject().put("package", app.packageName).toString(),
                status = status,
                detail = msg,
            )
            if (settings.value.autoSpeak) speakText(msg)
        }
    }

    fun submitCommand(rawText: String) {
        val command = rawText.trim()
        if (command.isBlank()) return
        stopSpeaking()
        _errorMessage.value = null
        _ambiguousPrompt.value = null
        _statusBanner.value = null

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                val currentSettings = settings.value
                _phase.value = AssistantPhase.THINKING
                repository.addMessage(
                    ConversationMessageEntity(
                        role = "user",
                        text = command,
                        language = currentSettings.language.name,
                    )
                )

                val recentHistory = repository.getRecentMessages(limit = 10)
                val enabledMemories = if (currentSettings.memoryEnabled) {
                    repository.getEnabledMemories()
                } else {
                    emptyList()
                }

                // Step 1-3: Plan intent & multi-step tools via Gemini structured JSON
                val plan = aiEngine.planCommand(
                    userCommand = command,
                    preferredLanguage = currentSettings.language,
                    recentHistory = recentHistory.dropLast(1),
                    memories = enabledMemories,
                    memoryEnabled = currentSettings.memoryEnabled,
                    codingMode = currentSettings.codingMode,
                )

                // Pure Q&A / coding / detailed explanation -> stream answer word-by-word!
                if (plan.steps.isEmpty()) {
                    val msgId = repository.addMessage(
                        ConversationMessageEntity(
                            role = "assistant",
                            text = "",
                            language = plan.detectedLanguage,
                            actionTag = if (currentSettings.codingMode) "coding" else plan.intent,
                            statusBadge = null,
                            isCodeHeavy = currentSettings.codingMode,
                        )
                    )
                    streamingMessageId = msgId
                    val fullAnswer = aiEngine.streamAnswer(
                        prompt = command,
                        recentHistory = recentHistory.dropLast(1),
                        memories = enabledMemories,
                        memoryEnabled = currentSettings.memoryEnabled,
                        codingMode = currentSettings.codingMode,
                        preferredLanguage = currentSettings.language,
                        onChunk = { partial ->
                            viewModelScope.launch {
                                repository.updateMessage(
                                    id = msgId,
                                    text = partial,
                                    actionTag = if (currentSettings.codingMode) "coding" else plan.intent,
                                    statusBadge = null,
                                    isCodeHeavy = partial.contains("```"),
                                )
                            }
                        },
                    )
                    val finalText = fullAnswer.ifBlank { plan.assistantReply }
                    repository.updateMessage(
                        id = msgId,
                        text = finalText,
                        actionTag = if (currentSettings.codingMode) "coding" else plan.intent,
                        statusBadge = "GEMINI",
                        isCodeHeavy = finalText.contains("```"),
                    )
                    repository.logExecution(
                        command = command,
                        intent = plan.intent,
                        toolName = "gemini_response",
                        argumentsJson = JSONObject().put("codingMode", currentSettings.codingMode).toString(),
                        status = ExecutionStatus.INFO,
                        detail = "Answered directly (${finalText.length} chars).",
                    )
                    streamingMessageId = null
                    _phase.value = AssistantPhase.STANDBY
                    if (currentSettings.autoSpeak) speakText(finalText.take(600))
                    return@launch
                }

                // Multi-step tool execution pipeline
                val initialSteps = plan.steps.mapIndexed { idx, tool ->
                    ExecutionStepState(index = idx, toolCall = tool)
                }
                _activePlan.value = ActivePlanState(command = command, intent = plan.intent, steps = initialSteps)
                _phase.value = AssistantPhase.EXECUTING

                val outcomesSummary = mutableListOf<String>()
                var worstBadge = ExecutionStatus.SUCCESS

                for (i in initialSteps.indices) {
                    val step = initialSteps[i].toolCall
                    updateStepState(i, StepRunStatus.RUNNING, "Executing…")

                    if (!SecurityManager.isToolAllowed(step.toolName)) {
                        val msg = "Blocked disallowed tool '${step.toolName}'."
                        updateStepState(i, StepRunStatus.UNSUPPORTED, msg)
                        repository.logExecution(command, plan.intent, step.toolName, "{}", ExecutionStatus.UNSUPPORTED, msg)
                        outcomesSummary.add(msg)
                        worstBadge = ExecutionStatus.UNSUPPORTED
                        continue
                    }

                    // Confirmation gate for sensitive actions
                    if (SecurityManager.requiresConfirmation(step.toolName, step.requiresConfirmation)) {
                        updateStepState(i, StepRunStatus.AWAITING_CONFIRM, "Waiting for approval…")
                        _phase.value = AssistantPhase.AWAITING_CONFIRM
                        val deferred = CompletableDeferred<Boolean>()
                        confirmationDeferred = deferred
                        _pendingConfirmation.value = PendingConfirmation(
                            id = UUID.randomUUID().toString(),
                            title = "Confirm Action: ${step.label}",
                            description = buildConfirmationDescription(step),
                            toolName = step.toolName,
                            isDestructive = step.toolName == "clear_history",
                        )
                        val approved = deferred.await()
                        _phase.value = AssistantPhase.EXECUTING
                        if (!approved) {
                            val cancelMsg = "Cancelled: ${step.label} (user declined confirmation)."
                            updateStepState(i, StepRunStatus.CANCELLED, cancelMsg)
                            repository.logExecution(
                                command,
                                plan.intent,
                                step.toolName,
                                toolArgsJson(step),
                                ExecutionStatus.CANCELLED,
                                cancelMsg,
                            )
                            outcomesSummary.add(cancelMsg)
                            worstBadge = ExecutionStatus.CANCELLED
                            continue
                        }
                    }

                    val (stepStatus, stepDetail) = executeToolStep(step, currentSettings.language)
                    updateStepState(i, stepStatus, stepDetail)
                    val logStatus = when (stepStatus) {
                        StepRunStatus.VERIFIED -> ExecutionStatus.SUCCESS
                        StepRunStatus.FAILED -> ExecutionStatus.FAILED
                        StepRunStatus.AMBIGUOUS -> ExecutionStatus.AMBIGUOUS
                        StepRunStatus.UNSUPPORTED -> ExecutionStatus.UNSUPPORTED
                        StepRunStatus.CANCELLED -> ExecutionStatus.CANCELLED
                        else -> ExecutionStatus.INFO
                    }
                    repository.logExecution(
                        command = command,
                        intent = plan.intent,
                        toolName = step.toolName,
                        argumentsJson = toolArgsJson(step),
                        status = logStatus,
                        detail = stepDetail,
                    )
                    outcomesSummary.add(stepDetail)
                    if (logStatus != ExecutionStatus.SUCCESS) {
                        worstBadge = logStatus
                    }
                }

                _activePlan.value = _activePlan.value?.copy(isFinished = true)

                val finalReply = outcomesSummary.joinToString("\n\n")
                repository.addMessage(
                    ConversationMessageEntity(
                        role = "assistant",
                        text = finalReply,
                        language = plan.detectedLanguage,
                        actionTag = plan.intent,
                        statusBadge = worstBadge.label,
                        isCodeHeavy = false,
                    )
                )
                _phase.value = AssistantPhase.STANDBY
                if (currentSettings.autoSpeak) {
                    speakText(finalReply)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Command timed out", e)
                val msg = "Request timed out. Check your internet connection and try again."
                handleError(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Command execution failed", e)
                val msg = e.localizedMessage ?: "Gemini request failed. Verify network and Firebase setup."
                handleError(msg)
            }
        }
    }

    private suspend fun executeToolStep(
        step: PlannedToolCall,
        language: AssistantLanguage,
    ): Pair<StepRunStatus, String> {
        return when (step.toolName) {
            "open_app" -> {
                val aliasesList = repository.getAllAliases()
                when (val res = appLauncher.launchNaturalQuery(step.target, aliasesList)) {
                    is AppLaunchResult.Launched -> StepRunStatus.VERIFIED to "Launched ${res.appName}."
                    is AppLaunchResult.Ambiguous -> {
                        _ambiguousPrompt.value = AmbiguousAppPrompt(res.query, res.candidates)
                        val names = res.candidates.joinToString(", ") { it.label }
                        StepRunStatus.AMBIGUOUS to "Multiple apps matched \"${res.query}\": $names. Please pick one below."
                    }
                    is AppLaunchResult.NotInstalled ->
                        StepRunStatus.FAILED to "\"${res.query}\" does not appear to be installed or visible on this device."
                    is AppLaunchResult.Error -> StepRunStatus.FAILED to res.message
                }
            }
            "open_settings" -> mapActionResult(actionEngine.openSettingsScreen(step.target))
            "set_alarm" -> mapActionResult(actionEngine.setAlarm(step.hour.coerceAtLeast(7), step.minute.coerceAtLeast(0), step.detail))
            "set_timer" -> mapActionResult(actionEngine.setTimer(step.seconds.coerceAtLeast(60), step.detail))
            "open_website" -> mapActionResult(actionEngine.openWebsite(step.target))
            "open_dialer" -> mapActionResult(actionEngine.openDialer(step.target))
            "compose_message" -> mapActionResult(actionEngine.composeMessage(step.target, step.detail))
            "device_status" -> {
                val t = actionEngine.getDeviceTelemetry()
                _telemetry.value = t
                val battery = if (t.batteryPercent >= 0) "${t.batteryPercent}%${if (t.isCharging) " (Charging)" else ""}" else "Unavailable"
                StepRunStatus.VERIFIED to "Device: ${t.deviceModel}\nOS: ${t.androidVersion}\nBattery: $battery\nNetwork: ${t.networkStatus}"
            }
            "create_note" -> {
                val title = step.target.ifBlank { step.detail.take(40).ifBlank { "Untitled Note" } }
                repository.addTask(title = title, details = step.detail, type = TaskType.NOTE)
                StepRunStatus.VERIFIED to "Saved note: \"$title\"."
            }
            "create_task" -> {
                val title = step.target.ifBlank { step.detail.take(40).ifBlank { "New Task" } }
                repository.addTask(title = title, details = step.detail, type = TaskType.TODO)
                StepRunStatus.VERIFIED to "Added to-do task: \"$title\"."
            }
            "create_reminder" -> {
                val title = step.target.ifBlank { step.detail.take(40).ifBlank { "New Reminder" } }
                val note = buildString {
                    if (step.detail.isNotBlank()) append(step.detail)
                    if (step.hour in 0..23) {
                        if (isNotEmpty()) append(" • ")
                        append(String.format("%02d:%02d", step.hour, step.minute.coerceAtLeast(0)))
                    }
                }
                repository.addTask(title = title, details = note, type = TaskType.REMINDER)
                StepRunStatus.VERIFIED to "Saved reminder: \"$title\"${if (note.isNotBlank()) " ($note)" else ""}."
            }
            "save_memory" -> {
                if (!settings.value.memoryEnabled) {
                    StepRunStatus.UNSUPPORTED to "Memory is currently disabled. Enable it in the Memory tab first."
                } else {
                    val key = step.target.ifBlank { "Preference" }
                    val value = step.detail.ifBlank { step.target }
                    repository.addMemory(step.category.ifBlank { "Preference" }, key, value)
                    StepRunStatus.VERIFIED to "Saved to memory: $key → $value"
                }
            }
            "clear_history" -> {
                repository.clearConversationHistory()
                StepRunStatus.VERIFIED to "Conversation history cleared."
            }
            "web_search" -> {
                when (val outcome = webResearch.search(step.target)) {
                    is WebSearchOutcome.Results -> {
                        val top = outcome.hits.take(3).joinToString("\n• ", prefix = "• ") { "${it.title}: ${it.snippet.take(180)} (${it.source})" }
                        _researchState.value = ResearchUiState(
                            query = outcome.query,
                            hits = outcome.hits,
                            statusMessage = "Found ${outcome.hits.size} live results.",
                        )
                        StepRunStatus.VERIFIED to "Live search results for \"${outcome.query}\":\n$top"
                    }
                    is WebSearchOutcome.Empty -> {
                        actionEngine.openBrowserSearch(outcome.query)
                        StepRunStatus.VERIFIED to "${outcome.message} Opened browser search."
                    }
                    is WebSearchOutcome.Error -> StepRunStatus.FAILED to outcome.message
                }
            }
            "summarize_url" -> {
                val url = step.target.trim()
                if (!SecurityManager.isSafeWebUrl(url)) {
                    StepRunStatus.UNSUPPORTED to "Unsupported URL: $url"
                } else {
                    val fetched = webResearch.fetchPageText(url)
                    fetched.fold(
                        onSuccess = { text ->
                            val summary = aiEngine.summarizeContent(url, text, language) {}
                            StepRunStatus.VERIFIED to "Summary of $url:\n$summary"
                        },
                        onFailure = { err ->
                            StepRunStatus.FAILED to "Could not read $url: ${err.localizedMessage}"
                        },
                    )
                }
            }
            else -> StepRunStatus.UNSUPPORTED to "Action '${step.toolName}' is not implemented."
        }
    }

    fun analyzeSelectedImage(uri: Uri, userPrompt: String = "") {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                _phase.value = AssistantPhase.THINKING
                _errorMessage.value = null
                val bitmap = loadScaledBitmap(uri)
                    ?: throw IllegalStateException("Could not decode the selected image.")
                repository.addMessage(
                    ConversationMessageEntity(
                        role = "user",
                        text = userPrompt.ifBlank { "[Analyze selected screenshot/image]" },
                    )
                )
                val msgId = repository.addMessage(
                    ConversationMessageEntity(
                        role = "assistant",
                        text = "",
                        actionTag = "screen_vision",
                        statusBadge = "ANALYZING",
                    )
                )
                val result = aiEngine.analyzeImage(
                    bitmap = bitmap,
                    userPrompt = userPrompt,
                    preferredLanguage = settings.value.language,
                    onChunk = { partial ->
                        viewModelScope.launch {
                            repository.updateMessage(msgId, partial, "screen_vision", "ANALYZING", false)
                        }
                    },
                )
                repository.updateMessage(msgId, result, "screen_vision", "VERIFIED", result.contains("```"))
                repository.logExecution(
                    command = "Analyze screenshot/image",
                    intent = "screen_understanding",
                    toolName = "gemini_vision",
                    argumentsJson = "{}",
                    status = ExecutionStatus.SUCCESS,
                    detail = "Analyzed image (${bitmap.width}x${bitmap.height}).",
                )
                _phase.value = AssistantPhase.STANDBY
                if (settings.value.autoSpeak) speakText(result.take(500))
            } catch (e: TimeoutCancellationException) {
                handleError("Image analysis timed out. Please try a smaller image.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                handleError("Could not analyze image: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    private suspend fun loadScaledBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        ctx.contentResolver.openInputStream(uri)?.use { stream ->
            val original = BitmapFactory.decodeStream(stream) ?: return@withContext null
            val maxDim = 1280
            val scale = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
            if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else original
        }
    }

    // Live Web Research UI actions
    fun runWebResearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _researchState.value = ResearchUiState(isLoading = true, query = trimmed)
            when (val outcome = webResearch.search(trimmed)) {
                is WebSearchOutcome.Results -> {
                    _researchState.value = ResearchUiState(
                        isLoading = false,
                        query = outcome.query,
                        hits = outcome.hits,
                        statusMessage = "${outcome.hits.size} live results from DuckDuckGo / Wikipedia",
                    )
                }
                is WebSearchOutcome.Empty -> {
                    _researchState.value = ResearchUiState(
                        isLoading = false,
                        query = outcome.query,
                        statusMessage = outcome.message,
                    )
                }
                is WebSearchOutcome.Error -> {
                    _researchState.value = ResearchUiState(
                        isLoading = false,
                        query = trimmed,
                        errorMessage = outcome.message,
                    )
                }
            }
        }
    }

    fun summarizeUrlInResearch(url: String) {
        val trimmed = url.trim()
        if (!SecurityManager.isSafeWebUrl(trimmed)) {
            _researchState.value = _researchState.value.copy(errorMessage = "Please enter a valid http/https URL.")
            return
        }
        viewModelScope.launch {
            _researchState.value = _researchState.value.copy(isLoading = true, errorMessage = null, summary = "")
            val fetched = webResearch.fetchPageText(trimmed)
            fetched.fold(
                onSuccess = { text ->
                    try {
                        val summary = aiEngine.summarizeContent(trimmed, text, settings.value.language) { partial ->
                            _researchState.value = _researchState.value.copy(summary = partial)
                        }
                        _researchState.value = _researchState.value.copy(
                            isLoading = false,
                            summary = summary,
                            statusMessage = "Summarized live page content.",
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _researchState.value = _researchState.value.copy(
                            isLoading = false,
                            errorMessage = "Gemini summarization failed: ${e.localizedMessage}",
                        )
                    }
                },
                onFailure = { err ->
                    _researchState.value = _researchState.value.copy(
                        isLoading = false,
                        errorMessage = "Failed to fetch URL: ${err.localizedMessage}",
                    )
                },
            )
        }
    }

    fun openExternalUrl(url: String) {
        val res = actionEngine.openWebsite(url)
        if (res is ActionResult.Failed) _errorMessage.value = res.reason
        if (res is ActionResult.Unsupported) _errorMessage.value = res.reason
    }

    fun openBrowserSearch(query: String) {
        actionEngine.openBrowserSearch(query)
    }

    // Productivity CRUD
    fun addTaskItem(title: String, details: String, type: TaskType) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addTask(title.trim(), details.trim(), type)
        }
    }

    fun toggleTaskItem(item: TaskItemEntity) {
        viewModelScope.launch { repository.toggleTask(item) }
    }

    fun deleteTaskItem(id: Long) {
        viewModelScope.launch { repository.deleteTask(id) }
    }

    // Memory CRUD
    fun addMemoryItem(category: String, key: String, value: String) {
        if (key.isBlank() || value.isBlank()) return
        viewModelScope.launch { repository.addMemory(category.ifBlank { "Preference" }, key.trim(), value.trim()) }
    }

    fun updateMemoryItem(entry: MemoryEntryEntity) {
        viewModelScope.launch { repository.updateMemory(entry) }
    }

    fun deleteMemoryItem(id: Long) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearConversationHistory()
            _statusBanner.value = "Conversation history cleared."
        }
    }

    fun clearExecutionLogs() {
        viewModelScope.launch { repository.clearLogs() }
    }

    // Custom App Aliases CRUD
    fun addAppAlias(alias: String, packageName: String, urlOrUri: String) {
        if (alias.isBlank() || (packageName.isBlank() && urlOrUri.isBlank())) return
        viewModelScope.launch { repository.addAlias(alias, packageName, urlOrUri) }
    }

    fun deleteAppAlias(id: Long) {
        viewModelScope.launch { repository.deleteAlias(id) }
    }

    // Voice & Settings controls
    fun speakText(text: String) {
        val s = settings.value
        voiceEngine.speak(text, s.language, s.speechRate, s.speechPitch, s.speechVolume, s.selectedVoiceName)
    }

    fun toggleTheme() {
        preferences.update { it.copy(darkTheme = !it.darkTheme) }
    }

    fun toggleCodingMode() {
        preferences.update { it.copy(codingMode = !it.codingMode) }
    }

    fun setLanguage(language: AssistantLanguage) {
        preferences.update { it.copy(language = language) }
    }

    fun toggleAutoSpeak() {
        preferences.update { it.copy(autoSpeak = !it.autoSpeak) }
    }

    fun toggleContinuousMode() {
        preferences.update { it.copy(continuousMode = !it.continuousMode) }
    }

    fun toggleMemoryEnabled() {
        preferences.update { it.copy(memoryEnabled = !it.memoryEnabled) }
    }

    fun setVoiceTuning(rate: Float, pitch: Float, volume: Float) {
        preferences.update { it.copy(speechRate = rate, speechPitch = pitch, speechVolume = volume) }
    }

    fun setSelectedVoice(voiceName: String) {
        preferences.update { it.copy(selectedVoiceName = voiceName) }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        refreshSystemStatus()
        if (enabled && !_permissions.value.micGranted) {
            _errorMessage.value = "Grant Microphone permission before enabling Hey Jarvis wake word."
            return
        }
        preferences.update { it.copy(wakeWordEnabled = enabled) }
        if (enabled) {
            WakeWordService.start(ctx)
        } else {
            WakeWordService.stop(ctx)
        }
    }

    fun openSystemSettings(type: String) {
        actionEngine.openSettingsScreen(type)
    }

    private fun mapActionResult(result: ActionResult): Pair<StepRunStatus, String> = when (result) {
        is ActionResult.Verified -> StepRunStatus.VERIFIED to result.summary
        is ActionResult.Unsupported -> StepRunStatus.UNSUPPORTED to result.reason
        is ActionResult.Failed -> StepRunStatus.FAILED to result.reason
    }

    private fun updateStepState(index: Int, status: StepRunStatus, detail: String) {
        val current = _activePlan.value ?: return
        val updated = current.steps.map { step ->
            if (step.index == index) step.copy(status = status, resultDetail = detail) else step
        }
        _activePlan.value = current.copy(steps = updated)
    }

    private fun buildConfirmationDescription(step: PlannedToolCall): String = when (step.toolName) {
        "open_dialer" -> "Open the Android phone dialer with number \"${step.target}\". No call will be placed automatically."
        "compose_message" -> "Open your messaging app pre-filled for \"${step.target}\" with text: \"${step.detail}\". You must tap Send yourself."
        "clear_history" -> "Permanently delete all saved Jarvis X conversation messages from this device."
        else -> "Execute \"${step.label}\" targeting \"${step.target}\"."
    }

    private fun toolArgsJson(step: PlannedToolCall): String =
        JSONObject()
            .put("target", step.target)
            .put("detail", step.detail.take(120))
            .put("hour", step.hour)
            .put("minute", step.minute)
            .put("seconds", step.seconds)
            .toString()

    private suspend fun handleError(message: String) {
        _errorMessage.value = message
        _phase.value = AssistantPhase.ERROR
        repository.addMessage(
            ConversationMessageEntity(
                role = "assistant",
                text = "Alert: $message",
                actionTag = "error",
                statusBadge = "ERROR",
            )
        )
    }

    override fun onCleared() {
        voiceEngine.release()
        super.onCleared()
    }
}
