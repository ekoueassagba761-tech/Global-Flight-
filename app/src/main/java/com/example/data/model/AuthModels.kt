package com.example.data.model

import android.content.Intent
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

data class CountryDialCode(
    val isoCode: String,
    val nameEn: String,
    val nameFr: String,
    val dialCode: String,
    val flagEmoji: String
)

object InternationalDialCodes {
    val all: List<CountryDialCode> = listOf(
        CountryDialCode("FR", "France", "France", "+33", "\uD83C\uDDEB\uD83C\uDDF7"),
        CountryDialCode("US", "United States", "États-Unis", "+1", "\uD83C\uDDFA\uD83C\uDDF8"),
        CountryDialCode("CA", "Canada", "Canada", "+1", "\uD83C\uDDE8\uD83C\uDDE6"),
        CountryDialCode("GB", "United Kingdom", "Royaume-Uni", "+44", "\uD83C\uDDEC\uD83C\uDDE7"),
        CountryDialCode("DE", "Germany", "Allemagne", "+49", "\uD83C\uDDE9\uD83C\uDDEA"),
        CountryDialCode("ES", "Spain", "Espagne", "+34", "\uD83C\uDDEA\uD83C\uDDF8"),
        CountryDialCode("IT", "Italy", "Italie", "+39", "\uD83C\uDDEE\uD83C\uDDF9"),
        CountryDialCode("CH", "Switzerland", "Suisse", "+41", "\uD83C\uDDE8\uD83C\uDDED"),
        CountryDialCode("BE", "Belgium", "Belgique", "+32", "\uD83C\uDDE7\uD83C\uDDEA"),
        CountryDialCode("NL", "Netherlands", "Pays-Bas", "+31", "\uD83C\uDDF3\uD83C\uDDF1"),
        CountryDialCode("PT", "Portugal", "Portugal", "+351", "\uD83C\uDDF5\uD83C\uDDF9"),
        CountryDialCode("MA", "Morocco", "Maroc", "+212", "\uD83C\uDDF2\uD83C\uDDE6"),
        CountryDialCode("DZ", "Algeria", "Algérie", "+213", "\uD83C\uDDE9\uD83C\uDDFF"),
        CountryDialCode("TN", "Tunisia", "Tunisie", "+216", "\uD83C\uDDF9\uD83C\uDDF3"),
        CountryDialCode("SN", "Senegal", "Sénégal", "+221", "\uD83C\uDDF8\uD83C\uDDF3"),
        CountryDialCode("CI", "Côte d'Ivoire", "Côte d'Ivoire", "+225", "\uD83C\uDDE8\uD83C\uDDEE"),
        CountryDialCode("CM", "Cameroon", "Cameroun", "+237", "\uD83C\uDDE8\uD83C\uDDF2"),
        CountryDialCode("CD", "DR Congo", "RD Congo", "+243", "\uD83C\uDDE8\uD83C\uDDE9"),
        CountryDialCode("AE", "United Arab Emirates", "Émirats arabes unis", "+971", "\uD83C\uDDE6\uD83C\uDDEA"),
        CountryDialCode("SA", "Saudi Arabia", "Arabie saoudite", "+966", "\uD83C\uDDF8\uD83C\uDDE6"),
        CountryDialCode("QA", "Qatar", "Qatar", "+974", "\uD83C\uDDF6\uD83C\uDDE6"),
        CountryDialCode("TR", "Turkey", "Turquie", "+90", "\uD83C\uDDF9\uD83C\uDDF7"),
        CountryDialCode("JP", "Japan", "Japon", "+81", "\uD83C\uDDEF\uD83C\uDDF5"),
        CountryDialCode("SG", "Singapore", "Singapour", "+65", "\uD83C\uDDF8\uD83C\uDDEC"),
        CountryDialCode("AU", "Australia", "Australie", "+61", "\uD83C\uDDE6\uD83C\uDDFA"),
        CountryDialCode("BR", "Brazil", "Brésil", "+55", "\uD83C\uDDE7\uD83C\uDDF7"),
        CountryDialCode("IN", "India", "Inde", "+91", "\uD83C\uDDEE\uD83C\uDDF3")
    )

    val defaultCountry: CountryDialCode = all.first()
}

object AuthValidationRules {
    const val MIN_FULL_NAME = 2
    const val MAX_FULL_NAME = 60
    const val MIN_USERNAME = 3
    const val MAX_USERNAME = 24
    const val MIN_PASSWORD = 8
    const val MAX_PASSWORD = 128

    val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")
    val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    val E164_REGEX = Regex("^\\+[1-9][0-9]{6,14}$")

    fun normalizeUsername(raw: String): String =
        raw.trim().lowercase().replace(" ", "_")

    fun isValidUsername(raw: String): Boolean =
        USERNAME_REGEX.matches(normalizeUsername(raw))

    fun isValidFullName(raw: String): Boolean =
        raw.trim().length in MIN_FULL_NAME..MAX_FULL_NAME

