package com.example

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.ContextThemeWrapper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppConfig
import com.example.data.model.AppRouteGuard
import com.example.data.model.AuthScreenDestination
import com.example.data.model.AuthSessionState
import com.example.data.model.EffectiveAccessPolicy
import com.example.data.model.RouteAccessDecision
import com.example.ui.AuthUiState
import com.example.ui.auth.findActivity
import com.example.ui.screens.ProPlanScreen
import com.example.ui.theme.GlobalFlightTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthSecurityRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun ensureFirebaseInitialized() {
        val appContext = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext) ?: FirebaseApp.initializeApp(
                appContext,
                FirebaseOptions.Builder()
                    .setApplicationId("1:923952712945:android:test")
                    .setApiKey("test-api-key")
                    .setProjectId("test-project-id")
                    .build()
            )
        }
    }

    private fun createStubFirebaseUser(
        uid: String = "pilot_uid_001",
        email: String = "pilot@example.com",
        emailVerified: Boolean = true,
        phoneNumber: String? = null
    ): FirebaseUser {
        return object : FirebaseUser() {
            override fun getUid(): String = uid
            override fun getProviderId(): String = "firebase"
            override fun isAnonymous(): Boolean = false
            override fun getProviderData(): MutableList<out com.google.firebase.auth.UserInfo> =
                mutableListOf()
            override fun getTenantId(): String? = null
            override fun getDisplayName(): String = "Claire Moreau"
            override fun getEmail(): String = email
            override fun getPhoneNumber(): String? = phoneNumber
            override fun getPhotoUrl(): Uri? = null
            override fun isEmailVerified(): Boolean = emailVerified
            override fun getMetadata(): com.google.firebase.auth.FirebaseUserMetadata? = null
            override fun getMultiFactor(): com.google.firebase.auth.MultiFactor =
                throw UnsupportedOperationException()
            override fun writeToParcel(dest: android.os.Parcel, flags: Int) {}
            override fun zza(): com.google.firebase.FirebaseApp =
                throw UnsupportedOperationException()
            override fun zzb(): FirebaseUser = this
            override fun zzc(p0: MutableList<Any?>): FirebaseUser = this
            override fun zzd(): com.google.android.gms.internal.`firebase-auth-api`.zzalh =
                throw UnsupportedOperationException()
            override fun zze(): String = ""
            override fun zzf(): String = ""
            override fun zzg(): MutableList<Any?> = mutableListOf()
            override fun zzh(): MutableList<Any?> = mutableListOf()
            override fun zzi(p0: com.google.android.gms.internal.`firebase-auth-api`.zzalh) {}
            override fun zzj(p0: MutableList<Any?>?) {}
            override fun zzk(p0: MutableList<Any?>) {}
        }
    }

    @Test
    fun contextFindActivityUnwrapsNestedWrappersAndRejectsApplicationContext() {
        val appContext = ApplicationProvider.getApplicationContext<Application>()
        assertNull(appContext.findActivity())

        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val wrappedOnce = ContextThemeWrapper(activity, android.R.style.Theme_Material_Light)
        val wrappedTwice = ContextWrapper(wrappedOnce)

        assertEquals(activity, activity.findActivity())
        assertEquals(activity, wrappedOnce.findActivity())
        assertEquals(activity, wrappedTwice.findActivity())
    }

    @Test
    fun guestVisitorEntersAppDirectlyWithoutBlockingSignInGate() {
        composeRule.setContent {
            GlobalFlightRootEntry(
                sessionState = AuthSessionState.Unauthenticated(),
                authUiState = AuthUiState(),
                requestedRoute = null,
                onConsumeRequestedRoute = {},
                onGoogleSignInClick = { _ -> },
                onSignOutClick = {}
            )
        }

        // Launch directly into the main Radar UI with no blocking auth gate
        assertTrue(composeRule.onAllNodesWithTag("auth_gate_root").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("auth_loading_screen").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("nav_tab_radar").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_flights").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_watchlist").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_analytics").assertIsDisplayed()
    }

    @Test
    fun initializingSessionAlsoOpensMainAppWithoutBlockingSplashGate() {
        composeRule.setContent {
            GlobalFlightRootEntry(
                sessionState = AuthSessionState.Initializing,
                authUiState = AuthUiState(),
                requestedRoute = null,
                onConsumeRequestedRoute = {},
                onGoogleSignInClick = { _ -> },
                onSignOutClick = {}
            )
        }

        assertTrue(composeRule.onAllNodesWithTag("auth_loading_screen").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("auth_gate_root").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("nav_tab_radar").assertIsDisplayed()
    }

    @Test
    fun profileGoogleSignInPassesActivityContextAndCompletesIntoAuthenticatedSession() {
        var capturedSignInContext: Context? = null
        val verifiedGoogleUser = createStubFirebaseUser(
            uid = "uid_google_new_1",
            email = "aviator@gmail.com",
            emailVerified = true
        )
        var sessionState by mutableStateOf<AuthSessionState>(AuthSessionState.Unauthenticated())

        composeRule.setContent {
            GlobalFlightRootEntry(
                sessionState = sessionState,
                authUiState = AuthUiState(
                    activeDestination = AuthScreenDestination.LOGIN,
                    errorMessage = null
                ),
                requestedRoute = null,
                onConsumeRequestedRoute = {},
                onGoogleSignInClick = { ctx ->
                    capturedSignInContext = ctx
                    sessionState = AuthSessionState.Authenticated(
                        user = verifiedGoogleUser,
                        sessionStartedAtEpochSec = 1_700_000_000L
                    )
                },
                onSignOutClick = {}
            )
        }

        // Open optional Profile screen from the Radar header button
        composeRule.onNodeWithTag("radar_profile_button").performClick()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performClick()

        // Verify an Activity-backed UI Context was passed to Credential Manager sign-in
        assertNotNull(capturedSignInContext)
        assertNotNull(capturedSignInContext.findActivity())

        // Verified Google sign-in re-scopes to user session cleanly and opens authenticated Profile without blocking gate
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("radar_profile_button").performClick()
        composeRule.onNodeWithTag("profile_sign_out_button").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("google_sign_in_button").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun analyticsGoogleSignInPassesActivityContextAndShowsInlineError() {
        var analyticsSignInCtx: Context? = null
        val sampleError = "Aucun compte Google configuré sur cet appareil."

        composeRule.setContent {
            GlobalFlightRootEntry(
                sessionState = AuthSessionState.Unauthenticated(),
                authUiState = AuthUiState(errorMessage = sampleError),
                requestedRoute = null,
                onConsumeRequestedRoute = {},
                onGoogleSignInClick = { ctx -> analyticsSignInCtx = ctx },
                onSignOutClick = {}
            )
        }

        composeRule.onNodeWithTag("nav_tab_analytics").performClick()
        composeRule.onNodeWithTag("analytics_google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(sampleError).assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_google_sign_in_button").performClick()
        assertNotNull(analyticsSignInCtx.findActivity())
    }

    @Test
    fun proPlanGoogleSignInPassesActivityContextAndShowsInlineError() {
        var proSignInCtx: Context? = null
        val sampleError = "Aucun compte Google configuré sur cet appareil."

        composeRule.setContent {
            GlobalFlightTheme(darkTheme = true) {
                ProPlanScreen(
                    policy = EffectiveAccessPolicy(
                        config = AppConfig(proPlanEnabled = true)
                    ),
                    currentUser = null,
                    onOpenProfile = {},
                    onOpenOwnerConfig = {},
                    onNavigateBack = {},
                    isSigningIn = false,
                    authErrorMessage = sampleError,
                    onGoogleSignInClick = { ctx -> proSignInCtx = ctx }
                )
            }
        }

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("pro_google_sign_in_button"))
        composeRule.onNodeWithTag("pro_google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(sampleError).assertIsDisplayed()
        composeRule.onNodeWithTag("pro_google_sign_in_button").performClick()
        assertNotNull(proSignInCtx.findActivity())
    }

    @Test
    fun deepLinksOpenDirectlyWhenPublicWhileOwnerConsoleRemainsRestricted() {
        val radarIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://globalflight.app/radar"))
        val extractedRadar = AppRouteGuard.extractProtectedRouteFromIntent(radarIntent)
        assertEquals("radar", extractedRadar)

        val liveIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://globalflight.app/live/takeoff"))
        val extractedLive = AppRouteGuard.extractProtectedRouteFromIntent(liveIntent)
        assertEquals("live", extractedLive)

        val publicLiveDecision = AppRouteGuard.resolveRouteDecision(
            requestedRoute = extractedLive,
            sessionState = AuthSessionState.Unauthenticated(),
            policy = EffectiveAccessPolicy(
                config = AppConfig(showLiveVideoToUsers = true)
            )
        )
        assertEquals(RouteAccessDecision.Allow("live"), publicLiveDecision)

        val deniedOwnerDecision = AppRouteGuard.resolveRouteDecision(
            requestedRoute = "owner_config",
            sessionState = AuthSessionState.Unauthenticated(),
            policy = EffectiveAccessPolicy(isOwner = true)
        )
        assertEquals(RouteAccessDecision.Allow("radar"), deniedOwnerDecision)

        var requestedRoute by mutableStateOf<String?>("watchlist")
        composeRule.setContent {
            GlobalFlightRootEntry(
                sessionState = AuthSessionState.Unauthenticated(),
                authUiState = AuthUiState(),
                requestedRoute = requestedRoute,
                onConsumeRequestedRoute = { requestedRoute = null },
                onGoogleSignInClick = { _ -> },
                onSignOutClick = {}
            )
        }

        assertTrue(composeRule.onAllNodesWithTag("auth_gate_root").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("nav_tab_watchlist").assertIsDisplayed()
    }
}
