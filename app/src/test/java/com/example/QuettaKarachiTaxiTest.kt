package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.location.Location
import android.location.LocationManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.i18n.withLocale
import com.example.data.local.LanguagePreferences
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintRecord
import com.example.data.model.ComplaintStatus
import com.example.data.model.DriverProfile
import com.example.data.model.DriverReview
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.EarningRecord
import com.example.data.model.FareRule
import com.example.data.location.CorridorCoordinates
import com.example.data.location.LiveTripLocation
import com.example.data.location.SosLocationSnapshot
import com.example.data.model.PaymentStatus
import com.example.data.model.RouteCode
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
import com.example.notifications.TripNotificationHelper
import com.example.notifications.TripStatusTransitionTracker
import com.example.ui.admin.AdminBookingsTab
import com.example.ui.admin.AdminFinanceAndFaresTab
import com.example.ui.admin.AdminFleetAndUsersTab
import com.example.ui.admin.AdminOverviewTab
import com.example.ui.admin.AdminShell
import com.example.ui.auth.AuthScreen
import com.example.ui.components.BrandTopHeader
import com.example.ui.components.LiveCorridorMapCard
import com.example.ui.components.hasConfiguredMapsApiKey
import com.example.ui.components.vectorDrawableToBitmap
import com.example.ui.driver.DriverDocsAndCarScreen
import com.example.ui.driver.DriverEarningsScreen
import com.example.ui.driver.DriverJobsScreen
import com.example.ui.passenger.PassengerBookScreen
import com.example.ui.passenger.PassengerTripHistoryScreen
import com.example.ui.passenger.PassengerTripsScreen
import com.example.ui.passenger.calculateFareEstimate
import com.example.ui.theme.AppBackgroundWhite
import com.example.ui.theme.AppCharcoal
import com.example.ui.theme.AppMutedGrey
import com.example.ui.theme.AppSurfaceLightGrey
import com.example.ui.theme.QuettaKarachiTaxiTheme
import com.example.ui.theme.TaxiYellow
import com.example.ui.viewmodel.TaxiViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.math.roundToLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuettaKarachiTaxiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setupFirebase() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:1234567890:android:test")
                    .setApiKey("test-api-key")
                    .setProjectId("gen-lang-client-0022109009")
                    .build()
            )
        }
    }

    @Test
    fun authScreen_rendersEnglishSignInPrompt() {
        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                AuthScreen(
                    language = AppLanguage.EN,
                    onToggleLanguage = {},
                    onAuthSuccess = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Quetta Karachi Taxi").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed().assertIsEnabled()
        composeTestRule.onNodeWithText("Sign in with Google").assertIsDisplayed()
    }

    @Test
    fun authScreen_rendersUrduSignInPrompt() {
        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                AuthScreen(
                    language = AppLanguage.UR,
                    onToggleLanguage = {},
                    onAuthSuccess = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("کوئٹہ کراچی ٹیکسی").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("گوگل کے ساتھ سائن ان کریں").assertIsDisplayed()
    }

    @Test
    fun languagePreferences_persistsEnglishAndUrdu() = runBlocking {
        val prefs = LanguagePreferences(context)
        prefs.setLanguage(AppLanguage.UR)
        assertEquals(AppLanguage.UR, prefs.languageFlow.first())
        prefs.setLanguage(AppLanguage.EN)
        assertEquals(AppLanguage.EN, prefs.languageFlow.first())
    }

    @Test
    fun passengerBookScreen_createsBookingsForBothRoutesWithAdminFares() {
        val capturedBookings = mutableListOf<Triple<RouteCode, VehicleClass, Long>>()
        val capturedAddresses = mutableListOf<Pair<String, String>>()

        val customFares = DefaultTaxiCatalog.defaultFares.map { rule ->
            if (rule.routeCode == RouteCode.KARACHI_TO_QUETTA.name &&
                rule.vehicleClass == VehicleClass.EXECUTIVE.name
            ) {
                rule.copy(baseFarePkr = 25500L)
            } else {
                rule
            }
        }

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                PassengerBookScreen(
                    language = AppLanguage.EN,
                    fares = customFares,
                    userProfileState = UiState.Success(
                        UserProfile(
                            id = "pax_1",
                            userId = "pax_1",
                            fullName = "Zainab Tareen",
                            email = "zainab@example.com",
                            phone = "+923001112233",
                            role = UserRole.PASSENGER.name,
                            city = "Quetta",
                            blocked = false
                        )
                    ),
                    defaultName = "Zainab Tareen",
                    isBusy = false,
                    onBookRide = { _, _, route, pickup, dropoff, _, _, vc, _, _, fareRule, onDone ->
                        capturedBookings.add(Triple(route, vc, fareRule.baseFarePkr))
                        capturedAddresses.add(pickup to dropoff)
                        onDone()
                    },
                    onGoToTrips = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Route 1: Quetta -> Karachi (Standard, 18,500 PKR)
        composeTestRule.onNodeWithTag("route_quetta_to_karachi").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("vehicle_class_standard").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("confirm_booking_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Booking Confirmed").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.waitForIdle()

        // Route 2: Karachi -> Quetta (Executive, admin-updated 25,500 PKR)
        composeTestRule.onNodeWithTag("route_karachi_to_quetta").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("vehicle_class_executive").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        // Appears both on Executive card badge and Total Fare summary
        composeTestRule.onAllNodesWithText("PKR 25,500").assertCountEquals(2)
        composeTestRule.onNodeWithTag("confirm_booking_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(2, capturedBookings.size)
        assertEquals(Triple(RouteCode.QUETTA_TO_KARACHI, VehicleClass.STANDARD, 18500L), capturedBookings[0])
        assertTrue(capturedAddresses[0].first.contains("Quetta"))
        assertTrue(capturedAddresses[0].second.contains("Karachi"))

        assertEquals(Triple(RouteCode.KARACHI_TO_QUETTA, VehicleClass.EXECUTIVE, 25500L), capturedBookings[1])
        assertTrue(capturedAddresses[1].first.contains("Karachi"))
        assertTrue(capturedAddresses[1].second.contains("Quetta"))

        val fivePercentCommission = (25500L * 0.05).roundToLong()
        assertEquals(1275L, fivePercentCommission)
    }

    @Test
    fun passengerTripsScreen_rateCompletedTripAndSubmitsReview() {
        var submittedRating = 0
        var submittedComment = ""
        val completedTrip = TaxiBooking(
            id = "bk_trip_1",
            passengerId = "pax_1",
            passengerName = "Zainab Tareen",
            passengerPhone = "+923001112233",
            driverId = "drv_1",
            driverName = "Bilal Baloch",
            driverPhone = "+923128844101",
            vehicleSummary = "Toyota Corolla Altis • QTA-4821",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "Serena Hotel, Quetta",
            dropoffAddress = "Clifton Block 5, Karachi",
            travelDate = "2026-11-24",
            travelTime = "08:00 AM",
            vehicleClass = VehicleClass.STANDARD.name,
            passengerCount = 2,
            farePkr = 18500L,
            commissionPkr = 925L,
            driverEarningPkr = 17575L,
            status = BookingStatus.COMPLETED.name,
            paymentStatus = PaymentStatus.CASH_PAID.name
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                PassengerTripsScreen(
                    language = AppLanguage.EN,
                    bookingsState = UiState.Success(listOf(completedTrip)),
                    reviewsState = UiState.Success(emptyList()),
                    isBusy = false,
                    onCancelBooking = { _, _ -> },
                    onSubmitReview = { _, rating, comment ->
                        submittedRating = rating
                        submittedComment = comment
                    }
                )
            }
        }
        composeTestRule.waitForIdle()
        // Scroll LazyColumn item into view cleanly if viewport is short
        composeTestRule.onNode(hasScrollAction()).performScrollToIndex(1)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("rate_driver_button_bk_trip_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(isDialog()).assertIsDisplayed()
        composeTestRule.onNodeWithTag("rating_star_4").performClick()
        composeTestRule.onNodeWithTag("review_comment_input").performTextInput("Safe and punctual drive")
        composeTestRule.onNodeWithTag("submit_review_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(4, submittedRating)
        assertEquals("Safe and punctual drive", submittedComment)
    }

    @Test
    fun passengerTripsScreen_displaysExistingSubmittedReview() {
        val completedTrip = TaxiBooking(
            id = "bk_trip_2",
            passengerId = "pax_1",
            passengerName = "Zainab Tareen",
            driverId = "drv_1",
            driverName = "Bilal Baloch",
            routeCode = RouteCode.KARACHI_TO_QUETTA.name,
            pickupAddress = "Airport, Karachi",
            dropoffAddress = "Jinnah Town, Quetta",
            travelDate = "2026-11-22",
            travelTime = "07:00 AM",
            vehicleClass = VehicleClass.EXECUTIVE.name,
            farePkr = 24000L,
            status = BookingStatus.COMPLETED.name,
            paymentStatus = PaymentStatus.CASH_PAID.name
        )
        val existingReview = DriverReview(
            id = "bk_trip_2",
            bookingId = "bk_trip_2",
            passengerId = "pax_1",
            driverId = "drv_1",
            rating = 5L,
            comment = "Comfortable AC cabin"
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                PassengerTripsScreen(
                    language = AppLanguage.EN,
                    bookingsState = UiState.Success(listOf(completedTrip)),
                    reviewsState = UiState.Success(listOf(existingReview)),
                    isBusy = false,
                    onCancelBooking = { _, _ -> },
                    onSubmitReview = { _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasScrollAction()).performScrollToIndex(1)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("submitted_review_card_bk_trip_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rate_driver_button_bk_trip_2").assertDoesNotExist()
    }

    @Test
    fun driverJobsScreen_unregisteredShowsRegistrationPrompt() {
        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                DriverJobsScreen(
                    language = AppLanguage.EN,
                    driverState = UiState.Success(null),
                    pendingState = UiState.Success(emptyList()),
                    assignedState = UiState.Success(emptyList()),
                    reviewsState = UiState.Success(emptyList()),
                    onToggleOnline = {},
                    onAccept = { _, _ -> },
                    onReject = {},
                    onStartTrip = {},
                    onCompleteTrip = {},
                    onGoToDocs = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Complete Driver Registration").assertIsDisplayed()
    }

    @Test
    fun driverJobsScreen_locksPendingDriverOnlineAndAccept() {
        val samplePendingBooking = TaxiBooking(
            id = "bk_open_1",
            passengerId = "pax_1",
            passengerName = "Zainab Tareen",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "Serena Hotel, Quetta",
            dropoffAddress = "Clifton Block 5, Karachi",
            travelDate = "2026-11-28",
            travelTime = "08:00 AM",
            vehicleClass = VehicleClass.STANDARD.name,
            farePkr = 18500L,
            status = BookingStatus.PENDING.name
        )
        val pendingDriver = DriverProfile(
            id = "drv_1",
            userId = "drv_1",
            fullName = "Bilal Baloch",
            phone = "+923128844101",
            city = "Quetta",
            verificationStatus = DriverVerificationStatus.PENDING.name,
            online = false,
            blocked = false
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                DriverJobsScreen(
                    language = AppLanguage.EN,
                    driverState = UiState.Success(pendingDriver),
                    pendingState = UiState.Success(listOf(samplePendingBooking)),
                    assignedState = UiState.Success(emptyList()),
                    reviewsState = UiState.Success(emptyList()),
                    onToggleOnline = {},
                    onAccept = { _, _ -> },
                    onReject = {},
                    onStartTrip = {},
                    onCompleteTrip = {},
                    onGoToDocs = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("driver_online_switch").assertIsNotEnabled()
        composeTestRule.onNode(hasScrollAction()).performScrollToIndex(2)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Requires Admin Verification").assertIsDisplayed()
    }

    @Test
    fun driverEarningsScreen_computesAndDisplaysAverageRating() {
        val approvedDriver = DriverProfile(
            id = "drv_1",
            userId = "drv_1",
            fullName = "Bilal Baloch",
            phone = "+923128844101",
            city = "Quetta",
            verificationStatus = DriverVerificationStatus.APPROVED.name,
            online = true,
            blocked = false
        )
        val reviews = listOf(
            DriverReview(id = "r1", bookingId = "b1", passengerName = "Zainab", driverId = "drv_1", rating = 5L, comment = "Great!"),
            DriverReview(id = "r2", bookingId = "b2", passengerName = "Omar", driverId = "drv_1", rating = 4L, comment = "Good trip")
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                DriverEarningsScreen(
                    language = AppLanguage.EN,
                    driverState = UiState.Success(approvedDriver),
                    earningsState = UiState.Success(
                        listOf(
                            EarningRecord(
                                id = "e1",
                                driverId = "drv_1",
                                bookingId = "bk_open_1",
                                grossFarePkr = 18500L,
                                commissionPkr = 925L,
                                netEarningPkr = 17575L
                            )
                        )
                    ),
                    assignedState = UiState.Success(emptyList()),
                    reviewsState = UiState.Success(reviews)
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasScrollAction()).performScrollToIndex(5)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("driver_rating_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("4.5").assertIsDisplayed()
        composeTestRule.onNodeWithText("Based on 2 completed trip review(s)").assertIsDisplayed()
    }

    @Test
    fun driverDocsScreen_submitsRegistrationFields() {
        var savedCnic = ""
        var savedPlate = ""
        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                DriverDocsAndCarScreen(
                    language = AppLanguage.EN,
                    driverState = UiState.Success(null),
                    vehiclesState = UiState.Success(emptyList()),
                    fallbackName = "Bilal Baloch",
                    isBusy = false,
                    onSaveDriverAndCar = { _, _, _, cnic, _, _, _, _, _, plate, _, _, _, _, _ ->
                        savedCnic = cnic
                        savedPlate = plate
                    },
                    onSubmitComplaint = { _, _, _ -> },
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_driver_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("54400-1234567-1", savedCnic)
        assertEquals("QTA-4821", savedPlate)
    }

    @Test
    fun adminShell_blocksUnauthorizedUsersAndDefaultsRoleCorrectly() {
        val dbId = context.getString(R.string.firestore_database_id)
        val firestore = FirebaseFirestore.getInstance(dbId)
        val taxiRepo = TaxiRepository(firestore)
        val adminRepo = AdminRepository(firestore)
        val langPrefs = LanguagePreferences(context)

        val nonAdminVm = TaxiViewModel(
            taxiRepository = taxiRepo,
            adminRepository = adminRepo,
            languagePreferences = langPrefs,
            currentUserId = "passenger_uid_1",
            userEmail = "passenger@gmail.com",
            displayName = "Regular Passenger",
            photoUrl = null,
            isVerifiedAdmin = false
        )
        assertEquals(UserRole.PASSENGER, nonAdminVm.activeRole.value)

        // Switching to Admin role on non-admin account renders hard access block instead of dashboard
        nonAdminVm.selectRole(UserRole.ADMIN)
        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                AdminShell(
                    viewModel = nonAdminVm,
                    language = AppLanguage.EN,
                    onSwitchRole = {},
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Admin Access Restricted").assertIsDisplayed()
        composeTestRule.onNodeWithText("Admin Command Dashboard").assertDoesNotExist()

        // Verified admin ViewModel defaults to ADMIN role
        val verifiedAdminVm = TaxiViewModel(
            taxiRepository = taxiRepo,
            adminRepository = adminRepo,
            languagePreferences = langPrefs,
            currentUserId = "admin_uid_1",
            userEmail = "popaldeveloper@gmail.com",
            displayName = "Quetta Karachi Admin",
            photoUrl = null,
            isVerifiedAdmin = true
        )
        assertEquals(UserRole.ADMIN, verifiedAdminVm.activeRole.value)
    }

    @Test
    fun adminFleetPanel_allowsDriverApprovalAndComplaintResolution() {
        var verifiedDriverId: String? = null
        var resolvedComplaintId: String? = null

        val pendingDriver = DriverProfile(
            id = "drv_pending",
            userId = "drv_pending",
            fullName = "Tariq Shahwani",
            phone = "+923131234567",
            city = "Quetta",
            cnicNumber = "54400-8877665-3",
            licenseNumber = "QTA-91827",
            vehicleSummary = "Toyota Corolla • QTA-9090",
            verificationStatus = DriverVerificationStatus.PENDING.name
        )
        val openComplaint = ComplaintRecord(
            id = "cmp_open_1",
            userId = "pax_1",
            reporterName = "Zainab Tareen",
            reporterRole = UserRole.PASSENGER.name,
            category = ComplaintCategory.FARE.name,
            subject = "Toll receipt query",
            description = "Checking highway toll inclusion.",
            status = ComplaintStatus.OPEN.name
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                AdminFleetAndUsersTab(
                    language = AppLanguage.EN,
                    drivers = listOf(pendingDriver),
                    vehicles = listOf(
                        VehicleInfo(id = "v1", makeModel = "Toyota Corolla", plateNumber = "QTA-9090", year = 2022L)
                    ),
                    users = emptyList(),
                    complaints = listOf(openComplaint),
                    onVerifyDriver = { id, status ->
                        if (status == DriverVerificationStatus.APPROVED) verifiedDriverId = id
                    },
                    onToggleDriverBlocked = { _, _ -> },
                    onApproveVehicle = { _, _ -> },
                    onToggleUserBlocked = { _, _ -> },
                    onUpdateComplaint = { id, status, _ ->
                        if (status == ComplaintStatus.RESOLVED) resolvedComplaintId = id
                    }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Approve").performClick()
        assertEquals("drv_pending", verifiedDriverId)

        // Scroll LazyColumn to complaints section (index 5 = header + 1 driver + vehHeader + 1 vehicle + usrHeader + cmpHeader + 1 complaint = 6)
        composeTestRule.onNode(hasScrollAction()).performScrollToIndex(6)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Resolve").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Mark Resolved").performClick()
        assertEquals("cmp_open_1", resolvedComplaintId)
    }

    @Test
    fun adminFinancePanel_updatesAdminControlledFares() {
        var updatedFare: Long? = null
        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                AdminFinanceAndFaresTab(
                    language = AppLanguage.EN,
                    fares = DefaultTaxiCatalog.defaultFares,
                    payments = emptyList(),
                    earnings = emptyList(),
                    onUpdateFare = { _, _, fare, _ -> updatedFare = fare },
                    onSettleEarning = {},
                    onSendBroadcast = { _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_fare_input").performTextClearance()
        composeTestRule.onNodeWithTag("admin_fare_input").performTextInput("19900")
        composeTestRule.onNodeWithTag("admin_save_fare_button").performClick()
        assertEquals(19900L, updatedFare)
    }

    @Test
    fun adminOverviewAndBookingsTabs_renderForAdmin() {
        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                AdminOverviewTab(
                    language = AppLanguage.EN,
                    bookings = emptyList(),
                    drivers = emptyList(),
                    earnings = emptyList(),
                    onSeedDemoData = {},
                    onGoToFleet = {},
                    onGoToBookings = {},
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Admin Command Dashboard").assertIsDisplayed()
        assertNotNull(composeTestRule.onAllNodesWithText("Sync Demo").onFirst())
    }

    @Test
    fun adminBookingsTab_rendersManualDriverAssignmentControls() {
        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                AdminBookingsTab(
                    language = AppLanguage.EN,
                    bookings = emptyList(),
                    approvedDrivers = emptyList(),
                    onAssignDriver = { _, _ -> },
                    onUpdateStatus = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Bookings & Manual Assignment").assertIsDisplayed()
    }

    @Test
    fun localeConfig_loadsLocalizedResourcesForEnglishAndUrdu() {
        val englishContext = context.withLocale(AppLanguage.EN)
        val urduContext = context.withLocale(AppLanguage.UR)

        assertEquals("Quetta Karachi Taxi", englishContext.getString(R.string.app_name))
        assertEquals("Passenger", englishContext.getString(R.string.role_passenger))
        assertEquals("کوئٹہ کراچی ٹیکسی", urduContext.getString(R.string.app_name))
        assertEquals("مسافر", urduContext.getString(R.string.role_passenger))
    }

    @Test
    fun brandTopHeader_togglesEnglishAndUrduLocalizedStringsAndLayoutDirection() {
        var currentLanguage by mutableStateOf(AppLanguage.EN)
        var capturedDirection: LayoutDirection? = null

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                BrandTopHeader(
                    language = currentLanguage,
                    activeRole = UserRole.PASSENGER,
                    onSelectRole = {},
                    onToggleLanguage = {
                        currentLanguage = if (currentLanguage == AppLanguage.EN) {
                            AppLanguage.UR
                        } else {
                            AppLanguage.EN
                        }
                    }
                )
                com.example.data.i18n.ProvideAppLocale(language = currentLanguage) {
                    capturedDirection = LocalLayoutDirection.current
                }
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(LayoutDirection.Ltr, capturedDirection)
        composeTestRule.onNodeWithText("Quetta Karachi Taxi").assertIsDisplayed()
        composeTestRule.onNodeWithText("Passenger").assertIsDisplayed()
        composeTestRule.onNodeWithText("اردو").assertIsDisplayed()

        // Toggle via top-bar language button to Urdu
        composeTestRule.onNodeWithTag("language_toggle_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(AppLanguage.UR, currentLanguage)
        assertEquals(LayoutDirection.Rtl, capturedDirection)
        composeTestRule.onNodeWithText("کوئٹہ کراچی ٹیکسی").assertIsDisplayed()
        composeTestRule.onNodeWithText("مسافر").assertIsDisplayed()
        composeTestRule.onNodeWithText("EN").assertIsDisplayed()

        // Toggle back to English
        composeTestRule.onNodeWithTag("language_toggle_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(AppLanguage.EN, currentLanguage)
        assertEquals(LayoutDirection.Ltr, capturedDirection)
        composeTestRule.onNodeWithText("Quetta Karachi Taxi").assertIsDisplayed()
    }

    @Test
    fun theme_usesWhiteBackgroundLightGreyCardsTaxiYellowAndCharcoal() {
        var bg: Color? = null
        var surface: Color? = null
        var primary: Color? = null
        var onPrimary: Color? = null
        var onBackground: Color? = null
        var onSurfaceVariant: Color? = null

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                bg = MaterialTheme.colorScheme.background
                surface = MaterialTheme.colorScheme.surface
                primary = MaterialTheme.colorScheme.primary
                onPrimary = MaterialTheme.colorScheme.onPrimary
                onBackground = MaterialTheme.colorScheme.onBackground
                onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(AppBackgroundWhite, bg)
        assertEquals(AppSurfaceLightGrey, surface)
        assertEquals(TaxiYellow, primary)
        assertEquals(AppCharcoal, onPrimary)
        assertEquals(AppCharcoal, onBackground)
        assertEquals(AppMutedGrey, onSurfaceVariant)
        assertEquals(Color(0xFFFFFFFF), bg)
        assertEquals(Color(0xFFF5F6F8), surface)
        assertEquals(Color(0xFFFFCC00), primary)
        assertEquals(Color(0xFF18181B), onPrimary)
        assertEquals(Color(0xFF18181B), onBackground)
        assertEquals(Color(0xFF6B7280), onSurfaceVariant)
    }

    @Test
    fun driverEarningsScreen_displaysStoredDriversCollectionRatingAggregate() {
        val ratedDriver = DriverProfile(
            id = "drv_rated",
            userId = "drv_rated",
            fullName = "Tariq Mehmood",
            phone = "+923002291145",
            city = "Karachi",
            verificationStatus = DriverVerificationStatus.APPROVED.name,
            online = true,
            blocked = false,
            rating = 4.3,
            ratingCount = 3L,
            ratingSum = 13L,
            lastRatedBookingId = "bk_3"
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                DriverEarningsScreen(
                    language = AppLanguage.EN,
                    driverState = UiState.Success(ratedDriver),
                    earningsState = UiState.Success(emptyList()),
                    assignedState = UiState.Success(emptyList()),
                    reviewsState = UiState.Success(emptyList())
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasScrollAction()).performScrollToIndex(2)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("driver_rating_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("4.3").assertIsDisplayed()
        composeTestRule.onNodeWithText("Based on 3 completed trip review(s)").assertIsDisplayed()
    }

    @Test
    fun passengerTripHistoryScreen_displaysPastCompletedAndCancelledTripsWithFiltersAndDriverDetails() {
        var submittedRating = 0
        var submittedComment = ""
        val activePending = TaxiBooking(
            id = "bk_active_pending",
            passengerId = "pax_1",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "Quetta Cantt",
            dropoffAddress = "Clifton, Karachi",
            travelDate = "2026-11-30",
            travelTime = "09:00 AM",
            vehicleClass = VehicleClass.STANDARD.name,
            farePkr = 18500L,
            status = BookingStatus.PENDING.name
        )
        val activeInProgress = TaxiBooking(
            id = "bk_active_progress",
            passengerId = "pax_1",
            driverId = "drv_2",
            driverName = "Sajid Khan",
            routeCode = RouteCode.KARACHI_TO_QUETTA.name,
            pickupAddress = "Saddar, Karachi",
            dropoffAddress = "Satellite Town, Quetta",
            travelDate = "2026-11-29",
            travelTime = "06:00 AM",
            vehicleClass = VehicleClass.SUV.name,
            farePkr = 29000L,
            status = BookingStatus.IN_PROGRESS.name
        )
        val completedPast = TaxiBooking(
            id = "bk_hist_done",
            passengerId = "pax_1",
            driverId = "drv_1",
            driverName = "Bilal Baloch",
            driverPhone = "+923128844101",
            vehicleSummary = "Toyota Corolla Altis • QTA-4821",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "Serena Hotel, Quetta",
            dropoffAddress = "Clifton Block 5, Karachi",
            travelDate = "2026-11-24",
            travelTime = "08:00 AM",
            vehicleClass = VehicleClass.STANDARD.name,
            passengerCount = 2L,
            farePkr = 18500L,
            status = BookingStatus.COMPLETED.name,
            paymentStatus = PaymentStatus.CASH_PAID.name
        )
        val cancelledPast = TaxiBooking(
            id = "bk_hist_cancel",
            passengerId = "pax_1",
            routeCode = RouteCode.KARACHI_TO_QUETTA.name,
            pickupAddress = "Jinnah Airport, Karachi",
            dropoffAddress = "Jinnah Town, Quetta",
            travelDate = "2026-11-20",
            travelTime = "07:30 AM",
            vehicleClass = VehicleClass.EXECUTIVE.name,
            passengerCount = 1L,
            farePkr = 24000L,
            status = BookingStatus.CANCELLED.name,
            paymentStatus = PaymentStatus.UNPAID.name,
            cancellationReason = "Schedule postponed by passenger"
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                PassengerTripHistoryScreen(
                    language = AppLanguage.EN,
                    bookingsState = UiState.Success(
                        listOf(activePending, activeInProgress, completedPast, cancelledPast)
                    ),
                    reviewsState = UiState.Success(emptyList()),
                    isBusy = false,
                    onSubmitReview = { _, rating, comment ->
                        submittedRating = rating
                        submittedComment = comment
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Active bookings must not appear in Trip History
        composeTestRule.onNodeWithTag("history_trip_card_bk_active_pending").assertDoesNotExist()
        composeTestRule.onNodeWithTag("history_trip_card_bk_active_progress").assertDoesNotExist()

        // Filter counts and summary
        composeTestRule.onNodeWithText("Trip History").assertIsDisplayed()
        composeTestRule.onNodeWithText("All Past (2)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Completed (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancelled (1)").assertIsDisplayed()

        // Completed booking shows route, driver details, and status
        composeTestRule.onNodeWithTag("history_trip_card_bk_hist_done").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Assigned Driver: Bilal Baloch").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Toyota Corolla Altis • QTA-4821").performScrollTo().assertIsDisplayed()

        // Filter -> Completed only
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(0)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_filter_completed").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(1)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_trip_card_bk_hist_done").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_trip_card_bk_hist_cancel").assertDoesNotExist()

        // Rate driver directly from Trip History
        composeTestRule.onNodeWithTag("history_rate_driver_button_bk_hist_done").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(isDialog()).assertIsDisplayed()
        composeTestRule.onNodeWithTag("rating_star_5").performClick()
        composeTestRule.onNodeWithTag("review_comment_input").performTextInput("Smooth highway trip")
        composeTestRule.onNodeWithTag("submit_review_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(5, submittedRating)
        assertEquals("Smooth highway trip", submittedComment)

        // Filter -> Cancelled only
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(0)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_filter_cancelled").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(1)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_trip_card_bk_hist_cancel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_trip_card_bk_hist_done").assertDoesNotExist()
        composeTestRule.onNodeWithText("Cancelled before driver assignment").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Reason: Schedule postponed by passenger").performScrollTo().assertIsDisplayed()

        // Filter -> All Past restores both
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(0)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_filter_all").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(1)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_trip_card_bk_hist_done").assertIsDisplayed()
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(2)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_trip_card_bk_hist_cancel").assertIsDisplayed()
    }

    @Test
    fun passengerTripHistoryScreen_rendersUrduTripHistoryStringsAndFilteredEmptyState() {
        val cancelledUnassigned = TaxiBooking(
            id = "bk_ur_cancel",
            passengerId = "pax_1",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "کوئٹہ",
            dropoffAddress = "کراچی",
            travelDate = "2026-11-21",
            travelTime = "08:00 AM",
            vehicleClass = VehicleClass.STANDARD.name,
            farePkr = 18500L,
            status = BookingStatus.CANCELLED.name
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                PassengerTripHistoryScreen(
                    language = AppLanguage.UR,
                    bookingsState = UiState.Success(listOf(cancelledUnassigned)),
                    reviewsState = UiState.Success(emptyList()),
                    isBusy = false,
                    onSubmitReview = { _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("سفر کی تاریخ").assertIsDisplayed()
        composeTestRule.onNodeWithText("تمام (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("مکمل (0)").assertIsDisplayed()
        composeTestRule.onNodeWithText("منسوخ (1)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(1)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("ڈرائیور مقرر ہونے سے قبل منسوخ").performScrollTo().assertIsDisplayed()

        // Filtering by Completed when count is 0 displays filtered empty state
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(0)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_filter_completed").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(1)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_empty_filtered_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("کوئی متعلقہ سفر نہیں ملا").assertIsDisplayed()
    }

    @Test
    fun passengerTripHistoryScreen_emptyStateNavigatesToBook() {
        var goToBookClicked = false
        val activeOnly = TaxiBooking(
            id = "bk_active_only",
            passengerId = "pax_1",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "Quetta",
            dropoffAddress = "Karachi",
            travelDate = "2026-11-30",
            travelTime = "08:00 AM",
            vehicleClass = VehicleClass.STANDARD.name,
            farePkr = 18500L,
            status = BookingStatus.ASSIGNED.name
        )
        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                PassengerTripHistoryScreen(
                    language = AppLanguage.EN,
                    bookingsState = UiState.Success(listOf(activeOnly)),
                    reviewsState = UiState.Success(emptyList()),
                    isBusy = false,
                    onSubmitReview = { _, _, _ -> },
                    onGoToBook = { goToBookClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("passenger_history_list").performScrollToIndex(1)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_go_to_book_button").performScrollTo().performClick()
        assertTrue(goToBookClicked)
    }

    @Test
    fun fareCalculator_computesAccuratePriceAcrossDistancesAndVehicleClasses() {
        val standardRule = FareRule(
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            vehicleClass = VehicleClass.STANDARD.name,
            baseFarePkr = 18500L
        )
        val executiveRule = FareRule(
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            vehicleClass = VehicleClass.EXECUTIVE.name,
            baseFarePkr = 24000L
        )
        val suvRule = FareRule(
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            vehicleClass = VehicleClass.SUV.name,
            baseFarePkr = 32000L
        )

        // Full route returns exact admin-configured fare
        val fullStandard = calculateFareEstimate(690, VehicleClass.STANDARD, standardRule, 690)
        assertEquals(18500L, fullStandard.estimatedFarePkr)
        assertEquals(false, fullStandard.isCustomDistance)

        // Half route (345 km) returns exact 50% fare
        val halfExecutive = calculateFareEstimate(345, VehicleClass.EXECUTIVE, executiveRule, 690)
        assertEquals(12000L, halfExecutive.estimatedFarePkr)
        assertEquals(true, halfExecutive.isCustomDistance)

        val halfSuv = calculateFareEstimate(345, VehicleClass.SUV, suvRule, 690, standardBaseFarePkr = 18500L)
        assertEquals(16000L, halfSuv.estimatedFarePkr)
        assertTrue(halfSuv.estimatedFarePkr > halfExecutive.estimatedFarePkr)
        assertEquals(1.0, com.example.ui.passenger.vehicleTypeMultiplier(VehicleClass.STANDARD), 0.01)
        assertEquals(1.3, com.example.ui.passenger.vehicleTypeMultiplier(VehicleClass.EXECUTIVE), 0.01)
        assertEquals(1.73, com.example.ui.passenger.vehicleTypeMultiplier(VehicleClass.SUV), 0.01)
        assertTrue(
            com.example.ui.passenger.estimateFareByMultiplier(300, VehicleClass.SUV) >
                com.example.ui.passenger.estimateFareByMultiplier(300, VehicleClass.EXECUTIVE)
        )
    }

    @Test
    fun passengerBookScreen_fareEstimatorUpdatesPriceAndFinalizesCalculatedBooking() {
        var finalizedFarePkr = 0L
        var finalizedVehicleClass: VehicleClass? = null

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                PassengerBookScreen(
                    language = AppLanguage.EN,
                    fares = DefaultTaxiCatalog.defaultFares,
                    userProfileState = UiState.Success(
                        UserProfile(
                            id = "pax_1",
                            userId = "pax_1",
                            fullName = "Zainab Tareen",
                            phone = "+923001112233",
                            role = UserRole.PASSENGER.name
                        )
                    ),
                    defaultName = "Zainab Tareen",
                    isBusy = false,
                    onBookRide = { _, _, _, _, _, _, _, vc, _, _, fareRule, onDone ->
                        finalizedVehicleClass = vc
                        finalizedFarePkr = fareRule.baseFarePkr
                        onDone()
                    },
                    onGoToTrips = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Default: 690 km Standard -> Est. PKR 18,500
        composeTestRule.onNodeWithTag("fare_estimator_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("fare_calc_distance_value").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("690 km").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fare_calc_multiplier_formula").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Est. PKR 18,500").performScrollTo().assertIsDisplayed()

        // Change vehicle type inside calculator to SUV (32,000 PKR full route)
        composeTestRule.onNodeWithTag("fare_calc_vehicle_suv").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Est. PKR 32,000").performScrollTo().assertIsDisplayed()

        // Select Khuzdar corridor preset (305 km) -> 32000 * 305 / 690 = 14,145 PKR
        composeTestRule.onNodeWithTag("fare_calc_preset_305").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("305 km").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Est. PKR 14,145").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Calculated for 305 km • Luxury SUV").performScrollTo().assertIsDisplayed()

        // Step distance up by +25 km -> 330 km (32000 * 330 / 690 = 15,304 PKR)
        composeTestRule.onNodeWithTag("fare_calc_increase_distance").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("330 km").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Est. PKR 15,304").performScrollTo().assertIsDisplayed()

        // Finalize booking and verify the calculated fare and vehicle class are submitted
        composeTestRule.onNodeWithTag("confirm_booking_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(VehicleClass.SUV, finalizedVehicleClass)
        assertEquals(15304L, finalizedFarePkr)
        composeTestRule.onNodeWithText("Booking Confirmed").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.waitForIdle()

        // Reset back to full route (690 km)
        composeTestRule.onNodeWithTag("fare_calc_reset_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("690 km").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Est. PKR 32,000").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun passengerTripsScreen_sosButtonShownOnlyForActiveTripsAndTriggersWithLiveLocation() {
        val app = context as Application
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val shadowLm = Shadows.shadowOf(locationManager)
        shadowLm.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val gpsLocation = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 27.81050
            longitude = 66.61220
            accuracy = 10f
            time = System.currentTimeMillis()
        }
        shadowLm.setLastKnownLocation(LocationManager.GPS_PROVIDER, gpsLocation)

        val pendingTrip = TaxiBooking(
            id = "bk_pending_no_sos",
            passengerId = "pax_1",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "Quetta",
            dropoffAddress = "Karachi",
            travelDate = "2026-11-30",
            travelTime = "08:00 AM",
            vehicleClass = VehicleClass.STANDARD.name,
            farePkr = 18500L,
            status = BookingStatus.PENDING.name
        )
        val activeTrip = TaxiBooking(
            id = "bk_active_sos",
            passengerId = "pax_1",
            driverId = "drv_1",
            driverName = "Bilal Baloch",
            driverPhone = "+923128844101",
            vehicleSummary = "Toyota Corolla GLi • QTA-4821",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "Serena Hotel, Quetta",
            dropoffAddress = "Clifton Block 5, Karachi",
            travelDate = "2026-11-27",
            travelTime = "08:00 AM",
            vehicleClass = VehicleClass.STANDARD.name,
            farePkr = 18500L,
            status = BookingStatus.IN_PROGRESS.name
        )
        val completedTrip = TaxiBooking(
            id = "bk_done_no_sos",
            passengerId = "pax_1",
            driverId = "drv_1",
            driverName = "Bilal Baloch",
            routeCode = RouteCode.KARACHI_TO_QUETTA.name,
            pickupAddress = "Airport, Karachi",
            dropoffAddress = "Quetta",
            travelDate = "2026-11-20",
            travelTime = "08:00 AM",
            vehicleClass = VehicleClass.STANDARD.name,
            farePkr = 18500L,
            status = BookingStatus.COMPLETED.name,
            paymentStatus = PaymentStatus.CASH_PAID.name
        )

        var sentBookingId: String? = null
        var sentLocation: SosLocationSnapshot? = null
        var sentNote: String? = null

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                PassengerTripsScreen(
                    language = AppLanguage.EN,
                    bookingsState = UiState.Success(listOf(pendingTrip, activeTrip, completedTrip)),
                    reviewsState = UiState.Success(emptyList()),
                    isBusy = false,
                    onCancelBooking = { _, _ -> },
                    onSubmitReview = { _, _, _ -> },
                    onSendSosAlert = { booking, location, note ->
                        sentBookingId = booking.id
                        sentLocation = location
                        sentNote = note
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // PENDING trip must not display SOS button
        composeTestRule.onNodeWithTag("sos_trigger_button_bk_pending_no_sos").assertDoesNotExist()
        composeTestRule.onNodeWithTag("sos_trigger_button_bk_done_no_sos").assertDoesNotExist()

        // Scroll to IN_PROGRESS trip and trigger SOS
        composeTestRule.onNode(hasScrollAction()).performScrollToIndex(2)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sos_trigger_button_bk_active_sos")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sos_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Send Emergency SOS Alert?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Live Location: 27.81050, 66.61220 (±10m)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sos_note_input").performTextInput("Vehicle stopped near Khuzdar")
        composeTestRule.onNodeWithTag("sos_confirm_send_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("bk_active_sos", sentBookingId)
        assertTrue(sentLocation?.hasLiveGps == true)
        assertEquals(27.81050, sentLocation?.latitude ?: 0.0, 0.0001)
        assertEquals(66.61220, sentLocation?.longitude ?: 0.0, 0.0001)
        assertEquals("Vehicle stopped near Khuzdar", sentNote)
    }

    @Test
    fun passengerBookScreen_showsActiveTripSosBannerOnlyDuringActiveTrip() {
        val activeTrip = TaxiBooking(
            id = "bk_home_sos",
            passengerId = "pax_1",
            driverId = "drv_1",
            driverName = "Tariq Mehmood",
            routeCode = RouteCode.KARACHI_TO_QUETTA.name,
            pickupAddress = "Clifton, Karachi",
            dropoffAddress = "Jinnah Town, Quetta",
            status = BookingStatus.IN_PROGRESS.name
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                PassengerBookScreen(
                    language = AppLanguage.EN,
                    fares = DefaultTaxiCatalog.defaultFares,
                    userProfileState = UiState.Success(null),
                    defaultName = "Zainab Tareen",
                    isBusy = false,
                    activeBookings = listOf(activeTrip),
                    onBookRide = { _, _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
                    onGoToTrips = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("passenger_home_sos_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_sos_button").assertIsDisplayed()
    }

    @Test
    fun adminOverviewTab_displaysLiveSosAlertAndAcknowledgesOrResolves() {
        var updatedAlertId: String? = null
        var updatedStatus: SosStatus? = null
        var updatedNote: String? = null

        val activeAlert = SosAlert(
            id = "sos_alert_1",
            bookingId = "bk_active_sos",
            passengerId = "pax_1",
            passengerName = "Zainab Tareen",
            passengerPhone = "+923001112233",
            driverId = "drv_1",
            driverName = "Bilal Baloch",
            driverPhone = "+923128844101",
            vehicleSummary = "Toyota Corolla GLi • QTA-4821",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            tripStatus = BookingStatus.IN_PROGRESS.name,
            pickupAddress = "Serena Hotel, Quetta",
            dropoffAddress = "Clifton Block 5, Karachi",
            latitude = 27.81050,
            longitude = 66.61220,
            accuracyMeters = 10.0,
            hasLiveGps = true,
            locationLabel = "27.81050, 66.61220 (±10m)",
            message = "Need urgent support near Khuzdar",
            status = SosStatus.ACTIVE.name
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                AdminOverviewTab(
                    language = AppLanguage.EN,
                    bookings = emptyList(),
                    drivers = emptyList(),
                    earnings = emptyList(),
                    onSeedDemoData = {},
                    onGoToFleet = {},
                    onGoToBookings = {},
                    onSignOut = {},
                    sosAlerts = listOf(activeAlert),
                    onUpdateSosStatus = { id, status, note ->
                        updatedAlertId = id
                        updatedStatus = status
                        updatedNote = note
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Emergency SOS Alerts (1 Active)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_sos_alert_card_sos_alert_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("SOS ACTIVE").assertIsDisplayed()
        composeTestRule.onNodeWithText("27.81050, 66.61220 (±10m)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Passenger Note: Need urgent support near Khuzdar").assertIsDisplayed()

        // Acknowledge alert
        composeTestRule.onNodeWithTag("admin_sos_ack_sos_alert_1")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals("sos_alert_1", updatedAlertId)
        assertEquals(SosStatus.ACKNOWLEDGED, updatedStatus)

        // Resolve alert with safety note
        composeTestRule.onNodeWithTag("admin_sos_resolve_sos_alert_1")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_sos_resolve_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_sos_resolve_note_input").performTextInput("Dispatched relief driver")
        composeTestRule.onNodeWithTag("admin_sos_resolve_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("sos_alert_1", updatedAlertId)
        assertEquals(SosStatus.RESOLVED, updatedStatus)
        assertEquals("Dispatched relief driver", updatedNote)
    }

    @Test
    fun passengerBookScreen_selectsIndividualSeatAndCargoOptionsAndSubmits() {
        var submittedSeats = -1
        var submittedNotes = ""
        var submittedClass: VehicleClass? = null

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                PassengerBookScreen(
                    language = AppLanguage.EN,
                    fares = DefaultTaxiCatalog.defaultFares,
                    userProfileState = UiState.Success(
                        UserProfile(
                            id = "pax_1",
                            userId = "pax_1",
                            fullName = "Zainab Tareen",
                            email = "zainab@example.com",
                            phone = "+923001112233",
                            role = UserRole.PASSENGER.name,
                            city = "Quetta",
                            blocked = false
                        )
                    ),
                    defaultName = "Zainab Tareen",
                    isBusy = false,
                    onBookRide = { _, _, _, _, _, _, _, vc, passengerCount, notes, _, onDone ->
                        submittedClass = vc
                        submittedSeats = passengerCount
                        submittedNotes = notes
                        onDone()
                    },
                    onGoToTrips = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("vehicle_class_suv").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Cargo & Luggage Space").performScrollTo()
        composeTestRule.onNodeWithTag("seat_option_4").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Total Fare (Cash)").performScrollTo()
        composeTestRule.onNodeWithTag("cargo_option_extra").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("confirm_booking_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(VehicleClass.SUV, submittedClass)
        assertEquals(4, submittedSeats)
        assertTrue(submittedNotes.contains("Cargo: EXTRA"))
    }

    @Test
    fun tripStatusTransitionTracker_emitsRealTimeAlertsForBookingConfirmDriverAssignAndArrival() {
        val initialTrip = TaxiBooking(
            id = "bk_existing_1",
            passengerId = "pax_1",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "Serena Hotel, Quetta",
            dropoffAddress = "Clifton, Karachi",
            travelDate = "2026-11-28",
            travelTime = "07:00 AM",
            farePkr = 18500L,
            status = BookingStatus.COMPLETED.name
        )

        // Initial snapshot seeds baseline without spamming old trip alerts
        val (baselineMap, baselineAlerts) = TripStatusTransitionTracker.detectTripAlerts(
            previousById = null,
            currentBookings = listOf(initialTrip)
        )
        assertEquals(0, baselineAlerts.size)

        // New PENDING booking -> Booking Confirmed alert
        val newPendingBooking = TaxiBooking(
            id = "bk_live_999",
            passengerId = "pax_1",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "Serena Hotel, Quetta",
            dropoffAddress = "Clifton, Karachi",
            travelDate = "2026-11-29",
            travelTime = "08:00 AM",
            farePkr = 18500L,
            status = BookingStatus.PENDING.name
        )
        val (mapAfterCreate, createAlerts) = TripStatusTransitionTracker.detectTripAlerts(
            previousById = baselineMap,
            currentBookings = listOf(newPendingBooking, initialTrip)
        )
        assertEquals(1, createAlerts.size)
        assertEquals("PENDING", createAlerts[0].statusKey)
        assertTrue(createAlerts[0].titleEn.contains("Booking Confirmed"))

        // Driver assigned -> Driver Assigned alert
        val assignedBooking = newPendingBooking.copy(
            driverId = "drv_1",
            driverName = "Bilal Baloch",
            vehicleSummary = "Toyota Corolla GLi • QTA-4821",
            status = BookingStatus.ASSIGNED.name
        )
        val (mapAfterAssign, assignAlerts) = TripStatusTransitionTracker.detectTripAlerts(
            previousById = mapAfterCreate,
            currentBookings = listOf(assignedBooking, initialTrip)
        )
        assertEquals(1, assignAlerts.size)
        assertEquals("ASSIGNED", assignAlerts[0].statusKey)
        assertTrue(assignAlerts[0].titleEn.contains("Driver Assigned"))
        assertTrue(assignAlerts[0].bodyEn.contains("Bilal Baloch"))

        // Driver arrives / trip starts -> Driver Arrived alert
        val inProgressBooking = assignedBooking.copy(status = BookingStatus.IN_PROGRESS.name)
        val (_, arrivalAlerts) = TripStatusTransitionTracker.detectTripAlerts(
            previousById = mapAfterAssign,
            currentBookings = listOf(inProgressBooking, initialTrip)
        )
        assertEquals(1, arrivalAlerts.size)
        assertEquals("IN_PROGRESS", arrivalAlerts[0].statusKey)
        assertTrue(arrivalAlerts[0].titleEn.contains("Driver Arrived"))
    }

    @Test
    fun fcmPayloadAndNotificationHelper_postsSystemNotificationsWithChannel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)
        notificationManager.cancelAll()

        // 1. Booking confirmation FCM payload (English)
        TripNotificationHelper.handleFcmPayload(
            context = app,
            data = mapOf(
                "bookingId" to "bk_fcm_1",
                "tripStatus" to "BOOKING_CONFIRMED",
                "route" to "Quetta → Karachi"
            ),
            language = AppLanguage.EN
        )

        // 2. Driver arrival FCM payload (Urdu)
        TripNotificationHelper.handleFcmPayload(
            context = app,
            data = mapOf(
                "bookingId" to "bk_fcm_1",
                "tripStatus" to "DRIVER_ARRIVED",
                "driverName" to "Bilal Baloch",
                "route" to "Quetta → Karachi"
            ),
            language = AppLanguage.UR
        )

        // 3. System broadcast payload routed to announcements channel
        TripNotificationHelper.handleFcmPayload(
            context = app,
            data = mapOf(
                "type" to "SYSTEM",
                "title" to "RCD Highway Weather Update",
                "body" to "Clear visibility across Khuzdar and Bela today."
            ),
            language = AppLanguage.EN
        )

        val posted = shadowNotificationManager.allNotifications
        assertEquals(3, posted.size)
        val tripChannel = notificationManager.getNotificationChannel(TripNotificationHelper.CHANNEL_ID)
        val promoChannel = notificationManager.getNotificationChannel(TripNotificationHelper.CHANNEL_ANNOUNCEMENTS_ID)
        assertNotNull(tripChannel)
        assertNotNull(promoChannel)

        val titles = posted.map { it.extras.getString(Notification.EXTRA_TITLE).orEmpty() }
        val texts = posted.map { it.extras.getString(Notification.EXTRA_TEXT).orEmpty() }
        assertTrue(titles.any { it.contains("Booking Confirmed") })
        assertTrue(titles.any { it.contains("ڈرائیور پہنچ گیا") })
        assertTrue(titles.any { it.contains("RCD Highway Weather Update") })
        assertTrue(texts.any { it.contains("Quetta → Karachi") })
        assertTrue(texts.any { it.contains("Bilal Baloch") })
    }

    @Test
    fun corridorCoordinatesAndRealtimeDbUrl_resolveQuettaKarachiWaypointsSafely() {
        val forward = CorridorCoordinates.polylineForRoute(RouteCode.QUETTA_TO_KARACHI)
        val reverse = CorridorCoordinates.polylineForRoute(RouteCode.KARACHI_TO_QUETTA)

        assertEquals(5, forward.size)
        assertEquals(CorridorCoordinates.QUETTA, forward.first())
        assertEquals(CorridorCoordinates.KARACHI, forward.last())
        assertEquals(CorridorCoordinates.KARACHI, reverse.first())
        assertEquals(CorridorCoordinates.QUETTA, reverse.last())

        assertEquals(
            "https://custom-db.firebaseio.com",
            LiveTrackingRepository.resolveRealtimeDbUrl("https://custom-db.firebaseio.com", "proj-1")
        )
        assertEquals(
            "https://gen-lang-client-0022109009-default-rtdb.firebaseio.com",
            LiveTrackingRepository.resolveRealtimeDbUrl(null, "gen-lang-client-0022109009")
        )
        assertTrue(!hasConfiguredMapsApiKey("MY_MAPS_API_KEY"))
        assertTrue(!hasConfiguredMapsApiKey(""))
        assertTrue(hasConfiguredMapsApiKey("AIzaSyRealTestKey123456"))
    }

    @Test
    fun liveCorridorMapCard_displaysLiveDriverCoordinatesAndActions() {
        val liveLoc = LiveTripLocation(
            bookingId = "bk_live_map_1",
            driverId = "drv_1",
            driverName = "Bilal Baloch",
            vehicleSummary = "Toyota Corolla GLi • QTA-4821",
            tripStatus = BookingStatus.IN_PROGRESS.name,
            latitude = 27.80123,
            longitude = 66.61789,
            accuracyMeters = 8.0,
            speedKmh = 84.0,
            bearing = 180f,
            updatedAtMs = 1_700_000_000_000L
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                LiveCorridorMapCard(
                    language = AppLanguage.EN,
                    routeCode = RouteCode.QUETTA_TO_KARACHI,
                    liveLocation = liveLoc,
                    testTagPrefix = "test_live_map"
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("test_live_map_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("LIVE GPS").assertIsDisplayed()
        composeTestRule.onNodeWithText("27.80123, 66.61789", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("84 km/h", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Bilal Baloch • Toyota Corolla GLi • QTA-4821", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("km to Karachi • On N-25", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_live_map_open_fullscreen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_live_map_open_external").assertIsDisplayed()
    }

    @Test
    fun driverJobsScreen_showsLiveGpsSharingSwitchAndMapForActiveTrip() {
        val driver = DriverProfile(
            id = "drv_1",
            userId = "drv_1",
            fullName = "Bilal Baloch",
            phone = "+923001112233",
            city = "Quetta",
            cnicNumber = "54400-1234567-1",
            licenseNumber = "QTA-99881",
            vehicleSummary = "Toyota Corolla GLi • QTA-4821",
            verificationStatus = DriverVerificationStatus.APPROVED.name,
            online = true,
            blocked = false
        )
        val activeTrip = TaxiBooking(
            id = "bk_drv_active_1",
            passengerId = "pax_1",
            passengerName = "Zainab Tareen",
            passengerPhone = "+923009998877",
            driverId = "drv_1",
            driverName = "Bilal Baloch",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            pickupAddress = "Serena Hotel, Quetta",
            dropoffAddress = "Clifton, Karachi",
            travelDate = "2026-11-29",
            travelTime = "08:00 AM",
            vehicleClass = VehicleClass.STANDARD.name,
            passengerCount = 2L,
            farePkr = 18500L,
            driverEarningPkr = 17575L,
            status = BookingStatus.IN_PROGRESS.name
        )

        composeTestRule.setContent {
            QuettaKarachiTaxiTheme {
                DriverJobsScreen(
                    language = AppLanguage.EN,
                    driverState = UiState.Success(driver),
                    pendingState = UiState.Success(emptyList()),
                    assignedState = UiState.Success(listOf(activeTrip)),
                    reviewsState = UiState.Success(emptyList()),
                    onToggleOnline = {},
                    onAccept = { _, _ -> },
                    onReject = {},
                    onStartTrip = {},
                    onCompleteTrip = {},
                    onGoToDocs = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("driver_live_gps_switch_bk_drv_active_1")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("driver_live_map_bk_drv_active_1_card")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun customTaxiPinDrawable_convertsToBitmapForFlatRotatedMarker() {
        val bitmap = vectorDrawableToBitmap(context, R.drawable.ic_taxi_pin)
        assertNotNull(bitmap)
        assertTrue((bitmap?.width ?: 0) > 0)
        assertTrue((bitmap?.height ?: 0) > 0)
    }

    @Test
    fun mapsUtilsCorridorGeometryAndLiveLocationModel_workAsExpected() {
        val khuzdar = CorridorCoordinates.KHUZDAR
        val distToKarachi = CorridorCoordinates.remainingDistanceKm(RouteCode.QUETTA_TO_KARACHI, khuzdar)
        val totalLen = CorridorCoordinates.totalCorridorLengthKm(RouteCode.QUETTA_TO_KARACHI)
        val onCorridor = CorridorCoordinates.isOnCorridor(RouteCode.QUETTA_TO_KARACHI, khuzdar)
        val heading = CorridorCoordinates.headingTowardDestination(RouteCode.QUETTA_TO_KARACHI, khuzdar)

        assertTrue(distToKarachi in 250..420)
        assertTrue(totalLen in 550..750)
        assertTrue(onCorridor)
        assertTrue(heading in 0f..360f)

        val offRoute = com.google.android.gms.maps.model.LatLng(31.5204, 74.3587) // Lahore
        assertTrue(!CorridorCoordinates.isOnCorridor(RouteCode.QUETTA_TO_KARACHI, offRoute))

        val liveLoc = com.example.data.location.LiveLocation(
            name = "Bilal Baloch",
            lat = 27.8,
            lng = 66.61,
            bearing = 175f
        )
        assertEquals("online", liveLoc.status)
        assertEquals("live_locations", LiveTrackingRepository.NODE_LIVE_LOCATIONS)

        assertEquals(20f, com.example.ui.components.MarkerAnimator.shortestAngleDelta(350f, 10f), 0.01f)
        assertEquals(-20f, com.example.ui.components.MarkerAnimator.shortestAngleDelta(10f, 350f), 0.01f)
        assertEquals(90f, com.example.ui.components.MarkerAnimator.shortestAngleDelta(0f, 90f), 0.01f)
    }
}
