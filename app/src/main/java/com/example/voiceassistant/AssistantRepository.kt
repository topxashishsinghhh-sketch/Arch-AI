package com.example.voiceassistant

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class AssistantState {
    IDLE,
    WAKE_LISTENING,
    LISTENING,
    THINKING,
    SPEAKING
}

/** Tells the UI when the phone stopped a service that should be running. */
enum class ServiceIssue {
    NONE,
    STOPPED,
    REBOOT_FAILED
}

class AssistantRepository private constructor(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureKeyStore = SecureKeyStore(context.applicationContext)
    private val chatCrypto = ChatCrypto(context.applicationContext)

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _statusText = MutableStateFlow("Idle")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val _handsFreeEnabled = MutableStateFlow(prefs.getBoolean(KEY_HANDS_FREE, false))
    val handsFreeEnabled: StateFlow<Boolean> = _handsFreeEnabled.asStateFlow()

    private val _followUpEnabled = MutableStateFlow(prefs.getBoolean(KEY_FOLLOW_UP, false))
    val followUpEnabled: StateFlow<Boolean> = _followUpEnabled.asStateFlow()

    private val _earconEnabled = MutableStateFlow(prefs.getBoolean(KEY_EARCON, true))
    val earconEnabled: StateFlow<Boolean> = _earconEnabled.asStateFlow()

    private val _sensitivity = MutableStateFlow(prefs.getFloat(KEY_SENSITIVITY, 0.5f))
    val sensitivity: StateFlow<Float> = _sensitivity.asStateFlow()

    private val _pauseWakeWhenScreenOff = MutableStateFlow(prefs.getBoolean(KEY_PAUSE_WAKE_SCREEN_OFF, true))
    val pauseWakeWhenScreenOff: StateFlow<Boolean> = _pauseWakeWhenScreenOff.asStateFlow()

    private val _historyEnabled = MutableStateFlow(prefs.getBoolean(KEY_HISTORY, false))
    val historyEnabled: StateFlow<Boolean> = _historyEnabled.asStateFlow()

    private val _wakeWordName = MutableStateFlow(
        prefs.getString(KEY_WAKE_WORD_NAME, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_WAKE_WORD_NAME
    )
    val wakeWordName: StateFlow<String> = _wakeWordName.asStateFlow()

    private val _floatingEnabled = MutableStateFlow(prefs.getBoolean(KEY_FLOATING, false))
    val floatingEnabled: StateFlow<Boolean> = _floatingEnabled.asStateFlow()

    private val _serviceIssue = MutableStateFlow(ServiceIssue.NONE)
    val serviceIssue: StateFlow<ServiceIssue> = _serviceIssue.asStateFlow()

    private val _settingsLockEnabled = MutableStateFlow(prefs.getString(KEY_SETTINGS_PIN_HASH, null) != null)
    val settingsLockEnabled: StateFlow<Boolean> = _settingsLockEnabled.asStateFlow()

    private val _recognizerLanguage = MutableStateFlow(
        SpeechLanguage.normalize(prefs.getString(KEY_LANGUAGE, SpeechLanguage.AUTO))
    )
    val recognizerLanguage: StateFlow<String> = _recognizerLanguage.asStateFlow()

    private val _speechRate = MutableStateFlow(prefs.getFloat(KEY_SPEECH_RATE, 1.0f))
    val speechRate: StateFlow<Float> = _speechRate.asStateFlow()

    private val _voiceVolume = MutableStateFlow(prefs.getFloat(KEY_VOICE_VOLUME, 1.0f))
    val voiceVolume: StateFlow<Float> = _voiceVolume.asStateFlow()

    private val _musicApp = MutableStateFlow(prefs.getString(KEY_MUSIC_APP, MUSIC_YOUTUBE) ?: MUSIC_YOUTUBE)
    val musicApp: StateFlow<String> = _musicApp.asStateFlow()

    private val _favouriteMusic = MutableStateFlow(prefs.getString(KEY_FAVOURITE_MUSIC, "") ?: "")
    val favouriteMusic: StateFlow<String> = _favouriteMusic.asStateFlow()

    private val _preferredName = MutableStateFlow(prefs.getString(KEY_PREFERRED_NAME, "") ?: "")
    val preferredName: StateFlow<String> = _preferredName.asStateFlow()

    private val _personality = MutableStateFlow(prefs.getString(KEY_PERSONALITY, PERSONALITY_FRIENDLY) ?: PERSONALITY_FRIENDLY)
    val personality: StateFlow<String> = _personality.asStateFlow()

    private val toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 100)

    fun setState(state: AssistantState) {
        _assistantState.value = state
    }

    fun setStatusText(text: String) {
        _statusText.value = text
    }

    fun setHandsFreeEnabled(enabled: Boolean) {
        _handsFreeEnabled.value = enabled
        prefs.edit().putBoolean(KEY_HANDS_FREE, enabled).apply()
    }

    fun setFollowUpEnabled(enabled: Boolean) {
        _followUpEnabled.value = enabled
        prefs.edit().putBoolean(KEY_FOLLOW_UP, enabled).apply()
    }

    fun setEarconEnabled(enabled: Boolean) {
        _earconEnabled.value = enabled
        prefs.edit().putBoolean(KEY_EARCON, enabled).apply()
    }

    fun setSensitivity(value: Float) {
        val clamped = value.coerceIn(0.1f, 0.9f)
        _sensitivity.value = clamped
        prefs.edit().putFloat(KEY_SENSITIVITY, clamped).apply()
    }

    fun setPauseWakeWhenScreenOff(enabled: Boolean) {
        _pauseWakeWhenScreenOff.value = enabled
        prefs.edit().putBoolean(KEY_PAUSE_WAKE_SCREEN_OFF, enabled).apply()
    }

    fun setHistoryEnabled(enabled: Boolean) {
        _historyEnabled.value = enabled
        prefs.edit().putBoolean(KEY_HISTORY, enabled).apply()
    }

    fun setWakeWordName(name: String) {
        val cleaned = name.trim().take(30).ifBlank { DEFAULT_WAKE_WORD_NAME }
        _wakeWordName.value = cleaned
        prefs.edit().putString(KEY_WAKE_WORD_NAME, cleaned).apply()
    }

    fun setFloatingEnabled(enabled: Boolean) {
        _floatingEnabled.value = enabled
        prefs.edit().putBoolean(KEY_FLOATING, enabled).apply()
    }

    fun setServiceIssue(issue: ServiceIssue) {
        _serviceIssue.value = issue
    }

    fun setRecognizerLanguage(pref: String) {
        val value = SpeechLanguage.normalize(pref)
        _recognizerLanguage.value = value
        prefs.edit().putString(KEY_LANGUAGE, value).apply()
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 1.6f)
        _speechRate.value = clamped
        prefs.edit().putFloat(KEY_SPEECH_RATE, clamped).apply()
    }

    fun setVoiceVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _voiceVolume.value = clamped
        prefs.edit().putFloat(KEY_VOICE_VOLUME, clamped).apply()
    }

    fun setMusicApp(app: String) {
        val value = when (app) {
            MusicPlatform.SPOTIFY.key -> MusicPlatform.SPOTIFY.key
            MusicPlatform.YOUTUBE_MUSIC.key -> MusicPlatform.YOUTUBE_MUSIC.key
            else -> MUSIC_YOUTUBE
        }
        _musicApp.value = value
        prefs.edit().putString(KEY_MUSIC_APP, value).apply()
    }

    fun setFavouriteMusic(text: String) {
        val cleaned = text.trim().take(120)
        _favouriteMusic.value = cleaned
        prefs.edit().putString(KEY_FAVOURITE_MUSIC, cleaned).apply()
    }

    fun setPreferredName(name: String) {
        val cleaned = name.trim().take(40)
        _preferredName.value = cleaned
        prefs.edit().putString(KEY_PREFERRED_NAME, cleaned).apply()
    }

    fun setPersonality(value: String) {
        val cleaned = when (value) {
            PERSONALITY_BRIEF, PERSONALITY_PLAYFUL -> value
            else -> PERSONALITY_FRIENDLY
        }
        _personality.value = cleaned
        prefs.edit().putString(KEY_PERSONALITY, cleaned).apply()
    }

    /** Prompt for the AI conversation, built from the user's saved preferences. */
    fun buildSystemPrompt(): String {
        val name = _preferredName.value.trim()
        val style = when (_personality.value) {
            PERSONALITY_BRIEF -> "Be very brief."
            PERSONALITY_PLAYFUL -> "Be warm and a little playful."
            else -> "Be friendly and helpful."
        }
        val address = if (name.isNotEmpty()) "The user's name is $name. " else ""
        return "You are Arc, a personal voice assistant on a phone. $address$style " +
            "Reply in the same language or language mix the user uses, including English, Hindi, and Hinglish. " +
            "Keep replies to 1-3 short sentences that sound natural when spoken aloud. " +
            "Do not use markdown, lists, or emoji. " +
            "If the user asks for a phone action you cannot do, say so clearly."
    }

    fun onboardingDone(): Boolean = prefs.getBoolean(KEY_ONBOARDING, false)

    fun markOnboardingDone() {
        prefs.edit().putBoolean(KEY_ONBOARDING, true).apply()
    }

    fun getApiKey(): String = secureKeyStore.load()

    fun setApiKey(apiKey: String): Boolean {
        return secureKeyStore.save(apiKey)
    }

    fun hasApiKey(): Boolean = secureKeyStore.load().isNotBlank()

    /** AI conversation turns, saved so the assistant remembers them after a restart. Stored encrypted. */
    fun loadAiHistory(): List<ChatTurn> {
        return try {
            val raw = prefs.getString(KEY_AI_HISTORY, null) ?: return emptyList()
            val json = chatCrypto.decryptOrNull(raw)
            if (json != null) {
                Json.decodeFromString<List<ChatTurn>>(json)
            } else if (!ChatCipher.isEncrypted(raw)) {
                // Old plain-text history from before encryption: read it, then save it encrypted.
                val turns = Json.decodeFromString<List<ChatTurn>>(raw)
                saveAiHistory(turns)
                turns
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveAiHistory(turns: List<ChatTurn>) {
        try {
            val encrypted = chatCrypto.encrypt(Json.encodeToString(turns))
            prefs.edit().putString(KEY_AI_HISTORY, encrypted).apply()
        } catch (e: Exception) {
            // History is best effort. Do not save plain text when encryption fails.
        }
    }

    // ---------- Settings lock ----------

    fun hasSettingsPin(): Boolean = prefs.getString(KEY_SETTINGS_PIN_HASH, null) != null

    /** Saves a new Settings PIN. Returns false when the PIN is not 4 to 8 digits. */
    fun setSettingsPin(pin: String): Boolean {
        if (!PinHasher.isValidPin(pin)) return false
        return try {
            val salt = PinHasher.newSalt()
            val hash = PinHasher.hash(pin, salt)
            val saved = prefs.edit()
                .putString(KEY_SETTINGS_PIN_SALT, salt)
                .putString(KEY_SETTINGS_PIN_HASH, hash)
                .commit()
            if (saved) _settingsLockEnabled.value = true
            saved
        } catch (e: Exception) {
            false
        }
    }

    fun verifySettingsPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_SETTINGS_PIN_SALT, null) ?: return false
        val hash = prefs.getString(KEY_SETTINGS_PIN_HASH, null) ?: return false
        return try {
            PinHasher.matches(pin, salt, hash)
        } catch (e: Exception) {
            false
        }
    }

    fun clearSettingsPin() {
        prefs.edit()
            .remove(KEY_SETTINGS_PIN_SALT)
            .remove(KEY_SETTINGS_PIN_HASH)
            .apply()
        _settingsLockEnabled.value = false
    }

    fun playEarcon() {
        if (_earconEnabled.value) {
            try {
                toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 200)
            } catch (e: Exception) {
                // Ignore audio failures.
            }
        }
    }

    /** Removes the stored API key but keeps other settings. */
    fun clearApiKey() {
        secureKeyStore.clear()
    }

    /** Clears conversations, settings, and the stored API key. */
    fun resetAllData() {
        prefs.edit().clear().putBoolean(KEY_ONBOARDING, true).apply()
        _handsFreeEnabled.value = false
        _followUpEnabled.value = false
        _earconEnabled.value = true
        _sensitivity.value = 0.5f
        _pauseWakeWhenScreenOff.value = true
        _historyEnabled.value = false
        _wakeWordName.value = DEFAULT_WAKE_WORD_NAME
        _floatingEnabled.value = false
        _settingsLockEnabled.value = false
        _recognizerLanguage.value = SpeechLanguage.AUTO
        _speechRate.value = 1.0f
        _voiceVolume.value = 1.0f
        _musicApp.value = MUSIC_YOUTUBE
        _favouriteMusic.value = ""
        _preferredName.value = ""
        _personality.value = PERSONALITY_FRIENDLY
        _serviceIssue.value = ServiceIssue.NONE
        _assistantState.value = AssistantState.IDLE
        _statusText.value = "Idle"
        secureKeyStore.clear()
    }

    companion object {
        private const val PREFS_NAME = "app_prefs"
        private const val KEY_ONBOARDING = "onboarding_done"
        private const val KEY_HANDS_FREE = "hands_free"
        private const val KEY_FOLLOW_UP = "follow_up"
        private const val KEY_EARCON = "earcon"
        private const val KEY_SENSITIVITY = "wake_sensitivity"
        private const val KEY_PAUSE_WAKE_SCREEN_OFF = "pause_wake_screen_off"
        private const val KEY_HISTORY = "history_enabled"
        private const val KEY_AI_HISTORY = "ai_history"
        private const val KEY_WAKE_WORD_NAME = "wake_word_name"
        private const val KEY_FLOATING = "floating_enabled"
        private const val KEY_SETTINGS_PIN_SALT = "settings_pin_salt"
        private const val KEY_SETTINGS_PIN_HASH = "settings_pin_hash"
        private const val KEY_LANGUAGE = "speech_language"
        private const val KEY_SPEECH_RATE = "speech_rate"
        private const val KEY_VOICE_VOLUME = "voice_volume"
        private const val KEY_MUSIC_APP = "music_app"
        private const val KEY_FAVOURITE_MUSIC = "favourite_music"
        private const val KEY_PREFERRED_NAME = "preferred_name"
        private const val KEY_PERSONALITY = "personality"
        const val DEFAULT_WAKE_WORD_NAME = "Arc"
        const val MUSIC_YOUTUBE = "youtube"
        const val PERSONALITY_FRIENDLY = "friendly"
        const val PERSONALITY_BRIEF = "brief"
        const val PERSONALITY_PLAYFUL = "playful"

        @Volatile
        private var INSTANCE: AssistantRepository? = null

        fun getInstance(context: Context): AssistantRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AssistantRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
