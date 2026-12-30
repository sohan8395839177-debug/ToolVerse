package com.example.firebase

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.TimeoutCancellationException

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun handleFirestoreError(error: Exception, operationType: OperationType, path: String) {
    Log.e("ToolVerseFirestore", "Firestore ${operationType.name} error at $path: ${error.message}", error)
}

/**
 * Formats auth errors into actionable, user-safe messages.
 * - Release builds show clean guidance without exposing internal stack/config strings.
 * - Debug builds append provider error code, exception class, SHA-1/SHA-256 notes,
 *   and App Check / Web Client ID hints to speed up root-cause diagnosis.
 */
fun mapAuthError(
    error: Throwable,
    appSha1: String? = null,
    appSha256: String? = null,
    isDebugBuild: Boolean = BuildConfig.DEBUG,
    webClientIdPresent: Boolean = true
): String {
    val rawMessage = error.localizedMessage ?: error.message.orEmpty()
    val errorCode = (error as? FirebaseAuthException)?.errorCode
    val isAppCheckFailure = rawMessage.contains("app check", ignoreCase = true) ||
        rawMessage.contains("appcheck", ignoreCase = true) ||
        rawMessage.contains("invalid app info", ignoreCase = true) ||
        rawMessage.contains("play integrity", ignoreCase = true) ||
        rawMessage.contains("recaptcha", ignoreCase = true) ||
        rawMessage.contains("403", ignoreCase = true)
    val isShaOrOAuthMismatch = rawMessage.contains("[16]") ||
        rawMessage.contains("[28444]") ||
        rawMessage.contains("Developer console", ignoreCase = true) ||
        rawMessage.contains("reauth failed", ignoreCase = true) ||
        rawMessage.contains("10:", ignoreCase = true) ||
        rawMessage.contains("12500", ignoreCase = true)

    val userMessage = when {
        error is TimeoutCancellationException ->
            "Sign-in timed out. Check your internet connection and try again."
        error is FirebaseAuthUserCollisionException ||
            errorCode == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
            "An account with this email already exists using another sign-in method. Sign in with that method first to link Google."
        error is FirebaseAuthRecentLoginRequiredException ||
            errorCode == "ERROR_USER_TOKEN_EXPIRED" ||
            errorCode == "ERROR_INVALID_USER_TOKEN" ->
            "Your session has expired. Please sign in again to continue."
        error is FirebaseAuthInvalidCredentialsException ->
            "The email, password, or Google credential is invalid or expired. Please try again."
        error is FirebaseAuthInvalidUserException ->
            "No active account was found for that email address."
        error is FirebaseAuthWeakPasswordException ->
            "Password must be at least 8 characters and include a mix of letters and numbers."
        error is FirebaseNetworkException ->
            "Network error. Check your internet connection and try again."
        error is FirebaseTooManyRequestsException ||
            errorCode == "ERROR_TOO_MANY_REQUESTS" ->
            "Too many sign-in attempts. Please wait a minute and try again."
        errorCode == "ERROR_OPERATION_NOT_ALLOWED" ->
            "This sign-in provider is disabled in Firebase Console. Enable it under Authentication → Sign-in method, or use Continue with Google."
        errorCode == "ERROR_USER_DISABLED" ->
            "This account has been disabled. Contact support if you believe this is a mistake."
        errorCode == "ERROR_INVALID_API_KEY" ->
            "Firebase API key mismatch in google-services.json. Re-download the latest file from Firebase Console."
        !webClientIdPresent ->
            "Google Sign-In is missing its Web Client ID (default_web_client_id). Check app/google-services.json and rebuild."
        isAppCheckFailure ->
            "Security verification (Firebase App Check) rejected this request. Ensure this build's debug token or reCAPTCHA config is valid in Firebase Console."
        isShaOrOAuthMismatch ->
            "Google Sign-In rejected this app signature or OAuth configuration. Verify your SHA-1/SHA-256 fingerprints and Web Client ID in Firebase Console."
        error is FirebaseException && rawMessage.isNotBlank() ->
            "Authentication failed. Please try again."
        else ->
            "Unable to complete sign-in right now. Please try again or continue offline as Guest."
    }

    if (!isDebugBuild) {
        return userMessage
    }

    val debugLines = buildList {
        add("[Debug ${error.javaClass.simpleName}${if (errorCode != null) " / $errorCode" else ""}]")
        if (rawMessage.isNotBlank()) add("Detail: ${rawMessage.take(260)}")
        if (!webClientIdPresent) add("Web Client ID: MISSING (default_web_client_id)")
        if (isShaOrOAuthMismatch && !appSha1.isNullOrBlank()) add("App SHA-1: $appSha1")
        if (isShaOrOAuthMismatch && !appSha256.isNullOrBlank()) add("App SHA-256: $appSha256")
        if (isShaOrOAuthMismatch) {
            add("Fix: Add this SHA-1 & SHA-256 in Firebase Console → Project Settings → Android app, then replace app/google-services.json.")
        }
        if (isAppCheckFailure) {
            add("Fix: Check Firebase Console → App Check → Apps (register debug token from Logcat tag 'DebugAppCheckProvider' or verify reCAPTCHA key).")
        }
    }

    return "$userMessage\n\n${debugLines.joinToString("\n")}"
}
