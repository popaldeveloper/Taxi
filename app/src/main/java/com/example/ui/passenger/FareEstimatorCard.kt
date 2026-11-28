package com.example.ui.passenger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.model.AppLanguage
import com.example.data.model.FareRule
import com.example.data.model.RouteCode
import com.example.data.model.VehicleClass
import com.example.ui.components.appFilterChipBorder
import com.example.ui.components.appFilterChipColors
import com.example.ui.components.formatPkr
import com.example.ui.components.vehicleClassIcon
import com.example.ui.theme.AppBackgroundWhite
import com.example.ui.theme.AppCharcoal
import com.example.ui.theme.AppMutedGrey
import com.example.ui.theme.AppOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TaxiYellow
import com.example.ui.theme.TaxiYellowContainer
import com.example.ui.theme.TaxiYellowDeep
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

const val DEFAULT_CORRIDOR_DISTANCE_KM = 690
const val MIN_ESTIMATE_DISTANCE_KM = 50
const val MAX_ESTIMATE_DISTANCE_KM = 1000
const val DISTANCE_STEP_KM = 25
const val BASE_STANDARD_PER_KM_RATE = 18500.0 / DEFAULT_CORRIDOR_DISTANCE_KM

fun vehicleTypeMultiplier(vehicleClass: VehicleClass): Double = when (vehicleClass) {
    VehicleClass.STANDARD -> 1.0
    VehicleClass.EXECUTIVE -> 1.30
    VehicleClass.SUV -> 1.73
}

fun formatMultiplier(multiplier: Double): String {
    val rounded = (multiplier * 100.0).roundToInt() / 100.0
    return when {
        abs(rounded - rounded.toInt()) < 0.005 -> "${rounded.toInt()}.0x"
        abs((rounded * 10.0) - (rounded * 10.0).roundToInt()) < 0.05 ->
            String.format(Locale.US, "%.1fx", rounded)
        else -> String.format(Locale.US, "%.2fx", rounded)
    }
}

fun estimateFareByMultiplier(
    distanceKm: Int,
    vehicleClass: VehicleClass,
    basePerKmRatePkr: Double = BASE_STANDARD_PER_KM_RATE
): Long {
    val clampedDistance = distanceKm.coerceIn(MIN_ESTIMATE_DISTANCE_KM, MAX_ESTIMATE_DISTANCE_KM)
    return (clampedDistance * basePerKmRatePkr * vehicleTypeMultiplier(vehicleClass))
        .roundToLong()
        .coerceIn(1000L, 500000L)
}

data class FareEstimate(
    val distanceKm: Int,
    val routeDistanceKm: Int,
    val vehicleClass: VehicleClass,
    val basePerKmRatePkr: Long,
    val perKmRatePkr: Long,
    val vehicleMultiplier: Double,
    val estimatedFarePkr: Long,
    val estimatedHours: Double,
    val isCustomDistance: Boolean
)

