package com.mcplayer.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import com.mcplayer.app.data.thumbnail.MediaThumbnailFetcher
import com.mcplayer.app.data.thumbnail.MediaThumbnailKeyer
import com.mcplayer.app.di.AppContainer

/**
 * Runs once when MC Player starts, before any screen.
 * It builds the [AppContainer] and configures thumbnail loading.
 */
class McApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /** Coil (the image loader) asks for this once. We add our video and photo thumbnail support. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(MediaThumbnailKeyer())
                add(MediaThumbnailFetcher.Factory(context))
            }
            .crossfade(true)
            .build()
}
