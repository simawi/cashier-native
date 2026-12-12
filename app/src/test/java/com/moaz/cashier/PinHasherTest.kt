package com.moaz.cashier

import com.moaz.cashier.auth.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** JVM unit tests for salted PIN hashing. */
class PinHasherTest {

    @Test
    fun hash_verifyRoundTrip() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("1234", salt)
        assertTrue(PinHasher.verify("1234", salt, hash))
        assertFalse(PinHasher.verify("1235", salt, hash))
        assertFalse(PinHasher.verify("", salt, hash))
    }

    @Test
    fun hash_samePinDifferentSaltDiffers() {
        val hash1 = PinHasher.hash("1234", PinHasher.newSalt())
        val hash2 = PinHasher.hash("1234", PinHasher.newSalt())
        assertNotEquals(hash1, hash2)
        // Hash is SHA-256 hex (64 chars), never the PIN itself.
        assertEquals(64, hash1.length)
        assertNotEquals("1234", hash1)
    }

    @Test
    fun isValidPin_lengthAndDigits() {
        assertTrue(PinHasher.isValidPin("1234"))
        assertTrue(PinHasher.isValidPin("12345678"))
        assertTrue(PinHasher.isValidPin("١٢٣٤")) // Arabic-Indic digits
        assertFalse(PinHasher.isValidPin("123"))
        assertFalse(PinHasher.isValidPin("123456789"))
        assertFalse(PinHasher.isValidPin("12a4"))
        assertFalse(PinHasher.isValidPin(""))
    }

    @Test
    fun normalizePin_arabicDigitsMatchAscii() {
        assertEquals("1234", PinHasher.normalizePin("١٢٣٤"))
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash(PinHasher.normalizePin("١٢٣٤"), salt)
        assertTrue(PinHasher.verify(PinHasher.normalizePin("1234"), salt, hash))
    }
}
