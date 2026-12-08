package com.mcplayer.app.ui.library.components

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
import com.mcplayer.app.R
import com.mcplayer.app.data.model.MediaFolder
import com.mcplayer.app.data.model.MediaItem
import com.mcplayer.app.util.photoSizeLabel
import com.mcplayer.app.util.resolutionLabel

/*
 * The rows (list view) and cards (grid view) for videos, photos and folders.
 * Rows are at least 88dp tall: big, comfortable touch targets.
 */

const val META_SEPARATOR = " · "

/** "1.2 GB" in the phone's own language. */
@Composable
fun formatFileSize(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

/** The folder's display name ("Internal storage" for files at the top level). */
@Composable
fun folderDisplayName(folder: MediaFolder): String =
    folder.name.ifEmpty { stringResource(R.string.folder_root) }

/**
 * "12 videos · 40 photos", leaving out a kind that has none
 * ("40 photos" for a camera folder with no videos).
 */
@Composable
fun mediaCountSummary(videos: Int, photos: Int): String {
    val videoText = pluralStringResource(R.plurals.video_count, videos, videos)
    val photoText = pluralStringResource(R.plurals.photo_count, photos, photos)
    return when {
        videos > 0 && photos > 0 -> videoText + META_SEPARATOR + photoText
        photos > 0 -> photoText
        else -> videoText
    }
}

/**
 * Second line under a title.
 * Videos: "1080p  1.2 GB · MKV". Photos: "4032 × 3024 · 2.1 MB · JPG".
 * In search results the folder name replaces the file type.
 */
@Composable
private fun MediaMetaRow(item: MediaItem, showFolder: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (item.isVideo) resolutionLabel(item.width, item.height)?.let { ResolutionBadge(it) }
        val details = buildList {
            if (item.isPhoto) photoSizeLabel(item.width, item.height)?.let { add(it) }
            add(formatFileSize(item.sizeBytes))
            if (showFolder) add(item.folderName.ifEmpty { stringResource(R.string.folder_root) })
            else if (item.extension.isNotEmpty()) add(item.extension)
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

/** A video or photo as a list row: thumbnail on the left, name and details on the right. */
@Composable
fun MediaListItem(
    item: MediaItem,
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
        MediaThumbnail(item = item, modifier = Modifier.width(136.dp).aspectRatio(THUMBNAIL_RATIO))
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            MediaMetaRow(item, showFolder)
        }
    }
}

/** A video or photo as a grid card: big thumbnail with the name underneath. */
@Composable
fun MediaGridItem(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(6.dp),
    ) {
        MediaThumbnail(item = item, modifier = FullWidth.aspectRatio(THUMBNAIL_RATIO))
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        MediaMetaRow(item, showFolder = false)
    }
}

/** A square photo tile for the gallery grid (no text, like a phone's gallery). */
@Composable
fun PhotoTile(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MediaThumbnail(
        item = item,
        modifier = modifier
            .padding(2.dp)
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
    )
}

/** "12 videos · 40 photos · 3.4 GB" */
@Composable
fun folderSummary(folder: MediaFolder): String =
    mediaCountSummary(folder.videoCount, folder.photoCount) + META_SEPARATOR + formatFileSize(folder.totalSizeBytes)

@Composable
fun FolderListItem(
    folder: MediaFolder,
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
                maxLines = 2,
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
    folder: MediaFolder,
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
            maxLines = 2,
        )
    }
}
