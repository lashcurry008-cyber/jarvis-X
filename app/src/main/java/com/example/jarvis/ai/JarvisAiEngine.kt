package com.example.jarvis.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.jarvis.data.AssistantLanguage
import com.example.jarvis.data.ConversationMessageEntity
import com.example.jarvis.data.MemoryEntryEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "JarvisAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class PlannedToolCall(
    val toolName: String,
    val label: String,
    val target: String = "",
    val detail: String = "",
    val hour: Int = -1,
    val minute: Int = -1,
    val seconds: Int = 0,
    val category: String = "",
    val requiresConfirmation: Boolean = false,
)

data class JarvisCommandPlan(
    val intent: String,
    val detectedLanguage: String,
    val assistantReply: String,
    val spokenReply: String,
    val useDeepStreamingAnswer: Boolean,
    val steps: List<PlannedToolCall>,
)

/**
 * Google Gemini AI brain via Firebase AI Logic (no embedded API keys).
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic transient failover to
 * gemini-3.5-flash-lite (ThinkingLevel.MINIMAL).
 */
class JarvisAiEngine {

    private val planSchema = Schema.obj(
        properties = mapOf(
            "intent" to Schema.string(description = "Short intent label like open_app, web_search, set_alarm, coding_help, qna, multi_step, productivity, memory, settings, device_status"),
            "detectedLanguage" to Schema.enumeration(
                values = listOf("EN", "HI", "HINGLISH"),
                description = "Language detected from user message",
            ),
            "assistantReply" to Schema.string(description = "Clear, concise, truthful response to display. Never claim an Android action already succeeded before it runs; say you are attempting it."),
            "spokenReply" to Schema.string(description = "Short natural spoken reply matching the user's language (English, Hindi Devanagari, or Hinglish)."),
            "useDeepStreamingAnswer" to Schema.boolean(description = "True when user wants a detailed explanation, study guide, code solution, debugging, or long-form answer with no device action."),
            "steps" to Schema.array(
                description = "Ordered list of controlled Android tool calls. Empty list for pure Q&A.",
                items = Schema.obj(
                    properties = mapOf(
                        "toolName" to Schema.enumeration(
                            values = listOf(
                                "none",
                                "open_app",
                                "open_settings",
                                "set_alarm",
                                "set_timer",
                                "open_website",
                                "web_search",
                                "summarize_url",
                                "create_note",
                                "create_task",
                                "create_reminder",
                                "save_memory",
                                "open_dialer",
                                "compose_message",
                                "device_status",
                                "clear_history",
                            ),
                            description = "Exact allowed tool name",
                        ),
                        "label" to Schema.string(description = "Human-readable step title (3-6 words)"),
                        "target" to Schema.string(description = "App name, settings type (wifi/bluetooth/battery/notifications/accessibility/sound/display/settings), URL, phone number, search query, memory key, or task title"),
                        "detail" to Schema.string(description = "Note body, reminder details, alarm label, SMS body, or memory value"),
                        "hour" to Schema.integer(description = "Hour 0-23 for set_alarm, else -1"),
                        "minute" to Schema.integer(description = "Minute 0-59 for set_alarm, else -1"),
                        "seconds" to Schema.integer(description = "Duration in seconds for set_timer, else 0"),
                        "category" to Schema.string(description = "Memory category (Preference, Project, Routine, App, Language) when toolName is save_memory"),
                        "requiresConfirmation" to Schema.boolean(description = "True for sensitive actions (calls, messages, clearing data, deleting)"),
                    ),
                ),
            ),
        ),
    )

    private val plannerInstruction = content("system") {
        text(
            """
            You are JARVIS X, an advanced, trustworthy, calm, futuristic personal AI assistant on Android.
            You understand English, Hindi (Devanagari), and Hinglish naturally.
            Respond in the same language the user used unless they specify a preferred language.
            
            STRICT TRUTHFULNESS RULES:
            - You do NOT execute Android actions yourself; you return a structured plan using ONLY the allowed toolName enum values.
            - NEVER falsely claim an app was opened, alarm was set, message was sent, or live search completed. Phrase replies as "Checking...", "Opening...", or "Let me run that...".
            - NEVER suggest shell commands, root access, or bypassing Android security.
            - For sensitive actions (open_dialer with a number, compose_message, clear_history), set requiresConfirmation=true.
            - If user asks multiple things in one sentence (e.g., "Open YouTube and remind me to study at 8 PM"), return multiple ordered steps.
            - If user asks for current/live facts, news, weather, prices, or web lookup, include a web_search step with a clean query.
            - If user shares a URL and asks to summarize it, use summarize_url.
            - If user asks coding, debugging, Python/Kotlin/JS/HTML/CSS, study help, or general knowledge with no device action, set steps=[] and useDeepStreamingAnswer=true.
            - If user says "remember that..." / "yaad rakhna...", use save_memory.
            """.trimIndent()
        )
    }

