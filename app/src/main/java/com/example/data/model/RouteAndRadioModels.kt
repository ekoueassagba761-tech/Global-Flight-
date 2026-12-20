package com.example.data.model

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class AirportWaypoint(
    val icaoCode: String,
    val iataCode: String = "",
    val name: String = "",
    val city: String = "",
    val country: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val elevationFt: Int = 0
) {
    val displayCode: String
        get() = iataCode.ifBlank { icaoCode }.ifBlank { "---" }

    val displayFullCode: String
        get() = listOf(iataCode, icaoCode)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" / ")
            .ifBlank { "---" }

    val hasCoordinates: Boolean
        get() = latitude != null && longitude != null
}

enum class LegStatus {
    COMPLETED_STOPOVER,
    ACTIVE_IN_FLIGHT,
    SCHEDULED_NEXT
}

data class RouteLeg(
    val origin: AirportWaypoint,
    val destination: AirportWaypoint,
    val status: LegStatus,
    val firstSeenEpochSec: Long? = null,
    val lastSeenEpochSec: Long? = null,
    val callsign: String = ""
)

data class FlightRouteItinerary(
    val callsign: String,
    val icao24: String,
    val airlineName: String? = null,
    val origin: AirportWaypoint? = null,
    val stopovers: List<AirportWaypoint> = emptyList(),
    val legs: List<RouteLeg> = emptyList(),
    val destination: AirportWaypoint? = null,
    val activeLegOrigin: AirportWaypoint? = origin,
    val activeLegDestination: AirportWaypoint? = destination,
    val resolvedFrom: String = "",
    val errorMessage: String? = null
) {
    val orderedWaypoints: List<AirportWaypoint>
        get() = buildList {
            origin?.let { add(it) }
            stopovers.forEach { stop ->
                if (none { it.icaoCode.equals(stop.icaoCode, ignoreCase = true) && stop.icaoCode.isNotBlank() }) {
                    add(stop)
                }
            }
            destination?.let { dest ->
                if (none { it.icaoCode.equals(dest.icaoCode, ignoreCase = true) && dest.icaoCode.isNotBlank() }) {
                    add(dest)
                }
            }
        }

    val hasResolvedEndpoints: Boolean
        get() = origin != null || destination != null

    val hasStopovers: Boolean
        get() = stopovers.isNotEmpty()

    fun activeProgress(currentLat: Double, currentLon: Double): Float? {
        val orig = activeLegOrigin ?: origin ?: return null
        val dest = activeLegDestination ?: destination ?: return null
        val oLat = orig.latitude ?: return null
        val oLon = orig.longitude ?: return null
        val dLat = dest.latitude ?: return null
        val dLon = dest.longitude ?: return null
        return GreatCircleMath.computeProgressRatio(oLat, oLon, dLat, dLon, currentLat, currentLon)
    }

    fun remainingDistanceNm(currentLat: Double, currentLon: Double): Double? {
        val dest = activeLegDestination ?: destination ?: return null
        val dLat = dest.latitude ?: return null
        val dLon = dest.longitude ?: return null
        return GreatCircleMath.distanceNm(currentLat, currentLon, dLat, dLon)
    }

    fun totalActiveLegDistanceNm(): Double? {
        val orig = activeLegOrigin ?: origin ?: return null
        val dest = activeLegDestination ?: destination ?: return null
        val oLat = orig.latitude ?: return null
        val oLon = orig.longitude ?: return null
        val dLat = dest.latitude ?: return null
        val dLon = dest.longitude ?: return null
        return GreatCircleMath.distanceNm(oLat, oLon, dLat, dLon)
    }

    fun etaMinutes(currentLat: Double, currentLon: Double, velocityMps: Double?): Int? {
        val remNm = remainingDistanceNm(currentLat, currentLon) ?: return null
        return GreatCircleMath.estimateRemainingMinutes(remNm, velocityMps)
    }
}

object GreatCircleMath {
    private const val EARTH_RADIUS_NM = 3440.065

