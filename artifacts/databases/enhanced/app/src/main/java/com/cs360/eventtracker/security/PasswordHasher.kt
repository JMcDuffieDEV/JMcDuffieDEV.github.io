package com.cs360.eventtracker.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// everything about turning a password into something safe to store. it uses no
// Android classes, so the tests can run it on a plain JVM.
//
// what was wrong before: the hash used only 10,000 PBKDF2 rounds, and the stored
// hash was compared with == on strings, which stops at the first character that
// differs (a timing leak). now the round count is higher, it is saved next to
// each hash so it can be raised again later, and the compare takes the same time
// no matter where the difference is
object PasswordHasher {

    // OWASP's 2021 minimum for PBKDF2-HMAC-SHA256 was 310,000 rounds and its
    // current advice is 600,000. i used 310,000 because i have not timed this on a
    // low-end phone yet. since each user's count is stored with their hash,
    // raising this later only means changing this one number
    const val CURRENT_ITERATIONS = 310_000

    // what every account used before this change. kept so old accounts still work
    const val LEGACY_ITERATIONS = 10_000

    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private val random = SecureRandom()

    fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { random.nextBytes(it) }

    fun hash(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword() // don't leave the password sitting in memory
        }
    }

    // MessageDigest.isEqual compares every byte even after finding a difference
    fun matches(password: String, salt: ByteArray, iterations: Int, expected: ByteArray): Boolean =
        MessageDigest.isEqual(hash(password, salt, iterations), expected)

    // true when an account was hashed with fewer rounds than we use now
    fun needsRehash(storedIterations: Int, targetIterations: Int = CURRENT_ITERATIONS): Boolean =
        storedIterations < targetIterations

    fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    fun decode(text: String): ByteArray = Base64.getDecoder().decode(text)
}
