package com.mcplayer.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class FormattersTest {

    @Test
    fun formatDuration_minutesAndHours() {
        assertEquals("0:00", formatDuration(0, Locale.US))
        assertEquals("0:59", formatDuration(59_999, Locale.US))
        assertEquals("4:05", formatDuration(245_000, Locale.US))
        assertEquals("1:02:03", formatDuration(3_723_000, Locale.US))
        assertEquals("0:00", formatDuration(-5_000, Locale.US)) // never negative
    }

    @Test
    fun resolutionLabel_commonSizes() {
        assertEquals("4K", resolutionLabel(3840, 2160))
        assertEquals("1080p", resolutionLabel(1920, 1080))
        assertEquals("1080p", resolutionLabel(1080, 1920)) // portrait phone video
        assertEquals("1080p", resolutionLabel(1920, 800)) // wide cinema crop
        assertEquals("720p", resolutionLabel(1280, 720))
        assertEquals("480p", resolutionLabel(854, 480))
        assertEquals("240p", resolutionLabel(320, 240))
        assertEquals("8K", resolutionLabel(7680, 4320))
        assertNull(resolutionLabel(0, 0))
    }

    @Test
    fun photoSizeLabel_showsPixelsOrNothing() {
        assertEquals("4032 × 3024", photoSizeLabel(4032, 3024, Locale.US))
        assertNull(photoSizeLabel(0, 3024, Locale.US))
    }
}
