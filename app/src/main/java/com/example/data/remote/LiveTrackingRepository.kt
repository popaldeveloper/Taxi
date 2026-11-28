package com.example.data.remote

import android.util.Log
import com.example.data.location.LiveLocation
import com.example.data.location.LiveTripLocation
import com.google.firebase.FirebaseApp
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

class LiveTrackingRepository(
    private val customDatabase: FirebaseDatabase? = null
) {
    private val database: FirebaseDatabase? by lazy {
        customDatabase ?: resolveFirebaseDatabaseSafely()
    }

    val isConfigured: Boolean
        get() = database != null

    val hasExplicitDatabaseUrl: Boolean
        get() = runCatching {
            !FirebaseApp.getInstance().options.databaseUrl.isNullOrBlank()
        }.getOrDefault(false)

    private fun liveTripsRef(): DatabaseReference? =
        runCatching { database?.getReference(NODE_LIVE_TRIPS) }.getOrNull()

    private fun liveLocationsRef(): DatabaseReference? =
        runCatching { database?.getReference(NODE_LIVE_LOCATIONS) }.getOrNull()

    suspend fun pushLocationUpdate(
        entityId: String,
        name: String,
        lat: Double,
        lng: Double,
        bearing: Float,
        status: String = "online"
    ): Result<Unit> = runCatching {
        val cleanId = entityId.trim()
        require(cleanId.isNotBlank()) { "Entity ID is required for live_locations update" }
        val ref = liveLocationsRef()?.child(cleanId)
            ?: throw IllegalStateException("Firebase Realtime Database is not initialized yet")
        val payload = LiveLocation(
            name = name,
            lat = lat,
            lng = lng,
            bearing = bearing,
            status = status
        )
        ref.setValue(payload).await()
        Unit
    }.onFailure { err ->
        Log.w(TAG, "Unable to push live_locations update for $entityId", err)
    }

    suspend fun clearLocationEntity(entityId: String): Result<Unit> = runCatching {
        val cleanId = entityId.trim()
        if (cleanId.isBlank()) return@runCatching
        val ref = liveLocationsRef()?.child(cleanId) ?: return@runCatching
        ref.removeValue().await()
        Unit
    }.onFailure { err ->
        Log.w(TAG, "Unable to clear live_locations for $entityId", err)
    }

    suspend fun publishDriverLocation(location: LiveTripLocation): Result<Unit> = runCatching {
        val bookingId = location.bookingId.trim()
        require(bookingId.isNotBlank()) { "Booking ID is required for live tracking" }
        val tripRef = liveTripsRef()?.child(bookingId)
            ?: throw IllegalStateException("Firebase Realtime Database is not initialized yet")
        tripRef.setValue(location).await()

        // Also mirror to live_locations/{driverId} for fleet-wide live map tracking
        val entityId = location.driverId.ifBlank { bookingId }
        val payload = LiveLocation(
            name = location.driverName.ifBlank { "Driver" },
            lat = location.latitude,
            lng = location.longitude,
            bearing = location.bearing,
            status = location.tripStatus.ifBlank { "online" }
        )
        liveLocationsRef()?.child(entityId)?.setValue(payload)?.await()
        Unit
    }.onFailure { err ->
        Log.w(TAG, "Unable to publish live trip location for ${location.bookingId}", err)
    }

    suspend fun clearDriverLocation(bookingId: String): Result<Unit> = runCatching {
        if (bookingId.isBlank()) return@runCatching
        val ref = liveTripsRef()?.child(bookingId) ?: return@runCatching
        ref.removeValue().await()
        Unit
    }.onFailure { err ->
        Log.w(TAG, "Unable to clear live trip location for $bookingId", err)
    }

    fun observeTripLocation(bookingId: String): Flow<LiveTripLocation?> {
        if (bookingId.isBlank()) return flowOf(null)
        val ref = liveTripsRef()?.child(bookingId) ?: return flowOf(null)
        return callbackFlow {
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val value = parseLiveLocationSnapshot(snapshot)
                    trySend(value)
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "Realtime DB listener cancelled for $bookingId: ${error.message}")
                    trySend(null)
                }
            }
            ref.addValueEventListener(listener)
            awaitClose { ref.removeEventListener(listener) }
        }
    }

    fun observeAllActiveTripLocations(): Flow<Map<String, LiveTripLocation>> {
        val tripsRef = liveTripsRef()
        val locRef = liveLocationsRef()
        if (tripsRef == null && locRef == null) return flowOf(emptyMap())
        return callbackFlow {
            val tripMap = LinkedHashMap<String, LiveTripLocation>()
            val entityMap = LinkedHashMap<String, LiveTripLocation>()

            fun emitMerged() {
                val merged = LinkedHashMap<String, LiveTripLocation>(entityMap)
                tripMap.forEach { (k, v) -> merged[k] = v }
                trySend(merged)
            }

            val tripListener = object : ChildEventListener {
                override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                    val item = parseLiveLocationSnapshot(snapshot) ?: return
                    val key = snapshot.key ?: item.bookingId
                    if (key.isNotBlank() && item.hasValidCoordinates()) {
                        tripMap[key] = item
                        emitMerged()
                    }
                }

                override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                    val item = parseLiveLocationSnapshot(snapshot) ?: return
                    val key = snapshot.key ?: item.bookingId
                    if (key.isNotBlank() && item.hasValidCoordinates()) {
                        tripMap[key] = item
                        emitMerged()
                    }
                }

                override fun onChildRemoved(snapshot: DataSnapshot) {
                    val key = snapshot.key ?: return
                    if (tripMap.remove(key) != null) {
                        emitMerged()
                    }
                }

                override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "Realtime DB live_trips ChildEventListener cancelled: ${error.message}")
                    emitMerged()
                }
            }

            val entityListener = object : ChildEventListener {
                override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                    val item = parseLiveLocationSnapshot(snapshot) ?: return
                    val key = snapshot.key ?: return
                    if (item.hasValidCoordinates()) {
                        entityMap[key] = item
                        emitMerged()
                    }
                }

                override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                    val item = parseLiveLocationSnapshot(snapshot) ?: return
                    val key = snapshot.key ?: return
                    if (item.hasValidCoordinates()) {
                        entityMap[key] = item
                        emitMerged()
                    }
                }

                override fun onChildRemoved(snapshot: DataSnapshot) {
                    val key = snapshot.key ?: return
                    if (entityMap.remove(key) != null) {
                        emitMerged()
                    }
                }

                override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "Realtime DB live_locations ChildEventListener cancelled: ${error.message}")
                    emitMerged()
                }
            }

            tripsRef?.addChildEventListener(tripListener)
            locRef?.addChildEventListener(entityListener)
            awaitClose {
                tripsRef?.removeEventListener(tripListener)
                locRef?.removeEventListener(entityListener)
            }
        }
    }

    private fun parseLiveLocationSnapshot(snapshot: DataSnapshot): LiveTripLocation? {
        val direct = runCatching { snapshot.getValue(LiveTripLocation::class.java) }.getOrNull()
        if (direct != null && direct.hasValidCoordinates()) {
            return if (direct.bookingId.isBlank()) direct.copy(bookingId = snapshot.key.orEmpty()) else direct
        }
        val compact = runCatching { snapshot.getValue(LiveLocation::class.java) }.getOrNull()
        if (compact != null && (compact.lat != 0.0 || compact.lng != 0.0)) {
            return LiveTripLocation(
                bookingId = snapshot.key.orEmpty(),
                driverId = snapshot.key.orEmpty(),
                driverName = compact.name,
                tripStatus = compact.status,
                latitude = compact.lat,
                longitude = compact.lng,
                bearing = compact.bearing
            )
        }
        val lat = snapshot.child("lat").getValue(Double::class.java) ?: return null
        val lng = snapshot.child("lng").getValue(Double::class.java) ?: return null
        return LiveTripLocation(
            bookingId = snapshot.key.orEmpty(),
            driverId = snapshot.key.orEmpty(),
            driverName = snapshot.child("name").getValue(String::class.java).orEmpty(),
            tripStatus = snapshot.child("status").getValue(String::class.java) ?: "online",
            latitude = lat,
            longitude = lng,
            bearing = snapshot.child("bearing").getValue(Double::class.java)?.toFloat() ?: 0f
        )
    }

    companion object {
        private const val TAG = "LiveTrackingRepo"
        const val NODE_LIVE_TRIPS = "live_trips"
        const val NODE_LIVE_LOCATIONS = "live_locations"

        internal fun resolveRealtimeDbUrl(
            explicitUrl: String?,
            projectId: String?
        ): String? {
            if (!explicitUrl.isNullOrBlank()) return explicitUrl.trim()
            if (!projectId.isNullOrBlank()) {
                return "https://${projectId.trim()}-default-rtdb.firebaseio.com"
            }
            return null
        }

        private fun resolveFirebaseDatabaseSafely(): FirebaseDatabase? = runCatching {
            val app = FirebaseApp.getInstance()
            val explicit = app.options.databaseUrl
            val url = resolveRealtimeDbUrl(explicit, app.options.projectId)
            if (!explicit.isNullOrBlank()) {
                FirebaseDatabase.getInstance(app)
            } else if (!url.isNullOrBlank()) {
                FirebaseDatabase.getInstance(app, url)
            } else {
                null
            }
        }.onFailure { err ->
            Log.w(TAG, "Firebase Realtime Database unavailable", err)
        }.getOrNull()
    }
}
