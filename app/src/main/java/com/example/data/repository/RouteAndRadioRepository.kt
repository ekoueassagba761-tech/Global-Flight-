package com.example.data.repository

import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AdsbDbRouteData
import com.example.data.model.FlightRouteItinerary
import com.example.data.model.FlightState
import com.example.data.model.OpenSkyFlightLegRecord
import com.example.data.model.RadioLegalStatus
import com.example.data.model.TrailPoint
import com.example.data.model.VhfChannelType
import com.example.data.model.VhfRadioChannel
import com.example.data.model.mergeStopoverItinerary
import com.example.data.model.validateAuthorizedStreamUrl
import com.example.data.remote.LiveCameraNetworkModule
import com.example.data.remote.RouteAndRadioNetworkModule
import com.example.data.remote.RouteAndRadioParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class RouteAndTrackResolution(
    val itinerary: FlightRouteItinerary,
    val trackPoints: List<TrailPoint>
)

class RouteAndRadioRepository(
    private val prefsRepository: UserPreferencesRepository
) {
    private val routeCache = ConcurrentHashMap<String, Pair<Long, RouteAndTrackResolution>>()

    suspend fun resolveFlightRouteAndTrack(flight: FlightState): RouteAndTrackResolution =
        withContext(Dispatchers.IO) {
            val cleanCallsign = flight.callsign.trim().uppercase()
            val cleanIcao24 = flight.icao24.trim().lowercase()
            val cacheKey = "${cleanIcao24}_$cleanCallsign"
            val nowMs = System.currentTimeMillis()
            val cached = routeCache[cacheKey]
            if (cached != null && (nowMs - cached.first) < 120_000L) {
                return@withContext cached.second
            }

            val nowSec = nowMs / 1000L
            val beginSec = nowSec - (72L * 3600L)

            val (adsbDbRoute, openSkyLegs, openSkyTrack) = coroutineScope {
                val routeDeferred = async {
                    if (cleanCallsign.length >= 3) {
                        fetchAdsbDbRouteSafe(cleanCallsign)
                    } else null
                }
                val legsDeferred = async {
                    if (cleanIcao24.length == 6) {
                        fetchOpenSkyLegsSafe(cleanIcao24, beginSec, nowSec)
                    } else emptyList()
                }
                val trackDeferred = async {
                    if (cleanIcao24.length == 6) {
                        fetchOpenSkyTrackSafe(cleanIcao24)
                    } else emptyList()
                }
                Triple(routeDeferred.await(), legsDeferred.await(), trackDeferred.await())
            }

            val itinerary = mergeStopoverItinerary(
                callsign = cleanCallsign.ifBlank { cleanIcao24.uppercase() },
                icao24 = cleanIcao24,
                adsbDbRoute = adsbDbRoute,
                recentLegs = openSkyLegs
            )

            val resolution = RouteAndTrackResolution(
                itinerary = itinerary,
                trackPoints = openSkyTrack
            )
            if (itinerary.hasResolvedEndpoints || openSkyTrack.isNotEmpty()) {
                routeCache[cacheKey] = nowMs to resolution
            }
            resolution
        }

    private suspend fun fetchAdsbDbRouteSafe(callsign: String): AdsbDbRouteData? {
        return runCatching {
            val resp = RouteAndRadioNetworkModule.adsbDbService.getRouteByCallsign(callsign)
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body()?.string().orEmpty()
            RouteAndRadioParsers.parseAdsbDbRoute(body)
        }.getOrNull()
    }

    private suspend fun fetchOpenSkyLegsSafe(
        icao24: String,
        beginSec: Long,
        endSec: Long
    ): List<OpenSkyFlightLegRecord> {
        return runCatching {
            val resp = RouteAndRadioNetworkModule.openSkyRouteService.getFlightsByAircraft(
                icao24 = icao24,
                beginEpochSec = beginSec,
                endEpochSec = endSec
            )
            if (!resp.isSuccessful) return@runCatching emptyList()
            val body = resp.body()?.string().orEmpty()
            RouteAndRadioParsers.parseOpenSkyFlightLegs(body)
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchOpenSkyTrackSafe(icao24: String): List<TrailPoint> {
        return runCatching {
            val resp = RouteAndRadioNetworkModule.openSkyRouteService.getTrackByAircraft(
                icao24 = icao24,
                timeEpochSec = 0L
            )
            if (!resp.isSuccessful) return@runCatching emptyList()
            val body = resp.body()?.string().orEmpty()
            RouteAndRadioParsers.parseOpenSkyTrack(body)
        }.getOrDefault(emptyList())
    }

    fun loadRadioDirectory(customRadioStreams: Map<String, String>): List<VhfRadioChannel> {
        return curatedGlobalVhfDirectory().map { channel ->
            val customUrl = customRadioStreams[channel.id]?.let { validateAuthorizedStreamUrl(it) }
            if (customUrl != null) {
                channel.copy(
                    streamUrl = customUrl,
                    legalStatus = RadioLegalStatus.OPERATIONAL_AUDIO,
                    statusNote = "Authorized custom ATC audio stream configured • Tap Verify to probe",
                    isUserConfigured = true
                )
            } else {
                channel
            }
        }
    }

    suspend fun verifyRadioChannel(channel: VhfRadioChannel): VhfRadioChannel =
        withContext(Dispatchers.IO) {
            val nowSec = System.currentTimeMillis() / 1000L
            val directUrl = channel.streamUrl
            if (!directUrl.isNullOrBlank()) {
                val probe = LiveCameraNetworkModule.probeStreamEndpoint(directUrl)
                return@withContext channel.copy(
                    legalStatus = if (probe.isReachable) RadioLegalStatus.OPERATIONAL_AUDIO else RadioLegalStatus.OFFLINE,
                    statusNote = probe.detail,
                    lastVerifiedEpochSec = probe.verifiedAtEpochSec
                )
            }
            channel.copy(lastVerifiedEpochSec = nowSec)
        }

    suspend fun saveCustomRadioStreamUrl(channelId: String, rawUrl: String): Result<String> {
        val validated = validateAuthorizedStreamUrl(rawUrl)
            ?: return Result.failure(
                IllegalArgumentException("Enter a valid HTTPS audio stream URL (.mp3, .aac, .m3u8) without embedded credentials or secret keys.")
            )
        prefsRepository.setCustomRadioStream(channelId, validated)
        return Result.success(validated)
    }

    suspend fun clearCustomRadioStreamUrl(channelId: String) {
        prefsRepository.setCustomRadioStream(channelId, null)
    }

    companion object {
        fun curatedGlobalVhfDirectory(): List<VhfRadioChannel> = listOf(
            VhfRadioChannel(
                id = "vhf_emerg_121_5",
                airportIata = "INTL",
                airportIcao = "GUARD",
                airportName = "International Aeronautical Guard",
                city = "Global",
                country = "Worldwide ICAO",
                latitude = 48.8566,
                longitude = 2.3522,
                frequencyMhz = "121.500",
                channelType = VhfChannelType.EMERGENCY_GUARD,
                label = "Emergency & Distress VHF Guard",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "Monitored globally by ATC & SAR • Public rebroadcast disabled by aviation regulations",
                portalUrl = "https://www.icao.int/",
                attribution = "ICAO Annex 10 Aeronautical Guard Frequency"
            ),
            VhfRadioChannel(
                id = "vhf_jfk_twr",
                airportIata = "JFK",
                airportIcao = "KJFK",
                airportName = "New York JFK Intl",
                city = "New York",
                country = "United States",
                latitude = 40.6413,
                longitude = -73.7781,
                frequencyMhz = "119.100",
                channelType = VhfChannelType.TOWER,
                label = "Kennedy Tower (Runways 31L/13R)",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "US public airband listening permitted • Open official LiveATC portal or attach authorized HTTPS audio URL",
                portalUrl = "https://www.liveatc.net/search/?icao=KJFK",
                attribution = "FAA NAS / LiveATC Public Directory"
            ),
            VhfRadioChannel(
                id = "vhf_jfk_app",
                airportIata = "JFK",
                airportIcao = "KJFK",
                airportName = "New York JFK Intl",
                city = "New York",
                country = "United States",
                latitude = 40.6413,
                longitude = -73.7781,
                frequencyMhz = "127.400",
                channelType = VhfChannelType.APPROACH,
                label = "NY TRACON Approach (CAMRN/ROBER)",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "US public airband permitted • Open official LiveATC portal or configure authorized relay URL",
                portalUrl = "https://www.liveatc.net/search/?icao=KJFK",
                attribution = "FAA N90 TRACON / LiveATC Directory"
            ),
            VhfRadioChannel(
                id = "vhf_jfk_atis",
                airportIata = "JFK",
                airportIcao = "KJFK",
                airportName = "New York JFK Intl",
                city = "New York",
                country = "United States",
                latitude = 40.6413,
                longitude = -73.7781,
                frequencyMhz = "128.725",
                channelType = VhfChannelType.ATIS,
                label = "JFK Arrival & Departure ATIS",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "Automated terminal weather & runway broadcast • Official portal active",
                portalUrl = "https://www.liveatc.net/search/?icao=KJFK",
                attribution = "FAA Airport Terminal Info Service"
            ),
            VhfRadioChannel(
                id = "vhf_lax_twr",
                airportIata = "LAX",
                airportIcao = "KLAX",
                airportName = "Los Angeles Intl",
                city = "Los Angeles",
                country = "United States",
                latitude = 33.9416,
                longitude = -118.4085,
                frequencyMhz = "133.900",
                channelType = VhfChannelType.TOWER,
                label = "LAX North Complex Tower (24L/24R)",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "US public airband permitted • Open LiveATC portal or configure authorized HTTPS audio stream",
                portalUrl = "https://www.liveatc.net/search/?icao=KLAX",
                attribution = "FAA / LiveATC Public Directory"
            ),
            VhfRadioChannel(
                id = "vhf_ord_twr",
                airportIata = "ORD",
                airportIcao = "KORD",
                airportName = "Chicago O'Hare Intl",
                city = "Chicago",
                country = "United States",
                latitude = 41.9742,
                longitude = -87.9073,
                frequencyMhz = "120.750",
                channelType = VhfChannelType.TOWER,
                label = "O'Hare North Tower",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "US public airband permitted • Open LiveATC portal or attach authorized HTTPS audio URL",
                portalUrl = "https://www.liveatc.net/search/?icao=KORD",
                attribution = "FAA / LiveATC Public Directory"
            ),
            VhfRadioChannel(
                id = "vhf_yyz_twr",
                airportIata = "YYZ",
                airportIcao = "CYYZ",
                airportName = "Toronto Pearson Intl",
                city = "Toronto",
                country = "Canada",
                latitude = 43.6777,
                longitude = -79.6248,
                frequencyMhz = "118.700",
                channelType = VhfChannelType.TOWER,
                label = "Pearson Tower North/South",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "Canadian public ATC directory • Open LiveATC portal or attach authorized HTTPS audio URL",
                portalUrl = "https://www.liveatc.net/search/?icao=CYYZ",
                attribution = "NAV CANADA / LiveATC Public Directory"
            ),
            VhfRadioChannel(
                id = "vhf_zrh_twr",
                airportIata = "ZRH",
                airportIcao = "LSZH",
                airportName = "Zurich Airport",
                city = "Zurich",
                country = "Switzerland",
                latitude = 47.4582,
                longitude = 8.5555,
                frequencyMhz = "118.100",
                channelType = VhfChannelType.TOWER,
                label = "Zurich Tower (Runways 16/28/14)",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "Public Swiss ATC relay via LiveATC directory or authorized custom HTTPS audio URL",
                portalUrl = "https://www.liveatc.net/search/?icao=LSZH",
                attribution = "Skyguide / LiveATC Directory"
            ),
            VhfRadioChannel(
                id = "vhf_ams_app",
                airportIata = "AMS",
                airportIcao = "EHAM",
                airportName = "Amsterdam Schiphol",
                city = "Amsterdam",
                country = "Netherlands",
                latitude = 52.3105,
                longitude = 4.7683,
                frequencyMhz = "119.055",
                channelType = VhfChannelType.APPROACH,
                label = "Schiphol Approach & Arrival",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "Public Dutch ATC feed directory • Open LiveATC portal or attach authorized stream URL",
                portalUrl = "https://www.liveatc.net/search/?icao=EHAM",
                attribution = "LVNL / LiveATC Directory"
            ),
            VhfRadioChannel(
                id = "vhf_cdg_twr",
                airportIata = "CDG",
                airportIcao = "LFPG",
                airportName = "Paris Charles de Gaulle",
                city = "Paris",
                country = "France",
                latitude = 49.0097,
                longitude = 2.5479,
                frequencyMhz = "119.250",
                channelType = VhfChannelType.TOWER,
                label = "De Gaulle Tower North (09R/27L)",
                legalStatus = RadioLegalStatus.RESTRICTED_JURISDICTION,
                statusNote = "Reference VHF frequency only — French law restricts public airband radio rebroadcasting",
                portalUrl = "https://www.sia.aviation-civile.gouv.fr/",
                attribution = "SIA France Official Aeronautical AIP"
            ),
            VhfRadioChannel(
                id = "vhf_cdg_app",
                airportIata = "CDG",
                airportIcao = "LFPG",
                airportName = "Paris Charles de Gaulle",
                city = "Paris",
                country = "France",
                latitude = 49.0097,
                longitude = 2.5479,
                frequencyMhz = "118.150",
                channelType = VhfChannelType.APPROACH,
                label = "Paris Approach (De Gaulle TMA)",
                legalStatus = RadioLegalStatus.RESTRICTED_JURISDICTION,
                statusNote = "Reference VHF frequency only — French law restricts public airband radio rebroadcasting",
                portalUrl = "https://www.sia.aviation-civile.gouv.fr/",
                attribution = "SIA France Official Aeronautical AIP"
            ),
            VhfRadioChannel(
                id = "vhf_lhr_twr",
                airportIata = "LHR",
                airportIcao = "EGLL",
                airportName = "London Heathrow",
                city = "London",
                country = "United Kingdom",
                latitude = 51.4700,
                longitude = -0.4543,
                frequencyMhz = "118.500",
                channelType = VhfChannelType.TOWER,
                label = "Heathrow Tower (27L/27R)",
                legalStatus = RadioLegalStatus.RESTRICTED_JURISDICTION,
                statusNote = "Reference VHF frequency only — UK Wireless Telegraphy Act prohibits public ATC rebroadcasts",
                portalUrl = "https://www.nats.aero/",
                attribution = "UK NATS Aeronautical Information"
            ),
            VhfRadioChannel(
                id = "vhf_fra_twr",
                airportIata = "FRA",
                airportIcao = "EDDF",
                airportName = "Frankfurt am Main",
                city = "Frankfurt",
                country = "Germany",
                latitude = 50.0379,
                longitude = 8.5622,
                frequencyMhz = "119.900",
                channelType = VhfChannelType.TOWER,
                label = "Frankfurt Tower Center/South",
                legalStatus = RadioLegalStatus.RESTRICTED_JURISDICTION,
                statusNote = "Reference VHF frequency only — German TKG restricts unauthorized airband broadcasts",
                portalUrl = "https://www.dfs.de/",
                attribution = "DFS Deutsche Flugsicherung AIP"
            ),
            VhfRadioChannel(
                id = "vhf_dxb_twr",
                airportIata = "DXB",
                airportIcao = "OMDB",
                airportName = "Dubai Intl",
                city = "Dubai",
                country = "United Arab Emirates",
                latitude = 25.2532,
                longitude = 55.3657,
                frequencyMhz = "118.750",
                channelType = VhfChannelType.TOWER,
                label = "Dubai Tower (12L/30R & 12R/30L)",
                legalStatus = RadioLegalStatus.RESTRICTED_JURISDICTION,
                statusNote = "Reference VHF frequency only — GCAA restricts public airband rebroadcasts",
                portalUrl = "https://www.gcaa.gov.ae/",
                attribution = "UAE GCAA Official AIP"
            ),
            VhfRadioChannel(
                id = "vhf_cmn_twr",
                airportIata = "CMN",
                airportIcao = "GMMN",
                airportName = "Casablanca Mohammed V",
                city = "Casablanca",
                country = "Morocco",
                latitude = 33.3675,
                longitude = -7.5899,
                frequencyMhz = "118.500",
                channelType = VhfChannelType.TOWER,
                label = "Casablanca Tower & Approach (120.700)",
                legalStatus = RadioLegalStatus.RESTRICTED_JURISDICTION,
                statusNote = "Reference VHF frequency only — ONDA/ANRT regulates public airband rebroadcasts",
                portalUrl = "https://www.onda.ma/",
                attribution = "ONDA / AIP Morocco"
            ),
            VhfRadioChannel(
                id = "vhf_hnd_twr",
                airportIata = "HND",
                airportIcao = "RJTT",
                airportName = "Tokyo Haneda",
                city = "Tokyo",
                country = "Japan",
                latitude = 35.5494,
                longitude = 139.7798,
                frequencyMhz = "118.100",
                channelType = VhfChannelType.TOWER,
                label = "Tokyo Tower (Runways 34L/16R & 34R/16L)",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "Public reference frequency & LiveATC Japan directory link",
                portalUrl = "https://www.liveatc.net/search/?icao=RJTT",
                attribution = "JCAB / LiveATC Public Directory"
            ),
            VhfRadioChannel(
                id = "vhf_syd_twr",
                airportIata = "SYD",
                airportIcao = "YSSY",
                airportName = "Sydney Kingsford Smith",
                city = "Sydney",
                country = "Australia",
                latitude = -33.9399,
                longitude = 151.1753,
                frequencyMhz = "120.500",
                channelType = VhfChannelType.TOWER,
                label = "Sydney Tower & Terminal Control",
                legalStatus = RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY,
                statusNote = "Australian public airband directory • Open LiveATC portal or attach authorized HTTPS audio URL",
                portalUrl = "https://www.liveatc.net/search/?icao=YSSY",
                attribution = "Airservices Australia / LiveATC Directory"
            )
        )
    }
}
