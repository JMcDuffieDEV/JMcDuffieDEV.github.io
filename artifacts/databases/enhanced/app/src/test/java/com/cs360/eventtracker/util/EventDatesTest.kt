package com.cs360.eventtracker.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class EventDatesTest {
    private val utc = ZoneId.of("UTC")

    @Test fun parsesPickerFormat() {
        assertEquals(LocalDate.of(2026, 10, 4), EventDates.parseDate("Oct 4, 2026"))
        assertEquals(LocalTime.of(15, 30), EventDates.parseTime("3:30 PM"))
    }

    @Test fun formatAndParseRoundTrip() {
        val d = LocalDate.of(2027, 1, 9)
        val t = LocalTime.of(0, 5)
        assertEquals(d, EventDates.parseDate(EventDates.formatDate(d)))
        assertEquals(t, EventDates.parseTime(EventDates.formatTime(t)))
    }

    @Test fun badTextReturnsNullNotJanuary1970() {
        assertNull(EventDates.parseDate("not a date"))
        assertNull(EventDates.parseTime("25:99"))
        assertNull(EventDates.toMillis("garbage", "3:30 PM", utc))
        assertNull(EventDates.toMillis("Oct 4, 2026", "garbage", utc))
    }

    @Test fun impossibleDatesAreRejected() {
        assertNull(EventDates.parseDate("Feb 30, 2026"))
        assertNull(EventDates.parseDate("Feb 29, 2027")) // 2027 isn't a leap year
        assertNotNull(EventDates.parseDate("Feb 29, 2028"))
    }

    @Test fun emptyAndBlankInputReturnNull() {
        assertNull(EventDates.parseDate(""))
        assertNull(EventDates.parseTime("   "))
    }

    @Test fun toMillisIsCorrectInUtc() {
        // 2026-01-01 00:00 UTC
        assertEquals(1_767_225_600_000L, EventDates.toMillis("Jan 1, 2026", "12:00 AM", utc))
    }

    @Test fun laterTimeGivesLargerMillis() {
        val am = EventDates.toMillis("Oct 4, 2026", "9:00 AM", utc)!!
        val pm = EventDates.toMillis("Oct 4, 2026", "9:00 PM", utc)!!
        assertTrue(pm > am)
    }

    @Test fun isTodayComparesRealDates() {
        val today = LocalDate.of(2026, 10, 4)
        assertTrue(EventDates.isToday("Oct 4, 2026", today))
        assertFalse(EventDates.isToday("Oct 5, 2026", today))
        assertFalse(EventDates.isToday("garbage", today))
    }

    @Test fun midnightBoundaryBelongsToTheNewDay() {
        val ms = EventDates.toMillis("Oct 5, 2026", "12:00 AM", utc)!!
        assertEquals(LocalDate.of(2026, 10, 5), EventDates.localDateOf(ms, utc))
        assertEquals(LocalDate.of(2026, 10, 4), EventDates.localDateOf(ms - 1, utc))
    }
}
