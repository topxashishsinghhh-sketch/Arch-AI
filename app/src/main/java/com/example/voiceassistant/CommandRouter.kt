package com.example.voiceassistant

import android.content.Context

sealed class CommandResult {
    data class Handled(val spokenReply: String) : CommandResult()

    /** The action is sensitive and needs a spoken yes/no before it runs. */
    data class NeedsConfirmation(
        val question: String,
        val onConfirm: suspend () -> CommandResult
    ) : CommandResult()

    /** The command needs one more spoken answer, for example a message text or a contact choice. */
    data class NeedsInput(
        val question: String,
        val onAnswer: suspend (String) -> CommandResult
    ) : CommandResult()

    object NotACommand : CommandResult()
}

interface Command {
    fun matches(transcript: String): Boolean
    suspend fun execute(transcript: String, context: Context): CommandResult
}

enum class ConfirmationReply {
    YES, NO, UNKNOWN;

    companion object {
        private val yesWords = listOf("yes", "yeah", "yep", "sure", "go ahead", "confirm", "ok", "okay", "do it", "send it", "call it")
        private val noWords = listOf("no", "nope", "cancel", "stop", "don't", "dont", "abort", "never mind", "nevermind")

        fun parse(transcript: String?): ConfirmationReply {
            val t = transcript?.lowercase()?.trim().orEmpty()
            if (t.isEmpty()) return UNKNOWN
            if (noWords.any { containsWord(t, it) }) return NO
            if (yesWords.any { containsWord(t, it) }) return YES
            return UNKNOWN
        }

        private fun containsWord(text: String, word: String): Boolean =
            Regex("(^|\\s)${Regex.escape(word)}(\\s|$|[,.!?])").containsMatchIn(text)
    }
}

class CommandRouter(
    private val context: Context? = null
) {
    private val commands = mutableListOf<Command>()

    init {
        // Order matters: more specific commands are checked first.
        commands.add(WebSearchCommand())
        commands.add(TimeDateCommand())
        commands.add(CallCommand())
        commands.add(SmsCommand())
        commands.add(ReminderCommand())
        commands.add(AlarmTimerCommand())
        commands.add(FlashlightCommand())
        commands.add(VolumeCommand())
        commands.add(BrightnessCommand())
        commands.add(DoNotDisturbCommand())
        commands.add(ReadNotificationsCommand())
        commands.add(NavigateCommand())
        commands.add(YouTubeCommand())
        commands.add(MusicCommand())
        commands.add(SettingsCommand())
        commands.add(OpenUrlCommand())
        commands.add(OpenAppCommand())
    }

    fun match(transcript: String): Command? {
        val normalized = normalize(CommandNormalizer.normalize(clean(transcript)))
        if (normalized.isEmpty()) return null
        return commands.firstOrNull { it.matches(normalized) }
    }

    suspend fun route(transcript: String): CommandResult {
        val cleaned = CommandNormalizer.normalize(clean(transcript))
        val command = match(cleaned) ?: return CommandResult.NotACommand
        val ctx = context ?: return CommandResult.NotACommand
        return command.execute(cleaned, ctx)
    }

    fun addCommand(command: Command) {
        commands.add(0, command)
    }

    companion object {
        /** Collapses spaces and removes trailing punctuation from speech output. */
        fun clean(transcript: String): String =
            transcript.trim()
                .replace(Regex("\\s+"), " ")
                .trimEnd('.', '!', '?', ',')
                .trim()

        fun normalize(transcript: String): String =
            clean(transcript).lowercase()

        /** Words that cancel a pending question without touching the phone. */
        fun isCancelPhrase(transcript: String): Boolean {
            val t = transcript.lowercase().trim().trimEnd('.', '!', '?')
            return t == "stop" || t == "cancel" || t == "never mind" || t == "nevermind" ||
                t == "forget it" || t == "be quiet" || t == "quiet"
        }
    }
}

/** Removes a leading prefix without caring about upper/lower case. */
internal fun stripPrefixIgnoreCase(transcript: String, prefix: String): String {
    val trimmed = transcript.trim()
    return if (trimmed.startsWith(prefix, ignoreCase = true)) {
        trimmed.substring(prefix.length).trim()
    } else {
        trimmed
    }
}
