package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.TextSizePreset

// Bundled fonts are static Regular (.ttf) files; mapping only FontWeight.Normal lets
// Compose's FontSynthesis.All generate true heavier strokes for Medium/SemiBold/Bold
// instead of clamping all weights to thin 400 strokes.
val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal)
)

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal)
)

private val CrispLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

@Immutable
data class TelemetryTypography(
    val large: TextStyle,
    val medium: TextStyle,
    val small: TextStyle,
    val radarCallsign: TextStyle,
    val radarSub: TextStyle,
    val radarMicro: TextStyle,
    val vsdAxis: TextStyle
)

fun createTelemetryTypography(scale: Float = TextSizePreset.LARGE.scaleMultiplier): TelemetryTypography {
    val s = scale.coerceIn(0.95f, 1.45f)
    return TelemetryTypography(
        large = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (20.5f * s).sp,
            lineHeight = (27f * s).sp,
            letterSpacing = 0.25.sp,
            fontFeatureSettings = "tnum",
            lineHeightStyle = CrispLineHeightStyle
        ),
        medium = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14.5f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = 0.2.sp,
            fontFeatureSettings = "tnum",
            lineHeightStyle = CrispLineHeightStyle
        ),
        small = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (12.2f * s).sp,
            lineHeight = (16.5f * s).sp,
            letterSpacing = 0.25.sp,
            fontFeatureSettings = "tnum",
            lineHeightStyle = CrispLineHeightStyle
        ),
        radarCallsign = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (11.8f * s).sp,
            lineHeight = (14.5f * s).sp,
            letterSpacing = 0.3.sp,
            fontFeatureSettings = "tnum",
            lineHeightStyle = CrispLineHeightStyle
        ),
        radarSub = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (10.5f * s).sp,
            lineHeight = (13.2f * s).sp,
            letterSpacing = 0.2.sp,
            fontFeatureSettings = "tnum",
            lineHeightStyle = CrispLineHeightStyle
        ),
        radarMicro = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (11.0f * s).sp,
            lineHeight = (14f * s).sp,
            letterSpacing = 0.25.sp,
            fontFeatureSettings = "tnum",
            lineHeightStyle = CrispLineHeightStyle
        ),
        vsdAxis = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (10.5f * s).sp,
            lineHeight = (13.5f * s).sp,
            letterSpacing = 0.2.sp,
            fontFeatureSettings = "tnum",
            lineHeightStyle = CrispLineHeightStyle
        )
    )
}

fun createAppTypography(scale: Float = TextSizePreset.LARGE.scaleMultiplier): Typography {
    val s = scale.coerceIn(0.95f, 1.45f)
    return Typography(
        displaySmall = TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * s).sp,
            lineHeight = (35f * s).sp,
            letterSpacing = (-0.2).sp,
            lineHeightStyle = CrispLineHeightStyle
        ),
        headlineSmall = TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (22f * s).sp,
            lineHeight = (29f * s).sp,
            letterSpacing = 0.sp,
            lineHeightStyle = CrispLineHeightStyle
        ),
        titleLarge = TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (19f * s).sp,
            lineHeight = (25f * s).sp,
            letterSpacing = 0.sp,
            lineHeightStyle = CrispLineHeightStyle
        ),
        titleMedium = TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (17f * s).sp,
            lineHeight = (23f * s).sp,
            letterSpacing = 0.1.sp,
            lineHeightStyle = CrispLineHeightStyle
        ),
        titleSmall = TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15f * s).sp,
            lineHeight = (20.5f * s).sp,
            letterSpacing = 0.1.sp,
            lineHeightStyle = CrispLineHeightStyle
        ),
        bodyLarge = TextStyle(
            fontFamily = InterFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15.5f * s).sp,
            lineHeight = (22.5f * s).sp,
            letterSpacing = 0.15.sp,
            lineHeightStyle = CrispLineHeightStyle
        ),
        bodyMedium = TextStyle(
            fontFamily = InterFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (14.2f * s).sp,
            lineHeight = (20.5f * s).sp,
            letterSpacing = 0.15.sp,
            lineHeightStyle = CrispLineHeightStyle
        ),
        bodySmall = TextStyle(
            fontFamily = InterFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13.0f * s).sp,
            lineHeight = (18.5f * s).sp,
            letterSpacing = 0.2.sp,
            lineHeightStyle = CrispLineHeightStyle
        ),
        labelLarge = TextStyle(
            fontFamily = InterFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14.0f * s).sp,
            lineHeight = (19f * s).sp,
            letterSpacing = 0.15.sp,
            lineHeightStyle = CrispLineHeightStyle
        ),
        labelMedium = TextStyle(
            fontFamily = InterFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (12.5f * s).sp,
            lineHeight = (17f * s).sp,
            letterSpacing = 0.25.sp,
            lineHeightStyle = CrispLineHeightStyle
        ),
        labelSmall = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (11.5f * s).sp,
            lineHeight = (15.5f * s).sp,
            letterSpacing = 0.25.sp,
            fontFeatureSettings = "tnum",
            lineHeightStyle = CrispLineHeightStyle
        )
    )
}

private val DefaultTelemetryTypography = createTelemetryTypography(TextSizePreset.LARGE.scaleMultiplier)

val TelemetryMonoLarge: TextStyle = DefaultTelemetryTypography.large
val TelemetryMonoMedium: TextStyle = DefaultTelemetryTypography.medium
val TelemetryMonoSmall: TextStyle = DefaultTelemetryTypography.small

val Typography: Typography = createAppTypography(TextSizePreset.LARGE.scaleMultiplier)

val LocalAppTextScale = staticCompositionLocalOf { TextSizePreset.LARGE.scaleMultiplier }
val LocalTelemetryTypography = staticCompositionLocalOf { DefaultTelemetryTypography }

@Composable
@ReadOnlyComposable
fun telemetryMonoLarge(): TextStyle = LocalTelemetryTypography.current.large

@Composable
@ReadOnlyComposable
fun telemetryMonoMedium(): TextStyle = LocalTelemetryTypography.current.medium

@Composable
@ReadOnlyComposable
fun telemetryMonoSmall(): TextStyle = LocalTelemetryTypography.current.small

@Composable
@ReadOnlyComposable
fun radarTelemetryTypography(): TelemetryTypography = LocalTelemetryTypography.current

