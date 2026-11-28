package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.i18n.ProvideAppLocale
import com.example.data.location.LiveTripLocation
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.ComplaintRecord
import com.example.data.model.ComplaintStatus
import com.example.data.model.DriverProfile
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.EarningRecord
import com.example.data.model.PaymentRecord
import com.example.data.model.RouteCode
import com.example.data.model.SosAlert
import com.example.data.model.SosStatus
import com.example.data.model.TaxiBooking
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.model.VehicleClass
import com.example.data.model.safeEnum
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveCorridorMapCard
import com.example.ui.components.appFilterChipBorder
import com.example.ui.components.appFilterChipColors
import com.example.ui.components.formatPkr
import com.example.ui.components.vehicleClassIcon
import com.example.ui.theme.AppCharcoal
import com.example.ui.theme.AppMutedGrey
import com.example.ui.theme.AppOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TaxiYellow
import com.example.ui.theme.TaxiYellowDeep
import com.example.ui.viewmodel.TaxiViewModel

enum class AdminTab { OVERVIEW, BOOKINGS, FLEET, FINANCE }

@Composable
fun AdminShell(
    viewModel: TaxiViewModel,
    language: AppLanguage,
    onSwitchRole: (UserRole) -> Unit,
    onSignOut: () -> Unit
) {
    ProvideAppLocale(language = language) {
        if (!viewModel.isVerifiedAdmin) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.widthIn(max = 520.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = AppCharcoal,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = stringResource(R.string.admin_restricted_title),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = stringResource(R.string.admin_restricted_body, viewModel.userEmail),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { onSwitchRole(UserRole.PASSENGER) }) {
                                Text(AppStrings.passengerApp())
                            }
                            OutlinedButton(onClick = { onSwitchRole(UserRole.DRIVER) }) {
                                Text(AppStrings.driverApp())
                            }
                        }
                    }
                }
            }
            return@ProvideAppLocale
        }

    var currentTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    val usersState by viewModel.adminUsers.collectAsStateWithLifecycle()
    val driversState by viewModel.adminDrivers.collectAsStateWithLifecycle()
    val vehiclesState by viewModel.adminVehicles.collectAsStateWithLifecycle()
    val bookingsState by viewModel.adminBookings.collectAsStateWithLifecycle()
    val paymentsState by viewModel.adminPayments.collectAsStateWithLifecycle()
    val earningsState by viewModel.adminEarnings.collectAsStateWithLifecycle()
    val complaintsState by viewModel.adminComplaints.collectAsStateWithLifecycle()
    val sosAlertsState by viewModel.adminSosAlerts.collectAsStateWithLifecycle()
    val liveTripLocations by viewModel.activeLiveTripLocations.collectAsStateWithLifecycle()
    val fares by viewModel.fares.collectAsStateWithLifecycle()

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val drivers = (driversState as? UiState.Success)?.data.orEmpty()
    val vehicles = (vehiclesState as? UiState.Success)?.data.orEmpty()
    val bookings = (bookingsState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val earnings = (earningsState as? UiState.Success)?.data.orEmpty()
    val complaints = (complaintsState as? UiState.Success)?.data.orEmpty()
    val sosAlerts = (sosAlertsState as? UiState.Success)?.data.orEmpty()

    if (currentTab != AdminTab.OVERVIEW) {
        BackHandler { currentTab = AdminTab.OVERVIEW }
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
                        selected = currentTab == AdminTab.OVERVIEW,
                        onClick = { currentTab = AdminTab.OVERVIEW },
                        icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                        label = { Text(AppStrings.navAdminOverview()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("admin_nav_overview")
                    )
                    NavigationBarItem(
                        selected = currentTab == AdminTab.BOOKINGS,
                        onClick = { currentTab = AdminTab.BOOKINGS },
                        icon = { Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = null) },
                        label = { Text(AppStrings.navAdminBookings()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("admin_nav_bookings")
                    )
                    NavigationBarItem(
                        selected = currentTab == AdminTab.FLEET,
                        onClick = { currentTab = AdminTab.FLEET },
                        icon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
                        label = { Text(AppStrings.navAdminFleet()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("admin_nav_fleet")
                    )
                    NavigationBarItem(
                        selected = currentTab == AdminTab.FINANCE,
                        onClick = { currentTab = AdminTab.FINANCE },
                        icon = { Icon(Icons.Default.AttachMoney, contentDescription = null) },
                        label = { Text(AppStrings.navAdminFinance()) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("admin_nav_finance")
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
                    .widthIn(max = 980.dp)
            ) {
                when (currentTab) {
                    AdminTab.OVERVIEW -> AdminOverviewTab(
                        language = language,
                        bookings = bookings,
                        drivers = drivers,
                        earnings = earnings,
                        onSeedDemoData = { viewModel.seedDemoData() },
                        onGoToFleet = { currentTab = AdminTab.FLEET },
                        onGoToBookings = { currentTab = AdminTab.BOOKINGS },
                        onSignOut = onSignOut,
                        sosAlerts = sosAlerts,
                        liveTripLocations = liveTripLocations,
                        onUpdateSosStatus = { id, status, note ->
                            viewModel.updateSosAlertStatus(id, status, note)
                        }
                    )

                    AdminTab.BOOKINGS -> AdminBookingsTab(
                        language = language,
                        bookings = bookings,
                        approvedDrivers = drivers.filter {
                            it.verificationStatus == DriverVerificationStatus.APPROVED.name && !it.blocked
                        },
                        onAssignDriver = { bk, drv -> viewModel.assignDriverToBooking(bk.id, drv) },
                        onUpdateStatus = { bk, st -> viewModel.adminUpdateBookingStatus(bk.id, st) }
                    )

                    AdminTab.FLEET -> AdminFleetAndUsersTab(
                        language = language,
                        drivers = drivers,
                        vehicles = vehicles,
                        users = users,
                        complaints = complaints,
                        onVerifyDriver = { id, st -> viewModel.verifyDriver(id, st) },
                        onToggleDriverBlocked = { id, blocked -> viewModel.toggleDriverBlocked(id, blocked) },
                        onApproveVehicle = { id, ok -> viewModel.approveVehicle(id, ok) },
                        onToggleUserBlocked = { id, blocked -> viewModel.toggleUserBlocked(id, blocked) },
                        onUpdateComplaint = { id, status, note -> viewModel.updateComplaintStatus(id, status, note) }
                    )

                    AdminTab.FINANCE -> AdminFinanceAndFaresTab(
                        language = language,
                        fares = fares,
                        payments = payments,
                        earnings = earnings,
                        onUpdateFare = { rc, vc, fare, rate -> viewModel.updateFareRule(rc, vc, fare, rate) },
                        onSettleEarning = { viewModel.settleEarning(it) },
                        onSendBroadcast = { tEn, tUr, bEn, bUr ->
                            viewModel.sendBroadcastNotification(tEn, tUr, bEn, bUr)
                        }
                    )
                }
            }
        }
    }
    }
}

@Composable
internal fun AdminOverviewTab(
    language: AppLanguage,
    bookings: List<TaxiBooking>,
    drivers: List<DriverProfile>,
    earnings: List<EarningRecord>,
    onSeedDemoData: () -> Unit,
    onGoToFleet: () -> Unit,
    onGoToBookings: () -> Unit,
    onSignOut: () -> Unit,
    sosAlerts: List<SosAlert> = emptyList(),
    liveTripLocations: Map<String, LiveTripLocation> = emptyMap(),
    onUpdateSosStatus: (String, SosStatus, String) -> Unit = { _, _, _ -> }
) {
    ProvideAppLocale(language = language) {
        val grossRevenue = bookings
            .filter { it.status == BookingStatus.COMPLETED.name }
            .sumOf { it.farePkr }
        val commissionEarned = earnings.sumOf { it.commissionPkr }
        val pendingApprovals = drivers.count { it.verificationStatus == DriverVerificationStatus.PENDING.name }
        val onlineDrivers = drivers.count { it.online && !it.blocked }
        val activeTrips = bookings.count {
            it.status == BookingStatus.ASSIGNED.name || it.status == BookingStatus.IN_PROGRESS.name
        }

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
                    Column {
                        Text(
                            text = stringResource(R.string.admin_dashboard_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = stringResource(R.string.admin_operations_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onSeedDemoData,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppCharcoal),
                        border = BorderStroke(1.dp, AppOutline),
                        modifier = Modifier.testTag("seed_demo_data_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_sync_demo))
                    }
                }
            }

            item {
                AdminSosMonitorSection(
                    language = language,
                    sosAlerts = sosAlerts,
                    onUpdateSosStatus = onUpdateSosStatus
                )
            }

            item {
                val activeMarkers = remember(liveTripLocations) {
                    liveTripLocations.values.toList()
                }
                val primaryLive = activeMarkers.firstOrNull()
                val activeSos = remember(sosAlerts) {
                    sosAlerts.firstOrNull {
                        it.status != SosStatus.RESOLVED.name &&
                            it.hasLiveGps &&
                            it.latitude != null &&
                            it.longitude != null
                    }
                }
                val sosPin = if (activeSos?.latitude != null && activeSos.longitude != null) {
                    activeSos.latitude to activeSos.longitude
                } else {
                    null
                }
                LiveCorridorMapCard(
                    language = language,
                    routeCode = RouteCode.QUETTA_TO_KARACHI,
                    liveLocation = primaryLive,
                    extraMarkers = activeMarkers,
                    sosPin = sosPin,
                    sosLabel = activeSos?.let { "SOS: ${it.passengerName}" } ?: "SOS Alert",
                    titleOverride = stringResource(R.string.admin_live_fleet_map_title),
                    testTagPrefix = "admin_live_fleet_map"
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = stringResource(R.string.kpi_completed_revenue),
                        value = formatPkr(grossRevenue),
                        accent = AppCharcoal,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = stringResource(R.string.kpi_five_percent_commission),
                        value = formatPkr(commissionEarned),
                        accent = TaxiYellowDeep,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = stringResource(R.string.kpi_total_bookings),
                        value = "${bookings.size} (${activeTrips} active)",
                        accent = StatusInfo,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = stringResource(R.string.kpi_online_pending_drivers),
                        value = "$onlineDrivers / $pendingApprovals",
                        accent = if (pendingApprovals > 0) StatusWarning else StatusSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                BookingStatusBarChart(bookings = bookings, language = language)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onGoToBookings,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TaxiYellow,
                            contentColor = AppCharcoal
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.LocalTaxi, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_assign_drivers), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onGoToFleet,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppCharcoal),
                        border = BorderStroke(1.dp, AppOutline),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.btn_approve_fleet_count, pendingApprovals))
                    }
                }
            }

            item {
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
        }
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
        }
    }
}

