package com.cs360.eventtracker.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

// sets an hourly alarm so reminders can go out even if the app isn't open. it
// used to run once a day at 8 AM, which made a 7 AM event get texted late.
// checking every hour lets ReminderRules pick the right time for each event.
// inexact means Android chooses the exact minute, but it doesn't need the extra
// permission that exact alarms need
object ReminderScheduler {

    private const val REQUEST_CODE = 1001

    fun scheduleHourly(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return

        // first check at the top of the next hour
        val firstRun = Calendar.getInstance().apply {
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.HOUR_OF_DAY, 1)
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC,
            firstRun.timeInMillis,
            AlarmManager.INTERVAL_HOUR,
            buildPendingIntent(context)
        )
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
        // same request code each time so scheduling again just replaces the old alarm
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
