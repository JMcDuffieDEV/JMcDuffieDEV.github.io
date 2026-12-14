package com.cs360.eventtracker.data

import android.content.ContentValues
import android.database.sqlite.SQLiteConstraintException
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_FAILED_ATTEMPTS
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_ITERATIONS
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_LOCKED_UNTIL
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_PASSWORD_HASH
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_SALT
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_USERNAME
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_USER_ID
import com.cs360.eventtracker.data.DatabaseHelper.Companion.TABLE_USERS
import com.cs360.eventtracker.service.UserRecord
import com.cs360.eventtracker.service.UserStore

// the SQLite version of UserStore. it only reads and writes rows. hashing, the
// lock-out rules and the password rules are in AuthService. every value goes in
// through a ? placeholder (never joined into the SQL text), so a username like
// ' OR '1'='1 is just a username that doesn't exist
class UserRepository(private val dbHelper: DatabaseHelper) : UserStore {

    override fun findByUsername(username: String): UserRecord? {
        dbHelper.readableDatabase.query(
            TABLE_USERS,
            arrayOf(COL_USER_ID, COL_PASSWORD_HASH, COL_SALT, COL_ITERATIONS,
                COL_FAILED_ATTEMPTS, COL_LOCKED_UNTIL),
            "$COL_USERNAME = ?",
            arrayOf(username),
            null, null, null
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return UserRecord(
                id = cursor.getLong(0),
                passwordHash = cursor.getString(1),
                salt = cursor.getString(2),
                iterations = cursor.getInt(3),
                failedAttempts = cursor.getInt(4),
                lockedUntil = cursor.getLong(5)
            )
        }
    }

    override fun insert(username: String, salt: String, passwordHash: String, iterations: Int): Long? {
        val values = ContentValues().apply {
            put(COL_USERNAME, username)
            put(COL_SALT, salt)
            put(COL_PASSWORD_HASH, passwordHash)
            put(COL_ITERATIONS, iterations)
        }
        return try {
            // insertOrThrow so I can catch it when the username already exists
            dbHelper.writableDatabase.insertOrThrow(TABLE_USERS, null, values)
        } catch (e: SQLiteConstraintException) {
            null
        }
    }

    override fun recordFailure(userId: Long, failedAttempts: Int, lockedUntil: Long) {
        val values = ContentValues().apply {
            put(COL_FAILED_ATTEMPTS, failedAttempts)
            put(COL_LOCKED_UNTIL, lockedUntil)
        }
        updateById(userId, values)
    }

    override fun recordSuccess(userId: Long) {
        val values = ContentValues().apply {
            put(COL_FAILED_ATTEMPTS, 0)
            put(COL_LOCKED_UNTIL, 0L)
        }
        updateById(userId, values)
    }

    override fun replacePassword(userId: Long, salt: String, passwordHash: String, iterations: Int) {
        val values = ContentValues().apply {
            put(COL_SALT, salt)
            put(COL_PASSWORD_HASH, passwordHash)
            put(COL_ITERATIONS, iterations)
        }
        updateById(userId, values)
    }

    private fun updateById(userId: Long, values: ContentValues) {
        dbHelper.writableDatabase.update(
            TABLE_USERS, values, "$COL_USER_ID = ?", arrayOf(userId.toString())
        )
    }
}
