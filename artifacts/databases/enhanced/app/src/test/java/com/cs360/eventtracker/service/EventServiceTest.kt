package com.cs360.eventtracker.service

import com.cs360.eventtracker.domain.Field
import com.cs360.eventtracker.model.Event
import com.cs360.eventtracker.util.EventDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

// a fake in-memory version of the repository so no database is needed
private class FakeStore : EventStore {
    data class Row(val userId: Long, var event: Event)
    val rows = mutableListOf<Row>()
    var failWrites = false
    private var nextId = 1L

    override fun insert(userId: Long, title: String, date: String, time: String,
                        description: String, startMillis: Long): Boolean {
        if (failWrites) return false
        rows += Row(userId, Event(nextId++, title, date, time, description, startMillis))
        return true
    }
    override fun update(userId: Long, eventId: Long, title: String, date: String, time: String,
                        description: String, startMillis: Long): Boolean {
        val r = rows.find { it.event.id == eventId && it.userId == userId } ?: return false
        r.event = r.event.copy(title = title, date = date, time = time,
            description = description, startMillis = startMillis, smsSent = false)
        return true
    }
    override fun delete(userId: Long, eventId: Long) =
        rows.removeIf { it.event.id == eventId && it.userId == userId }
    override fun findByUser(userId: Long) =
        rows.filter { it.userId == userId }.map { it.event }.sortedBy { it.startMillis }
    var lastWindow: Pair<Long, Long>? = null
    override fun findUnsentBetween(userId: Long, fromMillis: Long, untilMillis: Long): List<Event> {
        lastWindow = fromMillis to untilMillis
        return findByUser(userId).filter { !it.smsSent && it.startMillis >= fromMillis && it.startMillis < untilMillis }
    }
    override fun markSent(eventId: Long): Boolean {
        val r = rows.find { it.event.id == eventId } ?: return false
        r.event = r.event.copy(smsSent = true)
        return true
    }
}

class EventServiceTest {
    private val utc = ZoneId.of("UTC")
    private var now = EventDates.toMillis("Oct 4, 2026", "9:00 AM", utc)!!
    private val store = FakeStore()
    private val service = EventService(store, { now }, utc)

    @Test fun validEventIsSaved() {
        assertEquals(SaveResult.Saved, service.addEvent(1, "Dentist", "Oct 4, 2026", "3:00 PM", ""))
        assertEquals(1, service.getEvents(1).size)
    }

    @Test fun invalidEventIsRejectedAndNothingIsStored() {
        val r = service.addEvent(1, "", "garbage", "3:00 PM", "")
        assertTrue(r is SaveResult.Invalid)
        val errors = (r as SaveResult.Invalid).validation.errors
        assertTrue(Field.TITLE in errors && Field.DATE in errors)
        assertTrue(service.getEvents(1).isEmpty())
    }

    @Test fun storageFailureIsReportedNotHidden() {
        store.failWrites = true
        assertEquals(SaveResult.Failed, service.addEvent(1, "A", "Oct 4, 2026", "3:00 PM", ""))
    }

    @Test fun titleIsTrimmedAndStartMillisIsReal() {
        service.addEvent(1, "  Lunch  ", "Oct 4, 2026", "12:00 PM", "")
        val e = service.getEvents(1).single()
        assertEquals("Lunch", e.title)
        assertEquals(EventDates.toMillis("Oct 4, 2026", "12:00 PM", utc), e.startMillis)
    }

    @Test fun eventsComeBackSoonestFirst() {
        service.addEvent(1, "late", "Oct 4, 2026", "9:00 PM", "")
        service.addEvent(1, "early", "Oct 4, 2026", "9:00 AM", "")
        assertEquals(listOf("early", "late"), service.getEvents(1).map { it.title })
    }

    @Test fun usersOnlySeeTheirOwnEvents() {
        service.addEvent(1, "mine", "Oct 4, 2026", "3:00 PM", "")
        service.addEvent(2, "theirs", "Oct 4, 2026", "3:00 PM", "")
        assertEquals(listOf("mine"), service.getEvents(1).map { it.title })
    }

    @Test fun userCannotEditOrDeleteSomeoneElsesEvent() {
        service.addEvent(2, "theirs", "Oct 4, 2026", "3:00 PM", "")
        val id = service.getEvents(2).single().id
        assertEquals(SaveResult.Failed, service.updateEvent(1, id, "hacked", "Oct 4, 2026", "3:00 PM", ""))
        assertFalse(service.deleteEvent(1, id))
        assertEquals("theirs", service.getEvents(2).single().title)
    }

    @Test fun editingResetsReminderSoMovedEventCanBeTextedAgain() {
        service.addEvent(1, "A", "Oct 4, 2026", "3:00 PM", "")
        val id = service.getEvents(1).single().id
        service.markReminderSent(id)
        assertTrue(service.eventsDueForReminder(1).isEmpty())
        service.updateEvent(1, id, "A", "Oct 4, 2026", "4:00 PM", "")
        assertEquals(1, service.eventsDueForReminder(1).size)
    }

    @Test fun onlyDueUnsentEventsAreReturnedForReminders() {
        service.addEvent(1, "today", "Oct 4, 2026", "3:00 PM", "")
        service.addEvent(1, "tomorrow", "Oct 5, 2026", "3:00 PM", "")
        assertEquals(listOf("today"), service.eventsDueForReminder(1).map { it.title })
    }

    @Test fun reminderNotDueBeforeEightAm() {
        now = EventDates.toMillis("Oct 4, 2026", "7:00 AM", utc)!!
        service.addEvent(1, "today", "Oct 4, 2026", "3:00 PM", "")
        assertTrue(service.eventsDueForReminder(1).isEmpty())
    }

    @Test fun markedEventsAreNotRemindedTwice() {
        service.addEvent(1, "today", "Oct 4, 2026", "3:00 PM", "")
        service.markReminderSent(service.getEvents(1).single().id)
        assertTrue(service.eventsDueForReminder(1).isEmpty())
    }

    // the reminder lookup asks the database for today's events only (that is what
    // lets it use the index), and the boundaries have to be exact
    @Test fun reminderLookupAsksForExactlyTodaysWindow() {
        service.eventsDueForReminder(1)
        val start = EventDates.toMillis("Oct 4, 2026", "12:00 AM", utc)!!
        val (from, until) = store.lastWindow!!
        assertEquals(start, from)
        assertEquals(start + 24 * 60 * 60 * 1000L, until)
    }

    @Test fun eventsJustInsideAndOutsideTheWindowAreHandledCorrectly() {
        now = EventDates.toMillis("Oct 4, 2026", "11:30 PM", utc)!!
        service.addEvent(1, "last minute today", "Oct 4, 2026", "11:59 PM", "")
        service.addEvent(1, "just after midnight", "Oct 5, 2026", "12:00 AM", "")
        service.addEvent(1, "yesterday", "Oct 3, 2026", "11:59 PM", "")
        assertEquals(listOf("last minute today"), service.eventsDueForReminder(1).map { it.title })
    }

    @Test fun otherUsersEventsAreNeverReturnedForReminders() {
        service.addEvent(1, "mine", "Oct 4, 2026", "3:00 PM", "")
        service.addEvent(2, "theirs", "Oct 4, 2026", "3:00 PM", "")
        assertEquals(listOf("mine"), service.eventsDueForReminder(1).map { it.title })
    }
}
