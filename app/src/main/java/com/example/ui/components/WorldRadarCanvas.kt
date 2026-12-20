package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AirspaceHub
import com.example.data.model.AirportWaypoint
import com.example.data.model.FlightRouteItinerary
import com.example.data.model.FlightState
import com.example.data.model.GreatCircleMath
import com.example.data.model.LegStatus
import com.example.data.model.ProjectedAircraftState
import com.example.data.model.RealTimeFlightKinematics
import com.example.data.model.RegionalAirportBeacons
import com.example.data.model.TrailPoint
import com.example.data.model.UnitSystem
import com.example.data.model.VerticalTrend
import com.example.data.model.WeatherOverlayRepository
import com.example.ui.RadarFocusTarget
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.IndigoHighAlt
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RadarSweepCyan
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.radarTelemetryTypography
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun WorldRadarCanvas(
    flights: List<FlightState>,
    selectedFlight: FlightState?,
    selectedRoute: FlightRouteItinerary? = null,
    selectedHub: AirspaceHub,
    radarAnchorLat: Double,
    radarAnchorLon: Double,
    unitSystem: UnitSystem,
    pinnedIds: Set<String>,
    focusTarget: RadarFocusTarget?,
    darkTheme: Boolean,
    hasHudOverlay: Boolean,
    showWeatherOverlay: Boolean = false,
    regionalRangeNm: Int = 250,
    showAltitudeVectors: Boolean = true,
    showSpeedVectors: Boolean = true,
    lastUpdatedMs: Long = 0L,
    liveMotionEnabled: Boolean = true,
    bottomControlsExtraPaddingDp: Int = 0,
    onSelectFlight: (FlightState) -> Unit,
    onClearSelection: () -> Unit,
    onResetView: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val cameraZoom = remember { Animatable(selectedHub.zoomHint) }
    val cameraLon = remember { Animatable(selectedHub.centerLon.toFloat()) }
    val cameraLat = remember { Animatable(selectedHub.centerLat.toFloat()) }

    LaunchedEffect(focusTarget?.requestId) {
        focusTarget?.let { target ->
            val targetLat = target.latitude.toFloat().coerceIn(-75f, 75f)
            val targetLon = target.longitude.toFloat().coerceIn(-180f, 180f)
            val targetZoom = target.zoom.coerceIn(1f, 16f)
            val panSpec = tween<Float>(durationMillis = 620, easing = FastOutSlowInEasing)
            val zoomSpec = spring<Float>(
                dampingRatio = 0.88f,
                stiffness = Spring.StiffnessLow
            )
            coroutineScope {
                launch { cameraLat.animateTo(targetLat, animationSpec = panSpec) }
                launch { cameraLon.animateTo(targetLon, animationSpec = panSpec) }
                launch { cameraZoom.animateTo(targetZoom, animationSpec = zoomSpec) }
            }
        }
    }

    // Defer infinite animations until after the first frame commits so SurfaceSyncGroup finishes promptly,
    // and hold values in MutableFloatState so DrawScope reads them without triggering recomposition.
    var animationsActive by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        animationsActive = true
    }

    val sweepAngleState = remember { mutableFloatStateOf(0f) }
    val pulseFactorState = remember { mutableFloatStateOf(0.25f) }
    val liveElapsedSecState = remember { mutableFloatStateOf(0f) }
    var activeSweepState by remember { mutableStateOf<State<Float>>(sweepAngleState) }
    var activePulseState by remember { mutableStateOf<State<Float>>(pulseFactorState) }

    LaunchedEffect(selectedFlight?.icao24) {
        val sel = selectedFlight ?: return@LaunchedEffect
        val proj = RealTimeFlightKinematics.deadReckon(sel, liveElapsedSecState.floatValue.toDouble())
        val focus = RealTimeFlightKinematics.computeAircraftCameraFocus(
            aircraftLat = proj.latitude,
            aircraftLon = proj.longitude,
            currentZoom = cameraZoom.value
        )
        val panSpec = tween<Float>(durationMillis = 560, easing = FastOutSlowInEasing)
        val zoomSpec = spring<Float>(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessLow
        )
        coroutineScope {
            launch { cameraLat.animateTo(focus.centerLat, animationSpec = panSpec) }
            launch { cameraLon.animateTo(focus.centerLon, animationSpec = panSpec) }
            launch { cameraZoom.animateTo(focus.zoom, animationSpec = zoomSpec) }
        }
    }

    if (animationsActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "atc_radar_animations")
        activeSweepState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "atc_sweep_angle"
        )
        activePulseState = if (selectedFlight != null) {
            infiniteTransition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2100, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pulse_radius"
            )
        } else {
            pulseFactorState
        }
    }

    LaunchedEffect(animationsActive, liveMotionEnabled, lastUpdatedMs) {
        if (!animationsActive || !liveMotionEnabled || lastUpdatedMs <= 0L) {
            liveElapsedSecState.floatValue = 0f
            return@LaunchedEffect
        }
        while (isActive) {
            val elapsed = ((System.currentTimeMillis() - lastUpdatedMs) / 1000.0)
                .coerceIn(0.0, 25.0)
                .toFloat()
            liveElapsedSecState.floatValue = elapsed
            delay(100L)
        }
    }

    val textMeasurer = rememberTextMeasurer(cacheSize = 128)
    val oceanBg = if (darkTheme) Color(0xFF060B15) else Color(0xFFDCE9F7)
    val landFill = if (darkTheme) Color(0xFF0F1D32) else Color(0xFFF4F8FC)
    val landStroke = if (darkTheme) Color(0xFF284870) else Color(0xFF94B0CE)
    val gridLine = if (darkTheme) Color(0xFF15243A) else Color(0xFFC5D7EB)
    val equatorLine = if (darkTheme) Color(0xFF223C5E) else Color(0xFF9BB8D8)
    val labelBg = if (darkTheme) Color(0xED08101E) else Color(0xF5FFFFFF)
    val labelBorder = if (darkTheme) Color(0xFF3A5780) else Color(0xFF94A3B8)
    val labelFg = if (darkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val beaconColor = if (darkTheme) Color(0xFF67E8F9) else Color(0xFF0369A1)

    // Pre-allocated drawing resources to prevent Skia JNI / Path / Shader allocations inside DrawScope
    val mapPath = remember { Path() }
    val beaconPath = remember { Path() }
    val routePath = remember { Path() }
    val placedLabelBounds = remember { ArrayList<Rect>(32) }
    val planePathSmall = remember { buildCenteredPlanePath(9f * 0.9f) }
    val planePathMedium = remember { buildCenteredPlanePath(9f * 1.15f) }
    val planePathSelected = remember { buildCenteredPlanePath(9f * 1.55f) }

    val landStrokeStyle = remember { Stroke(width = 1.6f) }
    val beaconStrokeStyle = remember { Stroke(width = 1.4f) }
    val planeOutlineStroke = remember { Stroke(width = 1.2f) }
    val pulseStrokeStyle = remember { Stroke(width = 2.6f) }
    val outerRingStroke = remember { Stroke(width = 1.8f) }
    val dashRingStroke = remember {
        Stroke(width = 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 9f)))
    }
    val dashGlobalRingStroke = remember {
        Stroke(width = 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
    }
    val dashHeadingEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f)) }
    val dashCompletedLegEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) }
    val dashRemainingLegEffect = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) }

    val cachedSweepBrush = remember(darkTheme) {
        val maxAlpha = if (darkTheme) 0.16f else 0.12f
        Brush.sweepGradient(
            0.0f to Color.Transparent,
            0.84f to Color.Transparent,
            0.99f to RadarSweepCyan.copy(alpha = maxAlpha),
            1.0f to Color.Transparent,
            center = Offset.Zero
        )
    }
    val radarTypo = radarTelemetryTypography()
    val microTextStyle = radarTypo.radarMicro
    val callsignTextStyle = radarTypo.radarCallsign
    val telemetrySubStyle = radarTypo.radarSub

    val reflectivityCells = remember { WeatherOverlayRepository.generateRadarReflectivityCells() }
    val windVectors = remember { WeatherOverlayRepository.generateWindVectors() }
    val metarReports = remember { WeatherOverlayRepository.generateMetarReports() }

    val latestFlights by rememberUpdatedState(flights)
    val latestSelectedFlight by rememberUpdatedState(selectedFlight)
    val latestOnSelectFlight by rememberUpdatedState(onSelectFlight)
    val latestOnClearSelection by rememberUpdatedState(onClearSelection)

    val isRegionalMode = selectedHub != AirspaceHub.GLOBAL &&
        selectedHub != AirspaceHub.MILITARY &&
        selectedHub != AirspaceHub.EMERGENCY

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(oceanBg)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("radar_canvas")
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val newZoom = (cameraZoom.value * gestureZoom).coerceIn(1.0f, 18.0f)
                        val scalePxPerDeg = (w / 360f) * newZoom
                        val nextLon = (cameraLon.value - pan.x / scalePxPerDeg).coerceIn(-180f, 180f)
                        val nextLat = (cameraLat.value + pan.y / (scalePxPerDeg * 1.15f)).coerceIn(-75f, 75f)
                        coroutineScope.launch {
                            cameraZoom.snapTo(newZoom)
                            cameraLon.snapTo(nextLon)
                            cameraLat.snapTo(nextLat)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { tapOffset ->
                            if (size.width <= 0 || size.height <= 0) return@detectTapGestures
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val curZoom = cameraZoom.value
                            val curLon = cameraLon.value
                            val curLat = cameraLat.value
                            val pxPerDeg = (w / 360f) * curZoom
                            val tappedLon = (curLon + (tapOffset.x - w / 2f) / pxPerDeg).coerceIn(-180f, 180f)
                            val tappedLat = (curLat - (tapOffset.y - h / 2f) / (pxPerDeg * 1.15f)).coerceIn(-75f, 75f)
                            val nextZoom = (curZoom * 1.75f).coerceAtMost(16f)
                            val spec = tween<Float>(durationMillis = 380, easing = FastOutSlowInEasing)
                            coroutineScope.launch {
                                launch { cameraLon.animateTo(tappedLon, animationSpec = spec) }
                                launch { cameraLat.animateTo(tappedLat, animationSpec = spec) }
                                launch { cameraZoom.animateTo(nextZoom, animationSpec = spec) }
                            }
                        },
                        onTap = { tapOffset ->
                            if (size.width <= 0 || size.height <= 0) return@detectTapGestures
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val curZoom = cameraZoom.value
                            val curLon = cameraLon.value
                            val curLat = cameraLat.value
                            val hitRadiusPx = 48f
                            val elapsedSec = liveElapsedSecState.floatValue.toDouble()

                            var closest: FlightState? = null
                            var bestDist = hitRadiusPx
                            for (flight in latestFlights) {
                                val proj = RealTimeFlightKinematics.deadReckon(flight, elapsedSec)
                                val pt = projectLatLon(
                                    lat = proj.latitude,
                                    lon = proj.longitude,
                                    centerLat = curLat,
                                    centerLon = curLon,
                                    zoom = curZoom,
                                    width = w,
                                    height = h
                                )
                                if (pt.x in -50f..(w + 50f) && pt.y in -50f..(h + 50f)) {
                                    val dist = hypot(pt.x - tapOffset.x, pt.y - tapOffset.y)
                                    if (dist < bestDist) {
                                        bestDist = dist
                                        closest = flight
                                    }
                                }
                            }
                            if (closest != null) {
                                if (closest.icao24.equals(latestSelectedFlight?.icao24, ignoreCase = true)) {
                                    val proj = RealTimeFlightKinematics.deadReckon(closest, elapsedSec)
                                    val focus = RealTimeFlightKinematics.computeAircraftCameraFocus(
                                        aircraftLat = proj.latitude,
                                        aircraftLon = proj.longitude,
                                        currentZoom = cameraZoom.value
                                    )
                                    val panSpec = tween<Float>(durationMillis = 520, easing = FastOutSlowInEasing)
                                    val zoomSpec = spring<Float>(
                                        dampingRatio = 0.88f,
                                        stiffness = Spring.StiffnessLow
                                    )
                                    coroutineScope.launch {
                                        launch { cameraLat.animateTo(focus.centerLat, animationSpec = panSpec) }
                                        launch { cameraLon.animateTo(focus.centerLon, animationSpec = panSpec) }
                                        launch { cameraZoom.animateTo(focus.zoom, animationSpec = zoomSpec) }
                                    }
                                }
                                latestOnSelectFlight(closest)
                            } else {
                                latestOnClearSelection()
                            }
                        }
                    )
                }
        ) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val zoom = cameraZoom.value
            val centerLon = cameraLon.value
            val centerLat = cameraLat.value
            val sweepAngle = activeSweepState.value
            val elapsedSec = liveElapsedSecState.floatValue.toDouble()
            placedLabelBounds.clear()

            // 1. Graticule lines (finer intervals as zoom increases)
            val stepDeg = when {
                zoom >= 6.0f -> 5
                zoom >= 3.0f -> 10
                else -> 30
            }
            for (lon in -180..180 step stepDeg) {
                val x = projectLon(lon.toDouble(), centerLon, zoom, w)
                if (x in -10f..(w + 10f)) {
                    drawLine(
                        color = if (lon == 0) equatorLine else gridLine,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = if (lon == 0) 1.5f else 1f
                    )
                }
            }
            for (lat in -75..75 step stepDeg) {
                val y = projectLat(lat.toDouble(), centerLat, zoom, w, h)
                if (y in -10f..(h + 10f)) {
                    drawLine(
                        color = if (lat == 0) equatorLine else gridLine,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (lat == 0) 1.8f else 1f
                    )
                }
            }

            // 2. Continent vector polygons (reusing pre-allocated mapPath)
            for (poly in WorldMapData.continents) {
                if (poly.isEmpty()) continue
                mapPath.reset()
                poly.forEachIndexed { idx, (lat, lon) ->
                    val pt = projectLatLon(lat, lon, centerLat, centerLon, zoom, w, h)
                    if (idx == 0) mapPath.moveTo(pt.x, pt.y) else mapPath.lineTo(pt.x, pt.y)
                }
                mapPath.close()
                drawPath(path = mapPath, color = landFill)
                drawPath(path = mapPath, color = landStroke, style = landStrokeStyle)
            }

            // 2.5 Weather Overlay Layer (Reflectivity dBZ, Wind Vectors, METAR)
            if (showWeatherOverlay) {
                for (cell in reflectivityCells) {
                    val pt = projectLatLon(cell.latitude, cell.longitude, centerLat, centerLon, zoom, w, h)
                    if (pt.x < -300f || pt.x > w + 300f || pt.y < -300f || pt.y > h + 300f) continue
                    val radiusPx = (cell.radiusKm / 111.0) * ((w / 360.0) * zoom) * 1.15
                    val color = when {
                        cell.dbzIntensity >= 50f -> SquawkRed.copy(alpha = 0.42f)
                        cell.dbzIntensity >= 40f -> AmberAltitude.copy(alpha = 0.38f)
                        cell.dbzIntensity >= 30f -> SkyCyan.copy(alpha = 0.32f)
                        else -> EmeraldAirborne.copy(alpha = 0.28f)
                    }
                    drawCircle(color = color, radius = radiusPx.toFloat(), center = pt)
                }

                for (vec in windVectors) {
                    val pt = projectLatLon(vec.latitude, vec.longitude, centerLat, centerLon, zoom, w, h)
                    if (pt.x < -50f || pt.x > w + 50f || pt.y < -50f || pt.y > h + 50f) continue
                    val rad = Math.toRadians((vec.directionDeg - 90f).toDouble())
                    val len = (vec.speedKnots * 0.75f).coerceIn(10f, 32f)
                    val endPt = Offset(pt.x + (cos(rad) * len).toFloat(), pt.y + (sin(rad) * len).toFloat())
                    drawLine(color = SkyCyan.copy(alpha = 0.7f), start = pt, end = endPt, strokeWidth = 1.6f)
                    drawCircle(color = SkyCyan, radius = 2f, center = endPt)
                }

                for (metar in metarReports) {
                    val pt = projectLatLon(metar.latitude, metar.longitude, centerLat, centerLon, zoom, w, h)
                    if (pt.x < -30f || pt.x > w + 30f || pt.y < -30f || pt.y > h + 30f) continue
                    val badgeColor = metar.flightCategory.color
                    drawCircle(color = badgeColor.copy(alpha = 0.3f), radius = 12f, center = pt)
                    drawCircle(color = badgeColor, radius = 5f, center = pt)
                    drawCallsignTag(
                        textMeasurer = textMeasurer,
                        textStyle = callsignTextStyle,
                        label = "${metar.airportCode} ${metar.flightCategory.code} ${metar.tempC}°C",
                        anchor = pt + Offset(10f, 6f),
                        bgColor = labelBg,
                        textColor = badgeColor
                    )
                }
            }

            // 3. Regional ATC Range Rings + Rotating Sweep + Compass Rose
            val radarCenterPt = if (isRegionalMode) {
                projectLatLon(radarAnchorLat, radarAnchorLon, centerLat, centerLon, zoom, w, h)
            } else {
                Offset(w / 2f, h / 2f)
            }

            val pxPerDegLon = (w / 360f) * zoom
            val pxPerDegLat = pxPerDegLon * 1.15f
            val cosLat = cos(Math.toRadians(radarAnchorLat)).coerceAtLeast(0.25).toFloat()

            if (isRegionalMode) {
                val ringDistancesNm = when {
                    regionalRangeNm <= 50 -> listOf(10, 25, 35, 50)
                    regionalRangeNm <= 100 -> listOf(25, 50, 75, 100)
                    regionalRangeNm <= 150 -> listOf(35, 75, 110, 150)
                    else -> listOf(50, 100, 150, 250)
                }
                val maxRangeNm = ringDistancesNm.last().toFloat()
                val maxLatDeg = maxRangeNm / 60f
                val maxRx = (maxLatDeg / cosLat) * pxPerDegLon
                val maxRy = maxLatDeg * pxPerDegLat

                drawRadarSweep(
                    center = radarCenterPt,
                    radiusX = maxRx,
                    radiusY = maxRy,
                    sweepAngle = sweepAngle,
                    sweepBrush = cachedSweepBrush,
                    darkTheme = darkTheme
                )

                // Subtle 30-degree regional ATC radial azimuth lines
                for (deg in 0 until 360 step 30) {
                    val rad = Math.toRadians((deg - 90).toDouble())
                    drawLine(
                        color = RadarSweepCyan.copy(alpha = if (darkTheme) 0.11f else 0.15f),
                        start = radarCenterPt,
                        end = Offset(
                            x = radarCenterPt.x + (cos(rad) * maxRx).toFloat(),
                            y = radarCenterPt.y + (sin(rad) * maxRy).toFloat()
                        ),
                        strokeWidth = 1f
                    )
                }

                ringDistancesNm.forEachIndexed { idx, nm ->
                    val latDeg = nm / 60f
                    val rx = (latDeg / cosLat) * pxPerDegLon
                    val ry = latDeg * pxPerDegLat
                    val isOuter = idx == ringDistancesNm.lastIndex
                    drawOval(
                        color = RadarSweepCyan.copy(
                            alpha = if (isOuter) {
                                if (darkTheme) 0.42f else 0.48f
                            } else {
                                if (darkTheme) 0.19f else 0.25f
                            }
                        ),
                        topLeft = Offset(radarCenterPt.x - rx, radarCenterPt.y - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = if (isOuter) outerRingStroke else dashRingStroke
                    )

                    val ringLabel = if (unitSystem == UnitSystem.AVIATION) {
                        "$nm NM"
                    } else {
                        "${(nm * 1.852).toInt()} km"
                    }
                    drawMicroLabel(
                        textMeasurer = textMeasurer,
                        textStyle = microTextStyle,
                        text = ringLabel,
                        anchor = Offset(radarCenterPt.x + 6f, radarCenterPt.y - ry - 14f),
                        color = RadarSweepCyan.copy(alpha = 0.9f)
                    )
                }

                for (deg in 0 until 360 step 15) {
                    val rad = Math.toRadians((deg - 90).toDouble())
                    val isCardinal = deg % 90 == 0
                    val innerFactor = if (isCardinal) 0.92f else 0.96f
                    val p1 = Offset(
                        x = radarCenterPt.x + (cos(rad) * maxRx * innerFactor).toFloat(),
                        y = radarCenterPt.y + (sin(rad) * maxRy * innerFactor).toFloat()
                    )
                    val p2 = Offset(
                        x = radarCenterPt.x + (cos(rad) * maxRx).toFloat(),
                        y = radarCenterPt.y + (sin(rad) * maxRy).toFloat()
                    )
                    drawLine(
                        color = RadarSweepCyan.copy(alpha = if (isCardinal) 0.72f else 0.32f),
                        start = p1,
                        end = p2,
                        strokeWidth = if (isCardinal) 2.2f else 1.2f
                    )
                    if (isCardinal) {
                        val cardinalLabel = when (deg) {
                            0 -> "N"
                            90 -> "E"
                            180 -> "S"
                            else -> "W"
                        }
                        drawMicroLabel(
                            textMeasurer = textMeasurer,
                            textStyle = microTextStyle,
                            text = cardinalLabel,
                            anchor = Offset(
                                x = radarCenterPt.x + (cos(rad) * maxRx * 1.04f).toFloat() - 5f,
                                y = radarCenterPt.y + (sin(rad) * maxRy * 1.04f).toFloat() - 7f
                            ),
                            color = SkyCyan
                        )
                    }
                }

                drawLine(
                    color = SkyCyan.copy(alpha = 0.65f),
                    start = Offset(radarCenterPt.x - 14f, radarCenterPt.y),
                    end = Offset(radarCenterPt.x + 14f, radarCenterPt.y),
                    strokeWidth = 1.8f
                )
                drawLine(
                    color = SkyCyan.copy(alpha = 0.65f),
                    start = Offset(radarCenterPt.x, radarCenterPt.y - 14f),
                    end = Offset(radarCenterPt.x, radarCenterPt.y + 14f),
                    strokeWidth = 1.8f
                )
            } else {
                val maxRing = minOf(w, h) * 0.42f
                drawRadarSweep(
                    center = radarCenterPt,
                    radiusX = maxRing,
                    radiusY = maxRing,
                    sweepAngle = sweepAngle,
                    sweepBrush = cachedSweepBrush,
                    darkTheme = darkTheme
                )
                val ringColor = RadarSweepCyan.copy(alpha = if (darkTheme) 0.10f else 0.16f)
                drawCircle(color = ringColor, radius = maxRing * 0.35f, center = radarCenterPt, style = dashGlobalRingStroke)
                drawCircle(color = ringColor, radius = maxRing * 0.70f, center = radarCenterPt, style = dashGlobalRingStroke)
                drawCircle(color = ringColor, radius = maxRing, center = radarCenterPt, style = dashGlobalRingStroke)
            }

            // 4. Airport / VOR Beacons (visible when zoomed in or in regional mode)
            if (zoom >= 2.2f || isRegionalMode) {
                for (airport in RegionalAirportBeacons.majorHubs) {
                    val aptPos = projectLatLon(airport.latitude, airport.longitude, centerLat, centerLon, zoom, w, h)
                    if (aptPos.x < -30f || aptPos.x > w + 30f || aptPos.y < -30f || aptPos.y > h + 30f) continue
                    drawAirportBeacon(
                        center = aptPos,
                        color = beaconColor,
                        reusablePath = beaconPath,
                        stroke = beaconStrokeStyle,
                        textMeasurer = textMeasurer,
                        textStyle = microTextStyle,
                        code = airport.code,
                        labelBg = labelBg
                    )
                }
            }

            // 5. Aircraft markers with real-time dead-reckoning, 2.5D altitude vectors & ground speed vectors
            val selectedId = selectedFlight?.icao24?.lowercase()
            val largeIcons = zoom > 3f
            val planePath = if (largeIcons) planePathMedium else planePathSmall
            val iconScale = if (largeIcons) 1.15f else 0.9f
            val showDataTags = zoom >= 2.6f || isRegionalMode
            var dataTagCount = 0

            for (flight in flights) {
                if (flight.icao24.lowercase() == selectedId) continue
                val proj = RealTimeFlightKinematics.deadReckon(flight, elapsedSec)
                val pos = projectLatLon(proj.latitude, proj.longitude, centerLat, centerLon, zoom, w, h)
                if (pos.x < -36f || pos.x > w + 36f || pos.y < -36f || pos.y > h + 36f) continue

                val markerColor = flightMarkerColor(flight)
                val isPinned = pinnedIds.contains(flight.icao24.lowercase())

                // 2.5D Altitude Vector stem + Ground shadow + Climb/Descent trend indicator
                if (showAltitudeVectors && !flight.onGround && (isRegionalMode || zoom >= 2.2f || isPinned)) {
                    drawAltitudeVectorStem(
                        aircraftPos = pos,
                        proj = proj,
                        zoom = zoom,
                        accentColor = markerColor,
                        isSelected = false
                    )
                }

                // Real-time Ground Speed Velocity Vector ray with 1-minute predictive tick
                if (showSpeedVectors && !flight.onGround && (isRegionalMode || zoom >= 2.0f || isPinned)) {
                    drawGroundSpeedVector(
                        pos = pos,
                        proj = proj,
                        centerLat = centerLat,
                        centerLon = centerLon,
                        zoom = zoom,
                        width = w,
                        height = h,
                        color = markerColor,
                        isSelected = false
                    )
                }

                drawAircraftSilhouette(
                    center = pos,
                    headingDeg = flight.trueTrackDeg ?: 0f,
                    color = markerColor,
                    scale = iconScale,
                    centeredPlanePath = planePath,
                    outlineStroke = planeOutlineStroke,
                    isHighlighted = isPinned
                )

                if ((showDataTags && dataTagCount < 28) || isPinned) {
                    val primaryLine = flight.displayCallsign
                    val secondaryLine = if ((zoom >= 3.2f || isRegionalMode) && (showAltitudeVectors || showSpeedVectors)) {
                        "${proj.flightLevelLabel}${proj.trendGlyph} • ${proj.formatCompactSpeed(unitSystem)}"
                    } else null
                    val tagPlaced = drawAtcDataBlockIfClear(
                        textMeasurer = textMeasurer,
                        titleStyle = callsignTextStyle,
                        subStyle = telemetrySubStyle,
                        title = primaryLine,
                        subtitle = secondaryLine,
                        anchor = pos + Offset(13f, -15f),
                        bgColor = labelBg,
                        borderColor = if (isPinned) SkyCyan.copy(alpha = 0.85f) else labelBorder,
                        titleColor = if (isPinned) SkyCyan else labelFg,
                        subtitleColor = markerColor,
                        placedBounds = placedLabelBounds,
                        forceDraw = isPinned
                    )
                    if (tagPlaced) dataTagCount++
                }
            }

            // 6. Selected flight great-circle route, trail, altitude vector, ground speed vector, pulse ring, and prominent tag
            selectedFlight?.let { sel ->
                val pulseRadiusFactor = activePulseState.value
                val selProj = RealTimeFlightKinematics.deadReckon(sel, elapsedSec)
                val selPos = projectLatLon(selProj.latitude, selProj.longitude, centerLat, centerLon, zoom, w, h)
                val selColor = flightMarkerColor(sel)

                selectedRoute?.let { route ->
                    drawSelectedFlightRoute(
                        route = route,
                        aircraft = sel.copy(latitude = selProj.latitude, longitude = selProj.longitude),
                        centerLat = centerLat,
                        centerLon = centerLon,
                        zoom = zoom,
                        width = w,
                        height = h,
                        pulseFactor = pulseRadiusFactor,
                        reusablePath = routePath,
                        completedLegEffect = dashCompletedLegEffect,
                        remainingLegEffect = dashRemainingLegEffect,
                        textMeasurer = textMeasurer,
                        callsignStyle = callsignTextStyle,
                        labelBg = labelBg
                    )
                }

                if (sel.trail.size >= 2) {
                    drawGreatCirclePathPoints(
                        points = sel.trail,
                        centerLat = centerLat,
                        centerLon = centerLon,
                        zoom = zoom,
                        width = w,
                        height = h,
                        reusablePath = routePath,
                        color = RadarSweepCyan.copy(alpha = 0.88f),
                        strokeWidth = 3.5f
                    )
                }

                if (showAltitudeVectors && !sel.onGround) {
                    drawAltitudeVectorStem(
                        aircraftPos = selPos,
                        proj = selProj,
                        zoom = zoom,
                        accentColor = selColor,
                        isSelected = true
                    )
                }

                if (showSpeedVectors && !sel.onGround) {
                    drawGroundSpeedVector(
                        pos = selPos,
                        proj = selProj,
                        centerLat = centerLat,
                        centerLon = centerLon,
                        zoom = zoom,
                        width = w,
                        height = h,
                        color = SkyCyan,
                        isSelected = true
                    )
                } else {
                    sel.trueTrackDeg?.let { hdg ->
                        val rad = Math.toRadians((hdg - 90f).toDouble())
                        val projEnd = Offset(
                            x = selPos.x + (cos(rad) * 145f).toFloat(),
                            y = selPos.y + (sin(rad) * 145f).toFloat()
                        )
                        drawLine(
                            color = SkyCyan.copy(alpha = 0.65f),
                            start = selPos,
                            end = projEnd,
                            strokeWidth = 2.2f,
                            pathEffect = dashHeadingEffect
                        )
                    }
                }

                drawCircle(
                    color = selColor.copy(alpha = (1f - pulseRadiusFactor) * 0.65f),
                    radius = 16f + 36f * pulseRadiusFactor,
                    center = selPos,
                    style = pulseStrokeStyle
                )

                drawAircraftSilhouette(
                    center = selPos,
                    headingDeg = sel.trueTrackDeg ?: 0f,
                    color = Color.White,
                    scale = 1.55f,
                    centeredPlanePath = planePathSelected,
                    outlineStroke = planeOutlineStroke,
                    isHighlighted = true,
                    accentRingColor = selColor
                )

                drawCallsignTag(
                    textMeasurer = textMeasurer,
                    textStyle = callsignTextStyle,
                    label = "${sel.displayCallsign} • ${selProj.flightLevelLabel}${selProj.trendGlyph} • ${selProj.formatCompactSpeed(unitSystem)}",
                    anchor = selPos + Offset(18f, -16f),
                    bgColor = selColor,
                    textColor = Color(0xFF070B14)
                )
            }
        }

        // Floating Zoom & Recenter Controls (shifts up cleanly if target HUD card or VSD strip is visible)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 14.dp,
                    bottom = if (hasHudOverlay) 168.dp else (18 + bottomControlsExtraPaddingDp).dp
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = {
                    val target = (cameraZoom.targetValue * 1.45f).coerceAtMost(18f)
                    coroutineScope.launch {
                        cameraZoom.animateTo(
                            target,
                            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                        )
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("radar_zoom_in_button"),
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cd_zoom_in))
            }

            FilledTonalIconButton(
                onClick = {
                    val target = (cameraZoom.targetValue / 1.45f).coerceAtLeast(1f)
                    coroutineScope.launch {
                        cameraZoom.animateTo(
                            target,
                            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                        )
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("radar_zoom_out_button"),
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.cd_zoom_out))
            }

            FilledTonalIconButton(
                onClick = onResetView,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("radar_reset_button"),
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = stringResource(R.string.cd_reset_view))
            }
        }
    }
}

