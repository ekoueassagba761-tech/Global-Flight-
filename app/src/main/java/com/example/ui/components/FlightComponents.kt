package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.example.R
import com.example.data.model.AircraftPhotoLookupState
import com.example.data.model.AircraftPhotoMetadata
import com.example.data.model.AirportCameraFeed
import com.example.data.model.AirportWaypoint
import com.example.data.model.FlightCameraRelation
import com.example.data.model.FlightPhase
import com.example.data.model.FlightRouteItinerary
import com.example.data.model.FlightState
import com.example.data.model.UnitSystem
import com.example.data.model.VhfRadioChannel
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.telemetryMonoLarge
import com.example.ui.theme.telemetryMonoMedium
import com.example.ui.theme.telemetryMonoSmall
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun FlightPhaseBadge(phase: FlightPhase, modifier: Modifier = Modifier) {
    val (labelRes, color, icon) = when (phase) {
        FlightPhase.CRUISE -> Triple(R.string.phase_cruise, SkyCyan, Icons.AutoMirrored.Filled.TrendingFlat)
        FlightPhase.CLIMBING -> Triple(R.string.phase_climbing, EmeraldAirborne, Icons.Default.FlightTakeoff)
        FlightPhase.DESCENDING -> Triple(R.string.phase_descending, AmberAltitude, Icons.AutoMirrored.Filled.TrendingDown)
        FlightPhase.APPROACH -> Triple(R.string.phase_approach, AmberAltitude, Icons.Default.FlightLand)
        FlightPhase.GROUNDED -> Triple(R.string.phase_grounded, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Default.Flight)
        FlightPhase.EMERGENCY -> Triple(R.string.phase_emergency, SquawkRed, Icons.Default.Warning)
    }

    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun AircraftPhotoThumbnail(
    flight: FlightState,
    photoState: AircraftPhotoLookupState?,
    modifier: Modifier = Modifier
) {
    val accent = flightMarkerColor(flight)
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.42f), shape),
        contentAlignment = Alignment.Center
    ) {
        when (photoState) {
            is AircraftPhotoLookupState.Loaded -> {
                SubcomposeAsyncImage(
                    model = photoState.photo.thumbnailUrl,
                    contentDescription = stringResource(R.string.cd_aircraft_photo, flight.displayCallsign),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                ) {
                    when (painter.state) {
                        is AsyncImagePainter.State.Loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = accent
                                )
                            }
                        }
                        is AsyncImagePainter.State.Error -> {
                            AircraftVectorPlaceholder(flight = flight, accent = accent)
                        }
                        else -> {
                            SubcomposeAsyncImageContent()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f))
                                        )
                                    )
                            )
                        }
                    }
                }
            }
            AircraftPhotoLookupState.Loading -> {
                AircraftVectorPlaceholder(flight = flight, accent = accent.copy(alpha = 0.65f))
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = accent
                )
            }
            is AircraftPhotoLookupState.Unavailable, null -> {
                AircraftVectorPlaceholder(flight = flight, accent = accent)
            }
        }
    }
}

@Composable
private fun AircraftVectorPlaceholder(flight: FlightState, accent: Color) {
    Icon(
        imageVector = Icons.Default.Flight,
        contentDescription = stringResource(R.string.cd_aircraft_icon),
        tint = accent,
        modifier = Modifier
            .size(22.dp)
            .rotate(flight.trueTrackDeg ?: 0f)
    )
}

