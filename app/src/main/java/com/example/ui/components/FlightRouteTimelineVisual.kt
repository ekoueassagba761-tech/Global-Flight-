package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.ConnectingAirports
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AirportWaypoint
import com.example.data.model.FlightRouteItinerary
import com.example.data.model.FlightState
import com.example.data.model.GreatCircleMath
import com.example.data.model.LegStatus
import com.example.data.model.SquawkAlertLevel
import com.example.data.model.TransponderSignalProfile
import com.example.data.model.UnitSystem
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.IndigoHighAlt
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.telemetryMonoLarge
import com.example.ui.theme.telemetryMonoMedium
import com.example.ui.theme.telemetryMonoSmall
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun FlightRouteTimelineVisual(
    flight: FlightState,
    route: FlightRouteItinerary?,
    isResolvingRoute: Boolean,
    units: UnitSystem,
    onFocusWaypoint: (AirportWaypoint) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("flight_route_timeline_card"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.48f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ConnectingAirports,
                        contentDescription = null,
                        tint = SkyCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.route_trajectory_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                val sourceBadge = route?.resolvedFrom?.takeIf { it.isNotBlank() }
                if (sourceBadge != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SkyCyan.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = sourceBadge,
                            style = telemetryMonoSmall(),
                            color = SkyCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (isResolvingRoute && route == null) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = SkyCyan
                )
                Text(
                    text = stringResource(R.string.route_resolving_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (route == null || !route.hasResolvedEndpoints) {
                Text(
                    text = route?.errorMessage ?: stringResource(R.string.route_unavailable_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val progress = route.activeProgress(flight.latitude, flight.longitude) ?: 0.5f
                val remNm = route.remainingDistanceNm(flight.latitude, flight.longitude)
                val totalNm = route.totalActiveLegDistanceNm()
                val etaMins = route.etaMinutes(flight.latitude, flight.longitude, flight.velocityMps)

                // Original Nocturnal Geodesic Trajectory Ribbon Canvas
                GeodesicTrajectoryRibbonCanvas(
                    progress = progress,
                    stopoverCount = route.stopovers.size,
                    originCode = route.origin?.displayCode ?: "---",
                    destinationCode = route.destination?.displayCode ?: "---",
                    flightLevel = flight.flightLevelLabel
                )

                // Origin -> Destination summary + remaining distance & ETA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.route_progress_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${(progress * 100f).roundToInt()}%",
                            style = telemetryMonoMedium(),
                            color = SkyCyan
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.route_remaining_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val remStr = if (remNm != null) {
                            if (units == UnitSystem.AVIATION) "${remNm.roundToInt()} NM"
                            else "${(remNm * 1.852).roundToInt()} km"
                        } else "--"
                        val totalStr = if (totalNm != null) {
                            if (units == UnitSystem.AVIATION) " / ${totalNm.roundToInt()} NM"
                            else " / ${(totalNm * 1.852).roundToInt()} km"
                        } else ""
                        Text(
                            text = "$remStr$totalStr",
                            style = telemetryMonoMedium(),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.route_eta_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = GreatCircleMath.formatEta(etaMins),
                            style = telemetryMonoMedium(),
                            color = AmberAltitude
                        )
                    }
                }

                // Waypoints / Escales (Origin -> Stopovers -> Destination)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    route.origin?.let { orig ->
                        RouteWaypointRow(
                            waypoint = orig,
                            roleLabel = stringResource(R.string.route_role_origin),
                            accentColor = EmeraldAirborne,
                            onClick = { onFocusWaypoint(orig) }
                        )
                    }

                    route.stopovers.forEachIndexed { index, stop ->
                        RouteWaypointRow(
                            waypoint = stop,
                            roleLabel = stringResource(R.string.route_role_stopover, index + 1),
                            accentColor = IndigoHighAlt,
                            onClick = { onFocusWaypoint(stop) }
                        )
                    }

                    route.destination?.let { dest ->
                        RouteWaypointRow(
                            waypoint = dest,
                            roleLabel = stringResource(R.string.route_role_destination),
                            accentColor = AmberAltitude,
                            onClick = { onFocusWaypoint(dest) }
                        )
                    }
                }

                if (route.legs.size > 1) {
                    Text(
                        text = stringResource(R.string.route_multi_leg_count, route.legs.size, route.stopovers.size),
                        style = telemetryMonoSmall(),
                        color = IndigoHighAlt
                    )
                }
            }
        }
    }
}

