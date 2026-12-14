package com.cs360.eventtracker.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.cs360.eventtracker.R
import com.cs360.eventtracker.databinding.DialogAddEditEventBinding
import com.cs360.eventtracker.domain.EventValidator
import com.cs360.eventtracker.domain.Field
import com.cs360.eventtracker.domain.ValidationError
import com.cs360.eventtracker.model.Event
import com.cs360.eventtracker.util.EventDates
import java.time.LocalDate
import java.time.LocalTime

// popup for adding a new event or editing one that already exists.
// it used to take a lambda in the constructor, but after a rotation Android
// rebuilds the fragment with the empty constructor, so the lambda was gone and
// it would have crashed. now the event being edited goes in the arguments
// bundle (which Android saves and restores) and the result goes back through
// the FragmentManager result API, which MainActivity sets up every time it's created
class AddEditEventDialogFragment : DialogFragment() {

    private var _binding: DialogAddEditEventBinding? = null
    private val binding get() = _binding!!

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

        val args = requireArguments()
        val eventId = args.getLong(ARG_EVENT_ID, NEW_EVENT)
        val isEditing = eventId != NEW_EVENT
        binding.textDialogTitle.setText(
            if (isEditing) R.string.title_edit_event else R.string.title_new_event
        )

        // only fill these in the first time. after a rotation the fields restore
        // themselves and filling them again would wipe out what the user typed
        if (savedInstanceState == null && isEditing) {
            binding.editEventTitle.setText(args.getString(ARG_TITLE))
            binding.editEventDate.setText(args.getString(ARG_DATE))
            binding.editEventTime.setText(args.getString(ARG_TIME))
            binding.editEventDescription.setText(args.getString(ARG_DESCRIPTION))
        }

        binding.editEventDate.setOnClickListener { showDatePicker() }
        binding.layoutEventDate.setEndIconOnClickListener { showDatePicker() }

        binding.editEventTime.setOnClickListener { showTimePicker() }
        binding.layoutEventTime.setEndIconOnClickListener { showTimePicker() }

        binding.buttonCancel.setOnClickListener { dismiss() }
        binding.buttonSave.setOnClickListener { trySave(eventId) }
    }

    private fun trySave(eventId: Long) {
        val title = binding.editEventTitle.text?.toString().orEmpty()
        val date = binding.editEventDate.text?.toString().orEmpty()
        val time = binding.editEventTime.text?.toString().orEmpty()
        val description = binding.editEventDescription.text?.toString().orEmpty()

        // the dialog only shows the problems. the actual rules are in
        // EventValidator and EventService checks again before saving
        val result = EventValidator.validate(title, date, time, description)
        binding.layoutEventTitle.error = errorText(Field.TITLE, result.errors[Field.TITLE])
        binding.layoutEventDate.error = errorText(Field.DATE, result.errors[Field.DATE])
        binding.layoutEventTime.error = errorText(Field.TIME, result.errors[Field.TIME])
        binding.layoutEventDescription.error =
            errorText(Field.DESCRIPTION, result.errors[Field.DESCRIPTION])
        if (!result.isValid) return

        parentFragmentManager.setFragmentResult(
            REQUEST_KEY,
            bundleOf(
                ARG_EVENT_ID to eventId,
                ARG_TITLE to title,
                ARG_DATE to date,
                ARG_TIME to time,
                ARG_DESCRIPTION to description
            )
        )
        dismiss()
    }

    private fun errorText(field: Field, error: ValidationError?): String? = when (error) {
        null -> null
        ValidationError.REQUIRED -> getString(
            when (field) {
                Field.TITLE -> R.string.error_title_required
                Field.DATE -> R.string.hint_pick_date
                else -> R.string.hint_pick_time
            }
        )
        ValidationError.TOO_LONG -> when (field) {
            Field.TITLE -> getString(R.string.error_title_too_long, EventValidator.MAX_TITLE_LENGTH)
            else -> getString(R.string.error_description_too_long, EventValidator.MAX_DESCRIPTION_LENGTH)
        }
        ValidationError.BAD_DATE -> getString(R.string.error_date_invalid)
        ValidationError.BAD_TIME -> getString(R.string.error_time_invalid)
    }

    // start the pickers on what's already in the field so editing an event
    // doesn't jump back to today's date
    private fun showDatePicker() {
        val start = EventDates.parseDate(binding.editEventDate.text?.toString().orEmpty())
            ?: LocalDate.now()
        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                // the picker counts months from 0 but LocalDate counts from 1
                binding.editEventDate.setText(
                    EventDates.formatDate(LocalDate.of(year, month + 1, dayOfMonth))
                )
            },
            start.year, start.monthValue - 1, start.dayOfMonth
        ).show()
    }

    private fun showTimePicker() {
        val start = EventDates.parseTime(binding.editEventTime.text?.toString().orEmpty())
            ?: LocalTime.now()
        TimePickerDialog(
            requireContext(),
            { _, hourOfDay, minute ->
                binding.editEventTime.setText(
                    EventDates.formatTime(LocalTime.of(hourOfDay, minute))
                )
            },
            start.hour, start.minute, false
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

    companion object {
        const val REQUEST_KEY = "add_edit_event"
        const val ARG_EVENT_ID = "event_id"
        const val ARG_TITLE = "title"
        const val ARG_DATE = "date"
        const val ARG_TIME = "time"
        const val ARG_DESCRIPTION = "description"
        const val NEW_EVENT = -1L
        private const val DIALOG_WIDTH_PERCENT = 0.9

        // pass null to add a new event, or an event to edit it
        fun newInstance(event: Event?) = AddEditEventDialogFragment().apply {
            arguments = bundleOf(
                ARG_EVENT_ID to (event?.id ?: NEW_EVENT),
                ARG_TITLE to event?.title,
                ARG_DATE to event?.date,
                ARG_TIME to event?.time,
                ARG_DESCRIPTION to event?.description
            )
        }
    }
}
