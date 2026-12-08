package com.hxplayer.app.data.media

import com.hxplayer.app.data.model.Video
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge

/**
 * The single place the rest of the app asks for videos.
 *
 * Screens never talk to MediaStore directly; they collect [videos]. That keeps
 * screens simple and means we could add other sources later (for example
 * network shares) without touching any screen.
 */
class VideoRepository(private val source: MediaStoreVideoSource) {

    /** Asks for a manual reload (pull-to-refresh, or coming back to the app). */
    private val refreshRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /**
     * The current list of videos. A new list is sent:
     *  - once at the start,
     *  - when files change on the device (grouped: at most one reload per 0.5 s),
     *  - when [refresh] is called.
     */
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val videos: Flow<List<Video>> =
        merge(flowOf(Unit), source.changes().debounce(500L), refreshRequests)
            .mapLatest { source.loadVideos() }

    fun refresh() {
        refreshRequests.tryEmit(Unit)
    }
}