private fun buildCenteredPlanePath(s: Float): Path = Path().apply {
    moveTo(0f, -s * 1.15f)
    lineTo(s * 0.18f, -s * 0.35f)
    lineTo(s * 1.05f, s * 0.25f)
    lineTo(s * 1.05f, s * 0.48f)
    lineTo(s * 0.18f, s * 0.20f)
    lineTo(s * 0.14f, s * 0.72f)
    lineTo(s * 0.48f, s * 0.98f)
    lineTo(s * 0.48f, s * 1.12f)
    lineTo(0f, s * 0.95f)
    lineTo(-s * 0.48f, s * 1.12f)
    lineTo(-s * 0.48f, s * 0.98f)
    lineTo(-s * 0.14f, s * 0.72f)
    lineTo(-s * 0.18f, s * 0.20f)
    lineTo(-s * 1.05f, s * 0.48f)
    lineTo(-s * 1.05f, s * 0.25f)
    lineTo(-s * 0.18f, -s * 0.35f)
    close()
}

fun flightMarkerColor(flight: FlightState): Color {
    if (flight.isEmergencySquawk) return SquawkRed
    if (flight.isMilitary) return AmberAltitude
    if (flight.onGround) return Color(0xFF64748B)
    val altFt = flight.altitudeFeet ?: 15_000
    return when {
        altFt < 10_000 -> EmeraldAirborne
        altFt < 28_000 -> SkyCyan
        else -> IndigoHighAlt
    }
}

