package com.cs360.eventtracker.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginThrottleTest {

    private val now = 1_000_000L

    @Test fun firstFourFailuresAreFree() {
        for (failures in 1..4) {
            assertEquals(0L, LoginThrottle.lockedUntilAfterFailure(failures, now))
        }
    }

    @Test fun fifthFailureLocksForThirtySeconds() {
        assertEquals(now + 30_000, LoginThrottle.lockedUntilAfterFailure(5, now))
    }

    @Test fun eachFailureAfterThatDoublesTheWait() {
        assertEquals(now + 60_000, LoginThrottle.lockedUntilAfterFailure(6, now))
        assertEquals(now + 120_000, LoginThrottle.lockedUntilAfterFailure(7, now))
        assertEquals(now + 240_000, LoginThrottle.lockedUntilAfterFailure(8, now))
    }

    @Test fun waitStopsGrowingAtFifteenMinutes() {
        assertEquals(now + 15 * 60_000, LoginThrottle.lockedUntilAfterFailure(30, now))
        // a counter this big used to be able to overflow a shift
        assertEquals(now + 15 * 60_000, LoginThrottle.lockedUntilAfterFailure(Int.MAX_VALUE, now))
    }

    @Test fun lockEndsExactlyAtTheLockedUntilTime() {
        assertTrue(LoginThrottle.isLocked(now + 1, now))
        assertFalse(LoginThrottle.isLocked(now, now))
        assertFalse(LoginThrottle.isLocked(0L, now))
    }

    @Test fun secondsRemainingRoundsUp() {
        assertEquals(30L, LoginThrottle.secondsRemaining(now + 30_000, now))
        assertEquals(1L, LoginThrottle.secondsRemaining(now + 1, now))
        assertEquals(2L, LoginThrottle.secondsRemaining(now + 1001, now))
        assertEquals(0L, LoginThrottle.secondsRemaining(now - 5, now))
    }
}
