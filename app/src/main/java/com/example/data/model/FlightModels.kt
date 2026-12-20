package com.example.data.model

import kotlin.math.roundToInt

enum class FlightPhase {
    CRUISE,
    CLIMBING,
    DESCENDING,
    APPROACH,
    GROUNDED,
    EMERGENCY
}

enum class UnitSystem {
    AVIATION,
    METRIC
}

enum class TextSizePreset(val scaleMultiplier: Float) {
    STANDARD(1.0f),
    LARGE(1.14f),
    EXTRA_LARGE(1.28f)
}

enum class FlightFilter {
    ALL,
    AIRBORNE,
    HIGH_ALTITUDE,
    CLIMBING,
    DESCENDING,
    MILITARY,
    EMERGENCY
}

enum class FlightSort {
    ALTITUDE_DESC,
    SPEED_DESC,
    CALLSIGN_ASC
}

enum class RadarStatusFilter {
    ALL,
    AIRBORNE,
    LANDED
}

data class RadarFilterCriteria(
    val status: RadarStatusFilter = RadarStatusFilter.ALL,
    val minAltitudeFeet: Int = MIN_ALTITUDE_FEET,
    val maxAltitudeFeet: Int = MAX_ALTITUDE_FEET,
    val minSpeedKnots: Int = MIN_SPEED_KNOTS,
    val maxSpeedKnots: Int = MAX_SPEED_KNOTS,
    val airlineCode: String = ""
) {
    val sanitizedAirline: String
        get() = sanitizeSearchToken(airlineCode)

    val hasAltitudeFilter: Boolean
        get() = minAltitudeFeet > MIN_ALTITUDE_FEET || maxAltitudeFeet < MAX_ALTITUDE_FEET

    val hasSpeedFilter: Boolean
        get() = minSpeedKnots > MIN_SPEED_KNOTS || maxSpeedKnots < MAX_SPEED_KNOTS

    val hasAirlineFilter: Boolean
        get() = sanitizedAirline.isNotEmpty()

    val isActive: Boolean
        get() = status != RadarStatusFilter.ALL || hasAltitudeFilter || hasSpeedFilter || hasAirlineFilter

    val activeFilterCount: Int
        get() = listOf(
            status != RadarStatusFilter.ALL,
            hasAltitudeFilter,
            hasSpeedFilter,
            hasAirlineFilter
        ).count { it }

    fun matches(flight: FlightState): Boolean {
        val isGrounded = flight.onGround || flight.flightPhase == FlightPhase.GROUNDED
        when (status) {
            RadarStatusFilter.ALL -> Unit
            RadarStatusFilter.AIRBORNE -> if (isGrounded) return false
            RadarStatusFilter.LANDED -> if (!isGrounded) return false
        }

        if (hasAltitudeFilter) {
            val altFt = if (isGrounded) 0 else (flight.altitudeFeet ?: return false)
            if (altFt < minAltitudeFeet) return false
            if (maxAltitudeFeet < MAX_ALTITUDE_FEET && altFt > maxAltitudeFeet) return false
        }

        if (hasSpeedFilter) {
            val spdKt = flight.groundSpeedKnots ?: return false
            if (spdKt < minSpeedKnots) return false
            if (maxSpeedKnots < MAX_SPEED_KNOTS && spdKt > maxSpeedKnots) return false
        }

        val token = sanitizedAirline
        if (token.isNotEmpty()) {
            val cs = flight.displayCallsign.uppercase()
            val reg = flight.registration?.uppercase().orEmpty()
            if (!cs.startsWith(token) && !cs.contains(token) && !reg.startsWith(token)) {
                return false
            }
        }

        return true
    }

    companion object {
        const val MIN_ALTITUDE_FEET = 0
        const val MAX_ALTITUDE_FEET = 50_000
        const val MIN_SPEED_KNOTS = 0
        const val MAX_SPEED_KNOTS = 700
    }
}

enum class AirspaceHub(
    val id: String,
    val centerLat: Double,
    val centerLon: Double,
    val radiusNm: Int,
    val zoomHint: Float
) {
    GLOBAL("global", 22.0, 12.0, 250, 1.0f),
    EUROPE("europe", 48.8566, 2.3522, 250, 3.8f),
    NORTH_AMERICA("north_america", 40.6413, -73.7781, 250, 3.5f),
    MIDDLE_EAST("middle_east", 25.2532, 55.3657, 250, 3.8f),
    ASIA_PACIFIC("asia_pacific", 35.5494, 139.7798, 250, 3.5f),
    AFRICA("africa", 33.3675, -7.5899, 250, 3.5f),
    MILITARY("military", 45.0, 10.0, 250, 1.3f),
    EMERGENCY("emergency", 25.0, 0.0, 250, 1.1f),
    NEARBY("nearby", 48.8566, 2.3522, 180, 4.2f)
}

