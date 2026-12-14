package com.cs360.eventtracker.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

// sets a once-a-day alarm so reminders can go out even if the app isn't open.
// inexact means Android picks the exact minute near 8 AM, but it doesn't need
// the extra permission that exact alarms need
object ReminderScheduler {

    private const val REMINDER_HOUR = 8
    private const val REQUEST_CODE = 1001

    fun scheduleDaily(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return

        // start at 8 AM today, or tomorrow if it's already past 8
        val firstRun = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, REMINDER_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC,
            firstRun.timeInMillis,
            AlarmManager.INTERVAL_DAY,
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
