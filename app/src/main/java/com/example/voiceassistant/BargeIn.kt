package com.example.voiceassistant

enum class BargeInAction { NONE, STOP, REPEAT }

/** Spoken phrases that interrupt Arc while it is speaking. */
object BargeInParser {
    private val stopPhrases = listOf(
        "stop",
        "stop talking",
        "stop speaking",
        "stop it",
        "stop please",
        "please stop",
        "be quiet",
        "quiet",
        "quiet please",
        "silence",
        "shut up",
        "enough",
        "that's enough",
        "thats enough",
        "cancel"
    )

    private val repeatPhrases = listOf(
        "repeat",
        "repeat that",
        "repeat it",
        "repeat again",
        "repeat please",
        "say that again",
        "say it again",
        "say again",
        "come again",
        "what did you say",
        "can you repeat that",
        "could you repeat that",
        "can you say that again",
        "could you say that again"
    )

    /**
     * Returns what the user wants while Arc is speaking.
     * The full sentence must match, so "stop the timer" does not count as a barge-in.
     */
    fun parse(transcript: String): BargeInAction {
        val t = transcript.lowercase()
            .trim()
            .trimEnd('.', '!', '?', ',')
            .replace(Regex("\\s+"), " ")
        if (t.isEmpty()) return BargeInAction.NONE
        if (repeatPhrases.contains(t)) return BargeInAction.REPEAT
        if (stopPhrases.contains(t)) return BargeInAction.STOP
        return BargeInAction.NONE
    }
}
