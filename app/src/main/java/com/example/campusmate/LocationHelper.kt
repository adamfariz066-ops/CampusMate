package com.example.campusmate

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.common.api.ApiException as PlayServicesException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.osmdroid.util.GeoPoint
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume

object LocationHelper {

    val PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    /** Approximate location is enough to continue, so either permission counts. */
    fun isAllowed(context: Context): Boolean = PERMISSIONS.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /** Reads the location once. Call it only after the user granted permission. Returns null when unavailable. */
    @SuppressLint("MissingPermission")
    suspend fun currentLocation(context: Context): GeoPoint? {
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setDurationMillis(20_000)
            .setMaxUpdateAgeMillis(10_000)
            .build()
        return try {
            LocationServices.getFusedLocationProviderClient(context).getCurrentLocation(request, null).await()
                ?.let { GeoPoint(it.latitude, it.longitude) }
        } catch (e: PlayServicesException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    /** Looks up a readable name for the place, or returns null when there is none. */
    suspend fun placeName(context: Context, point: GeoPoint): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address = withTimeoutOrNull(8_000) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { result ->
                    geocoder.getFromLocation(point.latitude, point.longitude, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) = result.resume(addresses.firstOrNull())
                        override fun onError(errorMessage: String?) = result.resume(null)
                    })
                }
            } else {
                withContext(Dispatchers.IO) {
                    try {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()
                    } catch (e: IOException) {
                        null
                    }
                }
            }
        }
        return address?.getAddressLine(0)?.take(255)
    }
}
