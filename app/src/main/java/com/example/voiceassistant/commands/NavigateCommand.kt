package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.net.Uri

object NavigateParser {
    private val prefixes = listOf(
        "give me directions to ",
        "get directions to ",
        "show directions to ",
        "directions to ",
        "navigate me to ",
        "navigate to "
    )

    /** Returns the destination for "navigate to X", or null if the text is not a navigation request. */
    fun parse(transcript: String): String? {
        val t = transcript.trim()
        val lower = t.lowercase()
        val prefix = prefixes.firstOrNull { lower.startsWith(it) } ?: return null
        val destination = t.substring(prefix.length).trim().trimEnd('.', '!', '?')
        return destination.ifEmpty { null }
    }
}

/** Opens Google Maps navigation: "navigate to Central Park". Needs no extra permission. */
class NavigateCommand : Command {

    override fun matches(transcript: String): Boolean {
        return NavigateParser.parse(transcript) != null
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val destination = NavigateParser.parse(transcript)
            ?: return CommandResult.Handled("Where should I navigate?")
        val encoded = Uri.encode(destination)

        val mapsPackage = "com.google.android.apps.maps"
        val mapsInstalled = context.packageManager.getLaunchIntentForPackage(mapsPackage) != null
        if (mapsInstalled) {
            val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded")).apply {
                setPackage(mapsPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(navIntent)
                return CommandResult.Handled("Starting navigation to $destination")
            } catch (e: Exception) {
                // Fall through to the geo and web options below.
            }
            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
                setPackage(mapsPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(geoIntent)
                return CommandResult.Handled("Showing $destination in Maps")
            } catch (e: Exception) {
                // Fall through to the web option below.
            }
        }

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(webIntent)
            CommandResult.Handled("Opening directions to $destination")
        } catch (e: Exception) {
            CommandResult.Handled("I could not open the maps app or browser.")
        }
    }
}
