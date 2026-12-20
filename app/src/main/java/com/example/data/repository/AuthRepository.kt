package com.example.data.repository

import android.content.Context
import com.example.data.local.AuthSessionStore
import com.example.data.model.AirspaceHub
import com.example.data.model.AviatorOnboardingInput
import com.example.data.model.AviationRole
import com.example.data.model.ProfileBounds
import com.example.data.model.UnitSystem
import com.example.data.model.UserProfile
import com.example.data.model.UserProfileDraft
import com.example.data.model.UsernameReservation
import com.example.data.model.isAccountVerified
import com.example.data.model.isProfileOnboardingComplete
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.ui.auth.signInWithGoogle
import com.example.ui.auth.signOutCleanly
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class DuplicateUsernameException(val username: String) :
    IllegalStateException("Username '$username' is already taken.")

sealed interface SessionValidationResult {
    data object NoUser : SessionValidationResult
    data class Valid(val user: FirebaseUser, val sessionIssuedAtSec: Long) : SessionValidationResult
    data class NeedsVerification(val user: FirebaseUser) : SessionValidationResult
    data class NeedsOnboarding(
        val user: FirebaseUser,
        val existingProfile: UserProfile? = null
    ) : SessionValidationResult
    data object ExpiredOrRevoked : SessionValidationResult
}

private sealed interface OnboardingCheckResult {
    data object Complete : OnboardingCheckResult
    data class Incomplete(val existingProfile: UserProfile?) : OnboardingCheckResult
}

