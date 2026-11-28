package com.example.ui.driver

import android.Manifest
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.data.location.LiveLocationTracker
import com.example.data.location.LiveTripLocation
import com.example.data.location.SosLocationHelper
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.ComplaintCategory
import com.example.data.model.DriverProfile
import com.example.data.model.DriverReview
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.EarningRecord
import com.example.data.model.RouteCode
import com.example.data.model.TaxiBooking
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.model.VehicleClass
import com.example.data.model.VehicleInfo
import com.example.data.model.safeEnum
import com.example.ui.components.AverageRatingBadge
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.CallActionChip
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveCorridorMapCard
import com.example.ui.components.StarRatingBar
import com.example.ui.components.VerificationStatusBadge
import com.example.ui.components.appFilterChipBorder
import com.example.ui.components.appFilterChipColors
import com.example.ui.components.appSwitchColors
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
import com.example.ui.viewmodel.TaxiViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.util.Locale
import kotlin.math.roundToInt

enum class DriverTab { REQUESTS, EARNINGS, DOCS }

@Composable
fun DriverShell(
    viewModel: TaxiViewModel,
    language: AppLanguage,
    onSignOut: () -> Unit
) {
    ProvideAppLocale(language = language) {
        var currentTab by remember { mutableStateOf(DriverTab.REQUESTS) }
        val driverState by viewModel.driverProfile.collectAsStateWithLifecycle()
        val vehiclesState by viewModel.driverVehicles.collectAsStateWithLifecycle()
        val pendingState by viewModel.pendingBookings.collectAsStateWithLifecycle()
        val assignedState by viewModel.driverAssignedBookings.collectAsStateWithLifecycle()
        val earningsState by viewModel.driverEarnings.collectAsStateWithLifecycle()
        val reviewsState by viewModel.driverReviews.collectAsStateWithLifecycle()
        val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

        if (currentTab != DriverTab.REQUESTS) {
            BackHandler { currentTab = DriverTab.REQUESTS }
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
                        selected = currentTab == DriverTab.REQUESTS,
                        onClick = { currentTab = DriverTab.REQUESTS },
                        icon = { Icon(Icons.Default.LocalTaxi, contentDescription = null) },
                        label = { Text(AppStrings.navDriverJobs()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("driver_nav_requests")
                    )
                    NavigationBarItem(
                        selected = currentTab == DriverTab.EARNINGS,
                        onClick = { currentTab = DriverTab.EARNINGS },
                        icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                        label = { Text(AppStrings.navDriverEarnings()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("driver_nav_earnings")
                    )
                    NavigationBarItem(
                        selected = currentTab == DriverTab.DOCS,
                        onClick = { currentTab = DriverTab.DOCS },
                        icon = { Icon(Icons.Default.Badge, contentDescription = null) },
                        label = { Text(AppStrings.navDriverDocs()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("driver_nav_docs")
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
                    DriverTab.REQUESTS -> DriverJobsScreen(
                        language = language,
                        driverState = driverState,
                        pendingState = pendingState,
                        assignedState = assignedState,
                        reviewsState = reviewsState,
                        onToggleOnline = { viewModel.toggleDriverOnline(it) },
                        onAccept = { bk, drv -> viewModel.acceptBooking(bk.id, drv) },
                        onReject = { bk -> viewModel.rejectAssignedBooking(bk.id) },
                        onStartTrip = { bk -> viewModel.startTrip(bk.id) },
                        onCompleteTrip = { bk ->
                            viewModel.clearLiveDriverLocation(bk.id)
                            viewModel.completeTripWithCash(bk)
                        },
                        onGoToDocs = { currentTab = DriverTab.DOCS },
                        onPublishLiveLocation = { loc -> viewModel.publishLiveDriverLocation(loc) },
                        onClearLiveLocation = { bkId -> viewModel.clearLiveDriverLocation(bkId) },
                        onPushOnlineLocation = { driverId, name, lat, lng, bearing ->
                            viewModel.pushLocationUpdate(
                                entityId = driverId,
                                name = name,
                                lat = lat,
                                lng = lng,
                                bearing = bearing,
                                status = "online"
                            )
                        },
                        observeLiveLocation = { bkId -> viewModel.observeLiveTripLocation(bkId) }
                    )

                    DriverTab.EARNINGS -> DriverEarningsScreen(
                        language = language,
                        driverState = driverState,
                        earningsState = earningsState,
                        assignedState = assignedState,
                        reviewsState = reviewsState
                    )

                    DriverTab.DOCS -> DriverDocsAndCarScreen(
                        language = language,
                        driverState = driverState,
                        vehiclesState = vehiclesState,
                        fallbackName = viewModel.displayName,
                        isBusy = isBusy,
                        onSaveDriverAndCar = { name, phone, city, cnic, lic, pUri, cUri, lUri, model, plate, color, year, vc, seats, ac ->
                            viewModel.saveDriverRegistration(
                                name, phone, city, cnic, lic, pUri, cUri, lUri, model, plate, color, year, vc, seats, ac
                            )
                        },
                        onSubmitComplaint = { cat, subject, desc ->
                            viewModel.submitComplaint(UserRole.DRIVER, "", cat, subject, desc)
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
internal fun DriverJobsScreen(
    language: AppLanguage,
    driverState: UiState<DriverProfile?>,
    pendingState: UiState<List<TaxiBooking>>,
    assignedState: UiState<List<TaxiBooking>>,
    reviewsState: UiState<List<DriverReview>>,
    onToggleOnline: (Boolean) -> Unit,
    onAccept: (TaxiBooking, DriverProfile) -> Unit,
    onReject: (TaxiBooking) -> Unit,
    onStartTrip: (TaxiBooking) -> Unit,
    onCompleteTrip: (TaxiBooking) -> Unit,
    onGoToDocs: () -> Unit,
    onPublishLiveLocation: (LiveTripLocation) -> Unit = {},
    onClearLiveLocation: (String) -> Unit = {},
    onPushOnlineLocation: (entityId: String, name: String, lat: Double, lng: Double, bearing: Float) -> Unit = { _, _, _, _, _ -> },
    observeLiveLocation: (String) -> Flow<LiveTripLocation?> = { flowOf(null) }
) {
    ProvideAppLocale(language = language) {
        val context = LocalContext.current
        var sharingTripId by remember { mutableStateOf<String?>(null) }
        var pendingShareTripId by remember { mutableStateOf<String?>(null) }
        val locationPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            val targetId = pendingShareTripId
            pendingShareTripId = null
            if (granted && targetId != null) {
                sharingTripId = targetId
            }
        }
        val driver = (driverState as? UiState.Success)?.data
        val isDriverOnline = driver?.online == true && !driver.blocked

        LaunchedEffect(isDriverOnline, driver?.id) {
            val activeDriver = driver ?: return@LaunchedEffect
            if (isDriverOnline && SosLocationHelper.hasLocationPermission(context)) {
                LiveLocationTracker.observeDeviceLocationUpdates(
                    context = context,
                    bookingId = "",
                    driverId = activeDriver.id,
                    driverName = activeDriver.fullName,
                    vehicleSummary = activeDriver.vehicleSummary,
                    tripStatus = "online"
                ).collect { loc ->
                    onPushOnlineLocation(
                        activeDriver.id,
                        activeDriver.fullName,
                        loc.latitude,
                        loc.longitude,
                        loc.bearing
                    )
                }
            }
        }
        val reviews = (reviewsState as? UiState.Success)?.data.orEmpty()
        val ratingCount = maxOf(reviews.size, (driver?.ratingCount ?: 0L).toInt())
        val averageRating = remember(reviews, driver?.rating, driver?.ratingCount) {
            when {
                reviews.isNotEmpty() && reviews.size >= (driver?.ratingCount ?: 0L).toInt() ->
                    reviews.map { it.rating.toDouble() }.average()
                (driver?.ratingCount ?: 0L) > 0L -> driver!!.rating
                else -> driver?.rating ?: 5.0
            }
        }
        val pendingBookings = (pendingState as? UiState.Success)?.data.orEmpty()
        val assignedBookings = (assignedState as? UiState.Success)?.data.orEmpty()
            .filter { it.status != BookingStatus.COMPLETED.name && it.status != BookingStatus.CANCELLED.name }

        if (driverState is UiState.Loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@ProvideAppLocale
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                if (driver == null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, TaxiYellow)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.driver_reg_prompt_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = AppCharcoal
                            )
                            Text(
                                text = stringResource(R.string.driver_reg_prompt_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppMutedGrey
                            )
                            Button(
                                onClick = onGoToDocs,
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
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.btn_register_driver), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                val verStatus = safeEnum(driver.verificationStatus, DriverVerificationStatus.PENDING)
                val isApproved = verStatus == DriverVerificationStatus.APPROVED && !driver.blocked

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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = driver.fullName,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = driver.vehicleSummary.ifBlank { "No vehicle linked" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VerificationStatusBadge(status = verStatus, language = language)
                                AverageRatingBadge(
                                    averageRating = averageRating,
                                    reviewCount = ratingCount,
                                    language = language,
                                    modifier = Modifier.testTag("driver_average_rating_badge")
                                )
                            }
                        }

                        if (driver.blocked) {
                            Text(
                                text = stringResource(R.string.driver_account_blocked),
                                style = MaterialTheme.typography.labelLarge,
                                color = StatusError
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (driver.online)
                                            stringResource(R.string.driver_status_online)
                                        else
                                            stringResource(R.string.driver_status_offline),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (driver.online) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!isApproved) {
                                        Text(
                                            text = stringResource(R.string.driver_online_requires_approval),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusWarning
                                        )
                                    }
                                }
                                Switch(
                                    checked = driver.online,
                                    onCheckedChange = { onToggleOnline(it) },
                                    enabled = isApproved,
                                    colors = appSwitchColors(),
                                    modifier = Modifier.testTag("driver_online_switch")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active / Assigned Trips
        if (assignedBookings.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.driver_active_trips_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(assignedBookings, key = { "assigned_${it.id}" }) { booking ->
                val status = safeEnum(booking.status, BookingStatus.ASSIGNED)
                val route = safeEnum(booking.routeCode, RouteCode.QUETTA_TO_KARACHI)
                val vc = safeEnum(booking.vehicleClass, VehicleClass.STANDARD)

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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = vehicleClassIcon(vc),
                                    contentDescription = null,
                                    tint = AppCharcoal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = AppStrings.routeTitle(route),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AppCharcoal
                                )
                            }
                            BookingStatusBadge(status = status, language = language)
                        }
                        Text(
                            text = "${booking.passengerName} • ${booking.passengerCount} pax • ${booking.travelDate} ${booking.travelTime}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AppCharcoal
                        )
                        Text(
                            text = "${booking.pickupAddress} → ${booking.dropoffAddress}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppMutedGrey
                        )

                        if (booking.passengerPhone.isNotBlank()) {
                            CallActionChip(
                                phone = booking.passengerPhone,
                                label = stringResource(R.string.btn_call_passenger),
                                context = context
                            )
                        }

                        val isSharingThisTrip = sharingTripId == booking.id
                        val liveTripLocation by remember(booking.id) {
                            observeLiveLocation(booking.id)
                        }.collectAsStateWithLifecycle(initialValue = null)

                        LaunchedEffect(isSharingThisTrip, booking.id, booking.status) {
                            if (isSharingThisTrip) {
                                LiveLocationTracker.observeDeviceLocationUpdates(
                                    context = context,
                                    bookingId = booking.id,
                                    driverId = driver?.id ?: booking.driverId,
                                    driverName = driver?.fullName ?: booking.driverName,
                                    vehicleSummary = driver?.vehicleSummary ?: booking.vehicleSummary,
                                    tripStatus = booking.status
                                ).collect { location ->
                                    onPublishLiveLocation(location)
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AppBackgroundWhite,
                            border = BorderStroke(1.dp, AppOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MyLocation,
                                        contentDescription = null,
                                        tint = if (isSharingThisTrip) StatusSuccess else AppCharcoal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.driver_live_gps_title),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = AppCharcoal
                                        )
                                        Text(
                                            text = if (isSharingThisTrip) {
                                                stringResource(R.string.driver_live_gps_active)
                                            } else {
                                                stringResource(R.string.driver_live_gps_inactive)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSharingThisTrip) StatusSuccess else AppMutedGrey
                                        )
                                    }
                                }
                                Switch(
                                    checked = isSharingThisTrip,
                                    onCheckedChange = { enabled ->
                                        if (enabled) {
                                            if (SosLocationHelper.hasLocationPermission(context)) {
                                                sharingTripId = booking.id
                                            } else {
                                                pendingShareTripId = booking.id
                                                locationPermissionLauncher.launch(
                                                    arrayOf(
                                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                                    )
                                                )
                                            }
                                        } else {
                                            if (sharingTripId == booking.id) {
                                                sharingTripId = null
                                            }
                                            onClearLiveLocation(booking.id)
                                        }
                                    },
                                    colors = appSwitchColors(),
                                    modifier = Modifier.testTag("driver_live_gps_switch_${booking.id}")
                                )
                            }
                        }

                        LiveCorridorMapCard(
                            language = language,
                            routeCode = route,
                            liveLocation = liveTripLocation,
                            testTagPrefix = "driver_live_map_${booking.id}"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${stringResource(R.string.label_collect_cash)}: ${formatPkr(booking.farePkr)}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = AppCharcoal
                            )
                            Text(
                                text = "${stringResource(R.string.label_your_95)}: ${formatPkr(booking.driverEarningPkr)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = StatusSuccess
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (status == BookingStatus.ASSIGNED) {
                                OutlinedButton(
                                    onClick = { onReject(booking) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppCharcoal),
                                    border = BorderStroke(1.dp, AppOutline),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.btn_decline))
                                }
                                Button(
                                    onClick = { onStartTrip(booking) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TaxiYellow,
                                        contentColor = AppCharcoal
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.btn_start_trip), fontWeight = FontWeight.Bold)
                                }
                            } else if (status == BookingStatus.IN_PROGRESS) {
                                Button(
                                    onClick = { onCompleteTrip(booking) },
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.btn_complete_trip))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Open Booking Requests Pool
        item {
            Text(
                text = stringResource(R.string.driver_open_requests_title),
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (pendingBookings.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.LocalTaxi,
                    title = stringResource(R.string.driver_pending_empty_title),
                    subtitle = stringResource(R.string.driver_pending_empty_subtitle)
                )
            }
        } else {
            val canAccept = driver != null &&
                safeEnum(driver.verificationStatus, DriverVerificationStatus.PENDING) == DriverVerificationStatus.APPROVED &&
                !driver.blocked
            items(pendingBookings, key = { "pending_${it.id}" }) { booking ->
                val route = safeEnum(booking.routeCode, RouteCode.QUETTA_TO_KARACHI)
                val vc = safeEnum(booking.vehicleClass, VehicleClass.STANDARD)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            Text(
                                text = formatPkr(booking.farePkr),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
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
                                text = "${AppStrings.vehicleClassLabel(vc)} • ${booking.travelDate} ${booking.travelTime}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppMutedGrey
                            )
                        }
                        Text(
                            text = "${booking.pickupAddress} → ${booking.dropoffAddress}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppCharcoal
                        )
                        Button(
                            onClick = { if (driver != null) onAccept(booking, driver) },
                            enabled = canAccept,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TaxiYellow,
                                contentColor = AppCharcoal
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = vehicleClassIcon(vc),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (canAccept)
                                    stringResource(R.string.btn_accept_booking)
                                else
                                    stringResource(R.string.btn_requires_admin_verification),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
internal fun DriverEarningsScreen(
    language: AppLanguage,
    driverState: UiState<DriverProfile?>,
    earningsState: UiState<List<EarningRecord>>,
    assignedState: UiState<List<TaxiBooking>>,
    reviewsState: UiState<List<DriverReview>>
) {
    ProvideAppLocale(language = language) {
        val driver = (driverState as? UiState.Success)?.data
        val earnings = (earningsState as? UiState.Success)?.data.orEmpty()
        val reviews = (reviewsState as? UiState.Success)?.data.orEmpty()
        val ratingCount = maxOf(reviews.size, (driver?.ratingCount ?: 0L).toInt())
        val averageRating = remember(reviews, driver?.rating, driver?.ratingCount) {
            when {
                reviews.isNotEmpty() && reviews.size >= (driver?.ratingCount ?: 0L).toInt() ->
                    reviews.map { it.rating.toDouble() }.average()
                (driver?.ratingCount ?: 0L) > 0L -> driver!!.rating
                else -> driver?.rating ?: 5.0
            }
        }
        val completedTrips = (assignedState as? UiState.Success)?.data.orEmpty()
            .filter { it.status == BookingStatus.COMPLETED.name }

        val grossTotal = earnings.sumOf { it.grossFarePkr }
        val commissionTotal = earnings.sumOf { it.commissionPkr }
        val netTotal = earnings.sumOf { it.netEarningPkr }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.driver_earnings_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = stringResource(R.string.label_net_earnings),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = formatPkr(netTotal),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, AppOutline),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = stringResource(R.string.label_platform_fee),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppMutedGrey
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = formatPkr(commissionTotal),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = AppCharcoal
                            )
                        }
                    }
                }
            }
            item {
                Text(
                    text = stringResource(R.string.driver_gross_summary, formatPkr(grossTotal), completedTrips.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (earnings.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Payments,
                        title = stringResource(R.string.driver_earnings_empty_title),
                        subtitle = stringResource(R.string.driver_earnings_empty_subtitle)
                    )
                }
        } else {
            items(earnings, key = { it.id }) { e ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Trip #${e.bookingId.takeLast(6).uppercase()}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Gross ${formatPkr(e.grossFarePkr)} • 5% Fee ${formatPkr(e.commissionPkr)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatPkr(e.netEarningPkr),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = StatusSuccess
                            )
                            Text(
                                text = if (e.settled)
                                    stringResource(R.string.label_settled)
                                else
                                    stringResource(R.string.label_fee_unsettled),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (e.settled) StatusSuccess else StatusWarning
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.driver_reviews_title),
                style = MaterialTheme.typography.titleLarge
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TaxiYellowContainer,
                border = BorderStroke(1.5.dp, TaxiYellow),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("driver_rating_summary_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.driver_avg_rating_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        StarRatingBar(
                            rating = averageRating.roundToInt().coerceIn(1, 5),
                            starSizeDp = 20
                        )
                        Text(
                            text = if (ratingCount == 0) {
                                stringResource(R.string.driver_no_reviews_yet)
                            } else {
                                stringResource(R.string.driver_reviews_count, ratingCount)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = TaxiYellowDeep,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = String.format(Locale.US, "%.1f", averageRating),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = AppCharcoal
                            )
                        }
                        Text(
                            text = "/ 5.0",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        if (reviews.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.RateReview,
                    title = stringResource(R.string.driver_awaiting_review_title),
                    subtitle = stringResource(R.string.driver_awaiting_review_subtitle)
                )
            }
        } else {
            items(reviews, key = { "review_${it.id}" }) { review ->
                val route = safeEnum(review.routeCode, RouteCode.QUETTA_TO_KARACHI)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = review.passengerName.ifBlank { "Passenger" },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = AppStrings.routeTitle(route),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TaxiYellowDeep
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StarRatingBar(
                                    rating = review.rating.toInt(),
                                    starSizeDp = 16
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${review.rating}.0",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                        if (review.comment.isNotBlank()) {
                            Text(
                                text = review.comment,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
internal fun DriverDocsAndCarScreen(
    language: AppLanguage,
    driverState: UiState<DriverProfile?>,
    vehiclesState: UiState<List<VehicleInfo>>,
    fallbackName: String,
    isBusy: Boolean,
    onSaveDriverAndCar: (
        name: String,
        phone: String,
        city: String,
        cnic: String,
        license: String,
        profileUri: String,
        cnicUri: String,
        licenseUri: String,
        makeModel: String,
        plate: String,
        color: String,
        year: Int,
        vc: VehicleClass,
        seats: Int,
        ac: Boolean
    ) -> Unit,
    onSubmitComplaint: (ComplaintCategory, String, String) -> Unit,
    onSignOut: () -> Unit
) {
    ProvideAppLocale(language = language) {
        val driver = (driverState as? UiState.Success)?.data
        val vehicle = (vehiclesState as? UiState.Success)?.data?.firstOrNull()
    var showComplaintDialog by remember { mutableStateOf(false) }
    var complaintSubject by remember { mutableStateOf("") }
    var complaintDescription by remember { mutableStateOf("") }

    var fullName by remember { mutableStateOf(driver?.fullName ?: fallbackName) }
    var phone by remember { mutableStateOf(driver?.phone ?: "+923128844101") }
    var city by remember { mutableStateOf(driver?.city ?: "Quetta") }
    var cnicNumber by remember { mutableStateOf(driver?.cnicNumber ?: "54400-1234567-1") }
    var licenseNumber by remember { mutableStateOf(driver?.licenseNumber ?: "QTA-44910") }

    var profilePhotoUri by remember { mutableStateOf(driver?.profilePhotoUri ?: "") }
    var cnicPhotoUri by remember { mutableStateOf(driver?.cnicPhotoUri ?: "") }
    var licensePhotoUri by remember { mutableStateOf(driver?.licensePhotoUri ?: "") }

    var makeModel by remember { mutableStateOf(vehicle?.makeModel ?: "Toyota Corolla GLi") }
    var plateNumber by remember { mutableStateOf(vehicle?.plateNumber ?: "QTA-4821") }
    var color by remember { mutableStateOf(vehicle?.color ?: "White") }
    var yearText by remember { mutableStateOf((vehicle?.year ?: 2022L).toString()) }
    var vehicleClass by remember { mutableStateOf(safeEnum(vehicle?.vehicleClass, VehicleClass.STANDARD)) }
    var seats by remember { mutableIntStateOf((vehicle?.seats ?: 4L).toInt()) }
    var acAvailable by remember { mutableStateOf(vehicle?.acAvailable ?: true) }

    LaunchedEffect(driver, vehicle) {
        if (driver != null) {
            fullName = driver.fullName
            phone = driver.phone
            city = driver.city
            cnicNumber = driver.cnicNumber
            licenseNumber = driver.licenseNumber
            if (driver.profilePhotoUri.isNotBlank()) profilePhotoUri = driver.profilePhotoUri
            if (driver.cnicPhotoUri.isNotBlank()) cnicPhotoUri = driver.cnicPhotoUri
            if (driver.licensePhotoUri.isNotBlank()) licensePhotoUri = driver.licensePhotoUri
        }
        if (vehicle != null) {
            makeModel = vehicle.makeModel
            plateNumber = vehicle.plateNumber
            color = vehicle.color
            yearText = vehicle.year.toString()
            vehicleClass = safeEnum(vehicle.vehicleClass, VehicleClass.STANDARD)
            seats = vehicle.seats.toInt()
            acAvailable = vehicle.acAvailable
        }
    }

    val pickProfilePhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) profilePhotoUri = uri.toString()
    }
    val pickCnicPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) cnicPhotoUri = uri.toString()
    }
    val pickLicensePhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) licensePhotoUri = uri.toString()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.driver_docs_title),
            style = MaterialTheme.typography.titleLarge
        )

        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text(stringResource(R.string.label_driver_full_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(stringResource(R.string.label_phone_number)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        val docsChipColors = appFilterChipColors()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Quetta", "Karachi").forEach { c ->
                val selected = city == c
                FilterChip(
                    selected = selected,
                    onClick = { city = c },
                    label = { Text(c) },
                    colors = docsChipColors,
                    border = appFilterChipBorder(selected)
                )
            }
        }
        OutlinedTextField(
            value = cnicNumber,
            onValueChange = { cnicNumber = it },
            label = { Text(stringResource(R.string.label_cnic_number)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = licenseNumber,
            onValueChange = { licenseNumber = it },
            label = { Text(stringResource(R.string.label_driving_licence)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Photo Picker document attachments (zero-permission PickVisualMedia)
        Text(
            text = stringResource(R.string.label_doc_photos),
            style = MaterialTheme.typography.titleSmall
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DocumentPickerTile(
                label = stringResource(R.string.label_doc_profile),
                uri = profilePhotoUri,
                onPick = {
                    pickProfilePhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f)
            )
            DocumentPickerTile(
                label = stringResource(R.string.label_doc_cnic),
                uri = cnicPhotoUri,
                onPick = {
                    pickCnicPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f)
            )
            DocumentPickerTile(
                label = stringResource(R.string.label_doc_licence),
                uri = licensePhotoUri,
                onPick = {
                    pickLicensePhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider()
        Text(
            text = stringResource(R.string.label_private_vehicle_details),
            style = MaterialTheme.typography.titleMedium
        )
        OutlinedTextField(
            value = makeModel,
            onValueChange = { makeModel = it },
            label = { Text(stringResource(R.string.label_car_make_model)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = plateNumber,
                onValueChange = { plateNumber = it },
                label = { Text(stringResource(R.string.label_number_plate)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = color,
                onValueChange = { color = it },
                label = { Text(stringResource(R.string.label_color)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = yearText,
            onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4) },
            label = { Text(stringResource(R.string.label_model_year)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VehicleClass.entries.forEach { vc ->
                val selected = vehicleClass == vc
                FilterChip(
                    selected = selected,
                    onClick = { vehicleClass = vc },
                    leadingIcon = {
                        Icon(
                            imageVector = vehicleClassIcon(vc),
                            contentDescription = null,
                            tint = if (selected) AppCharcoal else AppMutedGrey,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = vc.name,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = docsChipColors,
                    border = appFilterChipBorder(selected)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.label_air_conditioning), color = AppCharcoal)
            Switch(
                checked = acAvailable,
                onCheckedChange = { acAvailable = it },
                colors = appSwitchColors()
            )
        }

        Button(
            onClick = {
                onSaveDriverAndCar(
                    fullName, phone, city, cnicNumber, licenseNumber,
                    profilePhotoUri, cnicPhotoUri, licensePhotoUri,
                    makeModel, plateNumber, color, yearText.toIntOrNull() ?: 2022,
                    vehicleClass, seats, acAvailable
                )
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(
                containerColor = TaxiYellow,
                contentColor = AppCharcoal
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_driver_button")
        ) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.btn_submit_admin_verification), fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = { showComplaintDialog = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppCharcoal),
            border = BorderStroke(1.dp, AppOutline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("driver_complaint_button")
        ) {
            Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.btn_report_issue))
        }

        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
            border = BorderStroke(1.dp, StatusError.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_sign_out))
        }
    }

        if (showComplaintDialog) {
            AlertDialog(
                onDismissRequest = { showComplaintDialog = false },
                title = { Text(stringResource(R.string.dialog_driver_complaint_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = complaintSubject,
                            onValueChange = { if (it.length <= 120) complaintSubject = it },
                            label = { Text(stringResource(R.string.label_subject)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = complaintDescription,
                            onValueChange = { if (it.length <= 600) complaintDescription = it },
                            label = { Text(stringResource(R.string.label_describe_issue)) },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onSubmitComplaint(ComplaintCategory.SERVICE, complaintSubject, complaintDescription)
                            complaintSubject = ""
                            complaintDescription = ""
                            showComplaintDialog = false
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TaxiYellow,
                            contentColor = AppCharcoal
                        )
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

@Composable
private fun DocumentPickerTile(
    label: String,
    uri: String,
    onPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        onClick = onPick,
        modifier = modifier.height(92.dp)
    ) {
        if (uri.isNotBlank()) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = uri,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = TaxiYellow.copy(alpha = 0.92f),
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppCharcoal,
                        modifier = Modifier.padding(4.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = label,
                        tint = AppCharcoal,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(text = label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
