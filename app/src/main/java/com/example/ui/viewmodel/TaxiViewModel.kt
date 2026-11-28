package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.location.LiveTripLocation
import com.example.data.location.SosLocationSnapshot
import com.example.data.local.LanguagePreferences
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
import com.example.data.model.PaymentRecord
import com.example.data.model.RouteCode
import com.example.data.model.RouteInfo
import com.example.data.model.SosAlert
import com.example.data.model.SosStatus
import com.example.data.model.TaxiBooking
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VehicleClass
import com.example.data.model.VehicleInfo
import com.example.data.remote.AdminRepository
import com.example.data.remote.DefaultTaxiCatalog
import com.example.data.remote.LiveTrackingRepository
import com.example.data.remote.TaxiRepository
import com.example.notifications.TripAlertContent
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TaxiViewModel(
    private val taxiRepository: TaxiRepository,
    private val adminRepository: AdminRepository,
    private val languagePreferences: LanguagePreferences,
    val currentUserId: String,
    val userEmail: String,
    val displayName: String,
    val photoUrl: String?,
    val isVerifiedAdmin: Boolean,
    private val liveTrackingRepository: LiveTrackingRepository = LiveTrackingRepository()
) : ViewModel() {

    private val _activeRole = MutableStateFlow(
        if (isVerifiedAdmin) UserRole.ADMIN else UserRole.PASSENGER
    )
    val activeRole: StateFlow<UserRole> = _activeRole.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val language: StateFlow<AppLanguage> = languagePreferences.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.EN)

    val userProfile: StateFlow<UiState<UserProfile?>> = taxiRepository.observeUserProfile(currentUserId)
        .toUiState("userProfile")

    val passengerProfile: StateFlow<UiState<PassengerProfile?>> = taxiRepository.observePassengerProfile(currentUserId)
        .toUiState("passengerProfile")

    val driverProfile: StateFlow<UiState<DriverProfile?>> = taxiRepository.observeDriverProfile(currentUserId)
        .toUiState("driverProfile")

    val driverVehicles: StateFlow<UiState<List<VehicleInfo>>> = taxiRepository.observeDriverVehicles(currentUserId)
        .toUiState("driverVehicles")

    val routes: StateFlow<List<RouteInfo>> = taxiRepository.observeRoutes()
        .map { if (it.isEmpty()) DefaultTaxiCatalog.defaultRoutes else it }
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "routes")
            emit(DefaultTaxiCatalog.defaultRoutes)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultTaxiCatalog.defaultRoutes)

    val fares: StateFlow<List<FareRule>> = taxiRepository.observeFares()
        .map { if (it.isEmpty()) DefaultTaxiCatalog.defaultFares else it }
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "fares")
            emit(DefaultTaxiCatalog.defaultFares)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultTaxiCatalog.defaultFares)

    val passengerBookings: StateFlow<UiState<List<TaxiBooking>>> =
        taxiRepository.observePassengerBookings(currentUserId).toUiState("passengerBookings")

    val pendingBookings: StateFlow<UiState<List<TaxiBooking>>> =
        taxiRepository.observePendingBookings().toUiState("pendingBookings")

    val driverAssignedBookings: StateFlow<UiState<List<TaxiBooking>>> =
        taxiRepository.observeDriverAssignedBookings(currentUserId).toUiState("driverAssignedBookings")

    val driverEarnings: StateFlow<UiState<List<EarningRecord>>> =
        taxiRepository.observeDriverEarnings(currentUserId).toUiState("driverEarnings")

    val passengerReviews: StateFlow<UiState<List<DriverReview>>> =
        taxiRepository.observePassengerReviews(currentUserId).toUiState("passengerReviews")

    val driverReviews: StateFlow<UiState<List<DriverReview>>> =
        taxiRepository.observeDriverReviews(currentUserId).toUiState("driverReviews")

    val userComplaints: StateFlow<UiState<List<ComplaintRecord>>> =
        taxiRepository.observeUserComplaints(currentUserId).toUiState("userComplaints")

    val passengerSosAlerts: StateFlow<UiState<List<SosAlert>>> =
        taxiRepository.observePassengerSosAlerts(currentUserId).toUiState("passengerSosAlerts")

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        taxiRepository.observeUserNotifications(currentUserId).toUiState("notifications")

    // Admin streams (gated strictly by isVerifiedAdmin)
    val adminUsers: StateFlow<UiState<List<UserProfile>>> =
        if (isVerifiedAdmin) adminRepository.observeAllUsers().toUiState("adminUsers")
        else flowOf<UiState<List<UserProfile>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val adminDrivers: StateFlow<UiState<List<DriverProfile>>> =
        if (isVerifiedAdmin) adminRepository.observeAllDrivers().toUiState("adminDrivers")
        else flowOf<UiState<List<DriverProfile>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val adminVehicles: StateFlow<UiState<List<VehicleInfo>>> =
        if (isVerifiedAdmin) adminRepository.observeAllVehicles().toUiState("adminVehicles")
        else flowOf<UiState<List<VehicleInfo>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val adminBookings: StateFlow<UiState<List<TaxiBooking>>> =
        if (isVerifiedAdmin) adminRepository.observeAllBookings().toUiState("adminBookings")
        else flowOf<UiState<List<TaxiBooking>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val adminPayments: StateFlow<UiState<List<PaymentRecord>>> =
        if (isVerifiedAdmin) adminRepository.observeAllPayments().toUiState("adminPayments")
        else flowOf<UiState<List<PaymentRecord>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val adminEarnings: StateFlow<UiState<List<EarningRecord>>> =
        if (isVerifiedAdmin) adminRepository.observeAllEarnings().toUiState("adminEarnings")
        else flowOf<UiState<List<EarningRecord>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val adminComplaints: StateFlow<UiState<List<ComplaintRecord>>> =
        if (isVerifiedAdmin) adminRepository.observeAllComplaints().toUiState("adminComplaints")
        else flowOf<UiState<List<ComplaintRecord>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val adminSosAlerts: StateFlow<UiState<List<SosAlert>>> =
        if (isVerifiedAdmin) adminRepository.observeAllSosAlerts().toUiState("adminSosAlerts")
        else flowOf<UiState<List<SosAlert>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val activeLiveTripLocations: StateFlow<Map<String, LiveTripLocation>> =
        if (isVerifiedAdmin) {
            liveTrackingRepository.observeAllActiveTripLocations()
                .catch { emit(emptyMap()) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())
        } else {
            MutableStateFlow<Map<String, LiveTripLocation>>(emptyMap()).asStateFlow()
        }

    fun observeLiveTripLocation(bookingId: String): Flow<LiveTripLocation?> =
        liveTrackingRepository.observeTripLocation(bookingId)
            .catch { emit(null) }

    fun publishLiveDriverLocation(location: LiveTripLocation) {
        viewModelScope.launch {
            liveTrackingRepository.publishDriverLocation(location)
        }
    }

    fun clearLiveDriverLocation(bookingId: String) {
        viewModelScope.launch {
            liveTrackingRepository.clearDriverLocation(bookingId)
        }
    }

    fun pushLocationUpdate(
        entityId: String,
        name: String,
        lat: Double,
        lng: Double,
        bearing: Float,
        status: String = "online"
    ) {
        viewModelScope.launch {
            liveTrackingRepository.pushLocationUpdate(
                entityId = entityId,
                name = name,
                lat = lat,
                lng = lng,
                bearing = bearing,
                status = status
            )
        }
    }

    init {
        viewModelScope.launch {
            taxiRepository.ensureUserAndPassengerInitialized(
                fullName = displayName,
                email = userEmail,
                photoUrl = photoUrl,
                isAdminAccount = isVerifiedAdmin
            )
            if (isVerifiedAdmin) {
                // Populate initial admin catalog only when routes/admin record are missing
                adminRepository.seedIfCatalogEmpty()
            }
        }
    }

    private fun <T> Flow<T>.toUiState(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreOrRethrow(error, tag)
                emit(UiState.Error(root.message ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun unwrapFirestoreOrRethrow(error: Throwable, tag: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w("TaxiViewModel", "Error observing $tag", rootError)
        return rootError
    }

    fun selectRole(role: UserRole) {
        _activeRole.value = role
    }

    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.EN) AppLanguage.UR else AppLanguage.EN
        viewModelScope.launch {
            languagePreferences.setLanguage(next)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            _statusMessage.value = result.fold(
                onSuccess = { successMessage },
                onFailure = { it.localizedMessage ?: "Operation failed" }
            )
        }
    }

    fun savePassengerProfile(fullName: String, phone: String, city: String) {
        runAction("Profile updated") {
            taxiRepository.updatePassengerProfile(fullName, phone, city, language.value)
        }
    }

    fun createBooking(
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
        fareRule: FareRule,
        onBooked: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = taxiRepository.createBooking(
                passengerName = passengerName,
                passengerPhone = passengerPhone,
                routeCode = routeCode,
                pickupAddress = pickupAddress,
                dropoffAddress = dropoffAddress,
                travelDate = travelDate,
                travelTime = travelTime,
                vehicleClass = vehicleClass,
                passengerCount = passengerCount,
                notes = notes,
                fareRule = fareRule
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { id ->
                    _statusMessage.value = "Booking confirmed! Cash payable on arrival."
                    onBooked(id)
                },
                onFailure = {
                    _statusMessage.value = it.localizedMessage ?: "Booking failed"
                }
            )
        }
    }

    fun cancelBooking(bookingId: String, reason: String) {
        runAction("Booking cancelled") {
            taxiRepository.cancelBooking(bookingId, reason)
        }
    }

    fun saveDriverRegistration(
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
    ) {
        runAction("Driver & vehicle details saved") {
            taxiRepository.registerOrUpdateDriver(
                fullName, phone, city, cnicNumber, licenseNumber,
                profilePhotoUri, cnicPhotoUri, licensePhotoUri,
                makeModel, plateNumber, color, year, vehicleClass, seats, acAvailable
            )
        }
    }

    fun toggleDriverOnline(online: Boolean) {
        runAction(if (online) "You are now online" else "You are now offline") {
            if (!online) {
                liveTrackingRepository.clearLocationEntity(currentUserId)
            }
            taxiRepository.toggleDriverOnline(online)
        }
    }

    fun acceptBooking(bookingId: String, driver: DriverProfile) {
        runAction("Booking accepted! Contact passenger to coordinate pickup.") {
            taxiRepository.acceptBooking(bookingId, driver)
        }
    }

    fun rejectAssignedBooking(bookingId: String) {
        runAction("Booking returned to pending pool") {
            taxiRepository.rejectAssignedBooking(bookingId)
        }
    }

    fun startTrip(bookingId: String) {
        runAction("Trip started") {
            taxiRepository.startTrip(bookingId)
        }
    }

    fun completeTripWithCash(booking: TaxiBooking) {
        runAction("Trip completed & cash payment recorded (5% commission logged)") {
            taxiRepository.completeTripAndCollectCash(booking)
        }
    }

    fun submitDriverReview(booking: TaxiBooking, rating: Int, comment: String) {
        val currentName = (userProfile.value as? UiState.Success)?.data?.fullName
            ?.takeIf { it.isNotBlank() }
            ?: displayName.ifBlank { booking.passengerName }
        runAction("Thank you! Your driver rating has been saved.") {
            taxiRepository.submitDriverReview(
                booking = booking,
                passengerName = currentName,
                rating = rating,
                comment = comment
            )
        }
    }

    fun submitComplaint(
        reporterRole: UserRole,
        bookingId: String,
        category: ComplaintCategory,
        subject: String,
        description: String
    ) {
        val currentName = (userProfile.value as? UiState.Success)?.data?.fullName
            ?.takeIf { it.isNotBlank() }
            ?: displayName.ifBlank { "Quetta Karachi User" }
        runAction("Complaint submitted for admin review") {
            taxiRepository.submitComplaint(
                reporterName = currentName,
                reporterRole = reporterRole,
                bookingId = bookingId,
                category = category,
                subject = subject,
                description = description
            )
        }
    }

    fun triggerSosAlert(
        booking: TaxiBooking,
        locationSnapshot: SosLocationSnapshot,
        message: String
    ) {
        val currentProfile = (userProfile.value as? UiState.Success)?.data
        val currentName = currentProfile?.fullName
            ?.takeIf { it.isNotBlank() }
            ?: displayName.ifBlank { booking.passengerName }
        val currentPhone = currentProfile?.phone
            ?.takeIf { it.isNotBlank() && it != "+923000000000" }
            ?: booking.passengerPhone
        viewModelScope.launch {
            _isBusy.value = true
            val result = taxiRepository.sendSosAlert(
                booking = booking,
                passengerName = currentName,
                passengerPhone = currentPhone,
                locationSnapshot = locationSnapshot,
                message = message
            )
            _isBusy.value = false
            _statusMessage.value = result.fold(
                onSuccess = { "SOS alert sent to Admin with your live trip status and location!" },
                onFailure = { it.localizedMessage ?: "Failed to send SOS alert" }
            )
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            taxiRepository.markNotificationRead(id)
        }
    }

    fun syncFcmToken(token: String) {
        if (token.isBlank()) return
        viewModelScope.launch {
            taxiRepository.syncFcmToken(token)
        }
    }

    fun recordPassengerTripAlert(alert: TripAlertContent) {
        viewModelScope.launch {
            taxiRepository.recordTripNotificationForPassenger(
                bookingId = alert.bookingId,
                statusKey = alert.statusKey,
                titleEn = alert.titleEn,
                titleUr = alert.titleUr,
                bodyEn = alert.bodyEn,
                bodyUr = alert.bodyUr
            )
        }
    }

    // Admin actions
    fun seedDemoData() {
        runAction("Demo routes, fares, drivers & bookings synced to Firestore") {
            adminRepository.seedDemoWorkspaceData()
        }
    }

    fun verifyDriver(driverId: String, status: DriverVerificationStatus) {
        runAction("Driver status updated to ${status.name}") {
            adminRepository.verifyDriver(driverId, status)
        }
    }

    fun approveVehicle(vehicleId: String, approved: Boolean) {
        runAction(if (approved) "Vehicle approved" else "Vehicle marked unapproved") {
            adminRepository.approveVehicle(vehicleId, approved)
        }
    }

    fun toggleUserBlocked(userId: String, blocked: Boolean) {
        runAction(if (blocked) "Account blocked" else "Account unblocked") {
            adminRepository.toggleUserBlocked(userId, blocked)
        }
    }

    fun toggleDriverBlocked(driverId: String, blocked: Boolean) {
        runAction(if (blocked) "Driver blocked" else "Driver unblocked") {
            adminRepository.toggleDriverBlocked(driverId, blocked)
        }
    }

    fun assignDriverToBooking(bookingId: String, driver: DriverProfile) {
        runAction("Assigned ${driver.fullName} to booking") {
            adminRepository.assignDriverToBooking(bookingId, driver)
        }
    }

    fun adminUpdateBookingStatus(bookingId: String, status: BookingStatus) {
        runAction("Booking updated to ${status.name}") {
            adminRepository.adminUpdateBookingStatus(bookingId, status)
        }
    }

    fun updateFareRule(routeCode: RouteCode, vehicleClass: VehicleClass, baseFarePkr: Long, commissionRate: Double) {
        runAction("Admin fare updated for ${routeCode.name}") {
            adminRepository.updateFareRule(routeCode, vehicleClass, baseFarePkr, commissionRate)
        }
    }

    fun settleEarning(earning: EarningRecord) {
        runAction("5% commission marked settled") {
            adminRepository.markEarningSettled(earning)
        }
    }

    fun updateComplaintStatus(complaintId: String, status: ComplaintStatus, adminNote: String) {
        runAction("Complaint updated to ${status.name}") {
            adminRepository.updateComplaintStatus(complaintId, status, adminNote)
        }
    }

    fun updateSosAlertStatus(alertId: String, status: SosStatus, adminNote: String = "") {
        runAction("SOS alert marked ${status.name}") {
            adminRepository.updateSosAlertStatus(alertId, status, adminNote)
        }
    }

    fun sendBroadcastNotification(titleEn: String, titleUr: String, bodyEn: String, bodyUr: String) {
        runAction("Broadcast notification sent") {
            adminRepository.sendBroadcastNotification(titleEn, titleUr, bodyEn, bodyUr)
        }
    }
}
