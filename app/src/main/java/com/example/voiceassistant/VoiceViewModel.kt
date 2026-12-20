package com.example.voiceassistant

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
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
    val directCallingEnabled = repository.directCallingEnabled
    val handsFreeEnabled = repository.handsFreeEnabled
    val followUpEnabled = repository.followUpEnabled
    val earconEnabled = repository.earconEnabled
    val sensitivity = repository.sensitivity
    val historyEnabled = repository.historyEnabled
    val assistantState = repository.assistantState
    val wakeWordName = repository.wakeWordName

    fun onMicPressed() {
        engine.onMicPressed()
    }

    fun wakeWordLabel(): String = engine.wakeWordLabel()

    fun setDirectCalling(enabled: Boolean) {
        repository.setDirectCallingEnabled(enabled)
    }

    fun setHandsFreeEnabled(enabled: Boolean, context: Context) {
        repository.setHandsFreeEnabled(enabled)
        if (enabled) {
            val intent = Intent(context, AssistantService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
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

    /** Stops hands-free mode, clears history, settings, and the stored API key. */
    fun deleteAllData(context: Context) {
        engine.clearAllData(context)
    }
}
