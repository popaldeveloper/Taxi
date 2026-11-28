package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole { PASSENGER, DRIVER, ADMIN }
enum class RouteCode { QUETTA_TO_KARACHI, KARACHI_TO_QUETTA }
enum class VehicleClass { STANDARD, EXECUTIVE, SUV }
enum class BookingStatus { PENDING, ASSIGNED, IN_PROGRESS, COMPLETED, CANCELLED }
enum class DriverVerificationStatus { PENDING, APPROVED, REJECTED }
enum class PaymentStatus { UNPAID, CASH_PAID }
enum class ComplaintCategory { SERVICE, FARE, DRIVER_BEHAVIOR, SAFETY, APP_ISSUE }
enum class ComplaintStatus { OPEN, IN_REVIEW, RESOLVED }
enum class SosStatus { ACTIVE, ACKNOWLEDGED, RESOLVED }
enum class AppLanguage(val code: String) { EN("en"), UR("ur") }

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.PASSENGER.name,
    val preferredLanguage: String = AppLanguage.EN.code,
    val city: String = "Quetta",
    val blocked: Boolean = false,
    val photoUri: String = "",
    val fcmToken: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PassengerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val defaultCity: String = "Quetta",
    val totalTrips: Long = 0L,
    val blocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DriverProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val city: String = "Quetta",
    val cnicNumber: String = "",
    val licenseNumber: String = "",
    val cnicPhotoUri: String = "",
    val licensePhotoUri: String = "",
    val profilePhotoUri: String = "",
    val vehicleId: String = "",
    val vehicleSummary: String = "",
    val verificationStatus: String = DriverVerificationStatus.PENDING.name,
    val online: Boolean = false,
    val blocked: Boolean = false,
    val totalTrips: Long = 0L,
    val totalEarningsPkr: Long = 0L,
    val rating: Double = 5.0,
    val ratingCount: Long = 0L,
    val ratingSum: Long = 0L,
    val lastRatedBookingId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VehicleInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val driverId: String = "",
    val makeModel: String = "",
    val plateNumber: String = "",
    val color: String = "",
    val year: Long = 2022L,
    val vehicleClass: String = VehicleClass.STANDARD.name,
    val seats: Long = 4L,
    val acAvailable: Boolean = true,
    val approved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RouteInfo(
    @DocumentId val id: String = "",
    val routeCode: String = RouteCode.QUETTA_TO_KARACHI.name,
    val originEn: String = "Quetta",
    val originUr: String = "کوئٹہ",
    val destinationEn: String = "Karachi",
    val destinationUr: String = "کراچی",
    val distanceKm: Long = 690L,
    val estimatedHours: Double = 9.5,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FareRule(
    @DocumentId val id: String = "",
    val routeCode: String = RouteCode.QUETTA_TO_KARACHI.name,
    val vehicleClass: String = VehicleClass.STANDARD.name,
    val baseFarePkr: Long = 18500L,
    val commissionRate: Double = 0.05,
    val currency: String = "PKR",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaxiBooking(
    @DocumentId val id: String = "",
    val passengerId: String = "",
    val passengerName: String = "",
    val passengerPhone: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val driverPhone: String = "",
    val vehicleSummary: String = "",
    val routeCode: String = RouteCode.QUETTA_TO_KARACHI.name,
    val pickupAddress: String = "",
    val dropoffAddress: String = "",
    val travelDate: String = "",
    val travelTime: String = "",
    val vehicleClass: String = VehicleClass.STANDARD.name,
    val passengerCount: Long = 1L,
    val notes: String = "",
    val farePkr: Long = 18500L,
    val commissionPkr: Long = 925L,
    val driverEarningPkr: Long = 17575L,
    val status: String = BookingStatus.PENDING.name,
    val paymentMethod: String = "CASH",
    val paymentStatus: String = PaymentStatus.UNPAID.name,
    val cancellationReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val passengerId: String = "",
    val driverId: String = "",
    val amountPkr: Long = 0L,
    val commissionPkr: Long = 0L,
    val driverNetPkr: Long = 0L,
    val method: String = "CASH",
    val status: String = "CASH_COLLECTED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EarningRecord(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val bookingId: String = "",
    val grossFarePkr: Long = 0L,
    val commissionRate: Double = 0.05,
    val commissionPkr: Long = 0L,
    val netEarningPkr: Long = 0L,
    val settled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val titleEn: String = "",
    val titleUr: String = "",
    val bodyEn: String = "",
    val bodyUr: String = "",
    val type: String = "SYSTEM",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DriverReview(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val passengerId: String = "",
    val passengerName: String = "",
    val driverId: String = "",
    val routeCode: String = RouteCode.QUETTA_TO_KARACHI.name,
    val rating: Long = 5L,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ComplaintRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reporterName: String = "",
    val reporterRole: String = UserRole.PASSENGER.name,
    val bookingId: String = "",
    val category: String = ComplaintCategory.SERVICE.name,
    val subject: String = "",
    val description: String = "",
    val status: String = ComplaintStatus.OPEN.name,
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SosAlert(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val passengerId: String = "",
    val passengerName: String = "",
    val passengerPhone: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val driverPhone: String = "",
    val vehicleSummary: String = "",
    val routeCode: String = RouteCode.QUETTA_TO_KARACHI.name,
    val tripStatus: String = BookingStatus.IN_PROGRESS.name,
    val pickupAddress: String = "",
    val dropoffAddress: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val hasLiveGps: Boolean = false,
    val locationLabel: String = "",
    val message: String = "",
    val status: String = SosStatus.ACTIVE.name,
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
