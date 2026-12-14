package com.cs360.eventtracker.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

// creates the SQLite database and the two tables (users and events).
// the repository classes do the actual reading and writing so this one stays short
class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // turn on foreign keys so a user's events go away if the user is deleted
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_USERS (
                $COL_USER_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_USERNAME TEXT NOT NULL UNIQUE COLLATE NOCASE,
                $COL_PASSWORD_HASH TEXT NOT NULL,
                $COL_SALT TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_EVENTS (
                $COL_EVENT_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_EVENT_USER_ID INTEGER NOT NULL
                    REFERENCES $TABLE_USERS($COL_USER_ID) ON DELETE CASCADE,
                $COL_TITLE TEXT NOT NULL,
                $COL_DATE TEXT NOT NULL,
                $COL_TIME TEXT NOT NULL,
                $COL_DESCRIPTION TEXT NOT NULL DEFAULT '',
                $COL_START_MILLIS INTEGER NOT NULL,
                $COL_SMS_SENT INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // only have version 1 right now so just rebuild the tables
        db.execSQL("DROP TABLE IF EXISTS $TABLE_EVENTS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
        onCreate(db)
    }

    companion object {
        const val DATABASE_NAME = "event_tracker.db"
        const val DATABASE_VERSION = 1

        const val TABLE_USERS = "users"
        const val COL_USER_ID = "_id"
        const val COL_USERNAME = "username"
        const val COL_PASSWORD_HASH = "password_hash"
        const val COL_SALT = "salt"

        const val TABLE_EVENTS = "events"
        const val COL_EVENT_ID = "_id"
        const val COL_EVENT_USER_ID = "user_id"
        const val COL_TITLE = "title"
        const val COL_DATE = "date"
        const val COL_TIME = "time"
        const val COL_DESCRIPTION = "description"
        const val COL_START_MILLIS = "start_millis"
        const val COL_SMS_SENT = "sms_sent"
    }
}
