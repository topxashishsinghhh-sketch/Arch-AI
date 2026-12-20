package com.example.voiceassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeAndPanelTest {

    private val confirmPrompt = AssistantEngine.Prompt.Confirm("Call Mom?") { CommandResult.NotACommand }
    private val inputPrompt = AssistantEngine.Prompt.Input("What should I say?") { CommandResult.NotACommand }

    // ---------- Wake word setting ----------

    @Test
    fun wakeWordNameCanBeChanged() {
        assertTrue(WakeWordMatcher.matches("Hey Nova", "Nova"))
        assertTrue(WakeWordMatcher.matches("nova, what time is it", "Nova"))
        assertTrue(WakeWordMatcher.matches("Arc", "Arc"))
        assertTrue(WakeWordMatcher.matches("Okay arc", "Arc"))
        assertFalse(WakeWordMatcher.matches("open the architecture", "Arc"))
        assertFalse(WakeWordMatcher.matches("heyarc", "Arc"))
        assertFalse(WakeWordMatcher.matches("Hey Arc", ""))
        assertEquals("Hey Nova", WakeWordMatcher.displayPhrase(" Nova "))
        assertEquals("Hey Nova", WakeWordMatcher.displayPhrase("Hey Nova"))
        assertEquals("", WakeWordMatcher.displayPhrase(""))
        assertEquals("nova", WakeWordMatcher.coreName("Hey Nova"))
    }

    @Test
    fun notificationShowsClearWakeState() {
        assertEquals(
            "Hands-free is off",
            WakeStatus.notificationText(false, AssistantState.WAKE_LISTENING, false, "Hey Arc")
        )
        assertEquals(
            "Listening for wake word \"Hey Arc\"",
            WakeStatus.notificationText(true, AssistantState.WAKE_LISTENING, false, "Hey Arc")
        )
        assertEquals(
            "Listening for your command",
            WakeStatus.notificationText(true, AssistantState.LISTENING, false, "Hey Arc")
        )
        assertEquals("Thinking", WakeStatus.notificationText(true, AssistantState.THINKING, false, "Hey Arc"))
        assertEquals("Speaking", WakeStatus.notificationText(true, AssistantState.SPEAKING, false, "Hey Arc"))
        assertEquals("Idle", WakeStatus.notificationText(true, AssistantState.IDLE, false, "Hey Arc"))
        assertTrue(
            WakeStatus.notificationText(true, AssistantState.WAKE_LISTENING, true, "Hey Arc")
                .startsWith(WakeStatus.PAUSED_SCREEN_OFF)
        )
    }

    @Test
    fun wakeErrorBackoffGrowsAndCaps() {
        assertEquals(500L, WakeBackoff.delayMs(500L, 1))
        assertEquals(1000L, WakeBackoff.delayMs(500L, 2))
        assertEquals(2000L, WakeBackoff.delayMs(500L, 3))
        assertEquals(4000L, WakeBackoff.delayMs(500L, 4))
        assertEquals(8000L, WakeBackoff.delayMs(500L, 5))
        assertEquals(8000L, WakeBackoff.delayMs(500L, 50))
        assertEquals(600L, WakeBackoff.delayMs(600L, 1))
        assertEquals(600L, WakeBackoff.delayMs(600L, 0))
    }

    // ---------- Floating panel states ----------

    @Test
    fun panelQuickRepliesShowOnlyForConfirm() {
        assertTrue(PanelUi.showQuickReplies(confirmPrompt))
        assertFalse(PanelUi.showQuickReplies(inputPrompt))
        assertFalse(PanelUi.showQuickReplies(AssistantEngine.Prompt.None))
    }

    @Test
    fun panelHintsFollowPrompt() {
        assertEquals(PanelUi.Hint.CONFIRM, PanelUi.hintFor(confirmPrompt))
        assertEquals(PanelUi.Hint.ANSWER, PanelUi.hintFor(inputPrompt))
        assertEquals(PanelUi.Hint.MESSAGE, PanelUi.hintFor(AssistantEngine.Prompt.None))
    }

    @Test
    fun panelStatusTextFollowsState() {
        val none = AssistantEngine.Prompt.None
        assertEquals("Idle", PanelUi.statusText(false, "Idle", none, AssistantEngine.UiState.IDLE))
        assertEquals("Listening…", PanelUi.statusText(false, "Idle", none, AssistantEngine.UiState.LISTENING))
        assertEquals("Thinking…", PanelUi.statusText(false, "Idle", none, AssistantEngine.UiState.THINKING))
        assertEquals("Speaking…", PanelUi.statusText(false, "Idle", none, AssistantEngine.UiState.SPEAKING))
        assertEquals(
            "Waiting for your answer",
            PanelUi.statusText(false, "Idle", confirmPrompt, AssistantEngine.UiState.IDLE)
        )
        assertEquals(
            "Listening for wake word \"Hey Arc\"",
            PanelUi.statusText(
                true,
                "Listening for wake word \"Hey Arc\"",
                none,
                AssistantEngine.UiState.IDLE
            )
        )
    }

    @Test
    fun panelMicButtonAndMessage() {
        assertEquals("🎤", PanelUi.micLabel(listening = false, speaking = false))
        assertEquals("⏹", PanelUi.micLabel(listening = true, speaking = false))
        assertEquals("⏹", PanelUi.micLabel(listening = false, speaking = true))
        assertEquals("You: hello", PanelUi.messageText(isUser = true, text = "hello"))
        assertEquals("Hi there", PanelUi.messageText(isUser = false, text = "Hi there"))
    }

    @Test
    fun quickReplyWordsAnswerConfirmation() {
        assertEquals(ConfirmationReply.YES, ConfirmationReply.parse("yes"))
        assertEquals(ConfirmationReply.NO, ConfirmationReply.parse("no"))
        assertEquals(ConfirmationReply.UNKNOWN, ConfirmationReply.parse("send a message"))
    }
}
