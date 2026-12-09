package com.mcplayer.app.ui.player

import android.content.Context
import android.media.MediaCodecInfo
import android.net.Uri
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.ShadowMediaCodecConfig
import androidx.media3.test.utils.robolectric.ShadowMediaCodecConfig.CodecInfo
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import androidx.test.core.app.ApplicationProvider
import com.google.common.collect.ImmutableList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

/**
 * Plays a small sample of every supported file type (app/src/test/resources/media)
 * from start to end with MC Player's real player settings, then seeks back
 * into the middle and plays to the end again.
 *
 * This checks that each file type is read correctly (picture and sound tracks
 * found, the right length, seeking works). The decoders here are Robolectric
 * stand-ins; real decoding of AC3 / DTS is checked in FfmpegAudioDecodingTest,
 * and on a phone.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
class FormatPlaybackTest(
    private val fileName: String,
    private val videoMimeType: String,
    private val audioMimeType: String,
) {
    /** Pretend decoders for common formats, like a typical phone has. */
    @get:Rule
    val codecs: ShadowMediaCodecConfig = ShadowMediaCodecConfig.withAllDefaultSupportedCodecs()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var player: ExoPlayer
    private var videoFormat: Format? = null
    private var audioFormat: Format? = null

    @Before
    fun setUp() {
        // Older video formats phones also decode (used by AVI and 3GP samples).
        val yuv = ImmutableList.of(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        codecs.addDecoders(
            CodecInfo("c2.android.h263.decoder", MimeTypes.VIDEO_H263, ImmutableList.of(), yuv),
            CodecInfo("c2.android.mpeg4.decoder", MimeTypes.VIDEO_MP4V, ImmutableList.of(), yuv),
        )
        player = TestExoPlayerBuilder(context)
            .setRenderersFactory(McRenderersFactory(context))
            .setMediaSourceFactory(mcMediaSourceFactory(context))
            .build()
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onVideoInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?,
            ) {
                videoFormat = format
            }

            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?,
            ) {
                audioFormat = format
            }
        })
    }

    @After
    fun tearDown() = player.release()

    @Test
    fun playsToTheEnd_thenSeeksAndPlaysAgain() {
        player.setMediaItem(MediaItem.fromUri(sampleUri(fileName)))
        player.prepare()
        player.play()
        TestPlayerRunHelper.advance(player).untilState(Player.STATE_ENDED)

        assertEquals("picture format", videoMimeType, videoFormat?.sampleMimeType)
        assertEquals("sound format", audioMimeType, audioFormat?.sampleMimeType)
        // The samples are 2 seconds long.
        assertTrue("length was ${player.duration} ms", player.duration in 1_800L..2_300L)

        // Seek into the middle and play to the end again.
        player.seekTo(1_000)
        player.play()
        TestPlayerRunHelper.advance(player).untilState(Player.STATE_ENDED)
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun samples(): List<Array<String>> = listOf(
            arrayOf("mp4_h264_aac.mp4", MimeTypes.VIDEO_H264, MimeTypes.AUDIO_AAC),
            arrayOf("mp4_h264_ac3.mp4", MimeTypes.VIDEO_H264, MimeTypes.AUDIO_AC3),
            arrayOf("mkv_h264_ac3_5.1.mkv", MimeTypes.VIDEO_H264, MimeTypes.AUDIO_AC3),
            arrayOf("mkv_h264_eac3.mkv", MimeTypes.VIDEO_H264, MimeTypes.AUDIO_E_AC3),
            arrayOf("mov_h264_aac.mov", MimeTypes.VIDEO_H264, MimeTypes.AUDIO_AAC),
            arrayOf("avi_mpeg4_mp3.avi", MimeTypes.VIDEO_MP4V, MimeTypes.AUDIO_MPEG),
            arrayOf("webm_vp9_opus.webm", MimeTypes.VIDEO_VP9, MimeTypes.AUDIO_OPUS),
            arrayOf("flv_h264_aac.flv", MimeTypes.VIDEO_H264, MimeTypes.AUDIO_AAC),
            arrayOf("3gp_h263_aac.3gp", MimeTypes.VIDEO_H263, MimeTypes.AUDIO_AAC),
            arrayOf("ts_h264_ac3.ts", MimeTypes.VIDEO_H264, MimeTypes.AUDIO_AC3),
        )
    }
}

/** The address of a sample file in app/src/test/resources/media. */
fun sampleUri(fileName: String): Uri {
    val url = checkNotNull(FormatPlaybackTest::class.java.classLoader?.getResource("media/$fileName")) {
        "Missing test file media/$fileName"
    }
    return Uri.parse(url.toString())
}
