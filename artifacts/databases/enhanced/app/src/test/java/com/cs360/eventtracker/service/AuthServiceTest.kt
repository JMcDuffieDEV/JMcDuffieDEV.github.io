package com.cs360.eventtracker.service

import com.cs360.eventtracker.security.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// an in-memory stand-in for the users table. usernames are compared without
// regard to case, like the real column (COLLATE NOCASE)
private class FakeUserStore : UserStore {
    val users = mutableMapOf<String, UserRecord>()
    var replacePasswordCalls = 0
    private var nextId = 1L

    override fun findByUsername(username: String): UserRecord? = users[username.lowercase()]

    override fun insert(username: String, salt: String, passwordHash: String, iterations: Int): Long? {
        if (users.containsKey(username.lowercase())) return null
        val id = nextId++
        users[username.lowercase()] = UserRecord(id, passwordHash, salt, iterations, 0, 0L)
        return id
    }

    override fun recordFailure(userId: Long, failedAttempts: Int, lockedUntil: Long) = change(userId) {
        it.copy(failedAttempts = failedAttempts, lockedUntil = lockedUntil)
    }

    override fun recordSuccess(userId: Long) = change(userId) {
        it.copy(failedAttempts = 0, lockedUntil = 0L)
    }

    override fun replacePassword(userId: Long, salt: String, passwordHash: String, iterations: Int) {
        replacePasswordCalls++
        change(userId) { it.copy(salt = salt, passwordHash = passwordHash, iterations = iterations) }
    }

    fun get(username: String) = users.getValue(username.lowercase())

    private fun change(userId: Long, f: (UserRecord) -> UserRecord) {
        val entry = users.entries.first { it.value.id == userId }
        entry.setValue(f(entry.value))
    }
}

class AuthServiceTest {

    // small round count so the tests run fast. the real setting is covered by
    // PasswordHasherTest
    private val rounds = 1000
    private var now = 1_000_000L
    private val store = FakeUserStore()
    private val auth = AuthService(store, { now }, rounds)

    private fun registerAlice() = auth.register("alice", "password123") as RegisterResult.Created

    private fun failLogins(count: Int) {
        repeat(count) { assertEquals(AuthResult.InvalidCredentials, auth.authenticate("alice", "wrong-password")) }
    }

    // ---- registering ----------------------------------------------------

    @Test fun newAccountIsSavedWithAHashAndNeverThePassword() {
        registerAlice()
        val saved = store.get("alice")
        assertNotEquals("password123", saved.passwordHash)
        assertFalse(saved.passwordHash.contains("password123"))
        assertFalse(saved.salt.isEmpty())
        assertEquals(rounds, saved.iterations)
    }

    @Test fun twoAccountsWithTheSamePasswordGetDifferentHashes() {
        auth.register("alice", "password123")
        auth.register("bob", "password123")
        assertNotEquals(store.get("alice").passwordHash, store.get("bob").passwordHash)
        assertNotEquals(store.get("alice").salt, store.get("bob").salt)
    }

    @Test fun usernameTakenIgnoresCaseAndSpaces() {
        registerAlice()
        assertEquals(RegisterResult.UsernameTaken, auth.register("ALICE", "password123"))
        assertEquals(RegisterResult.UsernameTaken, auth.register("  alice  ", "password123"))
    }

    @Test fun badUsernamesAreRejected() {
        assertEquals(RegisterResult.InvalidUsername, auth.register("", "password123"))
        assertEquals(RegisterResult.InvalidUsername, auth.register("   ", "password123"))
        val tooLong = "a".repeat(AuthService.MAX_USERNAME_LENGTH + 1)
        assertEquals(RegisterResult.InvalidUsername, auth.register(tooLong, "password123"))
        assertTrue(auth.register("a".repeat(AuthService.MAX_USERNAME_LENGTH), "password123") is RegisterResult.Created)
    }

    @Test fun passwordLengthLimitsAreEnforced() {
        assertEquals(RegisterResult.PasswordTooShort(8), auth.register("alice", "1234567"))
        assertTrue(auth.register("alice", "12345678") is RegisterResult.Created)
        val tooLong = "x".repeat(AuthService.MAX_PASSWORD_LENGTH + 1)
        assertEquals(RegisterResult.PasswordTooLong(128), auth.register("bob", tooLong))
        assertTrue(store.users.size == 1)
    }

    // ---- logging in -----------------------------------------------------

    @Test fun rightPasswordLogsIn() {
        val id = registerAlice().userId
        assertEquals(AuthResult.Success(id), auth.authenticate("alice", "password123"))
        assertEquals(AuthResult.Success(id), auth.authenticate("  ALICE ", "password123"))
    }

    @Test fun wrongPasswordAndUnknownUserGetTheSameAnswer() {
        registerAlice()
        assertEquals(AuthResult.InvalidCredentials, auth.authenticate("alice", "password124"))
        assertEquals(AuthResult.InvalidCredentials, auth.authenticate("nobody", "password123"))
        assertTrue(store.users.size == 1) // a wrong username does not create or change anything
    }

    @Test fun hugePasswordIsRefusedWithoutCountingAsAFailure() {
        registerAlice()
        val huge = "x".repeat(AuthService.MAX_PASSWORD_LENGTH + 1)
        assertEquals(AuthResult.InvalidCredentials, auth.authenticate("alice", huge))
        assertEquals(0, store.get("alice").failedAttempts)
    }

    @Test fun damagedSavedHashIsAFailedLoginNotACrash() {
        registerAlice()
        store.users["alice"] = store.get("alice").copy(passwordHash = "not base64 !!!")
        assertEquals(AuthResult.InvalidCredentials, auth.authenticate("alice", "password123"))
    }

