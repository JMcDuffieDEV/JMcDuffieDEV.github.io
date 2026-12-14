package com.cs360.eventtracker.ui

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.cs360.eventtracker.R
import android.widget.Toast
import com.cs360.eventtracker.container
import com.cs360.eventtracker.data.SessionManager
import com.cs360.eventtracker.service.EventService
import com.cs360.eventtracker.service.SaveResult
import com.cs360.eventtracker.databinding.ActivityMainBinding
import com.cs360.eventtracker.model.Event
import com.cs360.eventtracker.util.ReminderScheduler
import com.cs360.eventtracker.util.SmsNotifier

// main screen, shows the logged in user's events in a grid. the events
// come from the SQLite database through EventService
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: EventAdapter
    private lateinit var eventService: EventService
    private lateinit var smsNotifier: SmsNotifier
    private lateinit var session: SessionManager
    private var userId = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        session = container.session
        // shouldn't get here without logging in, but just in case
        if (!session.isLoggedIn) {
            goToLogin()
            return
        }
        userId = session.currentUserId

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        eventService = container.eventService
        smsNotifier = container.smsNotifier

        adapter = EventAdapter(
            onEditClicked = { event -> openEventDialog(event) },
            onDeleteClicked = { event -> deleteEvent(event) }
        )

        binding.recyclerEvents.layoutManager = GridLayoutManager(this, 2)
        binding.recyclerEvents.adapter = adapter

        // set up on every create, not just the first, so the result still gets
        // here if the screen was rotated while the dialog was open
        supportFragmentManager.setFragmentResultListener(
            AddEditEventDialogFragment.REQUEST_KEY, this
        ) { _, result -> onDialogResult(result) }

        binding.fabAddEvent.setOnClickListener { openEventDialog(null) }

        // make sure the daily reminder alarm exists (re-scheduling is harmless)
        ReminderScheduler.scheduleHourly(this)
    }

    override fun onResume() {
        super.onResume()
        if (!session.isLoggedIn) return
        // reload whenever we come back to this screen
        refreshList()
        smsNotifier.sendDueReminders(userId)
    }

    private fun openEventDialog(event: Event?) {
        AddEditEventDialogFragment.newInstance(event)
            .show(supportFragmentManager, "AddEditEvent")
    }

    // the dialog already checked the fields, but EventService checks again and
    // it's the one that tells us if the save actually worked
    private fun onDialogResult(result: Bundle) {
        val eventId = result.getLong(AddEditEventDialogFragment.ARG_EVENT_ID)
        val title = result.getString(AddEditEventDialogFragment.ARG_TITLE).orEmpty()
        val date = result.getString(AddEditEventDialogFragment.ARG_DATE).orEmpty()
        val time = result.getString(AddEditEventDialogFragment.ARG_TIME).orEmpty()
        val description = result.getString(AddEditEventDialogFragment.ARG_DESCRIPTION).orEmpty()

        val outcome = if (eventId == AddEditEventDialogFragment.NEW_EVENT) {
            eventService.addEvent(userId, title, date, time, description)
        } else {
            eventService.updateEvent(userId, eventId, title, date, time, description)
        }

        when (outcome) {
            is SaveResult.Saved -> {
                refreshList()
                // if the event is already due we can text about it right away
                smsNotifier.sendDueReminders(userId)
            }
            is SaveResult.Invalid -> toast(R.string.error_event_invalid)
            is SaveResult.Failed -> toast(R.string.error_event_save_failed)
        }
    }

    private fun deleteEvent(event: Event) {
        if (!eventService.deleteEvent(userId, event.id)) toast(R.string.error_event_delete_failed)
        refreshList()
    }

    private fun toast(messageRes: Int) =
        Toast.makeText(this, messageRes, Toast.LENGTH_LONG).show()

    private fun refreshList() {
        val events = eventService.getEvents(userId)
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
