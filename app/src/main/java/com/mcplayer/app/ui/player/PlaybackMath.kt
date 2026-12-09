package com.mcplayer.app.ui.player

import android.content.pm.ActivityInfo

/*
 * Small calculations used by the player, kept apart from Android so unit tests
 * can check them (see PlaybackMathTest).
 */

/**
 * Which way the screen should turn for a video of this shape.
 *
 * Wide videos play in landscape (either side, following the phone's sensor),
 * tall videos in portrait. Square videos, or a size that isn't known yet,
 * leave the screen as it is.
 *
 * @param pixelRatio width / height of one pixel (almost always 1).
 */
fun screenOrientationFor(width: Int, height: Int, pixelRatio: Float = 1f): Int {
    if (width <= 0 || height <= 0) return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    val shownWidth = width * pixelRatio
    return when {
        shownWidth > height -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        shownWidth < height -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}

/**
 * Adds up how long a video has really been playing (paused time doesn't
 * count). The full-screen ad uses this to show only after a real watch.
 *
 * Times come from a clock that never jumps, like SystemClock.elapsedRealtime().
 */
class WatchTimeCounter {
    private var totalMs = 0L
    private var playingSinceMs: Long? = null

    /** Call whenever playback starts or stops. */
    fun onPlayingChanged(isPlaying: Boolean, nowMs: Long) {
        val since = playingSinceMs
        if (isPlaying && since == null) {
            playingSinceMs = nowMs
        } else if (!isPlaying && since != null) {
            totalMs += (nowMs - since).coerceAtLeast(0)
            playingSinceMs = null
        }
    }

    /** Total time spent playing, up to [nowMs]. */
    fun watchedMs(nowMs: Long): Long =
        totalMs + (playingSinceMs?.let { (nowMs - it).coerceAtLeast(0) } ?: 0L)
}
