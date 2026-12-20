package com.example.voiceassistant

import android.content.Context
import android.hardware.camera2.CameraManager

class FlashlightCommand : Command {

    override fun matches(transcript: String): Boolean {
        return transcript.contains("flashlight") || transcript.contains("torch")
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return try {
            val cameraId = cameraManager.cameraIdList.firstOrNull()
                ?: return CommandResult.Handled("Flashlight not available")
            val lower = transcript.lowercase()
            if (lower.contains("off")) {
                cameraManager.setTorchMode(cameraId, false)
                CommandResult.Handled("Flashlight off")
            } else if (lower.contains("on")) {
                cameraManager.setTorchMode(cameraId, true)
                CommandResult.Handled("Flashlight on")
            } else {
                CommandResult.Handled("Say flashlight on or off")
            }
        } catch (e: Exception) {
            CommandResult.Handled("Flashlight not available")
        }
    }
}
