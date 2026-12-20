package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.StackedLineChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.FlightState
import com.example.data.model.ProjectedAircraftState
import com.example.data.model.RealTimeFlightKinematics
import com.example.data.model.UnitSystem
import com.example.data.model.VerticalTrend
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.IndigoHighAlt
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RadarSweepCyan
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.radarTelemetryTypography
import com.example.ui.theme.telemetryMonoSmall
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun RegionalRadarControlsStrip(
    isRegionalMode: Boolean,
    regionalRangeNm: Int,
    unitSystem: UnitSystem,
    showVectors: Boolean,
    showVerticalProfile: Boolean,
    onSelectRangeNm: (Int) -> Unit,
    onToggleVectors: () -> Unit,
    onToggleVerticalProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isRegionalMode) {
            RealTimeFlightKinematics.regionalRangeOptionsNm.forEach { rangeNm ->
                val selected = regionalRangeNm == rangeNm
                val label = if (unitSystem == UnitSystem.AVIATION) {
                    "$rangeNm NM"
                } else {
                    "${(rangeNm * 1.852).roundToInt()} km"
                }
                FilterChip(
                    selected = selected,
                    onClick = { onSelectRangeNm(rangeNm) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("regional_range_$rangeNm"),
                    label = {
                        Text(
                            text = label,
                            style = telemetryMonoSmall(),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                        selectedContainerColor = SkyCyan.copy(alpha = 0.24f),
                        selectedLabelColor = SkyCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        selectedBorderColor = SkyCyan
                    )
                )
            }
        }

        FilterChip(
            selected = showVectors,
            onClick = onToggleVectors,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("radar_vectors_toggle"),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.NorthEast,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.radar_vectors_chip),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                selectedContainerColor = EmeraldAirborne.copy(alpha = 0.22f),
                selectedLabelColor = EmeraldAirborne,
                selectedLeadingIconColor = EmeraldAirborne
            ),
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = showVectors,
                borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                selectedBorderColor = EmeraldAirborne
            )
        )

        FilterChip(
            selected = showVerticalProfile,
            onClick = onToggleVerticalProfile,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("radar_vsd_toggle"),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.StackedLineChart,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.radar_vsd_chip),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                selectedContainerColor = IndigoHighAlt.copy(alpha = 0.24f),
                selectedLabelColor = IndigoHighAlt,
                selectedLeadingIconColor = IndigoHighAlt
            ),
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = showVerticalProfile,
                borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                selectedBorderColor = IndigoHighAlt
            )
        )
    }
}