private fun projectLon(lon: Double, centerLon: Float, zoom: Float, width: Float): Float {
    val pxPerDeg = (width / 360f) * zoom
    return width / 2f + ((lon.toFloat() - centerLon) * pxPerDeg)
}

private fun projectLat(lat: Double, centerLat: Float, zoom: Float, width: Float, height: Float): Float {
    val pxPerDegLat = (width / 360f) * zoom * 1.15f
    return height / 2f - ((lat.toFloat() - centerLat) * pxPerDegLat)
}

private fun projectLatLon(
    lat: Double,
    lon: Double,
    centerLat: Float,
    centerLon: Float,
    zoom: Float,
    width: Float,
    height: Float
): Offset {
    return Offset(
        x = projectLon(lon, centerLon, zoom, width),
        y = projectLat(lat, centerLat, zoom, width, height)
    )
}

private fun DrawScope.drawRadarSweep(
    center: Offset,
    radiusX: Float,
    radiusY: Float,
    sweepAngle: Float,
    sweepBrush: Brush,
    darkTheme: Boolean
) {
    if (radiusX <= 2f || radiusY <= 2f) return
    val beamColor = RadarSweepCyan
    val rad = Math.toRadians((sweepAngle - 90f).toDouble())
    val endPt = Offset(
        x = center.x + (cos(rad) * radiusX).toFloat(),
        y = center.y + (sin(rad) * radiusY).toFloat()
    )

    translate(left = center.x, top = center.y) {
        scale(
            scaleX = 1f,
            scaleY = (radiusY / radiusX).coerceIn(0.25f, 2.0f),
            pivot = Offset.Zero
        ) {
            rotate(degrees = sweepAngle - 90f, pivot = Offset.Zero) {
                drawCircle(
                    brush = sweepBrush,
                    radius = radiusX,
                    center = Offset.Zero
                )
            }
        }
    }

    drawLine(
        color = beamColor.copy(alpha = if (darkTheme) 0.42f else 0.35f),
        start = center,
        end = endPt,
        strokeWidth = 1.6f
    )
}

