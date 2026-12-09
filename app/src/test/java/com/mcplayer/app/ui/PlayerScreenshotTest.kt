package com.mcplayer.app.ui

import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.mcplayer.app.ui.about.AboutScreen
import com.mcplayer.app.ui.player.PlaybackErrorKind
import com.mcplayer.app.ui.player.PlaybackNotice
import com.mcplayer.app.ui.player.PlayerActions
import com.mcplayer.app.ui.player.PlayerContent
import com.mcplayer.app.ui.player.PlayerUiState
import com.mcplayer.app.ui.theme.McTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Pictures of the video player (on a phone turned sideways) and the About
 * screen, saved to app/src/test/screenshots/. See ScreenshotTest for how to record them.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val playing = PlayerUiState(
        title = "Holiday in the mountains 2025",
        showPlayButton = false,
        isPlaying = true,
        isBuffering = false,
        durationMs = 754_000,
        videoWidth = 1920,
        videoHeight = 1080,
    )

    private val noActions = PlayerActions({}, {}, {}, {}, {}, {}, {}, {})

    private fun player(state: PlayerUiState, showControls: Boolean = true, positionMs: Long = 263_000) {
        // Stop the clock so the controls don't hide themselves before the picture is taken.
        compose.mainClock.autoAdvance = false
        compose.setContent {
            McTheme(darkTheme = true) {
                PlayerContent(
                    state = state,
                    positionMs = { positionMs },
                    actions = noActions,
                    videoSurface = { modifier ->
                        // A sample picture stands in for the video.
                        Image(
                            bitmap = SampleLibrary.fakePicture(4, 1600, 900).asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = modifier,
                        )
                    },
                    initiallyShowControls = showControls,
                )
            }
        }
        compose.mainClock.advanceTimeBy(500)
    }

    private fun save(name: String) = compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerControls() {
        player(playing)
        save("10_player_controls")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPausedNearTheEnd() {
        player(playing.copy(showPlayButton = true, isPlaying = false), positionMs = 721_000)
        save("11_player_paused")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerSoundNotice() {
        player(playing.copy(notice = PlaybackNotice.NoSound("DTS")), showControls = false)
        save("12_player_notice")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerError() {
        player(
            PlayerUiState(
                title = "old-recording.wmv",
                showPlayButton = true,
                isBuffering = false,
                error = PlaybackErrorKind.UnsupportedFile,
                errorCode = "ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED",
            ),
        )
        save("13_player_error")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun about() {
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                McTheme {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        AboutScreen(onBack = {}, onLicenseClick = {})
                    }
                }
            }
        }
        save("14_about_licenses")
    }
}