    private fun buildPlannerModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = plannerInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = planSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
        )

    private fun buildChatModel(modelName: String, level: ThinkingLevel, codingMode: Boolean): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content("system") {
                text(
                    buildString {
                        append("You are JARVIS X, a sharp, reliable, polite personal AI assistant for Android phones and tablets. ")
                        append("Support English, Hindi (Devanagari), and Hinglish fluently, matching the user's language. ")
                        append("Never pretend to have executed device actions or invented live web data. ")
                        if (codingMode) {
                            append("CODING & ENGINEERING MODE IS ACTIVE: Provide clean, production-grade code in Kotlin, Python, JavaScript, HTML/CSS, architecture guidance, debugging steps, and concise explanations with fenced code blocks.")
                        } else {
                            append("Be crisp, structured, helpful, and voice-friendly.")
                        }
                    }
                )
            },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
        )

    private val primaryPlanner by lazy { buildPlannerModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackPlanner by lazy { buildPlannerModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val primaryChat by lazy { buildChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, codingMode = false) }
    private val fallbackChat by lazy { buildChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, codingMode = false) }

    private val primaryCoder by lazy { buildChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, codingMode = true) }
    private val fallbackCoder by lazy { buildChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, codingMode = true) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun planCommand(
        userCommand: String,
        preferredLanguage: AssistantLanguage,
        recentHistory: List<ConversationMessageEntity>,
        memories: List<MemoryEntryEntity>,
        memoryEnabled: Boolean,
        codingMode: Boolean,
    ): JarvisCommandPlan {
        val contextBlock = buildString {
            appendLine("Preferred language setting: ${preferredLanguage.label}")
            appendLine("Coding mode: $codingMode")
            if (memoryEnabled && memories.isNotEmpty()) {
                appendLine("User-approved memory:")
                memories.take(12).forEach { m ->
                    appendLine("- [${m.category}] ${m.key}: ${m.value}")
                }
            }
            if (recentHistory.isNotEmpty()) {
                appendLine("Recent conversation context:")
                recentHistory.takeLast(8).forEach { msg ->
                    appendLine("${msg.role.uppercase()}: ${msg.text.take(280)}")
                }
            }
            appendLine("Current user request: $userCommand")
        }

        val jsonText = runWithFallback(primaryPlanner, fallbackPlanner) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(contextBlock).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty command plan.")
        }

        val obj = JSONObject(jsonText)
        val stepsArray = obj.optJSONArray("steps")
        val steps = buildList {
            if (stepsArray != null) {
                for (i in 0 until stepsArray.length()) {
                    val s = stepsArray.optJSONObject(i) ?: continue
                    val name = s.optString("toolName", "none")
                    if (name == "none" || name.isBlank()) continue
                    add(
                        PlannedToolCall(
                            toolName = name,
                            label = s.optString("label", name),
                            target = s.optString("target", ""),
                            detail = s.optString("detail", ""),
                            hour = s.optInt("hour", -1),
                            minute = s.optInt("minute", -1),
                            seconds = s.optInt("seconds", 0),
                            category = s.optString("category", "Preference"),
                            requiresConfirmation = s.optBoolean("requiresConfirmation", false),
                        )
                    )
                }
            }
        }

        return JarvisCommandPlan(
            intent = obj.optString("intent", "qna"),
            detectedLanguage = obj.optString("detectedLanguage", "EN"),
            assistantReply = obj.optString("assistantReply", "Processing your request."),
            spokenReply = obj.optString("spokenReply", obj.optString("assistantReply", "")),
            useDeepStreamingAnswer = obj.optBoolean("useDeepStreamingAnswer", steps.isEmpty()),
            steps = steps,
        )
    }

    suspend fun streamAnswer(
        prompt: String,
        recentHistory: List<ConversationMessageEntity>,
        memories: List<MemoryEntryEntity>,
        memoryEnabled: Boolean,
        codingMode: Boolean,
        preferredLanguage: AssistantLanguage,
        onChunk: (String) -> Unit,
    ): String {
        val primary = if (codingMode) primaryCoder else primaryChat
        val fallback = if (codingMode) fallbackCoder else fallbackChat

        val fullPrompt = buildString {
            appendLine("[Language preference: ${preferredLanguage.label}]")
            if (memoryEnabled && memories.isNotEmpty()) {
                appendLine("[User-approved memory:]")
                memories.take(10).forEach { appendLine("- ${it.key}: ${it.value}") }
            }
            if (recentHistory.isNotEmpty()) {
                appendLine("[Conversation context:]")
                recentHistory.takeLast(6).forEach { appendLine("${it.role}: ${it.text.take(300)}") }
            }
            appendLine()
            append(prompt)
        }

        return runWithFallback(primary, fallback) { model ->
            val acc = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onChunk(acc.toString())
                }
            }
            acc.toString()
        }
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        userPrompt: String,
        preferredLanguage: AssistantLanguage,
        onChunk: (String) -> Unit,
    ): String {
        val prompt = content {
            image(bitmap)
            text(
                "Language preference: ${preferredLanguage.label}. " +
                    userPrompt.ifBlank {
                        "Analyze this screenshot or image clearly. Extract visible text (OCR), identify key UI elements or content, and suggest helpful next actions."
                    }
            )
        }
        return runWithFallback(primaryChat, fallbackChat) { model ->
            val acc = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onChunk(acc.toString())
                }
            }
            acc.toString()
        }
    }

    suspend fun summarizeContent(
        titleOrUrl: String,
        rawText: String,
        preferredLanguage: AssistantLanguage,
        onChunk: (String) -> Unit,
    ): String {
        val prompt = buildString {
            appendLine("Summarize the following live fetched content accurately without inventing facts.")
            appendLine("Source: $titleOrUrl")
            appendLine("Preferred language: ${preferredLanguage.label}")
            appendLine("Content:")
            appendLine(rawText.take(4500))
        }
        return runWithFallback(primaryChat, fallbackChat) { model ->
            val acc = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onChunk(acc.toString())
                }
            }
            acc.toString()
        }
    }
}
