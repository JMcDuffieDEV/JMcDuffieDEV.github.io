package com.cs360.eventtracker.data

import android.content.ContentValues
import android.database.sqlite.SQLiteConstraintException
import android.util.Base64
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_PASSWORD_HASH
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_SALT
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_USERNAME
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_USER_ID
import com.cs360.eventtracker.data.DatabaseHelper.Companion.TABLE_USERS
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// creates accounts and checks logins. the password itself is never saved,
// only a salted hash of it (PBKDF2)
class UserRepository(private val dbHelper: DatabaseHelper) {

    // returns the new user's id, or null if the username is taken
    fun createUser(username: String, password: String): Long? {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val values = ContentValues().apply {
            put(COL_USERNAME, username.trim())
            put(COL_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            put(COL_PASSWORD_HASH, hash(password, salt))
        }
        return try {
            // insertOrThrow so I can catch it when the username already exists
            dbHelper.writableDatabase.insertOrThrow(TABLE_USERS, null, values)
        } catch (e: SQLiteConstraintException) {
            null
        }
    }

    // returns the user's id if the login is right, otherwise null
    fun authenticate(username: String, password: String): Long? {
        dbHelper.readableDatabase.query(
            TABLE_USERS,
            arrayOf(COL_USER_ID, COL_PASSWORD_HASH, COL_SALT),
            "$COL_USERNAME = ?",
            arrayOf(username.trim()),
            null, null, null
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            val salt = Base64.decode(cursor.getString(2), Base64.NO_WRAP)
            val matches = hash(password, salt) == cursor.getString(1)
            return if (matches) cursor.getLong(0) else null
        }
    }

    private fun hash(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private companion object {
        const val SALT_BYTES = 16
        const val ITERATIONS = 10_000
        const val KEY_BITS = 256
    }
}
