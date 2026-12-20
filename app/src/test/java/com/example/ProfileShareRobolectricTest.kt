package com.example

import android.app.Application
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ui.ProfileShareHelper
import com.example.ui.screens.SiteAndProfileShareBar
import com.example.ui.screens.UserProfileRouteScreen
import com.example.ui.theme.GlobalFlightTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfileShareRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val samplePublicInfo = ProfileShareHelper.PublicProfileShareInfo(
        displayName = "Jean Dupont",
        username = "pilot_cdg",
        callsign = "F-GFT01",
        roleLabel = "Spotter",
        homeAirport = "LFPG",
        preferredSectorLabel = "Europe"
    )

    private fun registerExternalShareHandler(app: Application) {
        val shadowPm = shadowOf(app.packageManager)
        val component = ComponentName("com.external.share", "com.external.share.ShareActivity")
        shadowPm.addActivityIfNotPresent(component)
        val filter = IntentFilter(Intent.ACTION_SEND).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addDataType("text/plain")
        }
        shadowPm.addIntentFilterForActivity(component, filter)
    }

    private fun registerExternalBrowserHandler(app: Application) {
        val shadowPm = shadowOf(app.packageManager)
        val component = ComponentName("com.external.browser", "com.external.browser.BrowserActivity")
        shadowPm.addActivityIfNotPresent(component)
        val filter = IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addCategory(Intent.CATEGORY_BROWSABLE)
            addDataScheme("https")
        }
        shadowPm.addIntentFilterForActivity(component, filter)
    }

    @Test
    fun resolveOfficialSiteUrl_validatesAndFallsBackCleanly() {
        assertEquals(
            ProfileShareHelper.OFFICIAL_SITE_URL,
            ProfileShareHelper.resolveOfficialSiteUrl(null)
        )
        assertEquals(
            ProfileShareHelper.OFFICIAL_SITE_URL,
            ProfileShareHelper.resolveOfficialSiteUrl("")
        )
        assertEquals(
            ProfileShareHelper.OFFICIAL_SITE_URL,
            ProfileShareHelper.resolveOfficialSiteUrl("http://insecure.example.com")
        )
        assertEquals(
            "https://custom.globalflight.example/posts",
            ProfileShareHelper.resolveOfficialSiteUrl("https://custom.globalflight.example/posts")
        )
    }

    @Test
    fun buildProfileShareText_includesPublicAviatorFieldsInFrenchAndEnglish() {
        val frText = ProfileShareHelper.buildProfileShareText(samplePublicInfo, isFrench = true)
        assertTrue(frText.contains("Jean Dupont (@pilot_cdg)"))
        assertTrue(frText.contains("F-GFT01"))
        assertTrue(frText.contains("Spotter"))
        assertTrue(frText.contains("LFPG"))
        assertTrue(frText.contains("Europe"))
        assertTrue(frText.contains(ProfileShareHelper.OFFICIAL_SITE_URL))
        assertFalse(frText.contains("@gmail.com"))

        val enText = ProfileShareHelper.buildProfileShareText(samplePublicInfo, isFrench = false)
        assertTrue(enText.contains("Jean Dupont (@pilot_cdg)"))
        assertTrue(enText.contains("F-GFT01"))
        assertTrue(enText.contains("LFPG"))
        assertTrue(enText.contains("Preferred Radar Sector: Europe"))
        assertTrue(enText.contains(ProfileShareHelper.OFFICIAL_SITE_URL))
    }

    @Test
    fun createIntents_buildValidShareChooserAndBrowsableSiteViewIntent() {
        val app = ApplicationProvider.getApplicationContext<Application>()

        val shareIntent = ProfileShareHelper.createShareChooserIntent(
            context = app,
            subject = "Global Flight Profile",
            shareText = "Hello",
            chooserTitle = "Share"
        )
        assertEquals(Intent.ACTION_CHOOSER, shareIntent.action)
        @Suppress("DEPRECATION")
        val wrapped = shareIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull(wrapped)
        assertEquals(Intent.ACTION_SEND, wrapped?.action)
        assertEquals("text/plain", wrapped?.type)
        assertEquals("Global Flight Profile", wrapped?.getStringExtra(Intent.EXTRA_TITLE))
        assertEquals("Hello", wrapped?.getStringExtra(Intent.EXTRA_TEXT))
        assertNotNull(wrapped?.clipData)

        val openIntent = ProfileShareHelper.createOpenSiteIntent(app)
        assertEquals(Intent.ACTION_VIEW, openIntent.action)
        assertTrue(openIntent.hasCategory(Intent.CATEGORY_BROWSABLE))
        assertEquals(Uri.parse(ProfileShareHelper.OFFICIAL_SITE_URL), openIntent.data)
    }

    @Test
    fun launchSystemShareAndOpenSite_copyFallbackWhenNoExternalAppsAndLaunchWhenAvailable() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

        // No external share/browser handlers registered -> automatic clipboard fallback
        val shareFallback = ProfileShareHelper.shareProfileWithOutcome(
            context = app,
            info = samplePublicInfo,
            chooserTitle = "Share",
            isFrench = false
        )
        assertEquals(ProfileShareHelper.ShareLaunchOutcome.COPIED_FALLBACK, shareFallback)
        assertTrue(
            clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                .orEmpty()
                .contains(ProfileShareHelper.OFFICIAL_SITE_URL)
        )

        val openFallback = ProfileShareHelper.openOfficialSiteWithOutcome(app)
        assertEquals(ProfileShareHelper.ShareLaunchOutcome.COPIED_FALLBACK, openFallback)
        assertEquals(
            ProfileShareHelper.OFFICIAL_SITE_URL,
            clipboard.primaryClip?.getItemAt(0)?.text?.toString()
        )

        // Register external share + browser handlers -> launches external intents
        registerExternalShareHandler(app)
        registerExternalBrowserHandler(app)

        val shareLaunched = ProfileShareHelper.shareProfileWithOutcome(
            context = app,
            info = samplePublicInfo,
            chooserTitle = "Share",
            isFrench = false
        )
        assertEquals(ProfileShareHelper.ShareLaunchOutcome.LAUNCHED_EXTERNAL, shareLaunched)

        val openLaunched = ProfileShareHelper.openOfficialSiteWithOutcome(app)
        assertEquals(ProfileShareHelper.ShareLaunchOutcome.LAUNCHED_EXTERNAL, openLaunched)
    }

    @Test
    fun signedOutProfileGate_displaysVisibleUrlCopiesLinkOpensSheetAndOpensSite() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        registerExternalBrowserHandler(app)
        registerExternalShareHandler(app)
        val shadowApp = shadowOf(app)

        composeRule.setContent {
            GlobalFlightTheme {
                UserProfileRouteScreen(
                    currentUser = null,
                    isSigningIn = false,
                    authErrorMessage = null,
                    onGoogleSignInClick = {},
                    onSignOutClick = {},
                    onApplyRadarPreferences = { _, _ -> },
                    onNavigateBack = {}
                )
            }
        }

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("profile_site_and_share_card"))

        composeRule.onNodeWithTag("profile_site_and_share_card").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_site_url_box").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_copy_site_link_button").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_share_site_button").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_open_site_button").assertIsDisplayed()

        // Copy official site link directly
        composeRule.onNodeWithTag("profile_copy_site_link_button").performClick()
        composeRule.onNodeWithTag("profile_share_feedback_banner").assertIsDisplayed()

        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals(
            ProfileShareHelper.OFFICIAL_SITE_URL,
            clipboard.primaryClip?.getItemAt(0)?.text?.toString()
        )

        // Open official site / publications
        composeRule.onNodeWithTag("profile_open_site_button").performClick()
        val viewIntent = shadowApp.nextStartedActivity
        assertNotNull(viewIntent)
        assertEquals(Intent.ACTION_VIEW, viewIntent.action)
        assertEquals(Uri.parse(ProfileShareHelper.OFFICIAL_SITE_URL), viewIntent.data)

        // Open share sheet -> share via system chooser
        composeRule.onNodeWithTag("profile_share_site_button").performClick()
        composeRule.onNodeWithTag("profile_share_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_sheet_system_share_button").performClick()
        val shareIntent = shadowApp.nextStartedActivity
        assertNotNull(shareIntent)
        assertEquals(Intent.ACTION_CHOOSER, shareIntent.action)
    }

    @Test
    fun authenticatedShareBar_opensSheetWithPublicPreviewCopiesMessageAndSharesCleanly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        registerExternalShareHandler(app)
        val shadowApp = shadowOf(app)
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

        composeRule.setContent {
            GlobalFlightTheme {
                SiteAndProfileShareBar(
                    isAuthenticated = true,
                    publicShareInfo = samplePublicInfo
                )
            }
        }

        composeRule.onNodeWithTag("profile_site_url_box").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_share_button").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_open_site_button").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_copy_site_link_button").assertIsDisplayed()

        // Tap Share Profile -> opens in-app share sheet
        composeRule.onNodeWithTag("profile_share_button").performClick()
        composeRule.onNodeWithTag("profile_share_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_share_sheet_preview").assertIsDisplayed()

        // Tap Copy full message -> copies public aviator profile + URL without private email/phone
        composeRule.onNodeWithTag("profile_sheet_copy_message_button")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("profile_sheet_feedback_banner").assertIsDisplayed()
        val copiedMessage = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue(copiedMessage.contains("Jean Dupont"))
        assertTrue(copiedMessage.contains("@pilot_cdg"))
        assertTrue(copiedMessage.contains("F-GFT01"))
        assertTrue(copiedMessage.contains("LFPG"))
        assertTrue(copiedMessage.contains(ProfileShareHelper.OFFICIAL_SITE_URL))
        assertFalse(copiedMessage.contains("+33"))
        assertFalse(copiedMessage.contains("@gmail.com"))

        // Tap Share via another app -> fires ACTION_CHOOSER
        composeRule.onNodeWithTag("profile_sheet_system_share_button")
            .performScrollTo()
            .performClick()
        val chooserIntent = shadowApp.nextStartedActivity
        assertNotNull(chooserIntent)
        assertEquals(Intent.ACTION_CHOOSER, chooserIntent.action)
    }
}