fun calculateFareEstimate(
    distanceKm: Int,
    vehicleClass: VehicleClass,
    activeFare: FareRule,
    routeDistanceKm: Int = DEFAULT_CORRIDOR_DISTANCE_KM,
    standardBaseFarePkr: Long? = null
): FareEstimate {
    val clampedDistance = distanceKm.coerceIn(MIN_ESTIMATE_DISTANCE_KM, MAX_ESTIMATE_DISTANCE_KM)
    val safeRouteDistance = routeDistanceKm.coerceAtLeast(1)
    val multiplier = if (standardBaseFarePkr != null && standardBaseFarePkr > 0L) {
        (activeFare.baseFarePkr.toDouble() / standardBaseFarePkr.toDouble()).coerceAtLeast(0.5)
    } else {
        vehicleTypeMultiplier(vehicleClass)
    }
    val exactBasePerKm = if (standardBaseFarePkr != null && standardBaseFarePkr > 0L) {
        standardBaseFarePkr.toDouble() / safeRouteDistance
    } else {
        (activeFare.baseFarePkr.toDouble() / safeRouteDistance) / multiplier
    }
    val basePerKmRounded = exactBasePerKm.roundToLong().coerceAtLeast(1L)
    val perKmRate = (exactBasePerKm * multiplier).roundToLong().coerceAtLeast(1L)

    // Simple multiplier algorithm: distanceKm * basePerKmRate * vehicleMultiplier
    val estimatedFare = if (clampedDistance == safeRouteDistance) {
        activeFare.baseFarePkr.coerceIn(1000L, 500000L)
    } else {
        (clampedDistance * exactBasePerKm * multiplier)
            .roundToLong()
            .coerceIn(1000L, 500000L)
    }
    val estimatedHours = ((clampedDistance / 72.5) * 10.0).roundToLong() / 10.0
    return FareEstimate(
        distanceKm = clampedDistance,
        routeDistanceKm = safeRouteDistance,
        vehicleClass = vehicleClass,
        basePerKmRatePkr = basePerKmRounded,
        perKmRatePkr = perKmRate,
        vehicleMultiplier = multiplier,
        estimatedFarePkr = estimatedFare,
        estimatedHours = estimatedHours,
        isCustomDistance = clampedDistance != safeRouteDistance
    )
}

