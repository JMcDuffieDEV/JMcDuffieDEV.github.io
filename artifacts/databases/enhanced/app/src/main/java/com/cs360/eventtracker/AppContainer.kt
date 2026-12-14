package com.cs360.eventtracker

import android.app.Application
import android.content.Context
import com.cs360.eventtracker.data.DatabaseHelper
import com.cs360.eventtracker.data.EventRepository
import com.cs360.eventtracker.data.SessionManager
import com.cs360.eventtracker.data.UserRepository
import com.cs360.eventtracker.service.AuthService
import com.cs360.eventtracker.service.EventService
import com.cs360.eventtracker.util.SmsNotifier

// builds the app's pieces in one place. before this, four classes each made
// their own DatabaseHelper and repositories. now there's one of each and the
// screens just ask for what they need
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val dbHelper by lazy { DatabaseHelper(appContext) }
    private val eventRepository by lazy { EventRepository(dbHelper) }

    val session by lazy { SessionManager(appContext) }
    private val userRepository by lazy { UserRepository(dbHelper) }
    val authService by lazy { AuthService(userRepository) }
    val eventService by lazy { EventService(eventRepository) }
    val smsNotifier by lazy { SmsNotifier(appContext, session, eventService) }
}

class EventTrackerApp : Application() {
    val container by lazy { AppContainer(this) }
}

// shortcut so an activity or receiver can just write container.eventService
val Context.container: AppContainer
    get() = (applicationContext as EventTrackerApp).container
