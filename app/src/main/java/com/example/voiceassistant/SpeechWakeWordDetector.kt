package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * On-device wake word detector for any name the user chooses, for example "Arc".
 * It listens with the Android speech recognizer and looks for the name in partial results.
 * The name comes from Settings. No external service or key is needed.
 */
class SpeechWakeWordDetector(
    private val context: Context,
    private val wakeNameProvider: () -> String
) : WakeWordDetector {

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var listener: (() -> Unit)? = null

    @Volatile
    private var running = false

    override fun setOnWakeWordDetectedListener(listener: () -> Unit) {
        this.listener = listener
    }

    override fun start(): Boolean {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return false
        running = true
        handler.removeCallbacksAndMessages(null)
        handler.post { startListening() }
        return true
    }

    override fun stop() {
        running = false
        handler.removeCallbacksAndMessages(null)
        releaseRecognizer()
    }

    private fun startListening() {
        if (!running) return
        releaseRecognizer()
        val r = try {
            SpeechRecognizer.createSpeechRecognizer(context)
        } catch (e: Exception) {
            scheduleRestart(500L)
            return
        }
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) = inspect(r, partialResults)
            override fun onResults(results: Bundle?) = inspect(r, results)

            override fun onError(error: Int) {
                if (!running || recognizer !== r) return
                val delayMs = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 600L else 250L
                scheduleRestart(delayMs)
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try {
            r.startListening(intent)
        } catch (e: Exception) {
            scheduleRestart(400L)
        }
    }

    private fun inspect(r: SpeechRecognizer, bundle: Bundle?) {
        if (!running || recognizer !== r) return
        val matches = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        if (matches.isEmpty()) return
        val name = wakeNameProvider()
        if (matches.any { WakeWordMatcher.matches(it, name) }) {
            stop()
            listener?.invoke()
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (!running) return
        releaseRecognizer()
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ startListening() }, delayMs)
    }

    private fun releaseRecognizer() {
        val r = recognizer ?: return
        recognizer = null
        try {
            r.cancel()
        } catch (e: Exception) {
            // Ignore.
        }
        try {
            r.destroy()
        } catch (e: Exception) {
            // Ignore.
        }
    }
}
