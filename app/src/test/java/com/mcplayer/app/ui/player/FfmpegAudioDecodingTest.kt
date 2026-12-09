package com.mcplayer.app.ui.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.Util
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.ShadowMediaCodecConfig
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Checks that MC Player really decodes AC3, E-AC3, DTS and TrueHD sound with
 * FFmpeg, on a "phone" that has no decoder of its own for them (like most phones).
 *
 * It uses FFmpeg built for this computer by ffmpeg/native/build_host_test_libs.sh
 * (same FFmpeg version, same decoders and the same Media3 code as on phones).
 * If those libraries haven't been built, the test is skipped.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
class FfmpegAudioDecodingTest(
    private val fileName: String,
    private val channelCount: Int,
) {
    /** A phone with an H.264 video decoder but NO decoders for these sound formats. */
    @get:Rule
    val codecs: ShadowMediaCodecConfig = ShadowMediaCodecConfig.withCodecs(
        /* decoders = */ listOf(ShadowMediaCodecConfig.CODEC_INFO_AVC),
        /* encoders = */ emptyList(),
    )

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun needsFfmpegForThisComputer() {
        assumeTrue(
            "FFmpeg test libraries not built; run ffmpeg/native/build_host_test_libs.sh",
            FfmpegLibrary.isAvailable(),
        )
    }

    @Test
    fun ffmpegDecodesTheSound() {
        val sink = SoundMeter()
        val renderersFactory = object : McRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioOutputPlaybackParams: Boolean,
            ): AudioSink = sink.wrap(super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams)!!)
        }
        val player = TestExoPlayerBuilder(context)
            .setRenderersFactory(renderersFactory)
            .setMediaSourceFactory(mcMediaSourceFactory(context))
            .build()
        var audioDecoder: String? = null
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                audioDecoder = decoderName
            }
        })

        player.setMediaItem(MediaItem.fromUri(sampleUri(fileName)))
        player.prepare()
        player.play()
        TestPlayerRunHelper.advance(player).untilState(Player.STATE_ENDED)
        player.release()

        // FFmpeg (not a phone decoder) handled the sound...
        assertTrue("sound decoder was $audioDecoder", audioDecoder.orEmpty().startsWith("ffmpeg"))
        assertEquals("channels", channelCount, sink.channelCount)
        // ...and produced the whole 2-second 440 Hz test tone (not silence).
        val seconds = sink.frames.toDouble() / sink.sampleRate
        assertTrue("decoded $seconds s of sound", seconds in 1.8..2.2)
        assertTrue("loudest sample was ${sink.peak}", sink.peak > 0.05)
    }

    /** Sits between the decoder and the speaker and measures the decoded sound. */
    private class SoundMeter {
        var channelCount = 0
        var sampleRate = 1
        var encoding = C.ENCODING_INVALID
        var frames = 0L
        var peak = 0.0

        fun wrap(sink: AudioSink): AudioSink = object : ForwardingAudioSink(sink) {
            private var lastBuffer: ByteBuffer? = null

            override fun configure(config: AudioSink.AudioSinkConfig) {
                channelCount = config.format.channelCount
                sampleRate = config.format.sampleRate
                encoding = config.format.pcmEncoding
                super.configure(config)
            }

            override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
                // The same buffer is offered again until the speaker took all of it: count it once.
                if (buffer !== lastBuffer) {
                    lastBuffer = buffer
                    measure(buffer.duplicate().order(ByteOrder.nativeOrder()))
                }
                return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
            }
        }

        private fun measure(pcm: ByteBuffer) {
            val bytesPerFrame = Util.getPcmFrameSize(encoding, channelCount)
            frames += pcm.remaining() / bytesPerFrame
            while (pcm.hasRemaining()) {
                val sample = when (encoding) {
                    C.ENCODING_PCM_FLOAT -> pcm.float.toDouble()
                    else -> pcm.short / 32768.0
                }
                peak = maxOf(peak, abs(sample))
            }
        }
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun samples(): List<Array<Any>> = listOf(
            arrayOf("mkv_h264_ac3_5.1.mkv", 6),
            arrayOf("mp4_h264_ac3.mp4", 1),
            arrayOf("ts_h264_ac3.ts", 1),
            arrayOf("mkv_h264_eac3.mkv", 1),
            arrayOf("mkv_h264_dts.mkv", 1),
            arrayOf("mkv_h264_truehd.mkv", 1),
        )
    }
}
