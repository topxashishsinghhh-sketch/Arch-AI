package com.example.voiceassistant

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

object DoNotDisturbParser {
    /** Returns true to turn Do Not Disturb on, false to turn it off, or null if the sentence is unclear. */
    fun parseEnable(transcript: String): Boolean? {
        val t = transcript.lowercase()
        if (Regex("\\b(off|disable|stop|end|cancel)\\b").containsMatchIn(t)) return false
        if (Regex("\\b(on|enable|start)\\b").containsMatchIn(t)) return true
        return null
    }
}

/**
 * Turns Do Not Disturb on or off: "turn on do not disturb".
 * Needs notification access for Arc. If it is off, Arc explains and opens the settings page.
 */
class DoNotDisturbCommand : Command {

    override fun matches(transcript: String): Boolean {
        val lower = transcript.lowercase()
        return lower.contains("do not disturb") || Regex("\\bdnd\\b").containsMatchIn(lower)
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val enable = DoNotDisturbParser.parseEnable(transcript)
            ?: return CommandResult.Handled("Say turn on do not disturb or turn off do not disturb.")

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!manager.isNotificationPolicyAccessGranted) {
            openDndSettings(context)
            return CommandResult.Handled(
                "Do Not Disturb needs Arc to have Do Not Disturb access. " +
                    "I opened the settings page. Turn on Arc there, then try again."
            )
        }

        return try {
            val filter = if (enable) {
                NotificationManager.INTERRUPTION_FILTER_NONE
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            manager.setInterruptionFilter(filter)
            if (enable) {
                CommandResult.Handled("Do Not Disturb is on.")
            } else {
                CommandResult.Handled("Do Not Disturb is off.")
            }
        } catch (e: Exception) {
            CommandResult.Handled("I could not change Do Not Disturb.")
        }
    }

    private fun openDndSettings(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            // Device has no Do Not Disturb access screen.
        }
    }
}
