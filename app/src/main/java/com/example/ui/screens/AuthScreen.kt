package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AuthSessionState
import com.example.data.model.CountryDialCode
import com.example.data.model.InternationalDialCodes
import com.example.data.model.RegistrationFieldError
import com.example.ui.AuthUiState
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.TelemetryMonoMedium
import com.example.ui.theme.TelemetryMonoSmall
import java.util.Locale

@Composable
fun AuthGateScreen(
    sessionState: AuthSessionState,
    uiState: AuthUiState,
    onGoogleSignInClick: (Context) -> Unit,
    onResendVerificationEmail: () -> Unit,
    onCheckVerificationStatus: () -> Unit,
    onSignOutClick: () -> Unit,
    onDismissDeniedNotice: () -> Unit,
    onSetShowTermsDialog: (Boolean) -> Unit,
    onOnboardingFullNameChange: (String) -> Unit = {},
    onOnboardingUsernameChange: (String) -> Unit = {},
    onOnboardingCountryChange: (CountryDialCode) -> Unit = {},
    onOnboardingPhoneChange: (String) -> Unit = {},
    onOnboardingAcceptedTermsChange: (Boolean) -> Unit = {},
    onSubmitOnboarding: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (sessionState is AuthSessionState.Initializing) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("auth_loading_screen"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF080E1A),
                    border = BorderStroke(1.5.dp, SkyCyan.copy(alpha = 0.65f)),
                    modifier = Modifier.size(76.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_global_flight_logo_1797548278947),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
                CircularProgressIndicator(color = SkyCyan)
                Text(
                    text = stringResource(R.string.auth_loading_session),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var showOnboardingCountryPicker by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF070B14),
                        Color(0xFF0A1324),
                        Color(0xFF070B14)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("auth_gate_root"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .testTag("auth_gate_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "auth_hero_header") {
                AuthBrandHeader()
            }

            if (sessionState is AuthSessionState.Unauthenticated && sessionState.wasSessionExpired) {
                item(key = "session_expired_banner") {
                    AuthNoticeBanner(
                        text = stringResource(R.string.auth_session_expired_notice),
                        accent = AmberAltitude,
                        testTag = "auth_session_expired_banner"
                    )
                }
            }

            if (!uiState.deniedRouteNotice.isNullOrBlank()) {
                item(key = "route_denied_banner") {
                    AuthNoticeBanner(
                        text = stringResource(
                            R.string.auth_route_denied_notice,
                            uiState.deniedRouteNotice
                        ),
                        accent = SquawkRed,
                        testTag = "auth_route_denied_banner",
                        onDismiss = onDismissDeniedNotice
                    )
                }
            }

            if (!uiState.statusMessage.isNullOrBlank()) {
                item(key = "auth_status_banner") {
                    AuthNoticeBanner(
                        text = uiState.statusMessage,
                        accent = EmeraldAirborne,
                        testTag = "auth_status_banner"
                    )
                }
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                item(key = "auth_error_banner") {
                    AuthNoticeBanner(
                        text = uiState.errorMessage,
                        accent = SquawkRed,
                        testTag = "auth_error_banner"
                    )
                }
            }

            when (sessionState) {
                is AuthSessionState.VerificationRequired -> {
                    item(key = "verification_gate_card") {
                        VerificationRequiredCard(
                            session = sessionState,
                            uiState = uiState,
                            onResendVerificationEmail = onResendVerificationEmail,
                            onCheckVerificationStatus = onCheckVerificationStatus,
                            onSignOutClick = onSignOutClick
                        )
                    }
                }
                is AuthSessionState.OnboardingRequired -> {
                    item(key = "aviator_onboarding_card") {
                        AviatorOnboardingCard(
                            session = sessionState,
                            uiState = uiState,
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
                    item(key = "primary_google_signin_card") {
                        PrimaryGoogleSignInCard(
                            isLoading = uiState.isSubmitting,
                            onGoogleSignInClick = onGoogleSignInClick
                        )
                    }
                    item(key = "onboarding_steps_card") {
                        ProtectedOnboardingSummaryCard()
                    }
                }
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

    if (uiState.showTermsDialog) {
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
private fun AuthBrandHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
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
                        colors = listOf(Color(0x55070B14), Color(0xEC070B14))
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF080E1A),
                    border = BorderStroke(1.2.dp, SkyCyan.copy(alpha = 0.7f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_global_flight_logo_1797548278947),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
                Text(
                    text = stringResource(R.string.auth_brand_kicker),
                    style = TelemetryMonoSmall,
                    color = SkyCyan,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.auth_brand_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD0DCEB),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun AuthNoticeBanner(
    text: String,
    accent: Color,
    testTag: String,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onDismiss != null) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.auth_terms_close))
                }
            }
        }
    }
}

