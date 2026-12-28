package com.example.jarvis.security

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

data class PendingConfirmation(
    val id: String,
    val title: String,
    val description: String,
    val toolName: String,
    val confirmLabel: String = "Confirm & Execute",
    val isDestructive: Boolean = false,
)

data class PermissionSnapshot(
    val micGranted: Boolean,
    val notificationsGranted: Boolean,
    val requiresNotificationPermission: Boolean,
)

/**
 * Enforces explicit permission checks, sensitive-action confirmation gating,
 * and strict allow-listing of tool names. No arbitrary code or shell execution.
 */
object SecurityManager {

    val ALLOWED_TOOLS: Set<String> = setOf(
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
    )

    val SENSITIVE_TOOLS: Set<String> = setOf(
        "open_dialer",
        "compose_message",
        "clear_history",
    )

    fun isToolAllowed(toolName: String): Boolean = toolName in ALLOWED_TOOLS

    fun requiresConfirmation(toolName: String, aiRequestedConfirmation: Boolean): Boolean {
        return aiRequestedConfirmation || toolName in SENSITIVE_TOOLS
    }

    fun getPermissionSnapshot(context: Context): PermissionSnapshot {
        val mic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val notif = if (needsNotif) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return PermissionSnapshot(
            micGranted = mic,
            notificationsGranted = notif,
            requiresNotificationPermission = needsNotif,
        )
    }

    fun isSafeWebUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim().lowercase()
        return trimmed.startsWith("https://") ||
            trimmed.startsWith("http://") ||
            (!trimmed.contains(":") && trimmed.contains("."))
    }
}
