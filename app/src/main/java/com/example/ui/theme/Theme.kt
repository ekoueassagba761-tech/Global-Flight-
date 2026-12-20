package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.TextSizePreset

private val DarkRadarColorScheme = darkColorScheme(
    primary = SkyCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = RadarCardElevated,
    onPrimaryContainer = SkyCyan,
    secondary = RadarSweepCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = RadarCard,
    onSecondaryContainer = RadarSweepCyan,
    tertiary = AmberAltitude,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = IceText,
    surface = RadarSurface,
    onSurface = IceText,
    surfaceVariant = RadarCard,
    onSurfaceVariant = SlateMuted,
    outline = RadarBorder,
    outlineVariant = Color(0xFF223654),
    error = SquawkRed,
    onError = Color.White
)

private val LightRadarColorScheme = lightColorScheme(
    primary = SkyCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EEFF),
    onPrimaryContainer = Color(0xFF034B72),
    secondary = Color(0xFF0E7490),
    onSecondary = Color.White,
    secondaryContainer = DaylightCard,
    onSecondaryContainer = Color(0xFF0E7490),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = DaylightSkyBg,
    onBackground = DaylightText,
    surface = DaylightSurface,
    onSurface = DaylightText,
    surfaceVariant = DaylightCard,
    onSurfaceVariant = DaylightMuted,
    outline = DaylightBorder,
    outlineVariant = Color(0xFFCBD5E1),
    error = SquawkRed,
    onError = Color.White
)

val RadarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GlobalFlightTheme(
    darkTheme: Boolean = true,
    textSizePreset: TextSizePreset = TextSizePreset.LARGE,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkRadarColorScheme else LightRadarColorScheme
    val scale = textSizePreset.scaleMultiplier
    val appTypography = remember(scale) { createAppTypography(scale) }
    val telemetryTypography = remember(scale) { createTelemetryTypography(scale) }

    CompositionLocalProvider(
        LocalAppTextScale provides scale,
        LocalTelemetryTypography provides telemetryTypography
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = appTypography,
            shapes = RadarShapes,
            content = content
        )
    }
}
