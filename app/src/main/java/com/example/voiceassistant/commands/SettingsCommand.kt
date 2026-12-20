package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.provider.Settings

class SettingsCommand : Command {

    override fun matches(transcript: String): Boolean {
        return transcript.contains("wifi") ||
            transcript.contains("wi-fi") ||
            transcript.contains("bluetooth") ||
            transcript.contains("settings")
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val lower = transcript.lowercase()
        val intent = when {
            lower.contains("wifi") || lower.contains("wi-fi") -> Intent(Settings.ACTION_WIFI_SETTINGS)
            lower.contains("bluetooth") -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            CommandResult.Handled("Opening settings")
        } catch (e: Exception) {
            CommandResult.Handled("I could not open settings.")
        }
    }
}
