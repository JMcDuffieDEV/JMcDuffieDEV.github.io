package com.cs360.eventtracker.service

import com.cs360.eventtracker.domain.EventValidator
import com.cs360.eventtracker.domain.ReminderRules
import com.cs360.eventtracker.domain.ValidationResult
import com.cs360.eventtracker.model.Event
import com.cs360.eventtracker.util.EventDates
import java.time.ZoneId

// what EventService needs from storage. EventRepository (SQLite) is the real
// one, and the tests use a simple in-memory fake so they don't need an emulator
interface EventStore {
    fun insert(userId: Long, title: String, date: String, time: String,
               description: String, startMillis: Long): Boolean
    fun update(userId: Long, eventId: Long, title: String, date: String, time: String,
               description: String, startMillis: Long): Boolean
    fun delete(userId: Long, eventId: Long): Boolean
    fun findByUser(userId: Long): List<Event>
    // unsent events that start in [fromMillis, untilMillis). the range is what lets
    // the database use its index and read only one day of rows
    fun findUnsentBetween(userId: Long, fromMillis: Long, untilMillis: Long): List<Event>
    fun markSent(eventId: Long): Boolean
}

sealed interface SaveResult {
    object Saved : SaveResult
    data class Invalid(val validation: ValidationResult) : SaveResult
    object Failed : SaveResult
}

// the middle layer. screens call this instead of the repository, so the rules
// (validation, who owns what, reminder timing) all get applied in one spot
class EventService(
    private val store: EventStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault()
) {

    fun addEvent(userId: Long, title: String, date: String, time: String, description: String): SaveResult =
        save(title, date, time, description) { t, millis ->
            store.insert(userId, t, date.trim(), time.trim(), description.trim(), millis)
        }

    fun updateEvent(userId: Long, eventId: Long, title: String, date: String, time: String, description: String): SaveResult =
        save(title, date, time, description) { t, millis ->
            store.update(userId, eventId, t, date.trim(), time.trim(), description.trim(), millis)
        }

    fun deleteEvent(userId: Long, eventId: Long): Boolean = store.delete(userId, eventId)

    fun getEvents(userId: Long): List<Event> = store.findByUser(userId)

    // events that should be texted right now and haven't been texted yet.
    // ReminderRules.isDue only ever says yes for an event on today's date, so the
    // database is only asked for today's events instead of all of them
    fun eventsDueForReminder(userId: Long): List<Event> {
        val now = clock()
        val today = EventDates.localDateOf(now, zone)
        val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val until = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return store.findUnsentBetween(userId, from, until).filter { ReminderRules.isDue(it, now, zone) }
    }

    fun markReminderSent(eventId: Long): Boolean = store.markSent(eventId)

    private fun save(
        title: String, date: String, time: String, description: String,
        write: (cleanTitle: String, startMillis: Long) -> Boolean
    ): SaveResult {
        val validation = EventValidator.validate(title, date, time, description)
        if (!validation.isValid) return SaveResult.Invalid(validation)
        // validation already passed so this shouldn't be null, but if it is we
        // fail instead of saving a bad date
        val millis = EventDates.toMillis(date, time, zone) ?: return SaveResult.Failed
        return if (write(title.trim(), millis)) SaveResult.Saved else SaveResult.Failed
    }
}
