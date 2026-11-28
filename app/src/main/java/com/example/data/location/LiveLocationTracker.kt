package com.example.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import androidx.annotation.Keep
import com.example.data.model.RouteCode
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.database.IgnoreExtraProperties
import com.google.maps.android.PolyUtil
import com.google.maps.android.SphericalUtil
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale
import kotlin.math.roundToInt

@Keep
@IgnoreExtraProperties
data class LiveLocation(
    val name: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val bearing: Float = 0f,
    val status: String = "online"
)

@Keep
@IgnoreExtraProperties
data class LiveTripLocation(
    val bookingId: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val vehicleSummary: String = "",
    val tripStatus: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val speedKmh: Double = 0.0,
    val bearing: Float = 0f,
    val updatedAtMs: Long = 0L
) {
    fun hasValidCoordinates(): Boolean =
        latitude != 0.0 || longitude != 0.0

    fun formattedCoords(): String =
        String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
}

data class CorridorWaypoint(
    val nameEn: String,
    val nameUr: String,
    val latLng: LatLng
)

object CorridorCoordinates {
    val QUETTA = LatLng(30.1798, 66.9750)
    val KALAT = LatLng(29.0266, 66.5900)
    val KHUZDAR = LatLng(27.8000, 66.6167)
    val BELA = LatLng(26.2271, 66.3111)
    val KARACHI = LatLng(24.8607, 67.0011)

    val waypointsQuettaToKarachi: List<CorridorWaypoint> = listOf(
        CorridorWaypoint("Quetta", "کوئٹہ", QUETTA),
        CorridorWaypoint("Kalat", "قلات", KALAT),
        CorridorWaypoint("Khuzdar", "خضدار", KHUZDAR),
        CorridorWaypoint("Bela", "بیلہ", BELA),
        CorridorWaypoint("Karachi", "کراچی", KARACHI)
    )

    fun polylineForRoute(routeCode: RouteCode): List<LatLng> {
        val forward = waypointsQuettaToKarachi.map { it.latLng }
        return if (routeCode == RouteCode.QUETTA_TO_KARACHI) forward else forward.reversed()
    }

    fun originForRoute(routeCode: RouteCode): CorridorWaypoint =
        if (routeCode == RouteCode.QUETTA_TO_KARACHI) {
            waypointsQuettaToKarachi.first()
        } else {
            waypointsQuettaToKarachi.last()
        }

    fun destinationForRoute(routeCode: RouteCode): CorridorWaypoint =
        if (routeCode == RouteCode.QUETTA_TO_KARACHI) {
            waypointsQuettaToKarachi.last()
        } else {
            waypointsQuettaToKarachi.first()
        }

    fun remainingDistanceKm(routeCode: RouteCode, point: LatLng): Int {
        val dest = destinationForRoute(routeCode).latLng
        return (SphericalUtil.computeDistanceBetween(point, dest) / 1000.0)
            .roundToInt()
            .coerceAtLeast(0)
    }

    fun isOnCorridor(routeCode: RouteCode, point: LatLng, toleranceMeters: Double = 35_000.0): Boolean =
        PolyUtil.isLocationOnPath(point, polylineForRoute(routeCode), true, toleranceMeters)

    fun headingTowardDestination(routeCode: RouteCode, point: LatLng): Float {
        val dest = destinationForRoute(routeCode).latLng
        val heading = SphericalUtil.computeHeading(point, dest).toFloat()
        return if (heading < 0f) heading + 360f else heading
    }

    fun totalCorridorLengthKm(routeCode: RouteCode): Int =
        (SphericalUtil.computeLength(polylineForRoute(routeCode)) / 1000.0)
            .roundToInt()
            .coerceAtLeast(1)
}

object LiveLocationTracker {

    @SuppressLint("MissingPermission")
    fun observeDeviceLocationUpdates(
        context: Context,
        bookingId: String,
        driverId: String,
        driverName: String,
        vehicleSummary: String,
        tripStatus: String,
        intervalMs: Long = 5_000L
    ): Flow<LiveTripLocation> = callbackFlow {
        if (!SosLocationHelper.hasLocationPermission(context)) {
            close()
            return@callbackFlow
        }

        val fusedClient = runCatching {
            LocationServices.getFusedLocationProviderClient(context)
        }.getOrNull()

        if (fusedClient == null) {
            close()
            return@callbackFlow
        }

        fun toLiveLocation(location: Location): LiveTripLocation = LiveTripLocation(
            bookingId = bookingId,
            driverId = driverId,
            driverName = driverName,
            vehicleSummary = vehicleSummary,
            tripStatus = tripStatus,
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy.toDouble() else 0.0,
            speedKmh = if (location.hasSpeed()) ((location.speed * 3.6) * 10.0).roundToInt() / 10.0 else 0.0,
            bearing = if (location.hasBearing()) location.bearing else 0f,
            updatedAtMs = System.currentTimeMillis()
        )

        runCatching {
            fusedClient.lastLocation.addOnSuccessListener { last ->
                if (last != null) {
                    trySend(toLiveLocation(last))
                }
            }
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis((intervalMs / 2L).coerceAtLeast(2_000L))
            .setMinUpdateDistanceMeters(10f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(toLiveLocation(loc))
            }
        }

        runCatching {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        }.onFailure { error ->
            close(error)
        }

        awaitClose {
            runCatching { fusedClient.removeLocationUpdates(callback) }
        }
    }
}
