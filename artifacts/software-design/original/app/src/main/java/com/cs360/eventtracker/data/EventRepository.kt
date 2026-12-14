package com.cs360.eventtracker.data

import android.content.ContentValues
import android.database.Cursor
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
import com.cs360.eventtracker.util.EventDates

// add / get / update / delete for events. the queries use userId so each
// account only sees its own events
class EventRepository(private val dbHelper: DatabaseHelper) {

    // Create
    fun addEvent(userId: Long, title: String, date: String, time: String, description: String) {
        val values = toValues(title, date, time, description).apply {
            put(COL_EVENT_USER_ID, userId)
        }
        dbHelper.writableDatabase.insert(TABLE_EVENTS, null, values)
    }

    // Read - soonest event comes first
    fun getEvents(userId: Long): List<Event> {
        val events = mutableListOf<Event>()
        dbHelper.readableDatabase.query(
            TABLE_EVENTS, null,
            "$COL_EVENT_USER_ID = ?", arrayOf(userId.toString()),
            null, null, "$COL_START_MILLIS ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) events.add(cursor.toEvent())
        }
        return events
    }

    // Read - today's events that we haven't texted about yet
    fun getUnnotifiedTodayEvents(userId: Long): List<Event> =
        getEvents(userId).filter { it.isToday && !isSmsSent(it.id) }

    // Update - also resets sms_sent so an event that got moved can send a new reminder
    fun updateEvent(eventId: Long, title: String, date: String, time: String, description: String) {
        val values = toValues(title, date, time, description).apply { put(COL_SMS_SENT, 0) }
        dbHelper.writableDatabase.update(
            TABLE_EVENTS, values, "$COL_EVENT_ID = ?", arrayOf(eventId.toString())
        )
    }

    // Delete
    fun deleteEvent(eventId: Long) {
        dbHelper.writableDatabase.delete(
            TABLE_EVENTS, "$COL_EVENT_ID = ?", arrayOf(eventId.toString())
        )
    }

    fun markSmsSent(eventId: Long) {
        val values = ContentValues().apply { put(COL_SMS_SENT, 1) }
        dbHelper.writableDatabase.update(
            TABLE_EVENTS, values, "$COL_EVENT_ID = ?", arrayOf(eventId.toString())
        )
    }

    private fun isSmsSent(eventId: Long): Boolean {
        dbHelper.readableDatabase.query(
            TABLE_EVENTS, arrayOf(COL_SMS_SENT),
            "$COL_EVENT_ID = ?", arrayOf(eventId.toString()),
            null, null, null
        ).use { cursor -> return cursor.moveToFirst() && cursor.getInt(0) == 1 }
    }

    private fun toValues(title: String, date: String, time: String, description: String) =
        ContentValues().apply {
            put(COL_TITLE, title)
            put(COL_DATE, date)
            put(COL_TIME, time)
            put(COL_DESCRIPTION, description)
            put(COL_START_MILLIS, EventDates.toMillis(date, time))
        }

    private fun Cursor.toEvent(): Event {
        val date = getString(getColumnIndexOrThrow(COL_DATE))
        return Event(
            id = getLong(getColumnIndexOrThrow(COL_EVENT_ID)),
            title = getString(getColumnIndexOrThrow(COL_TITLE)),
            date = date,
            time = getString(getColumnIndexOrThrow(COL_TIME)),
            description = getString(getColumnIndexOrThrow(COL_DESCRIPTION)),
            isToday = EventDates.isToday(date)
        )
    }
}
