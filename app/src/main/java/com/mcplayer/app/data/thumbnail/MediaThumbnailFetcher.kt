package com.mcplayer.app.data.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.size.pxOrElse
import com.mcplayer.app.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Teaches the Coil image library how to make a small preview for a [MediaItem].
 *
 * Order of attempts (fastest first):
 *  1. Android 10+: ask the system for its cached thumbnail (very fast).
 *  2. Android 7-9: the older MediaStore thumbnail API.
 *  3. Last resort: decode a frame from the video, or a shrunk copy of the photo.
 *
 * Previews are made at the size they are shown (not full size), which keeps
 * scrolling smooth. Coil then keeps them in memory, so scrolling back is instant.
 */
class MediaThumbnailFetcher(
    private val item: MediaItem,
    private val options: Options,
    private val context: Context,
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val width = options.size.width.pxOrElse { DEFAULT_SIZE_PX }
        val height = options.size.height.pxOrElse { DEFAULT_SIZE_PX * 9 / 16 }

        val bitmap = systemThumbnail(width, height)
            ?: if (item.isVideo) frameFromVideo(width, height) else shrunkPhoto(width, height)
        bitmap?.let {
            ImageFetchResult(image = it.asImage(), isSampled = true, dataSource = DataSource.DISK)
        }
    }

    private fun systemThumbnail(width: Int, height: Int): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.loadThumbnail(item.uri, Size(width, height), null)
        } else if (item.isVideo) {
            @Suppress("DEPRECATION")
            MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver, item.id, MediaStore.Video.Thumbnails.MINI_KIND, null)
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Thumbnails.getThumbnail(context.contentResolver, item.id, MediaStore.Images.Thumbnails.MINI_KIND, null)
        }
    } catch (e: Exception) {
        null // Fall through to the next method.
    }

    private fun frameFromVideo(width: Int, height: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, item.uri)
            // Take a frame 1 second in (the first frame is often black).
            val timeUs = if (item.durationMs > 2_000) 1_000_000L else 0L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, width, height)
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** Decodes the photo at roughly the needed size (never the full 12+ megapixels). */
    private fun shrunkPhoto(width: Int, height: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(item.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2
        val decode = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(item.uri)?.use { BitmapFactory.decodeStream(it, null, decode) }
    } catch (e: Exception) {
        null
    }

    /** Registered once in McApplication so Coil knows to use this fetcher for [MediaItem]s. */
    class Factory(private val context: Context) : Fetcher.Factory<MediaItem> {
        override fun create(data: MediaItem, options: Options, imageLoader: ImageLoader): Fetcher =
            MediaThumbnailFetcher(data, options, context.applicationContext)
    }

    private companion object {
        const val DEFAULT_SIZE_PX = 512
    }
}

/**
 * Gives each thumbnail a memory-cache key. Including the modified date means
 * that if a file is replaced, its old thumbnail is not reused.
 */
class MediaThumbnailKeyer : Keyer<MediaItem> {
    override fun key(data: MediaItem, options: Options): String = "mc-thumb:${data.key}:${data.dateModifiedMs}"
}
