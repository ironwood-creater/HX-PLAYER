package com.mcplayer.app.util

import java.util.Locale

/*
 * Small helpers that turn numbers into short labels for the screen.
 * Plain Kotlin, covered by FormattersTest.
 */

/**
 * Formats a duration as "4:05" or "1:02:03".
 * Uses the phone's language for the digits (Arabic phones get Arabic digits).
 */
fun formatDuration(durationMs: Long, locale: Locale = Locale.getDefault()): String {
    val totalSeconds = (durationMs.coerceAtLeast(0) / 1000)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(locale, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(locale, "%d:%02d", minutes, seconds)
    }
}

/**
 * Turns a picture size into a familiar label: "4K", "1080p", "720p"...
 * Works for portrait (phone) videos too, and for wide cinema crops like 1920x800.
 * Returns null when the size is unknown.
 */
fun resolutionLabel(width: Int, height: Int): String? {
    val short = minOf(width, height)
    val long = maxOf(width, height)
    if (short <= 0) return null
    return when {
        short >= 4320 || long >= 7680 -> "8K"
        short >= 2160 || long >= 3840 -> "4K"
        short >= 1440 || long >= 2560 -> "1440p"
        short >= 1080 || long >= 1920 -> "1080p"
        short >= 720 || long >= 1280 -> "720p"
        short >= 480 -> "480p"
        short >= 360 -> "360p"
        else -> "${short}p"
    }
}

/**
 * A photo's size in pixels, e.g. "4032 × 3024". Returns null when unknown.
 */
fun photoSizeLabel(width: Int, height: Int, locale: Locale = Locale.getDefault()): String? =
    if (width > 0 && height > 0) String.format(locale, "%d × %d", width, height) else null
