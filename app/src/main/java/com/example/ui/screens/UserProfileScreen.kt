package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PermDeviceInformation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AirspaceHub
import com.example.data.model.AuthSessionState
import com.example.data.model.AviationRole
import com.example.data.model.CountryDialCode
import com.example.data.model.EffectiveAccessPolicy
import com.example.data.model.ProfileBounds
import com.example.data.model.SpotterLogEntry
import com.example.data.model.UnitSystem
import com.example.data.model.UserProfile
import com.example.data.repository.UserProfileRepository
import com.example.ui.AuthUiState
import com.example.ui.ProfileDataState
import com.example.ui.ProfileEditorUiState
import com.example.ui.ProfileShareHelper
import com.example.ui.UserProfileViewModel
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.components.ProvideSafeTextToolbar
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.TelemetryMonoMedium
import com.example.ui.theme.TelemetryMonoSmall
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileRouteScreen(
    currentUser: FirebaseUser?,
    isSigningIn: Boolean,
    authErrorMessage: String?,
    onGoogleSignInClick: (Context) -> Unit,
    onSignOutClick: () -> Unit,
    onApplyRadarPreferences: (AirspaceHub, UnitSystem) -> Unit,
    onNavigateBack: () -> Unit,
    isOwner: Boolean = false,
    onOpenOwnerConsole: () -> Unit = {},
    policy: EffectiveAccessPolicy = EffectiveAccessPolicy(isOwner = isOwner),
    onOpenProPlan: () -> Unit = {},
    sessionState: AuthSessionState = AuthSessionState.Unauthenticated(),
    authUiState: AuthUiState = AuthUiState(),
    onResendVerificationEmail: () -> Unit = {},
    onCheckVerificationStatus: () -> Unit = {},
    onSetShowTermsDialog: (Boolean) -> Unit = {},
    onOnboardingFullNameChange: (String) -> Unit = {},
    onOnboardingUsernameChange: (String) -> Unit = {},
    onOnboardingCountryChange: (CountryDialCode) -> Unit = {},
    onOnboardingPhoneChange: (String) -> Unit = {},
    onOnboardingAcceptedTermsChange: (Boolean) -> Unit = {},
    onSubmitOnboarding: () -> Unit = {},
    hardwareReadyCount: Int = 0,
    hardwareTotalCount: Int = 0,
    onOpenDevicePermissions: () -> Unit = {},
    onSpotterLogHapticFeedback: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showOnboardingCountryPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = stringResource(R.string.profile_kicker),
                        style = TelemetryMonoSmall,
                        color = SkyCyan
                    )
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("profile_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_back)
                    )
                }
            },
            actions = {
                if (currentUser != null) {
                    IconButton(
                        onClick = onSignOutClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = stringResource(R.string.profile_sign_out),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        if (currentUser == null) {
            when (sessionState) {
                is AuthSessionState.VerificationRequired -> {
                    ProfileAuthStepContainer(authUiState = authUiState) {
                        VerificationRequiredCard(
                            session = sessionState,
                            uiState = authUiState,
                            onResendVerificationEmail = onResendVerificationEmail,
                            onCheckVerificationStatus = onCheckVerificationStatus,
                            onSignOutClick = onSignOutClick
                        )
                    }
                }
                is AuthSessionState.OnboardingRequired -> {
                    ProfileAuthStepContainer(authUiState = authUiState) {
                        AviatorOnboardingCard(
                            session = sessionState,
                            uiState = authUiState,
                            onFullNameChange = onOnboardingFullNameChange,
                            onUsernameChange = onOnboardingUsernameChange,
                            onOpenCountryPicker = { showOnboardingCountryPicker = true },
                            onPhoneChange = onOnboardingPhoneChange,
                            onAcceptedTermsChange = onOnboardingAcceptedTermsChange,
                            onOpenTermsModal = { onSetShowTermsDialog(true) },
                            onSubmitOnboarding = onSubmitOnboarding,
                            onSignOutClick = onSignOutClick
                        )
                    }
                }
                else -> {
                    ProfileAuthGateView(
                        isSigningIn = isSigningIn,
                        authErrorMessage = authErrorMessage,
                        onGoogleSignInClick = onGoogleSignInClick,
                        policy = policy,
                        onOpenProPlan = onOpenProPlan,
                        hardwareReadyCount = hardwareReadyCount,
                        hardwareTotalCount = hardwareTotalCount,
                        onOpenDevicePermissions = onOpenDevicePermissions
                    )
                }
            }
        } else {
            key(currentUser.uid) {
                val context = LocalContext.current
                val databaseId = remember(context) {
                    context.getString(R.string.firestore_database_id)
                }
                val repository = remember(currentUser.uid, databaseId) {
                    UserProfileRepository(FirebaseFirestore.getInstance(databaseId))
                }
                val profileViewModel: UserProfileViewModel = viewModel(
                    key = currentUser.uid,
                    factory = UserProfileViewModel.provideFactory(
                        uid = currentUser.uid,
                        authUser = currentUser,
                        repository = repository
                    )
                )
                val dataState by profileViewModel.dataState.collectAsStateWithLifecycle()
                val editorState by profileViewModel.editorState.collectAsStateWithLifecycle()

                AuthenticatedProfileContent(
                    authUser = currentUser,
                    isOwner = isOwner || policy.showOwnerConsole,
                    onOpenOwnerConsole = onOpenOwnerConsole,
                    policy = policy,
                    onOpenProPlan = onOpenProPlan,
                    onSignOutClick = onSignOutClick,
                    dataState = dataState,
                    editorState = editorState,
                    onStartEditing = { profile -> profileViewModel.startEditing(profile) },
                    onCancelEditing = { profile -> profileViewModel.cancelEditing(profile) },
                    onDisplayNameChange = profileViewModel::onDisplayNameChange,
                    onCallsignChange = profileViewModel::onCallsignChange,
                    onHomeAirportChange = profileViewModel::onHomeAirportChange,
                    onBioChange = profileViewModel::onBioChange,
                    onRoleChange = profileViewModel::onRoleChange,
                    onPreferredHubChange = profileViewModel::onPreferredHubChange,
                    onPreferredUnitsChange = profileViewModel::onPreferredUnitsChange,
                    onSaveProfile = profileViewModel::saveProfile,
                    onApplyRadarPreferences = onApplyRadarPreferences,
                    onOpenAddLog = profileViewModel::openAddLogDialog,
                    onDismissAddLog = profileViewModel::dismissAddLogDialog,
                    onSubmitSpotterLog = { callsign, aircraftType, airportIcao, notes ->
                        onSpotterLogHapticFeedback()
                        profileViewModel.addSpotterLog(callsign, aircraftType, airportIcao, notes)
                    },
                    onDeleteSpotterLog = profileViewModel::deleteSpotterLog,
                    onSelectAirportFilter = profileViewModel::setAirportFilter,
                    onLoadMoreLogs = profileViewModel::loadMoreLogs,
                    onClearLoadedLogs = profileViewModel::clearLoadedLogs,
                    hardwareReadyCount = hardwareReadyCount,
                    hardwareTotalCount = hardwareTotalCount,
                    onOpenDevicePermissions = onOpenDevicePermissions
                )
            }
        }
    }

    if (showOnboardingCountryPicker) {
        CountryCodePickerDialog(
            onDismiss = { showOnboardingCountryPicker = false },
            onSelect = {
                onOnboardingCountryChange(it)
                showOnboardingCountryPicker = false
            }
        )
    }

    if (authUiState.showTermsDialog) {
        AlertDialog(
            onDismissRequest = { onSetShowTermsDialog(false) },
            title = { Text(stringResource(R.string.auth_terms_modal_title)) },
            text = {
                Text(
                    text = stringResource(R.string.auth_terms_modal_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (sessionState is AuthSessionState.OnboardingRequired) {
                            onOnboardingAcceptedTermsChange(true)
                        }
                        onSetShowTermsDialog(false)
                    },
                    modifier = Modifier.testTag("auth_terms_accept_modal_button")
                ) {
                    Text(stringResource(R.string.auth_terms_close))
                }
            }
        )
    }
}

@Composable
private fun ProfileAuthStepContainer(
    authUiState: AuthUiState,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!authUiState.statusMessage.isNullOrBlank()) {
                item(key = "profile_auth_status") {
                    AuthNoticeBanner(
                        text = authUiState.statusMessage,
                        accent = EmeraldAirborne,
                        testTag = "auth_status_banner"
                    )
                }
            }
            if (!authUiState.errorMessage.isNullOrBlank()) {
                item(key = "profile_auth_error") {
                    AuthNoticeBanner(
                        text = authUiState.errorMessage,
                        accent = SquawkRed,
                        testTag = "auth_error_banner"
                    )
                }
            }
            item(key = "profile_auth_step_card") {
                content()
            }
            item(key = "profile_auth_step_site_share_card") {
                ProfileSiteAndShareCard()
            }
        }
    }
}

