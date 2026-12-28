package com.example.campusmate

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.view.isVisible
import com.example.campusmate.databinding.ActivityMapBinding
import kotlinx.coroutines.Job
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker

class MapActivity : BaseActivity() {

    private lateinit var b: ActivityMapBinding
    private var category: Category? = null
    private var status: Status? = null
    private var loading: Job? = null
    private var moveToRecords = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMapBinding.inflate(layoutInflater)
        setScreen(b.root, b.toolbar)

        val saved = savedInstanceState ?: intent.extras
        category = saved?.getString(KEY_CATEGORY)?.let(Category::valueOf)
        status = saved?.getString(KEY_STATUS)?.let(Status::valueOf)

        b.map.setUp(lifecycle)
        b.chipsCategory.setFilters(listOf(null) + Category.entries, category, { it?.label ?: R.string.all }) {
            category = it
            applyFilter()
        }
        b.chipsStatus.setFilters(listOf(null) + Status.entries, status, { it?.label ?: R.string.any_status }) {
            status = it
            applyFilter()
        }
        b.toolbar.setOnMenuItemClickListener { load(); true }
        b.btnAdd.setOnClickListener { startActivity(RecordFormActivity.addIntent(this, category)) }
    }

    /** Runs on return from the add and detail screens too, so new and changed records appear straight away. */
    override fun onStart() {
        super.onStart()
        if (!isFinishing) load()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_CATEGORY, category?.name)
        outState.putString(KEY_STATUS, status?.name)
    }

    private fun applyFilter() {
        moveToRecords = true
        load()
    }

    private fun load() {
        loading?.cancel()
        b.error.hide()
        b.cardMessage.isVisible = false
        b.progress.showProgress(true)
        loading = callApi(onError = {
            b.progress.showProgress(false)
            b.error.show(R.string.load_failed, it.message, onRetry = ::load)
        }) {
            showRecords(ApiClient.records(category, status))
            b.progress.showProgress(false)
        }
    }

    private fun showRecords(records: List<CampusRecord>) {
        b.map.overlays.removeAll { it is Marker }
        records.forEach { record ->
            b.map.addPin(GeoPoint(record.latitude, record.longitude), record.category) {
                startActivity(RecordDetailActivity.intent(this, record.id))
            }.title = record.title
        }
        b.map.invalidate()

        b.tvMessage.setText(R.string.nothing_found)
        b.cardMessage.isVisible = records.isEmpty()
        // Keep the user's own view of the map when they only refresh or come back from another screen.
        if (records.isNotEmpty() && moveToRecords) {
            moveToRecords = false
            val area = BoundingBox.fromGeoPoints(records.map { GeoPoint(it.latitude, it.longitude) })
            val border = (64 * resources.displayMetrics.density).toInt()
            b.map.post { b.map.zoomToBoundingBox(area, false, border, 18.0, null) }
        }
    }

    companion object {
        private const val KEY_CATEGORY = "category"
        private const val KEY_STATUS = "status"

        fun intent(context: Context, category: Category?): Intent =
            Intent(context, MapActivity::class.java).putExtra(KEY_CATEGORY, category?.name)
    }
}