@Composable
private fun GeodesicTrajectoryRibbonCanvas(
    progress: Float,
    stopoverCount: Int,
    originCode: String,
    destinationCode: String,
    flightLevel: String
) {
    val infiniteTransition = rememberInfiniteTransition(label = "route_ribbon_pulse")
    val phaseShift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ribbon_pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF070D1A))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val startX = 16f
            val endX = w - 16f
            val baseY = h * 0.72f
            val peakY = h * 0.22f
            val span = (endX - startX).coerceAtLeast(1f)

            // Draw altitude grid ticks
            for (step in 1..3) {
                val y = h * (step * 0.23f)
                drawLine(
                    color = Color(0xFF172742),
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = 1f
                )
            }

            // Full parabolic trajectory arc (Origin -> Destination)
            val totalSamples = 40
            val aircraftSampleIdx = (progress * totalSamples).roundToInt().coerceIn(0, totalSamples)

            val fullPath = Path()
            val flownPath = Path()
            for (i in 0..totalSamples) {
                val t = i / totalSamples.toFloat()
                val x = startX + t * span
                val arcLift = 4f * t * (1f - t)
                val y = baseY - arcLift * (baseY - peakY)
                if (i == 0) {
                    fullPath.moveTo(x, y)
                    flownPath.moveTo(x, y)
                } else {
                    fullPath.lineTo(x, y)
                    if (i <= aircraftSampleIdx) flownPath.lineTo(x, y)
                }
            }

            drawPath(
                path = fullPath,
                color = AmberAltitude.copy(alpha = 0.45f),
                style = Stroke(
                    width = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            )
            drawPath(
                path = flownPath,
                brush = Brush.horizontalGradient(listOf(EmeraldAirborne, SkyCyan)),
                style = Stroke(width = 4.5f, cap = StrokeCap.Round)
            )

            // Origin & Destination nodes
            drawCircle(color = EmeraldAirborne, radius = 6f, center = Offset(startX, baseY))
            drawCircle(color = AmberAltitude, radius = 6f, center = Offset(endX, baseY))

            // Intermediate Stopover Nodes
            if (stopoverCount > 0) {
                for (s in 1..stopoverCount) {
                    val t = s.toFloat() / (stopoverCount + 1).toFloat()
                    val sx = startX + t * span
                    val sy = baseY - (4f * t * (1f - t)) * (baseY - peakY)
                    drawCircle(color = IndigoHighAlt, radius = 7f, center = Offset(sx, sy))
                    drawCircle(color = Color(0xFF070D1A), radius = 3f, center = Offset(sx, sy))
                }
            }

            // Active Aircraft Node with Telemetry Pulse Ring
            val acT = progress.coerceIn(0f, 1f)
            val acX = startX + acT * span
            val acY = baseY - (4f * acT * (1f - acT)) * (baseY - peakY)
            drawCircle(
                color = SkyCyan.copy(alpha = (1f - phaseShift) * 0.65f),
                radius = 7f + phaseShift * 14f,
                center = Offset(acX, acY),
                style = Stroke(width = 2f)
            )
            drawCircle(color = Color.White, radius = 5.5f, center = Offset(acX, acY))
            drawCircle(color = SkyCyan, radius = 3f, center = Offset(acX, acY))
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = originCode, style = telemetryMonoSmall(), color = EmeraldAirborne)
            Text(text = flightLevel, style = telemetryMonoSmall(), color = SkyCyan)
            Text(text = destinationCode, style = telemetryMonoSmall(), color = AmberAltitude)
        }
    }
}

