package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToLong

data class GpsReading(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float = 0f
)

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context, timeoutMs: Long = 10_000L): Result<GpsReading> {
        if (!hasLocationPermission(context)) {
            return Result.failure(SecurityException("Location permission is required to read live GPS."))
        }
        val lm = context.getSystemService(LocationManager::class.java)
            ?: return Result.failure(IllegalStateException("Location service unavailable on this device."))

        val gpsEnabled = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val netEnabled = runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)

        val live = withTimeoutOrNull(timeoutMs) {
            val preferred = when {
                gpsEnabled -> LocationManager.GPS_PROVIDER
                netEnabled -> LocationManager.NETWORK_PROVIDER
                else -> null
            } ?: return@withTimeoutOrNull null
            requestSingleFix(lm, preferred, context)
        }
        if (live != null) {
            return Result.success(GpsReading(live.latitude, live.longitude, live.accuracy))
        }

        // Fall back to best recent cached location across available providers
        val cached = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }

        return if (cached != null) {
            Result.success(GpsReading(cached.latitude, cached.longitude, cached.accuracy))
        } else {
            val msg = if (!gpsEnabled && !netEnabled) {
                "Turn on GPS / Location services and try again."
            } else {
                "Unable to get a GPS fix right now. Move outdoors or enter coordinates manually."
            }
            Result.failure(IllegalStateException(msg))
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(
        lm: LocationManager,
        provider: String,
        context: Context
    ): Location? = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            try {
                lm.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(context)) { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { lm.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            cont.invokeOnCancellation { runCatching { lm.removeUpdates(listener) } }
            try {
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Long {
        if ((lat1 == 0.0 && lng1 == 0.0) || (lat2 == 0.0 && lng2 == 0.0)) return -1L
        val results = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, results)
        return results[0].roundToLong().coerceAtLeast(0L)
    }

    fun formatCoords(lat: Double, lng: Double): String {
        if (lat == 0.0 && lng == 0.0) return "Not set"
        return String.format(Locale.US, "%.5f, %.5f", lat, lng)
    }

    fun openInGoogleMaps(context: Context, lat: Double, lng: Double, label: String = "Site Location") {
        if (lat == 0.0 && lng == 0.0) return
        val encoded = Uri.encode(label)
        val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encoded)")
        val mapIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
        }
        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$lat,$lng"))
        runCatching { context.startActivity(mapIntent) }
            .recoverCatching { context.startActivity(fallback) }
    }
}
