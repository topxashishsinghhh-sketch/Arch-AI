package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Music apps that Arc can open with a search link. Arc never claims to start playback. */
enum class MusicPlatform(val key: String, val label: String, val packageName: String) {
    YOUTUBE("youtube", "YouTube", "com.google.android.youtube"),
    YOUTUBE_MUSIC("ytmusic", "YouTube Music", "com.google.android.apps.youtube.music"),
    SPOTIFY("spotify", "Spotify", "com.spotify.music");

    companion object {
        fun fromKey(key: String): MusicPlatform =
            entries.firstOrNull { it.key == key } ?: YOUTUBE
    }
}

data class MusicRequest(val query: String, val platform: MusicPlatform?, val isFavourite: Boolean)

object MusicRequestParser {

    private val platformAliases = mapOf(
        "youtube music" to MusicPlatform.YOUTUBE_MUSIC,
        "yt music" to MusicPlatform.YOUTUBE_MUSIC,
        "youtube" to MusicPlatform.YOUTUBE,
        "spotify" to MusicPlatform.SPOTIFY
    )

    private val onPlatform = Regex(
        "^play\\s+(.+?)\\s+(?:on|in|par|pe)\\s+(youtube\\s+music|yt\\s+music|youtube|spotify)\\s*(?:app)?$",
        RegexOption.IGNORE_CASE
    )
    private val platformFirst = Regex(
        "^(youtube\\s+music|yt\\s+music|youtube|spotify)\\s+(?:par|pe|on)?\\s*play\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val genericPlay = Regex("^play\\s+(.+)$", RegexOption.IGNORE_CASE)

    private val favouritePhrases = setOf(
        "music",
        "some music",
        "my music",
        "a song",
        "song",
        "my favourite music",
        "my favorite music",
        "my favourite songs",
        "my favorite songs",
        "favourite music",
        "favorite music",
        "mera favourite music",
        "meri favourite music"
    )

    private fun cleanQuery(raw: String): String =
        raw.trim().trimEnd('.', '!', '?', ',').trim()

    fun parse(transcript: String): MusicRequest? {
        val t = transcript.trim()
        if (!t.startsWith("play ", ignoreCase = true)) return null
        val fromOn = onPlatform.find(t)
        val fromFirst = platformFirst.find(t)
        val (query, platform) = when {
            fromOn != null -> {
                val app = fromOn.groupValues[2].lowercase().replace(Regex("\\s+"), " ")
                cleanQuery(fromOn.groupValues[1]) to platformAliases[app]
            }
            fromFirst != null -> {
                val app = fromFirst.groupValues[1].lowercase().replace(Regex("\\s+"), " ")
                cleanQuery(fromFirst.groupValues[2]) to platformAliases[app]
            }
            else -> {
                val match = genericPlay.find(t) ?: return null
                cleanQuery(match.groupValues[1]) to null
            }
        }
        if (query.isEmpty()) return null
        val lower = query.lowercase()
        // "play X on YouTube" is handled by YouTubeCommand and must not be taken over here.
        if (platform == null && lower.endsWith(" on youtube")) return null
        val isFavourite = lower in favouritePhrases
        return MusicRequest(
            query = if (isFavourite) "" else query,
            platform = platform,
            isFavourite = isFavourite
        )
    }

    fun matches(transcript: String): Boolean = parse(transcript) != null
}

/**
 * Opens a music search in the user's selected music app: YouTube, YouTube Music, or Spotify.
 * The reply says "searching", so Arc never claims that a song is playing without verification.
 */
class MusicCommand : Command {

    override fun matches(transcript: String): Boolean = MusicRequestParser.matches(transcript)

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val request = MusicRequestParser.parse(transcript)
            ?: return CommandResult.Handled("What should I play?")
        val repository = AssistantRepository.getInstance(context)
        val platform = request.platform ?: MusicPlatform.fromKey(repository.musicApp.value)
        val query = when {
            request.isFavourite -> repository.favouriteMusic.value.trim()
            else -> request.query
        }
        if (query.isEmpty()) {
            return CommandResult.Handled(
                "Set your favourite music in Settings, or say play and a song name."
            )
        }
        return openSearch(context, query, platform)
    }

    private fun openSearch(context: Context, query: String, platform: MusicPlatform): CommandResult {
        val pm = context.packageManager
        val installed = pm.getLaunchIntentForPackage(platform.packageName) != null
        val encoded = Uri.encode(query)

        if (installed) {
            val appUri = when (platform) {
                MusicPlatform.SPOTIFY -> "spotify:search:$encoded"
                MusicPlatform.YOUTUBE_MUSIC -> "https://music.youtube.com/search?q=$encoded"
                MusicPlatform.YOUTUBE -> "https://www.youtube.com/results?search_query=$encoded"
            }
            val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(appUri)).apply {
                setPackage(platform.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(appIntent)
                return CommandResult.Handled("Searching ${platform.label} for $query")
            } catch (e: Exception) {
                // Fall back to the web link below.
            }
        }

        val webUrl = when (platform) {
            MusicPlatform.SPOTIFY -> "https://open.spotify.com/search/$encoded"
            MusicPlatform.YOUTUBE_MUSIC -> "https://music.youtube.com/search?q=$encoded"
            MusicPlatform.YOUTUBE -> "https://www.youtube.com/results?search_query=$encoded"
        }
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(webIntent)
            if (installed) {
                CommandResult.Handled("Opening a web search for $query")
            } else {
                CommandResult.Handled("${platform.label} is not installed. Opening a web search for $query")
            }
        } catch (e: Exception) {
            CommandResult.Handled("I could not open ${platform.label} or the browser.")
        }
    }
}
