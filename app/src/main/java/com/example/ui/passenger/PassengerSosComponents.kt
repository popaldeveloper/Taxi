package com.example.ui.passenger

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.i18n.ProvideAppLocale
import com.example.data.location.SosLocationHelper
import com.example.data.location.SosLocationSnapshot
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.RouteCode
import com.example.data.model.SosAlert
import com.example.data.model.SosStatus
import com.example.data.model.TaxiBooking
import com.example.data.model.safeEnum
import com.example.ui.components.BookingStatusBadge
import com.example.ui.theme.AppCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import kotlinx.coroutines.launch

internal fun TaxiBooking.isSosEligibleActiveTrip(): Boolean =
    status == BookingStatus.ASSIGNED.name || status == BookingStatus.IN_PROGRESS.name

@Composable
internal fun ActiveTripSosBanner(
    language: AppLanguage,
    activeBooking: TaxiBooking,
    latestAlert: SosAlert?,
    isBusy: Boolean,
    onTriggerSosClick: (TaxiBooking) -> Unit,
    modifier: Modifier = Modifier
) {
    ProvideAppLocale(language = language) {
        val route = safeEnum(activeBooking.routeCode, RouteCode.QUETTA_TO_KARACHI)
        val tripStatus = safeEnum(activeBooking.status, BookingStatus.IN_PROGRESS)
        val activeAlertStatus = latestAlert?.let { safeEnum(it.status, SosStatus.ACTIVE) }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StatusErrorBg.copy(alpha = 0.72f),
            border = BorderStroke(1.5.dp, StatusError),
            modifier = modifier
                .fillMaxWidth()
                .testTag("passenger_home_sos_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = StatusError,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.sos_active_trip_banner_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = AppCharcoal
                        )
                    }
                    Text(
                        text = "${AppStrings.routeTitle(route)} • ${AppStrings.bookingStatusLabel(tripStatus)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = AppCharcoal
                    )
                    Text(
                        text = stringResource(R.string.sos_active_trip_banner_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppCharcoal.copy(alpha = 0.85f)
                    )
                    if (activeAlertStatus == SosStatus.ACTIVE || activeAlertStatus == SosStatus.ACKNOWLEDGED) {
                        SosSentStatusPill(status = activeAlertStatus)
                    }
                }

                Button(
                    onClick = { onTriggerSosClick(activeBooking) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusError,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_sos_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ReportProblem,
                        contentDescription = stringResource(R.string.btn_sos_emergency),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_sos_short),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SosSentStatusPill(
    status: SosStatus,
    modifier: Modifier = Modifier
) {
    val isAck = status == SosStatus.ACKNOWLEDGED
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isAck) StatusWarningBg else StatusError,
        modifier = modifier
    ) {
        Text(
            text = if (isAck) {
                stringResource(R.string.sos_acknowledged_badge)
            } else {
                stringResource(R.string.sos_sent_badge)
            },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isAck) StatusWarning else Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun rememberSosFlowTrigger(
    language: AppLanguage,
    isBusy: Boolean,
    onSendSosAlert: (TaxiBooking, SosLocationSnapshot, String) -> Unit
): (TaxiBooking) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingBooking by remember { mutableStateOf<TaxiBooking?>(null) }
    var dialogBooking by remember { mutableStateOf<TaxiBooking?>(null) }
    var isCapturingLocation by remember { mutableStateOf(false) }
    var locationSnapshot by remember { mutableStateOf<SosLocationSnapshot?>(null) }
    var sosNote by remember { mutableStateOf("") }

    fun openDialogAndCaptureLocation(booking: TaxiBooking) {
        val routeLabel = when (safeEnum(booking.routeCode, RouteCode.QUETTA_TO_KARACHI)) {
            RouteCode.QUETTA_TO_KARACHI -> "Quetta → Karachi"
            RouteCode.KARACHI_TO_QUETTA -> "Karachi → Quetta"
        }
        val fallbackLabel = context.getString(
            R.string.sos_location_unavailable,
            routeLabel,
            booking.pickupAddress.ifBlank { "Pickup" },
            booking.dropoffAddress.ifBlank { "Drop-off" }
        )
        dialogBooking = booking
        sosNote = ""
        locationSnapshot = SosLocationHelper.fallbackSnapshot(fallbackLabel)
        isCapturingLocation = true
        scope.launch {
            val captured = SosLocationHelper.captureCurrentLocationSnapshot(
                context = context,
                fallbackRouteLabel = fallbackLabel
            )
            locationSnapshot = captured
            isCapturingLocation = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val target = pendingBooking
        pendingBooking = null
        if (target != null) {
            openDialogAndCaptureLocation(target)
        }
    }

    dialogBooking?.let { booking ->
        SosConfirmationDialog(
            language = language,
            booking = booking,
            isCapturingLocation = isCapturingLocation,
            locationSnapshot = locationSnapshot ?: SosLocationHelper.fallbackSnapshot("${booking.pickupAddress} → ${booking.dropoffAddress}"),
            note = sosNote,
            isBusy = isBusy,
            onNoteChange = { if (it.length <= 300) sosNote = it },
            onConfirmSend = { snapshot ->
                onSendSosAlert(booking, snapshot, sosNote)
                dialogBooking = null
            },
            onDismiss = { dialogBooking = null }
        )
    }

    return remember(context) {
        { booking ->
            if (SosLocationHelper.hasLocationPermission(context)) {
                openDialogAndCaptureLocation(booking)
            } else {
                pendingBooking = booking
                runCatching {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        )
                    )
                }.onFailure {
                    pendingBooking = null
                    openDialogAndCaptureLocation(booking)
                }
            }
        }
    }
}

