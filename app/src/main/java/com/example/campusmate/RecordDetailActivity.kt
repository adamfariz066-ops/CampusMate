package com.example.campusmate

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import androidx.core.view.isVisible
import com.example.campusmate.databinding.ActivityRecordDetailBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker

/** Shows one record. The owner can also edit or delete it, and an administrator can change its status. */
class RecordDetailActivity : BaseActivity() {

    private lateinit var b: ActivityRecordDetailBinding
    private val recordId by lazy { intent.getIntExtra(EXTRA_ID, 0) }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityRecordDetailBinding.inflate(layoutInflater)
        setScreen(b.root, b.toolbar)
        b.map.setUp(lifecycle)
        b.map.setOnTouchListener { _, _ -> true } // a preview only, so scrolling the page never moves it
        b.btnEdit.setOnClickListener { startActivity(RecordFormActivity.editIntent(this, recordId)) }
        b.btnDelete.setOnClickListener { confirmDelete() }
        b.btnSave.setOnClickListener { saveStatus() }
    }

    override fun onStart() {
        super.onStart()
        if (!isFinishing) load()
    }

    private fun load() {
        b.loadError.hide()
        b.progress.showProgress(true)
        callApi(onError = {
            b.progress.showProgress(false)
            b.loadError.show(R.string.load_failed, it.message, onRetry = ::load)
        }) {
            show(ApiClient.record(recordId))
            b.progress.showProgress(false)
        }
    }

    private fun show(record: CampusRecord) {
        b.tvTitle.text = record.title
        b.tvCategory.showCategoryAndStatus(record)
        b.tvPlace.text = record.locationName
        b.tvGps.text = getString(R.string.coordinates, record.latitude, record.longitude)
        b.tvAuthor.text = getString(R.string.by_author, record.createdBy, record.dateText)
        b.tvDescription.text = record.description

        val point = GeoPoint(record.latitude, record.longitude)
        b.map.overlays.removeAll { it is Marker }
        b.map.addPin(point, record.category)
        b.map.controller.setZoom(17.5)
        b.map.controller.setCenter(point)

        val labels = Status.entries.map { getString(it.label) }
        b.ddStatus.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, labels))
        b.ddStatus.setText(getString(record.status.label), false)
        b.adminPanel.isVisible = record.canUpdateStatus
        b.ownerPanel.isVisible = record.isOwner
        b.content.isVisible = true
    }

    private fun saveStatus() {
        val status = Status.entries.first { getString(it.label) == b.ddStatus.text.toString() }
        b.error.hide()
        setSaving(true)
        callApi(onError = {
            setSaving(false)
            b.btnSave.isEnabled = false // the error card decides what happens next, as in the proposal sketch
            b.error.show(R.string.save_failed, it.message, onCancel = { b.btnSave.isEnabled = true }, onRetry = ::saveStatus)
        }) {
            show(ApiClient.updateStatus(recordId, status))
            setSaving(false)
            Snackbar.make(b.root, R.string.status_saved, Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun setSaving(saving: Boolean) {
        b.progress.showProgress(saving)
        b.btnSave.isEnabled = !saving
        b.tilStatus.isEnabled = !saving
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_question)
            .setMessage(R.string.delete_warning)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ -> delete() }
            .show()
    }

    private fun delete() {
        b.loadError.hide()
        b.progress.showProgress(true)
        b.btnDelete.isEnabled = false
        callApi(onError = {
            b.progress.showProgress(false)
            b.btnDelete.isEnabled = true
            b.loadError.show(R.string.delete_failed, it.message, onCancel = {}, onRetry = ::delete)
        }) {
            ApiClient.delete(recordId)
            finish()
        }
    }

    companion object {
        private const val EXTRA_ID = "id"

        fun intent(context: Context, id: Int): Intent =
            Intent(context, RecordDetailActivity::class.java).putExtra(EXTRA_ID, id)
    }
}
