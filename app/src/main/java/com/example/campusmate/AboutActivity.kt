package com.example.campusmate

import android.os.Bundle
import com.example.campusmate.databinding.ActivityAboutBinding

class AboutActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val b = ActivityAboutBinding.inflate(layoutInflater)
        setScreen(b.root, b.toolbar)
        b.tvVersion.text = getString(R.string.version, BuildConfig.VERSION_NAME)
    }
}
