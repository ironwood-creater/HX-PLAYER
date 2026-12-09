package com.mcplayer.app.ui.player

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.ShadowMediaCodecConfig
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File

/**
 * Runs the real [PlayerViewModel] (the player screen's brain) on sample files:
 * a normal video, a file type MC Player can't play, and a missing file.
 */
@RunWith(AndroidJUnit4::class)
class PlayerViewModelTest {

    @get:Rule
    val codecs: ShadowMediaCodecConfig = ShadowMediaCodecConfig.withAllDefaultSupportedCodecs()

    private val app = ApplicationProvider.getApplicationContext<Application>()

    // MC Player's player settings, with the test clock Robolectric needs.
    private val viewModel = PlayerViewModel(
        app,
        TestExoPlayerBuilder(app)
            .setRenderersFactory(McRenderersFactory(app))
            .setMediaSourceFactory(mcMediaSourceFactory(app))
            .setSeekBackIncrementMs(SEEK_STEP_MS)
            .setSeekForwardIncrementMs(SEEK_STEP_MS)
            .build(),
    )

    @After
    fun tearDown() = viewModel.player.release()

    private fun open(uri: Uri) = viewModel.open(PlaybackSource(uri, title = "Sample", fromLibrary = true))

    /** Runs the player until [condition], then delivers its pending "something changed" summary to the ViewModel. */
    private fun runUntil(condition: TestPlayerRunHelper.ExoPlayerRunResult.() -> Unit) {
        TestPlayerRunHelper.advance(viewModel.player).condition()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun normalVideo_playsToTheEnd() {
        open(sampleUri("mp4_h264_aac.mp4"))
        runUntil { untilState(Player.STATE_ENDED) }

        val state = viewModel.uiState.value
        assertEquals("Sample", state.title)
        assertTrue(state.isEnded)
        assertNull(state.error)
        assertNull(state.notice)
        assertTrue("length was ${state.durationMs}", state.durationMs in 1_800L..2_300L)
        assertTrue("watched ${viewModel.watchedMs()} ms", viewModel.watchedMs() > 0)
    }

    @Test
    fun unsupportedFileType_showsAFriendlyError() {
        open(sampleUri("unsupported_wmv2.wmv"))
        runUntil { untilPlayerError() }

        assertEquals(PlaybackErrorKind.UnsupportedFile, viewModel.uiState.value.error)
    }

    @Test
    fun missingFile_saysItCantBeFound() {
        open(Uri.fromFile(File("/sdcard/Movies/deleted-video.mp4")))
        runUntil { untilPlayerError() }

        assertEquals(PlaybackErrorKind.NotFound, viewModel.uiState.value.error)
    }

    @Test
    fun openingTheSameVideoAgain_doesNotRestartIt() {
        val uri = sampleUri("mp4_h264_aac.mp4")
        open(uri)
        runUntil { untilState(Player.STATE_READY) }
        viewModel.player.seekTo(1_000)

        open(uri) // e.g. the screen was recreated
        assertEquals(1_000L, viewModel.player.currentPosition)
    }

    @Test
    fun seekButtons_jump10Seconds() {
        val player = buildMcPlayer(app)
        assertEquals(10_000L, player.seekBackIncrement)
        assertEquals(10_000L, player.seekForwardIncrement)
        assertEquals(C.USAGE_MEDIA, player.audioAttributes.usage)
        player.release()
    }

    @Test
    fun leavingTheApp_pauses_andComingBack_continues() {
        open(sampleUri("mp4_h264_aac.mp4"))
        runUntil { untilState(Player.STATE_READY) }

        viewModel.onHidden()
        assertFalse(viewModel.player.playWhenReady)
        viewModel.onVisible()
        assertTrue(viewModel.player.playWhenReady)
    }
}
