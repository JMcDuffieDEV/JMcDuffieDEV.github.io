package com.cs360.eventtracker.model

// One row of the events table, as the rest of the app sees it.
// isToday is worked out when the row is read (it is not stored) so it is
// always correct for the current day. startMillis is the exact start moment,
// which the reminder rules need so they never have to re-parse the display text.
data class Event(
    val id: Long,
    val title: String,
    val date: String,
    val time: String,
    val description: String,
    val startMillis: Long = 0L,
    val smsSent: Boolean = false,
    val isToday: Boolean = false
)
