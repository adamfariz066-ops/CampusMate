package com.example.campusmate

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.campusmate.databinding.ActivityMapBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker

class MapActivity : BaseActivity() {

    private lateinit var b: ActivityMapBinding
    private var category: Category? = null
    private var status: Status? = null
    private var loading: Job? = null
    private var moveToRecords = true
    private var myLocation: GeoPoint? = null // kept only while this screen is open, never sent to the server

    private val askPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            if (granted.values.any { it }) {
                findMe()
            } else {
                // Android stops showing its dialog after two refusals; then only Settings can turn it on.
                val blocked = !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                showLocationProblem(R.string.map_location_denied, offerSettings = blocked)
            }
        }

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
        b.btnMyLocation.setOnClickListener {
            if (LocationHelper.isAllowed(this)) findMe() else askPermission.launch(LocationHelper.PERMISSIONS)
        }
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
        showMyLocation()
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

    /** Reads the location once and moves the map there. */
    private fun findMe() {
        b.btnMyLocation.isEnabled = false
        b.btnMyLocation.setText(R.string.finding_location)
        lifecycleScope.launch {
            val found = LocationHelper.currentLocation(this@MapActivity)
            b.btnMyLocation.isEnabled = true
            b.btnMyLocation.setText(R.string.my_location)
            if (found == null) {
                showLocationProblem(R.string.map_location_unavailable, offerSettings = false)
                return@launch
            }
            myLocation = found
            moveToRecords = false // records that finish loading later must not move the map away again
            showMyLocation()
            b.map.controller.setZoom(17.5)
            b.map.controller.animateTo(found)
        }
    }

    private fun showMyLocation() {
        val point = myLocation ?: return
        b.map.overlays.removeAll { it is Marker && it.id == MY_LOCATION }
        val dot = b.map.addPin(point, null)
        dot.id = MY_LOCATION
        dot.icon = AppCompatResources.getDrawable(this, R.drawable.ic_my_location)
        dot.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        // The dot must not block taps on a record at the same place.
        dot.setOnMarkerClickListener { _, _ -> false }
    }

    private fun showLocationProblem(@StringRes message: Int, offerSettings: Boolean) {
        val bar = Snackbar.make(b.root, message, Snackbar.LENGTH_LONG).setAnchorView(b.mapButtons)
        if (offerSettings) {
            bar.setAction(R.string.open_settings) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            }
        }
        bar.show()
    }

    companion object {
        private const val MY_LOCATION = "my_location"
        private const val KEY_CATEGORY = "category"
        private const val KEY_STATUS = "status"

        fun intent(context: Context, category: Category?): Intent =
            Intent(context, MapActivity::class.java).putExtra(KEY_CATEGORY, category?.name)
    }
}
