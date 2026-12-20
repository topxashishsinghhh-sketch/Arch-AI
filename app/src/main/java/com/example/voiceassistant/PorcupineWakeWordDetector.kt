package com.example.voiceassistant

import android.content.Context
import android.util.Log
import ai.picovoice.porcupine.PorcupineManager
import ai.picovoice.porcupine.PorcupineManagerCallback

/**
 * Porcupine wake word detector. It uses the custom keyword model in assets/wake_word.ppn.
 * The sensitivity comes from Settings.
 */
class PorcupineWakeWordDetector(
    private val context: Context,
    private val sensitivityProvider: () -> Float = { 0.5f }
) : WakeWordDetector {

    private var porcupineManager: PorcupineManager? = null
    private var listener: (() -> Unit)? = null

    override fun start(): Boolean {
        return try {
            val accessKey = BuildConfig.PORCUPINE_ACCESS_KEY
            if (accessKey.isBlank()) {
                Log.e(TAG, "PORCUPINE_ACCESS_KEY is not set")
                return false
            }
            stop()
            val sensitivity = sensitivityProvider().coerceIn(0.1f, 0.9f)
            val builder = PorcupineManager.Builder()
                .setAccessKey(accessKey)
                .setSensitivity(sensitivity)
            builder.setKeywordPath(CUSTOM_KEYWORD_ASSET)
            porcupineManager = builder.build(context.applicationContext, object : PorcupineManagerCallback {
                override fun invoke(keywordIndex: Int) {
                    listener?.invoke()
                }
            })
            porcupineManager?.start()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Wake word start failed", e)
            porcupineManager = null
            false
        }
    }

    override fun stop() {
        try {
            porcupineManager?.stop()
            porcupineManager?.delete()
        } catch (e: Exception) {
            Log.w(TAG, "Wake word stop failed", e)
        } finally {
            porcupineManager = null
        }
    }

    override fun setOnWakeWordDetectedListener(listener: () -> Unit) {
        this.listener = listener
    }

    companion object {
        private const val TAG = "PorcupineWakeWord"
        const val CUSTOM_KEYWORD_ASSET = "wake_word.ppn"

        /** True when the app ships a custom keyword model. */
        fun hasCustomKeyword(context: Context): Boolean {
            return try {
                context.assets.open(CUSTOM_KEYWORD_ASSET).close()
                true
            } catch (e: Exception) {
                false
            }
        }
    }
}
