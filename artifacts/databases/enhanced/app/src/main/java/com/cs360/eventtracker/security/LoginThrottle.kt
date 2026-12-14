package com.cs360.eventtracker.security

// limits how fast someone can guess a password. the failed-attempt count and the
// lock time are saved in the users table, so closing and reopening the app does
// not reset them.
//
// the first 5 wrong tries in a row are free. the 5th wrong try locks the account
// for 30 seconds, and every wrong try after that doubles the wait, up to 15
// minutes. a correct login resets everything
object LoginThrottle {

    const val FREE_ATTEMPTS = 5
    const val BASE_LOCK_MS = 30_000L
    const val MAX_LOCK_MS = 15 * 60_000L

    // failedAttempts counts the failure that just happened. returns the time
    // the account stays locked until, or 0 when it is not locked
    fun lockedUntilAfterFailure(failedAttempts: Int, nowMillis: Long): Long {
        if (failedAttempts < FREE_ATTEMPTS) return 0L
        // cap the shift so a huge counter can't overflow the Long
        val doublings = minOf(failedAttempts - FREE_ATTEMPTS, 10)
        return nowMillis + minOf(BASE_LOCK_MS shl doublings, MAX_LOCK_MS)
    }

    fun isLocked(lockedUntil: Long, nowMillis: Long): Boolean = lockedUntil > nowMillis

    // rounded up so the screen never says "0 seconds" while still locked
    fun secondsRemaining(lockedUntil: Long, nowMillis: Long): Long =
        maxOf(0L, (lockedUntil - nowMillis + 999) / 1000)
}