@Composable
private fun ProfileAuthGateView(
    isSigningIn: Boolean,
    authErrorMessage: String?,
    onGoogleSignInClick: (Context) -> Unit,
    policy: EffectiveAccessPolicy = EffectiveAccessPolicy(),
    onOpenProPlan: () -> Unit = {},
    hardwareReadyCount: Int = 0,
    hardwareTotalCount: Int = 0,
    onOpenDevicePermissions: () -> Unit = {}
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "auth_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(MaterialTheme.shapes.large)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_airspace_hero),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0xE6070B14))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.profile_gate_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.profile_kicker),
                            style = TelemetryMonoSmall,
                            color = SkyCyan
                        )
                    }
                }
            }

            item(key = "auth_card") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SkyCyan.copy(alpha = 0.16f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = SkyCyan
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.profile_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Text(
                            text = stringResource(R.string.profile_gate_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!authErrorMessage.isNullOrBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = authErrorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        GoogleSignInButton(
                            onClick = { onGoogleSignInClick(context) },
                            isLoading = isSigningIn
                        )
                    }
                }
            }

            item(key = "profile_site_and_share_card") {
                ProfileSiteAndShareCard()
            }

            if (policy.showProPlanEntry) {
                item(key = "auth_gate_pro_entry") {
                    ProPlanSummaryEntryCard(
                        policy = policy,
                        onClick = onOpenProPlan,
                        testTag = "profile_pro_plan_card"
                    )
                }
            }

            item(key = "auth_gate_device_permissions") {
                ProfileDevicePermissionsEntryCard(
                    hardwareReadyCount = hardwareReadyCount,
                    hardwareTotalCount = hardwareTotalCount,
                    onClick = onOpenDevicePermissions
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedProfileContent(
    authUser: FirebaseUser,
    isOwner: Boolean,
    onOpenOwnerConsole: () -> Unit,
    policy: EffectiveAccessPolicy,
    onOpenProPlan: () -> Unit,
    onSignOutClick: () -> Unit,
    dataState: ProfileDataState,
    editorState: ProfileEditorUiState,
    onStartEditing: (UserProfile?) -> Unit,
    onCancelEditing: (UserProfile?) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onCallsignChange: (String) -> Unit,
    onHomeAirportChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onRoleChange: (AviationRole) -> Unit,
    onPreferredHubChange: (AirspaceHub) -> Unit,
    onPreferredUnitsChange: (UnitSystem) -> Unit,
    onSaveProfile: () -> Unit,
    onApplyRadarPreferences: (AirspaceHub, UnitSystem) -> Unit,
    onOpenAddLog: () -> Unit,
    onDismissAddLog: () -> Unit,
    onSubmitSpotterLog: (String, String, String, String) -> Unit,
    onDeleteSpotterLog: (String) -> Unit,
    onSelectAirportFilter: (String?) -> Unit = {},
    onLoadMoreLogs: () -> Unit = {},
    onClearLoadedLogs: () -> Unit = {},
    hardwareReadyCount: Int = 0,
    hardwareTotalCount: Int = 0,
    onOpenDevicePermissions: () -> Unit = {}
) {
    val successState = dataState as? ProfileDataState.Success
    val profile = successState?.profile
    val logs = successState?.spotterLogs.orEmpty()
    val airportFilter = successState?.airportFilter
    val hasMoreLogs = successState?.hasMoreLogs == true
    val isLoadingMoreLogs = successState?.isLoadingMoreLogs == true
    val isClearingLogs = successState?.isClearingLogs == true
    val totalLogCount = successState?.totalLogCount ?: logs.size

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (dataState is ProfileDataState.Loading) {
                item(key = "sync_loading") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = stringResource(R.string.profile_syncing),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            if (dataState is ProfileDataState.Error) {
                item(key = "sync_error") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = dataState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        )
                    }
                }
            }

            if (isOwner) {
                item(key = "owner_console_entry") {
                    Card(
                        onClick = onOpenOwnerConsole,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_owner_console_button"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = AmberAltitude.copy(alpha = 0.14f)
                        ),
                        border = BorderStroke(1.2.dp, AmberAltitude.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = AmberAltitude,
                                modifier = Modifier.size(30.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.owner_verified_badge),
                                    style = TelemetryMonoSmall,
                                    color = AmberAltitude,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.owner_open_console_button),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AmberAltitude
                            )
                        }
                    }
                }
            }

            if (policy.showProPlanEntry) {
                item(key = "profile_pro_plan_entry") {
                    ProPlanSummaryEntryCard(
                        policy = policy,
                        onClick = onOpenProPlan,
                        testTag = "profile_pro_plan_card"
                    )
                }
            }

            item(key = "profile_device_permissions_entry") {
                ProfileDevicePermissionsEntryCard(
                    hardwareReadyCount = hardwareReadyCount,
                    hardwareTotalCount = hardwareTotalCount,
                    onClick = onOpenDevicePermissions
                )
            }

            // Identity Card
            item(key = "identity_card") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ProfileAvatarBadge(
                                photoUrl = authUser.photoUrl?.toString(),
                                displayName = profile?.displayName ?: editorState.displayName
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = SkyCyan.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = profile?.callsign?.ifBlank { editorState.callsign }
                                                ?: editorState.callsign,
                                            style = TelemetryMonoSmall,
                                            color = SkyCyan,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = EmeraldAirborne.copy(alpha = 0.14f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CloudDone,
                                                contentDescription = null,
                                                tint = EmeraldAirborne,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.profile_cloud_synced),
                                                style = TelemetryMonoSmall,
                                                color = EmeraldAirborne
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = profile?.displayName?.ifBlank { authUser.displayName ?: "Aviator" }
                                        ?: (authUser.displayName ?: "Aviator"),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                authUser.email?.takeIf { it.isNotBlank() }?.let { email ->
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Metadata Pills (Role, Home Airport, Preferred Hub)
                        val activeRole = profile?.parsedRole ?: editorState.role
                        val activeHomeAirport = profile?.homeAirport ?: editorState.homeAirport
                        val activeHub = profile?.parsedHub ?: AirspaceHub.entries.firstOrNull {
                            it.id == editorState.preferredHubId
                        } ?: AirspaceHub.GLOBAL
                        val activeUnits = profile?.parsedUnitSystem ?: editorState.preferredUnitSystem

                        val activeUsername = profile?.username.orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (activeUsername.isNotBlank()) {
                                MetadataPill(
                                    icon = Icons.Default.Person,
                                    text = "@$activeUsername",
                                    tint = SkyCyan
                                )
                            }
                            MetadataPill(
                                icon = Icons.Default.Badge,
                                text = stringResource(roleLabelRes(activeRole)),
                                tint = SkyCyan
                            )
                            if (activeHomeAirport.isNotBlank()) {
                                MetadataPill(
                                    icon = Icons.Default.LocationOn,
                                    text = activeHomeAirport,
                                    tint = EmeraldAirborne
                                )
                            }
                            MetadataPill(
                                icon = Icons.Default.Radar,
                                text = stringResource(hubLabelRes(activeHub)),
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }

                        val activeBio = profile?.bio ?: editorState.bio
                        if (activeBio.isNotBlank() && !editorState.isEditing) {
                            Text(
                                text = activeBio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (editorState.statusMessage == "saved") {
                            Text(
                                text = stringResource(R.string.profile_saved_banner),
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldAirborne
                            )
                        }

                        if (!editorState.isEditing) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onStartEditing(profile) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("profile_edit_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.profile_edit_action))
                                }

                                FilledTonalButton(
                                    onClick = { onApplyRadarPreferences(activeHub, activeUnits) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("profile_apply_radar_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Radar,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.profile_apply_radar),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val shareDisplayName = profile?.displayName?.ifBlank {
                                authUser.displayName ?: "Aviator"
                            } ?: (authUser.displayName ?: "Aviator")
                            val shareCallsign = profile?.callsign?.ifBlank { editorState.callsign }
                                ?: editorState.callsign
                            val shareRoleLabel = stringResource(roleLabelRes(activeRole))
                            val shareSectorLabel = stringResource(hubLabelRes(activeHub))
                            val publicShareInfo = remember(
                                shareDisplayName,
                                activeUsername,
                                shareCallsign,
                                shareRoleLabel,
                                activeHomeAirport,
                                shareSectorLabel
                            ) {
                                ProfileShareHelper.PublicProfileShareInfo(
                                    displayName = shareDisplayName,
                                    username = activeUsername,
                                    callsign = shareCallsign,
                                    roleLabel = shareRoleLabel,
                                    homeAirport = activeHomeAirport,
                                    preferredSectorLabel = shareSectorLabel
                                )
                            }

                            SiteAndProfileShareBar(
                                isAuthenticated = true,
                                publicShareInfo = publicShareInfo
                            )

                            OutlinedButton(
                                onClick = onSignOutClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_card_logout_button"),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.logout_button_label),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // Inline Profile Editor
            if (editorState.isEditing) {
                item(key = "profile_editor") {
                    ProfileEditorCard(
                        editorState = editorState,
                        onDisplayNameChange = onDisplayNameChange,
                        onCallsignChange = onCallsignChange,
                        onHomeAirportChange = onHomeAirportChange,
                        onBioChange = onBioChange,
                        onRoleChange = onRoleChange,
                        onPreferredHubChange = onPreferredHubChange,
                        onPreferredUnitsChange = onPreferredUnitsChange,
                        onSaveProfile = onSaveProfile,
                        onCancel = { onCancelEditing(profile) }
                    )
                }
            }

            // Spotter Logbook Header
            item(key = "spotter_logs_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.profile_logs_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (totalLogCount > 0) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = SkyCyan.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = totalLogCount.toString(),
                                        style = TelemetryMonoSmall,
                                        color = SkyCyan,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (logs.isNotEmpty()) {
                                TextButton(
                                    onClick = onClearLoadedLogs,
                                    enabled = !isClearingLogs,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("clear_spotter_logs_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.profile_logs_clear),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = onOpenAddLog,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("add_spotter_log_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.profile_logs_add))
                            }
                        }
                    }

                    val homeAirportFilter = profile?.homeAirport?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
                    val logAirports = buildList {
                        if (homeAirportFilter != null) add(homeAirportFilter)
                        logs.forEach { entry ->
                            val icao = entry.airportIcao.trim().uppercase()
                            if (icao.isNotEmpty() && !contains(icao)) add(icao)
                        }
                        if (!airportFilter.isNullOrBlank() && !contains(airportFilter)) {
                            add(airportFilter)
                        }
                    }
                    if (logAirports.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = airportFilter == null,
                                onClick = { onSelectAirportFilter(null) },
                                label = { Text(stringResource(R.string.profile_logs_filter_all)) },
                                modifier = Modifier.testTag("spotter_filter_all")
                            )
                            logAirports.forEach { icao ->
                                FilterChip(
                                    selected = airportFilter == icao,
                                    onClick = {
                                        onSelectAirportFilter(if (airportFilter == icao) null else icao)
                                    },
                                    label = { Text(icao) },
                                    modifier = Modifier.testTag("spotter_filter_$icao")
                                )
                            }
                        }
                    }
                }
            }

            if (logs.isEmpty()) {
                item(key = "spotter_logs_empty") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FlightTakeoff,
                                contentDescription = null,
                                tint = SkyCyan,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = stringResource(R.string.profile_logs_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(items = logs, key = { it.id.ifBlank { it.callsign + it.createdAt?.seconds } }) { entry ->
                    SpotterLogEntryCard(
                        entry = entry,
                        onDelete = { onDeleteSpotterLog(entry.id) }
                    )
                }

                if (hasMoreLogs) {
                    item(key = "spotter_logs_load_more") {
                        OutlinedButton(
                            onClick = onLoadMoreLogs,
                            enabled = !isLoadingMoreLogs,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("load_more_spotter_logs_button")
                        ) {
                            if (isLoadingMoreLogs) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(stringResource(R.string.profile_logs_load_more))
                        }
                    }
                }
            }
        }
    }

    if (editorState.showAddLogDialog) {
        AddSpotterLogDialog(
            defaultAirport = editorState.homeAirport,
            isSubmitting = editorState.isSubmittingLog,
            errorMessage = editorState.errorMessage,
            onDismiss = onDismissAddLog,
            onConfirm = onSubmitSpotterLog
        )
    }
}

