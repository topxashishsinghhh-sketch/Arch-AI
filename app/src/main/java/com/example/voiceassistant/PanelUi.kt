package com.example.voiceassistant

/** Pure logic for what the floating panel shows, so it can be unit tested. */
object PanelUi {
    enum class Hint { MESSAGE, ANSWER, CONFIRM }

    /** Quick Yes/No buttons show only when Arc asks for confirmation. */
    fun showQuickReplies(prompt: AssistantEngine.Prompt): Boolean =
        prompt is AssistantEngine.Prompt.Confirm

    fun hintFor(prompt: AssistantEngine.Prompt): Hint = when (prompt) {
        is AssistantEngine.Prompt.Confirm -> Hint.CONFIRM
        is AssistantEngine.Prompt.Input -> Hint.ANSWER
        else -> Hint.MESSAGE
    }

    fun statusText(
        handsFreeActive: Boolean,
        handsFreeStatus: String,
        prompt: AssistantEngine.Prompt,
        state: AssistantEngine.UiState
    ): String = when {
        handsFreeActive -> handsFreeStatus
        prompt != AssistantEngine.Prompt.None -> "Waiting for your answer"
        state is AssistantEngine.UiState.LISTENING -> "Listening…"
        state is AssistantEngine.UiState.THINKING -> "Thinking…"
        state is AssistantEngine.UiState.SPEAKING -> "Speaking…"
        else -> handsFreeStatus
    }

    fun micLabel(listening: Boolean, speaking: Boolean): String =
        if (listening || speaking) "⏹" else "🎤"

    fun messageText(isUser: Boolean, text: String): String =
        if (isUser) "You: $text" else text
}
