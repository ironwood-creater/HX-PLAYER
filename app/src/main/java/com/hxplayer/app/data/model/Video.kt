package com.hxplayer.app.data.model

import android.net.Uri
import androidx.core.net.toUri

/**
 * One video file found on the device.
 *
 * This is a plain "data class": it only holds information and has no logic
 * that touches Android, which makes it easy to test.
 */
data class Video(
    /** MediaStore's ID for this file. Unique on the device. */
    val id: Long,
    /** Address used to open the file, e.g. "content://media/external/video/media/42". */
    val uriString: String,
    /** File name with extension, e.g. "Holiday 2024.mp4". */
    val fileName: String,
    /** Name shown in the app: the file name without its extension. */
    val title: String,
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
    /** The address as an Android [Uri], ready to hand to the player. */
    val uri: Uri get() = uriString.toUri()

    /** File type in capitals, e.g. "MKV". Empty if the name has no extension. */
    val extension: String get() = fileName.substringAfterLast('.', missingDelimiterValue = "").uppercase()
}

/**
 * A folder that contains at least one video, with totals used for sorting and display.
 */
data class VideoFolder(
    val id: Long,
    val name: String,
    val path: String,
    val videos: List<Video>,
) {
    val videoCount: Int get() = videos.size
    val totalSizeBytes: Long = videos.sumOf { it.sizeBytes }
    val totalDurationMs: Long = videos.sumOf { it.durationMs }
    val latestDateMs: Long = videos.maxOfOrNull { it.dateModifiedMs } ?: 0L

    /** The newest video, whose thumbnail represents the folder. */
    val coverVideo: Video? = videos.maxByOrNull { it.dateModifiedMs }
}
