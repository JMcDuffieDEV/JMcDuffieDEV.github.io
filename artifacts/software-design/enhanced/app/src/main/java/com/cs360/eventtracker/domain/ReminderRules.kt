package com.cs360.eventtracker.domain

import com.cs360.eventtracker.model.Event
import com.cs360.eventtracker.util.EventDates
import java.time.ZoneId

// decides WHEN a reminder should go out. it's separate from the code that sends
// the text so the timing can be tested without a phone.
// an event is due once it's the day of the event and it's either 8 AM or an hour
// before the start, whichever comes first. the 8 AM part keeps the old "morning
// of" behavior, and the hour-before part is for early events like 7 AM ones,
// which used to get their text after they already started
object ReminderRules {

    const val MORNING_HOUR = 8
    const val LEAD_MINUTES = 60L

    fun dueAtMillis(startMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val start = java.time.Instant.ofEpochMilli(startMillis).atZone(zone)
        val morning = start.toLocalDate().atTime(MORNING_HOUR, 0).atZone(zone)
        val lead = start.minusMinutes(LEAD_MINUTES)
        return minOf(morning, lead).toInstant().toEpochMilli()
    }

    fun isDue(event: Event, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (event.smsSent || event.startMillis <= 0L) return false
        val sameDay = EventDates.localDateOf(event.startMillis, zone) ==
            EventDates.localDateOf(nowMillis, zone)
        return sameDay && nowMillis >= dueAtMillis(event.startMillis, zone)
    }
}
