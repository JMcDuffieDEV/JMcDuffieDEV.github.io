package com.cs360.eventtracker.ui

import android.Manifest
import android.content.res.ColorStateList
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.cs360.eventtracker.R
import com.cs360.eventtracker.container
import com.cs360.eventtracker.domain.EventValidator
import com.cs360.eventtracker.data.SessionManager
import com.cs360.eventtracker.databinding.ActivityNotificationsBinding
import com.cs360.eventtracker.util.SmsNotifier

// screen where the user turns SMS reminders on or off. turning them on asks
// for the SEND_SMS permission. if they say no it just shows reminders are
// off and the rest of the app keeps working
class NotificationsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNotificationsBinding
    private lateinit var session: SessionManager
    private lateinit var smsNotifier: SmsNotifier
    private var userId = -1L

    private val requestSmsPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            saveAndEnable()
        } else {
            // they said no so make sure reminders stay off
            session.saveSmsSettings(userId, false, currentPhoneInput())
            updateUi()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotificationsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        session = container.session
        userId = session.currentUserId
        smsNotifier = container.smsNotifier

        binding.editPhone.setText(session.getPhoneNumber(userId))
        binding.buttonEnableSms.setOnClickListener { onToggleClicked() }
    }

    override fun onResume() {
        super.onResume()
        // re-check every time they come back to this screen, in case they
        // changed the permission from app settings while they were away
        updateUi()
    }

    private fun onToggleClicked() {
        if (smsNotifier.canSend(userId)) {
            // it's on right now so turn it off (keep the number saved)
            session.saveSmsSettings(userId, false, currentPhoneInput())
            updateUi()
            return
        }

        if (currentPhoneInput().isBlank()) {
            binding.layoutPhone.error = getString(R.string.error_phone_required)
            return
        }
        binding.layoutPhone.error = null

        if (!EventValidator.isPlausiblePhone(currentPhoneInput())) {
            binding.layoutPhone.error = getString(R.string.error_phone_invalid)
            return
        }

        if (smsNotifier.hasPermission()) {
            saveAndEnable()
        } else {
            requestSmsPermission.launch(Manifest.permission.SEND_SMS)
        }
    }

    private fun saveAndEnable() {
        session.saveSmsSettings(userId, true, currentPhoneInput())
        updateUi()
    }

    private fun currentPhoneInput(): String = binding.editPhone.text?.toString().orEmpty().trim()

    // updates the status text and button for on vs off
    private fun updateUi() {
        val enabled = smsNotifier.canSend(userId)
        if (enabled) {
            binding.textPermissionStatus.setText(R.string.status_permission_granted)
            binding.imageStatusIcon.setImageResource(R.drawable.ic_check_circle)
            binding.imageStatusIcon.imageTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.success))
            binding.buttonEnableSms.setText(R.string.action_disable_sms)
        } else {
            binding.textPermissionStatus.setText(R.string.status_permission_denied)
            binding.imageStatusIcon.setImageResource(R.drawable.ic_cancel)
            binding.imageStatusIcon.imageTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.text_secondary))
            binding.buttonEnableSms.setText(R.string.action_enable_sms)
        }
    }
}
