package com.example

import android.Manifest
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.hardware.DevicePermissionsManager
import com.example.data.local.UserPreferences
import com.example.data.model.AppRouteGuard
import com.example.data.model.AudioOutputRouteInfo
import com.example.data.model.AudioRouteKind
import com.example.data.model.AuthSessionState
import com.example.data.model.BluetoothHardwareDevice
import com.example.data.model.DeviceCapabilityId
import com.example.data.model.DeviceHardwareUiState
import com.example.data.model.DevicePermissionEntry
import com.example.data.model.PermissionGrantStatus
import com.example.data.model.RouteAccessDecision
import com.example.data.model.UnitSystem
import com.example.ui.FlightTrackerUiState
import com.example.ui.screens.AirspaceStatsScreen
import com.example.ui.screens.DevicePermissionsScreen
import com.example.ui.screens.FlightsScreen
import com.example.ui.screens.UserProfileRouteScreen
import com.example.ui.theme.GlobalFlightTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevicePermissionsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun devicePermissionsManagerTracksRealGrantAndDeniedStates() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowPm = shadowOf(app.packageManager)
        shadowPm.setSystemFeature(android.content.pm.PackageManager.FEATURE_MICROPHONE, true)
        shadowPm.setSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY, true)
        shadowPm.setSystemFeature(android.content.pm.PackageManager.FEATURE_BLUETOOTH, true)
        shadowPm.setSystemFeature(android.content.pm.PackageManager.FEATURE_BLUETOOTH_LE, true)

        val shadowApp = shadowOf(app)
        shadowApp.denyPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA,
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )

        val manager = DevicePermissionsManager(app)
        val initial = manager.buildPermissionSnapshot(null)
        assertEquals(7, initial.size)

        val initialLoc = initial.first { it.id == DeviceCapabilityId.LOCATION }
        assertEquals(PermissionGrantStatus.NOT_REQUESTED, initialLoc.status)
        assertFalse(initialLoc.isGrantedOrReady)

        val fileEntry = initial.first { it.id == DeviceCapabilityId.FILE_IMPORT }
        assertEquals(PermissionGrantStatus.ZERO_PERMISSION_SYSTEM_PICKER, fileEntry.status)
        assertTrue(fileEntry.manifestPermissions.isEmpty())
        assertTrue(fileEntry.isGrantedOrReady)

        // Marking location as requested without OS grant reflects blocked/permanently denied
        manager.markPermissionRequested(DeviceCapabilityId.LOCATION)
        val afterDenied = manager.buildPermissionSnapshot(null)
            .first { it.id == DeviceCapabilityId.LOCATION }
        assertEquals(PermissionGrantStatus.PERMANENTLY_DENIED, afterDenied.status)
        assertTrue(afterDenied.isDenied)

        // Granting real OS permissions updates snapshot to GRANTED
        shadowApp.grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.RECORD_AUDIO
        )
        val afterGrant = manager.buildPermissionSnapshot(null)
        val grantedLoc = afterGrant.first { it.id == DeviceCapabilityId.LOCATION }
        val grantedMic = afterGrant.first { it.id == DeviceCapabilityId.MICROPHONE }
        assertEquals(PermissionGrantStatus.GRANTED, grantedLoc.status)
        assertEquals(PermissionGrantStatus.GRANTED, grantedMic.status)
        assertTrue(manager.hasFineLocationPermission())
        assertTrue(manager.hasMicrophonePermission())

        val settingsIntent = manager.createAppSettingsIntent()
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, settingsIntent.action)
        assertEquals("package:${app.packageName}", settingsIntent.dataString)
        assertTrue((settingsIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    }

    @Test
    fun extractAviationTokensAndImportDocumentFromUri() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = DevicePermissionsManager(app)

        val sampleCsv = """
            timestamp,callsign,icao24,altitude_ft
            2026-12-18T12:00:00Z,AFR123,39cf04,35000
            2026-12-18T12:01:00Z,BAW456,400a1b,38000
        """.trimIndent()

        val tokens = DevicePermissionsManager.extractAviationTokensFromText(sampleCsv)
        assertTrue(tokens.contains("AFR123"))
        assertTrue(tokens.contains("39CF04"))
        assertTrue(tokens.contains("BAW456"))

        val tempFile = File(app.cacheDir, "flight_log_test.csv").apply {
            writeText(sampleCsv)
        }
        try {
            val result = manager.importFlightDocumentFromUri(Uri.fromFile(tempFile))
            assertTrue(result.isSuccess)
            val summary = result.getOrThrow()
            assertTrue(summary.sizeBytes > 0)
            assertTrue(summary.extractedTokens.contains("AFR123"))
            assertTrue(summary.extractedTokens.contains("BAW456"))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun appRouteGuardAllowsDevicePermissionsRoute() {
        val decision = AppRouteGuard.resolveRouteDecision(
            requestedRoute = "device_permissions",
            sessionState = AuthSessionState.Unauthenticated()
        )
        assertEquals(RouteAccessDecision.Allow("device_permissions"), decision)
    }

    @Test
    fun devicePermissionsScreenShowsStatusesDeniedInstructionsAndWebArchitectureNote() {
        val sampleState = DeviceHardwareUiState(
            permissions = listOf(
                DevicePermissionEntry(
                    id = DeviceCapabilityId.LOCATION,
                    manifestPermissions = listOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ),
                    status = PermissionGrantStatus.GRANTED,
                    detailNote = "GPS Precise"
                ),
                DevicePermissionEntry(
                    id = DeviceCapabilityId.MICROPHONE,
                    manifestPermissions = listOf(Manifest.permission.RECORD_AUDIO),
                    status = PermissionGrantStatus.PERMANENTLY_DENIED
                ),
                DevicePermissionEntry(
                    id = DeviceCapabilityId.BLUETOOTH,
                    manifestPermissions = listOf(
                        Manifest.permission.BLUETOOTH_SCAN,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ),
                    status = PermissionGrantStatus.DENIED_CAN_RETRY
                ),
                DevicePermissionEntry(
                    id = DeviceCapabilityId.NOTIFICATIONS,
                    manifestPermissions = listOf(Manifest.permission.POST_NOTIFICATIONS),
                    status = PermissionGrantStatus.NOT_REQUESTED
                ),
                DevicePermissionEntry(
                    id = DeviceCapabilityId.CAMERA,
                    manifestPermissions = listOf(Manifest.permission.CAMERA),
                    status = PermissionGrantStatus.NOT_REQUESTED
                ),
                DevicePermissionEntry(
                    id = DeviceCapabilityId.FILE_IMPORT,
                    manifestPermissions = emptyList(),
                    status = PermissionGrantStatus.ZERO_PERMISSION_SYSTEM_PICKER
                ),
                DevicePermissionEntry(
                    id = DeviceCapabilityId.VIBRATION,
                    manifestPermissions = listOf(Manifest.permission.VIBRATE),
                    status = PermissionGrantStatus.HARDWARE_SUPPORTED
                )
            ),
            isLocationEnabledInOs = true,
            audioOutputRoutes = listOf(
                AudioOutputRouteInfo(
                    id = 1,
                    productName = "Bose Aviation BT",
                    typeLabel = "Bluetooth A2DP",
                    kind = AudioRouteKind.BLUETOOTH
                )
            ),
            bluetoothSupported = true,
            bluetoothEnabled = true,
            bluetoothDevices = listOf(
                BluetoothHardwareDevice(
                    name = "Stratus ADS-B",
                    address = "AA:BB:CC:DD:EE:FF",
                    isBonded = true,
                    isConnected = false,
                    isAudioDevice = false,
                    isBleCapable = true
                )
            ),
            vibrationSupported = true
        )

        var openSettingsCount = 0
        var fetchGpsCount = 0
        var vibrationTestCount = 0

        composeRule.setContent {
            GlobalFlightTheme {
                DevicePermissionsScreen(
                    uiState = sampleState,
                    locationPermissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                    bluetoothPermissions = arrayOf(
                        Manifest.permission.BLUETOOTH_SCAN,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ),
                    trackedFlightCount = 18,
                    emergencyFlightCount = 1,
                    onRefreshPermissions = {},
                    onRecordPermissionAttempt = { _, _ -> },
                    onFetchCurrentGps = { fetchGpsCount++ },
                    onStartBluetoothScan = {},
                    onStopBluetoothScan = {},
                    onConnectOrPairBluetooth = { _, _ -> },
                    onImportDocument = {},
                    onSelectMedia = {},
                    onPhotoCaptured = {},
                    onStartVoiceTest = {},
                    onStopVoiceTest = {},
                    onSendSummaryNotification = { _, _ -> },
                    onTestVibration = { vibrationTestCount++ },
                    onOpenAppSettings = { openSettingsCount++ },
                    onOpenLocationSettings = {},
                    onOpenBluetoothSettings = {},
                    onNavigateBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("device_permissions_summary_count").assertIsDisplayed()
        composeRule.onNodeWithTag("device_permissions_open_settings").performClick()
        assertEquals(1, openSettingsCount)

        // Denied cards display explicit instructions
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("perm_denied_notice_MICROPHONE"))
        composeRule.onNodeWithTag("perm_denied_notice_MICROPHONE").assertIsDisplayed()

        // Live GPS, Bluetooth & Hardware action buttons exist and trigger handlers
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("hardware_gps_fetch_button"))
        composeRule.onNodeWithTag("hardware_gps_fetch_button").performClick()
        assertEquals(1, fetchGpsCount)

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("bt_device_action_AA:BB:CC:DD:EE:FF"))
        composeRule.onNodeWithTag("bt_device_action_AA:BB:CC:DD:EE:FF").assertIsDisplayed()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("hardware_vibration_test_button"))
        composeRule.onNodeWithTag("hardware_vibration_test_button").performClick()
        assertEquals(1, vibrationTestCount)

        val app = ApplicationProvider.getApplicationContext<Application>()
        val nativeNoteTitle = app.getString(R.string.platform_native_note_title)
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("platform_architecture_card"))
        composeRule.onNodeWithText(nativeNoteTitle).assertIsDisplayed()
    }

    @Test
    fun analyticsProfileAndFlightsExposeRealHardwareEntryPoints() {
        var analyticsClicks = 0
        composeRule.setContent {
            GlobalFlightTheme {
                AirspaceStatsScreen(
                    uiState = FlightTrackerUiState(),
                    preferences = UserPreferences(),
                    onSetUnitSystem = {},
                    onSetAutoRefresh = {},
                    onSetDarkTheme = {},
                    hardwareReadyCount = 5,
                    hardwareTotalCount = 7,
                    onOpenDevicePermissions = { analyticsClicks++ }
                )
            }
        }
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("analytics_device_permissions_card"))
        composeRule.onNodeWithTag("analytics_device_permissions_card").performClick()
        assertEquals(1, analyticsClicks)
    }

    @Test
    fun profileGateAndFlightsVoiceSearchButtonAreAccessible() {
        var profileClicks = 0
        composeRule.setContent {
            GlobalFlightTheme {
                UserProfileRouteScreen(
                    currentUser = null,
                    isSigningIn = false,
                    authErrorMessage = null,
                    onGoogleSignInClick = {},
                    onSignOutClick = {},
                    onApplyRadarPreferences = { _, _ -> },
                    onNavigateBack = {},
                    hardwareReadyCount = 4,
                    hardwareTotalCount = 7,
                    onOpenDevicePermissions = { profileClicks++ }
                )
            }
        }
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("profile_device_permissions_card"))
        composeRule.onNodeWithTag("profile_device_permissions_card").performClick()
        assertEquals(1, profileClicks)
    }

    @Test
    fun flightsScreenShowsVoiceSearchButton() {
        composeRule.setContent {
            GlobalFlightTheme {
                FlightsScreen(
                    uiState = FlightTrackerUiState(),
                    units = UnitSystem.AVIATION,
                    pinnedIds = emptySet(),
                    onSearchQueryChange = {},
                    onTriggerLiveSearch = {},
                    onSelectFilter = {},
                    onSelectSort = {},
                    onSelectFlight = {},
                    onTogglePin = {}
                )
            }
        }
        composeRule.onNodeWithTag("flights_voice_search_button").assertIsDisplayed()
    }
}
