package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

class OpenAppCommand : Command {

    private val appMap = mapOf(
        "whatsapp" to "com.whatsapp",
        "youtube" to "com.google.android.youtube",
        "chrome" to "com.android.chrome"
    )

    override fun matches(transcript: String): Boolean {
        return transcript.startsWith("open ") || transcript.startsWith("launch ")
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val trimmed = transcript.trim()
        val query = when {
            trimmed.lowercase().startsWith("open ") -> stripPrefixIgnoreCase(trimmed, "open ")
            else -> stripPrefixIgnoreCase(trimmed, "launch ")
        }.trim().lowercase()

        if (query.isEmpty()) return CommandResult.Handled("Which app should I open?")

        // Known apps first.
        for ((appName, packageName) in appMap) {
            if (query.contains(appName)) {
                val intent = context.packageManager.getLaunchIntentForPackage(packageName)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    return CommandResult.Handled("Opened $appName")
                }
                return CommandResult.Handled("$appName is not installed")
            }
        }

        // Enumerate launchable apps. This works on Android 11+ because the manifest
        // declares the MAIN/LAUNCHER query.
        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(launchIntent, PackageManager.MATCH_ALL)
        for (info in resolveInfos) {
            val label = info.loadLabel(pm).toString().lowercase()
            val packageName = info.activityInfo.packageName
            if (label.isNotBlank() && (label.contains(query) || query.contains(label))) {
                val intent = pm.getLaunchIntentForPackage(packageName)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    return CommandResult.Handled("Opened ${info.loadLabel(pm)}")
                }
            }
        }

        return CommandResult.Handled("App not found")
    }
}