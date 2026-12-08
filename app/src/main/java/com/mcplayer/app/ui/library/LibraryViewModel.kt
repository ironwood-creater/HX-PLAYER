package com.mcplayer.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mcplayer.app.McApplication
import com.mcplayer.app.data.library.SortOrder
import com.mcplayer.app.data.library.groupIntoFolders
import com.mcplayer.app.data.library.search
import com.mcplayer.app.data.library.sortedBy
import com.mcplayer.app.data.media.MediaRepository
import com.mcplayer.app.data.model.MediaFolder
import com.mcplayer.app.data.model.MediaItem
import com.mcplayer.app.data.prefs.LibraryPreferences
import com.mcplayer.app.data.prefs.UserPreferencesRepository
import com.mcplayer.app.data.prefs.ViewMode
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
    /** Every folder with at least one video or photo, already sorted. */
    val folders: List<MediaFolder> = emptyList(),
    val totalVideos: Int = 0,
    val totalPhotos: Int = 0,
    val viewMode: ViewMode = ViewMode.List,
    val sortOrder: SortOrder = SortOrder(),
) {
    fun folder(id: Long): MediaFolder? = folders.firstOrNull { it.id == id }
}

/**
 * Holds the library's data while screens come and go (it even survives
 * rotating the phone). Screens read [uiState] and call the functions below;
 * they never touch MediaStore or DataStore themselves.
 */
class LibraryViewModel(
    private val repository: MediaRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)

    /** Every video and photo. null = not loaded yet. */
    private val media: StateFlow<List<MediaItem>?> = repository.media
        .onEach { isRefreshing.value = false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_DELAY_MS), null)

    /** Saved list/grid and sort choices. null = not read yet (so the first screen never flashes the wrong layout). */
    private val savedPrefs: StateFlow<LibraryPreferences?> = preferences.libraryPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_DELAY_MS), null)

    val uiState: StateFlow<LibraryUiState> =
        combine(media, savedPrefs, isRefreshing) { media, saved, refreshing ->
            val all = media.orEmpty()
            val prefs = saved ?: LibraryPreferences()
            val videos = all.count { it.isVideo }
            LibraryUiState(
                isLoading = media == null || saved == null,
                isRefreshing = refreshing,
                folders = all.groupIntoFolders(prefs.sortOrder),
                totalVideos = videos,
                totalPhotos = all.size - videos,
                viewMode = prefs.viewMode,
                sortOrder = prefs.sortOrder,
            )
        }
            .flowOn(Dispatchers.Default) // sorting thousands of files stays off the UI thread
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_DELAY_MS), LibraryUiState())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /** Videos and photos matching the search box, across all folders. */
    val searchResults: StateFlow<List<MediaItem>> =
        combine(media, _searchQuery, savedPrefs) { media, query, saved ->
            media.orEmpty().search(query).sortedBy((saved ?: LibraryPreferences()).sortOrder)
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
        val next = if (uiState.value.viewMode == ViewMode.List) ViewMode.Grid else ViewMode.List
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
                val container = (this[APPLICATION_KEY] as McApplication).container
                LibraryViewModel(container.mediaRepository, container.preferences)
            }
        }
    }
}
