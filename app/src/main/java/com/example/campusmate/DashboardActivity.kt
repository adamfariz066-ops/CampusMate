package com.example.campusmate

import android.content.Intent
import android.os.Bundle
import androidx.core.view.isVisible
import com.example.campusmate.databinding.ActivityDashboardBinding
import kotlinx.coroutines.Job

class DashboardActivity : BaseActivity() {

    private lateinit var b: ActivityDashboardBinding
    private var loading: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityDashboardBinding.inflate(layoutInflater)
        setScreen(b.root, b.toolbar, canGoBack = false)

        b.toolbar.setOnMenuItemClickListener { startActivity(Intent(this, ProfileActivity::class.java)); true }
        b.cardStudy.setOnClickListener { openMap(Category.STUDY) }
        b.cardFacility.setOnClickListener { openMap(Category.FACILITY) }
        b.cardIssue.setOnClickListener { openMap(Category.ISSUE) }
        b.btnMap.setOnClickListener { openMap(null) }
        b.btnAdd.setOnClickListener { startActivity(RecordFormActivity.addIntent(this, null)) }
        b.btnMine.setOnClickListener { startActivity(RecordListActivity.intent(this, mine = true)) }
        b.btnReview.setOnClickListener { startActivity(RecordListActivity.intent(this, mine = false)) }
    }

    override fun onStart() {
        super.onStart()
        if (!isFinishing) load()
    }

    private fun openMap(category: Category?) = startActivity(MapActivity.intent(this, category))

    private fun load() {
        loading?.cancel()
        b.error.hide()
        b.progress.showProgress(true)
        loading = callApi(onError = {
            b.progress.showProgress(false)
            b.error.show(R.string.load_failed, it.message, onRetry = ::load)
        }) {
            val profile = ApiClient.profile()
            b.tvWelcome.text = getString(R.string.welcome, profile.displayName)
            b.btnReview.isVisible = profile.isAdmin

            val counts = ApiClient.records().groupingBy { it.category }.eachCount()
            mapOf(Category.STUDY to b.countStudy, Category.FACILITY to b.countFacility, Category.ISSUE to b.countIssue)
                .forEach { (category, view) ->
                    val count = counts[category] ?: 0
                    view.text = resources.getQuantityString(R.plurals.record_count, count, count)
                }
            b.progress.showProgress(false)
        }
    }
}
