package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.local.UserPreferences
import com.example.data.model.FlightState
import com.example.data.model.TextSizePreset
import com.example.data.model.UnitSystem
import com.example.ui.FlightTrackerUiState
import com.example.ui.components.FlightDetailBottomSheet
import com.example.ui.components.FlightListCard
import com.example.ui.screens.AirspaceStatsScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.theme.GlobalFlightTheme
import com.example.ui.theme.createAppTypography
import com.example.ui.theme.createTelemetryTypography
import com.example.ui.theme.radarTelemetryTypography
import com.example.ui.theme.telemetryMonoLarge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TypographyReadabilityRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleFlight() = FlightState(
        icao24 = "394a01",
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
        registration = "F-GZCP",
        aircraftTypeCode = "A332",
        aircraftModelName = "Airbus A330-200"
    )

    @Test
    fun userPreferencesDefaultToLargeTextPresetForSharperReadability() {
        val defaults = UserPreferences()
        assertEquals(TextSizePreset.LARGE, defaults.textSizePreset)
        assertTrue(TextSizePreset.STANDARD.scaleMultiplier < TextSizePreset.LARGE.scaleMultiplier)
        assertTrue(TextSizePreset.LARGE.scaleMultiplier < TextSizePreset.EXTRA_LARGE.scaleMultiplier)
    }

    @Test
    fun typographyScalesMonotonicallyAndEnforcesComfortableMinimumSizes() {
        val standardApp = createAppTypography(TextSizePreset.STANDARD.scaleMultiplier)
        val largeApp = createAppTypography(TextSizePreset.LARGE.scaleMultiplier)
        val extraApp = createAppTypography(TextSizePreset.EXTRA_LARGE.scaleMultiplier)

        val standardTele = createTelemetryTypography(TextSizePreset.STANDARD.scaleMultiplier)
        val largeTele = createTelemetryTypography(TextSizePreset.LARGE.scaleMultiplier)
        val extraTele = createTelemetryTypography(TextSizePreset.EXTRA_LARGE.scaleMultiplier)

        assertTrue(standardApp.bodyMedium.fontSize.value < largeApp.bodyMedium.fontSize.value)
        assertTrue(largeApp.bodyMedium.fontSize.value < extraApp.bodyMedium.fontSize.value)

        assertTrue(largeApp.labelSmall.fontSize.value >= 12.5f)
        assertTrue(largeApp.bodySmall.fontSize.value >= 14.0f)
        assertTrue(largeTele.small.fontSize.value >= 13.0f)
        assertTrue(largeTele.radarCallsign.fontSize.value >= 13.0f)
        assertTrue(largeTele.radarMicro.fontSize.value >= 12.0f)
        assertEquals("tnum", largeTele.medium.fontFeatureSettings)
        assertEquals("tnum", extraTele.radarCallsign.fontFeatureSettings)
        assertTrue(standardTele.radarCallsign.fontSize.value < extraTele.radarCallsign.fontSize.value)
    }

    @Test
    fun globalFlightThemePropagatesTextSizePresetToCompositionLocals() {
        var capturedBodySp = 0f
        var capturedRadarCallsignSp = 0f
        var capturedTelemetryLargeSp = 0f

        composeRule.setContent {
            GlobalFlightTheme(
                darkTheme = true,
                textSizePreset = TextSizePreset.EXTRA_LARGE
            ) {
                capturedBodySp = MaterialTheme.typography.bodyLarge.fontSize.value
                capturedRadarCallsignSp = radarTelemetryTypography().radarCallsign.fontSize.value
                capturedTelemetryLargeSp = telemetryMonoLarge().fontSize.value
            }
        }
        composeRule.waitForIdle()

        assertTrue(capturedBodySp >= 19.0f)
        assertTrue(capturedRadarCallsignSp >= 14.8f)
        assertTrue(capturedTelemetryLargeSp >= 25.0f)
    }

    @Test
    fun settingsScreenDisplaysTextSizeSelectorAndSwitchesPreset() {
        var selectedPreset: TextSizePreset? = null

        composeRule.setContent {
            GlobalFlightTheme(textSizePreset = TextSizePreset.LARGE) {
                AirspaceStatsScreen(
                    uiState = FlightTrackerUiState(isLoading = false),
                    preferences = UserPreferences(textSizePreset = TextSizePreset.LARGE),
                    onSetUnitSystem = {},
                    onSetAutoRefresh = {},
                    onSetDarkTheme = {},
                    onSetTextSizePreset = { selectedPreset = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("text_size_chip_extra_large"))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("text_size_chip_standard")
            .assertIsDisplayed()
            .assertIsNotSelected()
        composeRule.onNodeWithTag("text_size_chip_large")
            .assertIsDisplayed()
            .assertIsSelected()
        composeRule.onNodeWithTag("text_size_chip_extra_large")
            .assertIsDisplayed()
            .assertIsNotSelected()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(TextSizePreset.EXTRA_LARGE, selectedPreset)
    }

    @Test
    fun priorityTwoAndThreeComponentsRenderWithEnlargedTypography() {
        val flight = sampleFlight()
        composeRule.setContent {
            GlobalFlightTheme(
                darkTheme = true,
                textSizePreset = TextSizePreset.EXTRA_LARGE
            ) {
                RadarScreen(
                    uiState = FlightTrackerUiState(
                        isLoading = false,
                        flights = listOf(flight),
                        radarFlights = listOf(flight),
                        filteredFlights = listOf(flight),
                        selectedFlight = flight
                    ),
                    unitSystem = UnitSystem.AVIATION,
                    pinnedIds = emptySet(),
                    darkTheme = true,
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
        composeRule.onNodeWithTag("radar_target_hud_card", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("AFR006", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun flightListCardAndDetailSheetRenderCrisplyUnderExtraLargePreset() {
        val flight = sampleFlight()
        composeRule.setContent {
            GlobalFlightTheme(
                darkTheme = true,
                textSizePreset = TextSizePreset.EXTRA_LARGE
            ) {
                FlightListCard(
                    flight = flight,
                    units = UnitSystem.AVIATION,
                    isPinned = false,
                    onClick = {},
                    onTogglePin = {}
                )
                FlightDetailBottomSheet(
                    flight = flight,
                    units = UnitSystem.AVIATION,
                    isPinned = false,
                    isEnriching = false,
                    onDismiss = {},
                    onTogglePin = {},
                    onCenterOnRadar = {},
                    onRefreshTelemetry = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("flight_card_photo_394a01", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("close_detail_button", useUnmergedTree = true).assertIsDisplayed()
    }
}
