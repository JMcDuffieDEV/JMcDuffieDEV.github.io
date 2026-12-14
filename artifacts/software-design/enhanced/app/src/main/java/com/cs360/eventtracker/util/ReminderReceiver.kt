package com.cs360.eventtracker.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.cs360.eventtracker.container

// gets called by the hourly alarm. if someone is logged in it texts them about
// any events that are due. SmsNotifier already skips everything when SMS is off
// or the permission was denied so there's nothing else to check here
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.container
        if (!app.session.isLoggedIn) return
        app.smsNotifier.sendDueReminders(app.session.currentUserId)
    }
}
