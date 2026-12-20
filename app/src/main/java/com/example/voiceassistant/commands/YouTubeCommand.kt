package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.net.Uri

object YouTubeParser {
    private val patterns = listOf(
        Regex("^play\\s+(.+?)\\s+(?:on|in)\\s+(?:the\\s+)?youtube(?:\\s+app)?$", RegexOption.IGNORE_CASE),
        Regex("^youtube\\s+play\\s+(.+)$", RegexOption.IGNORE_CASE)
    )

    /** Returns the video or search words for "play X on YouTube", or null if the text is not a YouTube request. */
    fun parse(transcript: String): String? {
        val t = transcript.trim()
        for (pattern in patterns) {
            val match = pattern.find(t) ?: continue
            val query = match.groupValues[1].trim().trimEnd('.', '!', '?')
            if (query.isNotEmpty()) return query
        }
        return null
    }
}

/** Opens YouTube search results for a request like "play Arijit Singh songs on YouTube". Needs no extra permission. */
class YouTubeCommand : Command {

    override fun matches(transcript: String): Boolean {
        return YouTubeParser.parse(transcript) != null
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val query = YouTubeParser.parse(transcript)
            ?: return CommandResult.Handled("What should I play on YouTube?")
        val url = "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
        val youtubePackage = "com.google.android.youtube"

        if (context.packageManager.getLaunchIntentForPackage(youtubePackage) != null) {
            val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage(youtubePackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(appIntent)
                return CommandResult.Handled("Opening YouTube results for $query")
            } catch (e: Exception) {
                // Fall through to the browser below.
            }
        }

        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(webIntent)
            CommandResult.Handled("Opening YouTube results for $query in the browser")
        } catch (e: Exception) {
            CommandResult.Handled("I could not open YouTube.")
        }
    }
}
