package com.example.voiceassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultilingualCommandTest {

    private val router = CommandRouter()

    @Test
    fun normalizesHinglishCommands() {
        assertEquals("open YouTube", CommandNormalizer.normalize("YouTube kholo"))
        assertEquals("play IIT motivation song", CommandNormalizer.normalize("mujhe IIT motivation song sunao"))
        assertEquals("call father", CommandNormalizer.normalize("mere father ko call karo"))
        assertEquals("volume up", CommandNormalizer.normalize("volume badhao"))
        assertEquals("volume down", CommandNormalizer.normalize("volume kam karo"))
        assertEquals("turn flashlight on", CommandNormalizer.normalize("torch jalao"))
        assertEquals("turn flashlight off", CommandNormalizer.normalize("flashlight band karo"))
        assertEquals("what time is it", CommandNormalizer.normalize("time kya hai"))
        assertEquals("what is today's date", CommandNormalizer.normalize("aaj ki date kya hai"))
        assertEquals("set alarm kal subah 6 baje", CommandNormalizer.normalize("kal subah 6 baje alarm laga dena"))
        assertEquals("play my favourite music", CommandNormalizer.normalize("mere favourite song chalao"))
        assertEquals("open wifi settings", CommandNormalizer.normalize("wifi kholo"))
        assertEquals("navigate to Central Park", CommandNormalizer.normalize("Central Park ka rasta batao"))
        assertEquals("search for cricket score", CommandNormalizer.normalize("cricket score search karo"))
    }

    @Test
    fun routesHinglishCommandsToLocalActions() {
        assertTrue(router.match("YouTube kholo") is OpenAppCommand)
        assertTrue(router.match("mujhe IIT motivation song sunao") is MusicCommand)
        assertTrue(router.match("kal subah 6 baje alarm laga dena") is AlarmTimerCommand)
        assertTrue(router.match("volume badhao") is VolumeCommand)
        assertTrue(router.match("torch jalao") is FlashlightCommand)
        assertTrue(router.match("camera kholo") is OpenAppCommand)
        assertTrue(router.match("wifi kholo") is SettingsCommand)
        assertTrue(router.match("time kya hai") is TimeDateCommand)
        assertTrue(router.match("mere father ko call karo") is CallCommand)
        assertTrue(router.match("cricket score search karo") is WebSearchCommand)
    }

    @Test
    fun parsesHindiAlarmTimes() {
        assertEquals(6 to 0, AlarmParser.parseAlarmTime("kal subah 6 baje"))
        assertEquals(19 to 0, AlarmParser.parseAlarmTime("shaam 7 baje"))
        assertEquals(21 to 30, AlarmParser.parseAlarmTime("raat 9:30 baje"))
        assertEquals(14 to 0, AlarmParser.parseAlarmTime("dopahar 2 baje"))
        assertEquals(6 to 15, AlarmParser.parseAlarmTime("set alarm for 6:15"))
    }

    @Test
    fun mapsLanguageSettings() {
        assertEquals("en-IN", SpeechLanguage.recognizerTag(SpeechLanguage.ENGLISH))
        assertEquals("hi-IN", SpeechLanguage.recognizerTag(SpeechLanguage.HINDI))
        assertEquals("en-IN", SpeechLanguage.recognizerTag(SpeechLanguage.HINGLISH))
        assertEquals(SpeechLanguage.AUTO, SpeechLanguage.normalize("unknown"))
        assertEquals("hi", SpeechLanguage.ttsLocale(SpeechLanguage.HINDI).language)
    }

    @Test
    fun parsesMusicRequests() {
        val spotify = MusicRequestParser.parse("play Arijit Singh on Spotify")
        assertEquals("Arijit Singh", spotify?.query)
        assertEquals(MusicPlatform.SPOTIFY, spotify?.platform)
        assertFalse(spotify?.isFavourite == true)

        val ytMusic = MusicRequestParser.parse("play calm music on YouTube Music")
        assertEquals(MusicPlatform.YOUTUBE_MUSIC, ytMusic?.platform)

        val favourite = MusicRequestParser.parse("play my favourite music")
        assertTrue(favourite?.isFavourite == true)
        assertEquals(null, favourite?.platform)

        assertNull(MusicRequestParser.parse("open Spotify"))
        assertNull(MusicRequestParser.parse("play"))
        assertTrue(router.match("Play Arijit Singh songs on YouTube") is YouTubeCommand)
        assertTrue(router.match("play Arijit Singh on Spotify") is MusicCommand)
        assertTrue(router.match("play calm music on YouTube Music") is MusicCommand)
    }

    @Test
    fun matchesContactRelations() {
        assertEquals(listOf("father", "dad", "papa", "pita", "pitaji"), ContactRelations.aliasesFor("papa"))
        assertTrue(ContactRelations.matchesRelation("father", "papa"))
        assertTrue(ContactRelations.matchesRelation("Mother", "mummy"))
        assertTrue(ContactRelations.matchesRelation("sister", "didi"))
        assertFalse(ContactRelations.matchesRelation("friend", "father"))
        assertNull(ContactRelations.aliasesFor("Rahul"))
        assertTrue(ContactRelations.matchesRelation("Rahul", "rahul"))
    }

    @Test
    fun wakeWordMatcherAcceptsHindiScript() {
        assertTrue(WakeWordMatcher.matches("हे आर्क", "Arc"))
        assertTrue(WakeWordMatcher.matches("आर्क", "Arc"))
        assertTrue(WakeWordMatcher.matches("Hey Arc", "Arc"))
        assertFalse(WakeWordMatcher.matches("आर्किटेक्चर", "Arc"))
        assertEquals("arc", WakeWordMatcher.coreName("हे आर्क"))
    }
}
