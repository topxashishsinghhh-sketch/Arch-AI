package com.example.voiceassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiClientTest {

    @Test
    fun parsesSimpleResponse() {
        val body = """{"candidates":[{"content":{"parts":[{"text":"Hello from Gemini"}],"role":"model"}}]}"""
        assertEquals("Hello from Gemini", parseGeminiResponse(body))
    }

    @Test
    fun joinsMultipleParts() {
        val body = """{"candidates":[{"content":{"parts":[{"text":"Part one"},{"text":"Part two"}]}}]}"""
        assertEquals("Part one Part two", parseGeminiResponse(body))
    }

    @Test
    fun handlesEscapedNewlinesAndQuotes() {
        val body = """{"candidates":[{"content":{"parts":[{"text":"Line one\nLine \"two\""}]}}]}"""
        assertEquals("Line one Line \"two\"", parseGeminiResponse(body))
    }

    @Test
    fun returnsNullWhenBlocked() {
        val body = """{"promptFeedback":{"blockReason":"SAFETY"}}"""
        assertNull(parseGeminiResponse(body))
    }

    @Test
    fun returnsNullForEmptyOrBrokenBody() {
        assertNull(parseGeminiResponse(""))
        assertNull(parseGeminiResponse("not json"))
        assertNull(parseGeminiResponse("""{"candidates":[]}"""))
    }
}
