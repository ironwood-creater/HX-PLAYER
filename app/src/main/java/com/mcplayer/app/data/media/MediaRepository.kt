package com.mcplayer.app.data.media

import com.mcplayer.app.data.model.MediaItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge

/**
 * The single place the rest of the app asks for videos and photos.
 *
 * Screens never talk to MediaStore directly; they collect [media]. That keeps
 * screens simple and means other sources could be added later without
 * touching any screen.
 */
class MediaRepository(private val source: MediaStoreSource) {

    /** Asks for a manual reload (pull-to-refresh, or coming back to the app). */
    private val refreshRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /**
     * The current list of videos and photos. A new list is sent:
     *  - once at the start,
     *  - when files change on the device (grouped: at most one reload per 0.5 s),
     *  - when [refresh] is called.
     */
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val media: Flow<List<MediaItem>> =
        merge(flowOf(Unit), source.changes().debounce(500L), refreshRequests)
            .mapLatest { source.loadAll() }

    fun refresh() {
        refreshRequests.tryEmit(Unit)
    }
}