@Composable
internal fun AdminBookingsTab(
    language: AppLanguage,
    bookings: List<TaxiBooking>,
    approvedDrivers: List<DriverProfile>,
    onAssignDriver: (TaxiBooking, DriverProfile) -> Unit,
    onUpdateStatus: (TaxiBooking, BookingStatus) -> Unit
) {
    ProvideAppLocale(language = language) {
        var filterStatus by remember { mutableStateOf<BookingStatus?>(null) }
        var assignTarget by remember { mutableStateOf<TaxiBooking?>(null) }

        val filtered = remember(bookings, filterStatus) {
            if (filterStatus == null) bookings
            else bookings.filter { it.status == filterStatus?.name }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.admin_bookings_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(8.dp))
                val adminChipColors = appFilterChipColors()
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allSelected = filterStatus == null
                    FilterChip(
                        selected = allSelected,
                        onClick = { filterStatus = null },
                        label = { Text("ALL (${bookings.size})") },
                        colors = adminChipColors,
                        border = appFilterChipBorder(allSelected)
                    )
                    BookingStatus.entries.forEach { st ->
                        val selected = filterStatus == st
                        FilterChip(
                            selected = selected,
                            onClick = { filterStatus = st },
                            label = { Text(st.name) },
                            colors = adminChipColors,
                            border = appFilterChipBorder(selected)
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.ListAlt,
                        title = stringResource(R.string.admin_bookings_empty_title),
                        subtitle = stringResource(R.string.admin_bookings_empty_subtitle)
                    )
                }
            } else {
                items(filtered, key = { "adm_bk_${it.id}" }) { bk ->
                    val status = safeEnum(bk.status, BookingStatus.PENDING)
                    val route = safeEnum(bk.routeCode, RouteCode.QUETTA_TO_KARACHI)
                    val vc = safeEnum(bk.vehicleClass, VehicleClass.STANDARD)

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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                text = "${bk.passengerName} (${bk.passengerPhone}) • ${AppStrings.vehicleClassLabel(vc)} • ${bk.travelDate} ${bk.travelTime}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppCharcoal
                            )
                            Text(
                                text = "${bk.pickupAddress} → ${bk.dropoffAddress}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppMutedGrey
                            )
                            Text(
                                text = "Fare ${formatPkr(bk.farePkr)} • 5% Fee ${formatPkr(bk.commissionPkr)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            if (bk.driverName.isNotBlank()) {
                                Text(
                                    text = "Driver: ${bk.driverName} (${bk.vehicleSummary})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusSuccess
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (status == BookingStatus.PENDING || status == BookingStatus.ASSIGNED) {
                                    Button(
                                        onClick = { assignTarget = bk },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = TaxiYellow,
                                            contentColor = AppCharcoal
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.LocalTaxi, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.btn_assign_driver), fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { onUpdateStatus(bk, BookingStatus.CANCELLED) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.6f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(stringResource(R.string.action_cancel))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        assignTarget?.let { targetBooking ->
            AlertDialog(
                onDismissRequest = { assignTarget = null },
                title = { Text(stringResource(R.string.dialog_select_driver_title)) },
                text = {
                    if (approvedDrivers.isEmpty()) {
                        Text(stringResource(R.string.admin_no_approved_drivers))
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            approvedDrivers.forEach { drv ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, TaxiYellow),
                                    onClick = {
                                        onAssignDriver(targetBooking, drv)
                                        assignTarget = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DirectionsCar,
                                            contentDescription = null,
                                            tint = AppCharcoal,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(drv.fullName, style = MaterialTheme.typography.titleSmall, color = AppCharcoal)
                                            Text(
                                                text = "${drv.city} • ${drv.vehicleSummary}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppMutedGrey
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { assignTarget = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = AppCharcoal)
                    ) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            )
        }
    }
}