@Composable
private fun PrimaryGoogleSignInCard(
    isLoading: Boolean,
    onGoogleSignInClick: (Context) -> Unit
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("primary_google_signin_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = SkyCyan.copy(alpha = 0.08f)
        ),
        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EmeraldAirborne,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.auth_primary_google_kicker),
                    style = TelemetryMonoSmall,
                    color = EmeraldAirborne,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = stringResource(R.string.auth_primary_google_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.auth_primary_google_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            GoogleSignInButton(
                onClick = { onGoogleSignInClick(context) },
                isLoading = isLoading
            )
        }
    }
}

@Composable
private fun ProtectedOnboardingSummaryCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("protected_onboarding_summary_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = SkyCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.auth_gate_security_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            OnboardingStepRow(stringResource(R.string.auth_gate_step_1))
            OnboardingStepRow(stringResource(R.string.auth_gate_step_2))
            OnboardingStepRow(stringResource(R.string.auth_gate_step_3))
            Text(
                text = stringResource(R.string.auth_provider_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OnboardingStepRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.VerifiedUser,
            contentDescription = null,
            tint = EmeraldAirborne,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun AviatorOnboardingCard(
    session: AuthSessionState.OnboardingRequired,
    uiState: AuthUiState,
    onFullNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onOpenCountryPicker: () -> Unit,
    onPhoneChange: (String) -> Unit,
    onAcceptedTermsChange: (Boolean) -> Unit,
    onOpenTermsModal: () -> Unit,
    onSubmitOnboarding: () -> Unit,
    onSignOutClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("aviator_onboarding_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ),
        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.5f))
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
                    color = EmeraldAirborne.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = null,
                            tint = EmeraldAirborne
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.auth_onboarding_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.auth_onboarding_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!session.user.email.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = EmeraldAirborne.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, EmeraldAirborne.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = session.user.email.orEmpty(),
                            style = TelemetryMonoMedium,
                            color = SkyCyan,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.auth_onboarding_verified_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldAirborne,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            OutlinedTextField(
                value = uiState.onboardingFullName,
                onValueChange = onFullNameChange,
                label = { Text(stringResource(R.string.auth_field_full_name)) },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                isError = RegistrationFieldError.FULL_NAME_INVALID in uiState.onboardingFieldErrors,
                supportingText = if (RegistrationFieldError.FULL_NAME_INVALID in uiState.onboardingFieldErrors) {
                    { Text(stringResource(R.string.auth_err_full_name)) }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_full_name_input")
            )

            OutlinedTextField(
                value = uiState.onboardingUsername,
                onValueChange = onUsernameChange,
                label = { Text(stringResource(R.string.auth_field_username)) },
                leadingIcon = { Icon(Icons.Default.AlternateEmail, contentDescription = null) },
                isError = RegistrationFieldError.USERNAME_INVALID in uiState.onboardingFieldErrors,
                supportingText = if (RegistrationFieldError.USERNAME_INVALID in uiState.onboardingFieldErrors) {
                    { Text(stringResource(R.string.auth_err_username)) }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_username_input")
            )

            PhoneInputRow(
                country = uiState.onboardingCountry,
                phoneLocal = uiState.onboardingPhoneLocal,
                isError = RegistrationFieldError.PHONE_INVALID in uiState.onboardingFieldErrors,
                errorText = if (RegistrationFieldError.PHONE_INVALID in uiState.onboardingFieldErrors) {
                    stringResource(R.string.auth_err_phone)
                } else null,
                onOpenCountryPicker = onOpenCountryPicker,
                onPhoneChange = onPhoneChange,
                countryTestTag = "onboarding_country_picker_button",
                phoneTestTag = "onboarding_phone_input"
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = uiState.onboardingAcceptedTerms,
                        onCheckedChange = onAcceptedTermsChange,
                        modifier = Modifier.testTag("onboarding_terms_checkbox")
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenTermsModal)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.auth_terms_accept_prefix),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.auth_terms_link_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = SkyCyan,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline
                        )
                    }
                }
                if (RegistrationFieldError.TERMS_REQUIRED in uiState.onboardingFieldErrors) {
                    Text(
                        text = stringResource(R.string.auth_err_terms),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }

            Button(
                onClick = onSubmitOnboarding,
                enabled = !uiState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("onboarding_submit_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SkyCyan,
                    contentColor = Color(0xFF04111E)
                )
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF04111E)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = stringResource(R.string.auth_onboarding_submit_cta),
                    fontWeight = FontWeight.Bold
                )
            }

            TextButton(
                onClick = onSignOutClick,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = 48.dp)
                    .testTag("onboarding_logout_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.auth_switch_account))
            }
        }
    }
}

