package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.DataStoreAuthSessionStore
import com.example.data.model.AuthScreenDestination
import com.example.data.model.AuthSessionState
import com.example.data.model.AuthValidationRules
import com.example.data.model.AviatorOnboardingInput
import com.example.data.model.CountryDialCode
import com.example.data.model.InternationalDialCodes
import com.example.data.model.RegistrationFieldError
import com.example.data.repository.AuthRepository
import com.example.data.repository.DuplicateUsernameException
import com.example.data.repository.SessionValidationResult
import com.example.ui.auth.GoogleCredentialUnsupportedException
import com.example.ui.auth.GoogleSignInConfigException
import com.example.ui.auth.NoGoogleCredentialAvailableException
import com.example.ui.auth.SignInCancelledException
import com.example.ui.auth.observeAuthUser
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AuthUiState(
    val activeDestination: AuthScreenDestination = AuthScreenDestination.LOGIN,
    val onboardingFullName: String = "",
    val onboardingUsername: String = "",
    val onboardingCountry: CountryDialCode = InternationalDialCodes.defaultCountry,
    val onboardingPhoneLocal: String = "",
    val onboardingAcceptedTerms: Boolean = false,
    val onboardingFieldErrors: Set<RegistrationFieldError> = emptySet(),
    val showTermsDialog: Boolean = false,
    val isSubmitting: Boolean = false,
    val emailResendCooldownSec: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val deniedRouteNotice: String? = null
)