    fun distanceNm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_NM * c
    }

    fun interpolateGreatCircle(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
        segments: Int = 24
    ): List<TrailPoint> {
        val count = segments.coerceAtLeast(2)
        val phi1 = Math.toRadians(lat1)
        val lambda1 = Math.toRadians(lon1)
        val phi2 = Math.toRadians(lat2)
        val lambda2 = Math.toRadians(lon2)

        val x1 = cos(phi1) * cos(lambda1)
        val y1 = cos(phi1) * sin(lambda1)
        val z1 = sin(phi1)

        val x2 = cos(phi2) * cos(lambda2)
        val y2 = cos(phi2) * sin(lambda2)
        val z2 = sin(phi2)

        val dot = (x1 * x2 + y1 * y2 + z1 * z2).coerceIn(-1.0, 1.0)
        val omega = acos(dot)

        if (omega < 1e-4) {
            return listOf(TrailPoint(lat1, lon1), TrailPoint(lat2, lon2))
        }

        val sinOmega = sin(omega)
        return List(count + 1) { idx ->
            val f = idx.toDouble() / count.toDouble()
            val a = sin((1.0 - f) * omega) / sinOmega
            val b = sin(f * omega) / sinOmega
            val x = a * x1 + b * x2
            val y = a * y1 + b * y2
            val z = a * z1 + b * z2
            val latRad = atan2(z, sqrt(x * x + y * y))
            val lonRad = atan2(y, x)
            TrailPoint(
                latitude = latRad * (180.0 / PI),
                longitude = lonRad * (180.0 / PI)
            )
        }
    }

    fun computeProgressRatio(
        originLat: Double,
        originLon: Double,
        destLat: Double,
        destLon: Double,
        currentLat: Double,
        currentLon: Double
    ): Float {
        val flown = distanceNm(originLat, originLon, currentLat, currentLon)
        val remaining = distanceNm(currentLat, currentLon, destLat, destLon)
        val total = flown + remaining
        if (total <= 0.1) return 0f
        return (flown / total).toFloat().coerceIn(0f, 1f)
    }

    fun estimateRemainingMinutes(remainingNm: Double, velocityMps: Double?): Int? {
        val mps = velocityMps ?: return null
        val knots = mps * 1.94384
        if (knots < 35.0) return null
        val hours = remainingNm / knots
        return (hours * 60.0).roundToInt().coerceAtLeast(1)
    }

    fun formatEta(minutes: Int?): String {
        if (minutes == null) return "--"
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }
}

data class AdsbDbRouteData(
    val callsign: String,
    val airlineName: String?,
    val origin: AirportWaypoint?,
    val destination: AirportWaypoint?
)

data class OpenSkyFlightLegRecord(
    val icao24: String,
    val callsign: String,
    val departureIcao: String?,
    val arrivalIcao: String?,
    val firstSeenEpochSec: Long,
    val lastSeenEpochSec: Long
)