private fun DrawScope.drawAirportBeacon(
    center: Offset,
    color: Color,
    reusablePath: Path,
    stroke: Stroke,
    textMeasurer: TextMeasurer,
    textStyle: TextStyle,
    code: String,
    labelBg: Color
) {
    val r = 6.5f
    reusablePath.reset()
    reusablePath.moveTo(center.x, center.y - r)
    reusablePath.lineTo(center.x + r, center.y)
    reusablePath.lineTo(center.x, center.y + r)
    reusablePath.lineTo(center.x - r, center.y)
    reusablePath.close()

    drawPath(path = reusablePath, color = color.copy(alpha = 0.25f))
    drawPath(path = reusablePath, color = color.copy(alpha = 0.92f), style = stroke)
    drawMicroLabel(
        textMeasurer = textMeasurer,
        textStyle = textStyle,
        text = code,
        anchor = center + Offset(9f, -10f),
        color = color,
        bgColor = labelBg
    )
}

private fun DrawScope.drawMicroLabel(
    textMeasurer: TextMeasurer,
    textStyle: TextStyle,
    text: String,
    anchor: Offset,
    color: Color,
    bgColor: Color? = null
) {
    val result = textMeasurer.measure(
        text = text,
        style = textStyle
    )
    val snapped = Offset(anchor.x.roundToInt().toFloat(), anchor.y.roundToInt().toFloat())
    if (bgColor != null) {
        val padX = 5f
        val padY = 2f
        drawRoundRect(
            color = bgColor,
            topLeft = snapped,
            size = Size(result.size.width + padX * 2f, result.size.height + padY * 2f),
            cornerRadius = CornerRadius(5f, 5f)
        )
        drawText(
            textLayoutResult = result,
            color = color,
            topLeft = snapped + Offset(padX, padY)
        )
    } else {
        drawText(
            textLayoutResult = result,
            color = color,
            topLeft = snapped
        )
    }
}

