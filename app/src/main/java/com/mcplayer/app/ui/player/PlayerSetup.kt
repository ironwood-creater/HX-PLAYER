package com.mcplayer.app.ui.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory

/*
 * How MC Player sets up ExoPlayer. The player screen and the tests
 * (FormatPlaybackTest, FfmpegAudioDecodingTest) use these same settings.
 */

/** Milliseconds skipped by the rewind / fast-forward buttons. */
const val SEEK_STEP_MS = 10_000L

/**
 * Chooses the decoders ("renderers") for each part of a video:
 *  - The phone's own decoders first (fast, hardware). If one fails, the next
 *    one is tried, ending with software decoders ("decoder fallback").
 *  - FFmpeg for sound formats the phone can't play (AC3, E-AC3, DTS, TrueHD...).
 *    EXTENSION_RENDERER_MODE_ON puts FFmpeg AFTER the phone's decoders, so
 *    it's only used when needed.
 */
@OptIn(UnstableApi::class)
open class McRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    init {
        setExtensionRendererMode(EXTENSION_RENDERER_MODE_ON)
        setEnableDecoderFallback(true)
    }
}

/**
 * Reads video files: MP4, MKV, WebM, AVI, MOV, 3GP, FLV, TS and more.
 * Also turns on fast seeking in files without an index (some MP3, AAC and
 * AMR audio) and DTS sound in Blu-ray .m2ts files.
 */
@OptIn(UnstableApi::class)
fun mcMediaSourceFactory(context: Context): MediaSource.Factory {
    val extractorsFactory = DefaultExtractorsFactory()
        .setConstantBitrateSeekingEnabled(true)
        .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS)
    return DefaultMediaSourceFactory(context, extractorsFactory)
}

/**
 * Builds the player. Besides the settings above, it pauses for phone calls
 * and other apps' sound ("audio focus") and when headphones are unplugged.
 */
@OptIn(UnstableApi::class)
fun buildMcPlayer(context: Context): ExoPlayer {
    val audioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()
    return ExoPlayer.Builder(context, McRenderersFactory(context))
        .setMediaSourceFactory(mcMediaSourceFactory(context))
        .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
        .setHandleAudioBecomingNoisy(true)
        .setSeekBackIncrementMs(SEEK_STEP_MS)
        .setSeekForwardIncrementMs(SEEK_STEP_MS)
        .build()
}