object AirportCatalogLookup {
    private val airports: Map<String, AirportWaypoint> = listOf(
        AirportWaypoint("LFPG", "CDG", "Paris Charles de Gaulle", "Paris", "France", 49.0097, 2.5479, 392),
        AirportWaypoint("LFPO", "ORY", "Paris Orly", "Paris", "France", 48.7262, 2.3652, 291),
        AirportWaypoint("LFML", "MRS", "Marseille Provence", "Marseille", "France", 43.4393, 5.2214, 70),
        AirportWaypoint("LFMN", "NCE", "Nice Côte d'Azur", "Nice", "France", 43.6584, 7.2159, 12),
        AirportWaypoint("LFLL", "LYS", "Lyon Saint-Exupéry", "Lyon", "France", 45.7256, 5.0811, 821),
        AirportWaypoint("EGLL", "LHR", "London Heathrow", "London", "United Kingdom", 51.4700, -0.4543, 83),
        AirportWaypoint("EGKK", "LGW", "London Gatwick", "London", "United Kingdom", 51.1537, -0.1821, 202),
        AirportWaypoint("EHAM", "AMS", "Amsterdam Schiphol", "Amsterdam", "Netherlands", 52.3105, 4.7683, -11),
        AirportWaypoint("EDDF", "FRA", "Frankfurt am Main", "Frankfurt", "Germany", 50.0379, 8.5622, 364),
        AirportWaypoint("EDDM", "MUC", "Munich", "Munich", "Germany", 48.3537, 11.7750, 1486),
        AirportWaypoint("LEMD", "MAD", "Madrid Barajas", "Madrid", "Spain", 40.4983, -3.5676, 2000),
        AirportWaypoint("LEBL", "BCN", "Barcelona El Prat", "Barcelona", "Spain", 41.2974, 2.0833, 14),
        AirportWaypoint("LSZH", "ZRH", "Zurich", "Zurich", "Switzerland", 47.4582, 8.5555, 1417),
        AirportWaypoint("LSGG", "GVA", "Geneva", "Geneva", "Switzerland", 46.2381, 6.1089, 1411),
        AirportWaypoint("LIRF", "FCO", "Rome Fiumicino", "Rome", "Italy", 41.8003, 12.2389, 14),
        AirportWaypoint("LPPT", "LIS", "Lisbon Humberto Delgado", "Lisbon", "Portugal", 38.7742, -9.1342, 374),
        AirportWaypoint("LKPR", "PRG", "Vaclav Havel Prague", "Prague", "Czech Republic", 50.1008, 14.2600, 1247),
        AirportWaypoint("LTFM", "IST", "Istanbul", "Istanbul", "Turkey", 41.2753, 28.7519, 325),
        AirportWaypoint("KJFK", "JFK", "New York JFK", "New York", "United States", 40.6413, -73.7781, 13),
        AirportWaypoint("KEWR", "EWR", "Newark Liberty", "Newark", "United States", 40.6895, -74.1745, 18),
        AirportWaypoint("KLGA", "LGA", "New York LaGuardia", "New York", "United States", 40.7769, -73.8740, 21),
        AirportWaypoint("KBOS", "BOS", "Boston Logan", "Boston", "United States", 42.3656, -71.0096, 20),
        AirportWaypoint("KIAD", "IAD", "Washington Dulles", "Washington", "United States", 38.9531, -77.4565, 312),
        AirportWaypoint("KATL", "ATL", "Atlanta Hartsfield-Jackson", "Atlanta", "United States", 33.6407, -84.4277, 1026),
        AirportWaypoint("KORD", "ORD", "Chicago O'Hare", "Chicago", "United States", 41.9742, -87.9073, 680),
        AirportWaypoint("KDFW", "DFW", "Dallas/Fort Worth", "Dallas", "United States", 32.8998, -97.0403, 607),
        AirportWaypoint("KDEN", "DEN", "Denver Intl", "Denver", "United States", 39.8561, -104.6737, 5434),
        AirportWaypoint("KLAX", "LAX", "Los Angeles Intl", "Los Angeles", "United States", 33.9416, -118.4085, 125),
        AirportWaypoint("KSFO", "SFO", "San Francisco Intl", "San Francisco", "United States", 37.6213, -122.3790, 13),
        AirportWaypoint("KMIA", "MIA", "Miami Intl", "Miami", "United States", 25.7959, -80.2870, 9),
        AirportWaypoint("CYYZ", "YYZ", "Toronto Pearson", "Toronto", "Canada", 43.6777, -79.6248, 569),
        AirportWaypoint("CYUL", "YUL", "Montreal Trudeau", "Montreal", "Canada", 45.4706, -73.7408, 118),
        AirportWaypoint("OMDB", "DXB", "Dubai Intl", "Dubai", "United Arab Emirates", 25.2532, 55.3657, 62),
        AirportWaypoint("OMAA", "AUH", "Abu Dhabi Zayed", "Abu Dhabi", "United Arab Emirates", 24.4330, 54.6511, 88),
        AirportWaypoint("OTHH", "DOH", "Doha Hamad", "Doha", "Qatar", 25.2731, 51.6081, 13),
        AirportWaypoint("OERK", "RUH", "Riyadh King Khalid", "Riyadh", "Saudi Arabia", 24.9576, 46.6988, 2049),
        AirportWaypoint("OEJN", "JED", "Jeddah King Abdulaziz", "Jeddah", "Saudi Arabia", 21.6796, 39.1565, 48),
        AirportWaypoint("GMMN", "CMN", "Casablanca Mohammed V", "Casablanca", "Morocco", 33.3675, -7.5899, 656),
        AirportWaypoint("GMMX", "RAK", "Marrakech Menara", "Marrakech", "Morocco", 31.6069, -8.0363, 1545),
        AirportWaypoint("DAAG", "ALG", "Algiers Houari Boumediene", "Algiers", "Algeria", 36.6910, 3.2154, 82),
        AirportWaypoint("DTTA", "TUN", "Tunis Carthage", "Tunis", "Tunisia", 36.8510, 10.2272, 22),
        AirportWaypoint("HECA", "CAI", "Cairo Intl", "Cairo", "Egypt", 30.1219, 31.4056, 382),
        AirportWaypoint("GOBD", "DSS", "Dakar Blaise Diagne", "Dakar", "Senegal", 14.6700, -17.0733, 290),
        AirportWaypoint("FAOR", "JNB", "Johannesburg OR Tambo", "Johannesburg", "South Africa", -26.1392, 28.2460, 5558),
        AirportWaypoint("RJTT", "HND", "Tokyo Haneda", "Tokyo", "Japan", 35.5494, 139.7798, 21),
        AirportWaypoint("RJAA", "NRT", "Tokyo Narita", "Tokyo", "Japan", 35.7720, 140.3929, 135),
        AirportWaypoint("RKSI", "ICN", "Seoul Incheon", "Seoul", "South Korea", 37.4602, 126.4407, 23),
        AirportWaypoint("VHHH", "HKG", "Hong Kong Intl", "Hong Kong", "China", 22.3080, 113.9185, 28),
        AirportWaypoint("WSSS", "SIN", "Singapore Changi", "Singapore", "Singapore", 1.3644, 103.9915, 22),
        AirportWaypoint("YSSY", "SYD", "Sydney Kingsford Smith", "Sydney", "Australia", -33.9399, 151.1753, 21),
        AirportWaypoint("SBGR", "GRU", "Sao Paulo Guarulhos", "Sao Paulo", "Brazil", -23.4356, -46.4731, 2461)
    ).associateBy { it.icaoCode.uppercase() }

