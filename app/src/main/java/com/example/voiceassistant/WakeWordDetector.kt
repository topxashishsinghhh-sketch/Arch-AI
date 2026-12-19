package com.example.voiceassistant

interface WakeWordDetector {
    /** Starts listening. Returns true when the detector started, false when it failed. */
    fun start(): Boolean
    fun stop()
    fun setOnWakeWordDetectedListener(listener: () -> Unit)
}
