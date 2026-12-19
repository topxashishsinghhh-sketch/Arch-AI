package com.example.voiceassistant

import android.content.Context
import android.util.Log

/** No-op detector used when the Porcupine access key is missing. */
class FakeWakeWordDetector(private val context: Context) : WakeWordDetector {
    private var listener: (() -> Unit)? = null

    override fun start(): Boolean {
        Log.d("FakeWakeWordDetector", "Started (debug mode)")
        return true
    }

    override fun stop() {
        Log.d("FakeWakeWordDetector", "Stopped")
    }

    override fun setOnWakeWordDetectedListener(listener: () -> Unit) {
        this.listener = listener
    }

    fun triggerWakeWord() {
        listener?.invoke()
    }
}
