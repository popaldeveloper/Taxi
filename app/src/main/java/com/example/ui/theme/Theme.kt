package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TaxiYellowWhiteColorScheme = lightColorScheme(
    primary = TaxiYellow,
    onPrimary = AppCharcoal,
    primaryContainer = TaxiYellowContainer,
    onPrimaryContainer = OnTaxiYellowContainer,
    secondary = AppCharcoal,
    onSecondary = Color.White,
    secondaryContainer = AppSurfaceElevated,
    onSecondaryContainer = AppCharcoal,
    tertiary = StatusInfo,
    onTertiary = Color.White,
    tertiaryContainer = StatusInfoBg,
    onTertiaryContainer = Color(0xFF1E3A8A),
    background = AppBackgroundWhite,
    onBackground = AppCharcoal,
    surface = AppSurfaceLightGrey,
    onSurface = AppCharcoal,
    surfaceVariant = AppSurfaceVariant,
    onSurfaceVariant = AppMutedGrey,
    surfaceContainerLowest = AppBackgroundWhite,
    surfaceContainerLow = AppSurfaceLightGrey,
    surfaceContainer = AppSurfaceLightGrey,
    surfaceContainerHigh = AppSurfaceElevated,
    surfaceContainerHighest = AppSurfaceVariant,
    outline = AppOutline,
    outlineVariant = AppSurfaceVariant,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorBg,
    onErrorContainer = Color(0xFF7F1D1D)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun QuettaKarachiTaxiTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TaxiYellowWhiteColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