    fun resolveOrFallback(icaoCode: String?): AirportWaypoint? {
        val clean = icaoCode?.trim()?.uppercase().orEmpty()
        if (clean.length < 3) return null
        return airports[clean] ?: AirportWaypoint(
            icaoCode = clean,
            iataCode = "",
            name = "Airport $clean"
        )
    }

    fun enrich(waypoint: AirportWaypoint?): AirportWaypoint? {
        waypoint ?: return null
        val catalogHit = airports[waypoint.icaoCode.uppercase()] ?: return waypoint
        return AirportWaypoint(
            icaoCode = waypoint.icaoCode.ifBlank { catalogHit.icaoCode },
            iataCode = waypoint.iataCode.ifBlank { catalogHit.iataCode },
            name = waypoint.name.ifBlank { catalogHit.name },
            city = waypoint.city.ifBlank { catalogHit.city },
            country = waypoint.country.ifBlank { catalogHit.country },
            latitude = waypoint.latitude ?: catalogHit.latitude,
            longitude = waypoint.longitude ?: catalogHit.longitude,
            elevationFt = if (waypoint.elevationFt != 0) waypoint.elevationFt else catalogHit.elevationFt
        )
    }
}

/**
 * Reconstructs multi-leg flight itinerary (origin -> stopovers/escales -> active destination)
 * strictly from verified ADSBDB active route data and OpenSky historical flight legs.
 */
