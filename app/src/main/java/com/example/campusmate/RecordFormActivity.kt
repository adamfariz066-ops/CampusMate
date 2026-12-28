package com.example.campusmate

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.campusmate.databinding.ActivityRecordFormBinding
import com.google.android.material.color.MaterialColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

/** Adds a new record, or edits the user's own record when opened with [editIntent]. */
class RecordFormActivity : BaseActivity() {

    private lateinit var b: ActivityRecordFormBinding
    private val editId by lazy { intent.getIntExtra(EXTRA_ID, 0) }
    private val isEditing get() = editId != 0

    private var category: Category? = null
    private var point: GeoPoint? = null
    private var suggestedLabel: String? = null // replaced with each new pin, unless the user typed their own
    private var locating: Job? = null
    private var labelling: Job? = null

    private val askPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            if (granted.values.any { it }) {
                captureLocation()
            } else {
                showLocationMessage(getString(R.string.location_denied), isError = true)
                // Android stops showing its dialog after two refusals; then only Settings can turn it on.
                b.btnSettings.isVisible = !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityRecordFormBinding.inflate(layoutInflater)
        setScreen(b.root, b.toolbar)
        if (isEditing) {
            b.toolbar.setTitle(R.string.edit_record)
            b.btnSubmit.setText(R.string.save_changes)
        }

        setUpMap()
        b.ddCategory.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, Category.entries.map { getString(it.label) })
        )
        b.ddCategory.setOnItemClickListener { _, _, position, _ -> selectCategory(Category.entries[position]) }
        b.btnLocation.setOnClickListener { requestLocation() }
        b.btnSettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }
        b.btnSubmit.setOnClickListener { submit() }
        b.etTitle.doAfterTextChanged { b.tilTitle.error = null }
        b.etDescription.doAfterTextChanged { b.tilDescription.error = null }
        b.etLocationName.doAfterTextChanged { b.tilLocationName.error = null }

        if (savedInstanceState != null) {
            savedInstanceState.getString(KEY_CATEGORY)?.let { selectCategory(Category.valueOf(it)) }
            suggestedLabel = savedInstanceState.getString(KEY_SUGGESTED)
            if (savedInstanceState.containsKey(KEY_LATITUDE)) {
                placePin(GeoPoint(savedInstanceState.getDouble(KEY_LATITUDE), savedInstanceState.getDouble(KEY_LONGITUDE)))
            }
        } else if (isEditing) {
            loadRecord()
        } else {
            intent.getStringExtra(EXTRA_CATEGORY)?.let { selectCategory(Category.valueOf(it)) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_CATEGORY, category?.name)
        outState.putString(KEY_SUGGESTED, suggestedLabel)
        point?.let {
            outState.putDouble(KEY_LATITUDE, it.latitude)
            outState.putDouble(KEY_LONGITUDE, it.longitude)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setUpMap() {
        b.map.setUp(lifecycle)
        // Without this the page would scroll when the user tries to move the map.
        b.map.setOnTouchListener { view, _ -> view.parent.requestDisallowInterceptTouchEvent(true); false }
        b.map.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(tapped: GeoPoint): Boolean {
                locating?.cancel()
                setLocating(false)
                choosePlace(tapped)
                return true
            }

            override fun longPressHelper(tapped: GeoPoint) = false
        }))
    }

    private fun loadRecord() {
        b.content.isVisible = false
        b.progress.showProgress(true)
        callApi(onError = {
            b.progress.showProgress(false)
            b.loadError.show(R.string.load_failed, it.message, onRetry = ::loadRecord)
        }) {
            val record = ApiClient.record(editId)
            selectCategory(record.category)
            b.etTitle.setText(record.title)
            b.etDescription.setText(record.description)
            b.etLocationName.setText(record.locationName)
            placePin(GeoPoint(record.latitude, record.longitude))
            b.content.isVisible = true
            b.progress.showProgress(false)
        }
    }

    private fun selectCategory(selected: Category) {
        category = selected
        b.ddCategory.setText(getString(selected.label), false)
        b.tilCategory.error = null
        point?.let(::placePin) // redraw the pin in the colour of the new category
    }

    // --- Location

    private fun requestLocation() {
        val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        val granted = permissions.any {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) captureLocation() else askPermission.launch(permissions)
    }

    private fun captureLocation() {
        b.btnSettings.isVisible = false
        setLocating(true)
        showLocationMessage(getString(R.string.finding_location))
        locating = lifecycleScope.launch {
            val found = LocationHelper.currentLocation(this@RecordFormActivity)
            setLocating(false)
            if (found == null) showLocationMessage(getString(R.string.location_unavailable), isError = true) else choosePlace(found)
        }
    }

    private fun showLocationMessage(message: String, isError: Boolean = false) {
        b.tvLocationMessage.text = message
        val color = if (isError) androidx.appcompat.R.attr.colorError else com.google.android.material.R.attr.colorOnSurface
        b.tvLocationMessage.setTextColor(MaterialColors.getColor(b.tvLocationMessage, color))
    }

    private fun setLocating(active: Boolean) {
        b.progress.showProgress(active)
        b.btnLocation.isEnabled = !active
    }

    private fun choosePlace(place: GeoPoint) {
        showLocationMessage(getString(R.string.location_help))
        placePin(place)

        labelling?.cancel()
        val current = b.etLocationName.text.toString()
        if (current.isNotBlank() && current != suggestedLabel) return // the user typed this label
        // Clear the old suggestion now, so it is never submitted with the new coordinates.
        suggestedLabel = null
        b.etLocationName.setText("")
        labelling = lifecycleScope.launch {
            val name = LocationHelper.placeName(this@RecordFormActivity, place) ?: return@launch
            if (b.etLocationName.text.isNullOrBlank()) {
                suggestedLabel = name
                b.etLocationName.setText(name)
            }
        }
    }

    private fun placePin(place: GeoPoint) {
        point = place
        b.map.overlays.removeAll { it is Marker }
        b.map.addPin(place, category)
        b.map.controller.setCenter(place)
        b.tvGps.text = getString(R.string.coordinates, place.latitude, place.longitude)
        b.tvGps.isVisible = true
    }

    // --- Submit

    private fun submit() {
        val input = RecordInput(
            category = category,
            title = b.etTitle.text.toString(),
            description = b.etDescription.text.toString(),
            locationName = b.etLocationName.text.toString(),
            latitude = point?.latitude,
            longitude = point?.longitude,
        )
        b.error.hide()
        val missing = input.missingFields()
        showFieldErrors(missing.associateWith { getString(requiredMessage(it)) })
        if (missing.isNotEmpty()) return

        setSubmitting(true)
        callApi(onError = {
            setSubmitting(false)
            showFieldErrors(it.fields)
            // Retry resends the form as it is now, so corrections made in the meantime are included.
            b.error.show(R.string.save_failed, it.message, onCancel = {}, onRetry = ::submit)
        }) {
            if (isEditing) ApiClient.update(editId, input) else ApiClient.create(input)
            val message = if (isEditing) R.string.record_updated else R.string.record_added
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    @StringRes
    private fun requiredMessage(field: String) = when (field) {
        "category" -> R.string.error_category
        "latitude" -> R.string.error_location
        else -> R.string.error_required
    }

    private fun showFieldErrors(errors: Map<String, String>) {
        b.tilCategory.error = errors["category"]
        b.tilTitle.error = errors["title"]
        b.tilDescription.error = errors["description"]
        b.tilLocationName.error = errors["location_name"]
        (errors["latitude"] ?: errors["longitude"])?.let { showLocationMessage(it, isError = true) }

        val first = when {
            "category" in errors -> b.tilCategory
            "latitude" in errors || "longitude" in errors -> b.tvLocation
            "location_name" in errors -> b.tilLocationName
            "title" in errors -> b.tilTitle
            "description" in errors -> b.tilDescription
            else -> return
        }
        b.content.smoothScrollTo(0, first.top)
    }

    private fun setSubmitting(submitting: Boolean) {
        b.progress.showProgress(submitting)
        b.btnSubmit.isEnabled = !submitting
    }

    companion object {
        private const val EXTRA_ID = "id"
        private const val EXTRA_CATEGORY = "category"
        private const val KEY_CATEGORY = "category"
        private const val KEY_SUGGESTED = "suggested"
        private const val KEY_LATITUDE = "latitude"
        private const val KEY_LONGITUDE = "longitude"

        fun addIntent(context: Context, category: Category?): Intent =
            Intent(context, RecordFormActivity::class.java).putExtra(EXTRA_CATEGORY, category?.name)

        fun editIntent(context: Context, id: Int): Intent =
            Intent(context, RecordFormActivity::class.java).putExtra(EXTRA_ID, id)
    }
}
