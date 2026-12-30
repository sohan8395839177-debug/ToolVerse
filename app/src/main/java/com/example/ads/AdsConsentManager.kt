package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates Google User Messaging Platform (UMP) consent collection
 * and gates Google Mobile Ads SDK initialization behind canRequestAds().
 */
class AdsConsentManager(context: Context) {

    private val appContext = context.applicationContext
    private val consentInformation: ConsentInformation =
        UserMessagingPlatform.getConsentInformation(appContext)
    private val mobileAdsInitStarted = AtomicBoolean(false)

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _isPrivacyOptionsRequired = MutableStateFlow(false)
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    init {
        refreshFlags()
    }

    private fun refreshFlags() {
        val allowed = try {
            consentInformation.canRequestAds()
        } catch (_: Exception) {
            false
        }
        val privacyRequired = try {
            consentInformation.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        } catch (_: Exception) {
            false
        }
        _canRequestAds.value = allowed
        _isPrivacyOptionsRequired.value = privacyRequired
    }

    fun gatherConsent(
        activity: Activity,
        onComplete: (canRequestAds: Boolean) -> Unit = {}
    ) {
        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()

        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        Log.w(TAG, "UMP consent form error (${formError.errorCode}): ${formError.message}")
                    }
                    refreshFlags()
                    if (_canRequestAds.value) {
                        initializeMobileAdsIfNeeded()
                    }
                    onComplete(_canRequestAds.value)
                }
            },
            { requestError ->
                Log.w(TAG, "UMP consent update error (${requestError.errorCode}): ${requestError.message}")
                refreshFlags()
                if (_canRequestAds.value) {
                    initializeMobileAdsIfNeeded()
                }
                onComplete(_canRequestAds.value)
            }
        )

        // If consent was already gathered in a previous session, initialize without waiting.
        if (consentInformation.canRequestAds()) {
            initializeMobileAdsIfNeeded()
        }
    }

    fun showPrivacyOptionsForm(
        activity: Activity,
        onDismissed: (errorMessage: String?) -> Unit = {}
    ) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            refreshFlags()
            if (_canRequestAds.value) {
                initializeMobileAdsIfNeeded()
            }
            onDismissed(formError?.message)
        }
    }

    private fun initializeMobileAdsIfNeeded() {
        if (!mobileAdsInitStarted.compareAndSet(false, true)) return
        try {
            MobileAds.initialize(appContext) {
                _isInitialized.value = true
                Log.d(TAG, "Google Mobile Ads initialized.")
            }
        } catch (e: Exception) {
            mobileAdsInitStarted.set(false)
            Log.e(TAG, "Failed to initialize MobileAds: ${e.message}", e)
        }
    }

    companion object {
        private const val TAG = "ToolVerseConsent"
    }
}