    fun isValidEmail(raw: String): Boolean {
        val clean = raw.trim()
        return clean.length <= 254 && EMAIL_REGEX.matches(clean)
    }

    fun formatE164Phone(dialCode: String, localNumber: String): String {
        val cleanDial = dialCode.trim().let { if (it.startsWith("+")) it else "+$it" }
            .filterIndexed { index, c -> (index == 0 && c == '+') || c.isDigit() }
        val cleanLocalDigits = localNumber.trim().filter { it.isDigit() }.trimStart('0')
        return if (cleanLocalDigits.isEmpty()) cleanDial else "$cleanDial$cleanLocalDigits"
    }

    fun isValidE164Phone(e164: String): Boolean = E164_REGEX.matches(e164.trim())

    data class PasswordStrength(
        val hasMinLength: Boolean,
        val hasUppercase: Boolean,
        val hasLowercase: Boolean,
        val hasDigit: Boolean,
        val hasSpecialChar: Boolean
    ) {
        val isStrong: Boolean
            get() = hasMinLength && hasUppercase && hasLowercase && hasDigit && hasSpecialChar
    }

    fun evaluatePassword(password: String): PasswordStrength = PasswordStrength(
        hasMinLength = password.length in MIN_PASSWORD..MAX_PASSWORD,
        hasUppercase = password.any { it.isUpperCase() },
        hasLowercase = password.any { it.isLowerCase() },
        hasDigit = password.any { it.isDigit() },
        hasSpecialChar = password.any { !it.isLetterOrDigit() }
    )
}

enum class RegistrationFieldError {
    FULL_NAME_INVALID,
    USERNAME_INVALID,
    EMAIL_INVALID,
    PHONE_INVALID,
    PASSWORD_WEAK,
    PASSWORD_MISMATCH,
    TERMS_REQUIRED
}

data class RegistrationFormInput(
    val fullName: String,
    val username: String,
    val email: String,
    val dialCode: String,
    val localPhoneNumber: String,
    val password: String,
    val confirmPassword: String,
    val acceptedTermsAndPrivacy: Boolean
) {
    val normalizedFullName: String get() = fullName.trim().take(AuthValidationRules.MAX_FULL_NAME)
    val normalizedUsername: String get() = AuthValidationRules.normalizeUsername(username)
    val normalizedEmail: String get() = email.trim().lowercase()
    val formattedE164Phone: String
        get() = AuthValidationRules.formatE164Phone(dialCode, localPhoneNumber)

    fun validate(): List<RegistrationFieldError> {
        val errors = mutableListOf<RegistrationFieldError>()
        if (!AuthValidationRules.isValidFullName(normalizedFullName)) {
            errors += RegistrationFieldError.FULL_NAME_INVALID
        }
        if (!AuthValidationRules.isValidUsername(normalizedUsername)) {
            errors += RegistrationFieldError.USERNAME_INVALID
        }
        if (!AuthValidationRules.isValidEmail(normalizedEmail)) {
            errors += RegistrationFieldError.EMAIL_INVALID
        }
        if (!AuthValidationRules.isValidE164Phone(formattedE164Phone)) {
            errors += RegistrationFieldError.PHONE_INVALID
        }
        if (!AuthValidationRules.evaluatePassword(password).isStrong) {
            errors += RegistrationFieldError.PASSWORD_WEAK
        }
        if (password != confirmPassword || confirmPassword.isEmpty()) {
            errors += RegistrationFieldError.PASSWORD_MISMATCH
        }
        if (!acceptedTermsAndPrivacy) {
            errors += RegistrationFieldError.TERMS_REQUIRED
        }
        return errors
    }
}

data class AviatorOnboardingInput(
    val fullName: String,
    val username: String,
    val dialCode: String,
    val localPhoneNumber: String,
    val acceptedTermsAndPrivacy: Boolean
) {
    val normalizedFullName: String get() = fullName.trim().take(AuthValidationRules.MAX_FULL_NAME)
    val normalizedUsername: String get() = AuthValidationRules.normalizeUsername(username)
    val formattedE164Phone: String
        get() = AuthValidationRules.formatE164Phone(dialCode, localPhoneNumber)

    fun validate(): List<RegistrationFieldError> {
        val errors = mutableListOf<RegistrationFieldError>()
        if (!AuthValidationRules.isValidFullName(normalizedFullName)) {
            errors += RegistrationFieldError.FULL_NAME_INVALID
        }
        if (!AuthValidationRules.isValidUsername(normalizedUsername)) {
            errors += RegistrationFieldError.USERNAME_INVALID
        }
        if (!AuthValidationRules.isValidE164Phone(formattedE164Phone)) {
            errors += RegistrationFieldError.PHONE_INVALID
        }
        if (!acceptedTermsAndPrivacy) {
            errors += RegistrationFieldError.TERMS_REQUIRED
        }
        return errors
    }
}

