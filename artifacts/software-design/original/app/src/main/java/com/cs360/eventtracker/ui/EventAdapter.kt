package com.cs360.eventtracker.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.cs360.eventtracker.databinding.ItemEventBinding
import com.cs360.eventtracker.model.Event

class EventAdapter(
    private val onEditClicked: (Event) -> Unit,
    private val onDeleteClicked: (Event) -> Unit
) : RecyclerView.Adapter<EventAdapter.EventViewHolder>() {

    private val events = mutableListOf<Event>()

    fun submitList(newEvents: List<Event>) {
        events.clear()
        events.addAll(newEvents)
        // using notifyDataSetChanged for now, could switch to DiffUtil later
        // but the list is tiny so it doesn't matter much
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EventViewHolder {
        val binding = ItemEventBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return EventViewHolder(binding)
    }

    override fun onBindViewHolder(holder: EventViewHolder, position: Int) {
        holder.bind(events[position])
    }

    override fun getItemCount(): Int = events.size

    inner class EventViewHolder(private val binding: ItemEventBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(event: Event) {
            binding.textEventTitle.text = event.title
            binding.textEventDate.text = event.date
            binding.textEventTime.text = event.time
            binding.textEventDescription.text = event.description
            binding.chipToday.visibility = if (event.isToday) View.VISIBLE else View.GONE

            binding.buttonEdit.setOnClickListener { onEditClicked(event) }
            binding.buttonDelete.setOnClickListener { onDeleteClicked(event) }
        }
    }
}
