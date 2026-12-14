package com.cs360.eventtracker.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

// turns the picker text ("Oct 4, 2026" and "3:30 PM") into real dates and back.
// parsing is strict so something like "Feb 30, 2026" gets rejected instead of
// quietly turning into Feb 28. a bad value gives back null now. before it gave
// back 0 (January 1970), so one typo would sort the event to the top and nobody
// would notice. Locale.US is on purpose, since this same file writes and reads
// the text and it needs to match no matter what language the phone is set to
object EventDates {

    private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .appendPattern("MMM d, uuuu")
        .toFormatter(Locale.US)
        .withResolverStyle(ResolverStyle.STRICT)

    private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .appendPattern("h:mm a")
        .toFormatter(Locale.US)
        .withResolverStyle(ResolverStyle.STRICT)

    fun parseDate(text: String): LocalDate? = try {
        LocalDate.parse(text.trim(), DATE_FORMAT)
    } catch (e: DateTimeParseException) {
        null
    }

    fun parseTime(text: String): LocalTime? = try {
        LocalTime.parse(text.trim(), TIME_FORMAT)
    } catch (e: DateTimeParseException) {
        null
    }

    fun formatDate(date: LocalDate): String = DATE_FORMAT.format(date)

    fun formatTime(time: LocalTime): String = TIME_FORMAT.format(time)

    // null if the date or the time can't be read, so the caller has to handle it
    fun toMillis(date: String, time: String, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val d = parseDate(date) ?: return null
        val t = parseTime(time) ?: return null
        return LocalDateTime.of(d, t).atZone(zone).toInstant().toEpochMilli()
    }

    // compares actual dates instead of the text, so a different way of writing
    // the same day can't make an event look like it isn't today
    fun isToday(date: String, today: LocalDate = LocalDate.now()): Boolean =
        parseDate(date) == today

    fun localDateOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
}
