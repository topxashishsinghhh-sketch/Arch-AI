package com.example.voiceassistant

import android.content.Context
import android.media.AudioManager

class VolumeCommand : Command {

    override fun matches(transcript: String): Boolean {
        return transcript.contains("volume") ||
            transcript == "mute" || transcript == "unmute" ||
            transcript.startsWith("mute ") || transcript.startsWith("unmute ")
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return when {
            transcript.contains("unmute") -> {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                CommandResult.Handled("Unmuted")
            }
            transcript.contains("mute") -> {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                CommandResult.Handled("Muted")
            }
            transcript.contains("up") || transcript.contains("raise") || transcript.contains("increase") -> {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                CommandResult.Handled("Volume up")
            }
            transcript.contains("down") || transcript.contains("lower") || transcript.contains("decrease") -> {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                CommandResult.Handled("Volume down")
            }
            else -> CommandResult.Handled("Say volume up, down, or mute")
        }
    }
}