@Composable
internal fun SosConfirmationDialog(
    language: AppLanguage,
    booking: TaxiBooking,
    isCapturingLocation: Boolean,
    locationSnapshot: SosLocationSnapshot,
    note: String,
    isBusy: Boolean,
    onNoteChange: (String) -> Unit,
    onConfirmSend: (SosLocationSnapshot) -> Unit,
    onDismiss: () -> Unit
) {
    ProvideAppLocale(language = language) {
        val route = safeEnum(booking.routeCode, RouteCode.QUETTA_TO_KARACHI)
        val tripStatus = safeEnum(booking.status, BookingStatus.IN_PROGRESS)

        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.testTag("sos_confirm_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Default.ReportProblem,
                    contentDescription = null,
                    tint = StatusError,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.sos_dialog_title),
                    color = AppCharcoal
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.sos_dialog_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = AppStrings.routeTitle(route),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = AppCharcoal
                                )
                                BookingStatusBadge(status = tripStatus, language = language)
                            }
                            if (booking.driverName.isNotBlank()) {
                                Text(
                                    text = stringResource(
                                        R.string.admin_sos_driver_info,
                                        booking.driverName,
                                        booking.vehicleSummary.ifBlank { "Private Taxi" }
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isCapturingLocation) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = StatusError
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (locationSnapshot.hasLiveGps) Icons.Default.MyLocation else Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = StatusError,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = if (isCapturingLocation) {
                                        stringResource(R.string.sos_capturing_location)
                                    } else {
                                        "${stringResource(R.string.sos_label_live_location)}: ${locationSnapshot.locationLabel}"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = if (locationSnapshot.hasLiveGps) JetBrainsMonoFontFamily else MaterialTheme.typography.labelSmall.fontFamily
                                    ),
                                    color = AppCharcoal
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = onNoteChange,
                        label = { Text(stringResource(R.string.sos_label_note_optional)) },
                        placeholder = { Text(stringResource(R.string.sos_note_placeholder)) },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sos_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmSend(locationSnapshot) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusError,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sos_confirm_send_button")
                ) {
                    Text(
                        text = stringResource(R.string.btn_send_sos_alert),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = AppCharcoal),
                    modifier = Modifier.testTag("sos_confirm_cancel_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
