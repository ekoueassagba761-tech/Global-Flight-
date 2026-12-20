package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.google.firebase.auth.FirebaseUser
import com.example.data.model.AircraftPhotoLookupState
import com.example.data.model.AirspaceHub
import com.example.data.model.FlightRouteItinerary
import com.example.data.model.FlightState
import com.example.data.model.GreatCircleMath
import com.example.data.model.RadarFilterCriteria
import com.example.data.model.RadarStatusFilter
import com.example.data.model.UnitSystem
import com.example.data.repository.AircraftPhotoRepository
import com.example.ui.FlightTrackerUiState
import com.example.ui.components.AircraftPhotoThumbnail
import com.example.ui.components.FlightPhaseBadge
import com.example.ui.components.RegionalRadarControlsStrip
import com.example.ui.components.RegionalVerticalProfileCard
import com.example.ui.components.WorldRadarCanvas
import com.example.ui.components.flightMarkerColor
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.IndigoHighAlt
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.telemetryMonoLarge
import com.example.ui.theme.telemetryMonoMedium
import com.example.ui.theme.telemetryMonoSmall
import kotlin.math.roundToInt

@Composable
fun RadarScreen(
    uiState: FlightTrackerUiState,
    unitSystem: UnitSystem,
    pinnedIds: Set<String>,
    darkTheme: Boolean,
    onSelectHub: (AirspaceHub, Double?, Double?) -> Unit,
    onSelectFlight: (FlightState) -> Unit,
    onClearSelection: () -> Unit,
    onInspectSelectedFlight: () -> Unit,
    onTogglePin: (FlightState) -> Unit,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenFilters: () -> Unit = {},
    onOpenRadio: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    currentUser: FirebaseUser? = null,
    onResetFilters: () -> Unit = {},
    onDismissWarning: () -> Unit = {},
    onSelectEmergencyFlight: (FlightState) -> Unit = onSelectFlight,
    onToggleWeather: () -> Unit = {},
    showRadioSignals: Boolean = true,
    showRestrictedHubs: Boolean = true,
    showWeatherOverlay: Boolean = true,
    isOwnerActive: Boolean = false,
    showProUpgradeChip: Boolean = false,
    onOpenProPlan: () -> Unit = {},
    autoRefreshEnabled: Boolean = true,
    onSelectRegionalRangeNm: (Int) -> Unit = {},
    onToggleRadarVectors: () -> Unit = {},
    onToggleVerticalProfile: () -> Unit = {},
    onRecordLocationPermissionAttempt: () -> Unit = {},
    onFetchLiveGps: ((Double, Double) -> Unit) -> Unit = {},
    onPinHapticFeedback: () -> Unit = {},
    aircraftPhotos: Map<String, AircraftPhotoLookupState> = emptyMap(),
    onRequestAircraftPhoto: (FlightState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val triggerNearbyWithRealGps: () -> Unit = {
        val lastKnown = getLastKnownCoarseLocation(context)
        if (lastKnown != null) {
            onSelectHub(AirspaceHub.NEARBY, lastKnown.first, lastKnown.second)
        }
        onFetchLiveGps { lat, lon ->
            onSelectHub(AirspaceHub.NEARBY, lat, lon)
        }
        if (lastKnown == null) {
            onSelectHub(AirspaceHub.NEARBY, null, null)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        onRecordLocationPermissionAttempt()
        if (grants.values.any { it }) {
            triggerNearbyWithRealGps()
        } else {
            onSelectHub(AirspaceHub.NEARBY, null, null)
        }
    }

    val anchorLat = if (uiState.selectedHub == AirspaceHub.NEARBY) {
        uiState.customNearbyLat ?: uiState.selectedHub.centerLat
    } else {
        uiState.selectedHub.centerLat
    }
    val anchorLon = if (uiState.selectedHub == AirspaceHub.NEARBY) {
        uiState.customNearbyLon ?: uiState.selectedHub.centerLon
    } else {
        uiState.selectedHub.centerLon
    }

    val isRegionalMode = uiState.selectedHub != AirspaceHub.GLOBAL &&
        uiState.selectedHub != AirspaceHub.MILITARY &&
        uiState.selectedHub != AirspaceHub.EMERGENCY
    val selectedTarget = uiState.selectedFlight
    val showTargetHud = selectedTarget != null && !uiState.showDetailSheet
    val showVsdPanel = !showTargetHud && uiState.showVerticalProfile && uiState.flights.isNotEmpty() && !uiState.isLoading

    Box(modifier = modifier.fillMaxSize()) {
        WorldRadarCanvas(
            flights = uiState.radarFlights,
            selectedFlight = selectedTarget,
            selectedRoute = uiState.selectedRoute,
            selectedHub = uiState.selectedHub,
            radarAnchorLat = anchorLat,
            radarAnchorLon = anchorLon,
            unitSystem = unitSystem,
            pinnedIds = pinnedIds,
            focusTarget = uiState.radarFocusTarget,
            darkTheme = darkTheme,
            hasHudOverlay = showTargetHud,
            showWeatherOverlay = uiState.showWeatherOverlay && showWeatherOverlay,
            regionalRangeNm = uiState.regionalRangeNm,
            showAltitudeVectors = uiState.showRadarVectors,
            showSpeedVectors = uiState.showRadarVectors,
            lastUpdatedMs = uiState.lastUpdatedMs,
            liveMotionEnabled = autoRefreshEnabled,
            bottomControlsExtraPaddingDp = if (showVsdPanel) 192 else 0,
            onSelectFlight = onSelectFlight,
            onClearSelection = onClearSelection,
            onResetView = {
                onSelectHub(uiState.selectedHub, uiState.customNearbyLat, uiState.customNearbyLon)
            }
        )

        // Top Floating Telemetry & Hub Selector HUD
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(top = 10.dp)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                tonalElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (uiState.errorMessage == null) EmeraldAirborne else SquawkRed)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.live_feed),
                                style = telemetryMonoSmall(),
                                color = SkyCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (uiState.radarFilter.isActive) {
                                    "${uiState.radarFlights.size}/${uiState.flights.size} tracked"
                                } else {
                                    stringResource(R.string.flights_tracked, uiState.flights.size)
                                },
                                style = telemetryMonoMedium(),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (uiState.sourceSummary.isNotBlank()) {
                            Text(
                                text = "${uiState.sourceSummary} • ${uiState.countdownSec}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenFilters,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("radar_filter_button")
                    ) {
                        val filterCount = uiState.radarFilter.activeFilterCount
                        if (filterCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(containerColor = SkyCyan) {
                                        Text(filterCount.toString())
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = stringResource(R.string.cd_filter_radar),
                                    tint = SkyCyan
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = stringResource(R.string.cd_filter_radar),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (showRadioSignals) {
                        IconButton(
                            onClick = onOpenRadio,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("radar_radio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Radio,
                                contentDescription = stringResource(R.string.cd_open_radio_hub),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (showWeatherOverlay) {
                        IconButton(
                            onClick = onToggleWeather,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("radar_weather_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cloud,
                                contentDescription = stringResource(R.string.cd_toggle_weather),
                                tint = if (uiState.showWeatherOverlay) SkyCyan else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("radar_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.search_live_api),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("radar_refresh_button")
                    ) {
                        if (uiState.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = SkyCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.refresh_now),
                                tint = SkyCyan
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Horizontal Airspace Hub Selector + Profile Quick Entry
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenProfile,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("radar_profile_button"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    border = BorderStroke(
                        if (isOwnerActive) 1.5.dp else 1.dp,
                        when {
                            isOwnerActive -> AmberAltitude
                            currentUser != null -> EmeraldAirborne.copy(alpha = 0.8f)
                            else -> SkyCyan.copy(alpha = 0.65f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val photoUrl = currentUser?.photoUrl?.toString()
                        if (!photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = stringResource(R.string.cd_open_profile),
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = stringResource(R.string.cd_open_profile),
                                tint = when {
                                    isOwnerActive -> AmberAltitude
                                    currentUser != null -> EmeraldAirborne
                                    else -> SkyCyan
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = currentUser?.displayName?.split(" ")?.firstOrNull()
                                ?: stringResource(R.string.nav_profile),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (showProUpgradeChip) {
                    Surface(
                        onClick = onOpenProPlan,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("radar_pro_button"),
                        shape = CircleShape,
                        color = AmberAltitude.copy(alpha = 0.16f),
                        border = BorderStroke(1.2.dp, AmberAltitude.copy(alpha = 0.75f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = stringResource(R.string.pro_plan_title),
                                tint = AmberAltitude,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.pro_radar_chip_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = AmberAltitude,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                val visibleHubs = if (showRestrictedHubs) {
                    AirspaceHub.entries
                } else {
                    AirspaceHub.entries.filter {
                        it != AirspaceHub.MILITARY && it != AirspaceHub.EMERGENCY
                    }
                }

                visibleHubs.forEach { hub ->
                    val selected = uiState.selectedHub == hub
                    val label = stringResource(hubLabelRes(hub))
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (hub == AirspaceHub.NEARBY) {
                                val hasFine = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                val hasCoarse = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasFine || hasCoarse) {
                                    triggerNearbyWithRealGps()
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            } else {
                                onSelectHub(hub, null, null)
                            }
                        },
                        modifier = Modifier.testTag("hub_chip_${hub.id}"),
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        leadingIcon = when (hub) {
                            AirspaceHub.GLOBAL -> {
                                { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            }
                            AirspaceHub.MILITARY -> {
                                { Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            }
                            AirspaceHub.EMERGENCY -> {
                                { Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            }
                            AirspaceHub.NEARBY -> {
                                { Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            }
                            else -> null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Regional Range Rings + Altitude/Speed Vectors & Vertical Profile Strip
            RegionalRadarControlsStrip(
                isRegionalMode = isRegionalMode,
                regionalRangeNm = uiState.regionalRangeNm,
                unitSystem = unitSystem,
                showVectors = uiState.showRadarVectors,
                showVerticalProfile = uiState.showVerticalProfile,
                onSelectRangeNm = onSelectRegionalRangeNm,
                onToggleVectors = onToggleRadarVectors,
                onToggleVerticalProfile = onToggleVerticalProfile
            )

            // Active Radar Filter Summary Pill
            AnimatedVisibility(
                visible = uiState.radarFilter.isActive
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clickable(onClick = onOpenFilters)
                        .testTag("radar_active_filter_pill"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = SkyCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = buildFilterSummaryText(uiState.radarFilter, unitSystem),
                            style = telemetryMonoSmall(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onResetFilters,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("radar_clear_filters_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.radar_filter_reset),
                                tint = SkyCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Active Emergency Squawk Alert Banner
            AnimatedVisibility(
                visible = showRestrictedHubs && uiState.emergencyFlights.isNotEmpty()
            ) {
                val primaryEmergency = uiState.emergencyFlights.firstOrNull()
                if (primaryEmergency != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .clickable { onSelectEmergencyFlight(primaryEmergency) }
                            .testTag("radar_emergency_banner"),
                        shape = MaterialTheme.shapes.medium,
                        color = SquawkRed.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                        tonalElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(
                                        R.string.emergency_alert_banner,
                                        uiState.emergencyFlights.size
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${primaryEmergency.displayCallsign} • Squawk ${primaryEmergency.squawk ?: "7700"} • ${stringResource(R.string.emergency_alert_tap)}",
                                    style = telemetryMonoSmall(),
                                    color = Color.White.copy(alpha = 0.94f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Non-blocking Refresh / Rate-limit Warning Banner when cached points are visible
            AnimatedVisibility(
                visible = uiState.warningMessage != null && uiState.flights.isNotEmpty()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("radar_warning_banner"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, AmberAltitude.copy(alpha = 0.8f)),
                    tonalElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = AmberAltitude,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.warningMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("warning_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.retry),
                                tint = SkyCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDismissWarning,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("warning_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Regional Vertical Situation Display (Altitude Vectors & Real-Time Ground Speed Profile)
        AnimatedVisibility(
            visible = showVsdPanel,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 14.dp, end = 14.dp, bottom = 52.dp)
        ) {
            RegionalVerticalProfileCard(
                flights = uiState.radarFlights,
                selectedFlight = selectedTarget,
                anchorLat = anchorLat,
                anchorLon = anchorLon,
                regionalRangeNm = uiState.regionalRangeNm,
                unitSystem = unitSystem,
                lastUpdatedMs = uiState.lastUpdatedMs,
                liveMotionEnabled = autoRefreshEnabled,
                darkTheme = darkTheme,
                onSelectFlight = onSelectFlight,
                onDismiss = onToggleVerticalProfile
            )
        }

        // Altitude Legend Pill (Bottom-Left, visible when no target HUD card is docked)
        AnimatedVisibility(
            visible = !showTargetHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = EmeraldAirborne, label = "<10k")
                    LegendDot(color = SkyCyan, label = "10-28k")
                    LegendDot(color = IndigoHighAlt, label = "28k+")
                    if (showRestrictedHubs) {
                        LegendDot(color = AmberAltitude, label = "MIL")
                        LegendDot(color = SquawkRed, label = "7700")
                    }
                }
            }
        }

        // Live Selected Target Telemetry HUD Card (Bottom-Center, non-blocking)
        AnimatedVisibility(
            visible = showTargetHud,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            selectedTarget?.let { flight ->
                val photoKey = AircraftPhotoRepository.normalizeIcaoKey(flight.icao24)
                RadarTargetHudCard(
                    flight = flight,
                    photoState = aircraftPhotos[photoKey],
                    onRequestPhoto = { onRequestAircraftPhoto(flight) },
                    selectedRoute = uiState.selectedRoute,
                    isResolvingRoute = uiState.isResolvingRoute,
                    unitSystem = unitSystem,
                    radarAnchorLat = anchorLat,
                    radarAnchorLon = anchorLon,
                    isPinned = pinnedIds.contains(flight.icao24.lowercase()),
                    onInspect = onInspectSelectedFlight,
                    onTogglePin = {
                        onPinHapticFeedback()
                        onTogglePin(flight)
                    },
                    onDismiss = onClearSelection
                )
            }
        }

        // Initial Loading Overlay
        AnimatedVisibility(
            visible = uiState.isLoading,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = SkyCyan)
                    Text(
                        text = stringResource(R.string.loading_airspace),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        // Error Retry Banner (only if no flights cached in viewport)
        AnimatedVisibility(
            visible = !uiState.isLoading && uiState.errorMessage != null && uiState.flights.isEmpty(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, SquawkRed.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Flight,
                        contentDescription = null,
                        tint = SquawkRed,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = stringResource(R.string.error_network_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onRefresh,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                        modifier = Modifier.testTag("radar_retry_button")
                    ) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
        }

        // Empty Filtered Radar Card (when live flights exist, but active filters hide all of them)
        AnimatedVisibility(
            visible = !uiState.isLoading &&
                uiState.flights.isNotEmpty() &&
                uiState.radarFlights.isEmpty() &&
                uiState.radarFilter.isActive,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.6f)),
                modifier = Modifier.testTag("radar_filter_empty_card")
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = SkyCyan,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = stringResource(R.string.radar_filter_empty_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenFilters,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("radar_adjust_filters_empty_button")
                        ) {
                            Text(stringResource(R.string.cd_filter_radar))
                        }
                        Button(
                            onClick = onResetFilters,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("radar_reset_filters_empty_button")
                        ) {
                            Text(stringResource(R.string.radar_filter_reset))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarTargetHudCard(
    flight: FlightState,
    photoState: AircraftPhotoLookupState?,
    onRequestPhoto: () -> Unit,
    selectedRoute: FlightRouteItinerary?,
    isResolvingRoute: Boolean,
    unitSystem: UnitSystem,
    radarAnchorLat: Double,
    radarAnchorLon: Double,
    isPinned: Boolean,
    onInspect: () -> Unit,
    onTogglePin: () -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(flight.icao24, flight.registration) {
        onRequestPhoto()
    }

    val accent = flightMarkerColor(flight)
    val distNm = flight.distanceNmTo(radarAnchorLat, radarAnchorLon)
    val bearing = flight.bearingDegFrom(radarAnchorLat, radarAnchorLon)
    val rangeText = if (unitSystem == UnitSystem.AVIATION) {
        "${distNm.roundToInt()} NM • ${bearing}°"
    } else {
        "${(distNm * 1.852).roundToInt()} km • ${bearing}°"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 580.dp)
            .clickable(onClick = onInspect)
            .testTag("radar_target_hud_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)),
        tonalElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AircraftPhotoThumbnail(
                    flight = flight,
                    photoState = photoState,
                    modifier = Modifier
                        .size(width = 76.dp, height = 54.dp)
                        .testTag("hud_aircraft_photo")
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = flight.displayCallsign,
                            style = telemetryMonoLarge(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        FlightPhaseBadge(phase = flight.flightPhase)
                    }
                    Text(
                        text = buildString {
                            append(flight.aircraftModelName ?: flight.aircraftTypeCode ?: flight.originCountry)
                            flight.registration?.let { append(" • $it") }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (photoState is AircraftPhotoLookupState.Loaded) {
                        Text(
                            text = stringResource(
                                R.string.aircraft_photo_credit,
                                photoState.photo.photographer,
                                photoState.photo.sourceName
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selectedRoute != null && selectedRoute.hasResolvedEndpoints) {
                        val orig = selectedRoute.origin?.displayCode ?: "---"
                        val dest = selectedRoute.destination?.displayCode ?: "---"
                        val stopsTag = if (selectedRoute.stopovers.isNotEmpty()) {
                            " (${selectedRoute.stopovers.joinToString("→") { it.displayCode }})"
                        } else ""
                        val etaText = GreatCircleMath.formatEta(
                            selectedRoute.etaMinutes(flight.latitude, flight.longitude, flight.velocityMps)
                        )
                        Text(
                            text = "$orig$stopsTag → $dest • ETA $etaText",
                            style = telemetryMonoSmall(),
                            color = SkyCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (isResolvingRoute) {
                        Text(
                            text = stringResource(R.string.route_resolving_hint),
                            style = telemetryMonoSmall(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("hud_pin_button")
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = stringResource(
                            if (isPinned) R.string.action_unpin else R.string.action_pin
                        ),
                        tint = if (isPinned) SkyCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("hud_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_close)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudMetricCell(
                    label = stringResource(R.string.telemetry_altitude),
                    value = flight.formatAltitude(unitSystem)
                )
                HudMetricCell(
                    label = stringResource(R.string.radar_hud_vrate),
                    value = flight.formatVerticalRate(unitSystem)
                )
                HudMetricCell(
                    label = stringResource(R.string.telemetry_speed),
                    value = flight.formatSpeed(unitSystem)
                )
                HudMetricCell(
                    label = stringResource(R.string.radar_hud_range),
                    value = rangeText
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HDG ${flight.trueTrackDeg?.roundToInt() ?: "--"}° (${flight.compassDirection})",
                    style = telemetryMonoSmall(),
                    color = SkyCyan
                )
                FilledTonalButton(
                    onClick = onInspect,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hud_inspect_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInFull,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.radar_hud_inspect),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun HudMetricCell(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = telemetryMonoMedium(),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = telemetryMonoSmall(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun hubLabelRes(hub: AirspaceHub): Int = when (hub) {
    AirspaceHub.GLOBAL -> R.string.hub_global
    AirspaceHub.EUROPE -> R.string.hub_europe
    AirspaceHub.NORTH_AMERICA -> R.string.hub_north_america
    AirspaceHub.MIDDLE_EAST -> R.string.hub_middle_east
    AirspaceHub.ASIA_PACIFIC -> R.string.hub_asia_pacific
    AirspaceHub.AFRICA -> R.string.hub_africa
    AirspaceHub.MILITARY -> R.string.hub_military
    AirspaceHub.EMERGENCY -> R.string.hub_emergency
    AirspaceHub.NEARBY -> R.string.hub_nearby
}

private fun buildFilterSummaryText(
    criteria: RadarFilterCriteria,
    units: UnitSystem
): String {
    val parts = mutableListOf<String>()
    when (criteria.status) {
        RadarStatusFilter.AIRBORNE -> parts += "Airborne"
        RadarStatusFilter.LANDED -> parts += "Landed"
        RadarStatusFilter.ALL -> Unit
    }
    if (criteria.hasAltitudeFilter) {
        val altStr = if (units == UnitSystem.AVIATION) {
            val minL = "${criteria.minAltitudeFeet / 1000}k"
            val maxL = if (criteria.maxAltitudeFeet >= RadarFilterCriteria.MAX_ALTITUDE_FEET) "50k+" else "${criteria.maxAltitudeFeet / 1000}k"
            "$minL-$maxL ft"
        } else {
            val minM = (criteria.minAltitudeFeet * 0.3048).roundToInt()
            val maxM = (criteria.maxAltitudeFeet * 0.3048).roundToInt()
            "$minM-${maxM}m"
        }
        parts += altStr
    }
    if (criteria.hasSpeedFilter) {
        val spdStr = if (units == UnitSystem.AVIATION) {
            val maxL = if (criteria.maxSpeedKnots >= RadarFilterCriteria.MAX_SPEED_KNOTS) "700+" else "${criteria.maxSpeedKnots}"
            "${criteria.minSpeedKnots}-$maxL kt"
        } else {
            val minK = (criteria.minSpeedKnots * 1.852).roundToInt()
            val maxK = (criteria.maxSpeedKnots * 1.852).roundToInt()
            "$minK-$maxK km/h"
        }
        parts += spdStr
    }
    if (criteria.hasAirlineFilter) {
        parts += "Airline: ${criteria.sanitizedAirline}"
    }
    return parts.joinToString(" • ")
}

@SuppressLint("MissingPermission")
private fun getLastKnownCoarseLocation(context: Context): Pair<Double, Double>? {
    return runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        for (provider in providers) {
            val loc = lm.getLastKnownLocation(provider)
            if (loc != null) {
                return loc.latitude to loc.longitude
            }
        }
        null
    }.getOrNull()
}
