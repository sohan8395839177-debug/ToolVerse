package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.example.R
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Resolves AdMob unit IDs from BuildConfig (.env / AI Studio Secrets),
 * falling back to Google's official sample test IDs when not configured.
 */
object AdUnitConfig {
    private const val TEST_BANNER_ID = "ca-app-pub-3940256099942544/9214589741"
    private const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"

    val bannerUnitId: String
        get() = BuildConfig.ADMOB_BANNER_UNIT_ID.takeIf { it.isNotBlank() } ?: TEST_BANNER_ID

    val interstitialUnitId: String
        get() = BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID.takeIf { it.isNotBlank() } ?: TEST_INTERSTITIAL_ID

    val rewardedUnitId: String
        get() = BuildConfig.ADMOB_REWARDED_UNIT_ID.takeIf { it.isNotBlank() } ?: TEST_REWARDED_ID
}

/**
 * Non-intrusive interstitial & rewarded ad controller with cooldowns and frequency caps.
 * Never displays ads for ad-free / Pro users or before UMP consent allows requests.
 */
class ToolVerseAdManager(
    private val context: Context,
    private val consentManager: AdsConsentManager
) {
    private val appContext = context.applicationContext
    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null
    private var isLoadingInterstitial = false
    private var isLoadingRewarded = false

    private val sessionInterstitialCount = AtomicInteger(0)
    private val completedMilestones = AtomicInteger(0)
    private val lastInterstitialShownMs = AtomicLong(0L)

    fun preloadAds(isAdFree: Boolean) {
        if (isAdFree || !consentManager.canRequestAds.value) return
        loadInterstitial()
        loadRewarded()
    }

    fun clearAds() {
        interstitialAd = null
        rewardedAd = null
    }

    private fun loadInterstitial() {
        if (isLoadingInterstitial || interstitialAd != null) return
        if (!consentManager.canRequestAds.value) return
        isLoadingInterstitial = true
        InterstitialAd.load(
            appContext,
            AdUnitConfig.interstitialUnitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    isLoadingInterstitial = false
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoadingInterstitial = false
                    interstitialAd = null
                    Log.w(TAG, "Interstitial failed to load: ${error.message}")
                }
            }
        )
    }

    private fun loadRewarded() {
        if (isLoadingRewarded || rewardedAd != null) return
        if (!consentManager.canRequestAds.value) return
        isLoadingRewarded = true
        RewardedAd.load(
            appContext,
            AdUnitConfig.rewardedUnitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    isLoadingRewarded = false
                    rewardedAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoadingRewarded = false
                    rewardedAd = null
                    Log.w(TAG, "Rewarded ad failed to load: ${error.message}")
                }
            }
        )
    }

    /**
     * Call at natural milestone boundaries (e.g., after exporting or saving a report).
     * Strictly enforces: ad-free off, UMP consent, minimum milestones, cooldown, and session cap.
     */
    fun recordMilestoneAndMaybeShowInterstitial(
        activity: Activity?,
        isAdFree: Boolean,
        onComplete: () -> Unit = {}
    ) {
        if (isAdFree || !consentManager.canRequestAds.value || activity == null) {
            onComplete()
            return
        }
        val count = completedMilestones.incrementAndGet()
        if (count < MIN_MILESTONES_BEFORE_INTERSTITIAL) {
            loadInterstitial()
            onComplete()
            return
        }
        if (sessionInterstitialCount.get() >= MAX_INTERSTITIALS_PER_SESSION) {
            onComplete()
            return
        }
        val elapsed = SystemClock.elapsedRealtime() - lastInterstitialShownMs.get()
        if (lastInterstitialShownMs.get() != 0L && elapsed < INTERSTITIAL_COOLDOWN_MS) {
            onComplete()
            return
        }
        val ad = interstitialAd
        if (ad == null) {
            loadInterstitial()
            onComplete()
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                loadInterstitial()
                onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(adError: com.google.android.gms.ads.AdError) {
                interstitialAd = null
                onComplete()
            }
        }
        sessionInterstitialCount.incrementAndGet()
        lastInterstitialShownMs.set(SystemClock.elapsedRealtime())
        ad.show(activity)
    }

    /**
     * Optional user-initiated rewarded ad (e.g., "Support ToolVerse / Bonus Export Pass").
     */
    fun showRewardedAd(
        activity: Activity?,
        isAdFree: Boolean,
        onRewardEarned: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        if (isAdFree) {
            onRewardEarned()
            return
        }
        if (!consentManager.canRequestAds.value || activity == null) {
            onUnavailable("Ads are unavailable right now. Please check your privacy consent settings.")
            return
        }
        val ad = rewardedAd
        if (ad == null) {
            loadRewarded()
            onUnavailable("Ad is loading — please try again in a moment.")
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                loadRewarded()
            }

            override fun onAdFailedToShowFullScreenContent(adError: com.google.android.gms.ads.AdError) {
                rewardedAd = null
                onUnavailable("Could not display ad right now.")
            }
        }
        ad.show(activity) {
            onRewardEarned()
        }
    }

    companion object {
        private const val TAG = "ToolVerseAds"
        private const val MIN_MILESTONES_BEFORE_INTERSTITIAL = 2
        private const val MAX_INTERSTITIALS_PER_SESSION = 3
        private const val INTERSTITIAL_COOLDOWN_MS = 180_000L // 3 minutes
    }
}

/**
 * Single collapsible anchored banner slot designed strictly for non-workspace views
 * (Explore / Account). Never overlaps tool canvases, editors, or bottom navigation.
 */
@Composable
fun CollapsibleBannerAdSlot(
    canRequestAds: Boolean,
    isAdFree: Boolean,
    modifier: Modifier = Modifier
) {
    if (isAdFree || !canRequestAds) return

    val context = LocalContext.current
    var adLoaded by remember { mutableStateOf(false) }
    var adFailed by remember { mutableStateOf(false) }

    val adView = remember(context) {
        AdView(context).apply {
            adUnitId = AdUnitConfig.bannerUnitId
            val displayMetrics = context.resources.displayMetrics
            val adWidthDp = (displayMetrics.widthPixels / displayMetrics.density).toInt().coerceAtLeast(320)
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidthDp))
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    adLoaded = true
                    adFailed = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    adFailed = true
                    adLoaded = false
                    Log.w("ToolVerseAds", "Banner failed to load: ${error.message}")
                }
            }
        }
    }

    DisposableEffect(adView) {
        val extras = Bundle().apply { putString("collapsible", "bottom") }
        val request = AdRequest.Builder()
            .addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
            .build()
        try {
            adView.loadAd(request)
        } catch (e: Exception) {
            adFailed = true
            Log.w("ToolVerseAds", "Banner load threw: ${e.message}")
        }
        onDispose {
            try {
                adView.destroy()
            } catch (_: Exception) {
            }
        }
    }

    if (adFailed) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("collapsible_banner_ad_slot"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ads_banner_label),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (adLoaded) 50.dp else 56.dp),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { adView },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
