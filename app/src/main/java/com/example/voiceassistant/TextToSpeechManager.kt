package com.example.voiceassistant

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class TextToSpeechManager(context: Context) {

    private val audioFocus = AudioFocusManager(context)
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking

    private val completions = ConcurrentHashMap<String, (Boolean) -> Unit>()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        audioFocus.abandonFocus()
                        utteranceId?.let { completions.remove(it)?.invoke(true) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        audioFocus.abandonFocus()
                        utteranceId?.let { completions.remove(it)?.invoke(false) }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                        audioFocus.abandonFocus()
                        utteranceId?.let { completions.remove(it)?.invoke(false) }
                    }
                })
                ready = true
            }
        }
    }

    private suspend fun awaitReady(timeoutMs: Long = 4000): Boolean {
        if (ready) return true
        return withTimeoutOrNull(timeoutMs) {
            while (!ready) delay(50)
            true
        } ?: ready
    }

    /** Speaks without waiting. Used by the push-to-talk screen. */
    fun speak(text: String) {
        if (text.isBlank()) return
        val engine = tts ?: return
        audioFocus.requestFocus()
        val utteranceId = UUID.randomUUID().toString()
        val queued = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (queued == TextToSpeech.ERROR) audioFocus.abandonFocus()
    }

    /** Speaks and suspends until the engine finishes or the timeout hits. Returns true on success. */
    suspend fun speakAndWait(text: String, timeoutMs: Long = 60000): Boolean {
        if (text.isBlank()) return true
        if (!awaitReady()) return false
        val engine = tts ?: return false
        audioFocus.requestFocus()
        val utteranceId = UUID.randomUUID().toString()
        val ok = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                completions[utteranceId] = { finished ->
                    if (continuation.isActive) continuation.resume(finished)
                }
                continuation.invokeOnCancellation {
                    completions.remove(utteranceId)
                    engine.stop()
                    audioFocus.abandonFocus()
                }
                val queued = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                if (queued == TextToSpeech.ERROR) {
                    completions.remove(utteranceId)
                    if (continuation.isActive) continuation.resume(false)
                }
            }
        } ?: false
        audioFocus.abandonFocus()
        return ok
    }

    fun stop() {
        tts?.stop()
        audioFocus.abandonFocus()
        _isSpeaking.value = false
        val pending = completions.values.toList()
        completions.clear()
        pending.forEach { it(false) }
    }

    fun release() {
        stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
