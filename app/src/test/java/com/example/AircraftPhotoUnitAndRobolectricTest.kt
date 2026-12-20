package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.AircraftPhotoLookupState
import com.example.data.model.AircraftPhotoMetadata
import com.example.data.model.FlightState
import com.example.data.model.UnitSystem
import com.example.data.remote.FlightParsers
import com.example.data.remote.PlanespottersPhotoService
import com.example.data.repository.AircraftPhotoRepository
import com.example.ui.FlightTrackerUiState
import com.example.ui.components.FlightDetailBottomSheet
import com.example.ui.components.FlightListCard
import com.example.ui.screens.RadarScreen
import com.example.ui.theme.GlobalFlightTheme
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

private class FakePlanespottersService(
    private val onHex: (String) -> Response<ResponseBody> = {
        Response.success("{\"photos\":[]}".toResponseBody("application/json".toMediaType()))
    },
    private val onReg: (String) -> Response<ResponseBody> = {
        Response.success("{\"photos\":[]}".toResponseBody("application/json".toMediaType()))
    }
) : PlanespottersPhotoService {
    var hexCalls = 0
    var regCalls = 0

    override suspend fun getPhotosByHex(icao24: String): Response<ResponseBody> {
        hexCalls++
        return onHex(icao24)
    }

    override suspend fun getPhotosByRegistration(registration: String): Response<ResponseBody> {
        regCalls++
        return onReg(registration)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AircraftPhotoUnitAndRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleFlight(
        icao24: String = "394a01",
        reg: String? = "F-GZCP"
    ) = FlightState(
        icao24 = icao24,
        callsign = "AFR006",
        originCountry = "France",
        latitude = 49.0097,
        longitude = 2.5479,
        altitudeMeters = 10_668.0,
        velocityMps = 240.0,
        trueTrackDeg = 285f,
        verticalRateMps = 0.0,
        onGround = false,
        squawk = "2000",
        registration = reg,
        aircraftTypeCode = "A332",
        aircraftModelName = "Airbus A330-200"
    )

    private fun samplePhoto() = AircraftPhotoMetadata(
        photoId = "1550123",
        thumbnailUrl = "https://t.plnspttrs.net/24001/1550123_thumb.jpg",
        largeThumbnailUrl = "https://t.plnspttrs.net/24001/1550123_large.jpg",
        sourceLinkUrl = "https://www.planespotters.net/photo/1550123/f-gzcp-air-france-airbus-a330-203",
        photographer = "Jean-Luc Spotter",
        sourceName = "Planespotters.net"
    )

    @Test
    fun parsePlanespottersPhotosJsonExtractsHttpsMetadataAndRejectsInsecureHttp() {
        val validJson = """
            {
              "photos": [
                {
                  "id": "1550123",
                  "thumbnail": { "src": "https://t.plnspttrs.net/thumb.jpg" },
                  "thumbnail_large": { "src": "https://t.plnspttrs.net/large.jpg" },
                  "link": "https://www.planespotters.net/photo/1550123",
                  "photographer": "A. Spotter"
                }
              ]
            }
        """.trimIndent()

        val parsed = FlightParsers.parsePlanespottersPhotosJson(validJson)
        assertNotNull(parsed)
        assertEquals("1550123", parsed?.photoId)
        assertEquals("https://t.plnspttrs.net/thumb.jpg", parsed?.thumbnailUrl)
        assertEquals("https://t.plnspttrs.net/large.jpg", parsed?.largeThumbnailUrl)
        assertEquals("https://www.planespotters.net/photo/1550123", parsed?.sourceLinkUrl)
        assertEquals("A. Spotter", parsed?.photographer)

        val insecureHttpJson = """
            {
              "photos": [
                {
                  "id": "999",
                  "thumbnail": { "src": "http://insecure.example.com/thumb.jpg" },
                  "thumbnail_large": { "src": "http://insecure.example.com/large.jpg" },
                  "link": "http://insecure.example.com/photo",
                  "photographer": "Bad"
                }
              ]
            }
        """.trimIndent()
        assertNull(FlightParsers.parsePlanespottersPhotosJson(insecureHttpJson))
        assertNull(FlightParsers.parsePlanespottersPhotosJson("{\"photos\":[]}"))
    }

    @Test
    fun repositoryResolvesByHexCachesHitAndFallsBackToRegistration() = runBlocking {
        val sampleJson = """
            {
              "photos": [
                {
                  "id": "42",
                  "thumbnail": { "src": "https://t.plnspttrs.net/42_s.jpg" },
                  "thumbnail_large": { "src": "https://t.plnspttrs.net/42_l.jpg" },
                  "link": "https://www.planespotters.net/photo/42",
                  "photographer": "C. Aviation"
                }
              ]
            }
        """.trimIndent()

        val service = FakePlanespottersService(
            onHex = { hex ->
                if (hex == "394a01") {
                    Response.success(sampleJson.toResponseBody("application/json".toMediaType()))
                } else {
                    Response.success("{\"photos\":[]}".toResponseBody("application/json".toMediaType()))
                }
            },
            onReg = { reg ->
                if (reg == "G-XWBA") {
                    Response.success(sampleJson.toResponseBody("application/json".toMediaType()))
                } else {
                    Response.success("{\"photos\":[]}".toResponseBody("application/json".toMediaType()))
                }
            }
        )

        val repo = AircraftPhotoRepository(photoService = service)

        val hexFlight = sampleFlight(icao24 = "394a01", reg = "F-GZCP")
        repo.ensurePhotoLoaded(hexFlight)
        repo.ensurePhotoLoaded(hexFlight) // cached
        assertEquals(1, service.hexCalls)
        assertTrue(repo.photosFlow.value["394a01"] is AircraftPhotoLookupState.Loaded)

        // Flight initially without registration -> unavailable, then registration discovered -> fallback hits /reg/
        val regFlightNoReg = sampleFlight(icao24 = "40779b", reg = null)
        repo.ensurePhotoLoaded(regFlightNoReg)
        assertTrue(repo.photosFlow.value["40779b"] is AircraftPhotoLookupState.Unavailable)

        val regFlightWithReg = regFlightNoReg.copy(registration = "G-XWBA")
        repo.fetchPhotoPriority(regFlightWithReg)
        assertEquals(1, service.regCalls)
        val loaded = repo.photosFlow.value["40779b"] as? AircraftPhotoLookupState.Loaded
        assertEquals("C. Aviation", loaded?.photo?.photographer)
    }

    @Test
    fun repositoryRespectsHttp429RateLimitCooldown() = runBlocking {
        var nowMs = 1_000_000L
        val service = FakePlanespottersService(
            onHex = {
                Response.error(
                    429,
                    "{}".toResponseBody("application/json".toMediaType())
                )
            }
        )
        val repo = AircraftPhotoRepository(photoService = service, clockMs = { nowMs })

        repo.ensurePhotoLoaded(sampleFlight(icao24 = "abc123", reg = null))
        assertEquals(1, service.hexCalls)
        assertTrue(repo.photosFlow.value["abc123"] is AircraftPhotoLookupState.Unavailable)

        // Subsequent call during 45s cooldown should not hit network
        nowMs += 5_000L
        repo.ensurePhotoLoaded(sampleFlight(icao24 = "def456", reg = null))
        assertEquals(1, service.hexCalls)
    }

    @Test
    fun flightListCardDisplaysPhotoThumbnailAttributionAndRequestsPhoto() {
        val flight = sampleFlight()
        val photo = samplePhoto()
        var requestCount = 0

        composeRule.setContent {
            GlobalFlightTheme {
                FlightListCard(
                    flight = flight,
                    units = UnitSystem.AVIATION,
                    isPinned = false,
                    photoState = AircraftPhotoLookupState.Loaded(photo),
                    onRequestPhoto = { requestCount++ },
                    onClick = {},
                    onTogglePin = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("flight_card_photo_${flight.icao24}", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Jean-Luc Spotter", substring = true, useUnmergedTree = true).assertIsDisplayed()
        assertEquals(1, requestCount)
    }

    @Test
    fun flightDetailBottomSheetRendersHeroPhotoOpensFullscreenAndHandlesUnavailable() {
        val flight = sampleFlight()
        val photo = samplePhoto()

        composeRule.setContent {
            GlobalFlightTheme {
                FlightDetailBottomSheet(
                    flight = flight,
                    units = UnitSystem.AVIATION,
                    isPinned = false,
                    isEnriching = false,
                    photoState = AircraftPhotoLookupState.Loaded(photo),
                    onDismiss = {},
                    onTogglePin = {},
                    onCenterOnRadar = {},
                    onRefreshTelemetry = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_aircraft_photo_card").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_photo_source_button").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_aircraft_photo_card").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("aircraft_photo_fullscreen_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("aircraft_photo_fullscreen_close").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun flightDetailBottomSheetShowsUnavailableBannerWhenNoPhotoIndexed() {
        val flight = sampleFlight(icao24 = "ae1234", reg = null)

        composeRule.setContent {
            GlobalFlightTheme {
                FlightDetailBottomSheet(
                    flight = flight,
                    units = UnitSystem.AVIATION,
                    isPinned = false,
                    isEnriching = false,
                    photoState = AircraftPhotoLookupState.Unavailable(),
                    onDismiss = {},
                    onTogglePin = {},
                    onCenterOnRadar = {},
                    onRefreshTelemetry = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_aircraft_photo_unavailable").assertIsDisplayed()
        composeRule.onNodeWithText("No public airframe photo indexed for AE1234").assertIsDisplayed()
    }

    @Test
    fun radarHudCardRendersAircraftPhotoThumbnailForSelectedFlight() {
        val flight = sampleFlight()
        val photo = samplePhoto()
        val uiState = FlightTrackerUiState(
            flights = listOf(flight),
            radarFlights = listOf(flight),
            selectedFlight = flight,
            isLoading = false
        )

        composeRule.setContent {
            GlobalFlightTheme {
                RadarScreen(
                    uiState = uiState,
                    unitSystem = UnitSystem.AVIATION,
                    pinnedIds = emptySet(),
                    darkTheme = true,
                    aircraftPhotos = mapOf("394a01" to AircraftPhotoLookupState.Loaded(photo)),
                    onSelectHub = { _, _, _ -> },
                    onSelectFlight = {},
                    onClearSelection = {},
                    onInspectSelectedFlight = {},
                    onTogglePin = {},
                    onRefresh = {},
                    onOpenSearch = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("radar_target_hud_card").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_aircraft_photo", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Jean-Luc Spotter", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }
}
