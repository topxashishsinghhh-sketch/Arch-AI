package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock

object AlarmParser {

    /** Returns hour (0-23) and minute for an alarm sentence, or null if no time is found. */
    fun parseAlarmTime(transcript: String): Pair<Int, Int>? {
        val t = transcript.lowercase()
        var match = Regex("\\b(\\d{1,2})(?:[:.](\\d{2}))?\\s*(am|pm)\\b").find(t)
        if (match == null) {
            match = Regex("\\b(\\d{1,2})(?:[:.](\\d{2}))?\\s*(?:baje|bje|o'?clock)\\b").find(t)
        }
        if (match == null) {
            match = Regex("\\bfor\\s+(\\d{1,2})(?:[:.](\\d{2}))?\\b").find(t)
        }
        if (match == null) return null

        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
        val suffix = match.groupValues.getOrNull(3)?.lowercase().orEmpty()
        if (hour !in 0..23 || minute !in 0..59) return null
        if (suffix == "pm" && hour < 12) hour += 12
        if (suffix == "am" && hour == 12) hour = 0

        // Hindi and Hinglish time periods: subah = morning, shaam = evening, raat = night.
        if (suffix != "am" && suffix != "pm") {
            val morning = Regex("\\b(subah|savere|sawere|morning)\\b").containsMatchIn(t) ||
                t.contains("सुबह")
            val afternoon = Regex("\\b(dopahar|dopahair|afternoon)\\b").containsMatchIn(t) ||
                t.contains("दोपहर")
            val evening = Regex("\\b(shaam|sham|shyaam|evening)\\b").containsMatchIn(t) ||
                t.contains("शाम")
            val night = Regex("\\b(raat|raat|night)\\b").containsMatchIn(t) ||
                t.contains("रात")
            if (morning && hour == 12) hour = 0
            if ((afternoon || evening || night) && hour in 1..11) hour += 12
            if (night && hour == 12) hour = 0
        }
        return hour to minute
    }

    /** Returns the timer length in seconds, or null if no duration is found. */
    fun parseTimerSeconds(transcript: String): Int? {
        val t = transcript.lowercase()
        val hours = Regex("(\\d+)\\s*(hour|hr|hours|hrs)").find(t)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val minutes = Regex("(\\d+)\\s*(minute|min|minutes|mins)").find(t)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val seconds = Regex("(\\d+)\\s*(second|sec|seconds|secs)").find(t)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val total = hours * 3600 + minutes * 60 + seconds
        return if (total > 0) total else null
    }

    fun describeTimer(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        val parts = mutableListOf<String>()
        if (h > 0) parts.add("$h hour" + if (h == 1) "" else "s")
        if (m > 0) parts.add("$m minute" + if (m == 1) "" else "s")
        if (s > 0) parts.add("$s second" + if (s == 1) "" else "s")
        return parts.joinToString(" ")
    }

    fun describeTime(hour: Int, minute: Int): String {
        val suffix = if (hour < 12) "AM" else "PM"
        val h12 = when {
            hour % 12 == 0 -> 12
            else -> hour % 12
        }
        return String.format(java.util.Locale.US, "%d:%02d %s", h12, minute, suffix)
    }
}

class AlarmTimerCommand : Command {

    override fun matches(transcript: String): Boolean {
        return Regex("^(set|start|create|make|put on)\\b.*\\b(alarm|timer)\\b.*|\\b(alarm|timer)\\s+for\\b.*")
            .containsMatchIn(transcript)
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val t = transcript.lowercase()
        return if (t.contains("timer")) {
            val seconds = AlarmParser.parseTimerSeconds(transcript)
                ?: return CommandResult.Handled("How long should the timer be?")
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_MESSAGE, "Timer")
                putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                CommandResult.Handled("Setting a timer for ${AlarmParser.describeTimer(seconds)}")
            } catch (e: Exception) {
                CommandResult.Handled("I could not open the timer app.")
            }
        } else {
            val (hour, minute) = AlarmParser.parseAlarmTime(transcript)
                ?: return CommandResult.Handled("What time should I set the alarm for?")
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_MESSAGE, "Alarm")
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                CommandResult.Handled("Setting alarm for ${AlarmParser.describeTime(hour, minute)}")
            } catch (e: Exception) {
                CommandResult.Handled("I could not open the alarm app.")
            }
        }
    }
}
