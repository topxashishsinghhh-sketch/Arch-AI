package com.example.voiceassistant

/** Clear wake-state text for the notification and status lines. */
object WakeStatus {
    const val PAUSED_SCREEN_OFF = "Paused - screen is off"

    fun notificationText(
        handsFreeEnabled: Boolean,
        state: AssistantState,
        screenPaused: Boolean,
        wakeLabel: String
    ): String = when {
        !handsFreeEnabled -> "Hands-free is off"
        screenPaused -> "Paused - screen is off. Turn on the screen to use the wake word."
        state == AssistantState.WAKE_LISTENING -> "Listening for wake word \"$wakeLabel\""
        state == AssistantState.LISTENING -> "Listening for your command"
        state == AssistantState.THINKING -> "Thinking"
        state == AssistantState.SPEAKING -> "Speaking"
        else -> "Idle"
    }
}

/** Delay before the wake detector retries after an error. The delay grows on repeated errors. */
object WakeBackoff {
    const val MAX_DELAY_MS = 8_000L

    fun delayMs(baseDelayMs: Long, errorsInRow: Int): Long {
        val shift = (errorsInRow.coerceAtLeast(1) - 1).coerceIn(0, 4)
        return (baseDelayMs shl shift).coerceAtMost(MAX_DELAY_MS)
    }
}
