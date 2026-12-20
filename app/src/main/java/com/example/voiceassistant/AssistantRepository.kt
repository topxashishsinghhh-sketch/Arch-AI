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

    private val _directCallingEnabled = MutableStateFlow(prefs.getBoolean(KEY_DIRECT_CALL, false))
    val directCallingEnabled: StateFlow<Boolean> = _directCallingEnabled.asStateFlow()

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

    fun setDirectCallingEnabled(enabled: Boolean) {
        _directCallingEnabled.value = enabled
        prefs.edit().putBoolean(KEY_DIRECT_CALL, enabled).apply()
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
        _directCallingEnabled.value = false
        _sensitivity.value = 0.5f
        _pauseWakeWhenScreenOff.value = true
        _historyEnabled.value = false
        _wakeWordName.value = DEFAULT_WAKE_WORD_NAME
        _floatingEnabled.value = false
        _settingsLockEnabled.value = false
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
        private const val KEY_DIRECT_CALL = "direct_calling"
        private const val KEY_SENSITIVITY = "wake_sensitivity"
        private const val KEY_PAUSE_WAKE_SCREEN_OFF = "pause_wake_screen_off"
        private const val KEY_HISTORY = "history_enabled"
        private const val KEY_AI_HISTORY = "ai_history"
        private const val KEY_WAKE_WORD_NAME = "wake_word_name"
        private const val KEY_FLOATING = "floating_enabled"
        private const val KEY_SETTINGS_PIN_SALT = "settings_pin_salt"
        private const val KEY_SETTINGS_PIN_HASH = "settings_pin_hash"
        const val DEFAULT_WAKE_WORD_NAME = "Arc"

        @Volatile
        private var INSTANCE: AssistantRepository? = null

        fun getInstance(context: Context): AssistantRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AssistantRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
