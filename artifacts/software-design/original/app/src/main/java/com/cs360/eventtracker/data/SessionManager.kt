package com.cs360.eventtracker.data

import android.content.Context

// keeps track of who is logged in (and their SMS settings) using
// SharedPreferences so it still works after the app is closed
class SessionManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var currentUserId: Long
        get() = prefs.getLong(KEY_USER_ID, NO_USER)
        private set(value) = prefs.edit().putLong(KEY_USER_ID, value).apply()

    val isLoggedIn: Boolean get() = currentUserId != NO_USER

    fun logIn(userId: Long) { currentUserId = userId }

    fun logOut() { currentUserId = NO_USER }

    // SMS settings are saved per user so two accounts on the same phone
    // don't end up sharing a number
    fun isSmsEnabled(userId: Long): Boolean = prefs.getBoolean("sms_enabled_$userId", false)

    fun getPhoneNumber(userId: Long): String = prefs.getString("phone_$userId", "").orEmpty()

    fun saveSmsSettings(userId: Long, enabled: Boolean, phoneNumber: String) {
        prefs.edit()
            .putBoolean("sms_enabled_$userId", enabled)
            .putString("phone_$userId", phoneNumber)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "event_tracker_session"
        const val KEY_USER_ID = "current_user_id"
        const val NO_USER = -1L
    }
}