fun mergeStopoverItinerary(
    callsign: String,
    icao24: String,
    adsbDbRoute: AdsbDbRouteData?,
    recentLegs: List<OpenSkyFlightLegRecord>
): FlightRouteItinerary {
    val enrichedDbOrigin = AirportCatalogLookup.enrich(adsbDbRoute?.origin)
    val enrichedDbDest = AirportCatalogLookup.enrich(adsbDbRoute?.destination)

    val validRecentLegs = recentLegs
        .filter { !it.departureIcao.isNullOrBlank() || !it.arrivalIcao.isNullOrBlank() }
        .sortedBy { it.firstSeenEpochSec }
        .takeLast(4)

    val legs = mutableListOf<RouteLeg>()
    val stopoverCandidates = mutableListOf<AirportWaypoint>()

    if (validRecentLegs.isNotEmpty()) {
        for (idx in validRecentLegs.indices) {
            val rec = validRecentLegs[idx]
            val dep = AirportCatalogLookup.resolveOrFallback(rec.departureIcao)
            val arr = AirportCatalogLookup.resolveOrFallback(rec.arrivalIcao)
            val isLatest = idx == validRecentLegs.lastIndex
            if (dep != null && arr != null && !dep.icaoCode.equals(arr.icaoCode, ignoreCase = true)) {
                val matchesDbOrigin = enrichedDbOrigin?.icaoCode.equals(dep.icaoCode, ignoreCase = true)
                val matchesDbDest = enrichedDbDest?.icaoCode.equals(arr.icaoCode, ignoreCase = true)
                val resolvedDep = if (matchesDbOrigin && enrichedDbOrigin != null) enrichedDbOrigin else dep
                val resolvedArr = if (matchesDbDest && enrichedDbDest != null) enrichedDbDest else arr

                legs += RouteLeg(
                    origin = resolvedDep,
                    destination = resolvedArr,
                    status = if (isLatest && enrichedDbOrigin == null) LegStatus.ACTIVE_IN_FLIGHT else LegStatus.COMPLETED_STOPOVER,
                    firstSeenEpochSec = rec.firstSeenEpochSec,
                    lastSeenEpochSec = rec.lastSeenEpochSec,
                    callsign = rec.callsign.ifBlank { callsign }
                )
            }
        }
    }

    // Attach active ADSBDB leg if available and not identical to the last recorded leg
    val activeOrigin = enrichedDbOrigin ?: legs.lastOrNull()?.origin
    val activeDest = enrichedDbDest ?: legs.lastOrNull()?.destination

    if (enrichedDbOrigin != null && enrichedDbDest != null) {
        val lastLeg = legs.lastOrNull()
        val sameAsLast = lastLeg != null &&
            lastLeg.origin.icaoCode.equals(enrichedDbOrigin.icaoCode, ignoreCase = true) &&
            lastLeg.destination.icaoCode.equals(enrichedDbDest.icaoCode, ignoreCase = true)
        if (sameAsLast) {
            legs[legs.lastIndex] = lastLeg.copy(
                origin = enrichedDbOrigin,
                destination = enrichedDbDest,
                status = LegStatus.ACTIVE_IN_FLIGHT,
                callsign = callsign
            )
        } else {
            legs += RouteLeg(
                origin = enrichedDbOrigin,
                destination = enrichedDbDest,
                status = LegStatus.ACTIVE_IN_FLIGHT,
                callsign = callsign
            )
        }
    }

    val overallOrigin = legs.firstOrNull()?.origin ?: activeOrigin
    val overallDest = legs.lastOrNull()?.destination ?: activeDest

    if (legs.size > 1) {
        for (idx in 0 until legs.lastIndex) {
            val stop = legs[idx].destination
            val isOrigin = overallOrigin?.icaoCode.equals(stop.icaoCode, ignoreCase = true)
            val isDest = overallDest?.icaoCode.equals(stop.icaoCode, ignoreCase = true)
            if (!isOrigin && !isDest &&
                stopoverCandidates.none { it.icaoCode.equals(stop.icaoCode, ignoreCase = true) }
            ) {
                stopoverCandidates += stop
            }
        }
    }

    val sourceText = when {
        adsbDbRoute != null && validRecentLegs.isNotEmpty() -> "ADSBDB + OpenSky Multi-Leg"
        adsbDbRoute != null -> "ADSBDB Route"
        validRecentLegs.isNotEmpty() -> "OpenSky Flight History"
        else -> ""
    }

    val message = if (overallOrigin == null && overallDest == null) {
        "No public route or stopover schedule published for ${callsign.ifBlank { icao24.uppercase() }}"
    } else null

    return FlightRouteItinerary(
        callsign = callsign,
        icao24 = icao24,
        airlineName = adsbDbRoute?.airlineName,
        origin = overallOrigin,
        stopovers = stopoverCandidates,
        legs = legs,
        destination = overallDest,
        activeLegOrigin = activeOrigin,
        activeLegDestination = activeDest,
        resolvedFrom = sourceText,
        errorMessage = message
    )
}

enum class SquawkAlertLevel {
    NORMAL,
    VFR,
    IFR,
    RADIO_FAILURE_7600,
    HIJACK_7500,
    EMERGENCY_7700
}

