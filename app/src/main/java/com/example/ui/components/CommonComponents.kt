package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AirportShuttle
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.i18n.ProvideAppLocale
import com.example.data.i18n.findActivity
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.RouteCode
import com.example.data.model.UserRole
import com.example.data.model.VehicleClass
import com.example.ui.theme.AppBackgroundWhite
import com.example.ui.theme.AppCharcoal
import com.example.ui.theme.AppMutedGrey
import com.example.ui.theme.AppOutline
import com.example.ui.theme.AppSurfaceElevated
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TaxiYellow
import com.example.ui.theme.TaxiYellowContainer
import com.example.ui.theme.TaxiYellowDeep
import java.text.NumberFormat
import java.util.Locale

fun vehicleClassIcon(vehicleClass: VehicleClass): ImageVector = when (vehicleClass) {
    VehicleClass.STANDARD -> Icons.Default.DirectionsCar
    VehicleClass.EXECUTIVE -> Icons.Default.LocalTaxi
    VehicleClass.SUV -> Icons.Default.AirportShuttle
}

@Composable
fun appFilterChipColors(
    unselectedContainerColor: Color = MaterialTheme.colorScheme.surface
): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = unselectedContainerColor,
    labelColor = AppMutedGrey,
    iconColor = AppMutedGrey,
    selectedContainerColor = TaxiYellow,
    selectedLabelColor = AppCharcoal,
    selectedLeadingIconColor = AppCharcoal,
    selectedTrailingIconColor = AppCharcoal
)

@Composable
fun appFilterChipBorder(selected: Boolean): BorderStroke = BorderStroke(
    width = if (selected) 1.5.dp else 1.dp,
    color = if (selected) TaxiYellowDeep else AppOutline
)

@Composable
fun appSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = AppCharcoal,
    checkedTrackColor = TaxiYellow,
    checkedBorderColor = TaxiYellowDeep,
    uncheckedThumbColor = AppMutedGrey,
    uncheckedTrackColor = AppSurfaceElevated,
    uncheckedBorderColor = AppOutline
)

fun formatPkr(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale.US)
    return "PKR ${formatter.format(amount)}"
}

fun dialPhoneNumber(context: Context, phone: String) {
    val sanitized = phone.trim()
    if (sanitized.isEmpty()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized"))
    val targetContext: Context = context.findActivity() ?: context
    if (targetContext !is Activity) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    targetContext.startActivity(intent)
}

@Composable
fun BrandTopHeader(
    language: AppLanguage,
    activeRole: UserRole,
    onSelectRole: (UserRole) -> Unit,
    onToggleLanguage: () -> Unit,
    modifier: Modifier = Modifier
) {
    ProvideAppLocale(language = language) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(TaxiYellow),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsCar,
                                    contentDescription = null,
                                    tint = AppCharcoal,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = AppStrings.appTitle(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.top_bar_corridor),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = AppBackgroundWhite,
                            border = BorderStroke(1.dp, TaxiYellow),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onToggleLanguage() }
                                .testTag("language_toggle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = stringResource(R.string.cd_switch_language),
                                    tint = AppCharcoal,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.language_toggle_label),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Role Interface Switcher: Passenger | Driver | Admin
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AppBackgroundWhite)
                            .border(1.dp, AppOutline, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RolePill(
                            label = AppStrings.passengerApp(),
                            icon = Icons.Default.Person,
                            selected = activeRole == UserRole.PASSENGER,
                            onClick = { onSelectRole(UserRole.PASSENGER) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("role_passenger_tab")
                        )
                        RolePill(
                            label = AppStrings.driverApp(),
                            icon = Icons.Default.DirectionsCar,
                            selected = activeRole == UserRole.DRIVER,
                            onClick = { onSelectRole(UserRole.DRIVER) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("role_driver_tab")
                        )
                        RolePill(
                            label = AppStrings.adminPanel(),
                            icon = Icons.Default.AdminPanelSettings,
                            selected = activeRole == UserRole.ADMIN,
                            onClick = { onSelectRole(UserRole.ADMIN) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("role_admin_tab")
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = AppOutline)
            }
        }
    }
}

