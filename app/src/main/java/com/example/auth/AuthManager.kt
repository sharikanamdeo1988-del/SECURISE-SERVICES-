package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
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
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun isPlaceholderWebClientId(context: Context): Boolean = runCatching {
    val id = context.getString(R.string.default_web_client_id)
    id.isBlank() || id.startsWith("000000000000-placeholder")
}.getOrDefault(true)

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val existingUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    if (existingUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
    if (clientId.isNullOrBlank() || clientId.startsWith("000000000000-placeholder")) {
        onUnauthenticated()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    // One credential option per GetCredentialRequest keeps API 36 sheets responsive
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In right now. Please reopen the app or use your Employee / Admin ID & Password.")
        return
    }
    val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
    if (clientId.isNullOrBlank() || clientId.startsWith("000000000000-placeholder")) {
        onAuthError("This APK was built without Google/Firebase config (placeholder). Download the APK from AI Studio, or add GOOGLE_SERVICES_JSON & DEBUG_KEYSTORE_BASE64 to GitHub Secrets and rebuild.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected Google credential received. Please try again or use your Employee / Admin ID & Password.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "Primary Google Sign-In returned NoCredentialException, retrying with Google ID option", e)
            tryGoogleIdFallback(activity, credentialManager, clientId, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: GetCredentialUnsupportedException) {
            Log.e(AUTH_TAG, "Credential Manager unsupported", e)
            onAuthError("Google Sign-In is unavailable on this device. Please sign in using your Employee / Admin ID & Password.")
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(friendlyAuthError(e))
        }
    }
}

private suspend fun tryGoogleIdFallback(
    activity: Activity,
    credentialManager: CredentialManager,
    clientId: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit
) {
    val fallbackOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(false)
        .build()
    val fallbackRequest = GetCredentialRequest.Builder()
        .addCredentialOption(fallbackOption)
        .build()
    try {
        val credential = credentialManager.getCredential(activity, fallbackRequest).credential
        if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            onAuthSuccess()
        } else {
            onAuthError("Unexpected Google credential received. Please try again or use your Employee / Admin ID & Password.")
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w(AUTH_TAG, "Google ID fallback cancelled or dismissed: ${e.message}", e)
        onAuthCancelled()
    } catch (e: CancellationException) {
        throw e
    } catch (e: NoCredentialException) {
        Log.w(AUTH_TAG, "No Google account available for sign-in", e)
        onAuthError("No Google account is signed in on this phone. Add a free Google account in device Settings, or sign in with your Employee / Admin ID & Password.")
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "Google ID fallback failed", e)
        onAuthError(friendlyAuthError(e))
    }
}

private fun friendlyAuthError(e: Exception): String {
    val raw = e.localizedMessage ?: e.message ?: ""
    val lower = raw.lowercase()
    return when {
        "28444" in lower || "developer console" in lower || "developer_error" in lower || "[10]" in lower ->
            "Google Sign-In signing key (SHA-1) does not match this APK build. Use your Employee / Admin ID & Password above, or register this build's SHA-1 in Firebase Console."
        "12500" in lower || "reauth" in lower || "[16]" in lower ->
            "Google Play Services could not complete sign-in. Check your Google account & internet, or sign in with your Employee / Admin ID & Password."
        "network" in lower || "timeout" in lower || "unable to resolve host" in lower ->
            "Network error while signing in. Check your internet connection and try again."
        raw.isNotBlank() ->
            "$raw\nYou can also sign in with your Employee / Admin ID & Password."
        else ->
            "Sign-in failed. Please try again or use your Employee / Admin ID & Password."
    }
}

fun performSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}
