package ca.thibaut.irccmonitor.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView
import ca.thibaut.irccmonitor.R
import ca.thibaut.irccmonitor.data.HistoryItem
import java.text.DateFormat
import java.util.Date

/** Adapter for the custom notification history rows. */
class HistoryAdapter(private val context: Context) : BaseAdapter() {

    private val inflater = LayoutInflater.from(context)
    private var items: List<HistoryItem> = emptyList()

    fun setItems(newItems: List<HistoryItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun getItemOrNull(position: Int): HistoryItem? = items.getOrNull(position)

    override fun getCount(): Int = items.size

    override fun getItem(position: Int): HistoryItem = items[position]

    override fun getItemId(position: Int): Long = items[position].dedupeKey.hashCode().toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: inflater.inflate(R.layout.item_history, parent, false)
        val holder = view.tag as? ViewHolder ?: ViewHolder(
            view.findViewById(R.id.text_history_title),
            view.findViewById(R.id.text_history_detected),
        ).also { view.tag = it }

        val item = items[position]
        holder.title.text = item.title
        val detected = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(item.detectedAt))
        holder.detected.text = context.getString(R.string.history_detected_format, detected)
        return view
    }

    private class ViewHolder(val title: TextView, val detected: TextView)
}
