package com.example

import com.example.data.model.AdsbDbRouteData
import com.example.data.model.AircraftTypeLookup
import com.example.data.model.AirportCameraFeed
import com.example.data.model.AirportWaypoint
import com.example.data.model.AppConfig
import com.example.data.model.CameraStreamStatus
import com.example.data.model.CameraViewZone
import com.example.data.model.ContentFreshness
import com.example.data.model.EffectiveAccessPolicy
import com.example.data.model.FlightPhase
import com.example.data.model.FlightRouteItinerary
import com.example.data.model.FlightState
import com.example.data.model.GreatCircleMath
import com.example.data.model.LegStatus
import com.example.data.model.LiveDirectoryStatusFilter
import com.example.data.model.LiveNavigationSection
import com.example.data.model.OpenSkyFlightLegRecord
import com.example.data.model.OwnerPreviewMode
import com.example.data.model.ProBillingCycle
import com.example.data.model.ProEntitlement
import com.example.data.model.RadarFilterCriteria
import com.example.data.model.RadarStatusFilter
import com.example.data.model.RadioLegalStatus
import com.example.data.model.RealTimeFlightKinematics
import com.example.data.model.SquawkAlertLevel
import com.example.data.model.AirspaceHub
import com.example.data.model.AviationRole
import com.example.data.model.SpotterLogDraft
import com.example.data.model.StreamFormat
import com.example.data.model.TransponderSignalProfile
import com.example.data.model.UnitSystem
import com.example.data.model.UserProfile
import com.example.data.model.UserProfileDraft
import com.example.data.model.VerticalTrend
import com.example.data.model.VhfChannelType
import com.example.data.model.extractAirlinePrefix
import com.example.data.model.mergeStopoverItinerary
import com.example.data.model.sanitizeSearchToken
import com.example.data.model.validateAuthorizedStreamUrl
import com.example.data.remote.IcaoCountryLookup
import com.example.data.repository.AirspaceApiException
import com.example.data.repository.LiveCameraRepository
import com.example.data.repository.ProviderCooldownTracker
import com.example.data.repository.RouteAndRadioRepository
import com.example.data.model.AppRouteGuard
import com.example.data.model.AuthScreenDestination
import com.example.data.model.AuthSessionState
import com.example.data.model.AuthValidationRules
import com.example.data.model.AviatorOnboardingInput
import com.example.data.model.RegistrationFieldError
import com.example.data.model.RegistrationFormInput
import com.example.data.model.RouteAccessDecision
import com.example.data.model.UsernameReservation
import com.example.data.model.isProfileOnboardingComplete
import com.example.ui.LiveVideoViewModel
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun flightStateTelemetryFormattingAndPhaseAreAccurate() {
        val cruiseFlight = FlightState(
            icao24 = "39cf04",
            callsign = "AFR123  ",
            originCountry = "France",
            latitude = 48.8566,
            longitude = 2.3522,
            altitudeMeters = 10668.0,
            velocityMps = 240.0,
            trueTrackDeg = 180.0f,
            verticalRateMps = 0.0,
            onGround = false,
            squawk = "1000"
        )

        assertEquals("AFR123", cruiseFlight.displayCallsign)
        assertFalse(cruiseFlight.onGround)
        assertEquals(FlightPhase.CRUISE, cruiseFlight.flightPhase)
        assertEquals("S", cruiseFlight.compassDirection)
        assertEquals("35000 ft", cruiseFlight.formatAltitude(UnitSystem.AVIATION))
        assertEquals("10668 m", cruiseFlight.formatAltitude(UnitSystem.METRIC))
    }

    @Test
    fun emergencySquawkAndCountryLookupWorkCorrectly() {
        val emergencyFlight = FlightState(
            icao24 = "400a12",
            callsign = "BAW123",
            originCountry = IcaoCountryLookup.fromHexOrReg("400a12", "G-STBA"),
            latitude = 51.47,
            longitude = -0.45,
            altitudeMeters = 10972.8,
            velocityMps = 246.9,
            trueTrackDeg = 90.0f,
            verticalRateMps = 0.0,
            onGround = false,
            squawk = "7700",
            aircraftTypeCode = "B77W",
            aircraftModelName = AircraftTypeLookup.resolveModel("B77W")
        )

        assertEquals("United Kingdom", emergencyFlight.originCountry)
        assertEquals("Boeing 777-300ER", emergencyFlight.aircraftModelName)
        assertTrue(emergencyFlight.isEmergencySquawk)
        assertEquals(FlightPhase.EMERGENCY, emergencyFlight.flightPhase)
        assertEquals("E", emergencyFlight.compassDirection)
        assertEquals("FL360", emergencyFlight.flightLevelLabel)

        val distToParis = emergencyFlight.distanceNmTo(48.8566, 2.3522)
        assertTrue(distToParis in 180.0..200.0)
        val bearingFromParis = emergencyFlight.bearingDegFrom(48.8566, 2.3522)
        assertTrue(bearingFromParis in 310..335)
    }

    @Test
    fun providerCooldownTrackerRespectsRetryAfterBoundsAndExpiry() {
        var nowMs = 1_000_000L
        val tracker = ProviderCooldownTracker(clockMs = { nowMs })

        assertFalse(tracker.isOpenSkyInCooldown())
        assertFalse(tracker.isAdsbInCooldown())

        // Clamps below minimum 10s
        val clampedLow = tracker.recordOpenSkyRateLimit("2")
        assertEquals(10, clampedLow)
        assertTrue(tracker.isOpenSkyInCooldown())
        assertEquals(10, tracker.openSkyRemainingSec())

        // Clamps above maximum 300s
        val clampedHigh = tracker.recordAdsbRateLimit("999")
        assertEquals(300, clampedHigh)
        assertTrue(tracker.isAdsbInCooldown())

        // Invalid header uses provider default
        assertEquals(45, ProviderCooldownTracker.parseRetryAfterSeconds("not-a-number", 45))
        assertEquals(25, ProviderCooldownTracker.parseRetryAfterSeconds(null, 25))

        // Advances clock past OpenSky 10s window while ADS-B remains in cooldown
        nowMs += 11_000L
        assertFalse(tracker.isOpenSkyInCooldown())
        assertEquals(0, tracker.openSkyRemainingSec())
        assertTrue(tracker.isAdsbInCooldown())
    }

    @Test
    fun sanitizeSearchTokenCleansAndTruncatesInput() {
        assertEquals("AFR123", sanitizeSearchToken("  afr 123 / !@# "))
        assertEquals("G-STBA", sanitizeSearchToken("g-stba"))
        assertEquals("AB12CD34EF56", sanitizeSearchToken("ab12cd34ef567890"))
        assertEquals("", sanitizeSearchToken("   ...///   "))
    }

    @Test
    fun flightFreshnessAndAgeFormattingReflectContactTimestamp() {
        val nowSec = 1_700_000_000L
        val liveFlight = FlightState(
            icao24 = "abc123",
            callsign = "DAL10",
            originCountry = "United States",
            latitude = 40.0,
            longitude = -74.0,
            altitudeMeters = 9000.0,
            velocityMps = 220.0,
            trueTrackDeg = 45f,
            verticalRateMps = 0.0,
            onGround = false,
            squawk = "1200",
            lastContactEpochSec = nowSec - 10L
        )
        assertFalse(liveFlight.isStale(nowSec))
        assertEquals("Live", liveFlight.formatContactAge(nowSec))

        val recentSecFlight = liveFlight.copy(lastContactEpochSec = nowSec - 55L)
        assertFalse(recentSecFlight.isStale(nowSec))
        assertEquals("55s ago", recentSecFlight.formatContactAge(nowSec))

        val staleMinFlight = liveFlight.copy(lastContactEpochSec = nowSec - 180L)
        assertTrue(staleMinFlight.isStale(nowSec))
        assertEquals("3m ago", staleMinFlight.formatContactAge(nowSec))

        val staleHourFlight = liveFlight.copy(lastContactEpochSec = nowSec - 7200L)
        assertTrue(staleHourFlight.isStale(nowSec))
        assertEquals("2h ago", staleHourFlight.formatContactAge(nowSec))
    }

    @Test
    fun airspaceApiExceptionExposesRateLimitMetadata() {
        val ex = AirspaceApiException(
            message = "OpenSky rate limit (429)",
            isRateLimited = true,
            retryAfterSec = 45
        )
        assertEquals("OpenSky rate limit (429)", ex.message)
        assertTrue(ex.isRateLimited)
        assertEquals(45, ex.retryAfterSec)
    }

    @Test
    fun radarFilterCriteriaFiltersByStatusAltitudeSpeedAndAirline() {
        val highCruiseAirFrance = FlightState(
            icao24 = "39cf01",
            callsign = "AFR402",
            originCountry = "France",
            latitude = 48.8,
            longitude = 2.3,
            altitudeMeters = 10_972.8, // ~36,000 ft
            velocityMps = 257.2, // ~500 kt
            trueTrackDeg = 90f,
            verticalRateMps = 0.0,
            onGround = false,
            squawk = "1000"
        )
        val landedBritishAirways = FlightState(
            icao24 = "400b22",
            callsign = "BAW11",
            originCountry = "United Kingdom",
            latitude = 51.47,
            longitude = -0.45,
            altitudeMeters = 0.0,
            velocityMps = 5.1, // ~10 kt
            trueTrackDeg = 270f,
            verticalRateMps = 0.0,
            onGround = true,
            squawk = "2000"
        )
        val lowSlowCessna = FlightState(
            icao24 = "a12345",
            callsign = "N172SP",
            originCountry = "United States",
            latitude = 40.6,
            longitude = -73.7,
            altitudeMeters = 1524.0, // ~5,000 ft
            velocityMps = 51.4, // ~100 kt
            trueTrackDeg = 180f,
            verticalRateMps = 2.0,
            onGround = false,
            squawk = "1200"
        )

        val defaultCriteria = RadarFilterCriteria()
        assertFalse(defaultCriteria.isActive)
        assertEquals(0, defaultCriteria.activeFilterCount)
        assertTrue(defaultCriteria.matches(highCruiseAirFrance))
        assertTrue(defaultCriteria.matches(landedBritishAirways))

        // Airborne vs Landed
        val airborneOnly = RadarFilterCriteria(status = RadarStatusFilter.AIRBORNE)
        assertTrue(airborneOnly.matches(highCruiseAirFrance))
        assertTrue(airborneOnly.matches(lowSlowCessna))
        assertFalse(airborneOnly.matches(landedBritishAirways))

        val landedOnly = RadarFilterCriteria(status = RadarStatusFilter.LANDED)
        assertFalse(landedOnly.matches(highCruiseAirFrance))
        assertTrue(landedOnly.matches(landedBritishAirways))

        // Altitude range
        val highAlt = RadarFilterCriteria(minAltitudeFeet = 28_000)
        assertTrue(highAlt.matches(highCruiseAirFrance))
        assertFalse(highAlt.matches(lowSlowCessna))
        assertFalse(highAlt.matches(landedBritishAirways))

        // Speed range
        val fastJet = RadarFilterCriteria(minSpeedKnots = 400)
        assertTrue(fastJet.matches(highCruiseAirFrance))
        assertFalse(fastJet.matches(lowSlowCessna))

        // Airline prefix + combined count
        val combined = RadarFilterCriteria(
            status = RadarStatusFilter.AIRBORNE,
            minAltitudeFeet = 30_000,
            minSpeedKnots = 450,
            airlineCode = " afr "
        )
        assertTrue(combined.isActive)
        assertEquals(4, combined.activeFilterCount)
        assertTrue(combined.matches(highCruiseAirFrance))
        assertFalse(combined.matches(lowSlowCessna))
        assertFalse(combined.matches(landedBritishAirways))

        // Airline prefix extraction
        assertEquals("AFR", extractAirlinePrefix("AFR402"))
        assertEquals("BAW", extractAirlinePrefix("  baw11 "))
        assertEquals(null, extractAirlinePrefix("N172SP"))
    }

    @Test
    fun validateAuthorizedStreamUrlEnforcesHttpsAndBlocksCredentials() {
        assertEquals(
            "https://cdn.airport.example/live/runway28.m3u8",
            validateAuthorizedStreamUrl("  https://cdn.airport.example/live/runway28.m3u8 ")
        )
        // Reject cleartext http
        assertNull(validateAuthorizedStreamUrl("http://cdn.airport.example/live/runway28.m3u8"))
        // Reject embedded userInfo credentials
        assertNull(validateAuthorizedStreamUrl("https://user:pass@cdn.airport.example/stream.m3u8"))
        // Reject secret/password/api_key query parameters
        assertNull(validateAuthorizedStreamUrl("https://cdn.airport.example/stream.m3u8?api_key=123"))
        assertNull(validateAuthorizedStreamUrl("https://cdn.airport.example/stream.m3u8?password=abc"))
        assertNull(validateAuthorizedStreamUrl("https://cdn.airport.example/stream.m3u8?secret=xyz"))
        assertNull(validateAuthorizedStreamUrl("https://cdn.airport.example/stream.m3u8?client_secret=xyz"))
        assertNull(validateAuthorizedStreamUrl("https://cdn.airport.example/stream.m3u8?bearer=tok"))
        // Reject blank
        assertNull(validateAuthorizedStreamUrl("   "))
    }

    @Test
    fun airportCameraFeedSearchSectionStatusFreshnessAndDistanceMatchAccurately() {
        val cam = AirportCameraFeed(
            id = "zrh_test",
            airportName = "Zurich Airport",
            iataCode = "ZRH",
            icaoCode = "LSZH",
            city = "Zurich",
            country = "Switzerland",
            latitude = 47.4582,
            longitude = 8.5555,
            cameraTitle = "ZRH • Dock E & Runway 28",
            cameraLocation = "Runway 28 Takeoff Corridor",
            viewZone = CameraViewZone.TAKEOFF,
            streamFormat = StreamFormat.HLS,
            streamUrl = "https://stream.example.com/zrh.m3u8",
            officialPortalUrl = "https://www.zurich-airport.com/",
            attribution = "Flughafen Zürich AG",
            status = CameraStreamStatus.OPERATIONAL,
            statusNote = "Verified",
            lastVerifiedEpochSec = 1_700_000_000L
        )

        assertTrue(cam.matchesSearch("zurich"))
        assertTrue(cam.matchesSearch("LSZH"))
        assertTrue(cam.matchesSearch("switzerland"))
        assertFalse(cam.matchesSearch("tokyo"))

        assertTrue(cam.matchesSection(LiveNavigationSection.AIRPORT_LIVE))
        assertTrue(cam.matchesSection(LiveNavigationSection.TAKEOFF_LIVE))
        assertFalse(cam.matchesSection(LiveNavigationSection.LANDING_LIVE))
        assertTrue(cam.matchesSection(LiveNavigationSection.CAMERA_MAP))

        // Non-operational takeoff feeds must NOT appear in verified TAKEOFF_LIVE section
        val unverifiedTakeoff = cam.copy(status = CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED, streamUrl = null)
        assertFalse(unverifiedTakeoff.matchesSection(LiveNavigationSection.TAKEOFF_LIVE))
        val offlineTakeoff = cam.copy(status = CameraStreamStatus.OFFLINE)
        assertFalse(offlineTakeoff.matchesSection(LiveNavigationSection.TAKEOFF_LIVE))

        // Content freshness distinction: LIVE, DELAYED, RECORDED, UNAVAILABLE
        assertEquals(ContentFreshness.LIVE, cam.contentFreshness)
        assertEquals(
            ContentFreshness.DELAYED,
            cam.copy(streamFormat = StreamFormat.PUBLIC_WEATHERCAM_FEED, streamUrl = null).contentFreshness
        )
        assertEquals(
            ContentFreshness.RECORDED,
            cam.copy(streamUrl = "https://stream.example.com/archive.mp4", isRecordedArchive = true).contentFreshness
        )
        assertEquals(ContentFreshness.UNAVAILABLE, unverifiedTakeoff.contentFreshness)
        assertEquals(ContentFreshness.UNAVAILABLE, offlineTakeoff.contentFreshness)

        assertTrue(cam.matchesStatusFilter(LiveDirectoryStatusFilter.ALL))
        assertTrue(cam.matchesStatusFilter(LiveDirectoryStatusFilter.OPERATIONAL))
        assertFalse(cam.matchesStatusFilter(LiveDirectoryStatusFilter.OFFLINE))

        assertEquals("Verified 2m ago", cam.formatLastVerified(1_700_000_120L))

        // Distance from Zurich airport to Basel (~42 NM)
        val distNm = cam.distanceNmTo(47.59, 7.53)
        assertTrue(distNm in 35.0..50.0)
    }

    @Test
    fun flightCameraIntegrationLinksRouteAirportsWithoutFalseFilmingClaim() {
        val catalog = LiveCameraRepository.curatedInternationalCatalog()
        val flightOverAtlantic = FlightState(
            icao24 = "39cf04",
            callsign = "AFR006",
            originCountry = "France",
            latitude = 50.0,
            longitude = -30.0,
            altitudeMeters = 11_000.0,
            velocityMps = 250.0,
            trueTrackDeg = 280f,
            verticalRateMps = 0.0,
            onGround = false,
            squawk = "1000"
        )
        val route = FlightRouteItinerary(
            callsign = "AFR006",
            icao24 = "39cf04",
            origin = AirportWaypoint("LFPG", "CDG", "Paris CDG", "Paris", "France", 49.0097, 2.5479),
            destination = AirportWaypoint("KJFK", "JFK", "New York JFK", "New York", "United States", 40.6413, -73.7781),
            resolvedFrom = "ADSBDB"
        )

        val relations = LiveVideoViewModel.matchCamerasForFlight(
            allCameras = catalog,
            flight = flightOverAtlantic,
            route = route
        )

        assertTrue(relations.any { it.camera.iataCode == "CDG" && it.relationLabel.contains("Origin Airport") })
        assertTrue(relations.any { it.camera.iataCode == "JFK" && it.relationLabel.contains("Destination Airport") })
        assertTrue(relations.all { !it.isVerifiedFilmingFlight })
    }

    @Test
    fun curatedInternationalCatalogEnforcesHttpsAndHonestStatus() {
        val catalog = LiveCameraRepository.curatedInternationalCatalog()
        assertTrue(catalog.size >= 12)
        catalog.forEach { feed ->
            assertTrue(feed.officialPortalUrl.startsWith("https://"))
            assertNull(feed.streamUrl)
            assertEquals(CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED, feed.status)
            assertTrue(feed.attribution.isNotBlank())
        }
    }

    @Test
    fun greatCircleMathComputesArcProgressAndEta() {
        // Paris CDG -> New York JFK (~3150 NM)
        val cdgLat = 49.0097
        val cdgLon = 2.5479
        val jfkLat = 40.6413
        val jfkLon = -73.7781

        val totalNm = GreatCircleMath.distanceNm(cdgLat, cdgLon, jfkLat, jfkLon)
        assertTrue(totalNm in 3100.0..3250.0)

        val arc = GreatCircleMath.interpolateGreatCircle(cdgLat, cdgLon, jfkLat, jfkLon, segments = 16)
        assertEquals(17, arc.size)
        assertEquals(cdgLat, arc.first().latitude, 0.01)
        assertEquals(jfkLat, arc.last().latitude, 0.01)

        val midPoint = arc[8]
        val progress = GreatCircleMath.computeProgressRatio(
            cdgLat, cdgLon, jfkLat, jfkLon, midPoint.latitude, midPoint.longitude
        )
        assertTrue(progress in 0.45f..0.55f)

        val etaMinutes = GreatCircleMath.estimateRemainingMinutes(remainingNm = 450.0, velocityMps = 231.5) // ~450 kt
        assertEquals(60, etaMinutes)
        assertEquals("1h 0m", GreatCircleMath.formatEta(etaMinutes))
        assertEquals("42m", GreatCircleMath.formatEta(42))
        assertEquals("--", GreatCircleMath.formatEta(null))
    }

    @Test
    fun mergeStopoverItineraryReconstructsEscalesWithoutFabrication() {
        val dbRoute = AdsbDbRouteData(
            callsign = "AFR006",
            airlineName = "Air France",
            origin = AirportWaypoint("LFPG", "CDG", "Paris Charles de Gaulle", "Paris", "France", 49.0097, 2.5479),
            destination = AirportWaypoint("KJFK", "JFK", "New York JFK", "New York", "United States", 40.6413, -73.7781)
        )
        val recentLegs = listOf(
            OpenSkyFlightLegRecord(
                icao24 = "39cf01",
                callsign = "AFR123",
                departureIcao = "GMMN", // Casablanca -> CDG stopover leg
                arrivalIcao = "LFPG",
                firstSeenEpochSec = 1_700_000_000L,
                lastSeenEpochSec = 1_700_010_000L
            )
        )

        val itinerary = mergeStopoverItinerary(
            callsign = "AFR006",
            icao24 = "39cf01",
            adsbDbRoute = dbRoute,
            recentLegs = recentLegs
        )

        assertEquals("GMMN", itinerary.origin?.icaoCode)
        assertEquals("KJFK", itinerary.destination?.icaoCode)
        assertEquals(1, itinerary.stopovers.size)
        assertEquals("LFPG", itinerary.stopovers.first().icaoCode)
        assertEquals(2, itinerary.legs.size)
        assertEquals(LegStatus.COMPLETED_STOPOVER, itinerary.legs[0].status)
        assertEquals(LegStatus.ACTIVE_IN_FLIGHT, itinerary.legs[1].status)
        assertEquals("ADSBDB + OpenSky Multi-Leg", itinerary.resolvedFrom)

        val emptyItinerary = mergeStopoverItinerary(
            callsign = "UNKNOWN1",
            icao24 = "abc123",
            adsbDbRoute = null,
            recentLegs = emptyList()
        )
        assertFalse(emptyItinerary.hasResolvedEndpoints)
        assertTrue(emptyItinerary.stopovers.isEmpty())
        assertTrue(emptyItinerary.errorMessage != null)
    }

    @Test
    fun transponderSignalProfileDecodesEmergencyAndVfrSquawks() {
        val base = FlightState(
            icao24 = "39cf01",
            callsign = "AFR402",
            originCountry = "France",
            latitude = 48.8,
            longitude = 2.3,
            altitudeMeters = 10_000.0,
            velocityMps = 250.0,
            trueTrackDeg = 90f,
            verticalRateMps = 0.0,
            onGround = false,
            squawk = "7700"
        )

        val p7700 = TransponderSignalProfile.fromFlight(base, UnitSystem.AVIATION)
        assertEquals(SquawkAlertLevel.EMERGENCY_7700, p7700.alertLevel)
        assertTrue(p7700.squawkMeaning.contains("MAYDAY"))

        val p7600 = TransponderSignalProfile.fromFlight(base.copy(squawk = "7600"), UnitSystem.AVIATION)
        assertEquals(SquawkAlertLevel.RADIO_FAILURE_7600, p7600.alertLevel)
        assertTrue(p7600.squawkMeaning.contains("NORDO"))

        val pVfr = TransponderSignalProfile.fromFlight(base.copy(squawk = "1200"), UnitSystem.AVIATION)
        assertEquals(SquawkAlertLevel.VFR, pVfr.alertLevel)

        val pNone = TransponderSignalProfile.fromFlight(base.copy(squawk = null), UnitSystem.AVIATION)
        assertEquals("----", pNone.squawk)
        assertEquals(SquawkAlertLevel.NORMAL, pNone.alertLevel)
    }

    @Test
    fun curatedGlobalVhfDirectoryHonorsComplianceAndFilters() {
        val dir = RouteAndRadioRepository.curatedGlobalVhfDirectory()
        assertTrue(dir.size >= 12)
        dir.forEach { ch ->
            assertTrue(ch.portalUrl.startsWith("https://"))
            assertNull(ch.streamUrl)
            assertTrue(ch.attribution.isNotBlank())
        }
        val cdg = dir.first { it.airportIata == "CDG" }
        assertEquals(RadioLegalStatus.RESTRICTED_JURISDICTION, cdg.legalStatus)
        assertTrue(cdg.matchesSearch("119.250"))
        assertTrue(cdg.matchesTypeFilter(VhfChannelType.TOWER))
        assertFalse(cdg.matchesTypeFilter(VhfChannelType.ATIS))

        val guard = dir.first { it.channelType == VhfChannelType.EMERGENCY_GUARD }
        assertEquals("121.500", guard.frequencyMhz)
    }

    @Test
    fun userProfileDraftAndSpotterLogMapsMatchFirestoreRulesSchema() {
        val raw = UserProfileDraft(
            displayName = "  Eronix Teko  ",
            callsign = " afr-spot1 ",
            role = AviationRole.COMMERCIAL_PILOT,
            homeAirport = " lfpg ",
            preferredHubId = "europe",
            bio = "  ADS-B Spotter  ",
            preferredUnitSystem = UnitSystem.METRIC
        ).normalized()

        assertEquals("Eronix Teko", raw.displayName)
        assertEquals("AFR-SPOT1", raw.callsign)
        assertEquals("LFPG", raw.homeAirport)
        assertEquals("europe", raw.preferredHubId)

        val createMap = raw.toCreateMap("uid_123")
        assertFalse(createMap.containsKey("id"))
        assertEquals(0, createMap["spotterLogCount"])
        assertEquals(
            setOf(
                "userId",
                "displayName",
                "callsign",
                "role",
                "homeAirport",
                "preferredHubId",
                "bio",
                "preferredUnitSystem",
                "spotterLogCount",
                "createdAt",
                "updatedAt"
            ),
            createMap.keys
        )

        val updateMap = raw.toUpdateMap()
        assertFalse(updateMap.containsKey("id"))
        assertFalse(updateMap.containsKey("userId"))
        assertFalse(updateMap.containsKey("createdAt"))
        assertFalse(updateMap.containsKey("spotterLogCount"))
        assertEquals(
            setOf(
                "displayName",
                "callsign",
                "role",
                "homeAirport",
                "preferredHubId",
                "bio",
                "preferredUnitSystem",
                "updatedAt"
            ),
            updateMap.keys
        )

        // Safe enum & hub fallbacks on unknown remote values
        assertEquals(AviationRole.SPOTTER, AviationRole.fromRaw("UNKNOWN_ROLE"))
        val fallbackProfile = UserProfile(
            role = "BOGUS",
            preferredHubId = "unknown_sector",
            preferredUnitSystem = "IMPERIAL"
        )
        assertEquals(AviationRole.SPOTTER, fallbackProfile.parsedRole)
        assertEquals(AirspaceHub.GLOBAL, fallbackProfile.parsedHub)
        assertEquals(UnitSystem.AVIATION, fallbackProfile.parsedUnitSystem)

        val logMap = SpotterLogDraft(
            callsign = " afr006 ",
            aircraftType = " b77w ",
            airportIcao = " lfpg ",
            notes = "Cleared 27L"
        ).normalized().toCreateMap("uid_123")
        assertFalse(logMap.containsKey("id"))
        assertEquals(
            setOf("userId", "callsign", "aircraftType", "airportIcao", "notes", "createdAt", "updatedAt"),
            logMap.keys
        )
    }

    @Test
    fun ownerConfigSchemaValidationAndPolicyGatingWorkCorrectly() {
        assertEquals("", AppConfig.validateOptionalHttpsUrl("   "))
        assertEquals("https://partner.example.com/offer", AppConfig.validateOptionalHttpsUrl(" https://partner.example.com/offer "))
        assertNull(AppConfig.validateOptionalHttpsUrl("http://partner.example.com/offer"))
        assertNull(AppConfig.validateOptionalHttpsUrl("https://user:pass@partner.example.com"))
        assertNull(AppConfig.validateOptionalHttpsUrl("https://partner.example.com/bad url"))
        assertNull(AppConfig.validateOptionalHttpsUrl("javascript:alert(1)"))

        assertTrue(ProEntitlement.isValidTargetUid("alice_pilot-123.uid"))
        assertFalse(ProEntitlement.isValidTargetUid("   "))
        assertFalse(ProEntitlement.isValidTargetUid("bad uid/path"))

        val entitlementMap = ProEntitlement.toWriteMap(
            targetUserId = "alice_uid",
            cycle = ProBillingCycle.ANNUAL,
            active = true,
            ownerUid = "owner_uid_1"
        )
        assertEquals(
            setOf("userId", "planCycle", "entitlementActive", "grantedByUid", "updatedAt"),
            entitlementMap.keys
        )

        val config = AppConfig(
            showLiveVideoToUsers = false,
            showRadioSignalsToUsers = false,
            showRestrictedHubsToUsers = false,
            showAnalyticsToUsers = true,
            showWeatherToUsers = false,
            allowUserCustomUrls = false,
            monetizationEnabled = true,
            sponsorTitle = "Flight Deals",
            sponsorUrl = "https://partner.example.com",
            proPlanEnabled = true,
            proCheckoutUrl = "https://checkout.example.com/pro",
            proIncludesLiveVideo = true,
            proIncludesRadioSignals = true,
            proIncludesRestrictedHubs = true,
            proIncludesAnalytics = true,
            proIncludesWeatherOverlay = true,
            proIncludesCustomUrls = true,
            proRemovesAds = true
        )
        val writeMap = config.toWriteMap("owner_uid_1")
        assertEquals(33, writeMap.size)
        assertEquals(
            setOf(
                "showLiveVideoToUsers",
                "showRadioSignalsToUsers",
                "showRestrictedHubsToUsers",
                "showAnalyticsToUsers",
                "showWeatherToUsers",
                "allowUserCustomUrls",
                "monetizationEnabled",
                "sponsorBadge",
                "sponsorTitle",
                "sponsorSubtitle",
                "sponsorCtaLabel",
                "sponsorUrl",
                "admobAppId",
                "bannerAdUnitId",
                "interstitialAdUnitId",
                "proPlanEnabled",
                "proPlanName",
                "proPlanSubtitle",
                "proMonthlyPriceLabel",
                "proAnnualPriceLabel",
                "proAnnualBadge",
                "proMonthlyProductId",
                "proYearlyProductId",
                "proCheckoutUrl",
                "proIncludesLiveVideo",
                "proIncludesRadioSignals",
                "proIncludesRestrictedHubs",
                "proIncludesAnalytics",
                "proIncludesWeatherOverlay",
                "proIncludesCustomUrls",
                "proRemovesAds",
                "updatedByUid",
                "updatedAt"
            ),
            writeMap.keys
        )

        // Regular free user online: hidden modules (including weather) stay hidden, monetization banner shows
        val regularOnline = EffectiveAccessPolicy(
            isOwner = false,
            previewAsUser = false,
            isOnline = true,
            config = config
        )
        assertFalse(regularOnline.hasFullOwnerAccess)
        assertFalse(regularOnline.hasProAccess)
        assertFalse(regularOnline.showOwnerConsole)
        assertTrue(regularOnline.showProPlanEntry)
        assertFalse(regularOnline.showLiveVideo)
        assertFalse(regularOnline.showRadioSignals)
        assertFalse(regularOnline.showRestrictedHubs)
        assertFalse(regularOnline.showWeatherOverlay)
        assertTrue(regularOnline.showAnalytics)
        assertFalse(regularOnline.allowCustomUrls)
        assertTrue(regularOnline.showMonetizationBanner)

        // Regular free user offline: monetization banner does NOT show
        val regularOffline = regularOnline.copy(isOnline = false)
        assertFalse(regularOffline.showMonetizationBanner)

        // Pro user online: unlocks Pro modules & removes ads when proRemovesAds = true
        val proOnline = regularOnline.copy(isProUser = true)
        assertTrue(proOnline.hasProAccess)
        assertFalse(proOnline.hasFullOwnerAccess)
        assertFalse(proOnline.showOwnerConsole)
        assertTrue(proOnline.showLiveVideo)
        assertTrue(proOnline.showRadioSignals)
        assertTrue(proOnline.showRestrictedHubs)
        assertTrue(proOnline.showWeatherOverlay)
        assertTrue(proOnline.allowCustomUrls)
        assertFalse(proOnline.showMonetizationBanner)

        // If proPlanEnabled is toggled off globally, Pro access & entry turn off for regular users
        val proDisabled = proOnline.copy(config = config.copy(proPlanEnabled = false))
        assertFalse(proDisabled.hasProAccess)
        assertFalse(proDisabled.showProPlanEntry)
        assertTrue(proDisabled.showMonetizationBanner)

        // Verified Owner (normal mode): everything unlocked without Premium, no Pro cards or ads shown
        val ownerFull = EffectiveAccessPolicy(
            isOwner = true,
            previewAsUser = false,
            isOnline = true,
            config = config
        )
        assertEquals(OwnerPreviewMode.OWNER_FULL, ownerFull.previewMode)
        assertTrue(ownerFull.hasFullOwnerAccess)
        assertFalse(ownerFull.hasProAccess)
        assertFalse(ownerFull.showProPlanEntry)
        assertTrue(ownerFull.canOpenProPlanScreen)
        assertTrue(ownerFull.showOwnerConsole)
        assertTrue(ownerFull.showLiveVideo)
        assertTrue(ownerFull.showRadioSignals)
        assertTrue(ownerFull.showRestrictedHubs)
        assertTrue(ownerFull.showAnalytics)
        assertTrue(ownerFull.showWeatherOverlay)
        assertTrue(ownerFull.allowCustomUrls)
        assertFalse(ownerFull.showMonetizationBanner)

        // Even when Pro Plan is disabled globally, Owner retains full access to every feature
        val ownerWithProDisabled = ownerFull.copy(config = config.copy(proPlanEnabled = false))
        assertTrue(ownerWithProDisabled.hasFullOwnerAccess)
        assertFalse(ownerWithProDisabled.hasProAccess)
        assertTrue(ownerWithProDisabled.showLiveVideo)
        assertTrue(ownerWithProDisabled.showRadioSignals)
        assertTrue(ownerWithProDisabled.showRestrictedHubs)
        assertTrue(ownerWithProDisabled.showWeatherOverlay)
        assertTrue(ownerWithProDisabled.allowCustomUrls)

        // Verified Owner in FREE_USER preview while online: sees regular free user view + monetization + Pro offer
        val ownerPreviewFree = ownerFull.copy(previewAsUser = true)
        assertEquals(OwnerPreviewMode.FREE_USER, ownerPreviewFree.previewMode)
        assertFalse(ownerPreviewFree.hasFullOwnerAccess)
        assertFalse(ownerPreviewFree.hasProAccess)
        assertTrue(ownerPreviewFree.showProPlanEntry)
        assertTrue(ownerPreviewFree.showOwnerConsole)
        assertFalse(ownerPreviewFree.showLiveVideo)
        assertFalse(ownerPreviewFree.showWeatherOverlay)
        assertTrue(ownerPreviewFree.showMonetizationBanner)

        // Verified Owner in PRO_USER preview while online: sees Pro user view (unlocked modules, ad-free)
        val ownerPreviewPro = ownerFull.copy(previewAsPro = true)
        assertEquals(OwnerPreviewMode.PRO_USER, ownerPreviewPro.previewMode)
        assertFalse(ownerPreviewPro.hasFullOwnerAccess)
        assertTrue(ownerPreviewPro.hasProAccess)
        assertTrue(ownerPreviewPro.showProPlanEntry)
        assertTrue(ownerPreviewPro.showOwnerConsole)
        assertTrue(ownerPreviewPro.showLiveVideo)
        assertTrue(ownerPreviewPro.showWeatherOverlay)
        assertFalse(ownerPreviewPro.showMonetizationBanner)
    }

    @Test
    fun registrationValidationAndUsernameNormalizationRejectInvalidInputs() {
        val valid = RegistrationFormInput(
            fullName = "  Claire Moreau  ",
            username = " Pilot_Paris ",
            email = "  Claire.Moreau@Example.com ",
            dialCode = "+33",
            localPhoneNumber = "06 12 34 56 78",
            password = "Skyline#2026",
            confirmPassword = "Skyline#2026",
            acceptedTermsAndPrivacy = true
        )
        assertTrue(valid.validate().isEmpty())
        assertEquals("pilot_paris", valid.normalizedUsername)
        assertEquals("claire.moreau@example.com", valid.normalizedEmail)
        assertEquals("+33612345678", valid.formattedE164Phone)

        val regMap = UserProfileDraft(
            displayName = valid.normalizedFullName,
            callsign = "F-GFLY",
            role = AviationRole.SPOTTER,
            homeAirport = "LFPG",
            preferredHubId = AirspaceHub.GLOBAL.id,
            bio = "",
            preferredUnitSystem = UnitSystem.AVIATION
        ).normalized().toRegistrationCreateMap(
            uid = "uid_claire_001",
            username = valid.normalizedUsername,
            phoneNumber = valid.formattedE164Phone
        )
        assertEquals("USER", regMap["accountRole"])
        assertEquals("pilot_paris", regMap["username"])
        assertEquals("+33612345678", regMap["phoneNumber"])
        assertEquals(0, regMap["spotterLogCount"])

        val reservation = UsernameReservation.toCreateMap(" Pilot_Paris ", "uid_claire_001")
        assertEquals("pilot_paris", reservation["username"])
        assertEquals("uid_claire_001", reservation["userId"])

        val invalid = RegistrationFormInput(
            fullName = "A",
            username = "bad user!",
            email = "not-an-email",
            dialCode = "+33",
            localPhoneNumber = "12",
            password = "weak",
            confirmPassword = "different",
            acceptedTermsAndPrivacy = false
        )
        val errors = invalid.validate()
        assertTrue(errors.contains(RegistrationFieldError.FULL_NAME_INVALID))
        assertTrue(errors.contains(RegistrationFieldError.USERNAME_INVALID))
        assertTrue(errors.contains(RegistrationFieldError.EMAIL_INVALID))
        assertTrue(errors.contains(RegistrationFieldError.PHONE_INVALID))
        assertTrue(errors.contains(RegistrationFieldError.PASSWORD_WEAK))
        assertTrue(errors.contains(RegistrationFieldError.PASSWORD_MISMATCH))
        assertTrue(errors.contains(RegistrationFieldError.TERMS_REQUIRED))
    }

    @Test
    fun routeGuardAndRoleIsolationEnforceProtectedRoutesAndOwnerSeparation() {
        assertEquals("radar", AppRouteGuard.normalizeRouteToken("/aircraft/39cf04"))
        assertEquals("live", AppRouteGuard.normalizeRouteToken("takeoff"))
        assertEquals("live", AppRouteGuard.normalizeRouteToken("landing"))
        assertEquals("watchlist", AppRouteGuard.normalizeRouteToken("alerts"))
        assertEquals("owner_config", AppRouteGuard.normalizeRouteToken("admin"))

        val unauthRadarDecision = AppRouteGuard.resolveRouteDecision(
            requestedRoute = "radar",
            sessionState = AuthSessionState.Unauthenticated()
        )
        assertTrue(unauthRadarDecision is RouteAccessDecision.Allow)
        assertEquals("radar", (unauthRadarDecision as RouteAccessDecision.Allow).route)

        val unauthOwnerDecision = AppRouteGuard.resolveRouteDecision(
            requestedRoute = "owner_config",
            sessionState = AuthSessionState.Unauthenticated(),
            policy = EffectiveAccessPolicy(isOwner = true)
        )
        assertTrue(unauthOwnerDecision is RouteAccessDecision.Allow)
        assertEquals("radar", (unauthOwnerDecision as RouteAccessDecision.Allow).route)

        val regularPolicy = EffectiveAccessPolicy(
            isOwner = "spotter@example.com".equals(
                com.example.data.model.OWNER_ADMIN_EMAIL,
                ignoreCase = true
            ),
            isProUser = false,
            isOnline = true,
            config = AppConfig(proPlanEnabled = true)
        )
        assertFalse(regularPolicy.isOwner)
        assertFalse(regularPolicy.showOwnerConsole)

        val ownerPolicy = EffectiveAccessPolicy(
            isOwner = "eronixteko761@gmail.com".equals(
                com.example.data.model.OWNER_ADMIN_EMAIL,
                ignoreCase = true
            ),
            isProUser = false,
            isOnline = true,
            config = AppConfig(proPlanEnabled = true)
        )
        assertTrue(ownerPolicy.isOwner)
        assertTrue(ownerPolicy.showOwnerConsole)
        assertTrue(ownerPolicy.hasFullOwnerAccess)
    }

    @Test
    fun onboardingValidationAndProfileCompletenessEnforceRequiredFields() {
        val valid = AviatorOnboardingInput(
            fullName = "  Claire Moreau ",
            username = " Pilot_CDG ",
            dialCode = "+33",
            localPhoneNumber = "06 12 34 56 78",
            acceptedTermsAndPrivacy = true
        )
        assertTrue(valid.validate().isEmpty())
        assertEquals("Claire Moreau", valid.normalizedFullName)
        assertEquals("pilot_cdg", valid.normalizedUsername)
        assertEquals("+33612345678", valid.formattedE164Phone)

        val invalid = AviatorOnboardingInput(
            fullName = "A",
            username = "bad user!",
            dialCode = "+33",
            localPhoneNumber = "12",
            acceptedTermsAndPrivacy = false
        )
        val errs = invalid.validate()
        assertTrue(errs.contains(RegistrationFieldError.FULL_NAME_INVALID))
        assertTrue(errs.contains(RegistrationFieldError.USERNAME_INVALID))
        assertTrue(errs.contains(RegistrationFieldError.PHONE_INVALID))
        assertTrue(errs.contains(RegistrationFieldError.TERMS_REQUIRED))

        assertFalse(isProfileOnboardingComplete(null))
        assertFalse(isProfileOnboardingComplete(UserProfile(userId = "u1", username = "pilot_cdg", termsAcceptedAt = null)))
        assertFalse(isProfileOnboardingComplete(UserProfile(userId = "u1", username = "", termsAcceptedAt = Timestamp.now())))
        assertTrue(isProfileOnboardingComplete(UserProfile(userId = "u1", username = "pilot_cdg", termsAcceptedAt = Timestamp.now())))

        val completionMap = UserProfileDraft(
            displayName = valid.normalizedFullName,
            callsign = "F-GFLY",
            role = AviationRole.SPOTTER,
            homeAirport = "LFPG",
            preferredHubId = AirspaceHub.GLOBAL.id,
            bio = "",
            preferredUnitSystem = UnitSystem.AVIATION
        ).normalized().toOnboardingCompletionUpdateMap(
            username = valid.normalizedUsername,
            phoneNumber = valid.formattedE164Phone
        )
        assertEquals("USER", completionMap["accountRole"])
        assertEquals("pilot_cdg", completionMap["username"])
        assertEquals("+33612345678", completionMap["phoneNumber"])
        assertFalse(completionMap.containsKey("userId"))
        assertFalse(completionMap.containsKey("createdAt"))
        assertFalse(completionMap.containsKey("spotterLogCount"))
    }

    @Test
    fun realTimeFlightKinematicsDeadReckonsPositionAltitudeAndSpeed() {
        val climbingNorthbound = FlightState(
            icao24 = "39cf99",
            callsign = "AFR777",
            originCountry = "France",
            latitude = 48.0,
            longitude = 2.0,
            altitudeMeters = 5_000.0,
            velocityMps = 250.0, // ~486 kt
            trueTrackDeg = 0.0f, // Due North
            verticalRateMps = 10.0, // Climbing ~1969 fpm
            onGround = false,
            squawk = "1000"
        )

        val proj = RealTimeFlightKinematics.deadReckon(climbingNorthbound, elapsedSec = 10.0)
        // Moving due north at 250 m/s for 10s = 2500m (~0.0225 deg latitude)
        assertTrue(proj.latitude > 48.02 && proj.latitude < 48.025)
        assertEquals(2.0, proj.longitude, 0.0001)
        assertEquals(5_100.0, proj.altitudeMeters ?: 0.0, 0.1)
        assertEquals(VerticalTrend.CLIMBING, proj.verticalTrend)
        assertEquals("↑", proj.trendGlyph)
        assertEquals("486kt", proj.formatCompactSpeed(UnitSystem.AVIATION))
        assertEquals("900km/h", proj.formatCompactSpeed(UnitSystem.METRIC))

        // Grounded aircraft must stay stationary
        val parked = climbingNorthbound.copy(onGround = true, velocityMps = 2.0, verticalRateMps = 0.0)
        val projParked = RealTimeFlightKinematics.deadReckon(parked, elapsedSec = 15.0)
        assertEquals(48.0, projParked.latitude, 0.00001)
        assertEquals(2.0, projParked.longitude, 0.00001)
        assertEquals(VerticalTrend.LEVEL, projParked.verticalTrend)
        assertEquals("GND", projParked.flightLevelLabel)

        // Regional zoom levels tighten as range ring radius shrinks
        assertTrue(
            RealTimeFlightKinematics.zoomForRegionalRangeNm(50) >
                RealTimeFlightKinematics.zoomForRegionalRangeNm(250)
        )

        // Camera focus zooms in from overview and applies HUD clearance offset south of aircraft
        val focusFromOverview = RealTimeFlightKinematics.computeAircraftCameraFocus(
            aircraftLat = 48.8566,
            aircraftLon = 2.3522,
            currentZoom = 3.6f
        )
        assertEquals(6.2f, focusFromOverview.zoom, 0.01f)
        assertTrue(focusFromOverview.centerLat < 48.8566f)
        assertEquals(2.3522f, focusFromOverview.centerLon, 0.001f)

        // Preserves deeper manual zoom when already zoomed in beyond minFocusZoom
        val focusWhenZoomedIn = RealTimeFlightKinematics.computeAircraftCameraFocus(
            aircraftLat = 48.8566,
            aircraftLon = 2.3522,
            currentZoom = 11.0f
        )
        assertEquals(11.0f, focusWhenZoomedIn.zoom, 0.01f)
    }
}


