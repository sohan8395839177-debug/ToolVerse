package com.example.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val AUTH_TAG = "ToolVerseAuth"
private const val AUTH_TIMEOUT_MS = 20_000L

/**
 * Holds a pending Google credential when Firebase reports an account collision
 * so it can be linked cleanly once the user signs into their existing account.
 */
object PendingAuthLink {
    @Volatile
    var googleCredential: AuthCredential? = null
        private set

    fun store(credential: AuthCredential) {
        googleCredential = credential
    }

    fun consume(): AuthCredential? {
        val current = googleCredential
        googleCredential = null
        return current
    }
}

data class AuthDiagnosticInfo(
    val packageName: String,
    val sha1: String?,
    val sha256: String?,
    val firebaseInitialized: Boolean,
    val webClientIdConfigured: Boolean,
    val appCheckMode: String
) {
    fun formatReport(): String = buildString {
        appendLine("Package: $packageName")
        appendLine("Firebase Init: ${if (firebaseInitialized) "OK" else "MISSING (google-services.json)"}")
        appendLine("Web Client ID: ${if (webClientIdConfigured) "Present" else "MISSING"}")
        appendLine("App Check: $appCheckMode")
        appendLine("SHA-1: ${sha1 ?: "Unavailable"}")
        append("SHA-256: ${sha256 ?: "Unavailable"}")
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return try {
        context.getString(resId).trim().takeIf { it.isNotBlank() && it.contains("googleusercontent") }
    } catch (_: Exception) {
        null
    }
}

internal fun hasDefaultWebClientId(context: Context): Boolean =
    resolveDefaultWebClientId(context) != null

@Suppress("DEPRECATION")
internal fun getAppSigningSha1(context: Context): String? =
    getAppSigningDigest(context, "SHA-1")

@Suppress("DEPRECATION")
internal fun getAppSigningSha256(context: Context): String? =
    getAppSigningDigest(context, "SHA-256")

@Suppress("DEPRECATION")
private fun getAppSigningDigest(context: Context, algorithm: String): String? = try {
    val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
    } else {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
    }
    val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        pkgInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
    } else {
        pkgInfo.signatures?.firstOrNull()?.toByteArray()
    }
    certBytes?.let { bytes ->
        MessageDigest.getInstance(algorithm)
            .digest(bytes)
            .joinToString(":") { "%02X".format(it) }
    }
} catch (_: Exception) {
    null
}