@Composable
private fun RolePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) TaxiYellow else Color.Transparent
    val fg = if (selected) AppCharcoal else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BookingStatusBadge(
    status: BookingStatus,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        BookingStatus.PENDING -> StatusWarningBg to StatusWarning
        BookingStatus.ASSIGNED -> StatusInfoBg to StatusInfo
        BookingStatus.IN_PROGRESS -> TaxiYellowContainer to AppCharcoal
        BookingStatus.COMPLETED -> StatusSuccessBg to StatusSuccess
        BookingStatus.CANCELLED -> StatusErrorBg to StatusError
    }
    ProvideAppLocale(language = language) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = bg,
            modifier = modifier
        ) {
            Text(
                text = AppStrings.bookingStatusLabel(status),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fg,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun VerificationStatusBadge(
    status: DriverVerificationStatus,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        DriverVerificationStatus.PENDING -> StatusWarningBg to StatusWarning
        DriverVerificationStatus.APPROVED -> StatusSuccessBg to StatusSuccess
        DriverVerificationStatus.REJECTED -> StatusErrorBg to StatusError
    }
    ProvideAppLocale(language = language) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = bg,
            modifier = modifier
        ) {
            Text(
                text = AppStrings.verificationLabel(status),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fg,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun RouteCorridorStrip(
    routeCode: RouteCode,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    ProvideAppLocale(language = language) {
        val stops = if (routeCode == RouteCode.QUETTA_TO_KARACHI) {
            listOf(
                stringResource(R.string.city_quetta),
                stringResource(R.string.city_kalat),
                stringResource(R.string.city_khuzdar),
                stringResource(R.string.city_bela),
                stringResource(R.string.city_karachi)
            )
        } else {
            listOf(
                stringResource(R.string.city_karachi),
                stringResource(R.string.city_bela),
                stringResource(R.string.city_khuzdar),
                stringResource(R.string.city_kalat),
                stringResource(R.string.city_quetta)
            )
        }
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            TaxiYellowContainer.copy(alpha = 0.85f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Route,
                    contentDescription = null,
                    tint = TaxiYellowDeep,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = AppStrings.highwayNote(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                stops.forEachIndexed { idx, stop ->
                    Text(
                        text = stop,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (idx == 0 || idx == stops.lastIndex) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (idx == 0 || idx == stops.lastIndex)
                            AppCharcoal
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (idx < stops.lastIndex) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = TaxiYellowDeep,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CallActionChip(
    phone: String,
    label: String,
    context: Context,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = TaxiYellowContainer,
        border = BorderStroke(1.dp, TaxiYellow),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { dialPhoneNumber(context, phone) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Call,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$label ($phone)",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StarRatingBar(
    rating: Int,
    onRatingSelected: ((Int) -> Unit)? = null,
    starSizeDp: Int = 18,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (star in 1..5) {
            val filled = star <= rating
            val icon = if (filled) Icons.Default.Star else Icons.Default.StarBorder
            val tint = if (filled) TaxiYellow else MaterialTheme.colorScheme.outline
            if (onRatingSelected != null) {
                IconButton(
                    onClick = { onRatingSelected(star) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("rating_star_$star")
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = "Rate $star stars",
                        tint = tint,
                        modifier = Modifier.size(30.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(starSizeDp.dp)
                )
            }
        }
    }
}

@Composable
fun AverageRatingBadge(
    averageRating: Double,
    reviewCount: Int,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    ProvideAppLocale(language = language) {
        val formatted = String.format(Locale.US, "%.1f", averageRating)
        val countLabel = if (reviewCount > 0) {
            "($reviewCount)"
        } else {
            stringResource(R.string.rating_new_label)
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = TaxiYellowContainer,
            border = BorderStroke(1.dp, TaxiYellow),
            modifier = modifier
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = stringResource(R.string.cd_average_rating),
                    tint = TaxiYellowDeep,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = AppCharcoal
                )
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
