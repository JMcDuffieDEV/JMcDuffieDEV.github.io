package com.cs360.eventtracker.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import com.cs360.eventtracker.R
import com.cs360.eventtracker.databinding.DialogAddEditEventBinding
import com.cs360.eventtracker.model.Event
import java.util.Calendar

// popup for adding a new event or editing one that already exists.
// if existingEvent is null we're adding, otherwise we're editing and
// pre-fill the fields with its info. onSave just hands the values back
// to MainActivity, which saves them through EventRepository
class AddEditEventDialogFragment(
    private val existingEvent: Event? = null,
    private val onSave: (title: String, date: String, time: String, description: String) -> Unit
) : DialogFragment() {

    private var _binding: DialogAddEditEventBinding? = null
    private val binding get() = _binding!!

    private val calendar = Calendar.getInstance()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogAddEditEventBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val isEditing = existingEvent != null
        binding.textDialogTitle.setText(
            if (isEditing) R.string.title_edit_event else R.string.title_new_event
        )

        existingEvent?.let { event ->
            binding.editEventTitle.setText(event.title)
            binding.editEventDate.setText(event.date)
            binding.editEventTime.setText(event.time)
            binding.editEventDescription.setText(event.description)
        }

        binding.editEventDate.setOnClickListener { showDatePicker() }
        binding.layoutEventDate.setEndIconOnClickListener { showDatePicker() }

        binding.editEventTime.setOnClickListener { showTimePicker() }
        binding.layoutEventTime.setEndIconOnClickListener { showTimePicker() }

        binding.buttonCancel.setOnClickListener { dismiss() }

        binding.buttonSave.setOnClickListener {
            val title = binding.editEventTitle.text?.toString().orEmpty()
            val date = binding.editEventDate.text?.toString().orEmpty()
            val time = binding.editEventTime.text?.toString().orEmpty()
            val description = binding.editEventDescription.text?.toString().orEmpty()

            // basic required-field check before we let them save
            var hasError = false
            if (title.isBlank()) {
                binding.layoutEventTitle.error = getString(R.string.label_event_title)
                hasError = true
            } else {
                binding.layoutEventTitle.error = null
            }
            if (date.isBlank()) {
                binding.layoutEventDate.error = getString(R.string.hint_pick_date)
                hasError = true
            } else {
                binding.layoutEventDate.error = null
            }
            if (time.isBlank()) {
                binding.layoutEventTime.error = getString(R.string.hint_pick_time)
                hasError = true
            } else {
                binding.layoutEventTime.error = null
            }
            if (hasError) return@setOnClickListener

            onSave(title, date, time, description)
            dismiss()
        }
    }

    private fun showDatePicker() {
        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                calendar.set(year, month, dayOfMonth)
                binding.editEventDate.setText(
                    android.text.format.DateFormat.format("MMM d, yyyy", calendar)
                )
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun showTimePicker() {
        TimePickerDialog(
            requireContext(),
            { _, hourOfDay, minute ->
                calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                calendar.set(Calendar.MINUTE, minute)
                binding.editEventTime.setText(
                    android.text.format.DateFormat.format("h:mm a", calendar)
                )
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            false
        ).show()
    }

    // without this the popup shrinks to a thin box on some screens and the
    // Save button ends up cut off, so make it 90% of the screen width
    override fun onStart() {
        super.onStart()
        val width = (resources.displayMetrics.widthPixels * DIALOG_WIDTH_PERCENT).toInt()
        dialog?.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val DIALOG_WIDTH_PERCENT = 0.9
    }
}
