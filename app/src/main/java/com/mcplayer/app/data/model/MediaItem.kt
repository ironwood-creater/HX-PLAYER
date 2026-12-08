package com.mcplayer.app.data.model

import android.net.Uri
import androidx.core.net.toUri

/** The two kinds of files MC Player shows. */
enum class MediaType { Video, Photo }

/**
 * One video or photo found on the device.
 *
 * This is a plain "data class": it only holds information and has no logic
 * that touches Android, which makes it easy to test.
 */
data class MediaItem(
    /** MediaStore's ID for this file. Unique per type (a video and a photo may share a number). */
    val id: Long,
    val type: MediaType,
    /** Address used to open the file, e.g. "content://media/external/video/media/42". */
    val uriString: String,
    /** File name with extension, e.g. "Holiday 2024.mp4". */
    val fileName: String,
    /** Name shown in the app: the file name without its extension. */
    val title: String,
    /** Length of a video. Always 0 for photos. */
    val durationMs: Long,
    val sizeBytes: Long,
    /** Size of the picture in pixels (0 if Android doesn't know it). */
    val width: Int,
    val height: Int,
    /** Last time the file changed, in milliseconds since 1970. */
    val dateModifiedMs: Long,
    /** ID of the folder ("bucket") that holds the file. */
    val folderId: Long,
    /** Folder name, e.g. "Camera". Empty when the file sits at the top of the storage. */
    val folderName: String,
    /** Folder location, e.g. "DCIM/Camera". */
    val folderPath: String,
    val mimeType: String?,
) {
    val isVideo: Boolean get() = type == MediaType.Video
    val isPhoto: Boolean get() = type == MediaType.Photo

    /** A key that is unique across videos AND photos (used by lists and caches). */
    val key: String get() = "${type.name}:$id"

    /** The address as an Android [Uri], ready to hand to the player or viewer. */
    val uri: Uri get() = uriString.toUri()

    /** File type in capitals, e.g. "MKV". Empty if the name has no extension. */
    val extension: String get() = fileName.substringAfterLast('.', missingDelimiterValue = "").uppercase()
}

/**
 * A folder that contains at least one video or photo, with totals used for
 * sorting and display.
 */
data class MediaFolder(
    val id: Long,
    val name: String,
    val path: String,
    /** Everything in the folder, already sorted. */
    val items: List<MediaItem>,
) {
    val videos: List<MediaItem> = items.filter { it.isVideo }
    val photos: List<MediaItem> = items.filter { it.isPhoto }
    val videoCount: Int get() = videos.size
    val photoCount: Int get() = photos.size
    val totalSizeBytes: Long = items.sumOf { it.sizeBytes }
    val totalDurationMs: Long = videos.sumOf { it.durationMs }
    val latestDateMs: Long = items.maxOfOrNull { it.dateModifiedMs } ?: 0L

    /** The newest item (preferring videos), whose thumbnail represents the folder. */
    val coverItem: MediaItem? = videos.maxByOrNull { it.dateModifiedMs } ?: photos.maxByOrNull { it.dateModifiedMs }
}
