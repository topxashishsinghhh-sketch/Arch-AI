package com.example.voiceassistant

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TimeDateCommand : Command {

    private val timePattern = Regex(
        "^(what time is it.*|what('s| is) the (current )?time.*|tell me the (current )?time|say the time|current time)$"
    )
    private val datePattern = Regex(
        "^(what('s| is) (today('s)? |the )?date.*|what('s| is) today('s)? date.*|what day is it.*|what('s| is) today|tell me the (current )?date.*|what date is it.*|current date)$"
    )

    override fun matches(transcript: String): Boolean {
        val t = transcript.trim().trimEnd('?', '.', '!')
        return timePattern.matches(t) || datePattern.matches(t)
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val t = transcript.lowercase()
        return when {
            t.contains("date") || t.contains("day is it") || t.trim().trimEnd('?', '.', '!') == "what's today" || t.trim().trimEnd('?', '.', '!') == "what is today" -> {
                val date = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
                CommandResult.Handled("Today is $date")
            }
            else -> {
                val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                CommandResult.Handled("The time is $time")
            }
        }
    }
}
