package com.example.jarvis.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Optional, explicit user-controlled foreground service for "Hey Jarvis" wake word detection.
 * Displays a persistent notification while active and obeys Android 14+ microphone FGS rules.
 * Falls back cleanly if the device restricts background SpeechRecognizer access.
 */
class WakeWordService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            running = true
            _isRunning.value = true
            _statusNote.value = "Listening for \"Hey Jarvis\""
            startWakeCycle()
        } catch (e: Exception) {
            _isRunning.value = false
            _statusNote.value = "Background mic blocked by OS: ${e.localizedMessage ?: "Use manual mic button."}"
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startWakeCycle() {
        if (!running) return
        handler.post {
            if (!running) return@post
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                _statusNote.value = "Speech recognition unavailable for wake word."
                stopSelfCleanly()
                return@post
            }
            try {
                recognizer?.destroy()
                recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) = Unit
                        override fun onBeginningOfSpeech() = Unit
                        override fun onRmsChanged(rmsdB: Float) = Unit
                        override fun onBufferReceived(buffer: ByteArray?) = Unit
                        override fun onEndOfSpeech() = Unit
                        override fun onEvent(eventType: Int, params: Bundle?) = Unit

                        override fun onError(error: Int) {
                            if (!running) return
                            val delayMs = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 2500L else 1200L
                            handler.postDelayed({ startWakeCycle() }, delayMs)
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val phrase = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.joinToString(" ")
                                .orEmpty()
                            checkWakePhrase(phrase)
                        }

                        override fun onResults(results: Bundle?) {
                            val phrase = results
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.joinToString(" ")
                                .orEmpty()
                            val hit = checkWakePhrase(phrase)
                            if (running && !hit) {
                                handler.postDelayed({ startWakeCycle() }, 900L)
                            }
                        }
                    })
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 2)
                }
                recognizer?.startListening(intent)
            } catch (e: Exception) {
                _statusNote.value = "Wake word paused: ${e.localizedMessage ?: "Use manual mic."}"
                stopSelfCleanly()
            }
        }
    }

    private fun checkWakePhrase(raw: String): Boolean {
        val norm = raw.lowercase(Locale.ROOT)
        val detected = norm.contains("hey jarvis") ||
            norm.contains("ok jarvis") ||
            norm.contains("हे जार्विस") ||
            norm == "jarvis"
        if (detected) {
            _statusNote.value = "Wake word detected!"
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_WAKE_TRIGGERED, true)
            }
            startActivity(launchIntent)
            handler.postDelayed({ if (running) startWakeCycle() }, 4000L)
        }
        return detected
    }

    private fun stopSelfCleanly() {
        running = false
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.destroy() }
        recognizer = null
        _isRunning.value = false
        _statusNote.value = "Off (use manual mic button)"
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.destroy() }
        recognizer = null
        _isRunning.value = false
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wake_word_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.wake_word_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WakeWordService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.wake_word_notification_title))
            .setContentText(getString(R.string.wake_word_notification_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, getString(R.string.wake_word_action_stop), stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "jarvis_wake_word_channel"
        const val NOTIFICATION_ID = 1042
        const val ACTION_STOP = "com.example.jarvis.WAKE_WORD_STOP"
        const val EXTRA_WAKE_TRIGGERED = "jarvis_wake_triggered"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _statusNote = MutableStateFlow("Off (use manual mic button)")
        val statusNote: StateFlow<String> = _statusNote.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
