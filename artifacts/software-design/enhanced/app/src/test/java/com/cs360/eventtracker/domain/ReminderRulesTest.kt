package com.cs360.eventtracker.domain

import com.cs360.eventtracker.model.Event
import com.cs360.eventtracker.util.EventDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class ReminderRulesTest {
    private val utc = ZoneId.of("UTC")

    private fun at(date: String, time: String) = EventDates.toMillis(date, time, utc)!!
    private fun event(date: String, time: String, sent: Boolean = false) =
        Event(1, "t", date, time, "", at(date, time), sent)

    @Test fun afternoonEventBecomesDueAtEightAm() {
        val e = event("Oct 4, 2026", "3:00 PM")
        assertFalse(ReminderRules.isDue(e, at("Oct 4, 2026", "7:59 AM"), utc))
        assertTrue(ReminderRules.isDue(e, at("Oct 4, 2026", "8:00 AM"), utc))
    }

    @Test fun earlyMorningEventIsDueOneHourBefore() {
        // this used to get texted at 8 AM, an hour after it started
        val e = event("Oct 4, 2026", "7:00 AM")
        assertEquals(at("Oct 4, 2026", "6:00 AM"), ReminderRules.dueAtMillis(e.startMillis, utc))
        assertFalse(ReminderRules.isDue(e, at("Oct 4, 2026", "5:59 AM"), utc))
        assertTrue(ReminderRules.isDue(e, at("Oct 4, 2026", "6:00 AM"), utc))
    }

    @Test fun eventExactlyAtEightIsDueAtSevenOclock() {
        val e = event("Oct 4, 2026", "8:00 AM")
        assertEquals(at("Oct 4, 2026", "7:00 AM"), ReminderRules.dueAtMillis(e.startMillis, utc))
    }

    @Test fun notDueOnADifferentDay() {
        val e = event("Oct 5, 2026", "3:00 PM")
        assertFalse(ReminderRules.isDue(e, at("Oct 4, 2026", "11:00 PM"), utc))
        assertFalse(ReminderRules.isDue(e, at("Oct 6, 2026", "9:00 AM"), utc))
    }

    @Test fun alreadySentIsNeverDueAgain() {
        val e = event("Oct 4, 2026", "3:00 PM", sent = true)
        assertFalse(ReminderRules.isDue(e, at("Oct 4, 2026", "1:00 PM"), utc))
    }

    @Test fun lateAddedEventIsStillDueLaterThatDay() {
        // added at 2 PM for a 1 PM event. it's still today so it should still get texted
        val e = event("Oct 4, 2026", "1:00 PM")
        assertTrue(ReminderRules.isDue(e, at("Oct 4, 2026", "2:00 PM"), utc))
    }

    @Test fun eventWithNoRealStartTimeIsNeverDue() {
        val e = Event(1, "t", "Oct 4, 2026", "3:00 PM", "", startMillis = 0L)
        assertFalse(ReminderRules.isDue(e, at("Oct 4, 2026", "3:00 PM"), utc))
    }

    @Test fun justAfterMidnightEventIsDueOnItsOwnDay() {
        val e = event("Oct 4, 2026", "12:30 AM")
        assertTrue(ReminderRules.isDue(e, at("Oct 4, 2026", "12:00 AM"), utc))
    }
}
