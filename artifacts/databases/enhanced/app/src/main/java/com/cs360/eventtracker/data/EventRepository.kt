package com.cs360.eventtracker.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteException
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_DATE
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_DESCRIPTION
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_EVENT_ID
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_EVENT_USER_ID
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_SMS_SENT
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_START_MILLIS
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_TIME
import com.cs360.eventtracker.data.DatabaseHelper.Companion.COL_TITLE
import com.cs360.eventtracker.data.DatabaseHelper.Companion.TABLE_EVENTS
import com.cs360.eventtracker.model.Event
import com.cs360.eventtracker.service.EventStore
import com.cs360.eventtracker.util.EventDates

// the SQLite version of EventStore. it just reads and writes rows, and the rules
// about what's allowed are in EventService. every query that changes an event
// also checks user_id, so one account can't edit or delete another account's
// event even with the right id. the write methods return false instead of
// throwing, so the screen can tell the user it didn't save
class EventRepository(private val dbHelper: DatabaseHelper) : EventStore {

    override fun insert(
        userId: Long, title: String, date: String, time: String,
        description: String, startMillis: Long
    ): Boolean = attempt {
        val values = toValues(title, date, time, description, startMillis).apply {
            put(COL_EVENT_USER_ID, userId)
        }
        dbHelper.writableDatabase.insert(TABLE_EVENTS, null, values) != -1L
    }

    // soonest event first
    override fun findByUser(userId: Long): List<Event> = query(
        "$COL_EVENT_USER_ID = ?", arrayOf(userId.toString())
    )

    // one query that does all the filtering in SQL, using idx_events_user_start.
    // the original loaded EVERY event the user had, built an Event object for each,
    // then ran one more query per event that was today to see if it was texted yet
    override fun findUnsentBetween(userId: Long, fromMillis: Long, untilMillis: Long): List<Event> = query(
        "$COL_EVENT_USER_ID = ? AND $COL_SMS_SENT = 0 AND $COL_START_MILLIS >= ? AND $COL_START_MILLIS < ?",
        arrayOf(userId.toString(), fromMillis.toString(), untilMillis.toString())
    )

    // also resets sms_sent so an event that got moved can be texted again
    override fun update(
        userId: Long, eventId: Long, title: String, date: String, time: String,
        description: String, startMillis: Long
    ): Boolean = attempt {
        val values = toValues(title, date, time, description, startMillis).apply {
            put(COL_SMS_SENT, 0)
        }
        dbHelper.writableDatabase.update(
            TABLE_EVENTS, values,
            "$COL_EVENT_ID = ? AND $COL_EVENT_USER_ID = ?",
            arrayOf(eventId.toString(), userId.toString())
        ) > 0
    }

    override fun delete(userId: Long, eventId: Long): Boolean = attempt {
        dbHelper.writableDatabase.delete(
            TABLE_EVENTS,
            "$COL_EVENT_ID = ? AND $COL_EVENT_USER_ID = ?",
            arrayOf(eventId.toString(), userId.toString())
        ) > 0
    }

    override fun markSent(eventId: Long): Boolean = attempt {
        val values = ContentValues().apply { put(COL_SMS_SENT, 1) }
        dbHelper.writableDatabase.update(
            TABLE_EVENTS, values, "$COL_EVENT_ID = ?", arrayOf(eventId.toString())
        ) > 0
    }

    private fun query(selection: String, args: Array<String>): List<Event> {
        val events = mutableListOf<Event>()
        dbHelper.readableDatabase.query(
            TABLE_EVENTS, null, selection, args, null, null, "$COL_START_MILLIS ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) events.add(cursor.toEvent())
        }
        return events
    }

    // a database problem (disk full, locked) turns into false instead of a crash
    private inline fun attempt(block: () -> Boolean): Boolean = try {
        block()
    } catch (e: SQLiteException) {
        false
    }

    private fun toValues(
        title: String, date: String, time: String, description: String, startMillis: Long
    ) = ContentValues().apply {
        put(COL_TITLE, title)
        put(COL_DATE, date)
        put(COL_TIME, time)
        put(COL_DESCRIPTION, description)
        put(COL_START_MILLIS, startMillis)
    }

    private fun Cursor.toEvent(): Event {
        val date = getString(getColumnIndexOrThrow(COL_DATE))
        return Event(
            id = getLong(getColumnIndexOrThrow(COL_EVENT_ID)),
            title = getString(getColumnIndexOrThrow(COL_TITLE)),
            date = date,
            time = getString(getColumnIndexOrThrow(COL_TIME)),
            description = getString(getColumnIndexOrThrow(COL_DESCRIPTION)),
            startMillis = getLong(getColumnIndexOrThrow(COL_START_MILLIS)),
            smsSent = getInt(getColumnIndexOrThrow(COL_SMS_SENT)) == 1,
            isToday = EventDates.isToday(date)
        )
    }
}