data class TrailPoint(
    val latitude: Double,
    val longitude: Double
)

data class FlightState(
    val icao24: String,
    val callsign: String,
    val originCountry: String,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double?,
    val velocityMps: Double?,
    val trueTrackDeg: Float?,
    val verticalRateMps: Double?,
    val onGround: Boolean,
    val squawk: String?,
    val registration: String? = null,
    val aircraftTypeCode: String? = null,
    val aircraftModelName: String? = null,
    val isMilitary: Boolean = false,
    val emergencyStatus: String? = null,
    val sourceLabel: String = "ADS-B",
    val lastContactEpochSec: Long = System.currentTimeMillis() / 1000L,
    val trail: List<TrailPoint> = emptyList()
) {
    val displayCallsign: String
        get() = callsign.trim().ifEmpty { icao24.uppercase() }

    val altitudeFeet: Int?
        get() = altitudeMeters?.let { (it * 3.28084).roundToInt() }

    val groundSpeedKnots: Int?
        get() = velocityMps?.let { (it * 1.94384).roundToInt() }

    val groundSpeedKmh: Int?
        get() = velocityMps?.let { (it * 3.6).roundToInt() }

    val verticalRateFpm: Int?
        get() = verticalRateMps?.let { (it * 196.8504).roundToInt() }

    val isEmergencySquawk: Boolean
        get() = squawk in setOf("7700", "7600", "7500") ||
            (!emergencyStatus.isNullOrBlank() && emergencyStatus != "none")

    val flightPhase: FlightPhase
        get() {
            if (isEmergencySquawk) return FlightPhase.EMERGENCY
            if (onGround || (altitudeMeters != null && altitudeMeters < 35.0 && (velocityMps ?: 0.0) < 25.0)) {
                return FlightPhase.GROUNDED
            }
            val vr = verticalRateMps ?: 0.0
            val altFt = altitudeFeet ?: 0
            return when {
                vr > 1.8 -> FlightPhase.CLIMBING
                vr < -1.8 && altFt < 10_000 -> FlightPhase.APPROACH
                vr < -1.8 -> FlightPhase.DESCENDING
                else -> FlightPhase.CRUISE
            }
        }

    val compassDirection: String
        get() {
            val deg = trueTrackDeg ?: return "--"
            val normalized = ((deg % 360f) + 360f) % 360f
            val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            val index = ((normalized + 22.5f) / 45f).toInt() % 8
            return dirs[index]
        }

    fun formatAltitude(units: UnitSystem): String {
        if (onGround) return "GND"
        val meters = altitudeMeters ?: return "---"
        return when (units) {
            UnitSystem.AVIATION -> "${(meters * 3.28084).roundToInt()} ft"
            UnitSystem.METRIC -> "${meters.roundToInt()} m"
        }
    }

    fun formatSpeed(units: UnitSystem): String {
        val mps = velocityMps ?: return "---"
        return when (units) {
            UnitSystem.AVIATION -> "${(mps * 1.94384).roundToInt()} kt"
            UnitSystem.METRIC -> "${(mps * 3.6).roundToInt()} km/h"
        }
    }

    fun formatVerticalRate(units: UnitSystem): String {
        val vr = verticalRateMps ?: return "0"
        return when (units) {
            UnitSystem.AVIATION -> {
                val fpm = (vr * 196.8504).roundToInt()
                if (fpm > 0) "+$fpm fpm" else "$fpm fpm"
            }
            UnitSystem.METRIC -> {
                val rounded = (vr * 10).roundToInt() / 10.0
                if (rounded > 0) "+$rounded m/s" else "$rounded m/s"
            }
        }
    }

    val flightLevelLabel: String
        get() {
            if (onGround) return "GND"
            val ft = altitudeFeet ?: return "---"
            return if (ft >= 10_000) {
                "FL${(ft / 100.0).roundToInt()}"
            } else {
                "${ft}ft"
            }
        }

    fun distanceNmTo(refLat: Double, refLon: Double): Double {
        val earthRadiusNm = 3440.065
        val dLat = Math.toRadians(latitude - refLat)
        val dLon = Math.toRadians(longitude - refLon)
        val rLat1 = Math.toRadians(refLat)
        val rLat2 = Math.toRadians(latitude)
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(rLat1) * kotlin.math.cos(rLat2) *
            kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
        return earthRadiusNm * c
    }

    fun bearingDegFrom(refLat: Double, refLon: Double): Int {
        val rLat1 = Math.toRadians(refLat)
        val rLat2 = Math.toRadians(latitude)
        val dLon = Math.toRadians(longitude - refLon)
        val y = kotlin.math.sin(dLon) * kotlin.math.cos(rLat2)
        val x = kotlin.math.cos(rLat1) * kotlin.math.sin(rLat2) -
            kotlin.math.sin(rLat1) * kotlin.math.cos(rLat2) * kotlin.math.cos(dLon)
        val brng = (Math.toDegrees(kotlin.math.atan2(y, x)) + 360.0) % 360.0
        return brng.roundToInt() % 360
    }

    fun isStale(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Boolean {
        return (nowEpochSec - lastContactEpochSec) > 90L
    }

    fun formatContactAge(nowEpochSec: Long = System.currentTimeMillis() / 1000L): String {
        val diff = (nowEpochSec - lastContactEpochSec).coerceAtLeast(0L)
        return when {
            diff <= 30L -> "Live"
            diff < 60L -> "${diff}s ago"
            diff < 3600L -> "${diff / 60L}m ago"
            else -> "${diff / 3600L}h ago"
        }
    }
}

fun sanitizeSearchToken(raw: String): String {
    return raw.trim()
        .uppercase()
        .filter { it in 'A'..'Z' || it in '0'..'9' || it == '-' }
        .take(12)
}

fun extractAirlinePrefix(callsign: String): String? {
    val clean = callsign.trim().uppercase()
    if (clean.length < 4) return null
    val prefix = clean.take(3)
    val rest = clean.drop(3)
    return if (prefix.all { it in 'A'..'Z' } && rest.any { it in '0'..'9' }) prefix else null
}

data class AirportBeacon(
    val code: String,
    val name: String,
    val latitude: Double,
    val longitude: Double
)

object RegionalAirportBeacons {
    val majorHubs: List<AirportBeacon> = listOf(
        AirportBeacon("CDG", "Paris Charles de Gaulle", 49.0097, 2.5479),
        AirportBeacon("ORY", "Paris Orly", 48.7262, 2.3652),
        AirportBeacon("LHR", "London Heathrow", 51.4700, -0.4543),
        AirportBeacon("LGW", "London Gatwick", 51.1537, -0.1821),
        AirportBeacon("AMS", "Amsterdam Schiphol", 52.3105, 4.7683),
        AirportBeacon("FRA", "Frankfurt", 50.0379, 8.5622),
        AirportBeacon("MAD", "Madrid Barajas", 40.4983, -3.5676),
        AirportBeacon("ZRH", "Zurich", 47.4582, 8.5555),
        AirportBeacon("JFK", "New York JFK", 40.6413, -73.7781),
        AirportBeacon("EWR", "Newark Liberty", 40.6895, -74.1745),
        AirportBeacon("BOS", "Boston Logan", 42.3656, -71.0096),
        AirportBeacon("IAD", "Washington Dulles", 38.9531, -77.4565),
        AirportBeacon("ORD", "Chicago O'Hare", 41.9742, -87.9073),
        AirportBeacon("DXB", "Dubai Intl", 25.2532, 55.3657),
        AirportBeacon("AUH", "Abu Dhabi", 24.4330, 54.6511),
        AirportBeacon("DOH", "Doha Hamad", 25.2731, 51.6081),
        AirportBeacon("RUH", "Riyadh", 24.9576, 46.6988),
        AirportBeacon("HND", "Tokyo Haneda", 35.5494, 139.7798),
        AirportBeacon("NRT", "Tokyo Narita", 35.7720, 140.3929),
        AirportBeacon("KIX", "Osaka Kansai", 34.4320, 135.2304),
        AirportBeacon("ICN", "Seoul Incheon", 37.4602, 126.4407),
        AirportBeacon("CMN", "Casablanca Mohammed V", 33.3675, -7.5899),
        AirportBeacon("RAK", "Marrakech Menara", 31.6069, -8.0363),
        AirportBeacon("ALG", "Algiers", 36.6910, 3.2154),
        AirportBeacon("SIN", "Singapore Changi", 1.3644, 103.9915),
        AirportBeacon("SYD", "Sydney", -33.9399, 151.1753),
        AirportBeacon("GRU", "Sao Paulo Guarulhos", -23.4356, -46.4731)
    )
}

object AircraftTypeLookup {
    private val models = mapOf(
        "A319" to "Airbus A319",
        "A320" to "Airbus A320",
        "A20N" to "Airbus A320neo",
        "A321" to "Airbus A321",
        "A21N" to "Airbus A321neo",
        "A332" to "Airbus A330-200",
        "A333" to "Airbus A330-300",
        "A339" to "Airbus A330-900neo",
        "A359" to "Airbus A350-900",
        "A35K" to "Airbus A350-1000",
        "A388" to "Airbus A380-800",
        "BCS1" to "Airbus A220-100",
        "BCS3" to "Airbus A220-300",
        "B737" to "Boeing 737-700",
        "B738" to "Boeing 737-800",
        "B739" to "Boeing 737-900",
        "B38M" to "Boeing 737 MAX 8",
        "B39M" to "Boeing 737 MAX 9",
        "B744" to "Boeing 747-400",
        "B748" to "Boeing 747-8",
        "B752" to "Boeing 757-200",
        "B763" to "Boeing 767-300",
        "B772" to "Boeing 777-200",
        "B77L" to "Boeing 777-200LR",
        "B77W" to "Boeing 777-300ER",
        "B788" to "Boeing 787-8 Dreamliner",
        "B789" to "Boeing 787-9 Dreamliner",
        "B78X" to "Boeing 787-10 Dreamliner",
        "E170" to "Embraer E170",
        "E175" to "Embraer E175",
        "E190" to "Embraer E190",
        "E195" to "Embraer E195",
        "E295" to "Embraer E195-E2",
        "CRJ7" to "Bombardier CRJ-700",
        "CRJ9" to "Bombardier CRJ-900",
        "DH8D" to "De Havilland Dash 8-400",
        "AT76" to "ATR 72-600",
        "C172" to "Cessna 172 Skyhawk",
        "C208" to "Cessna 208 Caravan",
        "C56X" to "Cessna Citation Excel",
        "GLF6" to "Gulfstream G650",
        "GLEX" to "Bombardier Global Express",
        "PC12" to "Pilatus PC-12",
        "C17" to "Boeing C-17 Globemaster",
        "C130" to "Lockheed C-130 Hercules",
        "K35R" to "Boeing KC-135 Stratotanker",
        "A400" to "Airbus A400M Atlas"
    )

    fun resolveModel(typeCode: String?): String? {
        val code = typeCode?.trim()?.uppercase() ?: return null
        return models[code]
    }
}

enum class VerticalTrend {
    CLIMBING,
    DESCENDING,
    LEVEL
}

data class ProjectedAircraftState(
    val flight: FlightState,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double?,
    val altitudeFeet: Int?,
    val groundSpeedKnots: Int?,
    val groundSpeedKmh: Int?,
    val verticalRateFpm: Int?,
    val verticalTrend: VerticalTrend
) {
    val flightLevelLabel: String
        get() {
            if (flight.onGround) return "GND"
            val ft = altitudeFeet ?: return "---"
            return if (ft >= 10_000) {
                "FL${(ft / 100.0).roundToInt()}"
            } else {
                "${ft}ft"
            }
        }

    val trendGlyph: String
        get() = when (verticalTrend) {
            VerticalTrend.CLIMBING -> "↑"
            VerticalTrend.DESCENDING -> "↓"
            VerticalTrend.LEVEL -> ""
        }

    fun formatCompactSpeed(units: UnitSystem): String {
        return when (units) {
            UnitSystem.AVIATION -> groundSpeedKnots?.let { "${it}kt" } ?: "--"
            UnitSystem.METRIC -> groundSpeedKmh?.let { "${it}km/h" } ?: "--"
        }
    }

    fun formatLiveAltitude(units: UnitSystem): String {
        if (flight.onGround) return "GND"
        val meters = altitudeMeters ?: return "---"
        return when (units) {
            UnitSystem.AVIATION -> "${(meters * 3.28084).roundToInt()} ft"
            UnitSystem.METRIC -> "${meters.roundToInt()} m"
        }
    }
}

object RealTimeFlightKinematics {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val MAX_DEAD_RECKON_SEC = 25.0

    val regionalRangeOptionsNm: List<Int> = listOf(50, 100, 150, 250)

    fun zoomForRegionalRangeNm(rangeNm: Int): Float = when {
        rangeNm <= 50 -> 8.2f
        rangeNm <= 100 -> 5.6f
        rangeNm <= 150 -> 4.5f
        else -> 3.6f
    }

    fun deadReckon(
        flight: FlightState,
        elapsedSec: Double
    ): ProjectedAircraftState {
        val dt = elapsedSec.coerceIn(0.0, MAX_DEAD_RECKON_SEC)
        val vrMps = flight.verticalRateMps ?: 0.0
        val trend = when {
            flight.onGround -> VerticalTrend.LEVEL
            vrMps > 1.25 -> VerticalTrend.CLIMBING
            vrMps < -1.25 -> VerticalTrend.DESCENDING
            else -> VerticalTrend.LEVEL
        }

        val speedMps = flight.velocityMps
        val trackDeg = flight.trueTrackDeg
        val (projLat, projLon) = if (!flight.onGround && dt > 0.05 && speedMps != null && speedMps > 5.0 && trackDeg != null) {
            displaceLatLon(flight.latitude, flight.longitude, speedMps * dt, trackDeg.toDouble())
        } else {
            flight.latitude to flight.longitude
        }

        val baseAlt = flight.altitudeMeters
        val projAltMeters = if (!flight.onGround && baseAlt != null) {
            (baseAlt + vrMps * dt).coerceIn(0.0, 20_000.0)
        } else {
            baseAlt
        }

        val projAltFt = projAltMeters?.let { (it * 3.28084).roundToInt() }
        val vrFpm = flight.verticalRateMps?.let { (it * 196.8504).roundToInt() }

        return ProjectedAircraftState(
            flight = flight,
            latitude = projLat,
            longitude = projLon,
            altitudeMeters = projAltMeters,
            altitudeFeet = projAltFt,
            groundSpeedKnots = flight.groundSpeedKnots,
            groundSpeedKmh = flight.groundSpeedKmh,
            verticalRateFpm = vrFpm,
            verticalTrend = trend
        )
    }

    fun predictPosition(
        latitude: Double,
        longitude: Double,
        velocityMps: Double,
        trueTrackDeg: Float,
        aheadSec: Double
    ): Pair<Double, Double> {
        return displaceLatLon(latitude, longitude, velocityMps * aheadSec, trueTrackDeg.toDouble())
    }

    fun computeAircraftCameraFocus(
        aircraftLat: Double,
        aircraftLon: Double,
        currentZoom: Float,
        minFocusZoom: Float = 6.2f
    ): CameraFocusViewportTarget {
        val targetZoom = maxOf(currentZoom, minFocusZoom).coerceIn(1.0f, 16.0f)
        // Offset camera center slightly south so selected aircraft sits above the bottom Telemetry HUD card
        val hudClearanceLatDeg = (40.0 / targetZoom).coerceIn(0.4, 12.0)
        val targetLat = (aircraftLat - hudClearanceLatDeg).toFloat().coerceIn(-75f, 75f)
        val targetLon = aircraftLon.toFloat().coerceIn(-180f, 180f)
        return CameraFocusViewportTarget(
            centerLat = targetLat,
            centerLon = targetLon,
            zoom = targetZoom
        )
    }

    private fun displaceLatLon(
        latDeg: Double,
        lonDeg: Double,
        distanceMeters: Double,
        bearingDeg: Double
    ): Pair<Double, Double> {
        if (distanceMeters == 0.0) return latDeg to lonDeg
        val bearingRad = Math.toRadians(bearingDeg)
        val latRad = Math.toRadians(latDeg)
        val angularDist = distanceMeters / EARTH_RADIUS_METERS

        val dLat = angularDist * kotlin.math.cos(bearingRad)
        val cosLat = kotlin.math.cos(latRad).coerceAtLeast(0.15)
        val dLon = (angularDist * kotlin.math.sin(bearingRad)) / cosLat

        val nextLat = (latDeg + Math.toDegrees(dLat)).coerceIn(-85.0, 85.0)
        var nextLon = lonDeg + Math.toDegrees(dLon)
        if (nextLon > 180.0) nextLon -= 360.0
        if (nextLon < -180.0) nextLon += 360.0
        return nextLat to nextLon
    }
}

data class CameraFocusViewportTarget(
    val centerLat: Float,
    val centerLon: Float,
    val zoom: Float
)