@Composable
private fun RouteWaypointRow(
    waypoint: AirportWaypoint,
    roleLabel: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = waypoint.hasCoordinates, onClick = onClick)
            .testTag("route_waypoint_${waypoint.icaoCode.lowercase()}"),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = roleLabel,
                        style = telemetryMonoSmall(),
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = waypoint.displayFullCode,
                        style = telemetryMonoMedium(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = buildString {
                        append(waypoint.name.ifBlank { waypoint.icaoCode })
                        if (waypoint.city.isNotBlank() || waypoint.country.isNotBlank()) {
                            append(" • ")
                            append(listOf(waypoint.city, waypoint.country).filter { it.isNotBlank() }.joinToString(", "))
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (waypoint.hasCoordinates) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = stringResource(R.string.action_center_radar),
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun VhfSignalSpectrumCanvas(
    frequencyMhz: String,
    signalStrength: Float,
    isActiveAudio: Boolean,
    accentColor: Color = SkyCyan,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "vhf_spectrum")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActiveAudio) 1100 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vhf_wave_phase"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = Color(0xFF060B15),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$frequencyMhz MHz AM",
                        style = telemetryMonoLarge(),
                        color = accentColor
                    )
                }
                Text(
                    text = if (isActiveAudio) "AUDIO LOCKED" else "VHF CARRIER",
                    style = telemetryMonoSmall(),
                    color = if (isActiveAudio) EmeraldAirborne else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                val barCount = 32
                val gap = 4f
                val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
                val centerY = size.height / 2f
                val amp = signalStrength.coerceIn(0.25f, 1.0f)

                for (i in 0 until barCount) {
                    val norm = i / barCount.toFloat()
                    val carrierEnvelope = 1f - kotlin.math.abs(norm - 0.5f) * 1.35f
                    val modWave = (sin(wavePhase + i * 0.62f) * 0.5f + 0.5f)
                    val hRatio = (carrierEnvelope * (0.35f + modWave * 0.65f) * amp).coerceIn(0.08f, 0.96f)
                    val barH = size.height * hRatio
                    val x = i * (barW + gap)
                    val color = if (kotlin.math.abs(norm - 0.5f) < 0.16f) accentColor else accentColor.copy(alpha = 0.42f)
                    drawLine(
                        color = color,
                        start = Offset(x + barW / 2f, centerY - barH / 2f),
                        end = Offset(x + barW / 2f, centerY + barH / 2f),
                        strokeWidth = barW,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
fun TransponderSignalCard(
    flight: FlightState,
    units: UnitSystem,
    modifier: Modifier = Modifier
) {
    val profile = TransponderSignalProfile.fromFlight(flight, units)
    val accent = when (profile.alertLevel) {
        SquawkAlertLevel.EMERGENCY_7700,
        SquawkAlertLevel.HIJACK_7500 -> SquawkRed
        SquawkAlertLevel.RADIO_FAILURE_7600 -> AmberAltitude
        SquawkAlertLevel.VFR -> EmeraldAirborne
        else -> SkyCyan
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("transponder_signal_card"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (profile.alertLevel == SquawkAlertLevel.EMERGENCY_7700 ||
                            profile.alertLevel == SquawkAlertLevel.RADIO_FAILURE_7600
                        ) Icons.Default.Warning else Icons.Default.Sensors,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.signals_transponder_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "SQK ${profile.squawk}",
                        style = telemetryMonoMedium(),
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = profile.squawkMeaning,
                style = MaterialTheme.typography.bodyMedium,
                color = accent,
                fontWeight = FontWeight.Medium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("ADS-B Protocol", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(profile.sourceProtocol, style = telemetryMonoSmall(), color = MaterialTheme.colorScheme.onSurface)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.telemetry_freshness), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = profile.signalAgeLabel,
                        style = telemetryMonoSmall(),
                        color = if (profile.isStale) AmberAltitude else EmeraldAirborne
                    )
                }
            }

            Text(
                text = "${profile.verticalTrendLabel} • ${profile.headingLabel}",
                style = telemetryMonoSmall(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
