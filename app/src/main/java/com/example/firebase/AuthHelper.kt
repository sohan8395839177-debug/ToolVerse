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
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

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
        context.getString(resId).takeIf { it.isNotBlank() }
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

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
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
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            Log.d("Auth", "No saved Google credentials available for auto sign-in.")
            onUnauthenticated()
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
    if (FirebaseApp.getApps(context).isEmpty()) {
        onAuthError("Firebase is not configured in this APK build. Add GOOGLE_SERVICES_JSON in GitHub Secrets and rebuild.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }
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
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received.")
            }
        } catch (e: GetCredentialCancellationException) {
            val detail = (e.errorMessage ?: e.message)?.toString().orEmpty()
            Log.w("Auth", "Google Sign-In cancelled/rejected: type=${e.type} msg=$detail", e)
            val isUserCancel = detail.contains("cancelled by the user", ignoreCase = true) ||
                detail.contains("canceled by the user", ignoreCase = true) ||
                detail.contains("user cancelled", ignoreCase = true) ||
                detail.contains("user canceled", ignoreCase = true)
            if (isUserCancel) {
                onAuthCancelled()
            } else {
                val sha1 = getAppSigningSha1(context)
                val shaHint = if (sha1 != null) "\nApp SHA-1: $sha1" else ""
                val isConfigMismatch = detail.contains("[16]") ||
                    detail.contains("[28444]") ||
                    detail.contains("Developer console", ignoreCase = true)
                val fixHint = if (isConfigMismatch) {
                    "\nEnsure this SHA-1 is registered in Firebase (or sign the APK with DEBUG_KEYSTORE_BASE64)."
                } else {
                    ""
                }
                val msg = if (detail.isNotBlank()) {
                    "Google Sign-In closed: $detail$shaHint$fixHint"
                } else {
                    "Google Sign-In closed unexpectedly (possible SHA-1 or Firebase config mismatch).$shaHint$fixHint"
                }
                onAuthError(msg)
            }
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google account available for Sign-In: ${e.message}", e)
            onAuthError("No Google account found on this device. Add one in Settings and try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialException) {
            val detail = (e.errorMessage ?: e.message)?.toString().orEmpty().ifBlank { e.type }
            Log.e("Auth", "Google Sign-In GetCredentialException: type=${e.type} msg=$detail", e)
            val sha1 = getAppSigningSha1(context)
            val shaHint = if (sha1 != null) "\nApp SHA-1: $sha1" else ""
            onAuthError("Google Sign-In failed: $detail$shaHint")
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            val sha1 = getAppSigningSha1(context)
            val shaHint = if (sha1 != null) "\nApp SHA-1: $sha1" else ""
            onAuthError("${e.localizedMessage ?: e.javaClass.simpleName}$shaHint")
        }
    }
}

fun signOutFromToolVerse(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                try {
                    Firebase.auth.signOut()
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to sign out from Firebase: ${e.message}")
                }
                onSignOutComplete()
            }
        }
    }
}
