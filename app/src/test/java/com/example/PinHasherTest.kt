package com.example

import com.example.core.security.PinHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun `hash and verify succeeds for matching pin and fails for wrong pin`() {
        val pin = "194827".toCharArray()
        val hashed = PinHasher.hashPin(pin)
        assertTrue(PinHasher.verifyPin("194827".toCharArray(), hashed))
        assertFalse(PinHasher.verifyPin("194828".toCharArray(), hashed))
        assertFalse(PinHasher.verifyPin(CharArray(0), hashed))
    }

    @Test
    fun `identical pins produce distinct salts and hashes`() {
        val first = PinHasher.hashPin("654321".toCharArray())
        val second = PinHasher.hashPin("654321".toCharArray())
        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)
    }

    @Test
    fun `format validation enforces 6 to 12 digits`() {
        assertFalse(PinHasher.isValidPinFormat("12345".toCharArray()))
        assertFalse(PinHasher.isValidPinFormat("12345a".toCharArray()))
        assertTrue(PinHasher.isValidPinFormat("123456".toCharArray()))
        assertTrue(PinHasher.isValidPinFormat("123456789012".toCharArray()))
        assertFalse(PinHasher.isValidPinFormat("1234567890123".toCharArray()))
    }
}
