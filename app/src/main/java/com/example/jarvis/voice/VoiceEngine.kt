package com.example.jarvis.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.jarvis.data.AssistantLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class TtsVoiceOption(
    val name: String,
    val displayLabel: String,
    val localeTag: String,
    val isNetwork: Boolean,
)

data class VoiceUiState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val isTtsReady: Boolean = false,
    val speechRecognizerAvailable: Boolean = false,
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val availableVoices: List<TtsVoiceOption> = emptyList(),
    val lastError: String? = null,
)

/**
 * Real Android SpeechRecognizer (STT) and TextToSpeech (TTS) engine.
 * Supports Hindi, English, and Hinglish locales, live RMS audio level metering,
 * voice selection, adjustable rate/pitch/volume, interruption, and continuous callbacks.
 */
class VoiceEngine(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    private val _state = MutableStateFlow(
        VoiceUiState(speechRecognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context))
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    var onFinalTranscript: ((String) -> Unit)? = null
    var onSpeechFinished: (() -> Unit)? = null

    private var cachedVoices: List<Voice> = emptyList()

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val voices = runCatching {
                        tts?.voices.orEmpty()
                            .filter { v ->
                                val lang = v.locale?.language?.lowercase(Locale.ROOT)
                                lang == "en" || lang == "hi"
                            }
                            .sortedWith(compareBy({ it.locale.language }, { it.isNetworkConnectionRequired }, { it.name }))
                    }.getOrDefault(emptyList())
                    cachedVoices = voices
                    val options = voices.map { v ->
                        val loc = v.locale.displayName
                        val tag = if (v.isNetworkConnectionRequired) "HD" else "Local"
                        TtsVoiceOption(
                            name = v.name,
                            displayLabel = "$loc ($tag) • ${v.name.takeLast(10)}",
                            localeTag = v.locale.toLanguageTag(),
                            isNetwork = v.isNetworkConnectionRequired,
                        )
                    }
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.value = _state.value.copy(isSpeaking = true, lastError = null)
                        }

                        override fun onDone(utteranceId: String?) {
                            _state.value = _state.value.copy(isSpeaking = false)
                            mainHandler.post { onSpeechFinished?.invoke() }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _state.value = _state.value.copy(isSpeaking = false)
                        }

                        override fun onStop(utteranceId: String?, interrupted: Boolean) {
                            _state.value = _state.value.copy(isSpeaking = false)
                        }
                    })
                    _state.value = _state.value.copy(
                        isTtsReady = true,
                        availableVoices = options,
                    )
                } else {
                    _state.value = _state.value.copy(
                        isTtsReady = false,
                        lastError = "Text-to-Speech engine failed to initialize on this device.",
                    )
                }
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                isTtsReady = false,
                lastError = "TTS unavailable: ${e.localizedMessage}",
            )
        }
    }

    fun startListening(language: AssistantLanguage) {
        mainHandler.post {
            stopSpeaking()
            val available = SpeechRecognizer.isRecognitionAvailable(context)
            _state.value = _state.value.copy(speechRecognizerAvailable = available)
            if (!available) {
                _state.value = _state.value.copy(
                    isListening = false,
                    lastError = "Speech recognition service is not available on this device. You can type your command instead.",
                )
                return@post
            }

            try {
                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                        setRecognitionListener(createRecognitionListener())
                    }
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                }
                _state.value = _state.value.copy(
                    isListening = true,
                    partialTranscript = "",
                    rmsLevel = 0.08f,
                    lastError = null,
                )
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isListening = false,
                    rmsLevel = 0f,
                    lastError = "Could not start microphone: ${e.localizedMessage ?: "Unknown error"}",
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
        }
    }

    fun cancelListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.cancel() }
            _state.value = _state.value.copy(isListening = false, partialTranscript = "", rmsLevel = 0f)
        }
    }

    fun speak(
        text: String,
        language: AssistantLanguage,
        rate: Float,
        pitch: Float,
        volume: Float,
        selectedVoiceName: String,
    ) {
        val cleanText = stripMarkdownForSpeech(text).take(1200)
        if (cleanText.isBlank()) return
        val engine = tts ?: return
        if (!_state.value.isTtsReady) {
            _state.value = _state.value.copy(lastError = "Voice engine is still initializing.")
            return
        }

        mainHandler.post {
            try {
                engine.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
                engine.setPitch(pitch.coerceIn(0.6f, 1.6f))

                val hasDevanagari = cleanText.any { it in '\u0900'..'\u097F' }
                val targetLocale = when {
                    hasDevanagari || language == AssistantLanguage.HINDI -> Locale.forLanguageTag("hi-IN")
                    language == AssistantLanguage.ENGLISH -> Locale.US
                    else -> Locale.forLanguageTag("en-IN")
                }

                val explicitVoice = if (selectedVoiceName.isNotBlank()) {
                    cachedVoices.firstOrNull { it.name == selectedVoiceName }
                } else {
                    null
                }
                if (explicitVoice != null && !hasDevanagari) {
                    engine.voice = explicitVoice
                } else {
                    val localeResult = engine.setLanguage(targetLocale)
                    if (localeResult == TextToSpeech.LANG_MISSING_DATA ||
                        localeResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        engine.setLanguage(Locale.US)
                    }
                }

                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0.1f, 1.0f))
                }
                val utteranceId = UUID.randomUUID().toString()
                _state.value = _state.value.copy(isSpeaking = true, lastError = null)
                engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isSpeaking = false,
                    lastError = "Could not play voice response: ${e.localizedMessage}",
                )
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            runCatching { tts?.stop() }
            _state.value = _state.value.copy(isSpeaking = false)
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(lastError = null)
    }

    fun release() {
        mainHandler.post {
            runCatching {
                speechRecognizer?.destroy()
                speechRecognizer = null
            }
            runCatching {
                tts?.stop()
                tts?.shutdown()
                tts = null
            }
        }
    }

    private fun createRecognitionListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.value = _state.value.copy(isListening = true, lastError = null)
        }

        override fun onBeginningOfSpeech() {
            _state.value = _state.value.copy(isListening = true)
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1.0f)
            _state.value = _state.value.copy(rmsLevel = normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
        }

        override fun onError(error: Int) {
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                SpeechRecognizer.ERROR_CLIENT -> "Speech client cancelled."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is missing."
                SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition."
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition timed out."
                SpeechRecognizer.ERROR_NO_MATCH -> "I didn't catch that. Please try speaking again."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment and retry."
                SpeechRecognizer.ERROR_SERVER -> "Speech recognition server error."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                else -> "Speech recognition error ($error)."
            }
            _state.value = _state.value.copy(
                isListening = false,
                rmsLevel = 0f,
                lastError = if (error == SpeechRecognizer.ERROR_CLIENT) null else message,
            )
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val best = matches.firstOrNull().orEmpty().trim()
            _state.value = _state.value.copy(
                isListening = false,
                rmsLevel = 0f,
                partialTranscript = best,
            )
            if (best.isNotBlank()) {
                onFinalTranscript?.invoke(best)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (partial.isNotBlank()) {
                _state.value = _state.value.copy(partialTranscript = partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun stripMarkdownForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " Code block shown on screen. ")
            .replace(Regex("[*_`#>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
