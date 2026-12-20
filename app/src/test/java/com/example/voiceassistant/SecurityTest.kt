package com.example.voiceassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator

class SecurityTest {

    private fun key() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun chatCipherRoundTrip() {
        val key = key()
        val encrypted = ChatCipher.encrypt("Hello Arc", key)
        assertTrue(ChatCipher.isEncrypted(encrypted))
        assertFalse(encrypted.contains("Hello Arc"))
        assertEquals("Hello Arc", ChatCipher.decryptOrNull(encrypted, key))
        // A new random IV makes each stored value different.
        assertNotEquals(encrypted, ChatCipher.encrypt("Hello Arc", key))
    }

    @Test
    fun chatCipherRejectsWrongKeyAndPlainText() {
        val key = key()
        val other = key()
        val encrypted = ChatCipher.encrypt("Secret", key)
        assertNull(ChatCipher.decryptOrNull(encrypted, other))
        assertNull(ChatCipher.decryptOrNull("plain text", key))
        assertNull(ChatCipher.decryptOrNull(ChatCipher.PREFIX + "not-base64!", key))
    }

    @Test
    fun pinHashAndCheck() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("1234", salt)
        assertTrue(PinHasher.matches("1234", salt, hash))
        assertFalse(PinHasher.matches("4321", salt, hash))
        assertNotEquals(hash, PinHasher.hash("1234", PinHasher.newSalt()))
    }

    @Test
    fun pinRules() {
        assertTrue(PinHasher.isValidPin("1234"))
        assertTrue(PinHasher.isValidPin("12345678"))
        assertFalse(PinHasher.isValidPin("123"))
        assertFalse(PinHasher.isValidPin("123456789"))
        assertFalse(PinHasher.isValidPin("12ab"))
    }
}
