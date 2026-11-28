package com.example.ui.passenger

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.i18n.ProvideAppLocale
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.DriverReview
import com.example.data.model.PaymentStatus
import com.example.data.model.RouteCode
import com.example.data.model.TaxiBooking
import com.example.data.model.UiState
import com.example.data.model.VehicleClass
import com.example.data.model.safeEnum
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.CallActionChip
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StarRatingBar
import com.example.ui.components.appFilterChipBorder
import com.example.ui.components.appFilterChipColors
import com.example.ui.components.formatPkr
import com.example.ui.components.vehicleClassIcon
import com.example.ui.theme.AppCharcoal
import com.example.ui.theme.AppMutedGrey
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.TaxiYellow
import com.example.ui.theme.TaxiYellowContainer
import com.example.ui.theme.TaxiYellowDeep

enum class TripHistoryFilter { ALL, COMPLETED, CANCELLED }

@Composable
internal fun PassengerTripHistoryScreen(
    language: AppLanguage,
    bookingsState: UiState<List<TaxiBooking>>,
    reviewsState: UiState<List<DriverReview>>,
    isBusy: Boolean,
    onSubmitReview: (TaxiBooking, Int, String) -> Unit,
    onGoToBook: () -> Unit = {}
) {
    ProvideAppLocale(language = language) {
        val context = LocalContext.current
        var selectedFilter by remember { mutableStateOf(TripHistoryFilter.ALL) }
        var reviewTarget by remember { mutableStateOf<TaxiBooking?>(null) }
        var selectedRating by remember { mutableIntStateOf(5) }
        var reviewComment by remember { mutableStateOf("") }
        val reviewsByBookingId = remember(reviewsState) {
            (reviewsState as? UiState.Success)?.data?.associateBy { it.bookingId }.orEmpty()
        }

        when (bookingsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TaxiYellow)
            }

            is UiState.Error -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                EmptyStateCard(
                    icon = Icons.Default.History,
                    title = stringResource(R.string.trips_error_title),
                    subtitle = bookingsState.message
                )
            }

            is UiState.Success -> {
                val pastBookings = remember(bookingsState.data) {
                    bookingsState.data.filter { booking ->
                        val status = safeEnum(booking.status, BookingStatus.PENDING)
                        status == BookingStatus.COMPLETED || status == BookingStatus.CANCELLED
                    }
                }
                val completedCount = remember(pastBookings) {
                    pastBookings.count { safeEnum(it.status, BookingStatus.PENDING) == BookingStatus.COMPLETED }
                }
                val cancelledCount = remember(pastBookings) {
                    pastBookings.count { safeEnum(it.status, BookingStatus.PENDING) == BookingStatus.CANCELLED }
                }
                val filteredBookings = remember(pastBookings, selectedFilter) {
                    when (selectedFilter) {
                        TripHistoryFilter.ALL -> pastBookings
                        TripHistoryFilter.COMPLETED -> pastBookings.filter {
                            safeEnum(it.status, BookingStatus.PENDING) == BookingStatus.COMPLETED
                        }
                        TripHistoryFilter.CANCELLED -> pastBookings.filter {
                            safeEnum(it.status, BookingStatus.PENDING) == BookingStatus.CANCELLED
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("passenger_history_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.history_screen_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = stringResource(R.string.history_screen_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HistorySummaryStatCard(
                                    label = stringResource(R.string.history_stat_past_trips),
                                    count = pastBookings.size,
                                    accentColor = AppCharcoal,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("history_stat_total")
                                )
                                HistorySummaryStatCard(
                                    label = stringResource(R.string.history_stat_completed),
                                    count = completedCount,
                                    accentColor = StatusSuccess,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("history_stat_completed")
                                )
                                HistorySummaryStatCard(
                                    label = stringResource(R.string.history_stat_cancelled),
                                    count = cancelledCount,
                                    accentColor = StatusError,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("history_stat_cancelled")
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val chipColors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    selectedContainerColor = TaxiYellow,
                                    selectedLabelColor = AppCharcoal,
                                    selectedLeadingIconColor = AppCharcoal
                                )
                                FilterChip(
                                    selected = selectedFilter == TripHistoryFilter.ALL,
                                    onClick = { selectedFilter = TripHistoryFilter.ALL },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.history_filter_all, pastBookings.size),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = chipColors,
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selectedFilter == TripHistoryFilter.ALL,
                                        borderColor = MaterialTheme.colorScheme.outline,
                                        selectedBorderColor = TaxiYellowDeep
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("history_filter_all")
                                )
                                FilterChip(
                                    selected = selectedFilter == TripHistoryFilter.COMPLETED,
                                    onClick = { selectedFilter = TripHistoryFilter.COMPLETED },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.history_filter_completed, completedCount),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = chipColors,
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selectedFilter == TripHistoryFilter.COMPLETED,
                                        borderColor = MaterialTheme.colorScheme.outline,
                                        selectedBorderColor = TaxiYellowDeep
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("history_filter_completed")
                                )
                                FilterChip(
                                    selected = selectedFilter == TripHistoryFilter.CANCELLED,
                                    onClick = { selectedFilter = TripHistoryFilter.CANCELLED },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.history_filter_cancelled, cancelledCount),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Cancel,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = chipColors,
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selectedFilter == TripHistoryFilter.CANCELLED,
                                        borderColor = MaterialTheme.colorScheme.outline,
                                        selectedBorderColor = TaxiYellowDeep
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("history_filter_cancelled")
                                )
                            }
                        }
                    }

                    if (pastBookings.isEmpty()) {
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                EmptyStateCard(
                                    icon = Icons.Default.History,
                                    title = stringResource(R.string.history_empty_title),
                                    subtitle = stringResource(R.string.history_empty_subtitle),
                                    modifier = Modifier.testTag("history_empty_state")
                                )
                                Button(
                                    onClick = { onGoToBook() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TaxiYellow,
                                        contentColor = AppCharcoal
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("history_go_to_book_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalTaxi,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(AppStrings.navBookRide())
                                }
                            }
                        }
                    } else if (filteredBookings.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.History,
                                title = stringResource(R.string.history_empty_filtered_title),
                                subtitle = stringResource(R.string.history_empty_filtered_subtitle),
                                modifier = Modifier.testTag("history_empty_filtered_state")
                            )
                        }
                    } else {
                        items(filteredBookings, key = { it.id }) { booking ->
                            val status = safeEnum(booking.status, BookingStatus.COMPLETED)
                            val route = safeEnum(booking.routeCode, RouteCode.QUETTA_TO_KARACHI)
                            val vc = safeEnum(booking.vehicleClass, VehicleClass.STANDARD)
                            val payStatus = safeEnum(booking.paymentStatus, PaymentStatus.UNPAID)
                            val existingReview = reviewsByBookingId[booking.id]

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (status == BookingStatus.CANCELLED) {
                                        StatusError.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                                    }
                                ),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_trip_card_${booking.id}")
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
                                        Text(
                                            text = AppStrings.routeTitle(route),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = AppCharcoal,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        BookingStatusBadge(status = status, language = language)
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = vehicleClassIcon(vc),
                                            contentDescription = null,
                                            tint = AppCharcoal,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = buildString {
                                                append(stringResource(R.string.history_booking_ref, booking.id.takeLast(6).uppercase()))
                                                if (booking.travelDate.isNotBlank()) {
                                                    append(" • ${booking.travelDate}")
                                                }
                                                if (booking.travelTime.isNotBlank()) {
                                                    append(" • ${booking.travelTime}")
                                                }
                                                append(" • ${AppStrings.vehicleClassLabel(vc)}")
                                                append(" • ${stringResource(R.string.history_passengers_count, booking.passengerCount)}")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppMutedGrey
                                        )
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = TaxiYellowDeep,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(16.dp)
                                            )
                                            Text(
                                                text = "${stringResource(R.string.label_pickup)}: ${booking.pickupAddress}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DirectionsCar,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(16.dp)
                                            )
                                            Text(
                                                text = "${stringResource(R.string.label_dropoff)}: ${booking.dropoffAddress}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    // Driver Details Section
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("history_driver_details_${booking.id}")
                                    ) {
                                        if (booking.driverId.isNotBlank() || booking.driverName.isNotBlank()) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Person,
                                                        contentDescription = null,
                                                        tint = AppCharcoal,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = stringResource(
                                                            R.string.label_assigned_driver,
                                                            booking.driverName.ifBlank { stringResource(R.string.label_driver_default) }
                                                        ),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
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
                                        } else {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Person,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = stringResource(R.string.history_no_driver_assigned),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    // Fare & Payment Status Row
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
                                        val (paymentText, paymentColor) = when {
                                            status == BookingStatus.CANCELLED ->
                                                stringResource(R.string.history_payment_cancelled) to StatusError
                                            payStatus == PaymentStatus.CASH_PAID ->
                                                stringResource(R.string.label_cash_paid) to StatusSuccess
                                            else ->
                                                stringResource(R.string.label_cash_due) to MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Text(
                                            text = paymentText,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = paymentColor
                                        )
                                    }

                                    if (status == BookingStatus.CANCELLED && booking.cancellationReason.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = StatusErrorBg,
                                            border = BorderStroke(1.dp, StatusError.copy(alpha = 0.45f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "${stringResource(R.string.label_reason)}: ${booking.cancellationReason}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = StatusError,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    } else if (status == BookingStatus.COMPLETED && booking.driverId.isNotBlank()) {
                                        if (existingReview != null) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = TaxiYellowContainer,
                                                border = BorderStroke(1.dp, TaxiYellow),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("history_submitted_review_card_${booking.id}")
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
                                                    .testTag("history_rate_driver_button_${booking.id}")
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
                                    }
                                }
                            }
                        }
                    }
                }
            }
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
private fun HistorySummaryStatCard(
    label: String,
    count: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
