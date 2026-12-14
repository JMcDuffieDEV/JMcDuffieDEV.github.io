package com.cs360.eventtracker.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.cs360.eventtracker.data.EventRepository
import com.cs360.eventtracker.data.SessionManager

// sends the "your event is today" texts. if the user didn't opt in or said no
// to the permission it just does nothing, so the rest of the app still works
class SmsNotifier(
    private val context: Context,
    private val session: SessionManager,
    private val events: EventRepository
) {

    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context, Manifest.permission.SEND_SMS
    ) == PackageManager.PERMISSION_GRANTED

    // only true if they opted in, entered a number, and granted the permission
    fun canSend(userId: Long): Boolean =
        hasPermission() && session.isSmsEnabled(userId) &&
            session.getPhoneNumber(userId).isNotBlank()

    // sends one text for each of today's events that hasn't been texted yet
    fun sendTodayReminders(userId: Long) {
        if (!canSend(userId)) return

        val phone = session.getPhoneNumber(userId)
        val smsManager = context.getSystemService(SmsManager::class.java) ?: return

        for (event in events.getUnnotifiedTodayEvents(userId)) {
            val message = "Event Tracker: \"${event.title}\" is today at ${event.time}."
            try {
                smsManager.sendTextMessage(phone, null, message, null, null)
                events.markSmsSent(event.id)
            } catch (e: SecurityException) {
                return // permission got taken away, just stop
            } catch (e: IllegalArgumentException) {
                return // bad phone number, nothing else to do
            }
        }
    }
}
