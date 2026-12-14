package com.cs360.eventtracker.ui

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.cs360.eventtracker.R
import com.cs360.eventtracker.data.DatabaseHelper
import com.cs360.eventtracker.data.EventRepository
import com.cs360.eventtracker.data.SessionManager
import com.cs360.eventtracker.databinding.ActivityMainBinding
import com.cs360.eventtracker.model.Event
import com.cs360.eventtracker.util.ReminderScheduler
import com.cs360.eventtracker.util.SmsNotifier

// main screen, shows the logged in user's events in a grid. the events
// come from the SQLite database through EventRepository
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: EventAdapter
    private lateinit var eventRepository: EventRepository
    private lateinit var smsNotifier: SmsNotifier
    private lateinit var session: SessionManager
    private var userId = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        session = SessionManager(this)
        // shouldn't get here without logging in, but just in case
        if (!session.isLoggedIn) {
            goToLogin()
            return
        }
        userId = session.currentUserId

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        eventRepository = EventRepository(DatabaseHelper(this))
        smsNotifier = SmsNotifier(this, session, eventRepository)

        adapter = EventAdapter(
            onEditClicked = { event -> openEventDialog(event) },
            onDeleteClicked = { event -> deleteEvent(event) }
        )

        binding.recyclerEvents.layoutManager = GridLayoutManager(this, 2)
        binding.recyclerEvents.adapter = adapter

        binding.fabAddEvent.setOnClickListener { openEventDialog(null) }

        // make sure the daily reminder alarm exists (re-scheduling is harmless)
        ReminderScheduler.scheduleDaily(this)
    }

    override fun onResume() {
        super.onResume()
        if (!session.isLoggedIn) return
        // reload whenever we come back to this screen
        refreshList()
        smsNotifier.sendTodayReminders(userId)
    }

    private fun openEventDialog(event: Event?) {
        AddEditEventDialogFragment(existingEvent = event) { title, date, time, description ->
            if (event != null) {
                eventRepository.updateEvent(event.id, title, date, time, description)
            } else {
                eventRepository.addEvent(userId, title, date, time, description)
            }
            refreshList()
            // if the event is for today we can text about it right away
            smsNotifier.sendTodayReminders(userId)
        }.show(supportFragmentManager, "AddEditEvent")
    }

    private fun deleteEvent(event: Event) {
        eventRepository.deleteEvent(event.id)
        refreshList()
    }

    private fun refreshList() {
        val events = eventRepository.getEvents(userId)
        adapter.submitList(events)
        val isEmpty = events.isEmpty()
        binding.layoutEmptyState.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.recyclerEvents.visibility = if (isEmpty) View.INVISIBLE else View.VISIBLE
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_notifications -> {
                startActivity(Intent(this, NotificationsActivity::class.java))
                true
            }
            R.id.action_logout -> {
                session.logOut()
                goToLogin()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
