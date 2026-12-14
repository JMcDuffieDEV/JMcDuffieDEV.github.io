package com.cs360.eventtracker.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper

// creates the SQLite database and moves it to newer versions. the actual SQL is in
// assets/db (see Migrations). the repository classes do the reading and writing
// so this one stays short
class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, Migrations.LATEST_VERSION) {

    private val appContext = context.applicationContext

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // turn on foreign keys so a user's events go away if the user is deleted
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        runScript(db, Migrations.CREATE_LATEST)
    }

    // SQLiteOpenHelper runs this inside a transaction. if any statement fails the
    // whole upgrade is rolled back, so the database stays at the old version with
    // all of its data instead of ending up half changed
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        for (script in Migrations.path(oldVersion, newVersion)) {
            runScript(db, script)
        }
    }

    // an older copy of the app opening a newer database would not know about the
    // new columns. refuse instead of guessing
    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw SQLiteException("Cannot downgrade the database from version $oldVersion to $newVersion")
    }

    private fun runScript(db: SQLiteDatabase, assetPath: String) {
        val text = appContext.assets.open(assetPath).bufferedReader().use { it.readText() }
        for (statement in SqlScript.split(text)) {
            db.execSQL(statement)
        }
    }

    companion object {
        const val DATABASE_NAME = "event_tracker.db"

        const val TABLE_USERS = "users"
        const val COL_USER_ID = "_id"
        const val COL_USERNAME = "username"
        const val COL_PASSWORD_HASH = "password_hash"
        const val COL_SALT = "salt"
        const val COL_ITERATIONS = "iterations"
        const val COL_FAILED_ATTEMPTS = "failed_attempts"
        const val COL_LOCKED_UNTIL = "locked_until"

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
