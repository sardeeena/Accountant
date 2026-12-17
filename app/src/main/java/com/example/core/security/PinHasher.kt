package com.example.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class HashedPin(
    val saltBase64: String,
    val hashBase64: String,
)

object PinHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    const val MIN_PIN_LENGTH = 6
    const val MAX_PIN_LENGTH = 12

    fun isValidPinFormat(pin: CharArray): Boolean {
        if (pin.size !in MIN_PIN_LENGTH..MAX_PIN_LENGTH) return false
        return pin.all { it.isDigit() }
    }

    fun hashPin(pin: CharArray): HashedPin {
        require(isValidPinFormat(pin)) {
            "PIN must be $MIN_PIN_LENGTH to $MAX_PIN_LENGTH numeric digits."
        }
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val derived = deriveKey(pin, salt)
        return HashedPin(
            saltBase64 = salt.toHex(),
            hashBase64 = derived.toHex(),
        )
    }

    fun verifyPin(pin: CharArray, expected: HashedPin): Boolean {
        if (pin.isEmpty()) return false
        return try {
            val salt = expected.saltBase64.hexToBytes()
            val expectedBytes = expected.hashBase64.hexToBytes()
            val actualBytes = deriveKey(pin, salt)
            MessageDigest.isEqual(actualBytes, expectedBytes)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun deriveKey(pin: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte) }

    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0 && isNotEmpty()) { "Invalid hex string" }
        return ByteArray(length / 2) { index ->
            val high = Character.digit(this[index * 2], 16)
            val low = Character.digit(this[index * 2 + 1], 16)
            require(high >= 0 && low >= 0) { "Invalid hex character" }
            ((high shl 4) + low).toByte()
        }
    }
}
