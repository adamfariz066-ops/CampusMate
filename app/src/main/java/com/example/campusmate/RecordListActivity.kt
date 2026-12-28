package com.example.campusmate

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.example.campusmate.databinding.ActivityRecordListBinding
import com.example.campusmate.databinding.ItemRecordBinding
import kotlinx.coroutines.Job

/** One list for two uses: "My records" for everyone, and "Reports" for administrators. */
class RecordListActivity : BaseActivity() {

    private lateinit var b: ActivityRecordListBinding
    private val adapter = RecordAdapter { startActivity(RecordDetailActivity.intent(this, it.id)) }
    private var mine = true
    private var status: Status? = null
    private var loading: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityRecordListBinding.inflate(layoutInflater)
        setScreen(b.root, b.toolbar)

        mine = intent.getBooleanExtra(EXTRA_MINE, true)
        status = savedInstanceState?.getString(KEY_STATUS)?.let(Status::valueOf)
        b.toolbar.setTitle(if (mine) R.string.my_records else R.string.reports)
        b.toolbar.setOnMenuItemClickListener { load(); true }
        b.list.adapter = adapter
        b.chipsStatus.setFilters(listOf(null) + Status.entries, status, { it?.label ?: R.string.all }) {
            status = it
            load()
        }
    }

    override fun onStart() {
        super.onStart()
        if (!isFinishing) load()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_STATUS, status?.name)
    }

    private fun load() {
        loading?.cancel()
        b.error.hide()
        b.progress.showProgress(true)
        loading = callApi(onError = {
            b.progress.showProgress(false)
            b.error.show(R.string.load_failed, it.message, onRetry = ::load)
        }) {
            val records = ApiClient.records(status = status, mine = mine)
            adapter.show(records)
            b.tvEmpty.setText(if (mine && status == null) R.string.my_records_empty else R.string.nothing_found)
            b.tvEmpty.isVisible = records.isEmpty()
            b.progress.showProgress(false)
        }
    }

    companion object {
        private const val EXTRA_MINE = "mine"
        private const val KEY_STATUS = "status"

        fun intent(context: Context, mine: Boolean): Intent =
            Intent(context, RecordListActivity::class.java).putExtra(EXTRA_MINE, mine)
    }
}

private class RecordAdapter(private val onTap: (CampusRecord) -> Unit) : RecyclerView.Adapter<RecordAdapter.Holder>() {

    class Holder(val b: ItemRecordBinding) : RecyclerView.ViewHolder(b.root)

    private var records = emptyList<CampusRecord>()

    @Suppress("NotifyDataSetChanged") // the whole list is replaced on every load
    fun show(newRecords: List<CampusRecord>) {
        records = newRecords
        notifyDataSetChanged()
    }

    override fun getItemCount() = records.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemRecordBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val record = records[position]
        holder.b.icon.setImageResource(record.category.icon)
        holder.b.tvTitle.text = record.title
        holder.b.tvCategory.showCategoryAndStatus(record)
        holder.b.tvPlace.text = holder.b.root.context.getString(R.string.place_and_date, record.locationName, record.dateText)
        holder.b.root.setOnClickListener { onTap(record) }
    }
}
