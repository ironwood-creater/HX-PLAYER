package com.hxplayer.app.ui.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hxplayer.app.data.model.Video
import com.hxplayer.app.data.model.VideoFolder
import com.hxplayer.app.ui.theme.HxBrandGradient
import com.hxplayer.app.util.formatDuration

/**
 * A video's picture preview. While it loads (or if it can't be made) a film
 * icon shows instead. Optionally shows the length in the corner.
 */
@Composable
fun VideoThumbnail(
    video: Video?,
    modifier: Modifier = Modifier,
    showDuration: Boolean = true,
) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Icon(
            imageVector = Icons.Rounded.Movie,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.align(Alignment.Center).size(28.dp),
        )
        if (video != null) {
            AsyncImage(
                model = video, // our VideoThumbnailFetcher turns this into a picture
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            if (showDuration && video.durationMs > 0) {
                OverlayLabel(
                    text = formatDuration(video.durationMs),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                )
            }
        }
    }
}

/** A folder's preview: its newest video, with a folder icon and the number of videos. */
@Composable
fun FolderCover(folder: VideoFolder, modifier: Modifier = Modifier) {
    Box(modifier = modifier.clip(MaterialTheme.shapes.small)) {
        VideoThumbnail(video = folder.coverVideo, showDuration = false, modifier = Modifier.matchParentSize())
        // Dark fade at the bottom so the white label is always readable.
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
        ) {
            Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(
                text = folder.videoCount.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
            )
        }
    }
}

/** Small dark label drawn on top of a thumbnail (e.g. "12:34"). */
@Composable
fun OverlayLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/**
 * "1080p" style tag. 4K and 8K get the brand gradient so they stand out.
 */
@Composable
fun ResolutionBadge(label: String, modifier: Modifier = Modifier) {
    val isUltraHd = label == "4K" || label == "8K"
    val shape = RoundedCornerShape(5.dp)
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (isUltraHd) Color.White else MaterialTheme.colorScheme.primary,
        modifier = modifier
            .then(
                if (isUltraHd) Modifier.background(HxBrandGradient, shape)
                else Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), shape),
            )
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** Keeps thumbnails at the classic 16:9 video shape. */
const val THUMBNAIL_RATIO = 16f / 9f

/** Full-width modifier helper used by grid cards. */
internal val FullWidth = Modifier.fillMaxWidth()
