package com.cs360.eventtracker.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.cs360.eventtracker.data.SessionManager
import com.cs360.eventtracker.service.EventService

// sends the "your event is today" texts. if the user didn't opt in or said no to
// the permission it does nothing, so the rest of the app still works. when an
// event is due is up to ReminderRules, this class just sends the text
class SmsNotifier(
    private val context: Context,
    private val session: SessionManager,
    private val events: EventService
) {

    data class Result(val sent: Int, val failed: Int)

    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context, Manifest.permission.SEND_SMS
    ) == PackageManager.PERMISSION_GRANTED

    // only true if they opted in, entered a number, and granted the permission
    fun canSend(userId: Long): Boolean =
        hasPermission() && session.isSmsEnabled(userId) &&
            session.getPhoneNumber(userId).isNotBlank()

    fun sendDueReminders(userId: Long): Result {
        if (!canSend(userId)) return Result(0, 0)

        val phone = session.getPhoneNumber(userId)
        val smsManager = context.getSystemService(SmsManager::class.java) ?: return Result(0, 0)

        var sent = 0
        var failed = 0
        for (event in events.eventsDueForReminder(userId)) {
            val message = "Event Tracker: \"${event.title}\" is today at ${event.time}."
            try {
                smsManager.sendTextMessage(phone, null, message, null, null)
                events.markReminderSent(event.id)
                sent++
            } catch (e: SecurityException) {
                // permission got taken away, so the rest would fail too. stop here
                return Result(sent, failed + 1)
            } catch (e: IllegalArgumentException) {
                // this one text got rejected. leave it unsent so it tries again
                // next hour, and keep going so it doesn't block the others
                failed++
            }
        }
        return Result(sent, failed)
    }
}