class AuthViewModel(
    private val appContext: Context,
    private val repositoryProvider: suspend () -> AuthRepository,
    private val authProvider: suspend () -> FirebaseAuth
) : ViewModel() {

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Initializing)
    val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var resolvedRepo: AuthRepository? = null

    init {
        viewModelScope.launch {
            val auth = withContext(Dispatchers.IO) { authProvider() }
            val repo = withContext(Dispatchers.IO) { repositoryProvider() }
            resolvedRepo = repo
            revalidateSessionInternal(repo)
            observeAuthUser(auth).collect { firebaseUser ->
                if (firebaseUser == null) {
                    val wasExpired = (_sessionState.value as? AuthSessionState.Unauthenticated)?.wasSessionExpired ?: false
                    val existingNotice = (_sessionState.value as? AuthSessionState.Unauthenticated)?.noticeMessage
                    _sessionState.value = AuthSessionState.Unauthenticated(
                        noticeMessage = existingNotice,
                        wasSessionExpired = wasExpired
                    )
                } else {
                    revalidateSessionInternal(repo)
                }
            }
        }
    }

    fun revalidateSessionOnResume() {
        val repo = resolvedRepo ?: return
        viewModelScope.launch {
            revalidateSessionInternal(repo)
        }
    }

    private suspend fun revalidateSessionInternal(repo: AuthRepository) {
        when (val result = repo.validateCurrentSession()) {
            SessionValidationResult.NoUser -> {
                _sessionState.value = AuthSessionState.Unauthenticated()
            }
            SessionValidationResult.ExpiredOrRevoked -> {
                _sessionState.value = AuthSessionState.Unauthenticated(
                    wasSessionExpired = true
                )
                _uiState.update {
                    it.copy(
                        activeDestination = AuthScreenDestination.LOGIN,
                        errorMessage = null,
                        statusMessage = null
                    )
                }
            }
            is SessionValidationResult.NeedsVerification -> {
                _sessionState.value = AuthSessionState.VerificationRequired(
                    user = result.user,
                    emailVerified = result.user.isEmailVerified,
                    phoneVerified = !result.user.phoneNumber.isNullOrBlank(),
                    pendingPhoneNumber = result.user.phoneNumber
                )
                _uiState.update { it.copy(activeDestination = AuthScreenDestination.VERIFICATION) }
            }
            is SessionValidationResult.NeedsOnboarding -> {
                _sessionState.value = AuthSessionState.OnboardingRequired(
                    user = result.user,
                    existingProfile = result.existingProfile
                )
                _uiState.update { current ->
                    val prefilledName = current.onboardingFullName.ifBlank {
                        result.existingProfile?.displayName?.ifBlank { null }
                            ?: result.user.displayName.orEmpty()
                    }
                    val prefilledUsername = current.onboardingUsername.ifBlank {
                        result.existingProfile?.username.orEmpty()
                    }
                    current.copy(
                        activeDestination = AuthScreenDestination.ONBOARDING,
                        onboardingFullName = prefilledName,
                        onboardingUsername = prefilledUsername,
                        errorMessage = null
                    )
                }
            }
            is SessionValidationResult.Valid -> {
                _sessionState.value = AuthSessionState.Authenticated(
                    user = result.user,
                    sessionStartedAtEpochSec = result.sessionIssuedAtSec
                )
                _uiState.update { it.copy(deniedRouteNotice = null, errorMessage = null) }
            }
        }
    }

    fun recordDeniedProtectedRouteAttempt(route: String) {
        _uiState.update { it.copy(deniedRouteNotice = route) }
    }

    fun dismissDeniedNotice() {
        _uiState.update { it.copy(deniedRouteNotice = null) }
    }

    fun onOnboardingFullNameChange(value: String) {
        _uiState.update {
            it.copy(
                onboardingFullName = value.take(AuthValidationRules.MAX_FULL_NAME),
                onboardingFieldErrors = it.onboardingFieldErrors - RegistrationFieldError.FULL_NAME_INVALID,
                errorMessage = null
            )
        }
    }

    fun onOnboardingUsernameChange(value: String) {
        val cleaned = value.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }
            .take(AuthValidationRules.MAX_USERNAME)
        _uiState.update {
            it.copy(
                onboardingUsername = cleaned,
                onboardingFieldErrors = it.onboardingFieldErrors - RegistrationFieldError.USERNAME_INVALID,
                errorMessage = null
            )
        }
    }

    fun onOnboardingCountryChange(country: CountryDialCode) {
        _uiState.update {
            it.copy(
                onboardingCountry = country,
                onboardingFieldErrors = it.onboardingFieldErrors - RegistrationFieldError.PHONE_INVALID,
                errorMessage = null
            )
        }
    }

    fun onOnboardingPhoneChange(value: String) {
        _uiState.update {
            it.copy(
                onboardingPhoneLocal = value.filter { c -> c.isDigit() || c == ' ' },
                onboardingFieldErrors = it.onboardingFieldErrors - RegistrationFieldError.PHONE_INVALID,
                errorMessage = null
            )
        }
    }

    fun onOnboardingAcceptedTermsChange(accepted: Boolean) {
        _uiState.update {
            it.copy(
                onboardingAcceptedTerms = accepted,
                onboardingFieldErrors = it.onboardingFieldErrors - RegistrationFieldError.TERMS_REQUIRED,
                errorMessage = null
            )
        }
    }

    fun setShowTermsDialog(show: Boolean) {
        _uiState.update { it.copy(showTermsDialog = show) }
    }

    fun submitGoogleSignIn(uiContext: Context = appContext) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            val repo = resolvedRepo ?: repositoryProvider().also { resolvedRepo = it }
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val result = repo.signInWithGoogleCredential(uiContext)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isSubmitting = false) }
                    revalidateSessionInternal(repo)
                },
                onFailure = { err ->
                    val errorText = when (err) {
                        is SignInCancelledException -> null
                        is NoGoogleCredentialAvailableException ->
                            appContext.getString(com.example.R.string.auth_msg_google_no_credential)
                        is GoogleCredentialUnsupportedException ->
                            appContext.getString(com.example.R.string.auth_msg_google_unsupported)
                        is GoogleSignInConfigException ->
                            appContext.getString(com.example.R.string.auth_msg_google_config_missing)
                        is IllegalStateException ->
                            if (err.message?.contains("Activity context required", ignoreCase = true) == true) {
                                appContext.getString(com.example.R.string.auth_msg_google_activity_missing)
                            } else {
                                err.localizedMessage
                                    ?: appContext.getString(com.example.R.string.auth_msg_google_sign_in_failed)
                            }
                        else -> err.localizedMessage
                            ?: appContext.getString(com.example.R.string.auth_msg_google_sign_in_failed)
                    }
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = errorText
                        )
                    }
                }
            )
        }
    }

    fun submitOnboarding() {
        val current = _uiState.value
        val onboardingSession = _sessionState.value as? AuthSessionState.OnboardingRequired
        val input = AviatorOnboardingInput(
            fullName = current.onboardingFullName,
            username = current.onboardingUsername,
            dialCode = current.onboardingCountry.dialCode,
            localPhoneNumber = current.onboardingPhoneLocal,
            acceptedTermsAndPrivacy = current.onboardingAcceptedTerms
        )
        val fieldErrors = input.validate().toSet()
        if (fieldErrors.isNotEmpty()) {
            _uiState.update { it.copy(onboardingFieldErrors = fieldErrors) }
            return
        }

        viewModelScope.launch {
            val repo = resolvedRepo ?: repositoryProvider().also { resolvedRepo = it }
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    errorMessage = null,
                    statusMessage = null,
                    onboardingFieldErrors = emptySet()
                )
            }
            val result = repo.completeAviatorOnboarding(
                input = input,
                existingProfile = onboardingSession?.existingProfile
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            onboardingAcceptedTerms = false,
                            onboardingPhoneLocal = ""
                        )
                    }
                    revalidateSessionInternal(repo)
                },
                onFailure = { err ->
                    val message = when (err) {
                        is DuplicateUsernameException ->
                            appContext.getString(com.example.R.string.auth_msg_duplicate_username, err.username)
                        else -> err.localizedMessage
                            ?: appContext.getString(com.example.R.string.auth_msg_registration_failed)
                    }
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = message)
                    }
                }
            )
        }
    }

    fun resendVerificationEmail() {
        if (_uiState.value.emailResendCooldownSec > 0) return
        viewModelScope.launch {
            val repo = resolvedRepo ?: repositoryProvider().also { resolvedRepo = it }
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = repo.sendEmailVerification()
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            statusMessage = appContext.getString(com.example.R.string.auth_msg_verify_email_sent),
                            emailResendCooldownSec = 30
                        )
                    }
                    startEmailResendCooldown()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.localizedMessage
                                ?: appContext.getString(com.example.R.string.auth_msg_verify_email_failed)
                        )
                    }
                }
            )
        }
    }

    private fun startEmailResendCooldown() {
        viewModelScope.launch {
            while (_uiState.value.emailResendCooldownSec > 0) {
                delay(1000L)
                _uiState.update {
                    it.copy(emailResendCooldownSec = (it.emailResendCooldownSec - 1).coerceAtLeast(0))
                }
            }
        }
    }

    fun checkVerificationStatus() {
        viewModelScope.launch {
            val repo = resolvedRepo ?: repositoryProvider().also { resolvedRepo = it }
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = repo.refreshVerificationStatus()
            result.fold(
                onSuccess = { verified ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            statusMessage = if (verified) null
                            else appContext.getString(com.example.R.string.auth_msg_verify_pending)
                        )
                    }
                    if (verified) {
                        revalidateSessionInternal(repo)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.localizedMessage
                                ?: appContext.getString(com.example.R.string.auth_msg_verify_status_failed)
                        )
                    }
                }
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            val repo = resolvedRepo ?: repositoryProvider().also { resolvedRepo = it }
            repo.signOutCleanly()
            _uiState.value = AuthUiState(
                activeDestination = AuthScreenDestination.LOGIN
            )
            _sessionState.value = AuthSessionState.Unauthenticated()
        }
    }

    companion object {
        fun provideFactory(context: Context, databaseId: String): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return viewModelFactory {
                initializer {
                    val authProvider: suspend () -> FirebaseAuth = {
                        FirebaseAuth.getInstance()
                    }
                    val repoProvider: suspend () -> AuthRepository = {
                        AuthRepository(
                            context = appContext,
                            auth = FirebaseAuth.getInstance(),
                            firestore = FirebaseFirestore.getInstance(databaseId),
                            sessionStore = DataStoreAuthSessionStore(appContext)
                        )
                    }
                    AuthViewModel(
                        appContext = appContext,
                        repositoryProvider = repoProvider,
                        authProvider = authProvider
                    )
                }
            }
        }
    }
}
