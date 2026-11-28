package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.i18n.ProvideAppLocale
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.ComplaintRecord
import com.example.data.model.ComplaintStatus
import com.example.data.model.DriverProfile
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.EarningRecord
import com.example.data.model.FareRule
import com.example.data.model.PaymentRecord
import com.example.data.model.RouteCode
import com.example.data.model.TaxiBooking
import com.example.data.model.UserProfile
import com.example.data.model.VehicleClass
import com.example.data.model.VehicleInfo
import com.example.data.model.safeEnum
import com.example.ui.components.AverageRatingBadge
import com.example.ui.components.VerificationStatusBadge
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

@Composable
fun BookingStatusBarChart(
    bookings: List<TaxiBooking>,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    ProvideAppLocale(language = language) {
        val counts = listOf(
            BookingStatus.PENDING to bookings.count { it.status == BookingStatus.PENDING.name },
            BookingStatus.ASSIGNED to bookings.count { it.status == BookingStatus.ASSIGNED.name },
            BookingStatus.IN_PROGRESS to bookings.count { it.status == BookingStatus.IN_PROGRESS.name },
            BookingStatus.COMPLETED to bookings.count { it.status == BookingStatus.COMPLETED.name },
            BookingStatus.CANCELLED to bookings.count { it.status == BookingStatus.CANCELLED.name }
        )
        val maxVal = (counts.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
        val barColors = listOf(StatusWarning, StatusInfo, TaxiYellow, StatusSuccess, StatusError)
        val labelColors = listOf(StatusWarning, StatusInfo, TaxiYellowDeep, StatusSuccess, StatusError)

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.admin_chart_title),
                    style = MaterialTheme.typography.titleMedium
                )
            Spacer(Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val barCount = counts.size
                val spacing = size.width * 0.06f
                val barWidth = (size.width - spacing * (barCount + 1)) / barCount
                counts.forEachIndexed { idx, (_, count) ->
                    val ratio = count.toFloat() / maxVal.toFloat()
                    val barHeight = (size.height * 0.85f * ratio).coerceAtLeast(8f)
                    val left = spacing + idx * (barWidth + spacing)
                    val top = size.height - barHeight
                    drawRoundRect(
                        color = barColors[idx],
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                counts.forEachIndexed { idx, (status, count) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = labelColors[idx]
                        )
                        Text(
                            text = status.name.take(4),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
fun AdminFleetAndUsersTab(
    language: AppLanguage,
    drivers: List<DriverProfile>,
    vehicles: List<VehicleInfo>,
    users: List<UserProfile>,
    complaints: List<ComplaintRecord>,
    onVerifyDriver: (String, DriverVerificationStatus) -> Unit,
    onToggleDriverBlocked: (String, Boolean) -> Unit,
    onApproveVehicle: (String, Boolean) -> Unit,
    onToggleUserBlocked: (String, Boolean) -> Unit,
    onUpdateComplaint: (String, ComplaintStatus, String) -> Unit
) {
    ProvideAppLocale(language = language) {
        var resolveTarget by remember { mutableStateOf<ComplaintRecord?>(null) }
        var adminNoteInput by remember { mutableStateOf("") }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.admin_driver_approvals_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }

        items(drivers, key = { "drv_${it.id}" }) { drv ->
            val verStatus = safeEnum(drv.verificationStatus, DriverVerificationStatus.PENDING)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(drv.fullName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${drv.city} • ${drv.phone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            VerificationStatusBadge(status = verStatus, language = language)
                            AverageRatingBadge(
                                averageRating = drv.rating,
                                reviewCount = drv.ratingCount.toInt(),
                                language = language
                            )
                        }
                    }
                    Text(
                        text = "CNIC: ${drv.cnicNumber} • Licence: ${drv.licenseNumber}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                    )
                    if (drv.vehicleSummary.isNotBlank()) {
                        Text(
                            text = "${stringResource(R.string.label_car)}: ${drv.vehicleSummary}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (verStatus != DriverVerificationStatus.APPROVED) {
                            Button(
                                onClick = { onVerifyDriver(drv.id, DriverVerificationStatus.APPROVED) },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.btn_approve))
                            }
                        }
                        if (verStatus != DriverVerificationStatus.REJECTED) {
                            OutlinedButton(
                                onClick = { onVerifyDriver(drv.id, DriverVerificationStatus.REJECTED) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusWarning),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.btn_reject))
                            }
                        }
                        OutlinedButton(
                            onClick = { onToggleDriverBlocked(drv.id, !drv.blocked) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (drv.blocked) StatusSuccess else StatusError
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (drv.blocked) stringResource(R.string.btn_unblock)
                                else stringResource(R.string.btn_block)
                            )
                        }
                    }
                }
            }
        }

        item {
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text(
                text = stringResource(R.string.admin_vehicles_title, vehicles.size),
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(vehicles, key = { "veh_${it.id}" }) { veh ->
            val vc = safeEnum(veh.vehicleClass, VehicleClass.STANDARD)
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
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = vehicleClassIcon(vc),
                            contentDescription = null,
                            tint = AppCharcoal,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text("${veh.makeModel} (${veh.year})", style = MaterialTheme.typography.titleSmall, color = AppCharcoal)
                            Text(
                                text = "${veh.plateNumber} • ${veh.vehicleClass} • ${veh.color}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppMutedGrey
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onApproveVehicle(veh.id, !veh.approved) },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (veh.approved) StatusSuccess else AppCharcoal
                        ),
                        border = BorderStroke(1.dp, if (veh.approved) StatusSuccess else AppOutline)
                    ) {
                        Text(
                            if (veh.approved) stringResource(R.string.btn_approved_check)
                            else stringResource(R.string.btn_approve_car)
                        )
                    }
                }
            }
        }

        item {
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text(
                text = stringResource(R.string.admin_users_title, users.size),
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(users, key = { "usr_${it.id}" }) { u ->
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.fullName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${u.email} • ${u.role}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { onToggleUserBlocked(u.id, !u.blocked) },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (u.blocked) StatusSuccess else StatusError
                        )
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (u.blocked) stringResource(R.string.btn_unblock)
                            else stringResource(R.string.btn_block)
                        )
                    }
                }
            }
        }

        item {
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text(
                text = stringResource(R.string.admin_complaints_title, complaints.size),
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(complaints, key = { "cmp_${it.id}" }) { cmp ->
            val cmpStatus = safeEnum(cmp.status, ComplaintStatus.OPEN)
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
                            Text(cmp.subject, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${cmp.reporterName} (${cmp.reporterRole}) • ${cmp.category}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = cmpStatus.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (cmpStatus == ComplaintStatus.RESOLVED) StatusSuccess else StatusWarning
                        )
                    }
                    Text(
                        text = cmp.description,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (cmp.adminNote.isNotBlank()) {
                        Text(
                            text = "Admin note: ${cmp.adminNote}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppCharcoal
                        )
                    }
                    if (cmpStatus != ComplaintStatus.RESOLVED) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (cmpStatus == ComplaintStatus.OPEN) {
                                OutlinedButton(
                                    onClick = { onUpdateComplaint(cmp.id, ComplaintStatus.IN_REVIEW, "") },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppCharcoal),
                                    border = BorderStroke(1.dp, AppOutline),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.btn_mark_in_review))
                                }
                            }
                            Button(
                                onClick = {
                                    resolveTarget = cmp
                                    adminNoteInput = cmp.adminNote
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.btn_resolve))
                            }
                        }
                    }
                }
            }
        }
    }

        resolveTarget?.let { cmp ->
            AlertDialog(
                onDismissRequest = { resolveTarget = null },
                title = { Text(stringResource(R.string.dialog_resolve_complaint_title)) },
                text = {
                    OutlinedTextField(
                        value = adminNoteInput,
                        onValueChange = { if (it.length <= 400) adminNoteInput = it },
                        label = { Text(stringResource(R.string.label_admin_resolution_note)) },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onUpdateComplaint(cmp.id, ComplaintStatus.RESOLVED, adminNoteInput)
                            resolveTarget = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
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
fun AdminFinanceAndFaresTab(
    language: AppLanguage,
    fares: List<FareRule>,
    payments: List<PaymentRecord>,
    earnings: List<EarningRecord>,
    onUpdateFare: (RouteCode, VehicleClass, Long, Double) -> Unit,
    onSettleEarning: (EarningRecord) -> Unit,
    onSendBroadcast: (String, String, String, String) -> Unit
) {
    ProvideAppLocale(language = language) {
        var editRoute by remember { mutableStateOf(RouteCode.QUETTA_TO_KARACHI) }
        var editClass by remember { mutableStateOf(VehicleClass.STANDARD) }
        val matchingFare = fares.firstOrNull { it.routeCode == editRoute.name && it.vehicleClass == editClass.name }
        var fareInput by remember(editRoute, editClass, matchingFare) {
            mutableStateOf((matchingFare?.baseFarePkr ?: 18500L).toString())
        }

        var titleEn by remember { mutableStateOf("") }
        var titleUr by remember { mutableStateOf("") }
        var bodyEn by remember { mutableStateOf("") }
        var bodyUr by remember { mutableStateOf("") }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.admin_fares_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val fareChipColors = appFilterChipColors()
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RouteCode.entries.forEach { rc ->
                                val selected = editRoute == rc
                                FilterChip(
                                    selected = selected,
                                    onClick = { editRoute = rc },
                                    label = { Text(AppStrings.routeTitle(rc), style = MaterialTheme.typography.labelSmall) },
                                    colors = fareChipColors,
                                    border = appFilterChipBorder(selected)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VehicleClass.entries.forEach { vc ->
                                val selected = editClass == vc
                                FilterChip(
                                    selected = selected,
                                    onClick = { editClass = vc },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = vehicleClassIcon(vc),
                                            contentDescription = null,
                                            tint = if (selected) AppCharcoal else AppMutedGrey,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(vc.name, style = MaterialTheme.typography.labelSmall) },
                                    colors = fareChipColors,
                                    border = appFilterChipBorder(selected)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = fareInput,
                            onValueChange = { fareInput = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text(stringResource(R.string.label_base_fare_pkr)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_fare_input")
                        )
                        Button(
                            onClick = {
                                val amount = fareInput.toLongOrNull() ?: 18500L
                                onUpdateFare(editRoute, editClass, amount, 0.05)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TaxiYellow,
                                contentColor = AppCharcoal
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_save_fare_button")
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.btn_publish_fare), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.admin_ledger_title, earnings.size),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            items(earnings, key = { "adm_earn_${it.id}" }) { e ->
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Booking #${e.bookingId.takeLast(6).uppercase()}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Gross ${formatPkr(e.grossFarePkr)} • 5% Fee ${formatPkr(e.commissionPkr)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (e.settled) {
                            Text(
                                text = stringResource(R.string.label_settled),
                                style = MaterialTheme.typography.labelLarge,
                                color = StatusSuccess
                            )
                        } else {
                            Button(
                                onClick = { onSettleEarning(e) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TaxiYellow,
                                    contentColor = AppCharcoal
                                )
                            ) {
                                Text(stringResource(R.string.btn_settle_5_percent), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AppCharcoal)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.admin_broadcast_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        OutlinedTextField(
                            value = titleEn,
                            onValueChange = { titleEn = it },
                            label = { Text("Title (English)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = titleUr,
                            onValueChange = { titleUr = it },
                            label = { Text("عنوان (اردو - اختیاری)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bodyEn,
                            onValueChange = { bodyEn = it },
                            label = { Text("Message (English)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bodyUr,
                            onValueChange = { bodyUr = it },
                            label = { Text("پیغام (اردو - اختیاری)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSendBroadcast(titleEn, titleUr, bodyEn, bodyUr)
                                titleEn = ""
                                titleUr = ""
                                bodyEn = ""
                                bodyUr = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TaxiYellow,
                                contentColor = AppCharcoal
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.btn_send_all_users), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
