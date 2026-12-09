package com.mcplayer.app.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.mcplayer.app.BuildConfig

/**
 * The rules for WHEN a full-screen ad may appear. Kept separate from the ad
 * code so they are easy to read, change and test (see InterstitialPolicyTest).
 *
 * An ad shows when a video is closed (Back, or the video ends) only if:
 *  - the person really watched for at least [minWatchMs] (no ad after a quick peek),
 *  - at least [minIntervalMs] passed since the last full-screen ad,
 *  - the loaded ad is younger than [maxAdAgeMs] (Google says ads expire after 1 hour).
 */
class InterstitialPolicy(
    val minWatchMs: Long = 30_000,
    val minIntervalMs: Long = 3 * 60_000,
    val maxAdAgeMs: Long = 55 * 60_000,
) {
    fun isExpired(loadedAtMs: Long, nowMs: Long): Boolean = nowMs - loadedAtMs >= maxAdAgeMs

    fun shouldShow(nowMs: Long, lastShownAtMs: Long?, loadedAtMs: Long, watchedMs: Long): Boolean =
        watchedMs >= minWatchMs &&
            !isExpired(loadedAtMs, nowMs) &&
            (lastShownAtMs == null || nowMs - lastShownAtMs >= minIntervalMs)
}

/**
 * Loads and shows the full-screen ("interstitial") ad that may appear after a video.
 *
 * - [preload] is called when a video opens, so the ad is ready by the time
 *   the video closes and nobody waits for it.
 * - [showIfAllowed] is called when the video closes.
 *
 * Videos opened from another app ("Open with MC Player") never show this ad:
 * people expect to go straight back to that app.
 *
 * One instance lives in AppContainer for the whole app, so the "at most one ad
 * every 3 minutes" rule works across videos.
 */
class InterstitialAdController(
    context: Context,
    private val adsManager: AdsManager,
    private val policy: InterstitialPolicy = InterstitialPolicy(),
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
    private val appContext = context.applicationContext
    private var ad: InterstitialAd? = null
    private var loadedAtMs = 0L
    private var loading = false
    private var lastShownAtMs: Long? = null

    /** Starts loading an ad in the background, if ads are allowed and none is ready. */
    fun preload() {
        if (!adsManager.canShowAds.value || loading) return
        if (ad != null && !policy.isExpired(loadedAtMs, clock())) return
        ad = null
        loading = true
        InterstitialAd.load(
            appContext,
            BuildConfig.ADMOB_INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(loadedAd: InterstitialAd) {
                    ad = loadedAd
                    loadedAtMs = clock()
                    loading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    // No ad this time (no network, no ad available...). That's fine.
                    loading = false
                }
            },
        )
    }

    /**
     * Shows the ad if one is ready and [InterstitialPolicy] allows it.
     *
     * @param watchedMs how long the video was actually playing.
     * @param onClosed called when the ad closes (only if this returns true).
     * @return true if the ad is showing, false if not (then nothing else happens).
     */
    fun showIfAllowed(activity: Activity, watchedMs: Long, onClosed: () -> Unit): Boolean {
        val readyAd = ad ?: return false
        val now = clock()
        if (!policy.shouldShow(now, lastShownAtMs, loadedAtMs, watchedMs)) return false

        ad = null // each ad can be shown only once
        lastShownAtMs = now
        readyAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = onClosed()
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                lastShownAtMs = null // it never appeared, so it doesn't count
                onClosed()
            }
        }
        readyAd.setImmersiveMode(true)
        readyAd.show(activity)
        return true
    }
}
