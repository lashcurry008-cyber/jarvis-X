package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.jarvis.core.configureAppCheck
import com.example.jarvis.ui.JarvisApp
import com.example.jarvis.voice.WakeWordService

class MainActivity : ComponentActivity() {
    private var wakeTriggered by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check with launch intent BEFORE setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        wakeTriggered = intent?.getBooleanExtra(WakeWordService.EXTRA_WAKE_TRIGGERED, false) == true

        setContent {
            JarvisApp(wakeTriggered = wakeTriggered)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(WakeWordService.EXTRA_WAKE_TRIGGERED, false)) {
            wakeTriggered = true
        }
    }
}
