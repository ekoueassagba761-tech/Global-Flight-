package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AirspaceHub
import com.example.data.model.AppRouteGuard
import com.example.data.model.AuthSessionState
import com.example.data.model.CountryDialCode
import com.example.data.model.FlightFilter
import com.example.data.model.RouteAccessDecision
import com.example.data.model.DeviceCapabilityId
import com.example.data.repository.AircraftPhotoRepository
import com.example.ui.AuthUiState
import com.example.ui.AuthViewModel
import com.example.ui.DeviceHardwareViewModel
import com.example.ui.FlightTrackerViewModel
import com.example.ui.ImmersiveFullscreenHelper
import com.example.ui.LiveVideoViewModel
import com.example.ui.OwnerConfigViewModel
import com.example.ui.RadioSignalsViewModel
import com.example.ui.auth.findActivity
import com.example.ui.components.FlightDetailBottomSheet
import com.example.ui.components.OnlineMonetizationBanner
import com.example.ui.components.ProvideSafeTextToolbar
import com.example.ui.components.RadarFilterBottomSheet
import com.example.ui.screens.AirspaceStatsScreen
import com.example.ui.screens.DevicePermissionsScreen
import com.example.ui.screens.FlightsScreen
import com.example.ui.screens.LiveVideoScreen
import com.example.ui.screens.OwnerConfigScreen
import com.example.ui.screens.ProPlanScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.screens.RadioSignalsScreen
import com.example.ui.screens.UserProfileRouteScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.GlobalFlightTheme
import com.google.firebase.auth.FirebaseUser

const val ROUTE_RADAR = "radar"
const val ROUTE_FLIGHTS = "flights"
const val ROUTE_LIVE = "live"
const val ROUTE_RADIO = "radio"
const val ROUTE_WATCHLIST = "watchlist"
const val ROUTE_ANALYTICS = "analytics"
const val ROUTE_PROFILE = "profile"
const val ROUTE_OWNER_CONFIG = "owner_config"
const val ROUTE_PRO_PLAN = "pro_plan"
const val ROUTE_DEVICE_PERMISSIONS = "device_permissions"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navDestinations = listOf(
    NavDestinationItem(
        route = ROUTE_RADAR,
        labelRes = R.string.nav_radar,
        selectedIcon = Icons.Filled.Radar,
        unselectedIcon = Icons.Outlined.Radar,
        testTag = "nav_tab_radar"
    ),
    NavDestinationItem(
        route = ROUTE_FLIGHTS,
        labelRes = R.string.nav_flights,
        selectedIcon = Icons.Filled.Flight,
        unselectedIcon = Icons.Outlined.Flight,
        testTag = "nav_tab_flights"
    ),
    NavDestinationItem(
        route = ROUTE_LIVE,
        labelRes = R.string.nav_live,
        selectedIcon = Icons.Filled.LiveTv,
        unselectedIcon = Icons.Outlined.LiveTv,
        testTag = "nav_tab_live"
    ),
    NavDestinationItem(
        route = ROUTE_WATCHLIST,
        labelRes = R.string.nav_watchlist,
        selectedIcon = Icons.Filled.Bookmark,
        unselectedIcon = Icons.Outlined.BookmarkBorder,
        testTag = "nav_tab_watchlist"
    ),
    NavDestinationItem(
        route = ROUTE_ANALYTICS,
        labelRes = R.string.nav_analytics,
        selectedIcon = Icons.Filled.Analytics,
        unselectedIcon = Icons.Outlined.Analytics,
        testTag = "nav_tab_analytics"
    )
)

class MainActivity : ComponentActivity() {
    private val pendingRouteState = mutableStateOf<String?>(null)
    private var latestFullscreenEnabled: Boolean = true
    private var latestDarkTheme: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ImmersiveFullscreenHelper.apply(
            window = window,
            enabled = latestFullscreenEnabled,
            darkTheme = latestDarkTheme
        )
        pendingRouteState.value = AppRouteGuard.extractProtectedRouteFromIntent(intent)

