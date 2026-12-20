package com.example

import android.app.Activity
import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.local.UserPreferences
import com.example.ui.FlightTrackerUiState
import com.example.ui.ImmersiveFullscreenHelper
import com.example.ui.screens.AirspaceStatsScreen
import com.example.ui.theme.GlobalFlightTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImmersiveFullscreenRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun userPreferencesEnableImmersiveFullscreenByDefaultOnLaunch() {
        val defaults = UserPreferences()
        assertTrue(defaults.immersiveFullscreenEnabled)
    }

    @Test
    fun immersiveFullscreenHelperConfiguresEdgeToEdgeCutoutAndTransientSwipeBars() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val window = activity.window

        ImmersiveFullscreenHelper.apply(
            window = window,
            enabled = true,
            darkTheme = true
        )

        val controller = WindowCompat.getInsetsController(window, window.decorView)
        assertEquals(
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
            controller.systemBarsBehavior
        )
        assertFalse(controller.isAppearanceLightStatusBars)
        assertFalse(controller.isAppearanceLightNavigationBars)
        assertEquals(
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS,
            window.attributes.layoutInDisplayCutoutMode
        )

        // Turning off immersive full-screen restores default system bar behavior and light bars when in light theme
        ImmersiveFullscreenHelper.apply(
            window = window,
            enabled = false,
            darkTheme = false
        )
        assertEquals(
            WindowInsetsControllerCompat.BEHAVIOR_DEFAULT,
            controller.systemBarsBehavior
        )
        assertTrue(controller.isAppearanceLightStatusBars)
        assertTrue(controller.isAppearanceLightNavigationBars)
    }

    @Test
    fun settingsScreenDisplaysImmersiveFullscreenSwitchOnByDefaultAndToggles() {
        var toggledValue: Boolean? = null

        composeRule.setContent {
            GlobalFlightTheme {
                AirspaceStatsScreen(
                    uiState = FlightTrackerUiState(isLoading = false),
                    preferences = UserPreferences(immersiveFullscreenEnabled = true),
                    onSetUnitSystem = {},
                    onSetAutoRefresh = {},
                    onSetDarkTheme = {},
                    onSetImmersiveFullscreen = { toggledValue = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("immersive_fullscreen_switch"))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("immersive_fullscreen_switch")
            .assertIsDisplayed()
            .assertIsOn()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(false, toggledValue)
    }

    @Suppress("DEPRECATION")
    @Test
    fun immersiveFullscreenHelperClearsLegacyFlagAndIsIdempotentOnRepeatedCalls() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val window = activity.window
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)

        ImmersiveFullscreenHelper.apply(window = window, enabled = true, darkTheme = true)
        ImmersiveFullscreenHelper.apply(window = window, enabled = true, darkTheme = true)

        assertEquals(0, window.attributes.flags and WindowManager.LayoutParams.FLAG_FULLSCREEN)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        assertEquals(
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
            controller.systemBarsBehavior
        )
    }
}
