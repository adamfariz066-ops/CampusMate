package com.example.campusmate

import android.app.Application
import org.osmdroid.config.Configuration

class CampusMateApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        // The OpenStreetMap tile policy requires each app to identify itself.
        Configuration.getInstance().userAgentValue = "CampusMate/${BuildConfig.VERSION_NAME} (Android)"
    }
}