@Composable
private fun ProfileEditorCard(
    editorState: ProfileEditorUiState,
    onDisplayNameChange: (String) -> Unit,
    onCallsignChange: (String) -> Unit,
    onHomeAirportChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onRoleChange: (AviationRole) -> Unit,
    onPreferredHubChange: (AirspaceHub) -> Unit,
    onPreferredUnitsChange: (UnitSystem) -> Unit,
    onSaveProfile: () -> Unit,
    onCancel: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        ),
        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = editorState.displayName,
                onValueChange = onDisplayNameChange,
                label = { Text(stringResource(R.string.profile_field_display_name)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_input_display_name")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = editorState.callsign,
                    onValueChange = onCallsignChange,
                    label = { Text(stringResource(R.string.profile_field_callsign)) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("profile_input_callsign")
                )
                OutlinedTextField(
                    value = editorState.homeAirport,
                    onValueChange = onHomeAirportChange,
                    label = { Text(stringResource(R.string.profile_field_home_airport)) },
                    placeholder = { Text("LFPG") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_input_home_airport")
                )
            }

            OutlinedTextField(
                value = editorState.bio,
                onValueChange = onBioChange,
                label = { Text(stringResource(R.string.profile_field_bio)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_input_bio")
            )

            Text(
                text = stringResource(R.string.profile_field_role),
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AviationRole.entries.forEach { role ->
                    FilterChip(
                        selected = editorState.role == role,
                        onClick = { onRoleChange(role) },
                        label = { Text(stringResource(roleLabelRes(role))) }
                    )
                }
            }

            Text(
                text = stringResource(R.string.profile_field_hub),
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AirspaceHub.entries.forEach { hub ->
                    FilterChip(
                        selected = editorState.preferredHubId == hub.id,
                        onClick = { onPreferredHubChange(hub) },
                        label = { Text(stringResource(hubLabelRes(hub))) }
                    )
                }
            }

            Text(
                text = stringResource(R.string.profile_field_units),
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = editorState.preferredUnitSystem == UnitSystem.AVIATION,
                    onClick = { onPreferredUnitsChange(UnitSystem.AVIATION) },
                    modifier = Modifier.weight(1f),
                    label = { Text("kt / ft / fpm") }
                )
                FilterChip(
                    selected = editorState.preferredUnitSystem == UnitSystem.METRIC,
                    onClick = { onPreferredUnitsChange(UnitSystem.METRIC) },
                    modifier = Modifier.weight(1f),
                    label = { Text("km/h / m / m/s") }
                )
            }

            if (!editorState.errorMessage.isNullOrBlank()) {
                Text(
                    text = editorState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    enabled = !editorState.isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.profile_cancel_action))
                }
                Button(
                    onClick = onSaveProfile,
                    enabled = !editorState.isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("profile_save_button")
                ) {
                    if (editorState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(stringResource(R.string.profile_save_action))
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotterLogEntryCard(
    entry: SpotterLogEntry,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.callsign,
                        style = TelemetryMonoMedium,
                        color = SkyCyan,
                        fontWeight = FontWeight.Bold
                    )
                    if (entry.aircraftType.isNotBlank()) {
                        Text(
                            text = entry.aircraftType,
                            style = TelemetryMonoSmall,
                            color = EmeraldAirborne
                        )
                    }
                    if (entry.airportIcao.isNotBlank()) {
                        Text(
                            text = "@ ${entry.airportIcao}",
                            style = TelemetryMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (entry.notes.isNotBlank()) {
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                entry.createdAt?.let { ts ->
                    val formatted = remember(ts.seconds) {
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                            .format(Date(ts.seconds * 1000L))
                    }
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("delete_log_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.profile_log_delete_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AddSpotterLogDialog(
    defaultAirport: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String) -> Unit
) {
    var callsign by remember { mutableStateOf("") }
    var aircraftType by remember { mutableStateOf("") }
    var airportIcao by remember { mutableStateOf(defaultAirport) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_log_dialog_title)) },
        text = {
            ProvideSafeTextToolbar {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = callsign,
                    onValueChange = {
                        callsign = it.uppercase().take(ProfileBounds.MAX_LOG_CALLSIGN)
                    },
                    label = { Text(stringResource(R.string.profile_log_callsign)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("log_input_callsign")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = aircraftType,
                        onValueChange = {
                            aircraftType = it.uppercase().take(ProfileBounds.MAX_LOG_AIRCRAFT_TYPE)
                        },
                        label = { Text(stringResource(R.string.profile_log_aircraft_type)) },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = airportIcao,
                        onValueChange = {
                            airportIcao = it.uppercase().take(ProfileBounds.MAX_HOME_AIRPORT)
                        },
                        label = { Text(stringResource(R.string.profile_log_airport)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(ProfileBounds.MAX_LOG_NOTES) },
                    label = { Text(stringResource(R.string.profile_log_notes)) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(callsign, aircraftType, airportIcao, notes) },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("log_dialog_save_button")
            ) {
                Text(stringResource(R.string.profile_log_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(stringResource(R.string.profile_cancel_action))
            }
        }
    )
}

@Composable
private fun ProfileAvatarBadge(
    photoUrl: String?,
    displayName: String
) {
    Surface(
        modifier = Modifier.size(62.dp),
        shape = CircleShape,
        color = SkyCyan.copy(alpha = 0.16f),
        border = BorderStroke(1.5.dp, SkyCyan.copy(alpha = 0.65f))
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = displayName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = displayName,
                    tint = SkyCyan,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

@Composable
private fun MetadataPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ProfileDevicePermissionsEntryCard(
    hardwareReadyCount: Int,
    hardwareTotalCount: Int,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_device_permissions_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
        ),
        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PermDeviceInformation,
                contentDescription = null,
                tint = SkyCyan,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.device_permissions_entry_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (hardwareTotalCount > 0) {
                        stringResource(
                            R.string.device_permissions_summary_count,
                            hardwareReadyCount,
                            hardwareTotalCount
                        )
                    } else {
                        stringResource(R.string.device_permissions_entry_subtitle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = SkyCyan
            )
        }
    }
}

private fun roleLabelRes(role: AviationRole): Int = when (role) {
    AviationRole.SPOTTER -> R.string.profile_role_spotter
    AviationRole.STUDENT_PILOT -> R.string.profile_role_student_pilot
    AviationRole.COMMERCIAL_PILOT -> R.string.profile_role_commercial_pilot
    AviationRole.ATC_CONTROLLER -> R.string.profile_role_atc
    AviationRole.DISPATCHER -> R.string.profile_role_dispatcher
}

@Composable
private fun ProfileSiteAndShareCard(
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_site_and_share_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
        ),
        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = SkyCyan.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = SkyCyan
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.profile_site_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.profile_site_section_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SiteAndProfileShareBar(
                isAuthenticated = false,
                publicShareInfo = null
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SiteAndProfileShareBar(
    isAuthenticated: Boolean,
    publicShareInfo: ProfileShareHelper.PublicProfileShareInfo?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isFrench = remember {
        Locale.getDefault().language.equals("fr", ignoreCase = true)
    }
    var feedbackRes by remember { mutableStateOf<Int?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    val shareTitle = stringResource(
        if (isAuthenticated && publicShareInfo != null) {
            R.string.profile_share_chooser_title
        } else {
            R.string.profile_share_site_chooser_title
        }
    )
    val shareSubject = remember(isAuthenticated, publicShareInfo, isFrench) {
        if (isAuthenticated && publicShareInfo != null) {
            ProfileShareHelper.buildProfileShareSubject(publicShareInfo, isFrench)
        } else {
            ProfileShareHelper.buildSiteShareSubject(isFrench)
        }
    }
    val shareBody = remember(isAuthenticated, publicShareInfo, isFrench) {
        if (isAuthenticated && publicShareInfo != null) {
            ProfileShareHelper.buildProfileShareText(publicShareInfo, isFrench)
        } else {
            ProfileShareHelper.buildSiteShareText(isFrench)
        }
    }
    val siteUrl = remember(publicShareInfo) {
        ProfileShareHelper.resolveOfficialSiteUrl(publicShareInfo?.siteUrl)
    }

    fun performCopyLink() {
        val copied = ProfileShareHelper.copyOfficialSiteLink(context = context, siteUrl = siteUrl)
        if (copied) {
            feedbackRes = R.string.profile_link_copied
            feedbackIsError = false
            Toast.makeText(
                context,
                context.getString(R.string.profile_link_copied),
                Toast.LENGTH_SHORT
            ).show()
        } else {
            feedbackRes = R.string.profile_external_open_unavailable
            feedbackIsError = true
        }
    }

    fun performCopyMessage() {
        val copied = ProfileShareHelper.copyText(
            context = context,
            label = shareSubject,
            text = shareBody
        )
        if (copied) {
            feedbackRes = R.string.profile_message_copied
            feedbackIsError = false
            Toast.makeText(
                context,
                context.getString(R.string.profile_message_copied),
                Toast.LENGTH_SHORT
            ).show()
        } else {
            feedbackRes = R.string.profile_external_open_unavailable
            feedbackIsError = true
        }
    }

    fun performOpenSite() {
        when (ProfileShareHelper.openOfficialSiteWithOutcome(context = context, siteUrl = siteUrl)) {
            ProfileShareHelper.ShareLaunchOutcome.LAUNCHED_EXTERNAL -> {
                feedbackRes = null
            }
            ProfileShareHelper.ShareLaunchOutcome.COPIED_FALLBACK -> {
                feedbackRes = R.string.profile_browser_unavailable_copied
                feedbackIsError = false
                Toast.makeText(
                    context,
                    context.getString(R.string.profile_browser_unavailable_copied),
                    Toast.LENGTH_SHORT
                ).show()
            }
            ProfileShareHelper.ShareLaunchOutcome.FAILED -> {
                feedbackRes = R.string.profile_external_open_unavailable
                feedbackIsError = true
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.32f)),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(onClick = ::performCopyLink)
                .testTag("profile_site_url_box")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = siteUrl,
                    style = TelemetryMonoSmall,
                    color = SkyCyan,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = ::performCopyLink,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("profile_copy_site_link_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.profile_copy_short),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = { showShareSheet = true },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag(if (isAuthenticated) "profile_share_button" else "profile_share_site_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (isAuthenticated) R.string.profile_share_action else R.string.profile_share_site_action
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            OutlinedButton(
                onClick = ::performOpenSite,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.55f)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("profile_open_site_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = SkyCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.profile_open_site_action),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        feedbackRes?.let { messageRes ->
            Text(
                text = stringResource(messageRes),
                style = MaterialTheme.typography.labelLarge,
                color = if (feedbackIsError) MaterialTheme.colorScheme.error else EmeraldAirborne,
                modifier = Modifier.testTag("profile_share_feedback_banner")
            )
        }
    }

    if (showShareSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showShareSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.testTag("profile_share_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = shareTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showShareSheet = false },
                        modifier = Modifier.testTag("profile_share_sheet_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.profile_close_sheet)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.profile_share_preview_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SelectionContainer {
                        Text(
                            text = shareBody,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .padding(14.dp)
                                .testTag("profile_share_sheet_preview")
                        )
                    }
                }

                feedbackRes?.let { messageRes ->
                    Text(
                        text = stringResource(messageRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (feedbackIsError) MaterialTheme.colorScheme.error else EmeraldAirborne,
                        modifier = Modifier.testTag("profile_sheet_feedback_banner")
                    )
                }

                Button(
                    onClick = ::performCopyLink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_sheet_copy_link_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.profile_copy_site_link))
                }

                FilledTonalButton(
                    onClick = ::performCopyMessage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_sheet_copy_message_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.profile_copy_message_action))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val outcome = ProfileShareHelper.launchSystemShare(
                                context = context,
                                subject = shareSubject,
                                shareText = shareBody,
                                chooserTitle = shareTitle
                            )
                            when (outcome) {
                                ProfileShareHelper.ShareLaunchOutcome.LAUNCHED_EXTERNAL -> {
                                    feedbackRes = null
                                }
                                ProfileShareHelper.ShareLaunchOutcome.COPIED_FALLBACK -> {
                                    feedbackRes = R.string.profile_share_no_app_copied
                                    feedbackIsError = false
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.profile_share_no_app_copied),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                ProfileShareHelper.ShareLaunchOutcome.FAILED -> {
                                    feedbackRes = R.string.profile_external_open_unavailable
                                    feedbackIsError = true
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("profile_sheet_system_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.profile_share_via_app),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    OutlinedButton(
                        onClick = ::performOpenSite,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("profile_sheet_open_site_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = SkyCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.profile_open_site_action),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