private fun DrawScope.drawAircraftSilhouette(
    center: Offset,
    headingDeg: Float,
    color: Color,
    scale: Float,
    centeredPlanePath: Path,
    outlineStroke: Stroke,
    isHighlighted: Boolean,
    accentRingColor: Color? = null
) {
    if (accentRingColor != null) {
        drawCircle(
            color = accentRingColor.copy(alpha = 0.25f),
            radius = 18f * scale,
            center = center
        )
    } else if (isHighlighted) {
        drawCircle(
            color = color.copy(alpha = 0.28f),
            radius = 14f * scale,
            center = center
        )
    }

    translate(left = center.x, top = center.y) {
        rotate(degrees = headingDeg, pivot = Offset.Zero) {
            drawPath(path = centeredPlanePath, color = color)
            drawPath(
                path = centeredPlanePath,
                color = Color(0xAA070B14),
                style = outlineStroke
            )
        }
    }
}

private fun DrawScope.drawAltitudeVectorStem(
    aircraftPos: Offset,
    proj: ProjectedAircraftState,
    zoom: Float,
    accentColor: Color,
    isSelected: Boolean
) {
    val altFt = (proj.altitudeFeet ?: 0).coerceAtLeast(0)
    val altRatio = (altFt / 45_000f).coerceIn(0.08f, 1.0f)
    val maxStemPx = (20f + zoom * 2.8f).coerceIn(20f, 44f)
    val stemPx = altRatio * maxStemPx
    val groundFootprint = Offset(aircraftPos.x, aircraftPos.y + stemPx)

    // Surface shadow footprint dot & ring directly beneath aircraft
    drawCircle(
        color = accentColor.copy(alpha = if (isSelected) 0.35f else 0.22f),
        radius = if (isSelected) 5.5f else 3.8f,
        center = groundFootprint
    )
    drawCircle(
        color = accentColor.copy(alpha = if (isSelected) 0.85f else 0.65f),
        radius = if (isSelected) 2.6f else 1.8f,
        center = groundFootprint
    )

    // Vertical 2.5D altitude stem from surface shadow up to aircraft
    drawLine(
        color = accentColor.copy(alpha = if (isSelected) 0.82f else 0.48f),
        start = groundFootprint,
        end = aircraftPos,
        strokeWidth = if (isSelected) 2.2f else 1.3f,
        cap = StrokeCap.Round
    )

    // Climb / Descent vertical-rate vector arrow offset cleanly to the left of aircraft
    if (proj.verticalTrend != VerticalTrend.LEVEL) {
        val dir = if (proj.verticalTrend == VerticalTrend.CLIMBING) -1f else 1f
        val vrMag = (abs(proj.verticalRateFpm ?: 1000) / 2500f).coerceIn(0.4f, 1.0f)
        val arrowLen = (11f + vrMag * 12f)
        val xOff = aircraftPos.x - (if (isSelected) 16f else 12f)
        val startY = aircraftPos.y
        val tipY = aircraftPos.y + dir * arrowLen
        val arrowColor = if (proj.verticalTrend == VerticalTrend.CLIMBING) EmeraldAirborne else AmberAltitude
        drawLine(
            color = arrowColor.copy(alpha = 0.92f),
            start = Offset(xOff, startY),
            end = Offset(xOff, tipY),
            strokeWidth = if (isSelected) 2.2f else 1.6f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = arrowColor,
            start = Offset(xOff, tipY),
            end = Offset(xOff - 3.6f, tipY - dir * 4.2f),
            strokeWidth = if (isSelected) 2.0f else 1.5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = arrowColor,
            start = Offset(xOff, tipY),
            end = Offset(xOff + 3.6f, tipY - dir * 4.2f),
            strokeWidth = if (isSelected) 2.0f else 1.5f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawGroundSpeedVector(
    pos: Offset,
    proj: ProjectedAircraftState,
    centerLat: Float,
    centerLon: Float,
    zoom: Float,
    width: Float,
    height: Float,
    color: Color,
    isSelected: Boolean
) {
    val hdg = proj.flight.trueTrackDeg ?: return
    val speedMps = proj.flight.velocityMps ?: return
    if (speedMps < 15.0) return

    val lookaheadSec = if (isSelected) 180.0 else 90.0
    val (predLat, predLon) = RealTimeFlightKinematics.predictPosition(
        latitude = proj.latitude,
        longitude = proj.longitude,
        velocityMps = speedMps,
        trueTrackDeg = hdg,
        aheadSec = lookaheadSec
    )
    val rawEnd = projectLatLon(predLat, predLon, centerLat, centerLon, zoom, width, height)
    val dx = rawEnd.x - pos.x
    val dy = rawEnd.y - pos.y
    val rawLen = hypot(dx, dy).coerceAtLeast(0.01f)
    val minLen = if (isSelected) 48f else 14f
    val maxLen = if (isSelected) 145f else 64f
    val clampedLen = rawLen.coerceIn(minLen, maxLen)
    val ux = dx / rawLen
    val uy = dy / rawLen
    val endPt = Offset(pos.x + ux * clampedLen, pos.y + uy * clampedLen)

    drawLine(
        color = color.copy(alpha = if (isSelected) 0.85f else 0.65f),
        start = pos,
        end = endPt,
        strokeWidth = if (isSelected) 2.4f else 1.6f,
        cap = StrokeCap.Round
    )

    // Speed-vector midpoint tick + terminal dot (marks 1m / 2m predictive interval)
    val midPt = Offset(pos.x + ux * (clampedLen * 0.5f), pos.y + uy * (clampedLen * 0.5f))
    val perpX = -uy * (if (isSelected) 4f else 2.6f)
    val perpY = ux * (if (isSelected) 4f else 2.6f)
    drawLine(
        color = color.copy(alpha = 0.85f),
        start = Offset(midPt.x - perpX, midPt.y - perpY),
        end = Offset(midPt.x + perpX, midPt.y + perpY),
        strokeWidth = 1.4f
    )
    drawCircle(
        color = color,
        radius = if (isSelected) 3.2f else 2.1f,
        center = endPt
    )
}

private fun DrawScope.drawAtcDataBlockIfClear(
    textMeasurer: TextMeasurer,
    titleStyle: TextStyle,
    subStyle: TextStyle,
    title: String,
    subtitle: String?,
    anchor: Offset,
    bgColor: Color,
    borderColor: Color,
    titleColor: Color,
    subtitleColor: Color,
    placedBounds: MutableList<Rect>,
    forceDraw: Boolean
): Boolean {
    val titleLayout = textMeasurer.measure(text = title, style = titleStyle)
    val subLayout = subtitle?.let { textMeasurer.measure(text = it, style = subStyle) }

    val contentWidth = maxOf(titleLayout.size.width, subLayout?.size?.width ?: 0)
    val contentHeight = titleLayout.size.height + (subLayout?.size?.height?.plus(2) ?: 0)
    val padX = 8f
    val padY = 4f
    val snappedX = anchor.x.roundToInt().toFloat()
    val snappedY = anchor.y.roundToInt().toFloat()
    val boxRect = Rect(
        left = snappedX,
        top = snappedY,
        right = snappedX + contentWidth + padX * 2f,
        bottom = snappedY + contentHeight + padY * 2f
    )

    if (!forceDraw) {
        val padded = Rect(boxRect.left - 5f, boxRect.top - 5f, boxRect.right + 5f, boxRect.bottom + 5f)
        for (existing in placedBounds) {
            if (padded.overlaps(existing)) return false
        }
    }

    drawRoundRect(
        color = bgColor,
        topLeft = Offset(boxRect.left, boxRect.top),
        size = Size(boxRect.width, boxRect.height),
        cornerRadius = CornerRadius(7f, 7f)
    )
    drawRoundRect(
        color = borderColor,
        topLeft = Offset(boxRect.left, boxRect.top),
        size = Size(boxRect.width, boxRect.height),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(width = 1.2f)
    )
    drawText(
        textLayoutResult = titleLayout,
        color = titleColor,
        topLeft = Offset(boxRect.left + padX, boxRect.top + padY)
    )
    subLayout?.let { sub ->
        drawText(
            textLayoutResult = sub,
            color = subtitleColor,
            topLeft = Offset(boxRect.left + padX, boxRect.top + padY + titleLayout.size.height + 2f)
        )
    }
    placedBounds.add(boxRect)
    return true
}

private fun DrawScope.drawCallsignTag(
    textMeasurer: TextMeasurer,
    textStyle: TextStyle,
    label: String,
    anchor: Offset,
    bgColor: Color,
    textColor: Color
) {
    val result = textMeasurer.measure(
        text = label,
        style = textStyle
    )
    val padX = 8f
    val padY = 4f
    val snapped = Offset(anchor.x.roundToInt().toFloat(), anchor.y.roundToInt().toFloat())
    val boxSize = Size(
        width = result.size.width + padX * 2,
        height = result.size.height + padY * 2
    )
    drawRoundRect(
        color = bgColor,
        topLeft = snapped,
        size = boxSize,
        cornerRadius = CornerRadius(7f, 7f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.28f),
        topLeft = snapped,
        size = boxSize,
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(width = 1.2f)
    )
    drawText(
        textLayoutResult = result,
        color = textColor,
        topLeft = snapped + Offset(padX, padY)
    )
}

private fun DrawScope.drawSelectedFlightRoute(
    route: FlightRouteItinerary,
    aircraft: FlightState,
    centerLat: Float,
    centerLon: Float,
    zoom: Float,
    width: Float,
    height: Float,
    pulseFactor: Float,
    reusablePath: Path,
    completedLegEffect: PathEffect,
    remainingLegEffect: PathEffect,
    textMeasurer: TextMeasurer,
    callsignStyle: TextStyle,
    labelBg: Color
) {
    route.legs.filter { it.status == LegStatus.COMPLETED_STOPOVER }.forEach { leg ->
        val oLat = leg.origin.latitude
        val oLon = leg.origin.longitude
        val dLat = leg.destination.latitude
        val dLon = leg.destination.longitude
        if (oLat != null && oLon != null && dLat != null && dLon != null) {
            val pts = GreatCircleMath.interpolateGreatCircle(oLat, oLon, dLat, dLon, segments = 24)
            drawGreatCirclePathPoints(
                points = pts,
                centerLat = centerLat,
                centerLon = centerLon,
                zoom = zoom,
                width = width,
                height = height,
                reusablePath = reusablePath,
                color = EmeraldAirborne.copy(alpha = 0.55f),
                strokeWidth = 2.4f,
                pathEffect = completedLegEffect
            )
        }
    }

    val activeOrig = route.activeLegOrigin ?: route.origin
    val activeDest = route.activeLegDestination ?: route.destination

    val origLat = activeOrig?.latitude
    val origLon = activeOrig?.longitude
    if (origLat != null && origLon != null) {
        val flownPts = GreatCircleMath.interpolateGreatCircle(
            lat1 = origLat,
            lon1 = origLon,
            lat2 = aircraft.latitude,
            lon2 = aircraft.longitude,
            segments = 24
        )
        drawGreatCirclePathPoints(
            points = flownPts,
            centerLat = centerLat,
            centerLon = centerLon,
            zoom = zoom,
            width = width,
            height = height,
            reusablePath = reusablePath,
            color = SkyCyan.copy(alpha = 0.72f),
            strokeWidth = 2.8f
        )
    }

    val destLat = activeDest?.latitude
    val destLon = activeDest?.longitude
    if (destLat != null && destLon != null) {
        val remPts = GreatCircleMath.interpolateGreatCircle(
            lat1 = aircraft.latitude,
            lon1 = aircraft.longitude,
            lat2 = destLat,
            lon2 = destLon,
            segments = 24
        )
        drawGreatCirclePathPoints(
            points = remPts,
            centerLat = centerLat,
            centerLon = centerLon,
            zoom = zoom,
            width = width,
            height = height,
            reusablePath = reusablePath,
            color = AmberAltitude.copy(alpha = 0.80f),
            strokeWidth = 2.6f,
            pathEffect = remainingLegEffect
        )

        if (remPts.size >= 2) {
            val dotIdx = ((remPts.lastIndex) * pulseFactor).toInt().coerceIn(0, remPts.lastIndex)
            val dotCoord = remPts[dotIdx]
            val dotPx = projectLatLon(dotCoord.latitude, dotCoord.longitude, centerLat, centerLon, zoom, width, height)
            drawCircle(
                color = AmberAltitude,
                radius = 4.5f,
                center = dotPx
            )
        }
    }

    route.origin?.let { wp ->
        drawRouteWaypointPin(
            waypoint = wp,
            badgePrefix = "DEP",
            color = EmeraldAirborne,
            centerLat = centerLat,
            centerLon = centerLon,
            zoom = zoom,
            width = width,
            height = height,
            textMeasurer = textMeasurer,
            callsignStyle = callsignStyle,
            labelBg = labelBg
        )
    }

    route.stopovers.forEachIndexed { idx, stop ->
        drawRouteWaypointPin(
            waypoint = stop,
            badgePrefix = "E${idx + 1}",
            color = IndigoHighAlt,
            centerLat = centerLat,
            centerLon = centerLon,
            zoom = zoom,
            width = width,
            height = height,
            textMeasurer = textMeasurer,
            callsignStyle = callsignStyle,
            labelBg = labelBg
        )
    }

    route.destination?.let { wp ->
        drawRouteWaypointPin(
            waypoint = wp,
            badgePrefix = "ARR",
            color = AmberAltitude,
            centerLat = centerLat,
            centerLon = centerLon,
            zoom = zoom,
            width = width,
            height = height,
            textMeasurer = textMeasurer,
            callsignStyle = callsignStyle,
            labelBg = labelBg
        )
    }
}

private fun DrawScope.drawRouteWaypointPin(
    waypoint: AirportWaypoint,
    badgePrefix: String,
    color: Color,
    centerLat: Float,
    centerLon: Float,
    zoom: Float,
    width: Float,
    height: Float,
    textMeasurer: TextMeasurer,
    callsignStyle: TextStyle,
    labelBg: Color
) {
    val lat = waypoint.latitude ?: return
    val lon = waypoint.longitude ?: return
    val pos = projectLatLon(lat, lon, centerLat, centerLon, zoom, width, height)
    if (pos.x < -80f || pos.x > width + 80f || pos.y < -80f || pos.y > height + 80f) return

    drawCircle(color = color.copy(alpha = 0.25f), radius = 14f, center = pos)
    drawCircle(color = color, radius = 6.5f, center = pos)
    drawCircle(color = Color(0xFF070B14), radius = 3f, center = pos)

    drawCallsignTag(
        textMeasurer = textMeasurer,
        textStyle = callsignStyle,
        label = "$badgePrefix ${waypoint.displayCode}",
        anchor = pos + Offset(10f, -10f),
        bgColor = labelBg,
        textColor = color
    )
}

private fun DrawScope.drawGreatCirclePathPoints(
    points: List<TrailPoint>,
    centerLat: Float,
    centerLon: Float,
    zoom: Float,
    width: Float,
    height: Float,
    reusablePath: Path,
    color: Color,
    strokeWidth: Float,
    pathEffect: PathEffect? = null
) {
    if (points.size < 2) return
    reusablePath.reset()
    var prevLon = points.first().longitude
    points.forEachIndexed { idx, tp ->
        val pt = projectLatLon(tp.latitude, tp.longitude, centerLat, centerLon, zoom, width, height)
        if (idx == 0 || abs(tp.longitude - prevLon) > 160.0) {
            reusablePath.moveTo(pt.x, pt.y)
        } else {
            reusablePath.lineTo(pt.x, pt.y)
        }
        prevLon = tp.longitude
    }
    drawPath(
        path = reusablePath,
        color = color,
        style = Stroke(width = strokeWidth, pathEffect = pathEffect)
    )
}
