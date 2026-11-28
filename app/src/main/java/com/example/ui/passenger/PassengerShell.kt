package com.example.ui.passenger

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.i18n.ProvideAppLocale
import com.example.data.location.LiveTripLocation
import com.example.data.location.SosLocationSnapshot
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.BookingStatus
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintRecord
import com.example.data.model.ComplaintStatus
import com.example.data.model.DriverReview
import com.example.data.model.FareRule
import com.example.data.model.PaymentStatus
import com.example.data.model.RouteCode
import com.example.data.model.RouteInfo
import com.example.data.model.SosAlert
import com.example.data.model.SosStatus
import com.example.data.model.TaxiBooking
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.model.VehicleClass
import com.example.data.model.safeEnum
import com.example.notifications.TripNotificationHelper
import com.example.data.remote.DefaultTaxiCatalog
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.CallActionChip
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveCorridorMapCard
import com.example.ui.components.RouteCorridorStrip
import com.example.ui.components.StarRatingBar
import com.example.ui.components.appFilterChipBorder
import com.example.ui.components.appFilterChipColors
import com.example.ui.components.formatPkr
import com.example.ui.components.vehicleClassIcon
import com.example.ui.theme.AppBackgroundWhite
import com.example.ui.theme.AppCharcoal
import com.example.ui.theme.AppMutedGrey
import com.example.ui.theme.AppOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TaxiYellow
import com.example.ui.theme.TaxiYellowContainer
import com.example.ui.theme.TaxiYellowDeep
import com.example.ui.theme.TaxiYellowHighlight
import com.example.ui.viewmodel.TaxiViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class PassengerTab { BOOK, TRIPS, HISTORY, PROFILE }
enum class CargoOption { LIGHT, STANDARD, EXTRA }

