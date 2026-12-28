package com.example.jarvis.actions

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import java.net.URLEncoder
import java.util.Locale

sealed interface ActionResult {
    data class Verified(val summary: String, val detail: String = "") : ActionResult
    data class Unsupported(val reason: String) : ActionResult
    data class Failed(val reason: String) : ActionResult
}

data class DeviceTelemetry(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val networkStatus: String,
    val androidVersion: String,
    val deviceModel: String,
)

/**
 * Controlled allow-list of native Android actions. Zero arbitrary shell execution.
 * Every method reports actual execution outcomes honestly.
 */
class AndroidActionEngine(private val context: Context) {

    fun openSettingsScreen(type: String): ActionResult {
        val normalized = type.lowercase(Locale.ROOT).trim()
        val (action, label) = when {
            normalized.contains("wifi") || normalized.contains("wi-fi") || normalized.contains("वाईफाई") ->
                Settings.ACTION_WIFI_SETTINGS to "Wi-Fi settings"
            normalized.contains("bluetooth") || normalized.contains("ब्लूटूथ") ->
                Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth settings"
            normalized.contains("notif") || normalized.contains("नोटिफिकेशन") ->
                Settings.ACTION_APP_NOTIFICATION_SETTINGS to "Notification settings"
            normalized.contains("access") ->
                Settings.ACTION_ACCESSIBILITY_SETTINGS to "Accessibility settings"
            normalized.contains("battery") || normalized.contains("power") || normalized.contains("बैटरी") ->
                Settings.ACTION_BATTERY_SAVER_SETTINGS to "Battery settings"
            normalized.contains("sound") || normalized.contains("volume") || normalized.contains("audio") ->
                Settings.ACTION_SOUND_SETTINGS to "Sound settings"
            normalized.contains("display") || normalized.contains("screen") || normalized.contains("bright") ->
                Settings.ACTION_DISPLAY_SETTINGS to "Display settings"
            normalized.contains("app") ->
                Settings.ACTION_APPLICATION_SETTINGS to "Apps settings"
            else -> Settings.ACTION_SETTINGS to "System settings"
        }

        return try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            }
            if (intent.resolveActivity(context.packageManager) == null) {
                return ActionResult.Unsupported("$label is not supported on this device.")
            }
            context.startActivity(intent)
            ActionResult.Verified("Opened $label.", action)
        } catch (e: Exception) {
            ActionResult.Failed("Could not open $label: ${e.localizedMessage ?: "Activity unavailable"}")
        }
    }

    fun setAlarm(hour: Int, minute: Int, message: String): ActionResult {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, safeHour)
                putExtra(AlarmClock.EXTRA_MINUTES, safeMinute)
                putExtra(AlarmClock.EXTRA_MESSAGE, message.ifBlank { "Jarvis X Alarm" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) == null) {
                return ActionResult.Unsupported("No compatible clock app found to set an alarm on this device.")
            }
            context.startActivity(intent)
            val formatted = String.format(Locale.US, "%02d:%02d", safeHour, safeMinute)
            ActionResult.Verified("Alarm screen opened for $formatted.", message)
        } catch (e: Exception) {
            ActionResult.Failed("Failed to set alarm: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    fun setTimer(seconds: Int, message: String): ActionResult {
        val safeSeconds = seconds.coerceIn(1, 86_400)
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, safeSeconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, message.ifBlank { "Jarvis X Timer" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) == null) {
                return ActionResult.Unsupported("No compatible clock app found to set a timer.")
            }
            context.startActivity(intent)
            ActionResult.Verified("Timer opened for ${safeSeconds}s.", message)
        } catch (e: Exception) {
            ActionResult.Failed("Failed to set timer: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    fun openDialer(phoneNumber: String): ActionResult {
        val sanitized = phoneNumber.filter { it.isDigit() || it in listOf('+', '*', '#') }
        val uri = if (sanitized.isNotBlank()) Uri.parse("tel:$sanitized") else Uri.parse("tel:")
        return try {
            val intent = Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) == null) {
                return ActionResult.Unsupported("No dialer app available on this device.")
            }
            context.startActivity(intent)
            val desc = if (sanitized.isNotBlank()) "Opened dialer with $sanitized (call not placed automatically)." else "Opened phone dialer."
            ActionResult.Verified(desc, uri.toString())
        } catch (e: Exception) {
            ActionResult.Failed("Failed to open dialer: ${e.localizedMessage}")
        }
    }

    fun openWebsite(rawUrl: String): ActionResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ActionResult.Failed("No website URL provided.")
        val normalized = if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = runCatching { Uri.parse(normalized) }.getOrNull()
            ?: return ActionResult.Failed("Invalid website URL: $rawUrl")
        if (uri.scheme != "https" && uri.scheme != "http") {
            return ActionResult.Unsupported("Blocked unsupported URL scheme '${uri.scheme}'. Only HTTP/HTTPS links are permitted.")
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) == null) {
                return ActionResult.Unsupported("No browser app found to open $normalized.")
            }
            context.startActivity(intent)
            ActionResult.Verified("Opened $normalized in browser.", normalized)
        } catch (e: Exception) {
            ActionResult.Failed("Could not open website: ${e.localizedMessage}")
        }
    }

    fun openBrowserSearch(query: String): ActionResult {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://www.google.com/search?q=$encoded"
        return openWebsite(url)
    }

    fun composeMessage(recipient: String, body: String): ActionResult {
        val cleanRecipient = recipient.filter { it.isDigit() || it == '+' }
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleanRecipient")).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) == null) {
                return ActionResult.Unsupported("No messaging app found on this device.")
            }
            context.startActivity(intent)
            ActionResult.Verified("Opened message composer for user review.", "smsto:$cleanRecipient")
        } catch (e: Exception) {
            ActionResult.Failed("Could not open messaging app: ${e.localizedMessage}")
        }
    }

    fun openAppNotificationPermissions(): ActionResult = openSettingsScreen("notifications")

    fun getDeviceTelemetry(): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val networkStatus = try {
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            when {
                caps == null -> "Offline"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Connected"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular Connected"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet Connected"
                else -> "Connected"
            }
        } catch (_: Exception) {
            "Unknown"
        }

        return DeviceTelemetry(
            batteryPercent = pct,
            isCharging = isCharging,
            networkStatus = networkStatus,
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
        )
    }
}
