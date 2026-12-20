package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.PermDeviceInformation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.UserPreferences
import com.example.data.model.EffectiveAccessPolicy
import com.example.data.model.TextSizePreset
import com.example.data.model.UnitSystem
import com.example.ui.FlightTrackerUiState
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.IndigoHighAlt
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.telemetryMonoLarge
import com.example.ui.theme.telemetryMonoMedium
import com.google.firebase.auth.FirebaseUser
import kotlin.math.roundToInt

@Composable
fun AirspaceStatsScreen(
    uiState: FlightTrackerUiState,
    preferences: UserPreferences,
    currentUser: FirebaseUser? = null,
    onOpenProfile: () -> Unit = {},
    isOwner: Boolean = false,
    onOpenOwnerConsole: () -> Unit = {},
    policy: EffectiveAccessPolicy = EffectiveAccessPolicy(isOwner = isOwner),
    onOpenProPlan: () -> Unit = {},
    onSetUnitSystem: (UnitSystem) -> Unit,
    onSetAutoRefresh: (Boolean) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetImmersiveFullscreen: (Boolean) -> Unit = {},
    onSetTextSizePreset: (TextSizePreset) -> Unit = {},
    onSignOutClick: () -> Unit = {},
    isSigningIn: Boolean = false,
    authErrorMessage: String? = null,
    onGoogleSignInClick: (Context) -> Unit = {},
    hardwareReadyCount: Int = 0,
    hardwareTotalCount: Int = 0,
    onOpenDevicePermissions: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val stats = uiState.stats
    val units = preferences.unitSystem

    val avgAltText = if (stats.avgAltitudeMeters > 0) {
        when (units) {
            UnitSystem.AVIATION -> "${(stats.avgAltitudeMeters * 3.28084).roundToInt()} ft"
            UnitSystem.METRIC -> "${stats.avgAltitudeMeters.roundToInt()} m"
        }
    } else "---"

    val avgSpdText = if (stats.avgSpeedMps > 0) {
        when (units) {
            UnitSystem.AVIATION -> "${(stats.avgSpeedMps * 1.94384).roundToInt()} kt"
            UnitSystem.METRIC -> "${(stats.avgSpeedMps * 3.6).roundToInt()} km/h"
        }
    } else "---"

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Banner
            item(key = "hero_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .clip(MaterialTheme.shapes.large)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_airspace_hero),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0xDD070B14))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.analytics_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = uiState.sourceSummary.ifBlank { stringResource(R.string.live_feed) },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SkyCyan
                        )
                    }
                }
            }

            // Pilot / Spotter Profile Quick Card
            item(key = "user_profile_card") {
                Card(
                    onClick = onOpenProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("analytics_profile_card"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (currentUser != null) EmeraldAirborne.copy(alpha = 0.55f)
                        else SkyCyan.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val photoUrl = currentUser?.photoUrl?.toString()
                            if (!photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = photoUrl,
                                    contentDescription = stringResource(R.string.cd_open_profile),
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = stringResource(R.string.cd_open_profile),
                                    tint = if (currentUser != null) EmeraldAirborne else SkyCyan,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentUser?.displayName?.ifBlank { null }
                                        ?: stringResource(R.string.profile_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = currentUser?.email?.ifBlank { null }
                                        ?: stringResource(R.string.profile_card_signed_out_cta),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (currentUser == null) {
                            if (!authErrorMessage.isNullOrBlank()) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                                    )
                                ) {
                                    Text(
                                        text = authErrorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            GoogleSignInButton(
                                onClick = { onGoogleSignInClick(context) },
                                isLoading = isSigningIn,
                                testTag = "analytics_google_sign_in_button"
                            )
                        }
                    }
                }
            }

            if (isOwner) {
                item(key = "analytics_owner_console") {
                    Card(
                        onClick = onOpenOwnerConsole,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analytics_owner_console_card"),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = AmberAltitude.copy(alpha = 0.14f)
                        ),
                        border = BorderStroke(1.dp, AmberAltitude.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = AmberAltitude,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.owner_console_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.owner_open_console_button),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AmberAltitude
                            )
                        }
                    }
                }
            }

            if (policy.showProPlanEntry) {
                item(key = "analytics_pro_plan_entry") {
                    ProPlanSummaryEntryCard(
                        policy = policy,
                        onClick = onOpenProPlan,
                        testTag = "analytics_pro_plan_card"
                    )
                }
            }

            item(key = "analytics_device_permissions_entry") {
                Card(
                    onClick = onOpenDevicePermissions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("analytics_device_permissions_card"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                    ),
                    border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PermDeviceInformation,
                            contentDescription = null,
                            tint = SkyCyan,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.device_permissions_entry_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (hardwareTotalCount > 0) {
                                    stringResource(
                                        R.string.device_permissions_summary_count,
                                        hardwareReadyCount,
                                        hardwareTotalCount
                                    )
                                } else {
                                    stringResource(R.string.device_permissions_entry_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = SkyCyan
                        )
                    }
                }
            }

            // 2x2 KPI Grid
            item(key = "kpi_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatKpiCard(
                            icon = Icons.Default.FlightTakeoff,
                            label = stringResource(R.string.analytics_airborne),
                            value = "${stats.airborneCount}",
                            accent = EmeraldAirborne,
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiCard(
                            icon = Icons.Default.FlightLand,
                            label = stringResource(R.string.analytics_grounded),
                            value = "${stats.groundedCount}",
                            accent = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatKpiCard(
                            icon = Icons.Default.Height,
                            label = stringResource(R.string.analytics_avg_alt),
                            value = avgAltText,
                            accent = SkyCyan,
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiCard(
                            icon = Icons.Default.Speed,
                            label = stringResource(R.string.analytics_avg_speed),
                            value = avgSpdText,
                            accent = AmberAltitude,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Altitude Distribution Chart (Canvas)
            if (stats.altitudeBands.isNotEmpty()) {
                item(key = "altitude_chart") {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.analytics_altitude_bands),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            val maxCount = (stats.altitudeBands.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                            val barColors = listOf(
                                Color(0xFF64748B),
                                EmeraldAirborne,
                                SkyCyan,
                                IndigoHighAlt,
                                AmberAltitude
                            )

                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                            ) {
                                val count = stats.altitudeBands.size
                                val slotWidth = size.width / count
                                val barWidth = slotWidth * 0.54f
                                stats.altitudeBands.forEachIndexed { idx, (_, value) ->
                                    val ratio = value.toFloat() / maxCount.toFloat()
                                    val barHeight = (size.height * 0.88f * ratio).coerceAtLeast(6f)
                                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                                    val y = size.height - barHeight
                                    drawRoundRect(
                                        color = barColors[idx % barColors.size],
                                        topLeft = Offset(x, y),
                                        size = Size(barWidth, barHeight),
                                        cornerRadius = CornerRadius(12f, 12f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(modifier = Modifier.fillMaxWidth()) {
                                stats.altitudeBands.forEach { (label, count) ->
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "$count",
                                            style = telemetryMonoMedium(),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Active Registry Countries
            if (stats.topCountries.isNotEmpty()) {
                item(key = "top_countries") {
                    val maxCountry = (stats.topCountries.firstOrNull()?.second ?: 1).coerceAtLeast(1)
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.analytics_top_countries),
                                style = MaterialTheme.typography.titleMedium
                            )
                            stats.topCountries.forEach { (country, count) ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(country, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = "$count",
                                            style = telemetryMonoMedium(),
                                            color = SkyCyan
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { count.toFloat() / maxCountry.toFloat() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(99.dp)),
                                        color = SkyCyan,
                                        trackColor = MaterialTheme.colorScheme.outlineVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Radar Preferences
            item(key = "settings_card") {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleMedium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = units == UnitSystem.AVIATION,
                                onClick = { onSetUnitSystem(UnitSystem.AVIATION) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("unit_aviation_chip"),
                                label = { Text("kt / ft / fpm") }
                            )
                            FilterChip(
                                selected = units == UnitSystem.METRIC,
                                onClick = { onSetUnitSystem(UnitSystem.METRIC) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("unit_metric_chip"),
                                label = { Text("km/h / m / m/s") }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.settings_text_size),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = stringResource(R.string.settings_text_size_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextSizePreset.entries.forEach { preset ->
                                    val labelRes = when (preset) {
                                        TextSizePreset.STANDARD -> R.string.settings_text_size_standard
                                        TextSizePreset.LARGE -> R.string.settings_text_size_large
                                        TextSizePreset.EXTRA_LARGE -> R.string.settings_text_size_extra_large
                                    }
                                    FilterChip(
                                        selected = preferences.textSizePreset == preset,
                                        onClick = { onSetTextSizePreset(preset) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("text_size_chip_${preset.name.lowercase()}"),
                                        label = {
                                            Text(
                                                text = stringResource(labelRes),
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_auto_refresh),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Switch(
                                checked = preferences.autoRefreshEnabled,
                                onCheckedChange = onSetAutoRefresh,
                                modifier = Modifier.testTag("auto_refresh_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_dark_radar),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Switch(
                                checked = preferences.darkThemeEnabled,
                                onCheckedChange = onSetDarkTheme,
                                modifier = Modifier.testTag("dark_theme_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_immersive_fullscreen),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = stringResource(R.string.settings_immersive_fullscreen_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.immersiveFullscreenEnabled,
                                onCheckedChange = onSetImmersiveFullscreen,
                                modifier = Modifier.testTag("immersive_fullscreen_switch")
                            )
                        }

                        if (currentUser != null) {
                            OutlinedButton(
                                onClick = onSignOutClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .testTag("analytics_logout_button"),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = stringResource(R.string.logout_button_label),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = telemetryMonoLarge(),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
