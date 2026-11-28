package com.example.ui.admin

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.i18n.ProvideAppLocale
import com.example.data.i18n.findActivity
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.RouteCode
import com.example.data.model.SosAlert
import com.example.data.model.SosStatus
import com.example.data.model.safeEnum
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.CallActionChip
import com.example.ui.theme.AppCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

private fun openCoordinatesInMaps(context: Context, latitude: Double, longitude: Double, label: String) {
    val uri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(label)})")
    val intent = Intent(Intent.ACTION_VIEW, uri)
    val targetContext: Context = context.findActivity() ?: context
    if (targetContext !is Activity) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { targetContext.startActivity(intent) }
}

@Composable
internal fun AdminSosMonitorSection(
    language: AppLanguage,
    sosAlerts: List<SosAlert>,
    onUpdateSosStatus: (String, SosStatus, String) -> Unit,
    modifier: Modifier = Modifier
) {
    ProvideAppLocale(language = language) {
        var resolveTarget by remember { mutableStateOf<SosAlert?>(null) }
        var resolveNoteInput by remember { mutableStateOf("") }

        val activeOrAckAlerts = remember(sosAlerts) {
            sosAlerts.filter { it.status != SosStatus.RESOLVED.name }
        }

        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeOrAckAlerts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusSuccessBg.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_sos_safe_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = StatusSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.admin_sos_all_safe),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = StatusSuccess
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ReportProblem,
                        contentDescription = null,
                        tint = StatusError,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.admin_sos_monitor_title, activeOrAckAlerts.size),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = StatusError
                    )
                }
            }

            sosAlerts.take(5).forEach { alert ->
                AdminSosAlertCard(
                    language = language,
                    alert = alert,
                    onAcknowledge = {
                        onUpdateSosStatus(alert.id, SosStatus.ACKNOWLEDGED, alert.adminNote)
                    },
                    onOpenResolve = {
                        resolveTarget = alert
                        resolveNoteInput = alert.adminNote
                    }
                )
            }
        }

        resolveTarget?.let { alert ->
            AlertDialog(
                onDismissRequest = { resolveTarget = null },
                modifier = Modifier.testTag("admin_sos_resolve_dialog"),
                title = { Text(stringResource(R.string.admin_sos_dialog_resolve_title)) },
                text = {
                    OutlinedTextField(
                        value = resolveNoteInput,
                        onValueChange = { if (it.length <= 400) resolveNoteInput = it },
                        label = { Text(stringResource(R.string.admin_sos_label_resolve_note)) },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_sos_resolve_note_input")
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onUpdateSosStatus(alert.id, SosStatus.RESOLVED, resolveNoteInput)
                            resolveTarget = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        modifier = Modifier.testTag("admin_sos_resolve_confirm_button")
                    ) {
                        Text(stringResource(R.string.btn_mark_resolved))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { resolveTarget = null },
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
private fun AdminSosAlertCard(
    language: AppLanguage,
    alert: SosAlert,
    onAcknowledge: () -> Unit,
    onOpenResolve: () -> Unit
) {
    val context = LocalContext.current
    val sosStatus = safeEnum(alert.status, SosStatus.ACTIVE)
    val tripStatus = safeEnum(alert.tripStatus, BookingStatus.IN_PROGRESS)
    val route = safeEnum(alert.routeCode, RouteCode.QUETTA_TO_KARACHI)

    val (cardBg, borderColor) = when (sosStatus) {
        SosStatus.ACTIVE -> StatusErrorBg.copy(alpha = 0.72f) to StatusError
        SosStatus.ACKNOWLEDGED -> StatusWarningBg.copy(alpha = 0.65f) to StatusWarning
        SosStatus.RESOLVED -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.outline
    }
    val (badgeBg, badgeFg, badgeLabel) = when (sosStatus) {
        SosStatus.ACTIVE -> Triple(StatusError, Color.White, stringResource(R.string.admin_sos_status_active))
        SosStatus.ACKNOWLEDGED -> Triple(StatusWarning, Color.White, stringResource(R.string.admin_sos_status_acknowledged))
        SosStatus.RESOLVED -> Triple(StatusSuccessBg, StatusSuccess, stringResource(R.string.admin_sos_status_resolved))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(if (sosStatus == SosStatus.ACTIVE) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_sos_alert_card_${alert.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                BookingStatusBadge(status = tripStatus, language = language)
            }

            Text(
                text = "${alert.passengerName} • ${AppStrings.routeTitle(route)}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = AppCharcoal
            )

            Text(
                text = "${alert.pickupAddress} → ${alert.dropoffAddress}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (alert.driverName.isNotBlank()) {
                Text(
                    text = stringResource(
                        R.string.admin_sos_driver_info,
                        alert.driverName,
                        alert.vehicleSummary.ifBlank { "Private Taxi" }
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppCharcoal
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = if (sosStatus == SosStatus.RESOLVED) StatusSuccess else StatusError,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = alert.locationLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = if (alert.hasLiveGps) JetBrainsMonoFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = AppCharcoal
                        )
                    }
                    if (alert.hasLiveGps && alert.latitude != null && alert.longitude != null) {
                        TextButton(
                            onClick = {
                                openCoordinatesInMaps(
                                    context = context,
                                    latitude = alert.latitude,
                                    longitude = alert.longitude,
                                    label = "SOS: ${alert.passengerName}"
                                )
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = AppCharcoal),
                            modifier = Modifier.testTag("admin_sos_open_map_${alert.id}")
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.admin_sos_btn_open_map), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (alert.message.isNotBlank()) {
                Text(
                    text = stringResource(R.string.admin_sos_passenger_note, alert.message),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = AppCharcoal
                )
            }

            if (alert.adminNote.isNotBlank()) {
                Text(
                    text = "${stringResource(R.string.label_admin_response)}: ${alert.adminNote}",
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusSuccess
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (alert.passengerPhone.isNotBlank()) {
                    CallActionChip(
                        phone = alert.passengerPhone,
                        label = stringResource(R.string.btn_call_passenger),
                        context = context
                    )
                }
                if (alert.driverPhone.isNotBlank()) {
                    CallActionChip(
                        phone = alert.driverPhone,
                        label = stringResource(R.string.btn_call_driver),
                        context = context
                    )
                }
            }

            if (sosStatus != SosStatus.RESOLVED) {
                HorizontalDivider(color = borderColor.copy(alpha = 0.25f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (sosStatus == SosStatus.ACTIVE) {
                        OutlinedButton(
                            onClick = onAcknowledge,
                            border = BorderStroke(1.dp, StatusWarning),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusWarning),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_sos_ack_${alert.id}")
                        ) {
                            Text(stringResource(R.string.admin_sos_btn_acknowledge))
                        }
                    }
                    Button(
                        onClick = onOpenResolve,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusSuccess,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_sos_resolve_${alert.id}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.admin_sos_btn_resolve))
                    }
                }
            }
        }
    }
}
