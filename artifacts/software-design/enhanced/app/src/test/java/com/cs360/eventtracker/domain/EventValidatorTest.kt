package com.cs360.eventtracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventValidatorTest {

    private fun check(title: String = "Dentist", date: String = "Oct 4, 2026",
                      time: String = "3:30 PM", description: String = "") =
        EventValidator.validate(title, date, time, description)

    @Test fun validInputPasses() = assertTrue(check().isValid)

    @Test fun blankTitleIsRequired() {
        assertEquals(ValidationError.REQUIRED, check(title = "   ").errors[Field.TITLE])
    }

    @Test fun titleAtLimitPassesAndOneOverFails() {
        assertTrue(check(title = "a".repeat(EventValidator.MAX_TITLE_LENGTH)).isValid)
        assertEquals(
            ValidationError.TOO_LONG,
            check(title = "a".repeat(EventValidator.MAX_TITLE_LENGTH + 1)).errors[Field.TITLE]
        )
    }

    @Test fun whitespaceDoesNotCountTowardTitleLimit() {
        assertTrue(check(title = "  " + "a".repeat(EventValidator.MAX_TITLE_LENGTH) + "  ").isValid)
    }

    @Test fun missingDateAndTimeAreRequired() {
        val r = check(date = "", time = "")
        assertEquals(ValidationError.REQUIRED, r.errors[Field.DATE])
        assertEquals(ValidationError.REQUIRED, r.errors[Field.TIME])
    }

    @Test fun unreadableDateAndTimeAreRejected() {
        val r = check(date = "4/10/26", time = "25:00")
        assertEquals(ValidationError.BAD_DATE, r.errors[Field.DATE])
        assertEquals(ValidationError.BAD_TIME, r.errors[Field.TIME])
    }

    @Test fun descriptionIsOptionalButCapped() {
        assertTrue(check(description = "").isValid)
        assertEquals(
            ValidationError.TOO_LONG,
            check(description = "x".repeat(EventValidator.MAX_DESCRIPTION_LENGTH + 1))
                .errors[Field.DESCRIPTION]
        )
    }

    @Test fun reportsEveryProblemAtOnce() {
        assertEquals(3, check(title = "", date = "nope", time = "").errors.size)
    }

    @Test fun phoneAcceptsCommonFormats() {
        assertTrue(EventValidator.isPlausiblePhone("555-123-4567"))
        assertTrue(EventValidator.isPlausiblePhone("(555) 123 4567"))
        assertTrue(EventValidator.isPlausiblePhone("+1 555 123 4567"))
    }

    @Test fun phoneRejectsNonsense() {
        assertFalse(EventValidator.isPlausiblePhone("abc"))
        assertFalse(EventValidator.isPlausiblePhone("12345"))
        assertFalse(EventValidator.isPlausiblePhone("1".repeat(16)))
        assertFalse(EventValidator.isPlausiblePhone("555; DROP TABLE"))
        assertFalse(EventValidator.isPlausiblePhone(""))
    }
}
