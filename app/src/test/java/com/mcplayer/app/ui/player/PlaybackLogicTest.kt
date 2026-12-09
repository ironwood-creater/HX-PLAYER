package com.mcplayer.app.ui.player

import android.content.pm.ActivityInfo
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.collect.ImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Plain logic of the player: error messages, notices, screen turning, watch time. */
@RunWith(AndroidJUnit4::class)
class PlaybackLogicTest {

    @Test
    fun errorCodes_becomePlainLanguageKinds() {
        assertEquals(PlaybackErrorKind.NotFound, playbackErrorKind(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND))
        assertEquals(PlaybackErrorKind.NoPermission, playbackErrorKind(PlaybackException.ERROR_CODE_IO_NO_PERMISSION))
        assertEquals(
            PlaybackErrorKind.UnsupportedFile,
            playbackErrorKind(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED),
        )
        assertEquals(
            PlaybackErrorKind.UnsupportedFormat,
            playbackErrorKind(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED),
        )
        assertEquals(PlaybackErrorKind.AudioOutput, playbackErrorKind(PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED))
        assertEquals(PlaybackErrorKind.Other, playbackErrorKind(PlaybackException.ERROR_CODE_UNSPECIFIED))
    }

    @Test
    fun notice_whenThePictureCantBeShown() {
        val tracks = tracksOf(
            track(C.TRACK_TYPE_VIDEO, MimeTypes.VIDEO_H265, supported = false),
            track(C.TRACK_TYPE_AUDIO, MimeTypes.AUDIO_AAC, supported = true),
        )
        assertEquals(PlaybackNotice.NoPicture("HEVC"), playbackNotice(tracks))
    }

    @Test
    fun notice_whenNoSoundTrackCanPlay() {
        val tracks = tracksOf(
            track(C.TRACK_TYPE_VIDEO, MimeTypes.VIDEO_H264, supported = true),
            track(C.TRACK_TYPE_AUDIO, MimeTypes.AUDIO_DTS, supported = false),
            track(C.TRACK_TYPE_AUDIO, MimeTypes.AUDIO_TRUEHD, supported = false),
        )
        assertEquals(PlaybackNotice.NoSound("DTS"), playbackNotice(tracks))
    }

    @Test
    fun noNotice_whenOneSoundTrackOfSeveralWorks() {
        val tracks = tracksOf(
            track(C.TRACK_TYPE_VIDEO, MimeTypes.VIDEO_H264, supported = true),
            track(C.TRACK_TYPE_AUDIO, MimeTypes.AUDIO_DTS, supported = false),
            track(C.TRACK_TYPE_AUDIO, MimeTypes.AUDIO_AAC, supported = true),
        )
        assertNull(playbackNotice(tracks))
    }

    @Test
    fun noNotice_forVideoBiggerThanThePhoneOfficiallySupports() {
        val tracks = tracksOf(
            track(C.TRACK_TYPE_VIDEO, MimeTypes.VIDEO_H265, support = C.FORMAT_EXCEEDS_CAPABILITIES),
            track(C.TRACK_TYPE_AUDIO, MimeTypes.AUDIO_AAC, supported = true),
        )
        assertNull(playbackNotice(tracks))
    }

    @Test
    fun noNotice_forSoundOnlyFiles() {
        assertNull(playbackNotice(tracksOf(track(C.TRACK_TYPE_AUDIO, MimeTypes.AUDIO_MPEG, supported = true))))
    }

    @Test
    fun formatNames_arePlain() {
        assertEquals("H.264", formatName(MimeTypes.VIDEO_H264))
        assertEquals("Dolby Digital (AC3)", formatName(MimeTypes.AUDIO_AC3))
        assertEquals("MATROSKA", formatName("video/x-matroska"))
        assertEquals("?", formatName(null))
    }

    @Test
    fun screenTurns_toMatchTheVideo() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, screenOrientationFor(1920, 1080))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT, screenOrientationFor(1080, 1920))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screenOrientationFor(1080, 1080))
        // Not known yet (or sound only): leave the screen as it is.
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screenOrientationFor(0, 0))
        // Old DVD-style video stored 720 x 576 with wide pixels: shown wide.
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, screenOrientationFor(720, 576, pixelRatio = 1.42f))
        // Stored narrow but meant to be shown even narrower stays portrait.
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT, screenOrientationFor(1000, 1000, pixelRatio = 0.75f))
    }

    @Test
    fun watchTime_countsOnlyPlayingTime() {
        val counter = WatchTimeCounter()
        counter.onPlayingChanged(true, nowMs = 1_000)
        counter.onPlayingChanged(false, nowMs = 21_000) // played 20 s
        counter.onPlayingChanged(false, nowMs = 25_000) // still paused: no change
        counter.onPlayingChanged(true, nowMs = 60_000) // 35 s paused: not counted
        assertEquals(30_000, counter.watchedMs(nowMs = 70_000)) // 20 s + 10 s
        counter.onPlayingChanged(true, nowMs = 70_000) // already playing: no change
        assertEquals(35_000, counter.watchedMs(nowMs = 75_000))
    }

    private fun track(
        type: Int,
        mimeType: String,
        supported: Boolean = false,
        support: Int = if (supported) C.FORMAT_HANDLED else C.FORMAT_UNSUPPORTED_SUBTYPE,
    ): Tracks.Group {
        val format = Format.Builder().setSampleMimeType(mimeType).build()
        val selected = support != C.FORMAT_UNSUPPORTED_SUBTYPE
        return Tracks.Group(TrackGroup(format), false, intArrayOf(support), booleanArrayOf(selected))
            .also { check(it.type == type) { "expected type $type for $mimeType" } }
    }

    private fun tracksOf(vararg groups: Tracks.Group) = Tracks(ImmutableList.copyOf(groups))
}
