package com.moaz.cashier.auth

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * PIN protection for manager/employee logins.
 *
 * PINs are never stored in plaintext: each user row keeps a random per-user
 * salt and SHA-256(salt + ":" + pin) as hex. Verification compares digests
 * in constant time. Pure JVM (no Android types) so it is unit-testable.
 */
object PinHasher {

    private const val SALT_BYTES = 16

    /** New random salt as lowercase hex. */
    fun newSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    /** SHA-256 hex digest of "saltHex:pin". */
    fun hash(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$saltHex:$pin".toByteArray(Charsets.UTF_8))
        return digest.toHex()
    }

    fun verify(pin: String, saltHex: String, expectedHash: String): Boolean {
        val actual = hash(pin, saltHex)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    /** A PIN is 4-8 digits (ASCII or Arabic-Indic digits are normalized). */
    fun isValidPin(pin: String): Boolean {
        val normalized = pin.map { ch ->
            when (ch) {
                in '٠'..'٩' -> '0' + (ch - '٠')
                in '۰'..'۹' -> '0' + (ch - '۰')
                else -> ch
            }
        }.joinToString("")
        return normalized.length in 4..8 && normalized.all { it.isDigit() }
    }

    /** Normalizes Arabic-Indic digits so the same PIN always hashes equally. */
    fun normalizePin(pin: String): String = pin.map { ch ->
        when (ch) {
            in '٠'..'٩' -> '0' + (ch - '٠')
            in '۰'..'۹' -> '0' + (ch - '۰')
            else -> ch
        }
    }.joinToString("")

    private fun ByteArray.toHex(): String =
        joinToString("") { byte -> "%02x".format(byte.toInt() and 0xFF) }
}
