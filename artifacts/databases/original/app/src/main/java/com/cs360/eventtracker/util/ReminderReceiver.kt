package com.cs360.eventtracker.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.cs360.eventtracker.data.DatabaseHelper
import com.cs360.eventtracker.data.EventRepository
import com.cs360.eventtracker.data.SessionManager

// gets called by the daily alarm. if someone is logged in it texts them about
// today's events. SmsNotifier already skips everything when SMS is off or the
// permission was denied, so nothing extra to check here.
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val session = SessionManager(context)
        if (!session.isLoggedIn) return

        val events = EventRepository(DatabaseHelper(context))
        SmsNotifier(context, session, events).sendTodayReminders(session.currentUserId)
    }
}
