package com.cs360.eventtracker.util

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// the pickers give us text like "Oct 4, 2026" and "3:30 PM" so these
// functions turn that into a number we can sort by
object EventDates {

    private const val DATE_PATTERN = "MMM d, yyyy"
    private const val DATE_TIME_PATTERN = "MMM d, yyyy h:mm a"

    // converts to millis for sorting, 0 if the text can't be parsed
    fun toMillis(date: String, time: String): Long = try {
        SimpleDateFormat(DATE_TIME_PATTERN, Locale.getDefault()).parse("$date $time")?.time ?: 0L
    } catch (e: ParseException) {
        0L
    }

    fun isToday(date: String): Boolean =
        date == SimpleDateFormat(DATE_PATTERN, Locale.getDefault()).format(Date())
}
