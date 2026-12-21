package com.example.voiceassistant

import java.util.Locale

/** Maps the language setting to speech recognition tags and text-to-speech locales. */
object SpeechLanguage {
    const val AUTO = "auto"
    const val ENGLISH = "en"
    const val HINDI = "hi"
    const val HINGLISH = "hinglish"

    fun normalize(pref: String?): String = when (pref?.trim()?.lowercase().orEmpty()) {
        ENGLISH, "en-in", "english" -> ENGLISH
        HINDI, "hi-in", "hindi" -> HINDI
        HINGLISH, "hinglish" -> HINGLISH
        else -> AUTO
    }

    /** BCP-47 tag for Android SpeechRecognizer. Hinglish uses Indian English. */
    fun recognizerTag(pref: String?): String = when (normalize(pref)) {
        ENGLISH -> "en-IN"
        HINDI -> "hi-IN"
        HINGLISH -> "en-IN"
        else -> Locale.getDefault().toLanguageTag()
    }

    /** Locale for TextToSpeech. */
    fun ttsLocale(pref: String?): Locale = when (normalize(pref)) {
        ENGLISH -> Locale("en", "IN")
        HINDI -> Locale("hi", "IN")
        HINGLISH -> Locale("en", "IN")
        else -> Locale.getDefault()
    }

    fun label(pref: String?): String = when (normalize(pref)) {
        ENGLISH -> "English"
        HINDI -> "Hindi"
        HINGLISH -> "Hinglish"
        else -> "Auto"
    }
}
