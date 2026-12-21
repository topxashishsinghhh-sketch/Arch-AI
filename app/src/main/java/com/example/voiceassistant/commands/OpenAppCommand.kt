package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore

class OpenAppCommand : Command {

    // Order matters: longer names first so "youtube music" is not treated as "youtube".
    private val appEntries = listOf(
        "youtube music" to "com.google.android.apps.youtube.music",
        "yt music" to "com.google.android.apps.youtube.music",
        "spotify" to "com.spotify.music",
        "youtube" to "com.google.android.youtube",
        "instagram" to "com.instagram.android",
        "whatsapp" to "com.whatsapp",
        "chrome" to "com.android.chrome",
        "google maps" to "com.google.android.apps.maps",
        "maps" to "com.google.android.apps.maps",
        "gmail" to "com.google.android.gm",
        "camera" to CAMERA_PACKAGE
    )

    override fun matches(transcript: String): Boolean {
        return transcript.startsWith("open ") ||
            transcript.startsWith("launch ") ||
            transcript.startsWith("start ")
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val trimmed = transcript.trim()
        val rawQuery = when {
            trimmed.startsWith("open ", ignoreCase = true) -> stripPrefixIgnoreCase(trimmed, "open ")
            trimmed.startsWith("launch ", ignoreCase = true) -> stripPrefixIgnoreCase(trimmed, "launch ")
            else -> stripPrefixIgnoreCase(trimmed, "start ")
        }
        val query = rawQuery
            .removePrefix("the ")
            .removeSuffix(" app")
            .removeSuffix(" application")
            .trim()
            .lowercase()

        if (query.isEmpty()) return CommandResult.Handled("Which app should I open?")

        // Known apps first.
        for ((appName, packageName) in appEntries) {
            if (query == appName || query.contains(appName)) {
                if (packageName == CAMERA_PACKAGE) {
                    return openCamera(context)
                }
                val intent = context.packageManager.getLaunchIntentForPackage(packageName)
                if (intent != null) {
                    return launchIntent(context, intent, appName.replaceFirstChar { it.uppercase() })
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
            val label = info.loadLabel(pm).toString()
            val lowerLabel = label.lowercase()
            val packageName = info.activityInfo.packageName
            if (lowerLabel.isNotBlank() &&
                (lowerLabel == query || lowerLabel.contains(query) || query.contains(lowerLabel))
            ) {
                val intent = pm.getLaunchIntentForPackage(packageName)
                if (intent != null) {
                    return launchIntent(context, intent, label)
                }
            }
        }

        return CommandResult.Handled("I could not find an app called $rawQuery.")
    }

    private fun openCamera(context: Context): CommandResult {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntent(context, intent, "Camera")
    }

    /** Verifies that the intent can resolve, then launches it. Reports failure honestly. */
    private fun launchIntent(context: Context, intent: Intent, label: String): CommandResult {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val resolved = try {
            intent.resolveActivity(context.packageManager) != null
        } catch (e: Exception) {
            false
        }
        if (!resolved) {
            return CommandResult.Handled("$label is not installed")
        }
        return try {
            context.startActivity(intent)
            CommandResult.Handled("Opening $label")
        } catch (e: Exception) {
            CommandResult.Handled("I could not open $label.")
        }
    }

    companion object {
        private const val CAMERA_PACKAGE = "__camera__"
    }
}
