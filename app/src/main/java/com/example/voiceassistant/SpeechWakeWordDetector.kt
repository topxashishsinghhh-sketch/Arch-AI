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
    private val wakeNameProvider: () -> String,
    private val languageTagProvider: () -> String = { "en-IN" }
) : WakeWordDetector {

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var listener: (() -> Unit)? = null

    @Volatile
    private var running = false

    // Counts non-silence errors in a row so repeated failures do not drain the battery.
    private var errorsInRow = 0

    override fun setOnWakeWordDetectedListener(listener: () -> Unit) {
        this.listener = listener
    }

    override fun start(): Boolean {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return false
        running = true
        errorsInRow = 0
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
            restartAfterFailure(500L)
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
                if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                ) {
                    // Normal silence: start listening again quickly.
                    errorsInRow = 0
                    scheduleRestart(250L)
                    return
                }
                restartAfterFailure(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 600L else 500L)
            }
        })
        val languageTag = languageTagProvider()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
        }
        try {
            r.startListening(intent)
        } catch (e: Exception) {
            restartAfterFailure(400L)
        }
    }

    private fun inspect(r: SpeechRecognizer, bundle: Bundle?) {
        if (!running || recognizer !== r) return
        val matches = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        if (matches.isEmpty()) return
        // The recognizer works again. Reset the error backoff.
        errorsInRow = 0
        val name = wakeNameProvider()
        if (matches.any { WakeWordMatcher.matches(it, name) }) {
            stop()
            listener?.invoke()
        }
    }

    /** Restarts with a growing delay so repeated errors do not keep the mic and network busy. */
    private fun restartAfterFailure(baseDelayMs: Long) {
        errorsInRow++
        scheduleRestart(WakeBackoff.delayMs(baseDelayMs, errorsInRow))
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
