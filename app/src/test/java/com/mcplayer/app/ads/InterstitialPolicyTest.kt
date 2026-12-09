package com.mcplayer.app.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules for when the full-screen ad may appear after a video. */
class InterstitialPolicyTest {

    private val policy = InterstitialPolicy(minWatchMs = 30_000, minIntervalMs = 180_000, maxAdAgeMs = 3_300_000)
    private val minute = 60_000L

    @Test
    fun firstAd_afterARealWatch() {
        assertTrue(policy.shouldShow(nowMs = 10 * minute, lastShownAtMs = null, loadedAtMs = 9 * minute, watchedMs = 45_000))
    }

    @Test
    fun noAd_afterAQuickPeek() {
        assertFalse(policy.shouldShow(nowMs = 10 * minute, lastShownAtMs = null, loadedAtMs = 9 * minute, watchedMs = 10_000))
    }

    @Test
    fun atMostOneAdEveryThreeMinutes() {
        val lastShown = 10 * minute
        assertFalse(policy.shouldShow(lastShown + 2 * minute, lastShown, loadedAtMs = lastShown, watchedMs = 90_000))
        assertTrue(policy.shouldShow(lastShown + 3 * minute, lastShown, loadedAtMs = lastShown, watchedMs = 90_000))
    }

    @Test
    fun oldAds_areNotShown() {
        val loaded = 0L
        assertTrue(policy.isExpired(loadedAtMs = loaded, nowMs = 55 * minute))
        assertFalse(policy.shouldShow(nowMs = 56 * minute, lastShownAtMs = null, loadedAtMs = loaded, watchedMs = 90_000))
        assertFalse(policy.isExpired(loadedAtMs = loaded, nowMs = 54 * minute))
    }
}
