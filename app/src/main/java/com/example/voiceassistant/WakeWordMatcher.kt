package com.example.voiceassistant

/** Matches spoken wake phrases such as "Hey Arc" or "Arc" for any chosen name. */
object WakeWordMatcher {
    private val politePrefix = Regex("^(hey|hi|ok|okay|hello)\\s+")

    private fun normalize(text: String): String =
        text.lowercase()
            // Common Hindi recognizer spellings of the default wake name.
            .replace("आर्क", "arc")
            .replace("नोवा", "nova")
            .replace("हे ", "hey ")
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Removes a leading "hey" and returns the core name in lower case. */
    fun coreName(name: String): String =
        normalize(name).replace(politePrefix, "").trim()

    /** Phrase to show in the UI, for example "Hey Arc". */
    fun displayPhrase(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return ""
        val withSpace = trimmed.lowercase() + " "
        return if (politePrefix.containsMatchIn(withSpace)) trimmed else "Hey $trimmed"
    }

    /** True when the transcript contains the wake name as a whole word, with or without "hey". */
    fun matches(transcript: String, name: String): Boolean {
        val base = coreName(name)
        if (base.isEmpty()) return false
        val text = normalize(transcript)
        return Regex("(^|\\s)${Regex.escape(base)}($|\\s)").containsMatchIn(text)
    }
}