@Composable
internal fun FareEstimatorCard(
    language: AppLanguage,
    selectedRoute: RouteCode,
    selectedClass: VehicleClass,
    distanceKm: Int,
    estimate: FareEstimate,
    onDistanceChange: (Int) -> Unit,
    onSelectVehicleClass: (VehicleClass) -> Unit,
    vehicleMultipliers: Map<VehicleClass, Double> = VehicleClass.entries.associateWith { vehicleTypeMultiplier(it) },
    modifier: Modifier = Modifier
) {
    val corridorPresets = remember(selectedRoute, language, estimate.routeDistanceKm) {
        if (selectedRoute == RouteCode.QUETTA_TO_KARACHI) {
            listOf(
                AppStrings.pick(language, "Kalat", "قلات") to 145,
                AppStrings.pick(language, "Khuzdar", "خضدار") to 305,
                AppStrings.pick(language, "Bela", "بیلہ") to 505,
                AppStrings.pick(language, "Karachi", "کراچی") to estimate.routeDistanceKm
            )
        } else {
            listOf(
                AppStrings.pick(language, "Bela", "بیلہ") to 185,
                AppStrings.pick(language, "Khuzdar", "خضدار") to 385,
                AppStrings.pick(language, "Kalat", "قلات") to 545,
                AppStrings.pick(language, "Quetta", "کوئٹہ") to estimate.routeDistanceKm
            )
        }
    }

    val chipColors = appFilterChipColors(unselectedContainerColor = MaterialTheme.colorScheme.background)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("fare_estimator_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TaxiYellow,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = null,
                                tint = AppCharcoal,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.fare_calc_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = AppCharcoal
                        )
                        Text(
                            text = stringResource(R.string.fare_calc_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppMutedGrey
                        )
                    }
                }
                if (estimate.isCustomDistance) {
                    TextButton(
                        onClick = { onDistanceChange(estimate.routeDistanceKm) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fare_calc_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = AppCharcoal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.fare_calc_reset, estimate.routeDistanceKm),
                            color = AppCharcoal,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Distance control row + stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.fare_calc_distance_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            onDistanceChange(
                                (distanceKm - DISTANCE_STEP_KM).coerceAtLeast(MIN_ESTIMATE_DISTANCE_KM)
                            )
                        },
                        enabled = distanceKm > MIN_ESTIMATE_DISTANCE_KM,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("fare_calc_decrease_distance")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease distance",
                            tint = AppCharcoal
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TaxiYellowContainer,
                        border = BorderStroke(1.dp, TaxiYellow)
                    ) {
                        Text(
                            text = stringResource(R.string.fare_calc_km_value, estimate.distanceKm),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AppCharcoal,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("fare_calc_distance_value")
                        )
                    }
                    IconButton(
                        onClick = {
                            onDistanceChange(
                                (distanceKm + DISTANCE_STEP_KM).coerceAtMost(MAX_ESTIMATE_DISTANCE_KM)
                            )
                        },
                        enabled = distanceKm < MAX_ESTIMATE_DISTANCE_KM,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("fare_calc_increase_distance")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase distance",
                            tint = AppCharcoal
                        )
                    }
                }
            }

            Slider(
                value = distanceKm.toFloat(),
                onValueChange = { onDistanceChange(it.roundToInt()) },
                valueRange = MIN_ESTIMATE_DISTANCE_KM.toFloat()..MAX_ESTIMATE_DISTANCE_KM.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = TaxiYellow,
                    activeTrackColor = TaxiYellow,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fare_calc_distance_slider")
            )

            // Quick Corridor Stop Distance Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                corridorPresets.forEach { (stopLabel, stopKm) ->
                    val selected = estimate.distanceKm == stopKm
                    FilterChip(
                        selected = selected,
                        onClick = { onDistanceChange(stopKm) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Route,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "$stopLabel • $stopKm km",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = chipColors,
                        border = appFilterChipBorder(selected),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fare_calc_preset_$stopKm")
                    )
                }
            }

            // Vehicle Type quick selector with multiplier pills
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.fare_calc_vehicle_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = AppCharcoal
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VehicleClass.entries.forEach { vc ->
                        val selected = selectedClass == vc
                        val multText = formatMultiplier(vehicleMultipliers[vc] ?: vehicleTypeMultiplier(vc))
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectVehicleClass(vc) },
                            leadingIcon = {
                                Icon(
                                    imageVector = vehicleClassIcon(vc),
                                    contentDescription = null,
                                    tint = if (selected) AppCharcoal else AppMutedGrey,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = AppStrings.vehicleClassLabel(vc),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (selected) AppBackgroundWhite else TaxiYellowContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) AppCharcoal else AppOutline
                                        )
                                    ) {
                                        Text(
                                            text = multText,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = AppCharcoal,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            },
                            colors = chipColors,
                            border = appFilterChipBorder(selected),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fare_calc_vehicle_${vc.name.lowercase()}")
                        )
                    }
                }
            }

            // Live Calculation Breakdown Footer
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TaxiYellowContainer,
                border = BorderStroke(1.dp, TaxiYellow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.fare_calc_rate_per_km,
                                formatPkr(estimate.perKmRatePkr)
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("fare_calc_rate_per_km")
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = TaxiYellowDeep,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    R.string.fare_calc_drive_time,
                                    String.format(Locale.US, "%.1f", estimate.estimatedHours)
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Transparent Distance × Base Rate × Vehicle Multiplier formula pill
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AppBackgroundWhite,
                        border = BorderStroke(1.dp, AppOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.fare_calc_multiplier_formula,
                                    formatPkr(estimate.basePerKmRatePkr),
                                    estimate.distanceKm,
                                    formatMultiplier(estimate.vehicleMultiplier)
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = AppCharcoal,
                                modifier = Modifier.testTag("fare_calc_multiplier_formula")
                            )
                            Text(
                                text = stringResource(
                                    R.string.fare_calc_multiplier_badge,
                                    formatMultiplier(estimate.vehicleMultiplier)
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = TaxiYellowDeep
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.fare_calc_estimated_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = AppCharcoal
                        )
                        Text(
                            text = stringResource(
                                R.string.fare_calc_estimated_total_value,
                                formatPkr(estimate.estimatedFarePkr)
                            ),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AppCharcoal,
                            modifier = Modifier.testTag("fare_calc_estimated_fare")
                        )
                    }
                }
            }
        }
    }
}
