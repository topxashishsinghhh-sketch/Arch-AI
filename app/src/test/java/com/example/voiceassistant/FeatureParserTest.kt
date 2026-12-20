package com.example.voiceassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FeatureParserTest {

    @Test
    fun parsesReminders() {
        val r = ReminderParser.parse("Remind me to call mom at 7 pm")
        assertEquals(ReminderRequest("call mom", 19, 0), r)
        val r2 = ReminderParser.parse("remind me to take medicine at 8:30 am")
        assertEquals(ReminderRequest("take medicine", 8, 30), r2)
        assertNull(ReminderParser.parse("remind me to call mom"))
        assertNull(ReminderParser.parse("set an alarm for 7 am"))
    }

    @Test
    fun reminderMovesToTomorrowIfTimePassed() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 19, 18, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val later = nextReminderTime(19, 0, now)
        val sameDay = Calendar.getInstance().apply { timeInMillis = later }
        assertEquals(19, sameDay.get(Calendar.DAY_OF_MONTH))
        assertEquals(19, sameDay.get(Calendar.HOUR_OF_DAY))

        val earlier = nextReminderTime(7, 0, now)
        val nextDay = Calendar.getInstance().apply { timeInMillis = earlier }
        assertEquals(20, nextDay.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, nextDay.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun extractsWebUrls() {
        assertEquals("https://example.com", OpenUrlCommand.extractUrl("open example.com"))
        assertEquals("https://www.google.com/search?q=cat", OpenUrlCommand.extractUrl("open www.google.com/search?q=cat"))
        assertEquals("http://test.org", OpenUrlCommand.extractUrl("go to http://test.org"))
        assertEquals("https://wikipedia.org", OpenUrlCommand.extractUrl("open website wikipedia.org"))
        assertNull(OpenUrlCommand.extractUrl("open whatsapp"))
        assertNull(OpenUrlCommand.extractUrl("open youtube"))
        assertNull(OpenUrlCommand.extractUrl("open settings"))
        assertNull(OpenUrlCommand.extractUrl("open"))
    }

    @Test
    fun picksContactsByOrdinalOrName() {
        val choices = listOf("John Smith" to "111", "John Doe" to "222", "Jane Roe" to "333")
        assertEquals("John Doe" to "222", CallCommand.pickContact("the second one", choices))
        assertEquals("John Smith" to "111", CallCommand.pickContact("first", choices))
        assertEquals("Jane Roe" to "333", CallCommand.pickContact("call Jane Roe", choices))
        assertNull(CallCommand.pickContact("nobody", choices))
    }

    @Test
    fun cancelPhrases() {
        assertTrue(CommandRouter.isCancelPhrase("Stop"))
        assertTrue(CommandRouter.isCancelPhrase("cancel"))
        assertTrue(CommandRouter.isCancelPhrase("never mind"))
        assertFalse(CommandRouter.isCancelPhrase("stop the timer"))
    }

    @Test
    fun matchesWakeWordPhrases() {
        assertTrue(WakeWordMatcher.matches("Hey Arc", "Arc"))
        assertTrue(WakeWordMatcher.matches("hey arc open youtube", "Arc"))
        assertTrue(WakeWordMatcher.matches("Arc, what time is it", "Arc"))
        assertTrue(WakeWordMatcher.matches("Hey Nova", "Nova"))
        assertFalse(WakeWordMatcher.matches("open the architecture", "Arc"))
        assertFalse(WakeWordMatcher.matches("hello there", "Arc"))
        assertEquals("Hey Arc", WakeWordMatcher.displayPhrase("Arc"))
        assertEquals("Hey Arc", WakeWordMatcher.displayPhrase("Hey Arc"))
        assertEquals("arc", WakeWordMatcher.coreName("Hey Arc"))
    }

    @Test
    fun bargeInPhrases() {
        assertEquals(BargeInAction.STOP, BargeInParser.parse("Stop"))
        assertEquals(BargeInAction.STOP, BargeInParser.parse("quiet"))
        assertEquals(BargeInAction.STOP, BargeInParser.parse("Be quiet!"))
        assertEquals(BargeInAction.REPEAT, BargeInParser.parse("Repeat that"))
        assertEquals(BargeInAction.REPEAT, BargeInParser.parse("say that again?"))
        assertEquals(BargeInAction.NONE, BargeInParser.parse("stop the timer"))
        assertEquals(BargeInAction.NONE, BargeInParser.parse("what is the weather"))
        assertEquals(BargeInAction.NONE, BargeInParser.parse(""))
    }

    @Test
    fun aiErrorMessagesAreHumanReadable() {
        assertEquals("Invalid API key. Check it in Settings.", aiErrorMessageForCode(403))
        assertTrue(aiErrorMessageForCode(429).contains("busy"))
        assertTrue(aiErrorMessageForCode(503).contains("problem"))
    }
}
