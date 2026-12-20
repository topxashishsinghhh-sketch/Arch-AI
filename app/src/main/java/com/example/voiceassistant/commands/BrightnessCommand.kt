package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

object BrightnessParser {
    /** Returns a brightness value from 0 to 100 for "set brightness to 50%", or null if no level is found. */
    fun parsePercent(transcript: String): Int? {
        val t = transcript.lowercase()
        val number = Regex("(\\d{1,3})\\s*(?:%|percent|per cent)?").find(t)
        if (number != null) {
            return number.groupValues[1].toIntOrNull()?.coerceIn(0, 100)
        }
        return when {
            Regex("\\bhalf\\b").containsMatchIn(t) -> 50
            Regex("\\b(full|max|maximum|highest)\\b").containsMatchIn(t) -> 100
            Regex("\\b(min|minimum|lowest|dim)\\b").containsMatchIn(t) -> 10
            else -> null
        }
    }
}

/**
 * Sets screen brightness: "set brightness to 50%".
 * Needs the "Modify system settings" permission. If it is off, Arc explains and opens the settings page.
 */
class BrightnessCommand : Command {

    override fun matches(transcript: String): Boolean {
        return transcript.contains("brightness")
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val percent = BrightnessParser.parsePercent(transcript)
            ?: return CommandResult.Handled("Say a level from 0 to 100. For example: set brightness to 50 percent.")

        if (!Settings.System.canWrite(context)) {
            openWriteSettings(context)
            return CommandResult.Handled(
                "Brightness needs the Modify system settings permission. " +
                    "I opened the settings page. Turn on Allow permission for Arc, then try again."
            )
        }

        return try {
            val resolver = context.contentResolver
            Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            val level = (percent * 255 / 100).coerceIn(0, 255)
            val ok = Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, level)
            if (ok) {
                CommandResult.Handled("Brightness set to $percent percent.")
            } else {
                CommandResult.Handled("I could not change the brightness.")
            }
        } catch (e: Exception) {
            CommandResult.Handled("I could not change the brightness.")
        }
    }

    private fun openWriteSettings(context: Context) {
        try {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            // Device has no write settings screen.
        }
    }
}
