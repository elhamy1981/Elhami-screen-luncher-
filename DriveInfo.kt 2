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
import android.media.AudioManager
import android.media.ToneGenerator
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
    val hasFix: Boolean = false,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val tripKm: Double = 0.0,
    val moveSec: Long = 0,
    val maxKmh: Int = 0,
    val overspeed: Boolean = false
) {
    val avgKmh: Int get() = if (moveSec > 0) Math.round(tripKm / (moveSec / 3600.0)).toInt() else 0
}

/** GPS speed, heading and street name for the Home drive card. */
object DriveInfo {
    private val _state = MutableStateFlow(DriveState())
    val state: StateFlow<DriveState> = _state
    private var started = false
    private var lastGeo: Location? = null
    private var lastFix: Location? = null
    private var lastBeep = 0L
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
        var km = _state.value.tripKm
        var sec = _state.value.moveSec
        val pf = lastFix
        if (pf != null && kmh >= 3) {
            val dt = (loc.time - pf.time) / 1000L
            val d = pf.distanceTo(loc)
            if (dt in 1..10 && d < 400f) { km += d / 1000.0; sec += dt }
        }
        lastFix = loc
        val limit = Prefs.get(app, "speed_limit")?.toIntOrNull() ?: 0
        val over = limit > 0 && kmh > limit
        if (over && System.currentTimeMillis() - lastBeep > 15000L) {
            lastBeep = System.currentTimeMillis()
            try { ToneGenerator(AudioManager.STREAM_MUSIC, 80).startTone(ToneGenerator.TONE_PROP_BEEP2, 400) } catch (e: Exception) { }
        }
        _state.value = _state.value.copy(
            speedKmh = kmh, heading = heading, hasFix = true,
            lat = loc.latitude, lon = loc.longitude,
            tripKm = km, moveSec = sec, maxKmh = maxOf(_state.value.maxKmh, kmh), overspeed = over
        )
        val prev = lastGeo
        if (prev == null || prev.distanceTo(loc) > 150f) {
            lastGeo = loc
            scope.launch {
                val name = lookup(app, loc)
                _state.value = _state.value.copy(place = name)
            }
        }
    }

    fun resetTrip() {
        _state.value = _state.value.copy(tripKm = 0.0, moveSec = 0, maxKmh = 0)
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
