package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Opens a web address in the browser: "open example.com" or "open website wikipedia.org". */
class OpenUrlCommand : Command {

    override fun matches(transcript: String): Boolean {
        return extractUrl(transcript) != null
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val url = extractUrl(transcript)
            ?: return CommandResult.Handled("Which website should I open?")
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse(url)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            CommandResult.Handled("Opening ${url.removePrefix("https://").removePrefix("http://")}")
        } catch (e: Exception) {
            CommandResult.Handled("I could not open the browser.")
        }
    }

    companion object {
        private val urlPattern = Regex("^(https?://)?[a-z0-9\\-]+(\\.[a-z0-9\\-]+)+(/\\S*)?$", RegexOption.IGNORE_CASE)
        private val websitePrefixes = listOf("open website ", "open the website ", "open the site ", "go to ")

        /** Returns a full https URL, or null if the text is not a website request. */
        fun extractUrl(transcript: String): String? {
            val t = transcript.trim().lowercase()
            val raw = when {
                websitePrefixes.any { t.startsWith(it) } -> {
                    val prefix = websitePrefixes.first { t.startsWith(it) }
                    t.substring(prefix.length).trim()
                }
                t.startsWith("open ") -> t.removePrefix("open ").trim()
                else -> return null
            }
            if (raw.isEmpty() || raw.contains(" ")) return null
            val withScheme = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
            val host = withScheme.substringAfter("://").substringBefore("/")
            if (!urlPattern.matches(withScheme)) return null
            // Do not treat a plain app name as a URL. The host must have a dot and a known-looking ending.
            if (!host.contains(".") || host.endsWith(".")) return null
            val tld = host.substringAfterLast(".")
            if (tld.length < 2 || !tld.all { it.isLetter() }) return null
            return withScheme
        }
    }
}
