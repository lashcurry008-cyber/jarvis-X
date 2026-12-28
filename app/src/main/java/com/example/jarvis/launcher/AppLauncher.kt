package com.example.jarvis.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import com.example.jarvis.data.AppAliasEntity
import java.util.Locale

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
    val icon: Drawable? = null,
)

sealed interface AppLaunchResult {
    data class Launched(val appName: String, val target: String) : AppLaunchResult
    data class Ambiguous(val query: String, val candidates: List<InstalledAppInfo>) : AppLaunchResult
    data class NotInstalled(val query: String) : AppLaunchResult
    data class Error(val message: String) : AppLaunchResult
}

/**
 * Native Android app launcher using Play-Policy-compliant <queries> package visibility.
 * Never claims an app was launched unless startActivity succeeds without exception.
 */
class AppLauncher(private val context: Context) {

    private val synonymMap: Map<String, List<String>> = mapOf(
        "youtube" to listOf("youtube", "yt", "you tube", "यूट्यूब"),
        "chrome" to listOf("chrome", "google chrome", "browser", "ब्राउज़र", "क्रोम"),
        "google" to listOf("google", "google search", "गूगल"),
        "settings" to listOf("settings", "setting", "system settings", "सेटिंग", "सेटिंग्स"),
        "calculator" to listOf("calculator", "calc", "कैलकुलेटर"),
        "camera" to listOf("camera", "cam", "कैमरा"),
        "gallery" to listOf("gallery", "photos", "google photos", "गैलरी", "फ़ोटो"),
        "maps" to listOf("maps", "google maps", "मैप", "मैप्स"),
        "clock" to listOf("clock", "alarm", "timer", "अलार्म", "घड़ी"),
        "messages" to listOf("messages", "sms", "text", "मैसेज"),
        "phone" to listOf("phone", "dialer", "call", "फ़ोन", "डायलर"),
        "calendar" to listOf("calendar", "कैलेंडर"),
        "play store" to listOf("play store", "playstore", "store", "प्ले स्टोर"),
    )

    fun getInstalledApps(): List<InstalledAppInfo> {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            resolved
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                    if (label.isEmpty() || pkg == context.packageName) return@mapNotNull null
                    val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                    InstalledAppInfo(label = label, packageName = pkg, icon = icon)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase(Locale.ROOT) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun launchByPackage(packageName: String, displayName: String? = null): AppLaunchResult {
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: return AppLaunchResult.NotInstalled(displayName ?: packageName)
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            AppLaunchResult.Launched(appName = displayName ?: packageName, target = packageName)
        } catch (e: Exception) {
            AppLaunchResult.Error("Could not launch ${displayName ?: packageName}: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    fun launchNaturalQuery(rawQuery: String, customAliases: List<AppAliasEntity>): AppLaunchResult {
        val cleaned = normalizeQuery(rawQuery)
        if (cleaned.isBlank()) {
            return AppLaunchResult.NotInstalled(rawQuery)
        }

        // 1. Check user-approved custom aliases first
        val matchingAlias = customAliases.firstOrNull { alias ->
            val normAlias = alias.alias.trim().lowercase(Locale.ROOT)
            normAlias == cleaned || cleaned.contains(normAlias) || normAlias.contains(cleaned)
        }
        if (matchingAlias != null) {
            if (matchingAlias.urlOrUri.isNotBlank()) {
                return launchSafeUri(matchingAlias.alias, matchingAlias.urlOrUri)
            }
            if (matchingAlias.packageName.isNotBlank()) {
                return launchByPackage(matchingAlias.packageName, matchingAlias.alias)
            }
        }

        // 2. Special direct Settings shortcut
        if (cleaned in listOf("settings", "setting", "system settings", "सेटिंग", "सेटिंग्स")) {
            return try {
                val intent = Intent(android.provider.Settings.ACTION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                AppLaunchResult.Launched("Settings", "android.settings.SETTINGS")
            } catch (e: Exception) {
                AppLaunchResult.Error("Failed to open Settings: ${e.localizedMessage}")
            }
        }

        // 3. Installed launchable apps
        val installed = getInstalledApps()
        if (installed.isEmpty()) {
            return AppLaunchResult.NotInstalled(rawQuery)
        }

        val expandedTerms = expandSynonyms(cleaned)

        // Exact label or package match
        val exact = installed.filter { app ->
            val lbl = app.label.lowercase(Locale.ROOT)
            expandedTerms.any { it == lbl }
        }
        if (exact.size == 1) {
            return launchByPackage(exact.first().packageName, exact.first().label)
        }
        if (exact.size > 1) {
            return AppLaunchResult.Ambiguous(rawQuery, exact.take(5))
        }

        // Partial / token match
        val partial = installed.filter { app ->
            val lbl = app.label.lowercase(Locale.ROOT)
            val pkg = app.packageName.lowercase(Locale.ROOT)
            expandedTerms.any { term ->
                term.length >= 2 && (lbl.contains(term) || term.contains(lbl) || pkg.endsWith(".$term") || pkg.contains(term))
            }
        }.sortedByDescending { app ->
            val lbl = app.label.lowercase(Locale.ROOT)
            when {
                lbl.startsWith(cleaned) -> 3
                expandedTerms.any { lbl.startsWith(it) } -> 2
                else -> 1
            }
        }

        return when {
            partial.isEmpty() -> AppLaunchResult.NotInstalled(rawQuery)
            partial.size == 1 -> launchByPackage(partial.first().packageName, partial.first().label)
            else -> AppLaunchResult.Ambiguous(rawQuery, partial.take(5))
        }
    }

    private fun launchSafeUri(name: String, rawUri: String): AppLaunchResult {
        return try {
            val formatted = if (rawUri.startsWith("http://") || rawUri.startsWith("https://")) {
                rawUri
            } else {
                "https://$rawUri"
            }
            val parsed = Uri.parse(formatted)
            if (parsed.scheme != "https" && parsed.scheme != "http") {
                return AppLaunchResult.Error("Blocked unsupported URL scheme for $name.")
            }
            val intent = Intent(Intent.ACTION_VIEW, parsed).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            AppLaunchResult.Launched(name, formatted)
        } catch (e: Exception) {
            AppLaunchResult.Error("Could not open $name: ${e.localizedMessage ?: "No browser available"}")
        }
    }

    private fun normalizeQuery(raw: String): String {
        return raw.lowercase(Locale.ROOT)
            .replace(Regex("^(hey\\s+jarvis|jarvis|open|launch|start|run|kholo|chalao|chala do|please)\\s+"), "")
            .replace(Regex("\\s+(app|application|kholo|khole|open karo|chala do|please)$"), "")
            .replace(Regex("[^\\p{L}\\p{N}\\s.]"), "")
            .trim()
    }

    private fun expandSynonyms(term: String): Set<String> {
        val out = mutableSetOf(term)
        for ((key, variants) in synonymMap) {
            if (term == key || variants.any { it == term || term.contains(it) }) {
                out.add(key)
                out.addAll(variants)
            }
        }
        return out
    }
}
