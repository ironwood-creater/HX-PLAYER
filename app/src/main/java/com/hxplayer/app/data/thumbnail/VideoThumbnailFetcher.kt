package com.hxplayer.app.data.thumbnail

import android.content.Context
import android.graphics.Bitmap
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
import com.hxplayer.app.data.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Teaches the Coil image library how to make a thumbnail for a [Video].
 *
 * Order of attempts (fastest first):
 *  1. Android 10+: ask the system for its cached thumbnail (very fast).
 *  2. Android 7-9: the older MediaStore thumbnail API.
 *  3. Last resort: decode a frame from the video file itself.
 *
 * Coil then keeps the result in memory, so scrolling back is instant.
 */
class VideoThumbnailFetcher(
    private val video: Video,
    private val options: Options,
    private val context: Context,
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val width = options.size.width.pxOrElse { DEFAULT_SIZE_PX }
        val height = options.size.height.pxOrElse { DEFAULT_SIZE_PX * 9 / 16 }

        val bitmap = systemThumbnail(width, height) ?: frameFromFile(width, height)
        bitmap?.let {
            ImageFetchResult(image = it.asImage(), isSampled = true, dataSource = DataSource.DISK)
        }
    }

    private fun systemThumbnail(width: Int, height: Int): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.loadThumbnail(video.uri, Size(width, height), null)
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Video.Thumbnails.getThumbnail(
                context.contentResolver,
                video.id,
                MediaStore.Video.Thumbnails.MINI_KIND,
                null,
            )
        }
    } catch (e: Exception) {
        null // Fall through to the next method.
    }

    private fun frameFromFile(width: Int, height: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, video.uri)
            // Take a frame 1 second in (the first frame is often black).
            val timeUs = if (video.durationMs > 2_000) 1_000_000L else 0L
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

    /** Registered once in HxApplication so Coil knows to use this fetcher for [Video]s. */
    class Factory(private val context: Context) : Fetcher.Factory<Video> {
        override fun create(data: Video, options: Options, imageLoader: ImageLoader): Fetcher =
            VideoThumbnailFetcher(data, options, context.applicationContext)
    }

    private companion object {
        const val DEFAULT_SIZE_PX = 512
    }
}

/**
 * Gives each video thumbnail a memory-cache key. Including the modified date
 * means that if a file is replaced, its old thumbnail is not reused.
 */
class VideoThumbnailKeyer : Keyer<Video> {
    override fun key(data: Video, options: Options): String = "hx-thumb:${data.id}:${data.dateModifiedMs}"
}
