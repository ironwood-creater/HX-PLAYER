package com.mcplayer.app.ui.player

import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.mcplayer.app.R
import com.mcplayer.app.util.formatDuration
import kotlinx.coroutines.delay

/** How long the controls stay on screen after the last touch, while playing. */
private const val CONTROLS_TIMEOUT_MS = 3_500L

/** How long a notice ("Sound only...") stays on screen. */
private const val NOTICE_MS = 6_000L

/** How often the seek bar and time move while the controls are visible. */
private const val POSITION_UPDATE_MS = 200L

/**
 * The player screen, connected to its [PlayerViewModel].
 * [onClose] is called for the Back button and when the video ends.
 */
@Composable
fun PlayerScreen(viewModel: PlayerViewModel, onClose: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Back to the library when the video finishes (like most video players).
    val currentOnClose by rememberUpdatedState(onClose)
    LaunchedEffect(state.isEnded) {
        if (state.isEnded) currentOnClose()
    }

    // Keep the display on while the video plays (and let it sleep when paused).
    val view = LocalView.current
    DisposableEffect(view, state.isPlaying) {
        view.keepScreenOn = state.isPlaying
        onDispose { view.keepScreenOn = false }
    }

    PlayerContent(
        state = state,
        positionMs = viewModel::positionMs,
        actions = PlayerActions(
            onBack = onClose,
            onPlayPause = viewModel::playPause,
            onSeekBack = viewModel::seekBack,
            onSeekForward = viewModel::seekForward,
            onScrubStart = viewModel::startScrubbing,
            onScrub = viewModel::scrubTo,
            onScrubEnd = viewModel::stopScrubbing,
            onRetry = viewModel::retry,
        ),
        videoSurface = { modifier -> VideoSurface(viewModel.player, modifier) },
    )
}

/** Everything the controls can ask the player to do. */
class PlayerActions(
    val onBack: () -> Unit,
    val onPlayPause: () -> Unit,
    val onSeekBack: () -> Unit,
    val onSeekForward: () -> Unit,
    val onScrubStart: () -> Unit,
    val onScrub: (Long) -> Unit,
    val onScrubEnd: (Long) -> Unit,
    val onRetry: () -> Unit,
)

/**
 * The player screen's layout, without the real player (so screenshot tests
 * can draw it with made-up values).
 *
 * Layers, bottom to top: the video, a full-screen touch area (tap = show or
 * hide the controls), then the controls and messages.
 */
@Composable
fun PlayerContent(
    state: PlayerUiState,
    positionMs: () -> Long,
    actions: PlayerActions,
    videoSurface: @Composable (Modifier) -> Unit,
    initiallyShowControls: Boolean = true,
) {
    var controlsVisible by rememberSaveable { mutableStateOf(initiallyShowControls) }
    // Changes on every touch of the controls, restarting the hide timer.
    var touchCount by remember { mutableIntStateOf(0) }
    var scrubbing by remember { mutableStateOf(false) }
    val showControls = controlsVisible || state.error != null

    // Hide the controls a few seconds after the last touch, but only while playing.
    LaunchedEffect(controlsVisible, state.isPlaying, touchCount, scrubbing) {
        if (controlsVisible && state.isPlaying && !scrubbing) {
            delay(CONTROLS_TIMEOUT_MS)
            controlsVisible = false
        }
    }

    // A tap on a control counts as activity, so the controls stay up.
    fun touched(action: () -> Unit): () -> Unit = {
        touchCount++
        action()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        videoSurface(Modifier.fillMaxSize())

        // Tap anywhere on the video to show or hide the controls.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { controlsVisible = !controlsVisible })
                },
        )

        // A spinner while the video is loading (and the controls are hidden).
        if (state.isBuffering && state.error == null && !showControls) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(250)),
        ) {
            ControlsOverlay(
                state = state,
                positionMs = positionMs,
                onBack = actions.onBack,
                onPlayPause = touched(actions.onPlayPause),
                onSeekBack = touched(actions.onSeekBack),
                onSeekForward = touched(actions.onSeekForward),
                onScrubStart = {
                    scrubbing = true
                    actions.onScrubStart()
                },
                onScrub = actions.onScrub,
                onScrubEnd = { position ->
                    scrubbing = false
                    touchCount++
                    actions.onScrubEnd(position)
                },
            )
        }

        state.error?.let { error ->
            ErrorMessage(
                error = error,
                errorCode = state.errorCode,
                onRetry = actions.onRetry,
                onClose = actions.onBack,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        state.notice?.let { notice ->
            NoticePill(
                notice = notice,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 64.dp),
            )
        }
    }
}

