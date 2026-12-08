package com.hxplayer.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hxplayer.app.HxApplication
import com.hxplayer.app.data.library.SortOrder
import com.hxplayer.app.data.library.groupIntoFolders
import com.hxplayer.app.data.library.search
import com.hxplayer.app.data.library.sortedBy
import com.hxplayer.app.data.media.VideoRepository
import com.hxplayer.app.data.model.Video
import com.hxplayer.app.data.model.VideoFolder
import com.hxplayer.app.data.prefs.LibraryPreferences
import com.hxplayer.app.data.prefs.UserPreferencesRepository
import com.hxplayer.app.data.prefs.ViewMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything the library screens need to draw themselves. */
data class LibraryUiState(
    /** True until the first scan finishes. */
    val isLoading: Boolean = true,
    /** True while a pull-to-refresh is running. */
    val isRefreshing: Boolean = false,
    val folders: List<VideoFolder> = emptyList(),
    val totalVideos: Int = 0,
    val viewMode: ViewMode = ViewMode.List,
    val sortOrder: SortOrder = SortOrder(),
) {
    fun folder(id: Long): VideoFolder? = folders.firstOrNull { it.id == id }
}

/**
 * Holds the library's data while screens come and go (it even survives
 * rotating the phone). Screens read [uiState] and call the functions below;
 * they never touch MediaStore or DataStore themselves.
 */
class LibraryViewModel(
    private val repository: VideoRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)

    /** null = not loaded yet. */
    private val videos: StateFlow<List<Video>?> = repository.videos
        .onEach { isRefreshing.value = false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_DELAY_MS), null)

    private val prefs: StateFlow<LibraryPreferences> = preferences.libraryPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_DELAY_MS), LibraryPreferences())

    val uiState: StateFlow<LibraryUiState> =
        combine(videos, prefs, isRefreshing) { videos, prefs, refreshing ->
            val all = videos.orEmpty()
            LibraryUiState(
                isLoading = videos == null,
                isRefreshing = refreshing,
                folders = all.groupIntoFolders(prefs.sortOrder),
                totalVideos = all.size,
                viewMode = prefs.viewMode,
                sortOrder = prefs.sortOrder,
            )
        }
            .flowOn(Dispatchers.Default) // sorting thousands of videos stays off the UI thread
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_DELAY_MS), LibraryUiState())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /** Videos matching the search box, across all folders. */
    val searchResults: StateFlow<List<Video>> =
        combine(videos, _searchQuery, prefs) { videos, query, prefs ->
            videos.orEmpty().search(query).sortedBy(prefs.sortOrder)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_DELAY_MS), emptyList())

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    /** Pull-to-refresh. */
    fun refresh() {
        isRefreshing.value = true
        repository.refresh()
    }

    /** Quiet reload (e.g. when coming back to the app), without the spinner. */
    fun reloadSilently() = repository.refresh()

    fun toggleViewMode() {
        val next = if (prefs.value.viewMode == ViewMode.List) ViewMode.Grid else ViewMode.List
        viewModelScope.launch { preferences.setViewMode(next) }
    }

    fun setSortOrder(order: SortOrder) {
        viewModelScope.launch { preferences.setSortOrder(order) }
    }

    companion object {
        /** Keep data for 5 s after the screen goes away (e.g. during rotation). */
        private const val STOP_DELAY_MS = 5_000L

        /** Tells Android how to build this ViewModel using the app's shared objects. */
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as HxApplication).container
                LibraryViewModel(container.videoRepository, container.preferences)
            }
        }
    }
}
