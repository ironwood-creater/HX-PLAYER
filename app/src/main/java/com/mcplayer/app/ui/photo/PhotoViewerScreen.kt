package com.mcplayer.app.ui.photo

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.mcplayer.app.R
import com.mcplayer.app.data.model.MediaItem
import kotlinx.coroutines.launch

/** Largest zoom: 5x. */
private const val MAX_SCALE = 5f

/** Double-tap zooms to 2.5x (and double-tap again zooms back out). */
private const val DOUBLE_TAP_SCALE = 2.5f

/**
 * Photos are shown at most 2048 pixels wide/tall. That is sharper than most
 * phone screens, yet 6x less memory than a full 12-megapixel photo, which
 * keeps swiping smooth.
 */
private const val MAX_PHOTO_PX = 2048

/**
 * Full-screen photo viewer.
 *  - Swipe left/right for the next/previous photo in the folder.
 *  - Pinch or double-tap to zoom; drag to move around a zoomed photo.
 *  - Tap once to hide or show the top bar (and the phone's status bar).
 */
@Composable
fun PhotoViewerScreen(
    photos: List<MediaItem>,
    startPhotoId: Long,
    isLoading: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        if (photos.isEmpty()) {
            if (isLoading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                // The photo was deleted while the viewer was open.
                ViewerMessage(stringResource(R.string.photo_load_failed), Modifier.align(Alignment.Center))
            }
            ViewerTopBar(title = "", position = "", onBack = onBack)
            return@Box
        }

        val startIndex = remember { photos.indexOfFirst { it.id == startPhotoId }.coerceAtLeast(0) }
        val pagerState = rememberPagerState(initialPage = startIndex) { photos.size }
        var chromeVisible by rememberSaveable { mutableStateOf(true) }
        var zoomed by remember { mutableStateOf(false) }
        SystemBarsVisible(chromeVisible)

        HorizontalPager(
            state = pagerState,
            key = { photos[it].key },
            // While zoomed in, one-finger drags move the photo instead of changing it.
            userScrollEnabled = !zoomed,
            // Get the next and previous photos ready, so swiping never waits.
            beyondViewportPageCount = 1,
            pageSpacing = 16.dp,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            ZoomablePhoto(
                item = photos[page],
                isCurrentPage = page == pagerState.settledPage,
                onTap = { chromeVisible = !chromeVisible },
                onZoomChange = { zoomed = it },
            )
        }

        AnimatedVisibility(visible = chromeVisible, enter = fadeIn(), exit = fadeOut()) {
            val current = photos[pagerState.currentPage.coerceIn(photos.indices)]
            ViewerTopBar(
                title = current.fileName,
                position = stringResource(R.string.photo_position, pagerState.currentPage + 1, photos.size),
                onBack = onBack,
            )
        }
    }
}

/** One photo that can be zoomed and moved. */
@Composable
private fun ZoomablePhoto(
    item: MediaItem,
    isCurrentPage: Boolean,
    onTap: () -> Unit,
    onZoomChange: (Boolean) -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var loadState by remember { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }
    val scope = rememberCoroutineScope()
    val currentOnTap by rememberUpdatedState(onTap)
    val zoomed = scale > 1.01f

    // Swiped away: reset the zoom, so the photo looks normal when you come back.
    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            scale = 1f
            offset = Offset.Zero
        }
    }
    // Tell the pager whether the photo on screen is zoomed.
    LaunchedEffect(zoomed, isCurrentPage) {
        if (isCurrentPage) onZoomChange(zoomed)
    }

    val context = LocalPlatformContext.current
    val request = remember(item.key) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .size(MAX_PHOTO_PX)
            .build()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            // Taps: one tap shows/hides the bars, a double tap zooms in or out.
            .pointerInput(item.key) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onDoubleTap = { tap ->
                        val startScale = scale
                        val startOffset = offset
                        val endScale = if (startScale > 1.01f) 1f else DOUBLE_TAP_SCALE
                        val center = Offset(size.width / 2f, size.height / 2f)
                        // Zoom towards the spot that was tapped.
                        val endOffset = clampOffset((center - tap) * (endScale - 1f), endScale, size)
                        scope.launch {
                            animate(0f, 1f, animationSpec = tween(250)) { t, _ ->
                                scale = lerp(startScale, endScale, t)
                                offset = lerp(startOffset, endOffset, t)
                            }
                        }
                    },
                )
            }
            // Pinch to zoom, and drag a zoomed photo. A plain one-finger swipe on an
            // un-zoomed photo is left alone, so the pager can change photos.
            .pointerInput(item.key) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1.01f) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val centroid = event.calculateCentroid(useCurrent = false)
                                .takeIf { it != Offset.Unspecified } ?: center
                            val newScale = (scale * event.calculateZoom()).coerceIn(1f, MAX_SCALE)
                            // Keep the point between the fingers in place while zooming.
                            val fromCenter = centroid - center
                            val newOffset = fromCenter - (fromCenter - offset) * (newScale / scale) + event.calculatePan()
                            scale = newScale
                            offset = clampOffset(newOffset, newScale, size)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        AsyncImage(
            model = request,
            contentDescription = item.title,
            contentScale = ContentScale.Fit,
            onState = { loadState = it },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
        when (loadState) {
            is AsyncImagePainter.State.Loading -> CircularProgressIndicator(color = Color.White.copy(alpha = 0.7f))
            is AsyncImagePainter.State.Error -> ViewerMessage(stringResource(R.string.photo_load_failed))
            else -> Unit
        }
    }
}

/** Stops a zoomed photo from being dragged off the screen. */
private fun clampOffset(offset: Offset, scale: Float, size: IntSize): Offset {
    val maxX = size.width * (scale - 1f) / 2f
    val maxY = size.height * (scale - 1f) / 2f
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}

/** Back button, file name and "3 / 40", over a dark fade so they're readable on bright photos. */
@Composable
private fun ViewerTopBar(title: String, position: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = Color.White)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
            if (title.isNotEmpty()) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (position.isNotEmpty()) {
                Text(position, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
            }
        }
    }
}

@Composable
private fun ViewerMessage(text: String, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.padding(32.dp)) {
        Icon(Icons.Rounded.BrokenImage, contentDescription = null, tint = Color.White.copy(alpha = 0.6f))
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

/**
 * Shows or hides the phone's status and navigation bars. When hidden, a swipe
 * from the screen edge brings them back for a moment. They always come back
 * when you leave the viewer.
 */
@Composable
private fun SystemBarsVisible(visible: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, visible) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}
