package com.mcplayer.app.ui.player

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What to play: the file's address, the name to show, and where it was opened from. */
data class PlaybackSource(
    val uri: Uri,
    val title: String,
    /** True when opened from MC Player's own library (not "Open with" from another app). */
    val fromLibrary: Boolean,
)

/** Everything the player screen shows, as plain values. */
data class PlayerUiState(
    val title: String = "",
    /** True when the big button should show "play" (paused, ended or not started). */
    val showPlayButton: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isEnded: Boolean = false,
    val durationMs: Long = 0L,
    /** Width / height of the picture as shown, or 0 if not known yet (or sound only). */
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val pixelRatio: Float = 1f,
    val error: PlaybackErrorKind? = null,
    /** ExoPlayer's technical error name, shown small under the message (helps with support). */
    val errorCode: String? = null,
    val notice: PlaybackNotice? = null,
)

/**
 * Owns the video player (ExoPlayer) for the player screen.
 *
 * A ViewModel survives screen rotation, so the video keeps playing smoothly
 * when the phone turns. The player is released when the screen closes for good.
 */
@OptIn(UnstableApi::class)
class PlayerViewModel(
    application: Application,
    /** The playback engine. The screen draws its picture with a PlayerView. (Tests pass their own.) */
    val player: ExoPlayer = buildMcPlayer(application),
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var currentUri: Uri? = null
    private var resumeWhenVisible = false
    private val watchTime = WatchTimeCounter()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            watchTime.onPlayingChanged(isPlaying, SystemClock.elapsedRealtime())
        }

        // Called once after any group of changes: refresh everything the screen shows.
        override fun onEvents(player: Player, events: Player.Events) = publishState()
    }

    init {
        player.addListener(listener)
    }

    /**
     * Starts playing [source]. Opening the same file again (e.g. after the
     * screen was recreated) does nothing, so playback isn't interrupted.
     */
    fun open(source: PlaybackSource) {
        if (source.uri == currentUri) return
        currentUri = source.uri
        _uiState.update { PlayerUiState(title = source.title) }
        player.setMediaItem(MediaItem.fromUri(source.uri))
        player.prepare()
        player.playWhenReady = true
    }

    /** The big play/pause button. Also restarts a finished video and retries after an error. */
    fun playPause() {
        Util.handlePlayPauseButtonAction(player)
    }

    fun pause() = player.pause()

    fun seekBack() = player.seekBack()

    fun seekForward() = player.seekForward()

    /** Current position in milliseconds (read often while the seek bar is visible). */
    fun positionMs(): Long = player.currentPosition

    /**
     * Seek bar dragging. While the finger moves, "scrubbing mode" shows frames
     * as fast as possible; when it lifts, the player lands exactly on [positionMs].
     */
    fun startScrubbing() = player.setScrubbingModeEnabled(true)

    fun scrubTo(positionMs: Long) = player.seekTo(positionMs)

    fun stopScrubbing(positionMs: Long) {
        player.seekTo(positionMs)
        player.setScrubbingModeEnabled(false)
    }

    /** "Try again" after an error. */
    fun retry() {
        player.prepare()
        player.play()
    }

    /** The app went to the background: pause, and remember whether to continue later. */
    fun onHidden() {
        resumeWhenVisible = player.playWhenReady && player.playbackState != Player.STATE_ENDED
        player.pause()
    }

    /** The app is visible again: continue if it was playing before. */
    fun onVisible() {
        if (resumeWhenVisible) player.play()
        resumeWhenVisible = false
    }

    /** How long this video has really been playing (for the full-screen ad rule). */
    fun watchedMs(): Long = watchTime.watchedMs(SystemClock.elapsedRealtime())

    private fun publishState() {
        val videoSize = player.videoSize
        val error = player.playerError
        _uiState.update { state ->
            state.copy(
                showPlayButton = Util.shouldShowPlayButton(player),
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                isEnded = player.playbackState == Player.STATE_ENDED,
                durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L,
                videoWidth = videoSize.width,
                videoHeight = videoSize.height,
                pixelRatio = videoSize.pixelWidthHeightRatio,
                error = error?.let { playbackErrorKind(it.errorCode) },
                errorCode = error?.errorCodeName,
                notice = playbackNotice(player.currentTracks),
            )
        }
    }

    override fun onCleared() {
        player.removeListener(listener)
        player.release()
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PlayerViewModel(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!)
            }
        }
    }
}