    // ---- lock-out -------------------------------------------------------

    @Test fun fiveWrongPasswordsLockTheAccount() {
        registerAlice()
        failLogins(4)
        assertEquals(0L, store.get("alice").lockedUntil)       // still not locked
        failLogins(1)                                           // the 5th
        assertEquals(now + 30_000, store.get("alice").lockedUntil)
        assertEquals(5, store.get("alice").failedAttempts)
    }

    @Test fun lockedAccountRefusesEvenTheCorrectPassword() {
        registerAlice()
        failLogins(5)
        assertEquals(AuthResult.LockedOut(30), auth.authenticate("alice", "password123"))
        now += 10_000
        assertEquals(AuthResult.LockedOut(20), auth.authenticate("alice", "password123"))
    }

    @Test fun guessesWhileLockedDoNotMakeTheLockLonger() {
        registerAlice()
        failLogins(5)
        val lockedUntil = store.get("alice").lockedUntil
        repeat(10) { auth.authenticate("alice", "another-guess") }
        assertEquals(5, store.get("alice").failedAttempts)
        assertEquals(lockedUntil, store.get("alice").lockedUntil)
    }

    @Test fun correctPasswordWorksAgainOnceTheLockExpires() {
        val id = registerAlice().userId
        failLogins(5)
        now += 30_000
        assertEquals(AuthResult.Success(id), auth.authenticate("alice", "password123"))
        assertEquals(0, store.get("alice").failedAttempts)
        assertEquals(0L, store.get("alice").lockedUntil)
    }

    @Test fun nextFailureAfterALockIsLockedForLonger() {
        registerAlice()
        failLogins(5)
        now += 30_000
        failLogins(1)                                           // 6th wrong password
        assertEquals(now + 60_000, store.get("alice").lockedUntil)
    }

    @Test fun successBeforeTheLimitResetsTheCounter() {
        registerAlice()
        failLogins(3)
        assertEquals(3, store.get("alice").failedAttempts)
        assertTrue(auth.authenticate("alice", "password123") is AuthResult.Success)
        assertEquals(0, store.get("alice").failedAttempts)
        failLogins(4)                                           // would be 7 if it had not reset
        assertEquals(0L, store.get("alice").lockedUntil)
    }

    @Test fun lockingOneAccountDoesNotAffectAnother() {
        registerAlice()
        auth.register("bob", "password123")
        failLogins(5)
        assertTrue(auth.authenticate("bob", "password123") is AuthResult.Success)
    }

    // ---- upgrading old accounts ------------------------------------------

    @Test fun oldAccountsStillLogInAndAreRehashedWithTheStrongerSetting() {
        // the service in this test targets 12,000 rounds, which is above the old 10,000
        val target = 12_000
        val upgrading = AuthService(store, { now }, target)

        // an account made by the old code: 10,000 rounds
        val salt = PasswordHasher.newSalt()
        val oldHash = PasswordHasher.hash("old-password", salt, PasswordHasher.LEGACY_ITERATIONS)
        val id = store.insert("olduser", PasswordHasher.encode(salt), PasswordHasher.encode(oldHash),
            PasswordHasher.LEGACY_ITERATIONS)!!

        // wrong password does not trigger the upgrade
        assertEquals(AuthResult.InvalidCredentials, upgrading.authenticate("olduser", "nope"))
        assertEquals(0, store.replacePasswordCalls)
        assertEquals(PasswordHasher.LEGACY_ITERATIONS, store.get("olduser").iterations)

        // right password logs in and quietly upgrades
        assertEquals(AuthResult.Success(id), upgrading.authenticate("olduser", "old-password"))
        assertEquals(1, store.replacePasswordCalls)
        assertEquals(target, store.get("olduser").iterations)
        assertNotEquals(PasswordHasher.encode(salt), store.get("olduser").salt)   // new salt too
        assertNotEquals(PasswordHasher.encode(oldHash), store.get("olduser").passwordHash)

        // and the upgraded account still works, without upgrading again
        assertEquals(AuthResult.Success(id), upgrading.authenticate("olduser", "old-password"))
        assertEquals(1, store.replacePasswordCalls)
    }

    @Test fun anOldAccountThatIsLockedIsNotUpgradedOrUnlocked() {
        val upgrading = AuthService(store, { now }, 12_000)
        val salt = PasswordHasher.newSalt()
        val hash = PasswordHasher.hash("old-password", salt, PasswordHasher.LEGACY_ITERATIONS)
        store.insert("olduser", PasswordHasher.encode(salt), PasswordHasher.encode(hash), PasswordHasher.LEGACY_ITERATIONS)
        repeat(5) { upgrading.authenticate("olduser", "wrong") }
        assertTrue(upgrading.authenticate("olduser", "old-password") is AuthResult.LockedOut)
        assertEquals(0, store.replacePasswordCalls)
        assertEquals(PasswordHasher.LEGACY_ITERATIONS, store.get("olduser").iterations)
    }

    @Test fun accountsAlreadyAtTheCurrentSettingAreNotRehashed() {
        registerAlice()
        auth.authenticate("alice", "password123")
        assertEquals(0, store.replacePasswordCalls)
    }

    // one real hash at the production setting (a fraction of a second)
    @Test fun newAccountsUseTheStrongSettingByDefault() {
        val defaultAuth = AuthService(store, { now })
        assertTrue(defaultAuth.register("carol", "password123") is RegisterResult.Created)
        assertEquals(PasswordHasher.CURRENT_ITERATIONS, store.get("carol").iterations)
        assertTrue(defaultAuth.authenticate("carol", "password123") is AuthResult.Success)
    }
}
