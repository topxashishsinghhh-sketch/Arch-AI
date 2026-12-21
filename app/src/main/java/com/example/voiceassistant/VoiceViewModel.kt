package com.example.voiceassistant

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.StateFlow

/**
 * Thin UI bridge over [AssistantEngine].
 * All conversation, speech, AI, and history logic lives in the engine.
 */
class VoiceViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AssistantRepository.getInstance(application)
    private val engine = AssistantEngine.getInstance(application)

    val uiState: StateFlow<AssistantEngine.UiState> = engine.uiState
    val messages: StateFlow<List<ChatMessage>> = engine.messages
    val statusText: StateFlow<String> = engine.statusText
    val partialAnswer: StateFlow<String> = engine.partialAnswer
    val prompt: StateFlow<AssistantEngine.Prompt> = engine.prompt

    // Settings, backed by persistent storage.
    val handsFreeEnabled = repository.handsFreeEnabled
    val followUpEnabled = repository.followUpEnabled
    val earconEnabled = repository.earconEnabled
    val sensitivity = repository.sensitivity
    val pauseWakeWhenScreenOff = repository.pauseWakeWhenScreenOff
    val historyEnabled = repository.historyEnabled
    val assistantState = repository.assistantState
    val wakeWordName = repository.wakeWordName
    val serviceIssue = repository.serviceIssue
    val settingsLockEnabled = repository.settingsLockEnabled
    val recognizerLanguage = repository.recognizerLanguage
    val speechRate = repository.speechRate
    val voiceVolume = repository.voiceVolume
    val musicApp = repository.musicApp
    val favouriteMusic = repository.favouriteMusic
    val preferredName = repository.preferredName
    val personality = repository.personality

    fun onMicPressed() {
        engine.onMicPressed()
    }

    fun wakeWordLabel(): String = engine.wakeWordLabel()

    fun setHandsFreeEnabled(enabled: Boolean, context: Context) {
        repository.setHandsFreeEnabled(enabled)
        if (enabled) {
            val intent = Intent(context, AssistantService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            // Start the floating window too, so the wake word can open it from any app.
            if (Settings.canDrawOverlays(context) && !FloatingAssistantService.isRunning) {
                val floatingIntent = Intent(context, FloatingAssistantService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(floatingIntent)
                } else {
                    context.startService(floatingIntent)
                }
            }
        } else {
            context.stopService(Intent(context, AssistantService::class.java))
            engine.stopHandsFree()
        }
    }

    fun setFollowUpEnabled(enabled: Boolean) {
        repository.setFollowUpEnabled(enabled)
    }

    fun setEarconEnabled(enabled: Boolean) {
        repository.setEarconEnabled(enabled)
    }

    fun setSensitivity(value: Float) {
        repository.setSensitivity(value)
    }

    fun setPauseWakeOnScreenOff(enabled: Boolean) {
        repository.setPauseWakeWhenScreenOff(enabled)
    }

    fun setHistoryEnabled(enabled: Boolean) {
        repository.setHistoryEnabled(enabled)
    }

    fun setApiKey(apiKey: String): Boolean {
        return repository.setApiKey(apiKey)
    }

    fun hasApiKey(): Boolean = repository.hasApiKey()

    fun clearApiKey() {
        repository.clearApiKey()
    }

    fun setWakeWordName(name: String) {
        repository.setWakeWordName(name)
    }

    fun setRecognizerLanguage(pref: String) {
        repository.setRecognizerLanguage(pref)
    }

    fun setSpeechRate(rate: Float) {
        repository.setSpeechRate(rate)
    }

    fun setVoiceVolume(volume: Float) {
        repository.setVoiceVolume(volume)
    }

    fun setMusicApp(app: String) {
        repository.setMusicApp(app)
    }

    fun setFavouriteMusic(text: String) {
        repository.setFavouriteMusic(text)
    }

    fun setPreferredName(name: String) {
        repository.setPreferredName(name)
    }

    fun setPersonality(value: String) {
        repository.setPersonality(value)
    }

    fun submitText(text: String) {
        engine.submitText(text)
    }

    fun clearConversation() {
        engine.clearConversation()
    }

    fun hasSettingsPin(): Boolean = repository.hasSettingsPin()

    fun setSettingsPin(pin: String): Boolean = repository.setSettingsPin(pin)

    fun verifySettingsPin(pin: String): Boolean = repository.verifySettingsPin(pin)

    fun clearSettingsPin() {
        repository.clearSettingsPin()
    }

    /** Marks an issue when a service that should run is not running. */
    fun checkServiceHealth(context: Context) {
        if (repository.handsFreeEnabled.value && !AssistantService.isRunning) {
            repository.setServiceIssue(ServiceIssue.STOPPED)
        }
        if (repository.floatingEnabled.value && Settings.canDrawOverlays(context) &&
            !FloatingAssistantService.isRunning
        ) {
            repository.setServiceIssue(ServiceIssue.STOPPED)
        }
    }

    /** Starts hands-free mode and the floating window again, if they are enabled. */
    fun restartServices(context: Context) {
        repository.setServiceIssue(ServiceIssue.NONE)
        if (repository.handsFreeEnabled.value) {
            val intent = Intent(context, AssistantService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
        if (repository.floatingEnabled.value && Settings.canDrawOverlays(context) &&
            !FloatingAssistantService.isRunning
        ) {
            startFloating(context)
        }
    }

    /** Stops hands-free mode, clears history, settings, and the stored API key. */
    fun deleteAllData(context: Context) {
        engine.clearAllData(context)
    }
}