fun collectAuthDiagnostics(context: Context): AuthDiagnosticInfo = AuthDiagnosticInfo(
    packageName = context.packageName,
    sha1 = getAppSigningSha1(context),
    sha256 = getAppSigningSha256(context),
    firebaseInitialized = FirebaseApp.getApps(context).isNotEmpty(),
    webClientIdConfigured = hasDefaultWebClientId(context),
    appCheckMode = if (BuildConfig.DEBUG) "DebugAppCheckProviderFactory" else "RecaptchaAppCheckProviderFactory"
)

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        if (BuildConfig.DEBUG) Log.w(AUTH_TAG, "Auto sign-in skipped: FirebaseApp not initialized.")
        onUnauthenticated()
        return
    }
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        if (BuildConfig.DEBUG) Log.w(AUTH_TAG, "Auto sign-in skipped: default_web_client_id missing or invalid.")
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                if (token.isBlank()) {
                    onUnauthenticated()
                    return@launch
                }
                withTimeout(AUTH_TIMEOUT_MS) {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            Log.d(AUTH_TAG, "No authorized Google credentials cached for silent sign-in.")
            onUnauthenticated()
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Silent auto sign-in fallback to manual screen: ${e.javaClass.simpleName}: ${e.message}")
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
    if (FirebaseApp.getApps(context).isEmpty()) {
        onAuthError("Firebase is not configured in this APK build. Add GOOGLE_SERVICES_JSON in secrets and rebuild.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError(
            mapAuthError(
                error = IllegalStateException("default_web_client_id missing or malformed"),
                appSha1 = getAppSigningSha1(context),
                appSha256 = getAppSigningSha256(context),
                webClientIdPresent = false
            )
        )
        return
    }

    // Use GetSignInWithGoogleOption for interactive account selection (single option per request).
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                if (token.isBlank()) {
                    onAuthError("Google returned an empty ID token. Please try again.")
                    return@launch
                }
                val googleCred = GoogleAuthProvider.getCredential(token, null)
                try {
                    withTimeout(AUTH_TIMEOUT_MS) {
                        Firebase.auth.signInWithCredential(googleCred).await()
                    }
                    onAuthSuccess()
                } catch (authEx: FirebaseAuthException) {
                    if (authEx.errorCode == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL") {
                        PendingAuthLink.store(googleCred)
                    }
                    throw authEx
                }
            } else {
                onAuthError(
                    mapAuthError(
                        error = IllegalStateException("Unexpected credential type: ${cred.type}"),
                        appSha1 = getAppSigningSha1(context),
                        appSha256 = getAppSigningSha256(context)
                    )
                )
            }
        } catch (e: GetCredentialCancellationException) {
            val detail = (e.errorMessage ?: e.message)?.toString().orEmpty()
            Log.w(AUTH_TAG, "Google Sign-In cancelled/rejected: type=${e.type} msg=$detail", e)
            val isUserCancel = detail.contains("cancelled by the user", ignoreCase = true) ||
                detail.contains("canceled by the user", ignoreCase = true) ||
                detail.contains("user cancelled", ignoreCase = true) ||
                detail.contains("user canceled", ignoreCase = true)
            if (isUserCancel) {
                onAuthCancelled()
            } else {
                onAuthError(
                    mapAuthError(
                        error = IllegalStateException(detail.ifBlank { "Google Sign-In closed ([16] reauth or SHA-1 mismatch)" }),
                        appSha1 = getAppSigningSha1(context),
                        appSha256 = getAppSigningSha256(context)
                    )
                )
            }
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google account available: ${e.message}", e)
            onAuthError("No Google account found on this device. Add a Google account in Android Settings and try again.")
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e(AUTH_TAG, "Credential Manager provider missing: ${e.message}", e)
            onAuthError("Google Play Services is missing or outdated on this device. Update Google Play Services and try again.")
        } catch (e: GetCredentialUnsupportedException) {
            Log.e(AUTH_TAG, "Credential Manager unsupported: ${e.message}", e)
            onAuthError("Google Sign-In is not supported on this device configuration.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialException) {
            val detail = (e.errorMessage ?: e.message)?.toString().orEmpty().ifBlank { e.type }
            Log.e(AUTH_TAG, "GetCredentialException: type=${e.type} msg=$detail", e)
            onAuthError(
                mapAuthError(
                    error = IllegalStateException(detail),
                    appSha1 = getAppSigningSha1(context),
                    appSha256 = getAppSigningSha256(context)
                )
            )
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(
                mapAuthError(
                    error = e,
                    appSha1 = getAppSigningSha1(context),
                    appSha256 = getAppSigningSha256(context)
                )
            )
        }
    }
}

/**
 * Safely links a previously collided Google credential to the currently signed-in user.
 */
suspend fun linkPendingGoogleCredentialIfAvailable(): Result<Boolean> = runCatching {
    val user = Firebase.auth.currentUser ?: return@runCatching false
    val pending = PendingAuthLink.consume() ?: return@runCatching false
    withTimeout(AUTH_TIMEOUT_MS) {
        user.linkWithCredential(pending).await()
    }
    true
}

/**
 * Sends a Firebase password reset email with validation, timeout, and structured error mapping.
 */
fun sendToolVersePasswordReset(
    context: Context,
    email: String,
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    onComplete: () -> Unit = {}
) {
    val clean = email.trim()
    if (clean.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(clean).matches()) {
        onError("Please enter a valid email address first.")
        onComplete()
        return
    }
    if (FirebaseApp.getApps(context).isEmpty()) {
        onError("Firebase is not configured in this build yet.")
        onComplete()
        return
    }
    scope.launch {
        try {
            withTimeout(AUTH_TIMEOUT_MS) {
                Firebase.auth.sendPasswordResetEmail(clean).await()
            }
            onSuccess("If an email/password account exists for $clean, a password reset link has been sent.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Password reset failed: ${e.javaClass.simpleName}: ${e.message}", e)
            onError(mapAuthError(e))
        } finally {
            onComplete()
        }
    }
}

fun signOutFromToolVerse(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    PendingAuthLink.consume()
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                try {
                    Firebase.auth.signOut()
                } catch (e: Exception) {
                    Log.w(AUTH_TAG, "Failed to sign out from Firebase: ${e.message}")
                }
                onSignOutComplete()
            }
        }
    }
}