        setContent {
            val context = LocalContext.current
            val databaseId = remember(context) { context.getString(R.string.firestore_database_id) }
            val authViewModel: AuthViewModel = viewModel(
                factory = AuthViewModel.provideFactory(context, databaseId)
            )
            val sessionState by authViewModel.sessionState.collectAsStateWithLifecycle()
            val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner, authViewModel) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        authViewModel.revalidateSessionOnResume()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            GlobalFlightRootEntry(
                sessionState = sessionState,
                authUiState = authUiState,
                requestedRoute = pendingRouteState.value,
                onConsumeRequestedRoute = { pendingRouteState.value = null },
                onDeniedProtectedRoute = authViewModel::recordDeniedProtectedRouteAttempt,
                onImmersivePreferencesChanged = { fullscreen, darkTheme ->
                    latestFullscreenEnabled = fullscreen
                    latestDarkTheme = darkTheme
                },
                onGoogleSignInClick = authViewModel::submitGoogleSignIn,
                onResendVerificationEmail = authViewModel::resendVerificationEmail,
                onCheckVerificationStatus = authViewModel::checkVerificationStatus,
                onSignOutClick = authViewModel::logout,
                onDismissDeniedNotice = authViewModel::dismissDeniedNotice,
                onSetShowTermsDialog = authViewModel::setShowTermsDialog,
                onOnboardingFullNameChange = authViewModel::onOnboardingFullNameChange,
                onOnboardingUsernameChange = authViewModel::onOnboardingUsernameChange,
                onOnboardingCountryChange = authViewModel::onOnboardingCountryChange,
                onOnboardingPhoneChange = authViewModel::onOnboardingPhoneChange,
                onOnboardingAcceptedTermsChange = authViewModel::onOnboardingAcceptedTermsChange,
                onSubmitOnboarding = authViewModel::submitOnboarding
            )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window.decorView.post {
                if (hasWindowFocus()) {
                    ImmersiveFullscreenHelper.apply(
                        window = window,
                        enabled = latestFullscreenEnabled,
                        darkTheme = latestDarkTheme
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRouteState.value = AppRouteGuard.extractProtectedRouteFromIntent(intent)
    }
}

@Composable
fun GlobalFlightRootEntry(
    sessionState: AuthSessionState,
    authUiState: AuthUiState,
    requestedRoute: String?,
    onConsumeRequestedRoute: () -> Unit,
    onDeniedProtectedRoute: (String) -> Unit = {},
    onImmersivePreferencesChanged: (Boolean, Boolean) -> Unit = { _, _ -> },
    onGoogleSignInClick: (Context) -> Unit,
    onResendVerificationEmail: () -> Unit = {},
    onCheckVerificationStatus: () -> Unit = {},
    onSignOutClick: () -> Unit,
    onDismissDeniedNotice: () -> Unit = {},
    onSetShowTermsDialog: (Boolean) -> Unit = {},
    onOnboardingFullNameChange: (String) -> Unit = {},
    onOnboardingUsernameChange: (String) -> Unit = {},
    onOnboardingCountryChange: (CountryDialCode) -> Unit = {},
    onOnboardingPhoneChange: (String) -> Unit = {},
    onOnboardingAcceptedTermsChange: (Boolean) -> Unit = {},
    onSubmitOnboarding: () -> Unit = {}
) {
    val currentUser: FirebaseUser? = (sessionState as? AuthSessionState.Authenticated)?.user
    val userScopeKey = currentUser?.uid ?: "guest"
    val rootContext = LocalContext.current
    val application = rootContext.applicationContext as Application

    key(userScopeKey) {
        val userStoreOwner = remember(userScopeKey, application) {
            object : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
                override val viewModelStore: ViewModelStore = ViewModelStore()
                override val defaultViewModelProviderFactory: ViewModelProvider.Factory =
                    ViewModelProvider.AndroidViewModelFactory.getInstance(application)
            }
        }
        DisposableEffect(userScopeKey) {
            onDispose {
                userStoreOwner.viewModelStore.clear()
            }
        }

        CompositionLocalProvider(LocalViewModelStoreOwner provides userStoreOwner) {
            val context = rootContext
            val databaseId = remember(context) { context.getString(R.string.firestore_database_id) }
            val flightViewModel: FlightTrackerViewModel = viewModel()
            val liveViewModel: LiveVideoViewModel = viewModel()
            val radioViewModel: RadioSignalsViewModel = viewModel()
            val hardwareViewModel: DeviceHardwareViewModel = viewModel()
            val ownerConfigViewModel: OwnerConfigViewModel = viewModel(
                factory = OwnerConfigViewModel.provideFactory(context, databaseId)
            )
            val lifecycleOwner = LocalLifecycleOwner.current
            val hostActivity = remember(context) { context.findActivity() }

            DisposableEffect(lifecycleOwner, hardwareViewModel, hostActivity) {
                hardwareViewModel.refreshPermissions(hostActivity)
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        hardwareViewModel.refreshPermissions(hostActivity)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            LaunchedEffect(currentUser) {
                ownerConfigViewModel.updateCurrentUser(currentUser)
            }

            val preferences by flightViewModel.preferences.collectAsStateWithLifecycle()
            LaunchedEffect(preferences.immersiveFullscreenEnabled, preferences.darkThemeEnabled) {
                onImmersivePreferencesChanged(
                    preferences.immersiveFullscreenEnabled,
                    preferences.darkThemeEnabled
                )
                hostActivity?.window?.let { hostWindow ->
                    ImmersiveFullscreenHelper.apply(
                        window = hostWindow,
                        enabled = preferences.immersiveFullscreenEnabled,
                        darkTheme = preferences.darkThemeEnabled
                    )
                }
            }
            GlobalFlightTheme(
                darkTheme = preferences.darkThemeEnabled,
                textSizePreset = preferences.textSizePreset
            ) {
                ProvideSafeTextToolbar {
                    GlobalFlightApp(
                        viewModel = flightViewModel,
                        liveViewModel = liveViewModel,
                        radioViewModel = radioViewModel,
                        hardwareViewModel = hardwareViewModel,
                        ownerConfigViewModel = ownerConfigViewModel,
                        currentUser = currentUser,
                        sessionState = sessionState,
                        authUiState = authUiState,
                        requestedDeepLinkRoute = requestedRoute,
                        onConsumeRequestedRoute = onConsumeRequestedRoute,
                        onGoogleSignInClick = onGoogleSignInClick,
                        onResendVerificationEmail = onResendVerificationEmail,
                        onCheckVerificationStatus = onCheckVerificationStatus,
                        onSignOutClick = onSignOutClick,
                        onSetShowTermsDialog = onSetShowTermsDialog,
                        onOnboardingFullNameChange = onOnboardingFullNameChange,
                        onOnboardingUsernameChange = onOnboardingUsernameChange,
                        onOnboardingCountryChange = onOnboardingCountryChange,
                        onOnboardingPhoneChange = onOnboardingPhoneChange,
                        onOnboardingAcceptedTermsChange = onOnboardingAcceptedTermsChange,
                        onSubmitOnboarding = onSubmitOnboarding
                    )
                }
            }
        }
    }
}

@Composable
fun GlobalFlightApp(
    viewModel: FlightTrackerViewModel,
    liveViewModel: LiveVideoViewModel,
    radioViewModel: RadioSignalsViewModel,
    hardwareViewModel: DeviceHardwareViewModel,
    ownerConfigViewModel: OwnerConfigViewModel,
    currentUser: FirebaseUser?,
    sessionState: AuthSessionState = AuthSessionState.Unauthenticated(),
    authUiState: AuthUiState = AuthUiState(),
    requestedDeepLinkRoute: String? = null,
    onConsumeRequestedRoute: () -> Unit = {},
    onGoogleSignInClick: (Context) -> Unit = {},
    onResendVerificationEmail: () -> Unit = {},
    onCheckVerificationStatus: () -> Unit = {},
    onSignOutClick: () -> Unit = {},
    onSetShowTermsDialog: (Boolean) -> Unit = {},
    onOnboardingFullNameChange: (String) -> Unit = {},
    onOnboardingUsernameChange: (String) -> Unit = {},
    onOnboardingCountryChange: (CountryDialCode) -> Unit = {},
    onOnboardingPhoneChange: (String) -> Unit = {},
    onOnboardingAcceptedTermsChange: (Boolean) -> Unit = {},
    onSubmitOnboarding: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val aircraftPhotos by viewModel.aircraftPhotos.collectAsStateWithLifecycle()
    val liveUiState by liveViewModel.uiState.collectAsStateWithLifecycle()
    val radioUiState by radioViewModel.uiState.collectAsStateWithLifecycle()
    val hardwareUiState by hardwareViewModel.uiState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val pinnedFlights by viewModel.pinnedFlights.collectAsStateWithLifecycle()
    val recentFlights by viewModel.recentFlights.collectAsStateWithLifecycle()
    val pinnedIds by viewModel.pinnedIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findActivity() }
    val hardwareReadyCount = remember(hardwareUiState.permissions) {
        hardwareUiState.permissions.count { it.isGrantedOrReady }
    }
    val hardwareTotalCount = hardwareUiState.permissions.size

    LaunchedEffect(uiState.flights) {
        if (uiState.flights.isNotEmpty()) {
            hardwareViewModel.handleLiveEmergencySquawks(uiState.flights)
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_RADAR

    val policy by ownerConfigViewModel.accessPolicy.collectAsStateWithLifecycle()
    val ownerEditorState by ownerConfigViewModel.editorState.collectAsStateWithLifecycle()
    val ownerProEntitlements by ownerConfigViewModel.ownerProEntitlements.collectAsStateWithLifecycle()
    val activeProOnly by ownerConfigViewModel.activeProOnly.collectAsStateWithLifecycle()
    val hasMoreEntitlements by ownerConfigViewModel.hasMoreEntitlements.collectAsStateWithLifecycle()
    val isLoadingMoreEntitlements by ownerConfigViewModel.isLoadingMoreEntitlements.collectAsStateWithLifecycle()

    val visibleNavDestinations = remember(policy.showLiveVideo, policy.showAnalytics) {
        navDestinations.filter { item ->
            when (item.route) {
                ROUTE_LIVE -> policy.showLiveVideo
                ROUTE_ANALYTICS -> policy.showAnalytics
                else -> true
            }
        }
    }

    fun navigateTo(route: String) {
        if (navBackStackEntry == null) return
        val decision = AppRouteGuard.resolveRouteDecision(
            requestedRoute = route,
            sessionState = sessionState,
            policy = policy,
            defaultInternalRoute = ROUTE_RADAR
        )
        when (decision) {
            is RouteAccessDecision.Allow -> {
                navController.navigate(decision.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            is RouteAccessDecision.RedirectToAuth -> Unit
        }
    }

    LaunchedEffect(requestedDeepLinkRoute, policy, sessionState, navBackStackEntry) {
        if (!requestedDeepLinkRoute.isNullOrBlank() && navBackStackEntry != null) {
            val decision = AppRouteGuard.resolveRouteDecision(
                requestedRoute = requestedDeepLinkRoute,
                sessionState = sessionState,
                policy = policy,
                defaultInternalRoute = ROUTE_RADAR
            )
            if (decision is RouteAccessDecision.Allow) {
                navigateTo(decision.route)
            }
            onConsumeRequestedRoute()
        }
    }

    LaunchedEffect(currentRoute, policy, sessionState, navBackStackEntry) {
        val decision = AppRouteGuard.resolveRouteDecision(
            requestedRoute = currentRoute,
            sessionState = sessionState,
            policy = policy,
            defaultInternalRoute = ROUTE_RADAR
        )
        if (navBackStackEntry != null && decision is RouteAccessDecision.Allow && decision.route != currentRoute) {
            navigateTo(decision.route)
        }
        if (!policy.showWeatherOverlay && uiState.showWeatherOverlay) {
            viewModel.toggleWeatherOverlay()
        }
        if (!policy.showRestrictedHubs) {
            if (uiState.selectedHub == AirspaceHub.MILITARY || uiState.selectedHub == AirspaceHub.EMERGENCY) {
                viewModel.selectHub(AirspaceHub.GLOBAL, null, null)
            }
            if (uiState.selectedFilter == FlightFilter.MILITARY || uiState.selectedFilter == FlightFilter.EMERGENCY) {
                viewModel.setFilter(FlightFilter.ALL)
            }
        }
    }

    if (uiState.showRadarFilterSheet) {
        BackHandler {
            viewModel.dismissRadarFilterSheet()
        }
    } else if (uiState.showDetailSheet) {
        BackHandler {
            viewModel.dismissDetailSheet()
        }
    } else if (uiState.selectedFlight != null && currentRoute == ROUTE_RADAR) {
        BackHandler {
            viewModel.clearSelectedFlight()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    Column {
                        if (policy.showMonetizationBanner) {
                            OnlineMonetizationBanner(config = policy.config)
                        }
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            visibleNavDestinations.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(item.route) },
                                    modifier = Modifier.testTag(item.testTag),
                                    icon = {
                                        NavTabIcon(
                                            item = item,
                                            selected = selected,
                                            pinnedCount = pinnedFlights.size
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Start)
                        ),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        visibleNavDestinations.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    NavTabIcon(
                                        item = item,
                                        selected = selected,
                                        pinnedCount = pinnedFlights.size
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) }
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_RADAR
                        ) {
                            composable(ROUTE_RADAR) {
                                RadarScreen(
                                    uiState = uiState,
                                    unitSystem = preferences.unitSystem,
                                    pinnedIds = pinnedIds,
                                    darkTheme = preferences.darkThemeEnabled,
                                    onSelectHub = { hub, lat, lon ->
                                        viewModel.selectHub(hub, lat, lon)
                                    },
                                    onSelectFlight = { flight ->
                                        viewModel.selectFlight(flight, openSheet = false)
                                    },
                                    onClearSelection = viewModel::clearSelectedFlight,
                                    onInspectSelectedFlight = viewModel::openSelectedFlightDetail,
                                    onTogglePin = viewModel::togglePin,
                                    onRefresh = { viewModel.refreshAirspace(isInitial = false) },
                                    onOpenSearch = { navigateTo(ROUTE_FLIGHTS) },
                                    onOpenFilters = viewModel::openRadarFilterSheet,
                                    onOpenRadio = {
                                        if (policy.showRadioSignals) {
                                            navController.navigate(ROUTE_RADIO) { launchSingleTop = true }
                                        }
                                    },
                                    onOpenProfile = {
                                        navController.navigate(ROUTE_PROFILE) { launchSingleTop = true }
                                    },
                                    currentUser = currentUser,
                                    onResetFilters = viewModel::resetRadarFilters,
                                    onDismissWarning = viewModel::dismissWarningBanner,
                                    onSelectEmergencyFlight = viewModel::focusOnFlight,
                                    onToggleWeather = viewModel::toggleWeatherOverlay,
                                    showRadioSignals = policy.showRadioSignals,
                                    showRestrictedHubs = policy.showRestrictedHubs,
                                    showWeatherOverlay = policy.showWeatherOverlay,
                                    isOwnerActive = policy.hasFullOwnerAccess,
                                    showProUpgradeChip = policy.showProPlanEntry && !policy.hasProAccess,
                                    onOpenProPlan = {
                                        if (policy.canOpenProPlanScreen) {
                                            navController.navigate(ROUTE_PRO_PLAN) { launchSingleTop = true }
                                        }
                                    },
                                    autoRefreshEnabled = preferences.autoRefreshEnabled,
                                    onSelectRegionalRangeNm = viewModel::setRegionalRangeNm,
                                    onToggleRadarVectors = viewModel::toggleRadarVectors,
                                    onToggleVerticalProfile = viewModel::toggleVerticalProfile,
                                    onRecordLocationPermissionAttempt = {
                                        hardwareViewModel.recordPermissionRequestAttempt(
                                            DeviceCapabilityId.LOCATION,
                                            hostActivity
                                        )
                                    },
                                    onFetchLiveGps = { onResolved ->
                                        hardwareViewModel.fetchCurrentGpsFix(onResolved)
                                    },
                                    onPinHapticFeedback = {
                                        hardwareViewModel.triggerHardwareVibration()
                                    },
                                    aircraftPhotos = aircraftPhotos,
                                    onRequestAircraftPhoto = viewModel::requestAircraftPhoto
                                )
                            }

                            composable(ROUTE_FLIGHTS) {
                                FlightsScreen(
                                    uiState = uiState,
                                    units = preferences.unitSystem,
                                    pinnedIds = pinnedIds,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onTriggerLiveSearch = viewModel::triggerGlobalLiveSearch,
                                    onSelectFilter = viewModel::setFilter,
                                    onSelectSort = viewModel::setSort,
                                    onSelectFlight = viewModel::selectFlight,
                                    onTogglePin = { flight ->
                                        hardwareViewModel.triggerHardwareVibration()
                                        viewModel.togglePin(flight)
                                    },
                                    showRestrictedHubs = policy.showRestrictedHubs,
                                    voiceState = hardwareUiState.voiceState,
                                    onStartVoiceSearch = {
                                        hardwareViewModel.startVoiceRecognition { spoken ->
                                            viewModel.updateSearchQuery(spoken)
                                            viewModel.triggerGlobalLiveSearch()
                                        }
                                    },
                                    onStopVoiceSearch = hardwareViewModel::stopVoiceRecognition,
                                    onRecordMicPermissionAttempt = {
                                        hardwareViewModel.recordPermissionRequestAttempt(
                                            DeviceCapabilityId.MICROPHONE,
                                            hostActivity
                                        )
                                    },
                                    aircraftPhotos = aircraftPhotos,
                                    onRequestAircraftPhoto = viewModel::requestAircraftPhoto
                                )
                            }

                            composable(ROUTE_LIVE) {
                                LiveVideoScreen(
                                    uiState = liveUiState,
                                    isOnline = policy.isOnline,
                                    darkTheme = preferences.darkThemeEnabled,
                                    nearbyFlights = uiState.flights,
                                    onSelectSection = liveViewModel::selectSection,
                                    onSearchQueryChange = liveViewModel::updateSearchQuery,
                                    onSelectStatusFilter = liveViewModel::setStatusFilter,
                                    onSelectZoneFilter = liveViewModel::setZoneFilter,
                                    onToggleBandwidthSaver = liveViewModel::toggleBandwidthSaver,
                                    onSelectCamera = liveViewModel::selectCamera,
                                    onVerifySelected = liveViewModel::verifySelectedCamera,
                                    onRefreshDirectory = liveViewModel::refreshDirectory,
                                    onOpenConfigureDialog = liveViewModel::openConfigureStreamDialog,
                                    onDismissConfigureDialog = liveViewModel::dismissConfigureStreamDialog,
                                    onSaveCustomStreamUrl = liveViewModel::saveCustomStreamUrl,
                                    onClearCustomStreamUrl = liveViewModel::clearCustomStreamUrl,
                                    onNavigateToRadar = { navigateTo(ROUTE_RADAR) },
                                    onOpenRadio = {
                                        if (policy.showRadioSignals) {
                                            navController.navigate(ROUTE_RADIO) { launchSingleTop = true }
                                        }
                                    },
                                    onLocateAirportOnRadar = { cam ->
                                        viewModel.focusOnCoordinates(cam.latitude, cam.longitude, zoom = 5.5f)
                                        navigateTo(ROUTE_RADAR)
                                    },
                                    showRadioSignals = policy.showRadioSignals,
                                    allowCustomUrls = policy.allowCustomUrls
                                )
                            }

                            composable(ROUTE_RADIO) {
                                RadioSignalsScreen(
                                    uiState = radioUiState,
                                    selectedFlight = uiState.selectedFlight,
                                    selectedRoute = uiState.selectedRoute,
                                    units = preferences.unitSystem,
                                    onSearchQueryChange = radioViewModel::updateSearchQuery,
                                    onSelectTypeFilter = radioViewModel::setTypeFilter,
                                    onSelectChannel = radioViewModel::selectChannel,
                                    onFilterByAirportCode = radioViewModel::filterByAirportCode,
                                    onVerifySelected = radioViewModel::verifySelectedChannel,
                                    onOpenConfigureDialog = radioViewModel::openConfigureDialog,
                                    onDismissConfigureDialog = radioViewModel::dismissConfigureDialog,
                                    onSaveCustomUrl = radioViewModel::saveCustomRadioStreamUrl,
                                    onClearCustomUrl = radioViewModel::clearCustomRadioStreamUrl,
                                    onNavigateBack = { navController.popBackStack() },
                                    allowCustomUrls = policy.allowCustomUrls,
                                    audioOutputRoutes = hardwareUiState.audioOutputRoutes
                                )
                            }

                            composable(ROUTE_WATCHLIST) {
                                WatchlistScreen(
                                    pinnedFlights = pinnedFlights,
                                    recentFlights = recentFlights,
                                    units = preferences.unitSystem,
                                    isRefreshingWatchlist = uiState.isRefreshingWatchlist,
                                    statusMessage = uiState.watchlistStatusMessage,
                                    onSelectFlight = viewModel::selectFlight,
                                    onTogglePin = viewModel::togglePin,
                                    onRefreshAllPinned = viewModel::refreshWatchlist,
                                    onRemoveRecent = viewModel::removeCachedFlight,
                                    onNavigateToRadar = { navigateTo(ROUTE_RADAR) },
                                    aircraftPhotos = aircraftPhotos,
                                    onRequestAircraftPhoto = viewModel::requestAircraftPhoto
                                )
                            }

                            composable(ROUTE_ANALYTICS) {
                                AirspaceStatsScreen(
                                    uiState = uiState,
                                    preferences = preferences,
                                    currentUser = currentUser,
                                    onOpenProfile = {
                                        navController.navigate(ROUTE_PROFILE) { launchSingleTop = true }
                                    },
                                    isOwner = policy.showOwnerConsole,
                                    onOpenOwnerConsole = {
                                        if (policy.showOwnerConsole) {
                                            navController.navigate(ROUTE_OWNER_CONFIG) { launchSingleTop = true }
                                        }
                                    },
                                    policy = policy,
                                    onOpenProPlan = {
                                        if (policy.canOpenProPlanScreen) {
                                            navController.navigate(ROUTE_PRO_PLAN) { launchSingleTop = true }
                                        }
                                    },
                                    onSetUnitSystem = viewModel::setUnitSystem,
                                    onSetAutoRefresh = viewModel::setAutoRefresh,
                                    onSetDarkTheme = viewModel::setDarkTheme,
                                    onSetImmersiveFullscreen = viewModel::setImmersiveFullscreen,
                                    onSetTextSizePreset = viewModel::setTextSizePreset,
                                    onSignOutClick = onSignOutClick,
                                    isSigningIn = authUiState.isSubmitting,
                                    authErrorMessage = authUiState.errorMessage,
                                    onGoogleSignInClick = onGoogleSignInClick,
                                    hardwareReadyCount = hardwareReadyCount,
                                    hardwareTotalCount = hardwareTotalCount,
                                    onOpenDevicePermissions = {
                                        navController.navigate(ROUTE_DEVICE_PERMISSIONS) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(ROUTE_PROFILE) {
                                UserProfileRouteScreen(
                                    currentUser = currentUser,
                                    isSigningIn = authUiState.isSubmitting,
                                    authErrorMessage = authUiState.errorMessage,
                                    onGoogleSignInClick = onGoogleSignInClick,
                                    onSignOutClick = onSignOutClick,
                                    onApplyRadarPreferences = { hub, units ->
                                        viewModel.setUnitSystem(units)
                                        val safeHub = if (!policy.showRestrictedHubs &&
                                            (hub == AirspaceHub.MILITARY || hub == AirspaceHub.EMERGENCY)
                                        ) {
                                            AirspaceHub.GLOBAL
                                        } else {
                                            hub
                                        }
                                        viewModel.selectHub(safeHub, null, null)
                                        navigateTo(ROUTE_RADAR)
                                    },
                                    onNavigateBack = { navController.popBackStack() },
                                    isOwner = policy.showOwnerConsole,
                                    onOpenOwnerConsole = {
                                        if (policy.showOwnerConsole) {
                                            navController.navigate(ROUTE_OWNER_CONFIG) { launchSingleTop = true }
                                        }
                                    },
                                    policy = policy,
                                    onOpenProPlan = {
                                        if (policy.canOpenProPlanScreen) {
                                            navController.navigate(ROUTE_PRO_PLAN) { launchSingleTop = true }
                                        }
                                    },
                                    sessionState = sessionState,
                                    authUiState = authUiState,
                                    onResendVerificationEmail = onResendVerificationEmail,
                                    onCheckVerificationStatus = onCheckVerificationStatus,
                                    onSetShowTermsDialog = onSetShowTermsDialog,
                                    onOnboardingFullNameChange = onOnboardingFullNameChange,
                                    onOnboardingUsernameChange = onOnboardingUsernameChange,
                                    onOnboardingCountryChange = onOnboardingCountryChange,
                                    onOnboardingPhoneChange = onOnboardingPhoneChange,
                                    onOnboardingAcceptedTermsChange = onOnboardingAcceptedTermsChange,
                                    onSubmitOnboarding = onSubmitOnboarding,
                                    hardwareReadyCount = hardwareReadyCount,
                                    hardwareTotalCount = hardwareTotalCount,
                                    onOpenDevicePermissions = {
                                        navController.navigate(ROUTE_DEVICE_PERMISSIONS) { launchSingleTop = true }
                                    },
                                    onSpotterLogHapticFeedback = {
                                        hardwareViewModel.triggerHardwareVibration()
                                    }
                                )
                            }

                            composable(ROUTE_OWNER_CONFIG) {
                                OwnerConfigScreen(
                                    policy = policy,
                                    editorState = ownerEditorState,
                                    proEntitlements = ownerProEntitlements,
                                    onSetPreviewMode = ownerConfigViewModel::setPreviewMode,
                                    onUpdateDraft = ownerConfigViewModel::updateDraft,
                                    onResetDraft = ownerConfigViewModel::resetDraftToLive,
                                    onPublishConfig = ownerConfigViewModel::publishConfig,
                                    onGrantOrUpdateProMember = ownerConfigViewModel::grantOrUpdateProMember,
                                    onRevokeProMember = ownerConfigViewModel::revokeProMember,
                                    onOpenProPreview = {
                                        navController.navigate(ROUTE_PRO_PLAN) { launchSingleTop = true }
                                    },
                                    onNavigateBack = { navController.popBackStack() },
                                    activeProOnly = activeProOnly,
                                    hasMoreEntitlements = hasMoreEntitlements,
                                    isLoadingMoreEntitlements = isLoadingMoreEntitlements,
                                    onSetActiveProOnly = ownerConfigViewModel::setActiveProOnly,
                                    onLoadMoreEntitlements = ownerConfigViewModel::loadMoreEntitlements
                                )
                            }

                            composable(ROUTE_PRO_PLAN) {
                                ProPlanScreen(
                                    policy = policy,
                                    currentUser = currentUser,
                                    onOpenProfile = {
                                        navController.navigate(ROUTE_PROFILE) { launchSingleTop = true }
                                    },
                                    onOpenOwnerConfig = {
                                        if (policy.showOwnerConsole) {
                                            navController.navigate(ROUTE_OWNER_CONFIG) { launchSingleTop = true }
                                        }
                                    },
                                    onNavigateBack = { navController.popBackStack() },
                                    isSigningIn = authUiState.isSubmitting,
                                    authErrorMessage = authUiState.errorMessage,
                                    onGoogleSignInClick = onGoogleSignInClick
                                )
                            }

                            composable(ROUTE_DEVICE_PERMISSIONS) {
                                DevicePermissionsScreen(
                                    uiState = hardwareUiState,
                                    locationPermissions = hardwareViewModel.permissionsManager.locationPermissions(),
                                    bluetoothPermissions = hardwareViewModel.permissionsManager.bluetoothPermissions(),
                                    trackedFlightCount = uiState.flights.size,
                                    emergencyFlightCount = uiState.emergencyFlights.size,
                                    onRefreshPermissions = hardwareViewModel::refreshPermissions,
                                    onRecordPermissionAttempt = hardwareViewModel::recordPermissionRequestAttempt,
                                    onFetchCurrentGps = {
                                        hardwareViewModel.fetchCurrentGpsFix { lat, lon ->
                                            viewModel.focusOnCoordinates(lat, lon, zoom = 4.2f)
                                        }
                                    },
                                    onStartBluetoothScan = hardwareViewModel::startBluetoothScan,
                                    onStopBluetoothScan = hardwareViewModel::stopBluetoothScan,
                                    onConnectOrPairBluetooth = hardwareViewModel::connectOrPairBluetoothDevice,
                                    onImportDocument = { uri ->
                                        hardwareViewModel.importAuthorizedDocument(uri)
                                    },
                                    onSelectMedia = hardwareViewModel::recordSelectedMedia,
                                    onPhotoCaptured = hardwareViewModel::recordCapturedPhoto,
                                    onStartVoiceTest = {
                                        hardwareViewModel.startVoiceRecognition { spoken ->
                                            viewModel.updateSearchQuery(spoken)
                                        }
                                    },
                                    onStopVoiceTest = hardwareViewModel::stopVoiceRecognition,
                                    onSendSummaryNotification = hardwareViewModel::sendLiveSummaryNotification,
                                    onTestVibration = {
                                        hardwareViewModel.triggerHardwareVibration(isAlertPattern = true)
                                    },
                                    onOpenAppSettings = {
                                        runCatching {
                                            context.startActivity(
                                                hardwareViewModel.permissionsManager.createAppSettingsIntent()
                                            )
                                        }
                                    },
                                    onOpenLocationSettings = {
                                        runCatching {
                                            context.startActivity(
                                                hardwareViewModel.permissionsManager.createLocationSettingsIntent()
                                            )
                                        }
                                    },
                                    onOpenBluetoothSettings = {
                                        runCatching {
                                            context.startActivity(
                                                hardwareViewModel.permissionsManager.createBluetoothSettingsIntent()
                                            )
                                        }
                                    },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }

                    if (useRail && policy.showMonetizationBanner) {
                        OnlineMonetizationBanner(config = policy.config)
                    }
                }
            }
        }
    }

    if (uiState.showDetailSheet) {
        uiState.selectedFlight?.let { selected ->
            val relatedCameras = if (policy.showLiveVideo) {
                liveViewModel.findRelatedCameras(
                    flight = selected,
                    route = uiState.selectedRoute
                )
            } else {
                emptyList()
            }
            val relatedRadioChannels = if (policy.showRadioSignals) {
                radioViewModel.findRelatedChannels(
                    flight = selected,
                    route = uiState.selectedRoute
                )
            } else {
                emptyList()
            }
            val photoKey = AircraftPhotoRepository.normalizeIcaoKey(selected.icao24)
            FlightDetailBottomSheet(
                flight = selected,
                units = preferences.unitSystem,
                isPinned = pinnedIds.contains(selected.icao24.lowercase()),
                isEnriching = uiState.isEnrichingSelected,
                selectedRoute = uiState.selectedRoute,
                isResolvingRoute = uiState.isResolvingRoute,
                relatedCameras = relatedCameras,
                relatedRadioChannels = relatedRadioChannels,
                showLiveVideo = policy.showLiveVideo,
                showRadioSignals = policy.showRadioSignals,
                photoState = aircraftPhotos[photoKey],
                onRequestPhoto = { viewModel.requestAircraftPhoto(selected) },
                onFocusWaypoint = { wp ->
                    val lat = wp.latitude
                    val lon = wp.longitude
                    if (lat != null && lon != null) {
                        viewModel.focusOnCoordinates(lat, lon, zoom = 5.5f)
                        navigateTo(ROUTE_RADAR)
                    }
                },
                onOpenCameraFeed = { cam ->
                    viewModel.dismissDetailSheet()
                    liveViewModel.selectCamera(cam, switchToAirportLiveIfTakeoffHidden = true)
                    navigateTo(ROUTE_LIVE)
                },
                onOpenRadioChannel = { ch ->
                    viewModel.dismissDetailSheet()
                    radioViewModel.selectChannel(ch)
                    navController.navigate(ROUTE_RADIO) { launchSingleTop = true }
                },
                onOpenRadioHub = {
                    viewModel.dismissDetailSheet()
                    navController.navigate(ROUTE_RADIO) { launchSingleTop = true }
                },
                onDismiss = viewModel::dismissDetailSheet,
                onTogglePin = { viewModel.togglePin(selected) },
                onCenterOnRadar = {
                    viewModel.focusOnFlight(selected)
                    navigateTo(ROUTE_RADAR)
                },
                onRefreshTelemetry = { viewModel.selectFlight(selected, openSheet = true) }
            )
        }
    }

    if (uiState.showRadarFilterSheet) {
        RadarFilterBottomSheet(
            initialCriteria = uiState.radarFilter,
            allFlights = uiState.flights,
            topAirlines = uiState.topRadarAirlines,
            units = preferences.unitSystem,
            onApply = viewModel::applyRadarFilter,
            onReset = viewModel::resetRadarFilters,
            onDismiss = viewModel::dismissRadarFilterSheet
        )
    }
}

@Composable
private fun NavTabIcon(
    item: NavDestinationItem,
    selected: Boolean,
    pinnedCount: Int
) {
    val icon = if (selected) item.selectedIcon else item.unselectedIcon
    if (item.route == ROUTE_WATCHLIST && pinnedCount > 0) {
        BadgedBox(
            badge = {
                Badge { Text(pinnedCount.toString()) }
            }
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(item.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(item.labelRes))
    }
}
