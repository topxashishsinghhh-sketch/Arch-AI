package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.net.Uri

class WebSearchCommand : Command {

    private val prefixes = listOf("search for ", "search ", "google ")

    override fun matches(transcript: String): Boolean {
        return prefixes.any { transcript.startsWith(it) }
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val trimmed = transcript.trim()
        val prefix = prefixes.firstOrNull { trimmed.lowercase().startsWith(it) }
            ?: return CommandResult.NotACommand
        val query = trimmed.substring(prefix.length).trim()
        if (query.isEmpty()) return CommandResult.Handled("What should I search for?")
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            CommandResult.Handled("Searching for $query")
        } catch (e: Exception) {
            CommandResult.Handled("I could not open the browser.")
        }
    }
}
