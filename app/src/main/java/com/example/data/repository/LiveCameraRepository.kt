package com.example.data.repository

import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AirportCameraFeed
import com.example.data.model.CameraStreamStatus
import com.example.data.model.CameraViewZone
import com.example.data.model.StreamFormat
import com.example.data.model.validateAuthorizedStreamUrl
import com.example.data.remote.LiveCameraNetworkModule
import com.example.data.remote.LiveCameraParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class LiveDirectoryResult(
    val cameras: List<AirportCameraFeed>,
    val warningMessage: String? = null
)

class LiveCameraRepository(
    private val prefsRepository: UserPreferencesRepository
) {
    suspend fun loadCameraDirectory(
        customStreams: Map<String, String>
    ): LiveDirectoryResult = withContext(Dispatchers.IO) {
        val baseCatalog = curatedInternationalCatalog()
        val liveFaaResult = withTimeoutOrNull(5000L) {
            runCatching {
                val response = LiveCameraNetworkModule.faaWeatherCamsService.getSites()
                if (!response.isSuccessful) {
                    error("FAA WeatherCams API HTTP ${response.code()}")
                }
                val body = response.body()?.string().orEmpty()
                LiveCameraParsers.parseFaaWeatherCamSites(body, limit = 24)
            }
        } ?: Result.failure(IllegalStateException("FAA WeatherCams lookup timed out"))

        val faaSites = liveFaaResult.getOrElse { emptyList() }
        val warning = liveFaaResult.exceptionOrNull()?.let {
            "FAA live camera registry unavailable (${it.message ?: "network error"}) — showing curated international directory"
        }

        val combined = (faaSites + baseCatalog)
            .distinctBy { it.id }
            .map { feed -> applyCustomStreamOverride(feed, customStreams[feed.id]) }

        LiveDirectoryResult(
            cameras = combined,
            warningMessage = warning
        )
    }

    suspend fun verifyAndRefreshCamera(
        camera: AirportCameraFeed
    ): AirportCameraFeed = withContext(Dispatchers.IO) {
        val nowSec = System.currentTimeMillis() / 1000L

        // 1. If user or catalog configured a direct HTTPS HLS/MP4 stream URL, verify reachability live
        val directUrl = camera.streamUrl
        if (!directUrl.isNullOrBlank()) {
            val probe = LiveCameraNetworkModule.probeStreamEndpoint(directUrl)
            return@withContext camera.copy(
                status = if (probe.isReachable) CameraStreamStatus.OPERATIONAL else CameraStreamStatus.OFFLINE,
                statusNote = probe.detail,
                lastVerifiedEpochSec = probe.verifiedAtEpochSec
            )
        }

        // 2. If it is a live FAA WeatherCam site, fetch live directional runway frames
        val siteId = camera.faaSiteId
        if (siteId != null) {
            return@withContext runCatching {
                val resp = LiveCameraNetworkModule.faaWeatherCamsService.getSiteSummary(siteId)
                if (!resp.isSuccessful) {
                    return@runCatching camera.copy(
                        status = CameraStreamStatus.OFFLINE,
                        statusNote = "FAA WeatherCam returned HTTP ${resp.code()}",
                        lastVerifiedEpochSec = nowSec
                    )
                }
                val body = resp.body()?.string().orEmpty()
                val frames = LiveCameraParsers.parseFaaSiteSummaryFrames(body)
                if (frames.isNotEmpty()) {
                    camera.copy(
                        angleFrames = frames,
                        snapshotImageUrl = frames.first().imageUrl,
                        status = CameraStreamStatus.OPERATIONAL,
                        statusNote = "${frames.size} live directional runway view(s) verified",
                        lastVerifiedEpochSec = nowSec
                    )
                } else {
                    camera.copy(
                        status = CameraStreamStatus.OFFLINE,
                        statusNote = "No public camera frames currently published by FAA site #$siteId",
                        lastVerifiedEpochSec = nowSec
                    )
                }
            }.getOrElse { err ->
                camera.copy(
                    status = CameraStreamStatus.OFFLINE,
                    statusNote = err.message ?: "Unable to reach FAA camera endpoint",
                    lastVerifiedEpochSec = nowSec
                )
            }
        }

        // 3. Otherwise it requires an authorized external stream configuration or web portal view
        camera.copy(
            status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
            lastVerifiedEpochSec = nowSec
        )
    }

    suspend fun saveCustomStreamUrl(cameraId: String, rawUrl: String): Result<String> {
        val validated = validateAuthorizedStreamUrl(rawUrl)
            ?: return Result.failure(
                IllegalArgumentException("Enter a valid HTTPS stream URL without embedded credentials or secret keys.")
            )
        prefsRepository.setCustomCameraStream(cameraId, validated)
        return Result.success(validated)
    }

    suspend fun clearCustomStreamUrl(cameraId: String) {
        prefsRepository.setCustomCameraStream(cameraId, null)
    }

    private fun applyCustomStreamOverride(
        feed: AirportCameraFeed,
        customUrl: String?
    ): AirportCameraFeed {
        val validUrl = customUrl?.let { validateAuthorizedStreamUrl(it) } ?: return feed
        return feed.copy(
            streamUrl = validUrl,
            streamFormat = if (validUrl.contains(".m3u8", ignoreCase = true)) {
                StreamFormat.HLS
            } else {
                StreamFormat.MP4_DASH
            },
            status = CameraStreamStatus.OPERATIONAL,
            statusNote = "Authorized custom stream configured • Tap Verify to probe endpoint",
            isUserConfigured = true
        )
    }

    companion object {
        fun curatedInternationalCatalog(): List<AirportCameraFeed> = listOf(
            AirportCameraFeed(
                id = "zrh_dock_e_runway28",
                airportName = "Zurich Airport",
                iataCode = "ZRH",
                icaoCode = "LSZH",
                city = "Zurich",
                country = "Switzerland",
                latitude = 47.4582,
                longitude = 8.5555,
                cameraTitle = "ZRH • Dock E & Runway 28",
                cameraLocation = "Midfield Dock E overlooking Runway 28 & Taxiways",
                viewZone = CameraViewZone.RUNWAY,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://www.zurich-airport.com/passengers-and-visitors/airport-experience/webcams",
                attribution = "Flughafen Zürich AG (Official Public Webcams)",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Official public portal active • Configure an authorized .m3u8 URL or open official web portal"
            ),
            AirportCameraFeed(
                id = "zrh_dock_b_apron",
                airportName = "Zurich Airport",
                iataCode = "ZRH",
                icaoCode = "LSZH",
                city = "Zurich",
                country = "Switzerland",
                latitude = 47.4510,
                longitude = 8.5618,
                cameraTitle = "ZRH • Dock B Parking & Apron",
                cameraLocation = "Terminal Dock B Stands & Pushback Apron",
                viewZone = CameraViewZone.PARKING_APRON,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://www.zurich-airport.com/passengers-and-visitors/airport-experience/webcams",
                attribution = "Flughafen Zürich AG (Official Public Webcams)",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Official public portal active • Direct HLS requires authorized relay URL"
            ),
            AirportCameraFeed(
                id = "lax_rwy24_corridor",
                airportName = "Los Angeles International Airport",
                iataCode = "LAX",
                icaoCode = "KLAX",
                city = "Los Angeles",
                country = "United States",
                latitude = 33.9416,
                longitude = -118.4085,
                cameraTitle = "LAX • North Complex Runways 24L/24R",
                cameraLocation = "North Airfield Threshold & Final Approach Corridor",
                viewZone = CameraViewZone.LANDING,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://airportwebcams.net/los-angeles-lax-live-stream/",
                attribution = "Public Aviation Broadcast Directory",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Public broadcast hosted externally • Open portal or attach licensed .m3u8 URL"
            ),
            AirportCameraFeed(
                id = "ams_polderbaan_takeoff",
                airportName = "Amsterdam Airport Schiphol",
                iataCode = "AMS",
                icaoCode = "EHAM",
                city = "Amsterdam",
                country = "Netherlands",
                latitude = 52.3105,
                longitude = 4.7683,
                cameraTitle = "AMS • Polderbaan 18R/36L Departure View",
                cameraLocation = "North Departure Runway 36L Corridor",
                viewZone = CameraViewZone.TAKEOFF,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://airportwebcams.net/amsterdam-schiphol-live-webcam/",
                attribution = "Schiphol Spotting Broadcast Network",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Public spotter stream hosted externally • Direct HLS requires provider configuration"
            ),
            AirportCameraFeed(
                id = "lhr_27l_landing",
                airportName = "London Heathrow Airport",
                iataCode = "LHR",
                icaoCode = "EGLL",
                city = "London",
                country = "United Kingdom",
                latitude = 51.4700,
                longitude = -0.4543,
                cameraTitle = "LHR • Runway 27L/27R Final Approach",
                cameraLocation = "East Approach Glideslope & Touchdown Zone",
                viewZone = CameraViewZone.LANDING,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://airportwebcams.net/london-heathrow-webcam-live/",
                attribution = "Public Aviation Webcams Directory",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Hosted on external broadcast player • Configure authorized .m3u8 URL to play in-app"
            ),
            AirportCameraFeed(
                id = "lhr_t5_terminal",
                airportName = "London Heathrow Airport",
                iataCode = "LHR",
                icaoCode = "EGLL",
                city = "London",
                country = "United Kingdom",
                latitude = 51.4713,
                longitude = -0.4898,
                cameraTitle = "LHR • Terminal 5 Concourse & Stands",
                cameraLocation = "Terminal 5 West Ramp & Heavy Gate Parking",
                viewZone = CameraViewZone.TERMINAL,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://airportwebcams.net/london-heathrow-webcam-live/",
                attribution = "Public Aviation Webcams Directory",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "External web portal stream • No unauthenticated direct .m3u8 exposed"
            ),
            AirportCameraFeed(
                id = "hnd_rwyc_takeoff",
                airportName = "Tokyo Haneda Airport",
                iataCode = "HND",
                icaoCode = "RJTT",
                city = "Tokyo",
                country = "Japan",
                latitude = 35.5494,
                longitude = 139.7798,
                cameraTitle = "HND • Runway C & Terminal 2 Deck",
                cameraLocation = "Tokyo Bay Departure Track & Terminal 2 Observation",
                viewZone = CameraViewZone.TAKEOFF,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://airportwebcams.net/tokyo-haneda-airport-live-webcam/",
                attribution = "Public Broadcaster Aviation Live Feed",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "External broadcaster feed • Open public portal or configure authorized HLS URL"
            ),
            AirportCameraFeed(
                id = "prg_rwy06_24",
                airportName = "Vaclav Havel Airport Prague",
                iataCode = "PRG",
                icaoCode = "LKPR",
                city = "Prague",
                country = "Czech Republic",
                latitude = 50.1008,
                longitude = 14.2600,
                cameraTitle = "PRG • Runway 06/24 & Terminal 1",
                cameraLocation = "Main Runway Crossing & Terminal 1 Apron",
                viewZone = CameraViewZone.RUNWAY,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://www.prg.aero/en",
                attribution = "Prague Airport Public Operations Portal",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Official portal camera • Requires external stream URL for native playback"
            ),
            AirportCameraFeed(
                id = "cdg_t2e_apron",
                airportName = "Paris Charles de Gaulle Airport",
                iataCode = "CDG",
                icaoCode = "LFPG",
                city = "Paris",
                country = "France",
                latitude = 49.0097,
                longitude = 2.5479,
                cameraTitle = "CDG • Terminal 2E & North Doublet",
                cameraLocation = "Terminal 2E Widebody Ramp & 09R/27L Approach",
                viewZone = CameraViewZone.TERMINAL,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://www.parisaeroport.fr/en",
                attribution = "Paris Aéroport Official Portal",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "No public raw HLS feed published • Attach an authorized relay URL if licensed"
            ),
            AirportCameraFeed(
                id = "jfk_31l_departure",
                airportName = "John F. Kennedy International Airport",
                iataCode = "JFK",
                icaoCode = "KJFK",
                city = "New York",
                country = "United States",
                latitude = 40.6413,
                longitude = -73.7781,
                cameraTitle = "JFK • Runway 31L/13R Departure Corridor",
                cameraLocation = "Jamaica Bay Departure & Terminal 4 Ramp View",
                viewZone = CameraViewZone.TAKEOFF,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://airportwebcams.net/new-york-jfk-live-webcam/",
                attribution = "Public Aviation Broadcast Directory",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Hosted on external broadcast player • Configure authorized .m3u8 URL"
            ),
            AirportCameraFeed(
                id = "dxb_rwy30r_landing",
                airportName = "Dubai International Airport",
                iataCode = "DXB",
                icaoCode = "OMDB",
                city = "Dubai",
                country = "United Arab Emirates",
                latitude = 25.2532,
                longitude = 55.3657,
                cameraTitle = "DXB • Runway 30R Arrival & Concourse B",
                cameraLocation = "East Approach Threshold & Concourse B Apron",
                viewZone = CameraViewZone.LANDING,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://www.dubaiairports.ae/",
                attribution = "Dubai Airports Official Portal",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Requires authorized operator stream URL for direct video playback"
            ),
            AirportCameraFeed(
                id = "cmn_rwy35l_runway",
                airportName = "Casablanca Mohammed V Airport",
                iataCode = "CMN",
                icaoCode = "GMMN",
                city = "Casablanca",
                country = "Morocco",
                latitude = 33.3675,
                longitude = -7.5899,
                cameraTitle = "CMN • Runway 35L/17R & Terminal 1",
                cameraLocation = "Main Airfield Apron & Runway 35L Threshold",
                viewZone = CameraViewZone.RUNWAY,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://www.onda.ma/en/",
                attribution = "ONDA Official Aviation Portal",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Official portal link • Requires authorized stream configuration"
            ),
            AirportCameraFeed(
                id = "fra_rwy25c_apron",
                airportName = "Frankfurt Airport",
                iataCode = "FRA",
                icaoCode = "EDDF",
                city = "Frankfurt",
                country = "Germany",
                latitude = 50.0379,
                longitude = 8.5622,
                cameraTitle = "FRA • Runway 25C & Terminal 1 Apron",
                cameraLocation = "Center Runway Operations & Concourse A/B Apron",
                viewZone = CameraViewZone.PARKING_APRON,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://www.frankfurt-airport.com/en.html",
                attribution = "Fraport AG Official Airport Portal",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Official portal link • Attach licensed .m3u8 stream for live playback"
            ),
            AirportCameraFeed(
                id = "sin_changi_t3_runway",
                airportName = "Singapore Changi Airport",
                iataCode = "SIN",
                icaoCode = "WSSS",
                city = "Singapore",
                country = "Singapore",
                latitude = 1.3644,
                longitude = 103.9915,
                cameraTitle = "SIN • Runway 02L/20R & Terminal 3",
                cameraLocation = "Runway 02L Approach & Terminal 3 Viewing Mall",
                viewZone = CameraViewZone.LANDING,
                streamFormat = StreamFormat.OFFICIAL_WEB_PORTAL,
                officialPortalUrl = "https://www.changiairport.com/",
                attribution = "Changi Airport Group Public Portal",
                status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED,
                statusNote = "Official public portal • Configure an authorized HLS relay if available"
            )
        )
    }
}
