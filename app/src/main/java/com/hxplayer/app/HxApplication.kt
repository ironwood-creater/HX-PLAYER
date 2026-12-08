package com.hxplayer.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import com.hxplayer.app.data.thumbnail.VideoThumbnailFetcher
import com.hxplayer.app.data.thumbnail.VideoThumbnailKeyer
import com.hxplayer.app.di.AppContainer

/**
 * Runs once when HX Player starts, before any screen.
 * It builds the [AppContainer] and configures thumbnail loading.
 */
class HxApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /** Coil (the image loader) asks for this once. We add our video-thumbnail support. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(VideoThumbnailKeyer())
                add(VideoThumbnailFetcher.Factory(context))
            }
            .crossfade(true)
            .build()
}
