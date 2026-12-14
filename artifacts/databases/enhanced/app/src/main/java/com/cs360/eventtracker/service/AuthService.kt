package com.cs360.eventtracker.service

import com.cs360.eventtracker.security.LoginThrottle
import com.cs360.eventtracker.security.PasswordHasher

// one user row, as AuthService needs to see it
data class UserRecord(
    val id: Long,
    val passwordHash: String,
    val salt: String,
    val iterations: Int,
    val failedAttempts: Int,
    val lockedUntil: Long
)

// what AuthService needs from storage. UserRepository (SQLite) is the real one and
// the tests use an in-memory fake, the same way EventStore works for events
interface UserStore {
    fun findByUsername(username: String): UserRecord?
    // returns the new id, or null if the username is already taken
    fun insert(username: String, salt: String, passwordHash: String, iterations: Int): Long?
    fun recordFailure(userId: Long, failedAttempts: Int, lockedUntil: Long)
    fun recordSuccess(userId: Long)
    fun replacePassword(userId: Long, salt: String, passwordHash: String, iterations: Int)
}

sealed interface AuthResult {
    data class Success(val userId: Long) : AuthResult
    object InvalidCredentials : AuthResult
    data class LockedOut(val secondsRemaining: Long) : AuthResult
}

sealed interface RegisterResult {
    data class Created(val userId: Long) : RegisterResult
    object UsernameTaken : RegisterResult
    object InvalidUsername : RegisterResult
    data class PasswordTooShort(val minLength: Int) : RegisterResult
    data class PasswordTooLong(val maxLength: Int) : RegisterResult
}

// the rules for accounts and logins, kept out of the screen and out of the
// database code so they can be tested without either
class AuthService(
    private val store: UserStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val iterations: Int = PasswordHasher.CURRENT_ITERATIONS
) {

    fun register(username: String, password: String): RegisterResult {
        val name = username.trim()
        if (name.isEmpty() || name.length > MAX_USERNAME_LENGTH) return RegisterResult.InvalidUsername
        if (password.length < MIN_PASSWORD_LENGTH) return RegisterResult.PasswordTooShort(MIN_PASSWORD_LENGTH)
        if (password.length > MAX_PASSWORD_LENGTH) return RegisterResult.PasswordTooLong(MAX_PASSWORD_LENGTH)

        val salt = PasswordHasher.newSalt()
        val hash = PasswordHasher.hash(password, salt, iterations)
        val id = store.insert(name, PasswordHasher.encode(salt), PasswordHasher.encode(hash), iterations)
        return if (id == null) RegisterResult.UsernameTaken else RegisterResult.Created(id)
    }

    fun authenticate(username: String, password: String): AuthResult {
        val now = clock()
        val user = store.findByUsername(username.trim())

        // a password this long can't be real. skipping it also stops someone from
        // making the phone hash a huge string over and over
        if (password.length > MAX_PASSWORD_LENGTH) return AuthResult.InvalidCredentials

        if (user == null) {
            // do the same amount of work as a real check so a wrong username can't
            // be told apart from a wrong password by how long the answer takes
            PasswordHasher.hash(password, DUMMY_SALT, iterations)
            return AuthResult.InvalidCredentials
        }

        // while locked, don't even look at the password. otherwise the lock would
        // tell an attacker whether a guess was right
        if (LoginThrottle.isLocked(user.lockedUntil, now)) {
            // same work as a normal check, so a quick answer doesn't give away
            // that this account exists and is locked
            PasswordHasher.hash(password, DUMMY_SALT, iterations)
            return AuthResult.LockedOut(LoginThrottle.secondsRemaining(user.lockedUntil, now))
        }

        val correct = try {
            PasswordHasher.matches(
                password, PasswordHasher.decode(user.salt), user.iterations,
                PasswordHasher.decode(user.passwordHash)
            )
        } catch (e: IllegalArgumentException) {
            false // a damaged saved hash counts as a failed login, not a crash
        }

        if (!correct) {
            val failures = user.failedAttempts + 1
            store.recordFailure(user.id, failures, LoginThrottle.lockedUntilAfterFailure(failures, now))
            return AuthResult.InvalidCredentials
        }

        if (user.failedAttempts > 0 || user.lockedUntil > 0) store.recordSuccess(user.id)

        // the password was just typed correctly, so this is the one moment we can
        // re-hash it with the stronger setting
        if (PasswordHasher.needsRehash(user.iterations, iterations)) {
            val salt = PasswordHasher.newSalt()
            val hash = PasswordHasher.hash(password, salt, iterations)
            store.replacePassword(user.id, PasswordHasher.encode(salt), PasswordHasher.encode(hash), iterations)
        }
        return AuthResult.Success(user.id)
    }

    companion object {
        // 4 was too easy to guess. old accounts with shorter passwords can still
        // log in, this only applies to new accounts
        const val MIN_PASSWORD_LENGTH = 8
        const val MAX_PASSWORD_LENGTH = 128
        const val MAX_USERNAME_LENGTH = 40
        private val DUMMY_SALT = ByteArray(16)
    }
}