@Composable
fun FlightListCard(
    flight: FlightState,
    units: UnitSystem,
    isPinned: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRemove: (() -> Unit)? = null,
    showFreshness: Boolean = false,
    photoState: AircraftPhotoLookupState? = null,
    onRequestPhoto: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(flight.icao24, flight.registration) {
        onRequestPhoto?.invoke()
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("flight_card_${flight.icao24}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (flight.isEmergencySquawk) SquawkRed.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AircraftPhotoThumbnail(
                    flight = flight,
                    photoState = photoState,
                    modifier = Modifier
                        .size(width = 78.dp, height = 56.dp)
                        .testTag("flight_card_photo_${flight.icao24}")
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = flight.displayCallsign,
                            style = telemetryMonoLarge(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        flight.aircraftTypeCode?.let { type ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = type,
                                    style = telemetryMonoSmall(),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (flight.isMilitary) {
                            Surface(
                                color = AmberAltitude.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "MIL",
                                    style = telemetryMonoSmall(),
                                    color = AmberAltitude,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = buildString {
                            append(flight.originCountry)
                            flight.registration?.let { append(" • $it") }
                            append(" • ${flight.icao24.uppercase()}")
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
                    if (showFreshness) {
                        val stale = flight.isStale()
                        Text(
                            text = if (stale) {
                                "${stringResource(R.string.badge_cached)} • ${flight.formatContactAge()}"
                            } else {
                                flight.formatContactAge()
                            },
                            style = telemetryMonoSmall(),
                            color = if (stale) AmberAltitude else EmeraldAirborne
                        )
                    }
                }

                if (onRemove != null) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.testTag("remove_button_${flight.icao24}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = stringResource(R.string.watchlist_remove_recent),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("pin_button_${flight.icao24}")
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = stringResource(
                            if (isPinned) R.string.action_unpin else R.string.action_pin
                        ),
                        tint = if (isPinned) SkyCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryInlineStat(
                    label = stringResource(R.string.telemetry_altitude),
                    value = flight.formatAltitude(units)
                )
                TelemetryInlineStat(
                    label = stringResource(R.string.telemetry_speed),
                    value = flight.formatSpeed(units)
                )
                TelemetryInlineStat(
                    label = stringResource(R.string.telemetry_heading),
                    value = flight.trueTrackDeg?.let { "${it.toInt()}° ${flight.compassDirection}" } ?: "--"
                )
                FlightPhaseBadge(phase = flight.flightPhase)
            }
        }
    }
}

@Composable
private fun TelemetryInlineStat(label: String, value: String) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlightDetailBottomSheet(
    flight: FlightState,
    units: UnitSystem,
    isPinned: Boolean,
    isEnriching: Boolean,
    selectedRoute: FlightRouteItinerary? = null,
    isResolvingRoute: Boolean = false,
    relatedCameras: List<FlightCameraRelation> = emptyList(),
    relatedRadioChannels: List<Pair<VhfRadioChannel, String>> = emptyList(),
    showLiveVideo: Boolean = true,
    showRadioSignals: Boolean = true,
    photoState: AircraftPhotoLookupState? = null,
    onRequestPhoto: (() -> Unit)? = null,
    onFocusWaypoint: (AirportWaypoint) -> Unit = {},
    onOpenCameraFeed: (AirportCameraFeed) -> Unit = {},
    onOpenRadioChannel: (VhfRadioChannel) -> Unit = {},
    onOpenRadioHub: () -> Unit = {},
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onCenterOnRadar: () -> Unit,
    onRefreshTelemetry: () -> Unit
) {
    LaunchedEffect(flight.icao24, flight.registration) {
        onRequestPhoto?.invoke()
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = flightMarkerColor(flight)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isEnriching) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = SkyCyan
                )
            }

            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Flight,
                        contentDescription = stringResource(R.string.cd_aircraft_icon),
                        tint = accent,
                        modifier = Modifier
                            .size(26.dp)
                            .rotate(flight.trueTrackDeg ?: 0f)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = flight.displayCallsign,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlightPhaseBadge(phase = flight.flightPhase)
                    }
                    Text(
                        text = flight.aircraftModelName
                            ?: flight.aircraftTypeCode?.let { "ICAO Type: $it" }
                            ?: "${flight.originCountry} • ${flight.sourceLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_detail_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            // Real Airframe Photograph Hero Section
            AircraftHeroPhotoSection(
                flight = flight,
                photoState = photoState,
                accent = accent
            )

            // Primary 2x2 Telemetry Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryMetricBox(
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    label = stringResource(R.string.telemetry_altitude),
                    value = flight.formatAltitude(units),
                    accent = SkyCyan,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricBox(
                    icon = Icons.Default.Speed,
                    label = stringResource(R.string.telemetry_speed),
                    value = flight.formatSpeed(units),
                    accent = EmeraldAirborne,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryMetricBox(
                    icon = Icons.Default.Explore,
                    label = stringResource(R.string.telemetry_heading),
                    value = flight.trueTrackDeg?.let { "${it.toInt()}° (${flight.compassDirection})" } ?: "--",
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricBox(
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    label = stringResource(R.string.telemetry_vertical_rate),
                    value = flight.formatVerticalRate(units),
                    accent = AmberAltitude,
                    modifier = Modifier.weight(1f)
                )
            }

            // Original Route & Stopovers Geodesic Timeline
            FlightRouteTimelineVisual(
                flight = flight,
                route = selectedRoute,
                isResolvingRoute = isResolvingRoute,
                units = units,
                onFocusWaypoint = onFocusWaypoint
            )

            // Secondary Metadata Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailMetadataRow(
                        label = stringResource(R.string.telemetry_icao24),
                        value = flight.icao24.uppercase()
                    )
                    DetailMetadataRow(
                        label = stringResource(R.string.telemetry_registration),
                        value = flight.registration ?: "N/A"
                    )
                    DetailMetadataRow(
                        label = stringResource(R.string.telemetry_squawk),
                        value = flight.squawk ?: "----",
                        highlight = flight.isEmergencySquawk
                    )
                    DetailMetadataRow(
                        label = stringResource(R.string.telemetry_coordinates),
                        value = String.format(Locale.US, "%.4f°, %.4f°", flight.latitude, flight.longitude)
                    )
                    DetailMetadataRow(
                        label = stringResource(R.string.telemetry_country),
                        value = flight.originCountry
                    )
                    DetailMetadataRow(
                        label = stringResource(R.string.telemetry_source),
                        value = flight.sourceLabel
                    )
                    DetailMetadataRow(
                        label = stringResource(R.string.telemetry_freshness),
                        value = flight.formatContactAge(),
                        highlight = flight.isStale()
                    )
                }
            }

            // Transponder & Pilot Signals Card + Route VHF Frequencies
            TransponderSignalCard(flight = flight, units = units)

            if (showRadioSignals) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("detail_atc_radio_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Radio,
                                contentDescription = null,
                                tint = SkyCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.detail_atc_channels_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (relatedRadioChannels.isNotEmpty()) {
                            relatedRadioChannels.forEach { (ch, roleBadge) ->
                                Surface(
                                    onClick = { onOpenRadioChannel(ch) },
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("related_radio_${ch.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${ch.frequencyMhz} MHz • ${ch.displayAirportCode} ($roleBadge)",
                                                style = telemetryMonoMedium(),
                                                color = SkyCyan,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = ch.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        RadioStatusBadge(status = ch.legalStatus)
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenRadioHub,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("detail_open_radio_hub_button")
                        ) {
                            Icon(Icons.Default.Radio, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.detail_open_radio_hub))
                        }
                    }
                }
            }

            if (showLiveVideo && relatedCameras.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("detail_nearby_cameras_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LiveTv,
                                contentDescription = null,
                                tint = SkyCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.live_nearby_cameras_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = stringResource(R.string.live_camera_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        relatedCameras.forEach { relation ->
                            val cam = relation.camera
                            val distNm = relation.distanceNm
                            val distLabel = if (units == UnitSystem.AVIATION) {
                                "${distNm.roundToInt()} NM"
                            } else {
                                "${(distNm * 1.852).roundToInt()} km"
                            }
                            Surface(
                                onClick = { onOpenCameraFeed(cam) },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("related_camera_${cam.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${cam.iataCode.ifBlank { cam.icaoCode }} • ${cam.cameraTitle}",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${relation.relationLabel} • $distLabel",
                                            style = telemetryMonoSmall(),
                                            color = SkyCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        ContentFreshnessChip(freshness = cam.contentFreshness)
                                        CameraStatusChip(status = cam.status)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onTogglePin,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_pin_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPinned) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primary,
                        contentColor = if (isPinned) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (isPinned) R.string.action_unpin else R.string.action_pin),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = onCenterOnRadar,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_locate_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_center_radar),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onRefreshTelemetry,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.action_refresh_telemetry),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryMetricBox(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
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
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailMetadataRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = telemetryMonoMedium(),
            color = if (highlight) SquawkRed else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

@Composable
private fun AircraftHeroPhotoSection(
    flight: FlightState,
    photoState: AircraftPhotoLookupState?,
    accent: Color
) {
    val uriHandler = LocalUriHandler.current
    var fullscreenPhoto by remember { mutableStateOf<AircraftPhotoMetadata?>(null) }

    when (photoState) {
        is AircraftPhotoLookupState.Loaded -> {
            val photo = photoState.photo
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
                    .clickable { fullscreenPhoto = photo }
                    .testTag("detail_aircraft_photo_card"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SubcomposeAsyncImage(
                        model = photo.largeThumbnailUrl,
                        contentDescription = stringResource(R.string.cd_aircraft_photo, flight.displayCallsign),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        when (painter.state) {
                            is AsyncImagePainter.State.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = SkyCyan)
                                }
                            }
                            is AsyncImagePainter.State.Error -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AircraftVectorPlaceholder(flight = flight, accent = accent)
                                }
                            }
                            else -> SubcomposeAsyncImageContent()
                        }
                    }

                    // Bottom gradient scrim for crisp readability
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Black.copy(alpha = 0.82f)
                                    )
                                )
                            )
                    )

                    // Top-right tap-to-enlarge pill
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.58f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = null,
                                tint = SkyCyan,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = stringResource(R.string.aircraft_photo_zoom_hint),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }

                    // Bottom info + photographer attribution & source link
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = buildString {
                                    append(flight.aircraftModelName ?: flight.aircraftTypeCode ?: flight.displayCallsign)
                                    flight.registration?.let { append(" • $it") }
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.aircraft_photo_credit,
                                    photo.photographer,
                                    photo.sourceName
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { runCatching { uriHandler.openUri(photo.sourceLinkUrl) } },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_photo_source_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = stringResource(R.string.aircraft_photo_open_source),
                                tint = SkyCyan
                            )
                        }
                    }
                }
            }
        }
        AircraftPhotoLookupState.Loading -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .testTag("detail_aircraft_photo_loading"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = SkyCyan
                    )
                    Text(
                        text = stringResource(R.string.aircraft_photo_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        is AircraftPhotoLookupState.Unavailable, null -> {
            AircraftUnavailablePhotoBanner(flight = flight, accent = accent)
        }
    }

    fullscreenPhoto?.let { photo ->
        Dialog(
            onDismissRequest = { fullscreenPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("aircraft_photo_fullscreen_dialog"),
                color = Color.Black.copy(alpha = 0.96f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = flight.displayCallsign,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = stringResource(
                                    R.string.aircraft_photo_credit,
                                    photo.photographer,
                                    photo.sourceName
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        IconButton(
                            onClick = { fullscreenPhoto = null },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("aircraft_photo_fullscreen_close")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = Color.White
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        SubcomposeAsyncImage(
                            model = photo.largeThumbnailUrl,
                            contentDescription = stringResource(R.string.cd_aircraft_photo, flight.displayCallsign),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    TextButton(
                        onClick = { runCatching { uriHandler.openUri(photo.sourceLinkUrl) } },
                        modifier = Modifier
                            .align(Alignment.End)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = SkyCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.aircraft_photo_open_source),
                            color = SkyCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AircraftUnavailablePhotoBanner(
    flight: FlightState,
    accent: Color
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detail_aircraft_photo_unavailable"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = stringResource(R.string.aircraft_photo_unavailable, flight.icao24.uppercase()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
