package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class SignInCancelledException : Exception("Sign-in cancelled by user")

class NoGoogleCredentialAvailableException(cause: Throwable? = null) :
    Exception("No Google account available on this device", cause)

class GoogleCredentialUnsupportedException(cause: Throwable? = null) :
    Exception("Google Credential Manager is unavailable on this device", cause)

class GoogleSignInConfigException(message: String) : IllegalStateException(message)

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun observeAuthUser(auth: FirebaseAuth = Firebase.auth): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    auth.addAuthStateListener(listener)
    trySend(auth.currentUser)
    awaitClose { auth.removeAuthStateListener(listener) }
}

suspend fun attemptAutoSignIn(
    context: Context,
    auth: FirebaseAuth = Firebase.auth
): Result<FirebaseUser?> {
    if (auth.currentUser != null) return Result.success(auth.currentUser)
    val activity = context.findActivity() ?: return Result.success(null)
    val webClientId = runCatching { context.getString(R.string.default_web_client_id).trim() }
        .getOrNull()
        ?.takeIf { it.isNotEmpty() }
        ?: return Result.success(null)
    val credentialManager = CredentialManager.create(activity)

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(webClientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = auth.signInWithCredential(firebaseCred).await()
            Result.success(authResult.user)
        } else {
            Result.success(null)
        }
    } catch (_: NoCredentialException) {
        Result.success(null)
    } catch (_: GetCredentialCancellationException) {
        Result.success(null)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun signInWithGoogle(
    context: Context,
    auth: FirebaseAuth = Firebase.auth
): Result<FirebaseUser> {
    val activity = context.findActivity()
        ?: return Result.failure(IllegalStateException("Activity context required for sign-in"))
    val webClientId = runCatching { context.getString(R.string.default_web_client_id).trim() }
        .getOrNull()
        ?.takeIf { it.isNotEmpty() }
        ?: return Result.failure(
            GoogleSignInConfigException("Google OAuth web client ID (default_web_client_id) is missing.")
        )
    val credentialManager = CredentialManager.create(activity)

    val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInWithGoogleOption)
        .build()

    return try {
        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return Result.failure(
                IllegalStateException("Unexpected Google credential type: ${credential.type}")
            )
        }
        val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
        val authResult = auth.signInWithCredential(firebaseCred).await()
        val user = authResult.user
            ?: return Result.failure(IllegalStateException("Firebase authentication returned null user"))
        Result.success(user)
    } catch (e: GetCredentialCancellationException) {
        Log.w("CredentialAuthHelper", "Google sign-in cancelled or dismissed: ${e.message}", e)
        Result.failure(SignInCancelledException())
    } catch (e: NoCredentialException) {
        Log.w("CredentialAuthHelper", "No Google account credential available on device: ${e.message}", e)
        Result.failure(NoGoogleCredentialAvailableException(e))
    } catch (e: GetCredentialUnsupportedException) {
        Log.w("CredentialAuthHelper", "Credential Manager unsupported on device: ${e.message}", e)
        Result.failure(GoogleCredentialUnsupportedException(e))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("CredentialAuthHelper", "Google Sign-In failed", e)
        Result.failure(e)
    }
}

suspend fun signOutCleanly(
    context: Context,
    auth: FirebaseAuth = Firebase.auth,
    onPreSignOutCleanup: suspend () -> Unit = {}
) {
    withContext(NonCancellable) {
        runCatching { onPreSignOutCleanup() }
        runCatching { auth.signOut() }
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}

@Composable
fun GoogleSignInButton(
    onClick: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    testTag: String = "google_sign_in_button"
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.profile_sign_in_google),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