data class TransponderSignalProfile(
    val squawk: String,
    val alertLevel: SquawkAlertLevel,
    val squawkMeaning: String,
    val baroAltitudeLabel: String,
    val verticalTrendLabel: String,
    val headingLabel: String,
    val groundSpeedLabel: String,
    val icao24Hex: String,
    val signalAgeLabel: String,
    val isStale: Boolean,
    val sourceProtocol: String
) {
    companion object {
        fun fromFlight(flight: FlightState, units: UnitSystem): TransponderSignalProfile {
            val sqk = flight.squawk?.trim().orEmpty().ifBlank { "----" }
            val (level, meaning) = when (sqk) {
                "7700" -> SquawkAlertLevel.EMERGENCY_7700 to "General Emergency / Distress (MAYDAY)"
                "7600" -> SquawkAlertLevel.RADIO_FAILURE_7600 to "Lost Communications (NORDO / Radio Failure)"
                "7500" -> SquawkAlertLevel.HIJACK_7500 to "Unlawful Interference"
                "1200", "7000" -> SquawkAlertLevel.VFR to "Visual Flight Rules (VFR Uncontrolled)"
                "2000" -> SquawkAlertLevel.IFR to "Unassigned Oceanic / Secondary Radar Code"
                "----" -> SquawkAlertLevel.NORMAL to "Mode-S / ADS-B Without Mode-A Squawk"
                else -> SquawkAlertLevel.IFR to "Discrete ATC Assigned IFR Transponder"
            }

            val vTrend = when {
                (flight.verticalRateMps ?: 0.0) > 1.8 -> "Climbing (${flight.formatVerticalRate(units)})"
                (flight.verticalRateMps ?: 0.0) < -1.8 -> "Descending (${flight.formatVerticalRate(units)})"
                flight.onGround -> "On Ground / Taxi"
                else -> "Level Flight (${flight.formatVerticalRate(units)})"
            }

            return TransponderSignalProfile(
                squawk = sqk,
                alertLevel = level,
                squawkMeaning = meaning,
                baroAltitudeLabel = flight.formatAltitude(units),
                verticalTrendLabel = vTrend,
                headingLabel = flight.trueTrackDeg?.let { "${it.roundToInt()}° (${flight.compassDirection})" } ?: "--",
                groundSpeedLabel = flight.formatSpeed(units),
                icao24Hex = flight.icao24.uppercase(),
                signalAgeLabel = flight.formatContactAge(),
                isStale = flight.isStale(),
                sourceProtocol = "${flight.sourceLabel} • 1090ES"
            )
        }
    }
}

enum class VhfChannelType(val shortTag: String) {
    ALL("ALL"),
    TOWER("TWR"),
    APPROACH("APP/DEP"),
    ATIS("ATIS"),
    GROUND("GND/DEL"),
    CENTER("CTR"),
    EMERGENCY_GUARD("121.5")
}

enum class RadioLegalStatus {
    OPERATIONAL_AUDIO,
    FREQUENCY_DIRECTORY_ONLY,
    RESTRICTED_JURISDICTION,
    OFFLINE,
    VERIFYING
}

data class VhfRadioChannel(
    val id: String,
    val airportIata: String,
    val airportIcao: String,
    val airportName: String,
    val city: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val frequencyMhz: String,
    val channelType: VhfChannelType,
    val label: String,
    val modulation: String = "AM Airband",
    val legalStatus: RadioLegalStatus,
    val statusNote: String,
    val streamUrl: String? = null,
    val portalUrl: String,
    val attribution: String,
    val lastVerifiedEpochSec: Long? = null,
    val isUserConfigured: Boolean = false
) {
    val displayAirportCode: String
        get() = listOf(airportIata, airportIcao).filter { it.isNotBlank() }.joinToString(" / ")

    fun matchesSearch(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        return airportName.lowercase().contains(q) ||
            airportIata.lowercase().contains(q) ||
            airportIcao.lowercase().contains(q) ||
            city.lowercase().contains(q) ||
            country.lowercase().contains(q) ||
            frequencyMhz.lowercase().contains(q) ||
            label.lowercase().contains(q) ||
            channelType.shortTag.lowercase().contains(q)
    }

    fun matchesTypeFilter(filter: VhfChannelType): Boolean {
        if (filter == VhfChannelType.ALL) return true
        return channelType == filter
    }

    fun distanceNmTo(refLat: Double, refLon: Double): Double {
        return GreatCircleMath.distanceNm(latitude, longitude, refLat, refLon)
    }

    fun formatLastVerified(nowEpochSec: Long = System.currentTimeMillis() / 1000L): String {
        val ts = lastVerifiedEpochSec ?: return "Directory verified"
        val diff = (nowEpochSec - ts).coerceAtLeast(0L)
        return when {
            diff < 60L -> "Verified just now"
            diff < 3600L -> "Verified ${diff / 60L}m ago"
            diff < 86_400L -> "Verified ${diff / 3600L}h ago"
            else -> "Verified ${diff / 86_400L}d ago"
        }
    }
}
