package com.mcplayer.app.data.media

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
import com.mcplayer.app.data.model.MediaItem
import com.mcplayer.app.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reads the list of videos and photos from Android's MediaStore.
 *
 * MediaStore is Android's built-in index of every photo, video and song on the
 * device (including SD cards). Asking it is much faster than walking through
 * every folder ourselves, and it only needs the photo/video permissions, never
 * the "All files access" permission that Google Play restricts.
 */
class MediaStoreSource(private val resolver: ContentResolver) {

    /** Where MediaStore keeps each kind of file (all storage volumes). */
    private val videoCollection: Uri = collectionFor(MediaType.Video)
    private val photoCollection: Uri = collectionFor(MediaType.Photo)

    /**
     * Loads every video and photo. Both lists are read at the same time on
     * background threads (Dispatchers.IO), so phones with thousands of files
     * stay responsive. Returns an empty list instead of crashing on errors.
     */
    suspend fun loadAll(): List<MediaItem> = withContext(Dispatchers.IO) {
        coroutineScope {
            val videos = async { load(MediaType.Video) }
            val photos = async { load(MediaType.Photo) }
            videos.await() + photos.await()
        }
    }

    /**
     * Emits a signal every time videos or photos are added, removed or changed
     * on the device, so the library can refresh itself automatically.
     */
    fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(videoCollection, true, observer)
        resolver.registerContentObserver(photoCollection, true, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }

    private fun load(type: MediaType): List<MediaItem> {
        val collection = if (type == MediaType.Video) videoCollection else photoCollection
        return try {
            resolver.query(
                collection,
                projectionFor(type),
                "${MediaStore.MediaColumns.SIZE} > 0", // skip empty (broken) files
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
            )?.use { cursor -> read(cursor, type, collection) } ?: emptyList()
        } catch (e: SecurityException) {
            // Permission was removed while the app was running.
            Log.w(TAG, "No permission to read ${type.name}s", e)
            emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Could not read the ${type.name} list", e)
            emptyList()
        }
    }

    private fun read(cursor: Cursor, type: MediaType, collection: Uri): List<MediaItem> {
        // Look up each column's position once, not once per row.
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val durationCol = if (type == MediaType.Video) cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION) else -1
        val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val widthCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
        val heightCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
        val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
        val bucketIdCol = cursor.getColumnIndexOrThrow(BUCKET_ID)
        val bucketNameCol = cursor.getColumnIndexOrThrow(BUCKET_NAME)
        val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
        val pathCol = cursor.getColumnIndexOrThrow(PATH_COLUMN)
        val volumeCol =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME) else -1

        val items = ArrayList<MediaItem>(cursor.count)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val fileName = cursor.getString(nameCol) ?: continue
            val uri = if (volumeCol >= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Build the address on the file's own storage volume (phone or SD card).
                val volume = cursor.getString(volumeCol) ?: MediaStore.VOLUME_EXTERNAL
                ContentUris.withAppendedId(volumeCollection(type, volume), id)
            } else {
                ContentUris.withAppendedId(collection, id)
            }
            items += MediaItem(
                id = id,
                type = type,
                uriString = uri.toString(),
                fileName = fileName,
                title = fileName.substringBeforeLast('.', missingDelimiterValue = fileName),
                durationMs = if (durationCol >= 0) cursor.getLong(durationCol) else 0L,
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
        return items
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
        const val TAG = "MediaStoreSource"

        // Videos and photos use the same column names for these.
        const val BUCKET_ID = MediaStore.Video.Media.BUCKET_ID
        const val BUCKET_NAME = MediaStore.Video.Media.BUCKET_DISPLAY_NAME

        /** Android 10+ gives a short relative path; older versions only give the full file path. */
        @Suppress("DEPRECATION")
        val PATH_COLUMN: String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns.DATA

        fun collectionFor(type: MediaType): Uri =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                volumeCollection(type, MediaStore.VOLUME_EXTERNAL)
            } else if (type == MediaType.Video) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

        fun volumeCollection(type: MediaType, volume: String): Uri =
            if (type == MediaType.Video) MediaStore.Video.Media.getContentUri(volume) else MediaStore.Images.Media.getContentUri(volume)

        /** The columns we ask MediaStore for. Asking only for what we need keeps it fast. */
        fun projectionFor(type: MediaType): Array<String> = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            if (type == MediaType.Video) add(MediaStore.Video.Media.DURATION)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.WIDTH)
            add(MediaStore.MediaColumns.HEIGHT)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(BUCKET_ID)
            add(BUCKET_NAME)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(PATH_COLUMN)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(MediaStore.MediaColumns.VOLUME_NAME)
        }.toTypedArray()
    }
}
