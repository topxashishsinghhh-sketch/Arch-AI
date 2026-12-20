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

class AssistantRepository private constructor(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureKeyStore = SecureKeyStore(context.applicationContext)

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

    private val _historyEnabled = MutableStateFlow(prefs.getBoolean(KEY_HISTORY, false))
    val historyEnabled: StateFlow<Boolean> = _historyEnabled.asStateFlow()

    private val _wakeWordName = MutableStateFlow(
        prefs.getString(KEY_WAKE_WORD_NAME, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_WAKE_WORD_NAME
    )
    val wakeWordName: StateFlow<String> = _wakeWordName.asStateFlow()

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

    fun setHistoryEnabled(enabled: Boolean) {
        _historyEnabled.value = enabled
        prefs.edit().putBoolean(KEY_HISTORY, enabled).apply()
    }

    fun setWakeWordName(name: String) {
        val cleaned = name.trim().take(30).ifBlank { DEFAULT_WAKE_WORD_NAME }
        _wakeWordName.value = cleaned
        prefs.edit().putString(KEY_WAKE_WORD_NAME, cleaned).apply()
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

    /** AI conversation turns, saved so the assistant remembers them after a restart. */
    fun loadAiHistory(): List<ChatTurn> {
        return try {
            val raw = prefs.getString(KEY_AI_HISTORY, null) ?: return emptyList()
            Json.decodeFromString<List<ChatTurn>>(raw)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveAiHistory(turns: List<ChatTurn>) {
        try {
            prefs.edit().putString(KEY_AI_HISTORY, Json.encodeToString(turns)).apply()
        } catch (e: Exception) {
            // History is best effort.
        }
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
        _historyEnabled.value = false
        _wakeWordName.value = DEFAULT_WAKE_WORD_NAME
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
        private const val KEY_HISTORY = "history_enabled"
        private const val KEY_AI_HISTORY = "ai_history"
        private const val KEY_WAKE_WORD_NAME = "wake_word_name"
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