fun isProfileOnboardingComplete(profile: UserProfile?): Boolean {
    if (profile == null) return false
    return AuthValidationRules.isValidUsername(profile.username) &&
        profile.termsAcceptedAt != null
}

@Keep
@IgnoreExtraProperties
data class UsernameReservation(
    @DocumentId val id: String = "",
    val username: String = "",
    val userId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    companion object {
        fun toCreateMap(username: String, uid: String): Map<String, Any> = mapOf(
            "username" to AuthValidationRules.normalizeUsername(username),
            "userId" to uid,
            "createdAt" to FieldValue.serverTimestamp()
        )
    }
}

fun isAccountVerified(user: FirebaseUser?): Boolean {
    if (user == null) return false
    return user.isEmailVerified || !user.phoneNumber.isNullOrBlank()
}

sealed interface AuthSessionState {
    data object Initializing : AuthSessionState

    data class Unauthenticated(
        val noticeMessage: String? = null,
        val wasSessionExpired: Boolean = false
    ) : AuthSessionState

    data class VerificationRequired(
        val user: FirebaseUser,
        val emailVerified: Boolean,
        val phoneVerified: Boolean,
        val pendingPhoneNumber: String? = null
    ) : AuthSessionState

    data class OnboardingRequired(
        val user: FirebaseUser,
        val existingProfile: UserProfile? = null
    ) : AuthSessionState

    data class Authenticated(
        val user: FirebaseUser,
        val sessionStartedAtEpochSec: Long
    ) : AuthSessionState
}

enum class AuthScreenDestination {
    LOGIN,
    REGISTER,
    VERIFICATION,
    ONBOARDING
}

sealed interface RouteAccessDecision {
    data class Allow(val route: String) : RouteAccessDecision
    data class RedirectToAuth(
        val destination: AuthScreenDestination,
        val deniedRequestedRoute: String? = null
    ) : RouteAccessDecision
}

object AppRouteGuard {
    const val ROUTE_AUTH_LOGIN = "auth_login"
    const val ROUTE_AUTH_REGISTER = "auth_register"
    const val ROUTE_AUTH_VERIFY = "auth_verify"

    private val INTERNAL_ROUTES = setOf(
        "radar",
        "flights",
        "live",
        "radio",
        "watchlist",
        "analytics",
        "profile",
        "owner_config",
        "pro_plan",
        "device_permissions"
    )

    fun extractProtectedRouteFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        val extraRoute = intent.getStringExtra("extra_route")?.trim()?.lowercase()
        if (!extraRoute.isNullOrBlank()) {
            return normalizeRouteToken(extraRoute)
        }
        val uri = intent.data ?: return null
        val host = uri.host?.lowercase().orEmpty()
        val segments = uri.pathSegments.map { it.lowercase() }
        val candidate = when {
            segments.isNotEmpty() -> segments.first()
            host.isNotBlank() && host != "globalflight.app" -> host
            else -> null
        } ?: return null
        return normalizeRouteToken(candidate)
    }

    fun normalizeRouteToken(raw: String?): String? {
        val clean = raw?.trim()?.lowercase()?.trimStart('/') ?: return null
        return when {
            clean == "radar" || clean.startsWith("aircraft") -> "radar"
            clean == "flights" || clean == "schedules" -> "flights"
            clean == "live" || clean.startsWith("camera") || clean.startsWith("takeoff") ||
                clean.startsWith("landing") || clean.startsWith("airport") -> "live"
            clean == "radio" -> "radio"
            clean == "watchlist" || clean == "alerts" -> "watchlist"
            clean == "analytics" || clean == "settings" || clean == "home" -> "analytics"
            clean == "profile" -> "profile"
            clean == "owner_config" || clean == "admin" -> "owner_config"
            clean == "pro_plan" -> "pro_plan"
            clean == "device_permissions" || clean == "permissions" -> "device_permissions"
            else -> null
        }
    }

    fun resolveRouteDecision(
        requestedRoute: String?,
        sessionState: AuthSessionState,
        policy: EffectiveAccessPolicy = EffectiveAccessPolicy(),
        defaultInternalRoute: String = "radar"
    ): RouteAccessDecision {
        val cleanRequested = normalizeRouteToken(requestedRoute)
            ?: requestedRoute?.takeIf { it in INTERNAL_ROUTES }
        val target = cleanRequested ?: defaultInternalRoute
        val isAuthenticated = sessionState is AuthSessionState.Authenticated
        val blockedByPolicy = (target == "live" && !policy.showLiveVideo) ||
            (target == "radio" && !policy.showRadioSignals) ||
            (target == "analytics" && !policy.showAnalytics) ||
            (target == "owner_config" && (!isAuthenticated || !policy.showOwnerConsole)) ||
            (target == "pro_plan" && !policy.canOpenProPlanScreen)
        return RouteAccessDecision.Allow(if (blockedByPolicy) defaultInternalRoute else target)
    }
}
