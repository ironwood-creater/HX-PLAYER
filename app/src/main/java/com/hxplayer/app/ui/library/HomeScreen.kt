package com.hxplayer.app.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hxplayer.app.R
import com.hxplayer.app.data.library.SortOrder
import com.hxplayer.app.data.model.VideoFolder
import com.hxplayer.app.ui.library.components.BrandTitle
import com.hxplayer.app.ui.library.components.EmptyState
import com.hxplayer.app.ui.library.components.FolderGridItem
import com.hxplayer.app.ui.library.components.FolderListItem
import com.hxplayer.app.ui.library.components.ListOrGrid
import com.hxplayer.app.ui.library.components.LoadingState
import com.hxplayer.app.ui.library.components.PartialAccessBanner
import com.hxplayer.app.ui.library.components.SectionCaption
import com.hxplayer.app.ui.library.components.SortButton
import com.hxplayer.app.ui.library.components.SortSheet
import com.hxplayer.app.ui.library.components.ViewModeButton
import com.hxplayer.app.ui.library.components.exceptBottom

/**
 * The first screen: every folder that contains videos.
 *
 * This composable only draws what it is given ([state]) and reports taps
 * through the on... functions. It holds no data itself, which keeps it easy
 * to preview and test.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: LibraryUiState,
    partialAccess: Boolean,
    onRequestFullAccess: () -> Unit,
    onRefresh: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onSearchClick: () -> Unit,
    onFolderClick: (VideoFolder) -> Unit,
) {
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    // The top bar slides away when you scroll down and comes back when you scroll up.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { BrandTitle() },
                actions = {
                    IconButton(onClick = onSearchClick) {
                        Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.action_search))
                    }
                    ViewModeButton(state.viewMode, onToggleViewMode)
                    SortButton(onClick = { showSortSheet = true })
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.exceptBottom()),
        ) {
            // Lists run behind the navigation bar (edge-to-edge) but keep their last item reachable.
            val listPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 16.dp)
            val header: @Composable () -> Unit = {
                Column {
                    if (partialAccess) PartialAccessBanner(onAllowAll = onRequestFullAccess)
                    if (state.folders.isNotEmpty()) {
                        SectionCaption(
                            stringResource(
                                R.string.library_summary,
                                pluralStringResource(R.plurals.video_count, state.totalVideos, state.totalVideos),
                                pluralStringResource(R.plurals.folder_count, state.folders.size, state.folders.size),
                            ),
                        )
                    }
                }
            }

            when {
                state.isLoading -> LoadingState()
                state.folders.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.VideoLibrary,
                    title = stringResource(R.string.empty_library_title),
                    body = stringResource(R.string.empty_library_body),
                    header = header,
                )
                else -> ListOrGrid(
                    items = state.folders,
                    viewMode = state.viewMode,
                    key = { it.id },
                    contentPadding = listPadding,
                    header = header,
                    listItem = { folder, modifier -> FolderListItem(folder, onClick = { onFolderClick(folder) }, modifier = modifier) },
                    gridItem = { folder, modifier -> FolderGridItem(folder, onClick = { onFolderClick(folder) }, modifier = modifier) },
                )
            }
        }
    }

    if (showSortSheet) {
        SortSheet(
            current = state.sortOrder,
            onChange = onSortOrderChange,
            onDismiss = { showSortSheet = false },
        )
    }
}
