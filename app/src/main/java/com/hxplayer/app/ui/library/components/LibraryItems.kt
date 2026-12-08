package com.hxplayer.app.ui.library.components

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hxplayer.app.R
import com.hxplayer.app.data.model.Video
import com.hxplayer.app.data.model.VideoFolder
import com.hxplayer.app.util.resolutionLabel

/*
 * The rows (list view) and cards (grid view) for videos and folders.
 * Rows are at least 88dp tall: big, comfortable touch targets.
 */

private const val META_SEPARATOR = " · "

/** "1.2 GB" in the phone's own language. */
@Composable
fun formatFileSize(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

/** The folder's display name ("Internal storage" for files at the top level). */
@Composable
fun folderDisplayName(folder: VideoFolder): String =
    folder.name.ifEmpty { stringResource(R.string.folder_root) }

/** Second line under a video title: "1080p  1.2 GB · MKV" (or the folder name in search). */
@Composable
private fun VideoMetaRow(video: Video, showFolder: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        resolutionLabel(video.width, video.height)?.let { ResolutionBadge(it) }
        val details = buildList {
            add(formatFileSize(video.sizeBytes))
            if (showFolder) add(video.folderName.ifEmpty { stringResource(R.string.folder_root) })
            else if (video.extension.isNotEmpty()) add(video.extension)
        }
        Text(
            text = details.joinToString(META_SEPARATOR),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun VideoListItem(
    video: Video,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showFolder: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        VideoThumbnail(video = video, modifier = Modifier.width(136.dp).aspectRatio(THUMBNAIL_RATIO))
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            VideoMetaRow(video, showFolder)
        }
    }
}

@Composable
fun VideoGridItem(
    video: Video,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(6.dp),
    ) {
        VideoThumbnail(video = video, modifier = FullWidth.aspectRatio(THUMBNAIL_RATIO))
        Spacer(Modifier.height(8.dp))
        Text(
            text = video.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        VideoMetaRow(video, showFolder = false)
    }
}

/** "12 videos · 3.4 GB" */
@Composable
private fun folderSummary(folder: VideoFolder): String =
    pluralStringResource(R.plurals.video_count, folder.videoCount, folder.videoCount) +
        META_SEPARATOR + formatFileSize(folder.totalSizeBytes)

@Composable
fun FolderListItem(
    folder: VideoFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        FolderCover(folder = folder, modifier = Modifier.width(136.dp).aspectRatio(THUMBNAIL_RATIO))
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                text = folderDisplayName(folder),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = folderSummary(folder),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            if (folder.path.isNotEmpty()) {
                Text(
                    text = folder.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
fun FolderGridItem(
    folder: VideoFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(6.dp),
    ) {
        FolderCover(folder = folder, modifier = FullWidth.aspectRatio(THUMBNAIL_RATIO))
        Spacer(Modifier.height(8.dp))
        Text(
            text = folderDisplayName(folder),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = folderSummary(folder),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
