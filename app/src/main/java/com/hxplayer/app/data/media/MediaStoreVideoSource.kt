package com.hxplayer.app.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import com.hxplayer.app.data.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reads the list of videos from Android's MediaStore.
 *
 * MediaStore is Android's built-in index of every photo, video and song on the
 * device (including SD cards). Asking it is much faster than walking through
 * every folder ourselves, and it only needs READ_MEDIA_VIDEO permission, never
 * the "All files access" permission that Google Play restricts.
 */
class MediaStoreVideoSource(private val resolver: ContentResolver) {

    /** The MediaStore "table" of all videos on all storage volumes. */
    private val collectionUri: Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

    /**
     * Loads every video. Runs on a background thread (Dispatchers.IO) because
     * reading the database can take a moment on phones with thousands of files.
     * Returns an empty list instead of crashing if something goes wrong.
     */
    suspend fun loadVideos(): List<Video> = withContext(Dispatchers.IO) {
        try {
            resolver.query(
                collectionUri,
                PROJECTION,
                "${MediaStore.Video.Media.SIZE} > 0", // skip empty (broken) files
                null,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC",
            )?.use { cursor -> readVideos(cursor) } ?: emptyList()
        } catch (e: SecurityException) {
            // Permission was removed while the app was running.
            Log.w(TAG, "No permission to read videos", e)
            emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Could not read the video list", e)
            emptyList()
        }
    }

    /**
     * Emits a signal every time videos are added, removed or changed on the
     * device, so the library can refresh itself automatically.
     */
    fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(collectionUri, true, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }

    private fun readVideos(cursor: Cursor): List<Video> {
        // Look up each column's position once, not once per row.
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
        val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
        val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
        val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
        val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
        val bucketNameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
        val pathCol = cursor.getColumnIndexOrThrow(PATH_COLUMN)
        val volumeCol =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.Video.Media.VOLUME_NAME) else -1

        val videos = ArrayList<Video>(cursor.count)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val fileName = cursor.getString(nameCol) ?: continue
            val uri = if (volumeCol >= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Build the address on the video's own storage volume (phone or SD card).
                val volume = cursor.getString(volumeCol) ?: MediaStore.VOLUME_EXTERNAL
                ContentUris.withAppendedId(MediaStore.Video.Media.getContentUri(volume), id)
            } else {
                ContentUris.withAppendedId(collectionUri, id)
            }
            videos += Video(
                id = id,
                uriString = uri.toString(),
                fileName = fileName,
                title = fileName.substringBeforeLast('.', missingDelimiterValue = fileName),
                durationMs = cursor.getLong(durationCol),
                sizeBytes = cursor.getLong(sizeCol),
                width = cursor.getInt(widthCol),
                height = cursor.getInt(heightCol),
                dateModifiedMs = cursor.getLong(dateCol) * 1000L, // MediaStore stores seconds
                folderId = cursor.getLong(bucketIdCol),
                folderName = cursor.getString(bucketNameCol).orEmpty(),
                folderPath = folderPathFrom(cursor.getString(pathCol)),
                mimeType = cursor.getString(mimeCol),
            )
        }
        return videos
    }

    /**
     * Makes a short, readable folder location.
     * Android 10+: MediaStore gives "Movies/Telegram/" -> "Movies/Telegram".
     * Older: we get the full file path "/storage/emulated/0/Movies/a.mp4" -> "Movies".
     */
    private fun folderPathFrom(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            raw.trimEnd('/')
        } else {
            val parent = File(raw).parent ?: return ""
            parent.removePrefix("/storage/emulated/0").trim('/')
        }
    }

    private companion object {
        const val TAG = "MediaStoreVideoSource"

        /** Android 10+ gives a short relative path; older versions only give the full file path. */
        @Suppress("DEPRECATION")
        val PATH_COLUMN: String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Video.Media.RELATIVE_PATH else MediaStore.Video.Media.DATA

        /** The columns we ask MediaStore for. Asking only for what we need keeps it fast. */
        val PROJECTION: Array<String> = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(PATH_COLUMN)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(MediaStore.Video.Media.VOLUME_NAME)
        }.toTypedArray()
    }
}
