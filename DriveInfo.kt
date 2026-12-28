package com.cherokee.launcher.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

data class DriveState(
    val speedKmh: Int = 0,
    val heading: String = "--",
    val place: String = "Waiting for GPS...",
    val hasFix: Boolean = false
)

/** GPS speed, heading and street name for the Home drive card. */
object DriveInfo {
    private val _state = MutableStateFlow(DriveState())
    val state: StateFlow<DriveState> = _state
    private var started = false
    private var lastGeo: Location? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    @SuppressLint("MissingPermission")
    fun start(ctx: Context) {
        if (started) return
        val app = ctx.applicationContext
        if (app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) { onFix(app, location) }
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            started = true
        } catch (e: Exception) { /* no GPS provider */ }
    }

    private fun onFix(app: Context, loc: Location) {
        val kmh = if (loc.hasSpeed()) Math.round(loc.speed * 3.6f) else 0
        val heading = if (loc.hasBearing() && kmh >= 3) dirs[(((loc.bearing + 22.5f) % 360f) / 45f).toInt()] else _state.value.heading
        _state.value = _state.value.copy(speedKmh = kmh, heading = heading, hasFix = true)
        val prev = lastGeo
        if (prev == null || prev.distanceTo(loc) > 150f) {
            lastGeo = loc
            scope.launch {
                val name = lookup(app, loc)
                _state.value = _state.value.copy(place = name)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun lookup(app: Context, loc: Location): String {
        val coords = String.format(Locale.US, "%.4f, %.4f", loc.latitude, loc.longitude)
        return try {
            if (!Geocoder.isPresent()) return coords
            val a = Geocoder(app, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
                ?: return coords
            val street = a.thoroughfare ?: a.featureName
            val city = a.locality ?: a.subAdminArea
            listOfNotNull(street, city).distinct().joinToString(", ").ifBlank { coords }
        } catch (e: Exception) { coords }
    }
}
