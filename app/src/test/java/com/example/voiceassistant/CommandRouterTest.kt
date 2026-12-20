package com.example.voiceassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandRouterTest {

    private val router = CommandRouter()

    @Test
    fun opensKnownApp() {
        assertTrue(router.match("Open YouTube") is OpenAppCommand)
        assertTrue(router.match("open whatsapp") is OpenAppCommand)
    }

    @Test
    fun opensSettingsNotApp() {
        assertTrue(router.match("Open Wi-Fi settings") is SettingsCommand)
        assertTrue(router.match("open bluetooth settings") is SettingsCommand)
    }

    @Test
    fun timeAndDateQuestions() {
        assertTrue(router.match("What time is it?") is TimeDateCommand)
        assertTrue(router.match("What is today's date?") is TimeDateCommand)
        assertTrue(router.match("Tell me the time") is TimeDateCommand)
    }

    @Test
    fun generalQuestionsGoToAi() {
        assertNull(router.match("What is the best time to visit Paris?"))
        assertNull(router.match("Tell me a joke"))
        assertNull(router.match("What's the capital of France?"))
        assertNull(router.match("How do I make pasta?"))
    }

    @Test
    fun webSearch() {
        assertTrue(router.match("Search for Android tutorials") is WebSearchCommand)
        assertNull(router.match("look up something"))
    }

    @Test
    fun callAndSms() {
        assertTrue(router.match("Call 1234567890") is CallCommand)
        assertTrue(router.match("Call Mom") is CallCommand)
        assertTrue(router.match("Send a message to John") is SmsCommand)
        assertTrue(router.match("Text John saying hello") is SmsCommand)
    }

    @Test
    fun alarmAndTimer() {
        assertTrue(router.match("Set an alarm for 7 AM") is AlarmTimerCommand)
        assertTrue(router.match("Set a timer for 10 minutes") is AlarmTimerCommand)
    }

    @Test
    fun flashlightAndVolume() {
        assertTrue(router.match("Turn flashlight on") is FlashlightCommand)
        assertTrue(router.match("torch off") is FlashlightCommand)
        assertTrue(router.match("Volume up") is VolumeCommand)
        assertTrue(router.match("turn volume down") is VolumeCommand)
    }

    @Test
    fun remindersAndUrls() {
        assertTrue(router.match("Remind me to call mom at 7 pm") is ReminderCommand)
        assertTrue(router.match("what is my next alarm") is ReminderCommand)
        assertTrue(router.match("open example.com") is OpenUrlCommand)
        assertTrue(router.match("Set an alarm for 7 AM") is AlarmTimerCommand)
    }

    @Test
    fun navigateAndYouTube() {
        assertTrue(router.match("Navigate to Central Park") is NavigateCommand)
        assertEquals("Central Park", NavigateParser.parse("Navigate to Central Park"))
        assertNull(NavigateParser.parse("navigate to"))
        assertTrue(router.match("Play Arijit Singh songs on YouTube") is YouTubeCommand)
        assertEquals("Arijit Singh songs", YouTubeParser.parse("play Arijit Singh songs on YouTube"))
        assertNull(YouTubeParser.parse("play some music"))
    }

    @Test
    fun brightnessAndDoNotDisturb() {
        assertTrue(router.match("Set brightness to 50%") is BrightnessCommand)
        assertEquals(50, BrightnessParser.parsePercent("set brightness to 50%"))
        assertEquals(100, BrightnessParser.parsePercent("brightness maximum"))
        assertEquals(50, BrightnessParser.parsePercent("set brightness half"))
        assertNull(BrightnessParser.parsePercent("brightness"))
        assertTrue(router.match("Turn on do not disturb") is DoNotDisturbCommand)
        assertTrue(router.match("turn off do not disturb") is DoNotDisturbCommand)
        assertEquals(true, DoNotDisturbParser.parseEnable("Turn on do not disturb"))
        assertEquals(false, DoNotDisturbParser.parseEnable("Turn off do not disturb"))
        assertNull(DoNotDisturbParser.parseEnable("do not disturb"))
    }

    @Test
    fun readNotifications() {
        assertTrue(router.match("Read my notifications") is ReadNotificationsCommand)
        assertTrue(router.match("check my notifications") is ReadNotificationsCommand)
        assertNull(router.match("Turn off notifications"))
        assertEquals("You have no notifications.", formatNotifications(emptyList()))
        assertEquals(
            "You have 1 notification. 1. Mom: Call me",
            formatNotifications(listOf("Mom" to "Call me"))
        )
    }

    @Test
    fun unknownTextIsNotACommand() {
        assertNull(router.match("hello"))
        assertNull(router.match(""))
    }

    @Test
    fun speechPunctuationAndCaseDoNotBreakRouting() {
        assertEquals("call mom", CommandRouter.normalize("Call  Mom!"))
        assertEquals("Remind me to call mom at 7 pm", CommandRouter.clean("  Remind me to call mom at 7 pm.  "))
        assertTrue(router.match("Remind me to call mom at 7 pm.") is ReminderCommand)
        assertTrue(router.match("Turn the flashlight on.") is FlashlightCommand)
        assertTrue(router.match("Call Mom.") is CallCommand)
    }
}