/** The video picture, drawn by Media3's PlayerView (its own controls are turned off). */
@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(player: Player, modifier: Modifier) {
    if (LocalInspectionMode.current) {
        Box(modifier.background(Color.Black))
        return
    }
    AndroidView(
        factory = { context ->
            PlayerView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                useController = false // MC Player draws its own controls (below)
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(AndroidColor.BLACK)
                setKeepContentOnPlayerReset(true)
                // Fixes a flicker of the video picture inside Compose on Android 14+.
                setEnableComposeSurfaceSyncWorkaround(true)
                this.player = player
            }
        },
        onRelease = { playerView -> playerView.player = null },
        modifier = modifier,
    )
}

@Composable
private fun ControlsOverlay(
    state: PlayerUiState,
    positionMs: () -> Long,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onScrubStart: () -> Unit,
    onScrub: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        // Top: dark fade, Back button and the video's name.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = Color.White,
                )
            }
            Text(
                text = state.title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        // Middle: rewind 10 s, play / pause, forward 10 s.
        if (state.error == null) {
            CenterButtons(
                state = state,
                onPlayPause = onPlayPause,
                onSeekBack = onSeekBack,
                onSeekForward = onSeekForward,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Bottom: time, seek bar, length (hidden while an error message shows).
        if (state.error == null) SeekBar(
            durationMs = state.durationMs,
            positionMs = positionMs,
            onScrubStart = onScrubStart,
            onScrub = onScrub,
            onScrubEnd = onScrubEnd,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun CenterButtons(
    state: PlayerUiState,
    onPlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sideButtonColors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
    Row(
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        IconButton(onClick = onSeekBack, colors = sideButtonColors, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.Replay10, stringResource(R.string.action_seek_back), Modifier.size(36.dp))
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
            if (state.isBuffering && !state.showPlayButton) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(56.dp))
            } else {
                val (icon, label) = when {
                    state.isEnded -> Icons.Rounded.Replay to R.string.action_replay
                    state.showPlayButton -> Icons.Rounded.PlayArrow to R.string.action_play
                    else -> Icons.Rounded.Pause to R.string.action_pause
                }
                FilledIconButton(
                    onClick = onPlayPause,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.size(72.dp),
                ) {
                    Icon(icon, stringResource(label), Modifier.size(44.dp))
                }
            }
        }
        IconButton(onClick = onSeekForward, colors = sideButtonColors, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.Forward10, stringResource(R.string.action_seek_forward), Modifier.size(36.dp))
        }
    }
}

/**
 * Time played, the seek bar and the video's length.
 * While dragging, the picture follows the finger (see PlayerViewModel.startScrubbing).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeekBar(
    durationMs: Long,
    positionMs: () -> Long,
    onScrubStart: () -> Unit,
    onScrub: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxMs = durationMs.coerceAtLeast(1L)
    val slider = remember(maxMs) {
        SliderState(positionMs().coerceIn(0L, maxMs).toFloat(), /* steps = */ 0, 0f..maxMs.toFloat())
    }
    // Where the finger is while dragging (null when not dragging).
    var dragMs by remember { mutableStateOf<Long?>(null) }

    // Follow the video while the seek bar is on screen (and not being dragged).
    LaunchedEffect(slider) {
        while (true) {
            if (dragMs == null) slider.value = positionMs().coerceIn(0L, maxMs).toFloat()
            delay(POSITION_UPDATE_MS)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        TimeLabel(formatDuration(dragMs ?: slider.value.toLong()))
        Slider(
            state = slider,
            enabled = durationMs > 0,
            onValueChange = { value ->
                if (dragMs == null) onScrubStart()
                slider.value = value
                dragMs = value.toLong()
                onScrub(value.toLong())
            },
            onValueChangeFinished = {
                dragMs?.let(onScrubEnd)
                dragMs = null
            },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
            ),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        )
        TimeLabel(formatDuration(durationMs))
    }
}

@Composable
private fun TimeLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(min = 44.dp),
    )
}

@Composable
private fun ErrorMessage(
    error: PlaybackErrorKind,
    errorCode: String?,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .padding(24.dp)
            .widthIn(max = 420.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Icon(
                Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.size(12.dp))
            Text(
                text = stringResource(error.messageRes),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            if (errorCode != null) {
                Spacer(Modifier.size(4.dp))
                Text(
                    text = errorCode,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onClose) { Text(stringResource(R.string.player_close)) }
                Button(onClick = onRetry) { Text(stringResource(R.string.player_retry)) }
            }
        }
    }
}

/** A short message at the top, e.g. "Sound only…". Fades away after a few seconds. */
@Composable
private fun NoticePill(notice: PlaybackNotice, modifier: Modifier = Modifier) {
    var visible by remember(notice) { mutableStateOf(true) }
    LaunchedEffect(notice) {
        delay(NOTICE_MS)
        visible = false
    }
    val text = when (notice) {
        is PlaybackNotice.NoPicture -> stringResource(R.string.player_notice_no_picture, notice.formatName)
        is PlaybackNotice.NoSound -> stringResource(R.string.player_notice_no_sound, notice.formatName)
    }
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.75f),
            contentColor = Color.White,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}
