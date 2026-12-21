package com.example.voiceassistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

@Serializable
data class ChatTurn(val role: String, val content: String)

/** Parses the text out of a Gemini generateContent response (or one stream chunk). Returns null if there is none. */
internal fun parseGeminiResponse(responseBody: String): String? {
    return try {
        val root = Json.parseToJsonElement(responseBody).jsonObject
        val candidates = root["candidates"]?.jsonArray ?: return null
        val first = candidates.firstOrNull()?.jsonObject ?: return null
        val parts = first["content"]?.jsonObject?.get("parts")?.jsonArray ?: return null
        val text = parts.mapNotNull { part ->
            part.jsonObject["text"]?.jsonPrimitive?.contentOrNull
        }.joinToString(" ")
        text.replace(Regex("\\s+"), " ").trim().ifEmpty { null }
    } catch (e: Exception) {
        null
    }
}

/** Turns an HTTP error code into a short message that is safe to speak aloud. */
internal fun aiErrorMessageForCode(code: Int): String = when (code) {
    400, 401, 403 -> "Invalid API key. Check it in Settings."
    404 -> "This AI model is not available. Check MODEL_NAME."
    429 -> "The AI is busy right now. Please try again in a moment."
    in 500..599 -> "The AI service has a problem. Please try again later."
    else -> "The AI service returned an error."
}

internal val DEFAULT_SYSTEM_PROMPT =
    "You are Arc, a concise voice assistant on a phone. " +
        "Reply in the same language or language mix the user uses, including English, Hindi, and Hinglish. " +
        "Reply in 1-3 short sentences suitable for speaking aloud. " +
        "Do not use markdown, lists, or emoji."

class AiClient(
    private val apiKeyProvider: () -> String,
    private val modelName: String = BuildConfig.MODEL_NAME,
    private val loadHistory: () -> List<ChatTurn> = { emptyList() },
    private val saveHistory: (List<ChatTurn>) -> Unit = {},
    private val systemPromptProvider: () -> String = { DEFAULT_SYSTEM_PROMPT }
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val mediaType = "application/json; charset=utf-8".toMediaType()
    private val mutex = Mutex()
    private val sseFactory = EventSources.createFactory(client)

    // Last few turns, newest last. Gemini uses "user" and "model" roles.
    private val conversationHistory = mutableListOf<ChatTurn>()

    /**
     * Sends one user message and streams the reply.
     * [onPartial] gets the text so far each time a new chunk arrives.
     */
    suspend fun getResponse(
        userMessage: String,
        onPartial: (String) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val apiKey = apiKeyProvider().trim()
                if (apiKey.isEmpty()) {
                    return@withLock Result.failure(
                        IOException("API key not set. Add it in Settings.")
                    )
                }

                if (conversationHistory.isEmpty()) {
                    conversationHistory.addAll(loadHistory().takeLast(20))
                }

                withTimeout(45000L) {
                    val pendingHistory = (conversationHistory + ChatTurn("user", userMessage)).takeLast(20)
                    val request = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models/$modelName:streamGenerateContent?alt=sse")
                        .addHeader("x-goog-api-key", apiKey)
                        .addHeader("Content-Type", "application/json")
                        .post(buildRequestBody(pendingHistory).toRequestBody(mediaType))
                        .build()

                    val assistantMessage = streamReply(request, onPartial).getOrThrow()
                    if (assistantMessage.isBlank()) {
                        return@withTimeout Result.failure(IOException("Empty response from the AI."))
                    }

                    val updated = pendingHistory + ChatTurn("model", assistantMessage)
                    conversationHistory.clear()
                    conversationHistory.addAll(updated.takeLast(20))
                    saveHistory(conversationHistory.toList())
                    Result.success(assistantMessage)
                }
            } catch (e: TimeoutCancellationException) {
                Result.failure(IOException("The request timed out. Please try again."))
            } catch (e: IOException) {
                Result.failure(IOException(friendlyNetworkMessage(e)))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private suspend fun streamReply(request: Request, onPartial: (String) -> Unit): Result<String> {
        return suspendCancellableCoroutine { continuation ->
            val fullText = StringBuilder()
            var finished = false

            fun finish(result: Result<String>) {
                if (finished) return
                finished = true
                if (continuation.isActive) continuation.resume(result)
            }

            val listener = object : EventSourceListener() {
                override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                    val chunk = parseGeminiResponse(data) ?: return
                    if (fullText.isNotEmpty() && !fullText.endsWith(" ") && !chunk.startsWith(" ")) {
                        fullText.append(" ")
                    }
                    fullText.append(chunk)
                    onPartial(fullText.toString())
                }

                override fun onClosed(eventSource: EventSource) {
                    finish(Result.success(fullText.toString()))
                }

                override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                    if (response != null && !response.isSuccessful) {
                        finish(Result.failure(IOException(aiErrorMessageForCode(response.code))))
                    } else if (fullText.isNotEmpty()) {
                        // Stream broke after some text. Keep what we have.
                        finish(Result.success(fullText.toString()))
                    } else {
                        finish(Result.failure(IOException(friendlyNetworkMessage(t))))
                    }
                }
            }

            val source = sseFactory.newEventSource(request, listener)
            continuation.invokeOnCancellation {
                source.cancel()
            }
        }
    }

    private fun friendlyNetworkMessage(t: Throwable?): String = when (t) {
        null -> "Network error. Please check your internet connection."
        else -> {
            val detail = t.message?.lowercase().orEmpty()
            when {
                detail.contains("unable to resolve host") || detail.contains("failed to connect") ->
                    "No internet connection."
                detail.contains("timeout") || detail.contains("timed out") ->
                    "The request timed out. Please try again."
                else -> "Network error. Please check your internet connection."
            }
        }
    }

    private fun buildRequestBody(history: List<ChatTurn>): String {
        val request = buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", systemPromptProvider()) })
                }
            }
            put("contents", buildJsonArray {
                history.forEach { turn ->
                    add(buildJsonObject {
                        put("role", if (turn.role == "user") "user" else "model")
                        putJsonArray("parts") {
                            add(buildJsonObject { put("text", turn.content) })
                        }
                    })
                }
            })
        }
        return request.toString()
    }

    fun clearHistory() {
        conversationHistory.clear()
        saveHistory(emptyList())
    }
}
