package com.example.jarvis.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class JarvisSettings(
    val darkTheme: Boolean = true,
    val language: AssistantLanguage = AssistantLanguage.AUTO,
    val autoSpeak: Boolean = true,
    val continuousMode: Boolean = false,
    val memoryEnabled: Boolean = true,
    val codingMode: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val speechRate: Float = 1.02f,
    val speechPitch: Float = 1.0f,
    val speechVolume: Float = 1.0f,
    val selectedVoiceName: String = "",
)

class JarvisPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<JarvisSettings> = _settings.asStateFlow()

    private fun load(): JarvisSettings {
        val langName = prefs.getString(KEY_LANGUAGE, AssistantLanguage.AUTO.name)
        val lang = AssistantLanguage.entries.firstOrNull { it.name == langName } ?: AssistantLanguage.AUTO
        return JarvisSettings(
            darkTheme = prefs.getBoolean(KEY_DARK_THEME, true),
            language = lang,
            autoSpeak = prefs.getBoolean(KEY_AUTO_SPEAK, true),
            continuousMode = prefs.getBoolean(KEY_CONTINUOUS, false),
            memoryEnabled = prefs.getBoolean(KEY_MEMORY_ENABLED, true),
            codingMode = prefs.getBoolean(KEY_CODING_MODE, false),
            wakeWordEnabled = prefs.getBoolean(KEY_WAKE_WORD, false),
            speechRate = prefs.getFloat(KEY_SPEECH_RATE, 1.02f).coerceIn(0.5f, 2.0f),
            speechPitch = prefs.getFloat(KEY_SPEECH_PITCH, 1.0f).coerceIn(0.6f, 1.6f),
            speechVolume = prefs.getFloat(KEY_SPEECH_VOLUME, 1.0f).coerceIn(0.1f, 1.0f),
            selectedVoiceName = prefs.getString(KEY_VOICE_NAME, "").orEmpty(),
        )
    }

    fun update(transform: (JarvisSettings) -> JarvisSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putBoolean(KEY_DARK_THEME, next.darkTheme)
            .putString(KEY_LANGUAGE, next.language.name)
            .putBoolean(KEY_AUTO_SPEAK, next.autoSpeak)
            .putBoolean(KEY_CONTINUOUS, next.continuousMode)
            .putBoolean(KEY_MEMORY_ENABLED, next.memoryEnabled)
            .putBoolean(KEY_CODING_MODE, next.codingMode)
            .putBoolean(KEY_WAKE_WORD, next.wakeWordEnabled)
            .putFloat(KEY_SPEECH_RATE, next.speechRate)
            .putFloat(KEY_SPEECH_PITCH, next.speechPitch)
            .putFloat(KEY_SPEECH_VOLUME, next.speechVolume)
            .putString(KEY_VOICE_NAME, next.selectedVoiceName)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "jarvis_x_settings"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_AUTO_SPEAK = "auto_speak"
        private const val KEY_CONTINUOUS = "continuous_mode"
        private const val KEY_MEMORY_ENABLED = "memory_enabled"
        private const val KEY_CODING_MODE = "coding_mode"
        private const val KEY_WAKE_WORD = "wake_word_enabled"
        private const val KEY_SPEECH_RATE = "speech_rate"
        private const val KEY_SPEECH_PITCH = "speech_pitch"
        private const val KEY_SPEECH_VOLUME = "speech_volume"
        private const val KEY_VOICE_NAME = "selected_voice_name"
    }
}
