package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.BookingStatus
import com.example.data.model.ComplaintRecord
import com.example.data.model.ComplaintStatus
import com.example.data.model.DriverProfile
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.EarningRecord
import com.example.data.model.FareRule
import com.example.data.model.PassengerProfile
import com.example.data.model.PaymentRecord
import com.example.data.model.RouteCode
import com.example.data.model.SosAlert
import com.example.data.model.SosStatus
import com.example.data.model.TaxiBooking
import com.example.data.model.UserProfile
import com.example.data.model.VehicleClass
import com.example.data.model.VehicleInfo
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AdminRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    private val seeder = DemoDataSeeder(db)

    private fun requireAdminSession(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Admin must be signed in.")

    private fun <T> Query.observeAdminList(
        clazz: Class<T>,
        path: String,
        uid: String
    ): Flow<List<T>> = snapshots()
        .map { it.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, OperationType.LIST, path)
            }
            throw error
        }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireAdminSession()
        emitAll(db.collection("users").observeAdminList(UserProfile::class.java, "users", uid))
    }

    fun observeAllPassengers(): Flow<List<PassengerProfile>> = flow {
        val uid = requireAdminSession()
        emitAll(db.collection("passengers").observeAdminList(PassengerProfile::class.java, "passengers", uid))
    }

    fun observeAllDrivers(): Flow<List<DriverProfile>> = flow {
        val uid = requireAdminSession()
        emitAll(db.collection("drivers").observeAdminList(DriverProfile::class.java, "drivers", uid))
    }

    fun observeAllVehicles(): Flow<List<VehicleInfo>> = flow {
        val uid = requireAdminSession()
        emitAll(db.collection("vehicles").observeAdminList(VehicleInfo::class.java, "vehicles", uid))
    }

    fun observeAllBookings(): Flow<List<TaxiBooking>> = flow {
        val uid = requireAdminSession()
        emitAll(
            db.collection("bookings")
                .observeAdminList(TaxiBooking::class.java, "bookings", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observeAllPayments(): Flow<List<PaymentRecord>> = flow {
        val uid = requireAdminSession()
        emitAll(
            db.collection("payments")
                .observeAdminList(PaymentRecord::class.java, "payments", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observeAllEarnings(): Flow<List<EarningRecord>> = flow {
        val uid = requireAdminSession()
        emitAll(
            db.collection("driverEarnings")
                .observeAdminList(EarningRecord::class.java, "driverEarnings", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observeAllNotifications(): Flow<List<AppNotification>> = flow {
        val uid = requireAdminSession()
        emitAll(
            db.collection("notifications")
                .observeAdminList(AppNotification::class.java, "notifications", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observeAllComplaints(): Flow<List<ComplaintRecord>> = flow {
        val uid = requireAdminSession()
        emitAll(
            db.collection("complaints")
                .observeAdminList(ComplaintRecord::class.java, "complaints", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    fun observeAllSosAlerts(): Flow<List<SosAlert>> = flow {
        val uid = requireAdminSession()
        emitAll(
            db.collection("sosAlerts")
                .observeAdminList(SosAlert::class.java, "sosAlerts", uid)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        )
    }

    suspend fun seedIfCatalogEmpty(): Result<Unit> = seeder.seedCatalogIfEmpty()

    suspend fun seedDemoWorkspaceData(): Result<Unit> = seeder.seedAdminCatalogAndDemoData()

    suspend fun verifyDriver(
        driverId: String,
        status: DriverVerificationStatus
    ): Result<Unit> = try {
        requireAdminSession()
        val now = FieldValue.serverTimestamp()
        val batch = db.batch()
        batch.update(
            db.collection("drivers").document(driverId),
            mapOf(
                "verificationStatus" to status.name,
                "online" to (status == DriverVerificationStatus.APPROVED),
                "updatedAt" to now
            )
        )
        val notifRef = db.collection("notifications").document()
        val approved = status == DriverVerificationStatus.APPROVED
        batch.set(
            notifRef,
            mapOf(
                "recipientId" to driverId,
                "titleEn" to if (approved) "Driver Account Verified" else "Verification Update",
                "titleUr" to if (approved) "ڈرائیور اکاؤنٹ کی تصدیق ہو گئی" else "تصدیقی صورتحال",
                "bodyEn" to if (approved) "You can now go online and accept Quetta ↔ Karachi bookings." else "Please review your CNIC & licence details and resubmit.",
                "bodyUr" to if (approved) "اب آپ آن لائن جا کر کوئٹہ اور کراچی کی بکنگ قبول کر سکتے ہیں۔" else "براہ کرم اپنا شناختی کارڈ اور لائسنس چیک کر کے دوبارہ جمع کروائیں۔",
                "type" to "VERIFICATION",
                "read" to false,
                "createdAt" to now,
                "updatedAt" to now
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "drivers/$driverId")
        Result.failure(e)
    }

    suspend fun approveVehicle(vehicleId: String, approved: Boolean): Result<Unit> = try {
        requireAdminSession()
        db.collection("vehicles").document(vehicleId).update(
            mapOf("approved" to approved, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "vehicles/$vehicleId")
        Result.failure(e)
    }

    suspend fun toggleDriverBlocked(driverId: String, blocked: Boolean): Result<Unit> = try {
        requireAdminSession()
        db.collection("drivers").document(driverId).update(
            mapOf(
                "blocked" to blocked,
                "online" to if (blocked) false else false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "drivers/$driverId")
        Result.failure(e)
    }

    suspend fun toggleUserBlocked(userId: String, blocked: Boolean): Result<Unit> = try {
        requireAdminSession()
        val now = FieldValue.serverTimestamp()
        db.collection("users").document(userId).update(
            mapOf("blocked" to blocked, "updatedAt" to now)
        ).await()
        val paxRef = db.collection("passengers").document(userId)
        if (paxRef.get().await().exists()) {
            paxRef.update(mapOf("blocked" to blocked, "updatedAt" to now)).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun assignDriverToBooking(bookingId: String, driver: DriverProfile): Result<Unit> = try {
        requireAdminSession()
        val now = FieldValue.serverTimestamp()
        val bookingRef = db.collection("bookings").document(bookingId)
        val bookingSnap = bookingRef.get().await()
        val passengerId = bookingSnap.getString("passengerId").orEmpty()
        val vehicleSummary = driver.vehicleSummary.ifBlank { "Verified Sedan" }

        val batch = db.batch()
        batch.update(
            bookingRef,
            mapOf(
                "driverId" to driver.id,
                "driverName" to driver.fullName,
                "driverPhone" to driver.phone,
                "vehicleSummary" to vehicleSummary,
                "status" to BookingStatus.ASSIGNED.name,
                "updatedAt" to now
            )
        )
        if (passengerId.isNotBlank()) {
            val safeBooking = bookingId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)
            val notifRef = db.collection("notifications").document("trip_${safeBooking}_ASSIGNED")
            batch.set(
                notifRef,
                mapOf(
                    "recipientId" to passengerId,
                    "titleEn" to "Driver Assigned • ${driver.fullName}".take(120),
                    "titleUr" to "ڈرائیور مقرر ہو گیا • ${driver.fullName}".take(160),
                    "bodyEn" to "${driver.fullName} ($vehicleSummary) is assigned to your Quetta ↔ Karachi trip.".take(400),
                    "bodyUr" to "${driver.fullName} ($vehicleSummary) کو آپ کے کوئٹہ ↔ کراچی سفر کے لیے مقرر کر دیا گیا ہے۔".take(500),
                    "type" to "BOOKING",
                    "read" to false,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "bookings/$bookingId")
        Result.failure(e)
    }

    suspend fun adminUpdateBookingStatus(
        bookingId: String,
        status: BookingStatus,
        reason: String? = null
    ): Result<Unit> = try {
        requireAdminSession()
        val now = FieldValue.serverTimestamp()
        val bookingRef = db.collection("bookings").document(bookingId)
        val bookingSnap = bookingRef.get().await()
        val passengerId = bookingSnap.getString("passengerId").orEmpty()
        val driverName = bookingSnap.getString("driverName").orEmpty().ifBlank { "Your driver" }

        val updates = mutableMapOf<String, Any>(
            "status" to status.name,
            "updatedAt" to now
        )
        if (!reason.isNullOrBlank()) {
            updates["cancellationReason"] = reason.trim().take(200)
        }

        val batch = db.batch()
        batch.update(bookingRef, updates)
        if (passengerId.isNotBlank()) {
            val safeBooking = bookingId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)
            val notifRef = db.collection("notifications").document("trip_${safeBooking}_${status.name}")
            val (tEn, tUr, bEn, bUr) = when (status) {
                BookingStatus.IN_PROGRESS -> listOf(
                    "Driver Arrived • Trip Started",
                    "ڈرائیور پہنچ گیا • سفر شروع",
                    "$driverName has arrived and started your Quetta ↔ Karachi trip.".take(400),
                    "$driverName پہنچ گیا ہے اور آپ کا سفر شروع ہو چکا ہے۔".take(500)
                )
                BookingStatus.COMPLETED -> listOf(
                    "Trip Completed",
                    "سفر مکمل ہو گیا",
                    "Your Quetta ↔ Karachi trip has been marked completed.",
                    "آپ کا سفر مکمل ہو گیا ہے۔"
                )
                BookingStatus.CANCELLED -> listOf(
                    "Booking Cancelled",
                    "بکنگ منسوخ ہو گئی",
                    "Your Quetta ↔ Karachi booking has been cancelled by dispatch.",
                    "آپ کی بکنگ منسوخ کر دی گئی ہے۔"
                )
                else -> listOf(
                    "Trip Status Updated",
                    "سفر کی صورتحال اپڈیٹ",
                    "Your booking status changed to ${status.name}.",
                    "آپ کی بکنگ کی صورتحال تبدیل ہو گئی: ${status.name}"
                )
            }
            batch.set(
                notifRef,
                mapOf(
                    "recipientId" to passengerId,
                    "titleEn" to tEn,
                    "titleUr" to tUr,
                    "bodyEn" to bEn,
                    "bodyUr" to bUr,
                    "type" to "BOOKING",
                    "read" to false,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "bookings/$bookingId")
        Result.failure(e)
    }

    suspend fun updateFareRule(
        routeCode: RouteCode,
        vehicleClass: VehicleClass,
        baseFarePkr: Long,
        commissionRate: Double
    ): Result<Unit> = try {
        requireAdminSession()
        require(baseFarePkr in 1000L..500000L) { "Fare must be between 1,000 and 500,000 PKR" }
        require(commissionRate in 0.0..0.5) { "Commission rate must be 0% - 50%" }
        val docId = "${routeCode.name.lowercase()}_${vehicleClass.name.lowercase()}"
        val docRef = db.collection("fareSettings").document(docId)
        val now = FieldValue.serverTimestamp()
        if (docRef.get().await().exists()) {
            docRef.update(
                mapOf(
                    "baseFarePkr" to baseFarePkr,
                    "commissionRate" to commissionRate,
                    "active" to true,
                    "updatedAt" to now
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "routeCode" to routeCode.name,
                    "vehicleClass" to vehicleClass.name,
                    "baseFarePkr" to baseFarePkr,
                    "commissionRate" to commissionRate,
                    "currency" to "PKR",
                    "active" to true,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "fareSettings")
        Result.failure(e)
    }

    suspend fun markEarningSettled(earning: EarningRecord): Result<Unit> = try {
        requireAdminSession()
        val now = FieldValue.serverTimestamp()
        val batch = db.batch()
        batch.update(
            db.collection("driverEarnings").document(earning.id),
            mapOf("settled" to true, "updatedAt" to now)
        )
        val payRef = db.collection("payments").document("pay_${earning.bookingId}")
        if (payRef.get().await().exists()) {
            batch.update(payRef, mapOf("status" to "COMMISSION_SETTLED", "updatedAt" to now))
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "driverEarnings/${earning.id}")
        Result.failure(e)
    }

    suspend fun updateComplaintStatus(
        complaintId: String,
        status: ComplaintStatus,
        adminNote: String
    ): Result<Unit> = try {
        requireAdminSession()
        val updates = mutableMapOf<String, Any>(
            "status" to status.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val cleanNote = adminNote.trim().take(400)
        if (cleanNote.isNotBlank()) {
            updates["adminNote"] = cleanNote
        }
        db.collection("complaints").document(complaintId).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "complaints/$complaintId")
        Result.failure(e)
    }

    suspend fun updateSosAlertStatus(
        alertId: String,
        status: SosStatus,
        adminNote: String
    ): Result<Unit> = try {
        requireAdminSession()
        val updates = mutableMapOf<String, Any>(
            "status" to status.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val cleanNote = adminNote.trim().take(400)
        if (cleanNote.isNotBlank()) {
            updates["adminNote"] = cleanNote
        }
        db.collection("sosAlerts").document(alertId).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "sosAlerts/$alertId")
        Result.failure(e)
    }

    suspend fun sendBroadcastNotification(
        titleEn: String,
        titleUr: String,
        bodyEn: String,
        bodyUr: String
    ): Result<Unit> = try {
        requireAdminSession()
        val cleanTitleEn = titleEn.trim().take(120)
        val cleanBodyEn = bodyEn.trim().take(400)
        require(cleanTitleEn.length >= 2) { "Title required" }
        require(cleanBodyEn.length >= 2) { "Message body required" }
        val now = FieldValue.serverTimestamp()
        db.collection("notifications").document().set(
            mapOf(
                "recipientId" to "ALL",
                "titleEn" to cleanTitleEn,
                "titleUr" to titleUr.trim().take(160).ifBlank { cleanTitleEn },
                "bodyEn" to cleanBodyEn,
                "bodyUr" to bodyUr.trim().take(500).ifBlank { cleanBodyEn },
                "type" to "SYSTEM",
                "read" to false,
                "createdAt" to now,
                "updatedAt" to now
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notifications")
        Result.failure(e)
    }
}