@Composable
fun RegionalVerticalProfileCard(
    flights: List<FlightState>,
    selectedFlight: FlightState?,
    anchorLat: Double,
    anchorLon: Double,
    regionalRangeNm: Int,
    unitSystem: UnitSystem,
    lastUpdatedMs: Long,
    liveMotionEnabled: Boolean,
    darkTheme: Boolean,
    onSelectFlight: (FlightState) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val elapsedSecState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(liveMotionEnabled, lastUpdatedMs) {
        if (!liveMotionEnabled || lastUpdatedMs <= 0L) {
            elapsedSecState.floatValue = 0f
            return@LaunchedEffect
        }
        while (isActive) {
            elapsedSecState.floatValue = ((System.currentTimeMillis() - lastUpdatedMs) / 1000.0)
                .coerceIn(0.0, 25.0)
                .toFloat()
            delay(200L)
        }
    }

    val sectorData = remember(flights, anchorLat, anchorLon, regionalRangeNm, selectedFlight?.icao24) {
        val inSector = flights.mapNotNull { f ->
            val dNm = f.distanceNmTo(anchorLat, anchorLon)
            if (dNm <= regionalRangeNm * 1.15) f to dNm else null
        }
        val effectiveList = if (inSector.isNotEmpty()) {
            inSector
        } else {
            flights.take(40).map { it to it.distanceNmTo(anchorLat, anchorLon).coerceAtMost(regionalRangeNm.toDouble()) }
        }
        val sortedByPriority = effectiveList.sortedWith(
            compareByDescending<Pair<FlightState, Double>> {
                it.first.icao24.equals(selectedFlight?.icao24, ignoreCase = true)
            }.thenByDescending {
                abs(it.first.verticalRateMps ?: 0.0)
            }
        ).take(48)
        sortedByPriority
    }

    val climbers = remember(sectorData) {
        sectorData.count { (f, _) -> !f.onGround && (f.verticalRateMps ?: 0.0) > 1.25 }
    }
    val descenders = remember(sectorData) {
        sectorData.count { (f, _) -> !f.onGround && (f.verticalRateMps ?: 0.0) < -1.25 }
    }
    val avgSpeedDisplay = remember(sectorData, unitSystem) {
        val speeds = sectorData.mapNotNull { (f, _) ->
            if (f.onGround) null else f.velocityMps
        }
        if (speeds.isEmpty()) {
            "--"
        } else {
            val avgMps = speeds.average()
            if (unitSystem == UnitSystem.AVIATION) {
                "${(avgMps * 1.94384).roundToInt()} kt"
            } else {
                "${(avgMps * 3.6).roundToInt()} km/h"
            }
        }
    }

    val textMeasurer = rememberTextMeasurer(cacheSize = 32)
    val radarTypo = radarTelemetryTypography()
    val labelStyle = radarTypo.vsdAxis
    val gridColor = if (darkTheme) Color(0xFF283E5C) else Color(0xFFCBD5E1)
    val axisTextColor = if (darkTheme) Color(0xFFC2D1E5) else Color(0xFF334155)
    val tagBg = if (darkTheme) Color(0xEE091220) else Color(0xF5FFFFFF)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) }

    val latestSector by rememberUpdatedState(sectorData)
    val latestOnSelect by rememberUpdatedState(onSelectFlight)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 580.dp)
            .testTag("regional_vsd_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.48f)),
        tonalElevation = 6.dp
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(EmeraldAirborne)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.radar_vsd_header),
                    style = telemetryMonoSmall(),
                    color = SkyCyan,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${sectorData.size} • ↑$climbers ↓$descenders • $avgSpeedDisplay",
                    style = telemetryMonoSmall(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("regional_vsd_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp)
                    .padding(end = 6.dp)
                    .testTag("regional_vsd_canvas")
                    .pointerInput(regionalRangeNm, anchorLat, anchorLon) {
                        detectTapGestures { tap ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val padLeft = 56f
                            val padRight = 16f
                            val padTop = 12f
                            val padBottom = 22f
                            val plotW = (w - padLeft - padRight).coerceAtLeast(10f)
                            val plotH = (h - padTop - padBottom).coerceAtLeast(10f)
                            val maxRange = regionalRangeNm.toFloat().coerceAtLeast(50f)
                            val maxAltFt = 45_000f
                            val elapsed = elapsedSecState.floatValue.toDouble()

                            var best: FlightState? = null
                            var bestDist = 44f
                            for ((flight, _) in latestSector) {
                                val proj = RealTimeFlightKinematics.deadReckon(flight, elapsed)
                                val distNm = flight.distanceNmTo(anchorLat, anchorLon)
                                    .toFloat()
                                    .coerceIn(0f, maxRange)
                                val altFt = (proj.altitudeFeet ?: 0).toFloat().coerceIn(0f, maxAltFt)
                                val px = padLeft + (distNm / maxRange) * plotW
                                val py = padTop + (1f - altFt / maxAltFt) * plotH
                                val d = hypot(px - tap.x, py - tap.y)
                                if (d < bestDist) {
                                    bestDist = d
                                    best = flight
                                }
                            }
                            best?.let(latestOnSelect)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                if (w <= 20f || h <= 20f) return@Canvas

                val padLeft = 56f
                val padRight = 16f
                val padTop = 12f
                val padBottom = 22f
                val plotW = (w - padLeft - padRight).coerceAtLeast(10f)
                val plotH = (h - padTop - padBottom).coerceAtLeast(10f)
                val maxRange = regionalRangeNm.toFloat().coerceAtLeast(50f)
                val maxAltFt = 45_000f
                val elapsed = elapsedSecState.floatValue.toDouble()

                // Horizontal Flight-Level reference gridlines (0, FL100, FL250, FL400)
                val altMarks = listOf(0, 10_000, 25_000, 40_000)
                altMarks.forEach { altFt ->
                    val y = padTop + (1f - altFt / maxAltFt) * plotH
                    drawLine(
                        color = gridColor,
                        start = Offset(padLeft, y),
                        end = Offset(padLeft + plotW, y),
                        strokeWidth = if (altFt == 0) 1.5f else 1f,
                        pathEffect = if (altFt == 0) null else dashEffect
                    )
                    val altLabel = if (unitSystem == UnitSystem.AVIATION) {
                        if (altFt == 0) "GND" else "FL${altFt / 100}"
                    } else {
                        if (altFt == 0) "GND" else "${((altFt * 0.3048) / 1000.0).roundToInt()}km"
                    }
                    val layout = textMeasurer.measure(altLabel, labelStyle)
                    drawText(
                        textLayoutResult = layout,
                        color = axisTextColor,
                        topLeft = Offset(2f, (y - layout.size.height / 2f).coerceAtLeast(0f))
                    )
                }

                // Vertical Range ticks (0, 50%, 100%)
                listOf(0f, maxRange * 0.5f, maxRange).forEach { rNm ->
                    val x = padLeft + (rNm / maxRange) * plotW
                    drawLine(
                        color = gridColor.copy(alpha = 0.7f),
                        start = Offset(x, padTop),
                        end = Offset(x, padTop + plotH),
                        strokeWidth = 1f
                    )
                    val rLabel = if (unitSystem == UnitSystem.AVIATION) {
                        "${rNm.toInt()}NM"
                    } else {
                        "${(rNm * 1.852f).toInt()}km"
                    }
                    val layout = textMeasurer.measure(rLabel, labelStyle)
                    drawText(
                        textLayoutResult = layout,
                        color = axisTextColor,
                        topLeft = Offset(
                            (x - layout.size.width / 2f).coerceIn(padLeft, w - layout.size.width),
                            padTop + plotH + 3f
                        )
                    )
                }

                val selectedId = selectedFlight?.icao24?.lowercase()
                var highlightedSample: Pair<Offset, ProjectedAircraftState>? = null

                for ((flight, _) in sectorData) {
                    val proj = RealTimeFlightKinematics.deadReckon(flight, elapsed)
                    val distNm = flight.distanceNmTo(anchorLat, anchorLon).toFloat().coerceIn(0f, maxRange)
                    val altFt = (proj.altitudeFeet ?: 0).toFloat().coerceIn(0f, maxAltFt)
                    val px = padLeft + (distNm / maxRange) * plotW
                    val py = padTop + (1f - altFt / maxAltFt) * plotH
                    val pt = Offset(px, py)
                    val isSel = flight.icao24.lowercase() == selectedId
                    val color = flightMarkerColor(flight)

                    // Altitude Trend Vector Arrow (2-minute projected climb/descent vector)
                    if (!flight.onGround && proj.verticalTrend != VerticalTrend.LEVEL) {
                        val vrFpm = (proj.verticalRateFpm ?: 0).toFloat()
                        val futureAltFt = (altFt + vrFpm * 2.5f).coerceIn(0f, maxAltFt)
                        val futureY = padTop + (1f - futureAltFt / maxAltFt) * plotH
                        val deltaY = (futureY - py).coerceIn(-26f, 26f)
                        val dir = if (deltaY < 0f) -1f else 1f
                        val arrowTip = Offset(px + 10f, (py + deltaY).coerceIn(padTop, padTop + plotH))
                        val vecColor = if (proj.verticalTrend == VerticalTrend.CLIMBING) EmeraldAirborne else AmberAltitude
                        drawLine(
                            color = vecColor.copy(alpha = if (isSel) 0.95f else 0.72f),
                            start = pt,
                            end = arrowTip,
                            strokeWidth = if (isSel) 2.2f else 1.5f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = vecColor,
                            start = arrowTip,
                            end = Offset(arrowTip.x - 3f, arrowTip.y - dir * 3f),
                            strokeWidth = 1.5f
                        )
                    }

                    if (isSel) {
                        drawCircle(color = color.copy(alpha = 0.28f), radius = 10f, center = pt)
                        drawCircle(color = Color.White, radius = 4.5f, center = pt)
                        highlightedSample = pt to proj
                    } else {
                        drawCircle(color = color, radius = 3.2f, center = pt)
                        if (highlightedSample == null && proj.verticalTrend != VerticalTrend.LEVEL) {
                            highlightedSample = pt to proj
                        }
                    }
                }

                highlightedSample?.let { (pt, proj) ->
                    val label = "${proj.flight.displayCallsign} ${proj.flightLevelLabel}${proj.trendGlyph} ${proj.formatCompactSpeed(unitSystem)}"
                    val layout = textMeasurer.measure(label, labelStyle)
                    val boxW = layout.size.width + 12f
                    val boxH = layout.size.height + 6f
                    val bx = (pt.x + 8f).coerceAtMost(w - boxW - 2f).roundToInt().toFloat()
                    val by = (pt.y - boxH - 4f).coerceAtLeast(2f).roundToInt().toFloat()
                    drawRoundRect(
                        color = tagBg,
                        topLeft = Offset(bx, by),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = RadarSweepCyan.copy(alpha = 0.55f),
                        topLeft = Offset(bx, by),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f)
                    )
                    drawText(
                        textLayoutResult = layout,
                        color = RadarSweepCyan,
                        topLeft = Offset(bx + 6f, by + 3f)
                    )
                }
            }
        }
    }
}