@Composable
internal fun VerificationRequiredCard(
    session: AuthSessionState.VerificationRequired,
    uiState: AuthUiState,
    onResendVerificationEmail: () -> Unit,
    onCheckVerificationStatus: () -> Unit,
    onSignOutClick: () -> Unit
) {
    val emailAddress = session.user.email.orEmpty()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("verification_required_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
        ),
        border = BorderStroke(1.dp, AmberAltitude.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = AmberAltitude.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.MarkEmailRead,
                            contentDescription = null,
                            tint = AmberAltitude
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.auth_verify_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.auth_verify_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.auth_verify_email_card_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (emailAddress.isNotBlank()) {
                                Text(
                                    text = emailAddress,
                                    style = TelemetryMonoMedium,
                                    color = SkyCyan
                                )
                            }
                        }
                        VerificationStatusPill(verified = session.emailVerified)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onResendVerificationEmail,
                            enabled = !uiState.isSubmitting && uiState.emailResendCooldownSec == 0,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("verify_resend_email_button")
                        ) {
                            Text(
                                text = if (uiState.emailResendCooldownSec > 0) {
                                    stringResource(
                                        R.string.auth_verify_resend_cooldown,
                                        uiState.emailResendCooldownSec
                                    )
                                } else {
                                    stringResource(R.string.auth_verify_resend_email)
                                }
                            )
                        }

                        Button(
                            onClick = onCheckVerificationStatus,
                            enabled = !uiState.isSubmitting,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("verify_check_status_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldAirborne,
                                contentColor = Color(0xFF04111E)
                            )
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.auth_verify_check_status),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            TextButton(
                onClick = onSignOutClick,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = 48.dp)
                    .testTag("verify_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.auth_switch_account))
            }
        }
    }
}

@Composable
private fun VerificationStatusPill(verified: Boolean) {
    val tint = if (verified) EmeraldAirborne else AmberAltitude
    Surface(
        shape = MaterialTheme.shapes.small,
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Text(
            text = stringResource(
                if (verified) R.string.auth_verify_status_verified else R.string.auth_verify_status_pending
            ),
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PhoneInputRow(
    country: CountryDialCode,
    phoneLocal: String,
    isError: Boolean,
    errorText: String? = null,
    onOpenCountryPicker: () -> Unit,
    onPhoneChange: (String) -> Unit,
    countryTestTag: String,
    phoneTestTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onOpenCountryPicker,
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .testTag(countryTestTag),
                shape = MaterialTheme.shapes.small
            ) {
                Text("${country.flagEmoji} ${country.dialCode}")
                Spacer(modifier = Modifier.width(2.dp))
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
            }

            OutlinedTextField(
                value = phoneLocal,
                onValueChange = onPhoneChange,
                label = { Text(stringResource(R.string.auth_field_phone)) },
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                isError = isError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag(phoneTestTag)
            )
        }
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

@Composable
internal fun CountryCodePickerDialog(
    onDismiss: () -> Unit,
    onSelect: (CountryDialCode) -> Unit
) {
    val isFrench = remember { Locale.getDefault().language == "fr" }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.auth_country_picker_title)) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(InternationalDialCodes.all, key = { "${it.isoCode}_${it.dialCode}" }) { country ->
                    Surface(
                        onClick = { onSelect(country) },
                        shape = MaterialTheme.shapes.small,
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${country.flagEmoji}  ${if (isFrench) country.nameFr else country.nameEn}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = country.dialCode,
                                style = TelemetryMonoMedium,
                                color = SkyCyan
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.auth_terms_close))
            }
        }
    )
}