class AuthRepository(
    private val context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val sessionStore: AuthSessionStore,
    private val clockEpochSec: () -> Long = { System.currentTimeMillis() / 1000L },
    private val maxSessionAgeSec: Long = AuthSessionStore.DEFAULT_MAX_SESSION_AGE_SEC
) {
    private val userProfileRepository = UserProfileRepository(firestore = firestore, auth = auth)

    suspend fun validateCurrentSession(): SessionValidationResult {
        val user = auth.currentUser ?: return SessionValidationResult.NoUser
        val uid = user.uid
        val nowSec = clockEpochSec()
        val storedIssuedAt = sessionStore.getSessionIssuedAt(uid)
        if (storedIssuedAt != null && (nowSec - storedIssuedAt) > maxSessionAgeSec) {
            signOutCleanly()
            return SessionValidationResult.ExpiredOrRevoked
        }
        return try {
            user.reload().await()
            val refreshedUser = auth.currentUser ?: return SessionValidationResult.ExpiredOrRevoked
            val tokenResult = refreshedUser.getIdToken(false).await()
            val issuedAt = storedIssuedAt ?: tokenResult.authTimestamp.takeIf { it > 0L } ?: nowSec
            if ((nowSec - issuedAt) > maxSessionAgeSec) {
                signOutCleanly()
                return SessionValidationResult.ExpiredOrRevoked
            }
            if (storedIssuedAt == null && isAccountVerified(refreshedUser)) {
                sessionStore.recordSession(uid, nowSec)
            }
            if (!isAccountVerified(refreshedUser)) {
                SessionValidationResult.NeedsVerification(refreshedUser)
            } else {
                sessionStore.markOnboardingCompleted(uid)
                SessionValidationResult.Valid(
                    user = refreshedUser,
                    sessionIssuedAtSec = storedIssuedAt ?: nowSec
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthInvalidUserException) {
            signOutCleanly()
            SessionValidationResult.ExpiredOrRevoked
        } catch (e: FirebaseAuthException) {
            if (e.errorCode in setOf(
                    "ERROR_USER_DISABLED",
                    "ERROR_USER_NOT_FOUND",
                    "ERROR_USER_TOKEN_EXPIRED",
                    "ERROR_INVALID_USER_TOKEN"
                )
            ) {
                signOutCleanly()
                SessionValidationResult.ExpiredOrRevoked
            } else {
                resolveOfflineFallback(user, storedIssuedAt, nowSec)
            }
        } catch (_: Exception) {
            resolveOfflineFallback(user, storedIssuedAt, nowSec)
        }
    }

    private suspend fun resolveOfflineFallback(
        user: FirebaseUser,
        storedIssuedAt: Long?,
        nowSec: Long
    ): SessionValidationResult {
        if (storedIssuedAt != null && (nowSec - storedIssuedAt) <= maxSessionAgeSec) {
            if (!isAccountVerified(user)) {
                return SessionValidationResult.NeedsVerification(user)
            }
            return SessionValidationResult.Valid(user = user, sessionIssuedAtSec = storedIssuedAt)
        } else if (!isAccountVerified(user)) {
            return SessionValidationResult.NeedsVerification(user)
        } else {
            signOutCleanly()
            return SessionValidationResult.ExpiredOrRevoked
        }
    }

    private suspend fun checkOnboardingState(uid: String): OnboardingCheckResult {
        if (sessionStore.isOnboardingCompleted(uid)) {
            return OnboardingCheckResult.Complete
        }
        return try {
            val snapshot = firestore.collection(COLLECTION_USERS).document(uid).get().await()
            if (!snapshot.exists()) {
                OnboardingCheckResult.Incomplete(null)
            } else {
                val profile = snapshot.toObject(UserProfile::class.java)
                if (isProfileOnboardingComplete(profile)) {
                    sessionStore.markOnboardingCompleted(uid)
                    OnboardingCheckResult.Complete
                } else {
                    OnboardingCheckResult.Incomplete(profile)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            OnboardingCheckResult.Incomplete(null)
        }
    }

    suspend fun completeAviatorOnboarding(
        input: AviatorOnboardingInput,
        existingProfile: UserProfile?
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(SecurityException("User must be signed in before completing onboarding."))
        val errors = input.validate()
        if (errors.isNotEmpty()) {
            return Result.failure(IllegalArgumentException("Validation failed: ${errors.first()}"))
        }

        val uid = user.uid
        val cleanUsername = input.normalizedUsername
        val cleanName = input.normalizedFullName
        val cleanPhone = input.formattedE164Phone
        val usernameDoc = firestore.collection(COLLECTION_USERNAMES).document(cleanUsername)
        val userDoc = firestore.collection(COLLECTION_USERS).document(uid)

        return try {
            val suffix = cleanUsername.uppercase().filter { it.isLetterOrDigit() }.take(8)
                .ifBlank { uid.take(5).uppercase() }
            val draft = UserProfileDraft(
                displayName = cleanName,
                callsign = existingProfile?.callsign?.takeIf { it.length >= ProfileBounds.MIN_CALLSIGN }
                    ?: "GF-$suffix".take(ProfileBounds.MAX_CALLSIGN),
                role = existingProfile?.parsedRole ?: AviationRole.SPOTTER,
                homeAirport = existingProfile?.homeAirport.orEmpty(),
                preferredHubId = existingProfile?.preferredHubId ?: AirspaceHub.GLOBAL.id,
                bio = existingProfile?.bio.orEmpty(),
                preferredUnitSystem = existingProfile?.parsedUnitSystem ?: UnitSystem.AVIATION
            ).normalized()

            // Atomically check username uniqueness + write handle reservation and profile in one transaction
            firestore.runTransaction { transaction ->
                val existingHandle = transaction.get(usernameDoc)
                val handleAlreadyClaimedBySelf = existingHandle.exists() &&
                    existingHandle.getString("userId") == uid
                if (existingHandle.exists() && !handleAlreadyClaimedBySelf) {
                    throw DuplicateUsernameException(cleanUsername)
                }

                val hasExistingUserDoc = existingProfile != null || transaction.get(userDoc).exists()
                if (!handleAlreadyClaimedBySelf) {
                    transaction.set(usernameDoc, UsernameReservation.toCreateMap(cleanUsername, uid))
                }
                if (hasExistingUserDoc) {
                    transaction.update(
                        userDoc,
                        draft.toOnboardingCompletionUpdateMap(
                            username = cleanUsername,
                            phoneNumber = cleanPhone
                        )
                    )
                } else {
                    transaction.set(
                        userDoc,
                        draft.toRegistrationCreateMap(
                            uid = uid,
                            username = cleanUsername,
                            phoneNumber = cleanPhone
                        )
                    )
                }
                null
            }.await()

            runCatching {
                user.updateProfile(
                    UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .build()
                ).await()
            }

            sessionStore.markOnboardingCompleted(uid)
            sessionStore.recordSession(uid, clockEpochSec())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: DuplicateUsernameException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_USERS/$uid")
            val isDuplicateHandle = e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true ||
                e.message?.contains("ALREADY_EXISTS", ignoreCase = true) == true
            if (isDuplicateHandle) {
                Result.failure(DuplicateUsernameException(cleanUsername))
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun signInWithGoogleCredential(uiContext: Context = context): Result<FirebaseUser> {
        val result = signInWithGoogle(uiContext, auth)
        return result.onSuccess { user ->
            if (isAccountVerified(user)) {
                sessionStore.recordSession(user.uid, clockEpochSec())
                sessionStore.markOnboardingCompleted(user.uid)
                userProfileRepository.ensureDefaultProfileIfMissing(user)
            }
        }
    }

    suspend fun sendEmailVerification(): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("No authenticated user session."))
        return try {
            user.sendEmailVerification().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshVerificationStatus(): Result<Boolean> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Session ended. Please log in again."))
        return try {
            user.reload().await()
            user.getIdToken(true).await()
            val refreshed = auth.currentUser ?: return Result.success(false)
            val verified = isAccountVerified(refreshed)
            if (verified) {
                sessionStore.recordSession(refreshed.uid, clockEpochSec())
                userProfileRepository.ensureDefaultProfileIfMissing(refreshed)
            }
            Result.success(verified)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOutCleanly() {
        signOutCleanly(context = context, auth = auth) {
            sessionStore.clearSession()
        }
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_USERNAMES = "usernames"
    }
}
