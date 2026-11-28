package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.location.SosLocationSnapshot
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.BookingStatus
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintRecord
import com.example.data.model.ComplaintStatus
import com.example.data.model.DriverProfile
import com.example.data.model.DriverReview
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.EarningRecord
import com.example.data.model.FareRule
import com.example.data.model.PassengerProfile
import com.example.data.model.PaymentStatus
import com.example.data.model.RouteCode
import com.example.data.model.RouteInfo
import com.example.data.model.SosAlert
import com.example.data.model.SosStatus
import com.example.data.model.TaxiBooking
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VehicleClass
import com.example.data.model.VehicleInfo
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToLong

class TaxiRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> DocumentReference.observeTyped(
        clazz: Class<T>,
        path: String,
        uid: String
    ): Flow<T?> = snapshots()
        .map { snap -> snap.toObject(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
            handleFlowError(error, OperationType.GET, path, uid)
            throw error
        }

    private fun <T> Query.observeList(
        clazz: Class<T>,
        path: String,
        uid: String
    ): Flow<List<T>> = snapshots()
        .map { snap -> snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
            handleFlowError(error, OperationType.LIST, path, uid)
            throw error
        }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(db.collection("users").document(uid).observeTyped(UserProfile::class.java, "users/$uid", uid))
    }

    fun observePassengerProfile(userId: String): Flow<PassengerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(db.collection("passengers").document(uid).observeTyped(PassengerProfile::class.java, "passengers/$uid", uid))
    }

    fun observeDriverProfile(userId: String): Flow<DriverProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(db.collection("drivers").document(uid).observeTyped(DriverProfile::class.java, "drivers/$uid", uid))
    }

    fun observeDriverVehicles(userId: String): Flow<List<VehicleInfo>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("vehicles")
                .whereEqualTo("userId", uid)
                .observeList(VehicleInfo::class.java, "vehicles", uid)
        )
    }

    fun observeRoutes(): Flow<List<RouteInfo>> = flow {
        val uid = requireUserId()
        emitAll(db.collection("routes").observeList(RouteInfo::class.java, "routes", uid))
    }

    fun observeFares(): Flow<List<FareRule>> = flow {
        val uid = requireUserId()
        emitAll(db.collection("fareSettings").observeList(FareRule::class.java, "fareSettings", uid))
    }

    fun observePassengerBookings(userId: String): Flow<List<TaxiBooking>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("bookings")
                .whereEqualTo("passengerId", uid)
                .observeList(TaxiBooking::class.java, "bookings", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observePendingBookings(): Flow<List<TaxiBooking>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("bookings")
                .whereEqualTo("status", BookingStatus.PENDING.name)
                .observeList(TaxiBooking::class.java, "bookings", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observeDriverAssignedBookings(userId: String): Flow<List<TaxiBooking>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("bookings")
                .whereEqualTo("driverId", uid)
                .observeList(TaxiBooking::class.java, "bookings", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observeDriverEarnings(userId: String): Flow<List<EarningRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("driverEarnings")
                .whereEqualTo("driverId", uid)
                .observeList(EarningRecord::class.java, "driverEarnings", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observePassengerReviews(userId: String): Flow<List<DriverReview>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("reviews")
                .whereEqualTo("passengerId", uid)
                .observeList(DriverReview::class.java, "reviews", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observeDriverReviews(userId: String): Flow<List<DriverReview>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val driverSubcollectionRatings = db.collection("drivers")
            .document(uid)
            .collection("ratings")
            .observeList(DriverReview::class.java, "drivers/$uid/ratings", uid)
        val legacyTopLevelReviews = db.collection("reviews")
            .whereEqualTo("driverId", uid)
            .observeList(DriverReview::class.java, "reviews", uid)
        emitAll(
            combine(driverSubcollectionRatings, legacyTopLevelReviews) { driverRatings, reviews ->
                (driverRatings + reviews)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
        )
    }

    fun observeUserComplaints(userId: String): Flow<List<ComplaintRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("complaints")
                .whereEqualTo("userId", uid)
                .observeList(ComplaintRecord::class.java, "complaints", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observePassengerSosAlerts(userId: String): Flow<List<SosAlert>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("sosAlerts")
                .whereEqualTo("passengerId", uid)
                .observeList(SosAlert::class.java, "sosAlerts", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observeUserNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val personal = db.collection("notifications")
            .whereEqualTo("recipientId", uid)
            .observeList(AppNotification::class.java, "notifications", uid)
        val broadcast = db.collection("notifications")
            .whereEqualTo("recipientId", "ALL")
            .observeList(AppNotification::class.java, "notifications", uid)
        emitAll(
            combine(personal, broadcast) { p, b ->
                (p + b).distinctBy { it.id }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
        )
    }

    suspend fun ensureUserAndPassengerInitialized(
        fullName: String,
        email: String,
        photoUrl: String?,
        isAdminAccount: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val safeName = fullName.trim().take(80).ifBlank { "Quetta Karachi User" }.let {
                if (it.length < 2) "$it User" else it
            }
            val safeEmail = email.trim().take(120).ifBlank { "user@quettakarachitaxi.pk" }
            if (!snap.exists()) {
                val now = FieldValue.serverTimestamp()
                val role = if (isAdminAccount) UserRole.ADMIN.name else UserRole.PASSENGER.name
                val userPayload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "email" to safeEmail,
                    "phone" to "+923000000000",
                    "role" to role,
                    "preferredLanguage" to AppLanguage.EN.code,
                    "city" to "Quetta",
                    "blocked" to false,
                    "photoUri" to photoUrl?.take(500),
                    "createdAt" to now,
                    "updatedAt" to now
                ).filterValues { it != null }
                userRef.set(userPayload).await()

                val passengerRef = db.collection("passengers").document(uid)
                if (!passengerRef.get().await().exists()) {
                    passengerRef.set(
                        mapOf(
                            "userId" to uid,
                            "fullName" to safeName,
                            "phone" to "+923000000000",
                            "defaultCity" to "Quetta",
                            "totalTrips" to 0L,
                            "blocked" to false,
                            "createdAt" to now,
                            "updatedAt" to now
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePassengerProfile(
        fullName: String,
        phone: String,
        city: String,
        preferredLanguage: AppLanguage
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanPhone = phone.trim().take(24)
            val cleanCity = city.trim().take(40)
            require(cleanName.length >= 2) { "Name must be at least 2 characters" }
            require(cleanPhone.length >= 7) { "Enter a valid mobile phone number" }
            val now = FieldValue.serverTimestamp()

            db.collection("users").document(uid).update(
                mapOf(
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "city" to cleanCity,
                    "preferredLanguage" to preferredLanguage.code,
                    "updatedAt" to now
                )
            ).await()

            val paxRef = db.collection("passengers").document(uid)
            if (paxRef.get().await().exists()) {
                paxRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "phone" to cleanPhone,
                        "defaultCity" to cleanCity,
                        "updatedAt" to now
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun createBooking(
        passengerName: String,
        passengerPhone: String,
        routeCode: RouteCode,
        pickupAddress: String,
        dropoffAddress: String,
        travelDate: String,
        travelTime: String,
        vehicleClass: VehicleClass,
        passengerCount: Int,
        notes: String,
        fareRule: FareRule
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("bookings").document()
        return try {
            val cleanName = passengerName.trim().take(80)
            val cleanPhone = passengerPhone.trim().take(24)
            val cleanPickup = pickupAddress.trim().take(200)
            val cleanDropoff = dropoffAddress.trim().take(200)
            require(cleanName.length >= 2) { "Please enter passenger name" }
            require(cleanPhone.length >= 7) { "Please enter a valid contact number" }
            require(cleanPickup.length >= 3) { "Please enter pickup location" }
            require(cleanDropoff.length >= 3) { "Please enter drop-off location" }

            val farePkr = fareRule.baseFarePkr.coerceIn(1000L, 500000L)
            val commissionPkr = (farePkr * fareRule.commissionRate).roundToLong().coerceAtLeast(0L)
            val driverEarningPkr = (farePkr - commissionPkr).coerceAtLeast(0L)
            val now = FieldValue.serverTimestamp()

            val payload = mapOf(
                "passengerId" to uid,
                "passengerName" to cleanName,
                "passengerPhone" to cleanPhone,
                "driverId" to "",
                "routeCode" to routeCode.name,
                "pickupAddress" to cleanPickup,
                "dropoffAddress" to cleanDropoff,
                "travelDate" to travelDate.trim().take(30),
                "travelTime" to travelTime.trim().take(30),
                "vehicleClass" to vehicleClass.name,
                "passengerCount" to passengerCount.coerceIn(1, 8).toLong(),
                "notes" to notes.trim().take(300).ifBlank { null },
                "farePkr" to farePkr,
                "commissionPkr" to commissionPkr,
                "driverEarningPkr" to driverEarningPkr,
                "status" to BookingStatus.PENDING.name,
                "paymentMethod" to "CASH",
                "paymentStatus" to PaymentStatus.UNPAID.name,
                "createdAt" to now,
                "updatedAt" to now
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelBooking(bookingId: String, reason: String): Result<Unit> {
        val path = "bookings/$bookingId"
        return try {
            requireUserId()
            require(bookingId.isNotBlank())
            val cleanReason = reason.trim().take(200).ifBlank { "Cancelled by passenger" }
            db.collection("bookings").document(bookingId).update(
                mapOf(
                    "status" to BookingStatus.CANCELLED.name,
                    "cancellationReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun registerOrUpdateDriver(
        fullName: String,
        phone: String,
        city: String,
        cnicNumber: String,
        licenseNumber: String,
        profilePhotoUri: String,
        cnicPhotoUri: String,
        licensePhotoUri: String,
        makeModel: String,
        plateNumber: String,
        color: String,
        year: Int,
        vehicleClass: VehicleClass,
        seats: Int,
        acAvailable: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanPhone = phone.trim().take(24)
            val cleanCity = city.trim().take(40)
            val cleanCnic = cnicNumber.trim().take(30)
            val cleanLic = licenseNumber.trim().take(30)
            val cleanModel = makeModel.trim().take(80)
            val cleanPlate = plateNumber.trim().take(24)
            val cleanColor = color.trim().take(30)

            require(cleanName.length >= 2) { "Driver name must be at least 2 characters" }
            require(cleanPhone.length >= 7) { "Valid phone number required" }
            require(cleanCnic.length >= 5) { "Valid CNIC number required" }
            require(cleanLic.length >= 4) { "Valid licence number required" }
            require(cleanModel.length >= 2) { "Car make & model required" }
            require(cleanPlate.length >= 2) { "Car registration plate required" }

            val now = FieldValue.serverTimestamp()
            val vehicleId = "veh_$uid"
            val vehSummary = "$cleanModel • $cleanPlate"
            val vehRef = db.collection("vehicles").document(vehicleId)
            val existingVeh = vehRef.get().await()

            if (!existingVeh.exists()) {
                vehRef.set(
                    mapOf(
                        "userId" to uid,
                        "driverId" to uid,
                        "makeModel" to cleanModel,
                        "plateNumber" to cleanPlate,
                        "color" to cleanColor.ifBlank { "White" },
                        "year" to year.coerceIn(1995, 2030).toLong(),
                        "vehicleClass" to vehicleClass.name,
                        "seats" to seats.coerceIn(1, 12).toLong(),
                        "acAvailable" to acAvailable,
                        "approved" to false,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                ).await()
            } else {
                vehRef.update(
                    mapOf(
                        "makeModel" to cleanModel,
                        "plateNumber" to cleanPlate,
                        "color" to cleanColor.ifBlank { "White" },
                        "year" to year.coerceIn(1995, 2030).toLong(),
                        "vehicleClass" to vehicleClass.name,
                        "seats" to seats.coerceIn(1, 12).toLong(),
                        "acAvailable" to acAvailable,
                        "updatedAt" to now
                    )
                ).await()
            }

            val driverRef = db.collection("drivers").document(uid)
            val existingDriver = driverRef.get().await()
            if (!existingDriver.exists()) {
                driverRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to cleanName,
                        "phone" to cleanPhone,
                        "city" to cleanCity.ifBlank { "Quetta" },
                        "cnicNumber" to cleanCnic,
                        "licenseNumber" to cleanLic,
                        "profilePhotoUri" to profilePhotoUri.take(500).ifBlank { null },
                        "cnicPhotoUri" to cnicPhotoUri.take(500).ifBlank { null },
                        "licensePhotoUri" to licensePhotoUri.take(500).ifBlank { null },
                        "vehicleId" to vehicleId,
                        "vehicleSummary" to vehSummary,
                        "verificationStatus" to DriverVerificationStatus.PENDING.name,
                        "online" to false,
                        "blocked" to false,
                        "totalTrips" to 0L,
                        "totalEarningsPkr" to 0L,
                        "rating" to 5.0,
                        "ratingCount" to 0L,
                        "ratingSum" to 0L,
                        "createdAt" to now,
                        "updatedAt" to now
                    ).filterValues { it != null }
                ).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "city" to cleanCity.ifBlank { "Quetta" },
                    "cnicNumber" to cleanCnic,
                    "licenseNumber" to cleanLic,
                    "vehicleId" to vehicleId,
                    "vehicleSummary" to vehSummary,
                    "updatedAt" to now
                )
                if (profilePhotoUri.isNotBlank()) updates["profilePhotoUri"] = profilePhotoUri.take(500)
                if (cnicPhotoUri.isNotBlank()) updates["cnicPhotoUri"] = cnicPhotoUri.take(500)
                if (licensePhotoUri.isNotBlank()) updates["licensePhotoUri"] = licensePhotoUri.take(500)
                driverRef.update(updates).await()
            }

            // Safely promote PASSENGER role -> DRIVER in users/{uid} (never touch ADMIN)
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (userSnap.exists() && userSnap.getString("role") == UserRole.PASSENGER.name) {
                userRef.update(mapOf("role" to UserRole.DRIVER.name, "updatedAt" to now)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "drivers/$uid")
            Result.failure(e)
        }
    }

    suspend fun toggleDriverOnline(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("drivers").document(uid).update(
                mapOf(
                    "online" to online,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "drivers/$uid")
            Result.failure(e)
        }
    }

    suspend fun acceptBooking(bookingId: String, driver: DriverProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("bookings").document(bookingId).update(
                mapOf(
                    "driverId" to uid,
                    "driverName" to driver.fullName,
                    "driverPhone" to driver.phone,
                    "vehicleSummary" to driver.vehicleSummary.ifBlank { "Verified Sedan" },
                    "status" to BookingStatus.ASSIGNED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "bookings/$bookingId")
            Result.failure(e)
        }
    }

    suspend fun rejectAssignedBooking(bookingId: String): Result<Unit> = try {
        requireUserId()
        db.collection("bookings").document(bookingId).update(
            mapOf(
                "driverId" to "",
                "driverName" to "",
                "driverPhone" to "",
                "vehicleSummary" to "",
                "status" to BookingStatus.PENDING.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "bookings/$bookingId")
        Result.failure(e)
    }

    suspend fun startTrip(bookingId: String): Result<Unit> = try {
        requireUserId()
        db.collection("bookings").document(bookingId).update(
            mapOf(
                "status" to BookingStatus.IN_PROGRESS.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "bookings/$bookingId")
        Result.failure(e)
    }

    suspend fun completeTripAndCollectCash(booking: TaxiBooking): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()

            val bookingRef = db.collection("bookings").document(booking.id)
            batch.update(
                bookingRef,
                mapOf(
                    "status" to BookingStatus.COMPLETED.name,
                    "paymentStatus" to PaymentStatus.CASH_PAID.name,
                    "updatedAt" to now
                )
            )

            val payRef = db.collection("payments").document("pay_${booking.id}")
            batch.set(
                payRef,
                mapOf(
                    "bookingId" to booking.id,
                    "passengerId" to booking.passengerId,
                    "driverId" to uid,
                    "amountPkr" to booking.farePkr,
                    "commissionPkr" to booking.commissionPkr,
                    "driverNetPkr" to booking.driverEarningPkr,
                    "method" to "CASH",
                    "status" to "CASH_COLLECTED",
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )

            val earnRef = db.collection("driverEarnings").document("earn_${booking.id}")
            batch.set(
                earnRef,
                mapOf(
                    "driverId" to uid,
                    "bookingId" to booking.id,
                    "grossFarePkr" to booking.farePkr,
                    "commissionRate" to 0.05,
                    "commissionPkr" to booking.commissionPkr,
                    "netEarningPkr" to booking.driverEarningPkr,
                    "settled" to false,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )

            val driverRef = db.collection("drivers").document(uid)
            batch.update(
                driverRef,
                mapOf(
                    "totalTrips" to FieldValue.increment(1L),
                    "totalEarningsPkr" to FieldValue.increment(booking.driverEarningPkr),
                    "updatedAt" to now
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "bookings/${booking.id}")
            Result.failure(e)
        }
    }

    suspend fun submitDriverReview(
        booking: TaxiBooking,
        passengerName: String,
        rating: Int,
        comment: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "drivers/${booking.driverId}/ratings/${booking.id}"
        return try {
            require(booking.id.isNotBlank()) { "Invalid booking reference" }
            require(booking.status == BookingStatus.COMPLETED.name) { "Only completed trips can be rated" }
            require(booking.driverId.isNotBlank()) { "No driver assigned to this trip" }
            val safeRating = rating.coerceIn(1, 5).toLong()
            val cleanName = passengerName.trim().take(80)
                .ifBlank { booking.passengerName.trim().take(80) }
                .let { if (it.length < 2) "Passenger" else it }
            val cleanComment = comment.trim().take(300).ifBlank { null }
            val now = FieldValue.serverTimestamp()

            val payload = mapOf(
                "bookingId" to booking.id,
                "passengerId" to uid,
                "passengerName" to cleanName,
                "driverId" to booking.driverId,
                "routeCode" to booking.routeCode,
                "rating" to safeRating,
                "comment" to cleanComment,
                "createdAt" to now,
                "updatedAt" to now
            ).filterValues { it != null }

            val driverRef = db.collection("drivers").document(booking.driverId)
            val driverRatingRef = driverRef.collection("ratings").document(booking.id)
            val reviewRef = db.collection("reviews").document(booking.id)

            db.runTransaction { tx ->
                val driverSnap = tx.get(driverRef)
                val existingRatingSnap = tx.get(driverRatingRef)
                require(!existingRatingSnap.exists()) { "You have already rated this trip" }

                tx.set(driverRatingRef, payload)
                tx.set(reviewRef, payload)

                if (driverSnap.exists()) {
                    val prevCount = (driverSnap.getLong("ratingCount") ?: 0L).coerceAtLeast(0L)
                    val prevSum = (driverSnap.getLong("ratingSum") ?: 0L).coerceAtLeast(0L)
                    val newCount = prevCount + 1L
                    val newSum = prevSum + safeRating
                    val newAverage = ((newSum.toDouble() / newCount.toDouble()) * 10.0).roundToLong() / 10.0

                    tx.update(
                        driverRef,
                        mapOf(
                            "rating" to newAverage,
                            "ratingCount" to newCount,
                            "ratingSum" to newSum,
                            "lastRatedBookingId" to booking.id,
                            "updatedAt" to now
                        )
                    )
                }
                null
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitComplaint(
        reporterName: String,
        reporterRole: UserRole,
        bookingId: String,
        category: ComplaintCategory,
        subject: String,
        description: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("complaints").document()
        return try {
            val cleanName = reporterName.trim().take(80).let { if (it.length < 2) "Quetta Karachi User" else it }
            val safeRole = if (reporterRole == UserRole.DRIVER) UserRole.DRIVER.name else UserRole.PASSENGER.name
            val cleanSubject = subject.trim().take(120)
            val cleanDesc = description.trim().take(600)
            val cleanBookingId = bookingId.trim().take(128).ifBlank { null }
            require(cleanSubject.length >= 3) { "Please enter a complaint subject (at least 3 characters)" }
            require(cleanDesc.length >= 5) { "Please describe your issue (at least 5 characters)" }
            val now = FieldValue.serverTimestamp()

            val payload = mapOf(
                "userId" to uid,
                "reporterName" to cleanName,
                "reporterRole" to safeRole,
                "bookingId" to cleanBookingId,
                "category" to category.name,
                "subject" to cleanSubject,
                "description" to cleanDesc,
                "status" to ComplaintStatus.OPEN.name,
                "createdAt" to now,
                "updatedAt" to now
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendSosAlert(
        booking: TaxiBooking,
        passengerName: String,
        passengerPhone: String,
        locationSnapshot: SosLocationSnapshot,
        message: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("sosAlerts").document()
        return try {
            require(booking.id.isNotBlank()) { "Invalid booking reference" }
            require(
                booking.status == BookingStatus.ASSIGNED.name ||
                    booking.status == BookingStatus.IN_PROGRESS.name
            ) {
                "SOS alerts can only be triggered during an active trip"
            }

            val cleanPassengerName = passengerName.trim().take(80)
                .ifBlank { booking.passengerName.trim().take(80) }
                .let { if (it.length < 2) "Passenger" else it }
            val cleanPassengerPhone = passengerPhone.trim().take(24)
                .ifBlank { booking.passengerPhone.trim().take(24) }
                .let { if (it.length < 7) "+923000000000" else it }
            val cleanLocationLabel = locationSnapshot.locationLabel.trim().take(240)
                .ifBlank { "${booking.pickupAddress} → ${booking.dropoffAddress}".take(240) }
                .let { if (it.length < 3) "Active trip location" else it }
            val cleanMessage = message.trim().take(300).ifBlank { null }
            val now = FieldValue.serverTimestamp()

            val payload = mapOf(
                "bookingId" to booking.id.take(128),
                "passengerId" to uid,
                "passengerName" to cleanPassengerName,
                "passengerPhone" to cleanPassengerPhone,
                "driverId" to booking.driverId.take(128),
                "driverName" to booking.driverName.trim().take(80).ifBlank { null },
                "driverPhone" to booking.driverPhone.trim().take(24).ifBlank { null },
                "vehicleSummary" to booking.vehicleSummary.trim().take(120).ifBlank { null },
                "routeCode" to booking.routeCode,
                "tripStatus" to booking.status,
                "pickupAddress" to booking.pickupAddress.trim().take(200).let { if (it.length < 3) "Pickup" else it },
                "dropoffAddress" to booking.dropoffAddress.trim().take(200).let { if (it.length < 3) "Dropoff" else it },
                "latitude" to locationSnapshot.latitude?.coerceIn(-90.0, 90.0),
                "longitude" to locationSnapshot.longitude?.coerceIn(-180.0, 180.0),
                "accuracyMeters" to locationSnapshot.accuracyMeters?.coerceIn(0.0, 100000.0),
                "hasLiveGps" to locationSnapshot.hasLiveGps,
                "locationLabel" to cleanLocationLabel,
                "message" to cleanMessage,
                "status" to SosStatus.ACTIVE.name,
                "createdAt" to now,
                "updatedAt" to now
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> = try {
        requireUserId()
        db.collection("notifications").document(notificationId).update(
            mapOf(
                "read" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
        Result.failure(e)
    }

    suspend fun syncFcmToken(token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanToken = token.trim().take(512)
        if (cleanToken.isBlank()) return Result.success(Unit)
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (snap.exists() && snap.getString("fcmToken") != cleanToken) {
                userRef.update(
                    mapOf(
                        "fcmToken" to cleanToken,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun recordTripNotificationForPassenger(
        bookingId: String,
        statusKey: String,
        titleEn: String,
        titleUr: String,
        bodyEn: String,
        bodyUr: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeBookingId = bookingId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)
        val safeStatusKey = statusKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(24)
        if (safeBookingId.isBlank() || safeStatusKey.isBlank()) return Result.success(Unit)
        val docId = "trip_${safeBookingId}_${safeStatusKey}".take(128)
        val docRef = db.collection("notifications").document(docId)
        return try {
            if (!docRef.get().await().exists()) {
                val now = FieldValue.serverTimestamp()
                val safeTitleEn = titleEn.trim().take(120).let { if (it.length < 2) "Trip Update" else it }
                val safeTitleUr = titleUr.trim().take(160).let { if (it.length < 2) "سفر کی اطلاع" else it }
                val safeBodyEn = bodyEn.trim().take(400).let { if (it.length < 2) "Booking status updated." else it }
                val safeBodyUr = bodyUr.trim().take(500).let { if (it.length < 2) "بکنگ کی صورتحال تبدیل ہو گئی۔" else it }
                docRef.set(
                    mapOf(
                        "recipientId" to uid,
                        "titleEn" to safeTitleEn,
                        "titleUr" to safeTitleUr,
                        "bodyEn" to safeBodyEn,
                        "bodyUr" to safeBodyUr,
                        "type" to "BOOKING",
                        "read" to false,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications/$docId")
            Result.failure(e)
        }
    }
}
