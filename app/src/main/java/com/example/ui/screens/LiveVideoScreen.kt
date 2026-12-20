package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AirportCameraFeed
import com.example.data.model.CameraStreamStatus
import com.example.data.model.CameraViewZone
import com.example.data.model.FlightState
import com.example.data.model.LiveDirectoryStatusFilter
import com.example.data.model.LiveNavigationSection
import com.example.ui.LiveVideoUiState
import com.example.ui.components.CameraStatusChip
import com.example.ui.components.ConfigureStreamUrlDialog
import com.example.ui.components.ContentFreshnessChip
import com.example.ui.components.LiveCameraMapCanvas
import com.example.ui.components.LiveCameraPlayerCard
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TelemetryMonoMedium
import com.example.ui.theme.TelemetryMonoSmall

@Composable
fun LiveVideoScreen(
    uiState: LiveVideoUiState,
    isOnline: Boolean = true,
    darkTheme: Boolean = true,
    nearbyFlights: List<FlightState> = emptyList(),
    onSelectSection: (LiveNavigationSection) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectStatusFilter: (LiveDirectoryStatusFilter) -> Unit,
    onSelectZoneFilter: (CameraViewZone?) -> Unit = {},
    onToggleBandwidthSaver: () -> Unit = {},
    onSelectCamera: (AirportCameraFeed) -> Unit,
    onVerifySelected: () -> Unit,
    onRefreshDirectory: () -> Unit,
    onOpenConfigureDialog: () -> Unit,
    onDismissConfigureDialog: () -> Unit,
    onSaveCustomStreamUrl: (String) -> Unit,
    onClearCustomStreamUrl: () -> Unit,
    onNavigateToRadar: () -> Unit,
    onOpenRadio: () -> Unit = {},
    showRadioSignals: Boolean = true,
    allowCustomUrls: Boolean = true,
    onLocateAirportOnRadar: (AirportCameraFeed) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        val isWideLayout = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 12.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.live_video_header),
                        style = TelemetryMonoSmall,
                        color = SkyCyan,
                        fontWeight = FontWeight.Bold
                    )
                    val opCount = uiState.allCameras.count { it.status == CameraStreamStatus.OPERATIONAL }
                    Text(
                        text = "$opCount Operational • ${uiState.allCameras.size} Global Feeds",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onRefreshDirectory,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("live_refresh_directory_button")
                ) {
                    if (uiState.isLoadingDirectory) {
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

            Spacer(modifier = Modifier.height(8.dp))

            // GLOBAL LIVE Sub-Navigation (Airport Live, Takeoff Live, Landing Live, Camera Map, Flight Radar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiveNavigationSection.entries.forEach { section ->
                    val isRadarLink = section == LiveNavigationSection.FLIGHT_RADAR
                    val selected = !isRadarLink && uiState.activeSection == section
                    val labelRes = when (section) {
                        LiveNavigationSection.AIRPORT_LIVE -> R.string.live_nav_airport_live
                        LiveNavigationSection.TAKEOFF_LIVE -> R.string.live_nav_takeoff_live
                        LiveNavigationSection.LANDING_LIVE -> R.string.live_nav_landing_live
                        LiveNavigationSection.CAMERA_MAP -> R.string.live_nav_camera_map
                        LiveNavigationSection.FLIGHT_RADAR -> R.string.live_nav_flight_radar
                    }
                    val icon = when (section) {
                        LiveNavigationSection.AIRPORT_LIVE -> Icons.Default.LiveTv
                        LiveNavigationSection.TAKEOFF_LIVE -> Icons.Default.FlightTakeoff
                        LiveNavigationSection.LANDING_LIVE -> Icons.Default.FlightLand
                        LiveNavigationSection.CAMERA_MAP -> Icons.Default.Public
                        LiveNavigationSection.FLIGHT_RADAR -> Icons.Default.Radar
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (isRadarLink) {
                                onNavigateToRadar()
                            } else {
                                onSelectSection(section)
                            }
                        },
                        modifier = Modifier.testTag("live_nav_${section.name.lowercase()}"),
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }

                if (showRadioSignals) {
                    FilterChip(
                        selected = false,
                        onClick = onOpenRadio,
                        modifier = Modifier.testTag("live_nav_radio_atc"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Radio,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.live_nav_radio_atc)) }
                    )
                }
            }

            if (!uiState.directoryWarning.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, AmberAltitude.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = AmberAltitude,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = uiState.directoryWarning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (uiState.activeSection == LiveNavigationSection.CAMERA_MAP) {
                if (isWideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        LiveCameraMapCanvas(
                            cameras = uiState.filteredCameras,
                            selectedCamera = uiState.selectedCamera,
                            nearbyFlights = nearbyFlights,
                            darkTheme = darkTheme,
                            onSelectCamera = onSelectCamera,
                            onOpenSelectedVideo = { cam ->
                                onSelectCamera(cam)
                                onSelectSection(LiveNavigationSection.AIRPORT_LIVE)
                            },
                            onLocateOnRadar = onLocateAirportOnRadar,
                            modifier = Modifier
                                .weight(1.3f)
                                .fillMaxHeight()
                        )
                        Column(
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SelectedPlayerPane(
                                selectedCamera = uiState.selectedCamera,
                                isVerifying = uiState.isVerifyingCamera,
                                isOnline = isOnline,
                                bandwidthSaverEnabled = uiState.bandwidthSaverEnabled,
                                allowCustomUrls = allowCustomUrls,
                                onToggleBandwidthSaver = onToggleBandwidthSaver,
                                onVerifySelected = onVerifySelected,
                                onOpenConfigureDialog = onOpenConfigureDialog,
                                onLocateAirportOnRadar = onLocateAirportOnRadar
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        LiveCameraMapCanvas(
                            cameras = uiState.filteredCameras,
                            selectedCamera = uiState.selectedCamera,
                            nearbyFlights = nearbyFlights,
                            darkTheme = darkTheme,
                            onSelectCamera = onSelectCamera,
                            onOpenSelectedVideo = { cam ->
                                onSelectCamera(cam)
                                onSelectSection(LiveNavigationSection.AIRPORT_LIVE)
                            },
                            onLocateOnRadar = onLocateAirportOnRadar,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else if (isWideLayout) {
                // Expanded / Desktop / Tablet Side-by-Side Layout
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                    ) {
                        DirectorySearchAndFilters(
                            searchQuery = uiState.searchQuery,
                            statusFilter = uiState.statusFilter,
                            zoneFilter = uiState.zoneFilter,
                            showZoneChips = uiState.activeSection == LiveNavigationSection.AIRPORT_LIVE,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectStatusFilter = onSelectStatusFilter,
                            onSelectZoneFilter = onSelectZoneFilter
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CameraDirectoryList(
                            cameras = uiState.filteredCameras,
                            activeSection = uiState.activeSection,
                            selectedId = uiState.selectedCamera?.id,
                            onSelectCamera = onSelectCamera,
                            onOpenAirportDirectory = { onSelectSection(LiveNavigationSection.AIRPORT_LIVE) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectedPlayerPane(
                            selectedCamera = uiState.selectedCamera,
                            isVerifying = uiState.isVerifyingCamera,
                            isOnline = isOnline,
                            bandwidthSaverEnabled = uiState.bandwidthSaverEnabled,
                            allowCustomUrls = allowCustomUrls,
                            onToggleBandwidthSaver = onToggleBandwidthSaver,
                            onVerifySelected = onVerifySelected,
                            onOpenConfigureDialog = onOpenConfigureDialog,
                            onLocateAirportOnRadar = onLocateAirportOnRadar
                        )
                    }
                }
            } else {
                // Compact / Mobile Responsive Vertical Layout
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "selected_player_section") {
                        SelectedPlayerPane(
                            selectedCamera = uiState.selectedCamera,
                            isVerifying = uiState.isVerifyingCamera,
                            isOnline = isOnline,
                            bandwidthSaverEnabled = uiState.bandwidthSaverEnabled,
                            allowCustomUrls = allowCustomUrls,
                            onToggleBandwidthSaver = onToggleBandwidthSaver,
                            onVerifySelected = onVerifySelected,
                            onOpenConfigureDialog = onOpenConfigureDialog,
                            onLocateAirportOnRadar = onLocateAirportOnRadar
                        )
                    }

                    item(key = "directory_search_controls") {
                        DirectorySearchAndFilters(
                            searchQuery = uiState.searchQuery,
                            statusFilter = uiState.statusFilter,
                            zoneFilter = uiState.zoneFilter,
                            showZoneChips = uiState.activeSection == LiveNavigationSection.AIRPORT_LIVE,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectStatusFilter = onSelectStatusFilter,
                            onSelectZoneFilter = onSelectZoneFilter
                        )
                    }

                    if (uiState.filteredCameras.isEmpty()) {
                        item(key = "directory_empty_state") {
                            EmptyDirectoryCard(
                                isTakeoffSection = uiState.activeSection == LiveNavigationSection.TAKEOFF_LIVE,
                                onOpenAirportDirectory = {
                                    onSelectSection(LiveNavigationSection.AIRPORT_LIVE)
                                }
                            )
                        }
                    } else {
                        items(items = uiState.filteredCameras, key = { it.id }) { camera ->
                            AirportCameraDirectoryCard(
                                camera = camera,
                                isSelected = camera.id == uiState.selectedCamera?.id,
                                onClick = { onSelectCamera(camera) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showConfigureStreamDialog) {
        uiState.selectedCamera?.let { cam ->
            ConfigureStreamUrlDialog(
                camera = cam,
                errorText = uiState.configureError,
                onSave = onSaveCustomStreamUrl,
                onClearCustom = onClearCustomStreamUrl,
                onDismiss = onDismissConfigureDialog
            )
        }
    }
}

@Composable
private fun EmptyDirectoryCard(
    isTakeoffSection: Boolean,
    onOpenAirportDirectory: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(
                    if (isTakeoffSection) R.string.live_takeoff_empty_verified else R.string.live_directory_empty
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (isTakeoffSection) {
                Button(
                    onClick = onOpenAirportDirectory,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("live_takeoff_fallback_button")
                ) {
                    Text(stringResource(R.string.live_open_airport_directory))
                }
            }
        }
    }
}

@Composable
private fun SelectedPlayerPane(
    selectedCamera: AirportCameraFeed?,
    isVerifying: Boolean,
    isOnline: Boolean,
    bandwidthSaverEnabled: Boolean,
    allowCustomUrls: Boolean,
    onToggleBandwidthSaver: () -> Unit,
    onVerifySelected: () -> Unit,
    onOpenConfigureDialog: () -> Unit,
    onLocateAirportOnRadar: (AirportCameraFeed) -> Unit
) {
    if (selectedCamera == null) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LiveCameraPlayerCard(
            camera = selectedCamera,
            isVerifying = isVerifying,
            isOnline = isOnline,
            bandwidthSaverEnabled = bandwidthSaverEnabled,
            onToggleBandwidthSaver = onToggleBandwidthSaver,
            onVerifyOrRefresh = onVerifySelected,
            onOpenConfigureStream = onOpenConfigureDialog,
            allowCustomUrls = allowCustomUrls
        )
        OutlinedButton(
            onClick = { onLocateAirportOnRadar(selectedCamera) },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("live_locate_airport_radar_button")
        ) {
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("${stringResource(R.string.action_center_radar)} (${selectedCamera.iataCode.ifBlank { selectedCamera.icaoCode }})")
        }
    }
}

@Composable
private fun DirectorySearchAndFilters(
    searchQuery: String,
    statusFilter: LiveDirectoryStatusFilter,
    zoneFilter: CameraViewZone?,
    showZoneChips: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectStatusFilter: (LiveDirectoryStatusFilter) -> Unit,
    onSelectZoneFilter: (CameraViewZone?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_camera_search_input"),
            placeholder = {
                Text(
                    text = stringResource(R.string.live_search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("live_clear_search_button")
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.cd_close))
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SkyCyan,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiveDirectoryStatusFilter.entries.forEach { filter ->
                val labelRes = when (filter) {
                    LiveDirectoryStatusFilter.ALL -> R.string.live_status_all
                    LiveDirectoryStatusFilter.OPERATIONAL -> R.string.live_status_operational
                    LiveDirectoryStatusFilter.EXTERNAL_CONFIG -> R.string.live_status_external
                    LiveDirectoryStatusFilter.OFFLINE -> R.string.live_status_offline
                }
                FilterChip(
                    selected = statusFilter == filter,
                    onClick = { onSelectStatusFilter(filter) },
                    label = { Text(stringResource(labelRes)) },
                    modifier = Modifier.testTag("live_status_filter_${filter.name.lowercase()}")
                )
            }
        }

        if (showZoneChips) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = zoneFilter == null,
                    onClick = { onSelectZoneFilter(null) },
                    label = { Text(stringResource(R.string.live_zone_all)) },
                    modifier = Modifier.testTag("live_zone_all")
                )
                CameraViewZone.entries.forEach { zone ->
                    val labelRes = when (zone) {
                        CameraViewZone.RUNWAY -> R.string.live_zone_runway
                        CameraViewZone.TAKEOFF -> R.string.live_zone_takeoff
                        CameraViewZone.LANDING -> R.string.live_zone_landing
                        CameraViewZone.TERMINAL -> R.string.live_zone_terminal
                        CameraViewZone.PARKING_APRON -> R.string.live_zone_parking
                    }
                    FilterChip(
                        selected = zoneFilter == zone,
                        onClick = { onSelectZoneFilter(zone) },
                        label = { Text(stringResource(labelRes)) },
                        modifier = Modifier.testTag("live_zone_${zone.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraDirectoryList(
    cameras: List<AirportCameraFeed>,
    activeSection: LiveNavigationSection,
    selectedId: String?,
    onSelectCamera: (AirportCameraFeed) -> Unit,
    onOpenAirportDirectory: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (cameras.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            EmptyDirectoryCard(
                isTakeoffSection = activeSection == LiveNavigationSection.TAKEOFF_LIVE,
                onOpenAirportDirectory = onOpenAirportDirectory
            )
        }
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items = cameras, key = { it.id }) { camera ->
                AirportCameraDirectoryCard(
                    camera = camera,
                    isSelected = camera.id == selectedId,
                    onClick = { onSelectCamera(camera) }
                )
            }
        }
    }
}

@Composable
fun AirportCameraDirectoryCard(
    camera: AirportCameraFeed,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("camera_card_${camera.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) SkyCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = SkyCyan.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = camera.iataCode.ifBlank { camera.icaoCode },
                            style = TelemetryMonoMedium,
                            color = SkyCyan,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = camera.airportName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    CameraStatusChip(status = camera.status)
                    ContentFreshnessChip(freshness = camera.contentFreshness)
                }
            }

            Text(
                text = "${camera.city}, ${camera.country} • ${camera.cameraLocation}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = EmeraldAirborne.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = viewZoneLabel(camera.viewZone),
                        style = TelemetryMonoSmall,
                        color = EmeraldAirborne,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = "${camera.streamFormat.displayName} • ${camera.formatLastVerified()}",
                    style = TelemetryMonoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun viewZoneLabel(zone: CameraViewZone): String = when (zone) {
    CameraViewZone.RUNWAY -> "Runway View"
    CameraViewZone.TAKEOFF -> "Takeoff Corridor"
    CameraViewZone.LANDING -> "Landing Approach"
    CameraViewZone.TERMINAL -> "Terminal Gates"
    CameraViewZone.PARKING_APRON -> "Parking / Apron"
}
