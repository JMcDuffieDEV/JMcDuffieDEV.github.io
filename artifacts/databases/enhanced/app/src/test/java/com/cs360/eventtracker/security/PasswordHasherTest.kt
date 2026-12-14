package com.cs360.eventtracker.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    // published PBKDF2-HMAC-SHA256 test vectors, so these prove the hash is the
    // real algorithm and not just something that is self-consistent
    @Test fun matchesPublishedPbkdf2Vectors() {
        val salt = "salt".toByteArray()
        assertEquals(
            "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b",
            hex(PasswordHasher.hash("password", salt, 1))
        )
        assertEquals(
            "ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43",
            hex(PasswordHasher.hash("password", salt, 2))
        )
    }

    @Test fun samePasswordSaltAndRoundsGiveTheSameHash() {
        val salt = PasswordHasher.newSalt()
        assertArrayEquals(
            PasswordHasher.hash("correct horse", salt, 1000),
            PasswordHasher.hash("correct horse", salt, 1000)
        )
    }

    @Test fun differentSaltOrRoundsGiveADifferentHash() {
        val a = PasswordHasher.newSalt()
        val b = PasswordHasher.newSalt()
        assertFalse(PasswordHasher.hash("pw", a, 1000).contentEquals(PasswordHasher.hash("pw", b, 1000)))
        assertFalse(PasswordHasher.hash("pw", a, 1000).contentEquals(PasswordHasher.hash("pw", a, 1001)))
    }

    @Test fun matchesAcceptsTheRightPasswordOnly() {
        val salt = PasswordHasher.newSalt()
        val stored = PasswordHasher.hash("secret123", salt, 1000)
        assertTrue(PasswordHasher.matches("secret123", salt, 1000, stored))
        assertFalse(PasswordHasher.matches("secret124", salt, 1000, stored))
        assertFalse(PasswordHasher.matches("", salt, 1000, stored))
        // a stored value of the wrong length must be a plain "no", not an error
        assertFalse(PasswordHasher.matches("secret123", salt, 1000, stored.copyOf(5)))
        assertFalse(PasswordHasher.matches("secret123", salt, 1000, ByteArray(0)))
    }

    @Test fun saltsAreRandomAndTheRightSize() {
        val salts = (1..50).map { PasswordHasher.encode(PasswordHasher.newSalt()) }.toSet()
        assertEquals(50, salts.size)
        assertEquals(16, PasswordHasher.newSalt().size)
    }

    @Test fun encodeAndDecodeRoundTrip() {
        val bytes = PasswordHasher.newSalt()
        assertArrayEquals(bytes, PasswordHasher.decode(PasswordHasher.encode(bytes)))
    }

    @Test fun unicodePasswordsWork() {
        val salt = PasswordHasher.newSalt()
        val stored = PasswordHasher.hash("pässwörd-密码", salt, 1000)
        assertTrue(PasswordHasher.matches("pässwörd-密码", salt, 1000, stored))
        assertFalse(PasswordHasher.matches("passwörd-密码", salt, 1000, stored))
    }

    @Test fun needsRehashOnlyWhenBelowTarget() {
        assertTrue(PasswordHasher.needsRehash(PasswordHasher.LEGACY_ITERATIONS))
        assertFalse(PasswordHasher.needsRehash(PasswordHasher.CURRENT_ITERATIONS))
        assertFalse(PasswordHasher.needsRehash(PasswordHasher.CURRENT_ITERATIONS + 1))
        assertTrue(PasswordHasher.needsRehash(2000, 3000))
    }

    @Test fun currentSettingIsMuchStrongerThanTheOldOne() {
        assertEquals(10_000, PasswordHasher.LEGACY_ITERATIONS)
        assertTrue(PasswordHasher.CURRENT_ITERATIONS >= 310_000)
        assertNotEquals(PasswordHasher.LEGACY_ITERATIONS, PasswordHasher.CURRENT_ITERATIONS)
    }
}
