package com.example.voiceassistant

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

object NotificationsParser {
    private val patterns = listOf(
        Regex("^(read|check|show|tell me|list)\\s+(me\\s+)?(my|the|all\\s+my)?\\s*notifications.*$"),
        Regex("^what(?:'s| is| are)?\\s+(my|the)\\s+notifications.*$"),
        Regex("^any\\s+(new\\s+)?notifications.*$")
    )

    fun matches(transcript: String): Boolean {
        val t = transcript.trim().lowercase()
        return patterns.any { it.matches(t) }
    }
}

/** Formats the notification list into one spoken sentence. */
internal fun formatNotifications(items: List<Pair<String, String?>>): String {
    if (items.isEmpty()) return "You have no notifications."
    val head = if (items.size == 1) "You have 1 notification." else "You have ${items.size} notifications."
    val body = items.mapIndexed { index, (title, text) ->
        val cleanTitle = title.replace(Regex("\\s+"), " ").trim().ifEmpty { "Notification" }
        val cleanText = text?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        val detail = if (cleanText.isEmpty()) cleanTitle else "$cleanTitle: $cleanText"
        "${index + 1}. ${detail.take(160)}"
    }.joinToString(" ")
    return "$head $body"
}

/**
 * Reads the current notifications aloud: "read my notifications".
 * Needs notification access for Arc. If it is off, Arc explains and opens the settings page.
 */
class ReadNotificationsCommand : Command {

    override fun matches(transcript: String): Boolean {
        return NotificationsParser.matches(transcript)
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val enabled = NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
        if (!enabled) {
            openNotificationAccessSettings(context)
            return CommandResult.Handled(
                "Arc needs notification access to read your notifications. " +
                    "I opened the settings page. Turn on Arc there, then try again."
            )
        }

        val listener = ArcNotificationListener.instance
            ?: return CommandResult.Handled(
                "Notification access is on, but Arc is not connected yet. Please try again in a moment."
            )

        val items = try {
            listener.activeNotifications
                .asSequence()
                .filter { it.packageName != context.packageName }
                .sortedByDescending { it.postTime }
                .take(5)
                .map { status ->
                    val extras = status.notification.extras
                    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                    val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                        ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()
                    title to text
                }
                .filter { it.first.isNotBlank() || !it.second.isNullOrBlank() }
                .toList()
        } catch (e: Exception) {
            emptyList()
        }
        return CommandResult.Handled(formatNotifications(items))
    }

    private fun openNotificationAccessSettings(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            // Device has no notification access screen.
        }
    }
}
