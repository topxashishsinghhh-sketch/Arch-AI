package com.example.voiceassistant

import android.service.voice.VoiceInteractionService

/**
 * Makes Arc show up in Android's "Digital assistant app" list.
 * When the user picks Arc as the default assistant, a long press on Home or the power button
 * starts this service.
 */
class ArcVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
    }
}
