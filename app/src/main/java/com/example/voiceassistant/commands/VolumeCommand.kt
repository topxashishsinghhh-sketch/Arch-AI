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
        val lower = transcript.lowercase()
        return when {
            lower.contains("unmute") -> {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                CommandResult.Handled("Unmuted")
            }
            lower.contains("mute") -> {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                CommandResult.Handled("Muted")
            }
            lower.contains("up") || lower.contains("raise") || lower.contains("increase") -> {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                CommandResult.Handled("Volume up")
            }
            lower.contains("down") || lower.contains("lower") || lower.contains("decrease") -> {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                CommandResult.Handled("Volume down")
            }
            else -> CommandResult.Handled("Say volume up, down, or mute")
        }
    }
}