@Composable
fun PassengerShell(
    viewModel: TaxiViewModel,
    language: AppLanguage,
    openTripsInitially: Boolean = false,
    onSignOut: () -> Unit
) {
    ProvideAppLocale(language = language) {
        var currentTab by remember(openTripsInitially) {
            mutableStateOf(if (openTripsInitially) PassengerTab.TRIPS else PassengerTab.BOOK)
        }
        val fares by viewModel.fares.collectAsStateWithLifecycle()
        val routes by viewModel.routes.collectAsStateWithLifecycle()
        val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
        val bookingsState by viewModel.passengerBookings.collectAsStateWithLifecycle()
        val passengerReviewsState by viewModel.passengerReviews.collectAsStateWithLifecycle()
        val passengerSosAlertsState by viewModel.passengerSosAlerts.collectAsStateWithLifecycle()
        val userComplaintsState by viewModel.userComplaints.collectAsStateWithLifecycle()
        val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
        val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
        val passengerBookingsList = (bookingsState as? UiState.Success)?.data.orEmpty()
        val passengerSosAlertsList = (passengerSosAlertsState as? UiState.Success)?.data.orEmpty()

        if (currentTab != PassengerTab.BOOK) {
            BackHandler { currentTab = PassengerTab.BOOK }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                val navItemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AppCharcoal,
                    selectedTextColor = AppCharcoal,
                    indicatorColor = TaxiYellow,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = currentTab == PassengerTab.BOOK,
                        onClick = { currentTab = PassengerTab.BOOK },
                        icon = { Icon(Icons.Default.LocalTaxi, contentDescription = null) },
                        label = { Text(AppStrings.navBookRide()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("passenger_nav_book")
                    )
                    NavigationBarItem(
                        selected = currentTab == PassengerTab.TRIPS,
                        onClick = { currentTab = PassengerTab.TRIPS },
                        icon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
                        label = { Text(AppStrings.navMyTrips()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("passenger_nav_trips")
                    )
                    NavigationBarItem(
                        selected = currentTab == PassengerTab.HISTORY,
                        onClick = { currentTab = PassengerTab.HISTORY },
                        icon = { Icon(Icons.Default.History, contentDescription = null) },
                        label = { Text(AppStrings.navHistory()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("passenger_nav_history")
                    )
                    NavigationBarItem(
                        selected = currentTab == PassengerTab.PROFILE,
                        onClick = { currentTab = PassengerTab.PROFILE },
                        icon = { Icon(Icons.Default.Person, contentDescription = null) },
                        label = { Text(AppStrings.navProfile()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("passenger_nav_profile")
                    )
                }
            }
        ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
            ) {
                when (currentTab) {
                    PassengerTab.BOOK -> PassengerBookScreen(
                        language = language,
                        fares = fares,
                        routes = routes,
                        userProfileState = userProfileState,
                        defaultName = viewModel.displayName,
                        isBusy = isBusy,
                        activeBookings = passengerBookingsList,
                        sosAlerts = passengerSosAlertsList,
                        onSendSosAlert = { booking, locationSnapshot, message ->
                            viewModel.triggerSosAlert(booking, locationSnapshot, message)
                        },
                        onBookRide = { name, phone, route, pickup, dropoff, date, time, vc, count, notes, fareRule, onDone ->
                            viewModel.createBooking(
                                passengerName = name,
                                passengerPhone = phone,
                                routeCode = route,
                                pickupAddress = pickup,
                                dropoffAddress = dropoff,
                                travelDate = date,
                                travelTime = time,
                                vehicleClass = vc,
                                passengerCount = count,
                                notes = notes,
                                fareRule = fareRule,
                                onBooked = {
                                    onDone()
                                }
                            )
                        },
                        onGoToTrips = { currentTab = PassengerTab.TRIPS }
                    )

                    PassengerTab.TRIPS -> PassengerTripsScreen(
                        language = language,
                        bookingsState = bookingsState,
                        reviewsState = passengerReviewsState,
                        sosAlertsState = passengerSosAlertsState,
                        isBusy = isBusy,
                        onCancelBooking = { id, reason -> viewModel.cancelBooking(id, reason) },
                        onSubmitReview = { booking, rating, comment ->
                            viewModel.submitDriverReview(booking, rating, comment)
                        },
                        onSendSosAlert = { booking, locationSnapshot, message ->
                            viewModel.triggerSosAlert(booking, locationSnapshot, message)
                        },
                        observeLiveLocation = { bookingId ->
                            viewModel.observeLiveTripLocation(bookingId)
                        },
                        onOpenHistory = { currentTab = PassengerTab.HISTORY }
                    )

                    PassengerTab.HISTORY -> PassengerTripHistoryScreen(
                        language = language,
                        bookingsState = bookingsState,
                        reviewsState = passengerReviewsState,
                        isBusy = isBusy,
                        onSubmitReview = { booking, rating, comment ->
                            viewModel.submitDriverReview(booking, rating, comment)
                        },
                        onGoToBook = { currentTab = PassengerTab.BOOK }
                    )

                    PassengerTab.PROFILE -> PassengerProfileScreen(
                        language = language,
                        userProfileState = userProfileState,
                        notificationsState = notificationsState,
                        complaintsState = userComplaintsState,
                        fallbackName = viewModel.displayName,
                        fallbackEmail = viewModel.userEmail,
                        isBusy = isBusy,
                        onSaveProfile = { name, phone, city -> viewModel.savePassengerProfile(name, phone, city) },
                        onMarkNotificationRead = { viewModel.markNotificationRead(it) },
                        onSubmitComplaint = { category, subject, desc ->
                            viewModel.submitComplaint(UserRole.PASSENGER, "", category, subject, desc)
                        },
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
    }
}

@Composable
internal fun PassengerBookScreen(
    language: AppLanguage,
    fares: List<FareRule>,
    userProfileState: UiState<com.example.data.model.UserProfile?>,
    defaultName: String,
    isBusy: Boolean,
    onBookRide: (
        name: String,
        phone: String,
        route: RouteCode,
        pickup: String,
        dropoff: String,
        date: String,
        time: String,
        vc: VehicleClass,
        count: Int,
        notes: String,
        fareRule: FareRule,
        onDone: () -> Unit
    ) -> Unit,
    onGoToTrips: () -> Unit,
    routes: List<RouteInfo> = DefaultTaxiCatalog.defaultRoutes,
    activeBookings: List<TaxiBooking> = emptyList(),
    sosAlerts: List<SosAlert> = emptyList(),
    onSendSosAlert: (TaxiBooking, SosLocationSnapshot, String) -> Unit = { _, _, _ -> }
) {
    ProvideAppLocale(language = language) {
        val user = (userProfileState as? UiState.Success)?.data
        val isBlocked = user?.blocked == true
        val triggerSosFlow = rememberSosFlowTrigger(
            language = language,
            isBusy = isBusy,
            onSendSosAlert = onSendSosAlert
        )
        val activeSosBooking = remember(activeBookings) {
            activeBookings.firstOrNull { it.status == BookingStatus.IN_PROGRESS.name }
                ?: activeBookings.firstOrNull { it.status == BookingStatus.ASSIGNED.name }
        }
        val latestSosForActiveBooking = remember(sosAlerts, activeSosBooking) {
            activeSosBooking?.let { bk -> sosAlerts.firstOrNull { it.bookingId == bk.id } }
        }

    var selectedRoute by remember { mutableStateOf(RouteCode.QUETTA_TO_KARACHI) }
    var selectedClass by remember { mutableStateOf(VehicleClass.STANDARD) }
    val activeRouteDistanceKm = remember(routes, selectedRoute) {
        routes.firstOrNull { it.routeCode == selectedRoute.name }?.distanceKm?.toInt()
            ?: DEFAULT_CORRIDOR_DISTANCE_KM
    }
    var distanceKm by remember { mutableIntStateOf(activeRouteDistanceKm) }
    var pickupAddress by remember { mutableStateOf("Serena Hotel, Zarghoon Road, Quetta") }
    var dropoffAddress by remember { mutableStateOf("Clifton Block 5, Karachi") }
    var passengerName by remember { mutableStateOf(defaultName.ifBlank { "Passenger" }) }
    var passengerPhone by remember { mutableStateOf("+923001234567") }
    var passengerCount by remember { mutableIntStateOf(2) }
    var selectedCargo by remember { mutableStateOf(CargoOption.STANDARD) }
    var cargoSelectedExplicitly by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    LaunchedEffect(user) {
        if (user != null) {
            if (user.fullName.isNotBlank()) passengerName = user.fullName
            if (user.phone.isNotBlank() && user.phone != "+923000000000") passengerPhone = user.phone
        }
    }

    val dateOptions = remember {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        (0..3).map { offset ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, offset)
            fmt.format(cal.time)
        }
    }
    val timeOptions = remember { listOf("06:30 AM", "08:00 AM", "10:00 AM", "02:00 PM", "09:00 PM") }
    var selectedDate by remember { mutableStateOf(dateOptions.first()) }
    var selectedTime by remember { mutableStateOf("08:00 AM") }
    var showConfirmedDialog by remember { mutableStateOf(false) }

    val activeFare = remember(fares, selectedRoute, selectedClass) {
        fares.firstOrNull {
            it.routeCode == selectedRoute.name && it.vehicleClass == selectedClass.name
        } ?: FareRule(
            routeCode = selectedRoute.name,
            vehicleClass = selectedClass.name,
            baseFarePkr = when (selectedClass) {
                VehicleClass.STANDARD -> 18500L
                VehicleClass.EXECUTIVE -> 24000L
                VehicleClass.SUV -> 32000L
            },
            commissionRate = 0.05
        )
    }
    val standardBaseFarePkr = remember(fares, selectedRoute) {
        fares.firstOrNull {
            it.routeCode == selectedRoute.name && it.vehicleClass == VehicleClass.STANDARD.name
        }?.baseFarePkr ?: 18500L
    }
    val vehicleMultipliers = remember(fares, selectedRoute, standardBaseFarePkr) {
        VehicleClass.entries.associateWith { vc ->
            val vcFare = fares.firstOrNull {
                it.routeCode == selectedRoute.name && it.vehicleClass == vc.name
            }?.baseFarePkr ?: when (vc) {
                VehicleClass.STANDARD -> 18500L
                VehicleClass.EXECUTIVE -> 24000L
                VehicleClass.SUV -> 32000L
            }
            if (standardBaseFarePkr > 0L) vcFare.toDouble() / standardBaseFarePkr.toDouble()
            else vehicleTypeMultiplier(vc)
        }
    }
    val fareEstimate = remember(distanceKm, selectedClass, activeFare, activeRouteDistanceKm, standardBaseFarePkr) {
        calculateFareEstimate(
            distanceKm = distanceKm,
            vehicleClass = selectedClass,
            activeFare = activeFare,
            routeDistanceKm = activeRouteDistanceKm,
            standardBaseFarePkr = standardBaseFarePkr
        )
    }
    val effectiveFareRule = remember(activeFare, fareEstimate) {
        activeFare.copy(baseFarePkr = fareEstimate.estimatedFarePkr)
    }

    val quettaSpots = listOf("Serena Hotel, Quetta", "Jinnah Town, Quetta", "Sariab Road, Quetta", "Quetta Airport")
    val karachiSpots = listOf("Clifton Block 5, Karachi", "Jinnah Airport, Karachi", "Saddar, Karachi", "Gulshan-e-Iqbal, Karachi")
    val pickupPresets = if (selectedRoute == RouteCode.QUETTA_TO_KARACHI) quettaSpots else karachiSpots
    val dropoffPresets = if (selectedRoute == RouteCode.QUETTA_TO_KARACHI) karachiSpots else quettaSpots

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isBlocked) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    text = stringResource(R.string.passenger_blocked_banner),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        if (activeSosBooking != null) {
            ActiveTripSosBanner(
                language = language,
                activeBooking = activeSosBooking,
                latestAlert = latestSosForActiveBooking,
                isBusy = isBusy,
                onTriggerSosClick = triggerSosFlow
            )
        }

        // Route Banner Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, TaxiYellow)
        ) {
            Box {
                AsyncImage(
                    model = R.drawable.img_route_banner,
                    contentDescription = "Quetta Karachi Highway Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.25f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.passenger_banner_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.passenger_banner_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TaxiYellowHighlight
                    )
                }
            }
        }

        // Route Selector
        Text(
            text = stringResource(R.string.passenger_step_route),
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RouteCode.entries.forEach { route ->
                val selected = selectedRoute == route
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) TaxiYellow else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.5.dp,
                        if (selected) TaxiYellowDeep else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            selectedRoute = route
                            distanceKm = routes.firstOrNull { it.routeCode == route.name }?.distanceKm?.toInt()
                                ?: DEFAULT_CORRIDOR_DISTANCE_KM
                            if (route == RouteCode.QUETTA_TO_KARACHI) {
                                pickupAddress = quettaSpots.first()
                                dropoffAddress = karachiSpots.first()
                            } else {
                                pickupAddress = karachiSpots.first()
                                dropoffAddress = quettaSpots.first()
                            }
                        }
                        .testTag("route_${route.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = AppCharcoal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.routeTitle(route),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = AppCharcoal
                        )
                    }
                }
            }
        }

        RouteCorridorStrip(routeCode = selectedRoute, language = language)

        // Pickup & Dropoff
        Text(
            text = stringResource(R.string.passenger_step_locations),
            style = MaterialTheme.typography.titleMedium
        )
        val bookChipColors = appFilterChipColors()
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            pickupPresets.forEach { preset ->
                val selected = pickupAddress == preset
                FilterChip(
                    selected = selected,
                    onClick = { pickupAddress = preset },
                    label = {
                        Text(
                            text = preset.substringBefore(","),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    colors = bookChipColors,
                    border = appFilterChipBorder(selected)
                )
            }
        }
        OutlinedTextField(
            value = pickupAddress,
            onValueChange = { pickupAddress = it },
            label = { Text(stringResource(R.string.passenger_pickup_label)) },
            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = AppCharcoal) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pickup_input")
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            dropoffPresets.forEach { preset ->
                val selected = dropoffAddress == preset
                FilterChip(
                    selected = selected,
                    onClick = { dropoffAddress = preset },
                    label = {
                        Text(
                            text = preset.substringBefore(","),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    colors = bookChipColors,
                    border = appFilterChipBorder(selected)
                )
            }
        }
        OutlinedTextField(
            value = dropoffAddress,
            onValueChange = { dropoffAddress = it },
            label = { Text(stringResource(R.string.passenger_dropoff_label)) },
            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = AppCharcoal) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dropoff_input")
        )

        // Date & Time
        Text(
            text = stringResource(R.string.passenger_step_datetime),
            style = MaterialTheme.typography.titleMedium,
            color = AppCharcoal
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            dateOptions.forEach { date ->
                val selected = selectedDate == date
                FilterChip(
                    selected = selected,
                    onClick = { selectedDate = date },
                    leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = {
                        Text(
                            text = date,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    colors = bookChipColors,
                    border = appFilterChipBorder(selected)
                )
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            timeOptions.forEach { time ->
                val selected = selectedTime == time
                FilterChip(
                    selected = selected,
                    onClick = { selectedTime = time },
                    leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = {
                        Text(
                            text = time,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    colors = bookChipColors,
                    border = appFilterChipBorder(selected)
                )
            }
        }

        // Private Car Class & Admin-Controlled Fare
        Text(
            text = stringResource(R.string.passenger_step_car),
            style = MaterialTheme.typography.titleMedium,
            color = AppCharcoal
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            VehicleClass.entries.forEach { vc ->
                val fareObj = fares.firstOrNull {
                    it.routeCode == selectedRoute.name && it.vehicleClass == vc.name
                }
                val fareAmount = fareObj?.baseFarePkr ?: when (vc) {
                    VehicleClass.STANDARD -> 18500L
                    VehicleClass.EXECUTIVE -> 24000L
                    VehicleClass.SUV -> 32000L
                }
                val selected = selectedClass == vc
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) TaxiYellowContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (selected) 2.dp else 1.dp,
                        if (selected) TaxiYellowDeep else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { selectedClass = vc }
                        .testTag("vehicle_class_${vc.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) TaxiYellow else AppBackgroundWhite,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) AppCharcoal else AppOutline
                                ),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = vehicleClassIcon(vc),
                                        contentDescription = AppStrings.vehicleClassLabel(vc),
                                        tint = if (selected) AppCharcoal else AppMutedGrey,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = AppStrings.vehicleClassLabel(vc),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = AppCharcoal
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = TaxiYellowDeep,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = AppStrings.vehicleClassDesc(vc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppMutedGrey
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) TaxiYellow else AppBackgroundWhite,
                            border = BorderStroke(1.dp, if (selected) TaxiYellowDeep else AppOutline)
                        ) {
                            Text(
                                text = formatPkr(fareAmount),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = AppCharcoal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        FareEstimatorCard(
            language = language,
            selectedRoute = selectedRoute,
            selectedClass = selectedClass,
            distanceKm = distanceKm,
            estimate = fareEstimate,
            onDistanceChange = { distanceKm = it },
            onSelectVehicleClass = { selectedClass = it },
            vehicleMultipliers = vehicleMultipliers
        )

        // Passenger Contact & Count
        Text(
            text = stringResource(R.string.passenger_step_contact),
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = passengerName,
                onValueChange = { passengerName = it },
                label = { Text(stringResource(R.string.label_full_name)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = passengerPhone,
                onValueChange = { passengerPhone = it },
                label = { Text(stringResource(R.string.label_mobile_number)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, AppOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.EventSeat,
                            contentDescription = null,
                            tint = AppCharcoal,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.label_select_seats),
                            style = MaterialTheme.typography.titleSmall,
                            color = AppCharcoal
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TaxiYellowContainer,
                        border = BorderStroke(1.dp, TaxiYellow)
                    ) {
                        Text(
                            text = stringResource(R.string.label_seats_selected_count, passengerCount),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AppCharcoal,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..6).forEach { seatNum ->
                        val selected = passengerCount == seatNum
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) TaxiYellow else AppBackgroundWhite,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) AppCharcoal else AppOutline
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { passengerCount = seatNum }
                                .testTag("seat_option_$seatNum")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EventSeat,
                                    contentDescription = null,
                                    tint = if (selected) AppCharcoal else AppMutedGrey,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = seatNum.toString(),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                    ),
                                    color = if (selected) AppCharcoal else AppMutedGrey
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Luggage,
                        contentDescription = null,
                        tint = AppCharcoal,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.label_cargo_options),
                        style = MaterialTheme.typography.titleSmall,
                        color = AppCharcoal
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CargoOption.entries.forEach { cargo ->
                        val selected = selectedCargo == cargo
                        val (cargoIcon, cargoLabel) = when (cargo) {
                            CargoOption.LIGHT -> Icons.Default.WorkOutline to stringResource(R.string.cargo_light)
                            CargoOption.STANDARD -> Icons.Default.Luggage to stringResource(R.string.cargo_standard)
                            CargoOption.EXTRA -> Icons.Default.LocalShipping to stringResource(R.string.cargo_extra)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) TaxiYellow else AppBackgroundWhite,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) AppCharcoal else AppOutline
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedCargo = cargo
                                    cargoSelectedExplicitly = true
                                }
                                .testTag("cargo_option_${cargo.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = cargoIcon,
                                    contentDescription = cargoLabel,
                                    tint = if (selected) AppCharcoal else AppMutedGrey,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = cargoLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) AppCharcoal else AppMutedGrey
                                )
                            }
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(stringResource(R.string.label_luggage_notes)) },
            leadingIcon = { Icon(Icons.Default.Luggage, contentDescription = null, tint = AppMutedGrey) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Fare Summary & Cash Payment Policy
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = TaxiYellowContainer,
            border = BorderStroke(1.5.dp, TaxiYellow)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Payments,
                            contentDescription = null,
                            tint = AppCharcoal
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.label_total_fare_cash),
                            style = MaterialTheme.typography.titleMedium,
                            color = AppCharcoal
                        )
                    }
                    Text(
                        text = formatPkr(effectiveFareRule.baseFarePkr),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = AppCharcoal
                    )
                }
                if (fareEstimate.isCustomDistance) {
                    Text(
                        text = stringResource(
                            R.string.fare_calc_applied_note,
                            fareEstimate.distanceKm,
                            AppStrings.vehicleClassLabel(selectedClass)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = AppStrings.cashOnlyNote(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Button(
            onClick = {
                val combinedNotes = buildString {
                    if (cargoSelectedExplicitly) {
                        append("Cargo: ${selectedCargo.name}")
                    }
                    if (notes.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(notes.trim())
                    }
                }
                onBookRide(
                    passengerName,
                    passengerPhone,
                    selectedRoute,
                    pickupAddress,
                    dropoffAddress,
                    selectedDate,
                    selectedTime,
                    selectedClass,
                    passengerCount,
                    combinedNotes,
                    effectiveFareRule
                ) {
                    showConfirmedDialog = true
                }
            },
            enabled = !isBusy && !isBlocked,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TaxiYellow,
                contentColor = AppCharcoal
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("confirm_booking_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = AppCharcoal,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = vehicleClassIcon(selectedClass),
                    contentDescription = null,
                    tint = AppCharcoal,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.btn_confirm_booking),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = AppCharcoal
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

        if (showConfirmedDialog) {
            AlertDialog(
                onDismissRequest = { showConfirmedDialog = false },
                icon = {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = StatusSuccess,
                        modifier = Modifier.size(36.dp)
                    )
                },
                title = {
                    Text(stringResource(R.string.dialog_booking_confirmed_title))
                },
                text = {
                    Text(
                        stringResource(
                            R.string.dialog_booking_confirmed_body,
                            AppStrings.routeTitle(selectedRoute),
                            selectedDate,
                            selectedTime,
                            formatPkr(effectiveFareRule.baseFarePkr)
                        )
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showConfirmedDialog = false
                            onGoToTrips()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TaxiYellow,
                            contentColor = AppCharcoal
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalTaxi,
                            contentDescription = null,
                            tint = AppCharcoal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_view_my_trips))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showConfirmedDialog = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = AppCharcoal)
                    ) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            )
        }
    }
}

@Composable
internal fun PassengerTripsScreen(
    language: AppLanguage,
    bookingsState: UiState<List<TaxiBooking>>,
    reviewsState: UiState<List<DriverReview>>,
    isBusy: Boolean,
    onCancelBooking: (String, String) -> Unit,
    onSubmitReview: (TaxiBooking, Int, String) -> Unit,
    onOpenHistory: () -> Unit = {},
    sosAlertsState: UiState<List<SosAlert>> = UiState.Success(emptyList()),
    onSendSosAlert: (TaxiBooking, SosLocationSnapshot, String) -> Unit = { _, _, _ -> },
    observeLiveLocation: (String) -> Flow<LiveTripLocation?> = { flowOf(null) }
) {
    ProvideAppLocale(language = language) {
        val context = LocalContext.current
        var cancelTarget by remember { mutableStateOf<TaxiBooking?>(null) }
        var cancelReason by remember { mutableStateOf("") }
        var reviewTarget by remember { mutableStateOf<TaxiBooking?>(null) }
        var selectedRating by remember { mutableIntStateOf(5) }
        var reviewComment by remember { mutableStateOf("") }
        val triggerSosFlow = rememberSosFlowTrigger(
            language = language,
            isBusy = isBusy,
            onSendSosAlert = onSendSosAlert
        )
        val reviewsByBookingId = remember(reviewsState) {
            (reviewsState as? UiState.Success)?.data?.associateBy { it.bookingId }.orEmpty()
        }
        val latestSosByBookingId = remember(sosAlertsState) {
            (sosAlertsState as? UiState.Success)?.data
                ?.groupBy { it.bookingId }
                ?.mapValues { (_, list) -> list.firstOrNull() }
                .orEmpty()
        }

        when (bookingsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            is UiState.Error -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Default.History,
                    title = stringResource(R.string.trips_error_title),
                    subtitle = bookingsState.message
                )
            }

            is UiState.Success -> {
                val bookings = bookingsState.data
                if (bookings.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Default.LocalTaxi,
                            title = stringResource(R.string.trips_empty_title),
                            subtitle = stringResource(R.string.trips_empty_subtitle)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.trips_history_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onOpenHistory() },
                                    border = BorderStroke(1.dp, AppOutline),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppCharcoal),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("trips_open_history_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.btn_open_history))
                                }
                            }
                        }
                    items(bookings, key = { it.id }) { booking ->
                        val status = safeEnum(booking.status, BookingStatus.PENDING)
                        val route = safeEnum(booking.routeCode, RouteCode.QUETTA_TO_KARACHI)
                        val vc = safeEnum(booking.vehicleClass, VehicleClass.STANDARD)
                        val payStatus = safeEnum(booking.paymentStatus, PaymentStatus.UNPAID)

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                            shadowElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = AppStrings.routeTitle(route),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AppCharcoal
                                    )
                                    BookingStatusBadge(status = status, language = language)
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = vehicleClassIcon(vc),
                                        contentDescription = null,
                                        tint = AppCharcoal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${booking.travelDate} • ${booking.travelTime} • ${AppStrings.vehicleClassLabel(vc)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppMutedGrey
                                    )
                                }

                                HorizontalDivider()

                                Text(
                                    text = "${stringResource(R.string.label_pickup)}: ${booking.pickupAddress}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${stringResource(R.string.label_dropoff)}: ${booking.dropoffAddress}",
                                    style = MaterialTheme.typography.bodyMedium
                                )

                                // Assigned Driver Details
                                if (booking.driverId.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.label_assigned_driver, booking.driverName),
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            if (booking.vehicleSummary.isNotBlank()) {
                                                Text(
                                                    text = booking.vehicleSummary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (booking.driverPhone.isNotBlank()) {
                                                CallActionChip(
                                                    phone = booking.driverPhone,
                                                    label = stringResource(R.string.btn_call_driver),
                                                    context = context
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatPkr(booking.farePkr),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = AppCharcoal
                                    )
                                    Text(
                                        text = if (payStatus == PaymentStatus.CASH_PAID)
                                            stringResource(R.string.label_cash_paid)
                                        else
                                            stringResource(R.string.label_cash_due),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (payStatus == PaymentStatus.CASH_PAID) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (status == BookingStatus.ASSIGNED || status == BookingStatus.IN_PROGRESS) {
                                    val liveTripLocation by remember(booking.id) {
                                        observeLiveLocation(booking.id)
                                    }.collectAsStateWithLifecycle(initialValue = null)
                                    val latestSos = latestSosByBookingId[booking.id]
                                    val sosPin = if (latestSos?.hasLiveGps == true &&
                                        latestSos.latitude != null &&
                                        latestSos.longitude != null
                                    ) {
                                        latestSos.latitude to latestSos.longitude
                                    } else {
                                        null
                                    }
                                    LiveCorridorMapCard(
                                        language = language,
                                        routeCode = route,
                                        liveLocation = liveTripLocation,
                                        sosPin = sosPin,
                                        testTagPrefix = "passenger_live_map_${booking.id}"
                                    )
                                    val sosStatus = latestSos?.let { safeEnum(it.status, SosStatus.ACTIVE) }
                                    if (sosStatus == SosStatus.ACTIVE || sosStatus == SosStatus.ACKNOWLEDGED) {
                                        SosSentStatusPill(
                                            status = sosStatus,
                                            modifier = Modifier.testTag("sos_sent_badge_${booking.id}")
                                        )
                                    }
                                    Button(
                                        onClick = { triggerSosFlow(booking) },
                                        enabled = !isBusy,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StatusError,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("sos_trigger_button_${booking.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ReportProblem,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.btn_sos_emergency),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                                        )
                                    }
                                }

                                if (status == BookingStatus.PENDING || status == BookingStatus.ASSIGNED) {
                                    OutlinedButton(
                                        onClick = {
                                            cancelTarget = booking
                                            cancelReason = ""
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.6f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(stringResource(R.string.btn_cancel_booking))
                                    }
                                } else if (status == BookingStatus.COMPLETED && booking.driverId.isNotBlank()) {
                                    val existingReview = reviewsByBookingId[booking.id]
                                    if (existingReview != null) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = TaxiYellowContainer,
                                            border = BorderStroke(1.dp, TaxiYellow),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("submitted_review_card_${booking.id}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.label_your_driver_review),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        StarRatingBar(
                                                            rating = existingReview.rating.toInt(),
                                                            starSizeDp = 16
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = "${existingReview.rating}/5",
                                                            style = MaterialTheme.typography.labelMedium.copy(
                                                                fontFamily = JetBrainsMonoFontFamily,
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                    }
                                                }
                                                if (existingReview.comment.isNotBlank()) {
                                                    Text(
                                                        text = "\"${existingReview.comment}\"",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                reviewTarget = booking
                                                selectedRating = 5
                                                reviewComment = ""
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = TaxiYellow,
                                                contentColor = AppCharcoal
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("rate_driver_button_${booking.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = AppCharcoal,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.btn_rate_driver),
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                } else if (status == BookingStatus.CANCELLED && booking.cancellationReason.isNotBlank()) {
                                    Text(
                                        text = "${stringResource(R.string.label_reason)}: ${booking.cancellationReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusError
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

        cancelTarget?.let { booking ->
            AlertDialog(
                onDismissRequest = { cancelTarget = null },
                title = { Text(stringResource(R.string.dialog_cancel_booking_title)) },
                text = {
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text(stringResource(R.string.label_reason_optional)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onCancelBooking(booking.id, cancelReason)
                            cancelTarget = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                    ) {
                        Text(stringResource(R.string.btn_confirm_cancel))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { cancelTarget = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = AppCharcoal)
                    ) {
                        Text(stringResource(R.string.btn_keep_trip))
                    }
                }
            )
        }

        reviewTarget?.let { booking ->
            val ratingLabel = when (selectedRating) {
                5 -> stringResource(R.string.rating_label_5)
                4 -> stringResource(R.string.rating_label_4)
                3 -> stringResource(R.string.rating_label_3)
                2 -> stringResource(R.string.rating_label_2)
                else -> stringResource(R.string.rating_label_1)
            }
            AlertDialog(
                onDismissRequest = { reviewTarget = null },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = TaxiYellow,
                        modifier = Modifier.size(34.dp)
                    )
                },
                title = {
                    Text(
                        text = stringResource(
                            R.string.dialog_rate_driver_title,
                            booking.driverName.ifBlank { stringResource(R.string.label_driver_default) }
                        )
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "${AppStrings.routeTitle(safeEnum(booking.routeCode, RouteCode.QUETTA_TO_KARACHI))} • ${booking.vehicleSummary.ifBlank { "Private Car" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StarRatingBar(
                            rating = selectedRating,
                            onRatingSelected = { selectedRating = it }
                        )
                        Text(
                            text = ratingLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = TaxiYellowDeep
                        )
                        OutlinedTextField(
                            value = reviewComment,
                            onValueChange = { if (it.length <= 300) reviewComment = it },
                            label = { Text(stringResource(R.string.label_share_feedback)) },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("review_comment_input")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onSubmitReview(booking, selectedRating, reviewComment)
                            reviewTarget = null
                        },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("submit_review_button")
                    ) {
                        Text(stringResource(R.string.btn_submit_review))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { reviewTarget = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = AppCharcoal)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }
    }
}

@Composable
internal fun PassengerProfileScreen(
    language: AppLanguage,
    userProfileState: UiState<com.example.data.model.UserProfile?>,
    notificationsState: UiState<List<AppNotification>>,
    complaintsState: UiState<List<ComplaintRecord>>,
    fallbackName: String,
    fallbackEmail: String,
    isBusy: Boolean,
    onSaveProfile: (String, String, String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onSubmitComplaint: (ComplaintCategory, String, String) -> Unit,
    onSignOut: () -> Unit
) {
    ProvideAppLocale(language = language) {
        val profile = (userProfileState as? UiState.Success)?.data
        var name by remember { mutableStateOf(profile?.fullName?.ifBlank { fallbackName } ?: fallbackName) }
        var phone by remember { mutableStateOf(profile?.phone ?: "+923001234567") }
        var city by remember { mutableStateOf(profile?.city ?: "Quetta") }
        var showComplaintDialog by remember { mutableStateOf(false) }
        var complaintCategory by remember { mutableStateOf(ComplaintCategory.SERVICE) }
        var complaintSubject by remember { mutableStateOf("") }
        var complaintDescription by remember { mutableStateOf("") }

        LaunchedEffect(profile) {
            if (profile != null) {
                name = profile.fullName
                phone = profile.phone
                city = profile.city
            }
        }

        val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
        val complaints = (complaintsState as? UiState.Success)?.data.orEmpty()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = profile?.email?.ifBlank { fallbackEmail } ?: fallbackEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.label_full_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(stringResource(R.string.label_mobile_number)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val profileChipColors = appFilterChipColors()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Quetta", "Karachi").forEach { c ->
                            val selected = city == c
                            FilterChip(
                                selected = selected,
                                onClick = { city = c },
                                label = { Text(c) },
                                colors = profileChipColors,
                                border = appFilterChipBorder(selected)
                            )
                        }
                    }
                    Button(
                        onClick = { onSaveProfile(name, phone, city) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TaxiYellow,
                            contentColor = AppCharcoal
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.btn_save_profile), fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Notifications
            val notifContext = LocalContext.current
            var notificationsGranted by remember {
                mutableStateOf(TripNotificationHelper.hasNotificationPermission(notifContext))
            }
            val notifPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                notificationsGranted = granted || TripNotificationHelper.hasNotificationPermission(notifContext)
            }

            Text(
                text = stringResource(R.string.label_notifications),
                style = MaterialTheme.typography.titleMedium
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (notificationsGranted) Icons.Default.CheckCircle else Icons.Default.Notifications,
                            contentDescription = null,
                            tint = if (notificationsGranted) StatusSuccess else AppCharcoal,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (notificationsGranted) {
                                stringResource(R.string.push_alerts_active)
                            } else {
                                stringResource(R.string.push_alerts_disabled)
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = AppCharcoal
                        )
                    }
                    if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TaxiYellow,
                                contentColor = AppCharcoal
                            ),
                            modifier = Modifier.testTag("enable_push_alerts_button")
                        ) {
                            Text(
                                text = stringResource(R.string.btn_enable_push_alerts),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
            if (notifications.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.Notifications,
                    title = stringResource(R.string.notifications_empty_title),
                    subtitle = stringResource(R.string.notifications_empty_subtitle)
                )
            } else {
            notifications.forEach { n ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (n.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { if (!n.read && n.recipientId != "ALL") onMarkNotificationRead(n.id) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = if (language == AppLanguage.UR) n.titleUr else n.titleEn,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (language == AppLanguage.UR) n.bodyUr else n.bodyEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Support & Complaints
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.label_support_complaints),
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedButton(
                onClick = { showComplaintDialog = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppCharcoal),
                border = BorderStroke(1.dp, AppOutline),
                modifier = Modifier.testTag("open_complaint_dialog_button")
            ) {
                Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.btn_file_complaint))
            }
        }
        if (complaints.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.ReportProblem,
                title = stringResource(R.string.complaints_empty_title),
                subtitle = stringResource(R.string.complaints_empty_subtitle)
            )
        } else {
            complaints.forEach { cmp ->
                val cmpStatus = safeEnum(cmp.status, ComplaintStatus.OPEN)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cmp.subject,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = cmpStatus.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (cmpStatus == ComplaintStatus.RESOLVED) StatusSuccess else StatusWarning
                            )
                        }
                        Text(
                            text = cmp.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (cmp.adminNote.isNotBlank()) {
                            Text(
                                text = "${stringResource(R.string.label_admin_response)}: ${cmp.adminNote}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AppCharcoal
                            )
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
            border = BorderStroke(1.dp, StatusError.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_sign_out))
        }
    }

        if (showComplaintDialog) {
            AlertDialog(
                onDismissRequest = { showComplaintDialog = false },
                title = { Text(stringResource(R.string.dialog_submit_complaint_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val complaintChipColors = appFilterChipColors()
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ComplaintCategory.entries.forEach { cat ->
                                val selected = complaintCategory == cat
                                FilterChip(
                                    selected = selected,
                                    onClick = { complaintCategory = cat },
                                    label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                                    colors = complaintChipColors,
                                    border = appFilterChipBorder(selected)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = complaintSubject,
                            onValueChange = { if (it.length <= 120) complaintSubject = it },
                            label = { Text(stringResource(R.string.label_subject)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("complaint_subject_input")
                        )
                        OutlinedTextField(
                            value = complaintDescription,
                            onValueChange = { if (it.length <= 600) complaintDescription = it },
                            label = { Text(stringResource(R.string.label_describe_issue)) },
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("complaint_description_input")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onSubmitComplaint(complaintCategory, complaintSubject, complaintDescription)
                            complaintSubject = ""
                            complaintDescription = ""
                            showComplaintDialog = false
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TaxiYellow,
                            contentColor = AppCharcoal
                        ),
                        modifier = Modifier.testTag("submit_complaint_button")
                    ) {
                        Text(stringResource(R.string.action_submit))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showComplaintDialog = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = AppCharcoal)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }
    }
}
