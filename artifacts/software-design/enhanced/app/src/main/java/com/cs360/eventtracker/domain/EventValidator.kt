package com.cs360.eventtracker.domain

import com.cs360.eventtracker.util.EventDates

enum class Field { TITLE, DATE, TIME, DESCRIPTION }

enum class ValidationError { REQUIRED, TOO_LONG, BAD_DATE, BAD_TIME }

data class ValidationResult(val errors: Map<Field, ValidationError>) {
    val isValid: Boolean get() = errors.isEmpty()
}

// the one place that decides if the event info is okay. the dialog uses it to
// show errors under the right field, and EventService runs it again right before
// saving in case some other screen forgets to check. nothing in here touches
// Android so the unit tests can run on a plain JVM
object EventValidator {

    const val MAX_TITLE_LENGTH = 60
    const val MAX_DESCRIPTION_LENGTH = 500

    fun validate(title: String, date: String, time: String, description: String): ValidationResult {
        val errors = linkedMapOf<Field, ValidationError>()

        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) errors[Field.TITLE] = ValidationError.REQUIRED
        else if (cleanTitle.length > MAX_TITLE_LENGTH) errors[Field.TITLE] = ValidationError.TOO_LONG

        if (date.isBlank()) errors[Field.DATE] = ValidationError.REQUIRED
        else if (EventDates.parseDate(date) == null) errors[Field.DATE] = ValidationError.BAD_DATE

        if (time.isBlank()) errors[Field.TIME] = ValidationError.REQUIRED
        else if (EventDates.parseTime(time) == null) errors[Field.TIME] = ValidationError.BAD_TIME

        // description is optional but still has a max length
        if (description.length > MAX_DESCRIPTION_LENGTH) {
            errors[Field.DESCRIPTION] = ValidationError.TOO_LONG
        }
        return ValidationResult(errors)
    }

    // kept loose on purpose since phone numbers are written so many ways. it
    // only blocks things that can't be a number (letters, too short, too long)
    fun isPlausiblePhone(phone: String): Boolean {
        val p = phone.trim()
        if (!p.matches(Regex("^\\+?[0-9 ()\\-.]+$"))) return false
        return p.count { it.isDigit() } in 7..15
    }
}
