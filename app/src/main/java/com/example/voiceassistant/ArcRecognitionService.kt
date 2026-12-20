package com.example.voiceassistant

import android.content.Intent
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * Small placeholder required by Android's voice interaction model.
 * Arc uses its own speech recognizer, so this service does not listen.
 */
class ArcRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent, listener: Callback) {
        listener.error(SpeechRecognizer.ERROR_CLIENT)
    }

    override fun onStopListening(listener: Callback) {
        // No active session to stop.
    }

    override fun onCancel(listener: Callback) {
        // No active session to cancel.
    }
}
