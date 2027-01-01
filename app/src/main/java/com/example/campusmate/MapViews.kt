package com.example.campusmate

import androidx.appcompat.content.res.AppCompatResources
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker

/** Where the map opens before there is anything to show: UiTM Kampus Kuala Terengganu. Change this to your own campus. */
val CAMPUS_CENTRE = GeoPoint(5.2625, 103.1655)

/**
 * The same map as osmdroid's own MAPNIK source, but without FLAG_USER_AGENT_NORMALIZED. That flag replaces the name set in
 * [CampusMateApp] with the package name, and OpenStreetMap blocks "com.example..." names.
 */
private val OPEN_STREET_MAP = XYTileSource(
    "OpenStreetMap", 0, 19, 256, ".png",
    arrayOf("https://tile.openstreetmap.org/"),
    "© OpenStreetMap contributors",
    TileSourcePolicy(
        2,
        TileSourcePolicy.FLAG_NO_BULK or TileSourcePolicy.FLAG_NO_PREVENTIVE or TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL,
    ),
)

fun MapView.setUp(lifecycle: Lifecycle) {
    setTileSource(OPEN_STREET_MAP)
    setMultiTouchControls(true)
    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
    minZoomLevel = 3.0
    isTilesScaledToDpi = true
    overlays.add(CopyrightOverlay(context)) // "© OpenStreetMap contributors"
    controller.setZoom(17.5)
    controller.setCenter(CAMPUS_CENTRE)
    lifecycle.addObserver(object : DefaultLifecycleObserver {
        override fun onResume(owner: LifecycleOwner) = this@setUp.onResume()
        override fun onPause(owner: LifecycleOwner) = this@setUp.onPause()
    })
}

fun MapView.addPin(point: GeoPoint, category: Category?, onTap: () -> Unit = {}): Marker {
    val marker = Marker(this)
    marker.position = point
    marker.icon = AppCompatResources.getDrawable(context, category?.icon ?: R.drawable.ic_marker_plain)
    marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
    marker.setOnMarkerClickListener { _, _ -> onTap(); true }
    overlays.add(marker)
    invalidate()
    return marker
}
