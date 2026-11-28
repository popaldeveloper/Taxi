package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class SosLocationSnapshot(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val locationLabel: String = "",
    val hasLiveGps: Boolean = false
)

object SosLocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    fun formatCoordinatesLabel(
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float?
    ): String {
        val coords = String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
        return if (accuracyMeters != null && accuracyMeters > 0f) {
            "$coords (±${accuracyMeters.roundToInt()}m)"
        } else {
            coords
        }
    }

    fun fallbackSnapshot(fallbackRouteLabel: String): SosLocationSnapshot = SosLocationSnapshot(
        latitude = null,
        longitude = null,
        accuracyMeters = null,
        locationLabel = fallbackRouteLabel.trim().take(240).ifBlank { "Live GPS unavailable" },
        hasLiveGps = false
    )

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocationSnapshot(
        context: Context,
        fallbackRouteLabel: String
    ): SosLocationSnapshot {
        if (!hasLocationPermission(context)) {
            return fallbackSnapshot(fallbackRouteLabel)
        }

        val playServicesReady = runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        }.getOrDefault(false)

        if (playServicesReady) {
            val fusedLive = requestFusedLocationFix(context)
            if (fusedLive != null) {
                return fromLocation(fusedLive)
            }
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return fallbackSnapshot(fallbackRouteLabel)

        val lastKnown = bestLastKnownLocation(locationManager)
        val nowMs = System.currentTimeMillis()
        if (lastKnown != null && (nowMs - lastKnown.time) in 0L..90_000L) {
            return fromLocation(lastKnown)
        }

        val liveLocation = requestSingleLocationFix(context, locationManager) ?: lastKnown
        return if (liveLocation != null) {
            fromLocation(liveLocation)
        } else {
            fallbackSnapshot(fallbackRouteLabel)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFusedLocationFix(context: Context): Location? {
        val fusedClient = runCatching {
            LocationServices.getFusedLocationProviderClient(context)
        }.getOrNull() ?: return null

        val tokenSource = CancellationTokenSource()
        return try {
            withTimeoutOrNull(2_500L) {
                suspendCancellableCoroutine { cont ->
                    cont.invokeOnCancellation { tokenSource.cancel() }
                    try {
                        fusedClient.getCurrentLocation(
                            Priority.PRIORITY_HIGH_ACCURACY,
                            tokenSource.token
                        ).addOnSuccessListener { loc ->
                            if (loc != null) {
                                if (cont.isActive) cont.resume(loc)
                            } else {
                                fusedClient.lastLocation
                                    .addOnSuccessListener { last ->
                                        if (cont.isActive) cont.resume(last)
                                    }
                                    .addOnFailureListener {
                                        if (cont.isActive) cont.resume(null)
                                    }
                            }
                        }.addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                    } catch (_: Throwable) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } finally {
            tokenSource.cancel()
        }
    }

    private fun fromLocation(location: Location): SosLocationSnapshot {
        val accuracy = if (location.hasAccuracy()) location.accuracy.toDouble() else null
        return SosLocationSnapshot(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = accuracy,
            locationLabel = formatCoordinatesLabel(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else null
            ),
            hasLiveGps = true
        )
    }

    @SuppressLint("MissingPermission")
    private fun bestLastKnownLocation(locationManager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        return providers.mapNotNull { provider ->
            runCatching {
                if (locationManager.isProviderEnabled(provider)) {
                    locationManager.getLastKnownLocation(provider)
                } else {
                    null
                }
            }.getOrNull()
        }.maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocationFix(
        context: Context,
        locationManager: LocationManager
    ): Location? {
        val activeProvider = when {
            runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                LocationManager.GPS_PROVIDER
            runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
            else -> return null
        }

        val signal = CancellationSignal()
        return try {
            withTimeoutOrNull(2_500L) {
                suspendCancellableCoroutine { cont ->
                    cont.invokeOnCancellation { signal.cancel() }
                    try {
                        LocationManagerCompat.getCurrentLocation(
                            locationManager,
                            activeProvider,
                            signal,
                            ContextCompat.getMainExecutor(context)
                        ) { loc ->
                            if (cont.isActive) {
                                cont.resume(loc)
                            }
                        }
                    } catch (_: Throwable) {
                        if (cont.isActive) {
                            cont.resume(null)
                        }
                    }
                }
            }
        } finally {
            signal.cancel()
        }
    }
}
