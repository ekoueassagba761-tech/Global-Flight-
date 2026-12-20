package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.data.model.AirportCameraFeed
import com.example.data.model.CameraStreamStatus
import com.example.data.model.FlightState
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.TelemetryMonoSmall
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun LiveCameraMapCanvas(
    cameras: List<AirportCameraFeed>,
    selectedCamera: AirportCameraFeed?,
    nearbyFlights: List<FlightState>,
    darkTheme: Boolean,
    onSelectCamera: (AirportCameraFeed) -> Unit,
    onOpenSelectedVideo: (AirportCameraFeed) -> Unit,
    onLocateOnRadar: (AirportCameraFeed) -> Unit,
    modifier: Modifier = Modifier
) {
    var zoom by remember { mutableFloatStateOf(1.25f) }
    var centerLon by remember { mutableFloatStateOf(8f) }
    var centerLat by remember { mutableFloatStateOf(28f) }

    LaunchedEffect(selectedCamera?.id) {
        selectedCamera?.let { cam ->
            centerLat = cam.latitude.toFloat().coerceIn(-70f, 70f)
            centerLon = cam.longitude.toFloat().coerceIn(-180f, 180f)
            if (zoom < 1.8f) zoom = 2.0f
        }
    }

    val textMeasurer = rememberTextMeasurer(cacheSize = 96)
    val mapPath = remember { Path() }
    val landStroke = remember { Stroke(width = 1.5f) }
    val tagStyle = com.example.ui.theme.radarTelemetryTypography().radarMicro

    val oceanBg = if (darkTheme) Color(0xFF060B15) else Color(0xFFDCE9F7)
    val landFill = if (darkTheme) Color(0xFF0F1D32) else Color(0xFFF4F8FC)
    val landStrokeColor = if (darkTheme) Color(0xFF284870) else Color(0xFF94B0CE)
    val gridColor = if (darkTheme) Color(0xFF15243A) else Color(0xFFC5D7EB)
    val labelBg = if (darkTheme) Color(0xED091220) else Color(0xF5FFFFFF)

    val latestCameras by rememberUpdatedState(cameras)
    val latestOnSelect by rememberUpdatedState(onSelectCamera)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(MaterialTheme.shapes.large)
            .background(oceanBg)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("live_camera_map_canvas")
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val nextZoom = (zoom * gestureZoom).coerceIn(1.0f, 14.0f)
                        zoom = nextZoom
                        val pxPerDeg = (w / 360f) * nextZoom
                        centerLon = (centerLon - pan.x / pxPerDeg).coerceIn(-180f, 180f)
                        centerLat = (centerLat + pan.y / (pxPerDeg * 1.15f)).coerceIn(-75f, 75f)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { tapOffset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val pxPerDeg = (w / 360f) * zoom
                            centerLon = (centerLon + (tapOffset.x - w / 2f) / pxPerDeg).coerceIn(-180f, 180f)
                            centerLat = (centerLat - (tapOffset.y - h / 2f) / (pxPerDeg * 1.15f)).coerceIn(-75f, 75f)
                            zoom = (zoom * 1.75f).coerceAtMost(12f)
                        },
                        onTap = { tapOffset ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            if (w <= 1f || h <= 1f) return@detectTapGestures
                            var bestCam: AirportCameraFeed? = null
                            var bestDist = 60f
                            for (cam in latestCameras) {
                                val pt = projectCameraPoint(cam.latitude, cam.longitude, centerLat, centerLon, zoom, w, h)
                                val dist = hypot(pt.x - tapOffset.x, pt.y - tapOffset.y)
                                if (dist < bestDist) {
                                    bestDist = dist
                                    bestCam = cam
                                }
                            }
                            bestCam?.let { latestOnSelect(it) }
                        }
                    )
                }
        ) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val pxPerDeg = (w / 360f) * zoom
            val pxPerDegLat = pxPerDeg * 1.15f

            for (lon in -180..180 step 30) {
                val x = w / 2f + ((lon.toFloat() - centerLon) * pxPerDeg)
                if (x in -10f..(w + 10f)) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                }
            }
            for (lat in -60..60 step 30) {
                val y = h / 2f - ((lat.toFloat() - centerLat) * pxPerDegLat)
                if (y in -10f..(h + 10f)) {
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }
            }

            for (poly in WorldMapData.continents) {
                if (poly.isEmpty()) continue
                mapPath.reset()
                poly.forEachIndexed { idx, (lat, lon) ->
                    val pt = projectCameraPoint(lat, lon, centerLat, centerLon, zoom, w, h)
                    if (idx == 0) mapPath.moveTo(pt.x, pt.y) else mapPath.lineTo(pt.x, pt.y)
                }
                mapPath.close()
                drawPath(mapPath, landFill)
                drawPath(mapPath, landStrokeColor, style = landStroke)
            }

            // Connect camera locations with live radar aircraft traffic
            for (flight in nearbyFlights.take(260)) {
                val pt = projectCameraPoint(flight.latitude, flight.longitude, centerLat, centerLon, zoom, w, h)
                if (pt.x in -10f..(w + 10f) && pt.y in -10f..(h + 10f)) {
                    drawCircle(
                        color = SkyCyan.copy(alpha = 0.35f),
                        radius = 2.6f,
                        center = pt
                    )
                }
            }

            // Airport Camera Pins
            for (cam in cameras) {
                val pt = projectCameraPoint(cam.latitude, cam.longitude, centerLat, centerLon, zoom, w, h)
                if (pt.x < -30f || pt.x > w + 30f || pt.y < -30f || pt.y > h + 30f) continue

                val isSelected = cam.id == selectedCamera?.id
                val pinColor = when (cam.status) {
                    CameraStreamStatus.OPERATIONAL -> EmeraldAirborne
                    CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED -> AmberAltitude
                    CameraStreamStatus.OFFLINE -> SquawkRed
                    CameraStreamStatus.VERIFYING -> SkyCyan
                }

                if (isSelected) {
                    drawCircle(color = pinColor.copy(alpha = 0.28f), radius = 20f, center = pt)
                    drawCircle(color = pinColor, radius = 13f, center = pt, style = Stroke(width = 2.2f))
                } else {
                    drawCircle(color = pinColor.copy(alpha = 0.20f), radius = 12f, center = pt)
                }
                drawCircle(color = pinColor, radius = if (isSelected) 7f else 5.5f, center = pt)
                drawCircle(color = Color(0xFF070B14), radius = 2.2f, center = pt)

                val badgeText = cam.iataCode.ifBlank { cam.icaoCode }
                val measured = textMeasurer.measure(badgeText, style = tagStyle)
                val anchor = Offset(
                    (pt.x + 9f).roundToInt().toFloat(),
                    (pt.y - 11f).roundToInt().toFloat()
                )
                val boxSize = Size(measured.size.width + 12f, measured.size.height + 6f)
                drawRoundRect(
                    color = if (isSelected) pinColor else labelBg,
                    topLeft = anchor,
                    size = boxSize,
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = pinColor.copy(alpha = if (isSelected) 0.9f else 0.55f),
                    topLeft = anchor,
                    size = boxSize,
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(width = 1.2f)
                )
                drawText(
                    textLayoutResult = measured,
                    color = if (isSelected) Color(0xFF070B14) else pinColor,
                    topLeft = anchor + Offset(6f, 3f)
                )
            }
        }

        // Top-left Live Legend Pill
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MapLegendChip(EmeraldAirborne, stringResource(R.string.live_status_operational))
                MapLegendChip(AmberAltitude, stringResource(R.string.live_map_legend_portal))
                MapLegendChip(SkyCyan, "${nearbyFlights.size} ADS-B")
            }
        }

        // Top-right Zoom & Global Reset Controls
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalIconButton(
                onClick = { zoom = (zoom * 1.45f).coerceAtMost(14f) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("camera_map_zoom_in"),
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                )
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cd_zoom_in))
            }
            FilledTonalIconButton(
                onClick = { zoom = (zoom / 1.45f).coerceAtLeast(1.0f) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("camera_map_zoom_out"),
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                )
            ) {
                Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.cd_zoom_out))
            }
            FilledTonalIconButton(
                onClick = {
                    zoom = 1.25f
                    centerLat = 28f
                    centerLon = 8f
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("camera_map_reset"),
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = stringResource(R.string.cd_reset_view))
            }
        }

        // Selected Camera Map Card
        selectedCamera?.let { cam ->
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(10.dp)
                    .testTag("camera_map_selected_card"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                border = BorderStroke(1.2.dp, SkyCyan.copy(alpha = 0.65f)),
                tonalElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${cam.iataCode.ifBlank { cam.icaoCode }} • ${cam.airportName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${cam.city}, ${cam.country} • ${cam.cameraLocation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        ContentFreshnessChip(freshness = cam.contentFreshness)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onOpenSelectedVideo(cam) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("camera_map_open_video")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.live_map_open_video), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onLocateOnRadar(cam) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("camera_map_open_radar")
                        ) {
                            Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.live_nav_flight_radar), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapLegendChip(color: Color, label: String) {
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
            style = com.example.ui.theme.telemetryMonoSmall(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun projectCameraPoint(
    lat: Double,
    lon: Double,
    centerLat: Float,
    centerLon: Float,
    zoom: Float,
    width: Float,
    height: Float
): Offset {
    val pxPerDeg = (width / 360f) * zoom
    val x = width / 2f + ((lon.toFloat() - centerLon) * pxPerDeg)
    val y = height / 2f - ((lat.toFloat() - centerLat) * pxPerDeg * 1.15f)
    return Offset(x, y)
}
