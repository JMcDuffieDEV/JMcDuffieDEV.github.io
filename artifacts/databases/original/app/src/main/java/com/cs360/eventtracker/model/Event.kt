package com.cs360.eventtracker.model

// one row of the events table. isToday is worked out when the row is read
// (it is not stored) so it is always correct for the current day
data class Event(
    val id: Long,
    val title: String,
    val date: String,
    val time: String,
    val description: String,
    val isToday: Boolean = false
)
