package com.mcplayer.app.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mcplayer.app.R
import com.mcplayer.app.ads.BottomBannerBar
import com.mcplayer.app.ads.NativeAdPlaceholder
import com.mcplayer.app.data.library.LibraryEntry
import com.mcplayer.app.data.library.SortOrder
import com.mcplayer.app.data.library.withAdSlots
import com.mcplayer.app.data.model.MediaFolder
import com.mcplayer.app.ui.library.components.BrandTitle
import com.mcplayer.app.ui.library.components.EmptyState
import com.mcplayer.app.ui.library.components.FolderGridItem
import com.mcplayer.app.ui.library.components.FolderListItem
import com.mcplayer.app.ui.library.components.ListOrGrid
import com.mcplayer.app.ui.library.components.LoadingState
import com.mcplayer.app.ui.library.components.PartialAccessBanner
import com.mcplayer.app.ui.library.components.SectionCaption
import com.mcplayer.app.ui.library.components.SortButton
import com.mcplayer.app.ui.library.components.SortSheet
import com.mcplayer.app.ui.library.components.ViewModeButton
import com.mcplayer.app.ui.library.components.exceptBottom
import com.mcplayer.app.ui.library.components.mediaCountSummary

/**
 * The first screen: every folder that contains videos or photos.
 *
 * This composable only draws what it is given ([state]) and reports taps
 * through the on... functions. It holds no data itself, which keeps it easy
 * to preview and test.
 *
 * When [showAds] is true, ad cards are mixed into the folder list
 * (drawn by [adSlot]) and a banner sits at the bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: LibraryUiState,
    partialAccess: Boolean,
    showAds: Boolean,
    privacyOptionsRequired: Boolean,
    onRequestFullAccess: () -> Unit,
    onRefresh: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onSearchClick: () -> Unit,
    onFolderClick: (MediaFolder) -> Unit,
    onPrivacyOptionsClick: () -> Unit,
    onAboutClick: () -> Unit,
    modifier: Modifier = Modifier,
    adSlot: @Composable (slot: Int, modifier: Modifier) -> Unit = { _, slotModifier -> NativeAdPlaceholder(slotModifier) },
) {
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    // The top bar slides away when you scroll down and comes back when you scroll up.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { BrandTitle() },
                actions = {
                    IconButton(onClick = onSearchClick) {
                        Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.action_search))
                    }
                    ViewModeButton(state.viewMode, onToggleViewMode)
                    SortButton(onClick = { showSortSheet = true })
                    OverflowMenu(
                        privacyOptionsRequired = privacyOptionsRequired,
                        onPrivacyOptionsClick = onPrivacyOptionsClick,
                        onAboutClick = onAboutClick,
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = { BottomBannerBar(visible = showAds) },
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
                                mediaCountSummary(state.totalVideos, state.totalPhotos),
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
                else -> {
                    val entries = remember(state.folders, showAds) { state.folders.withAdSlots(showAds) }
                    ListOrGrid(
                        items = entries,
                        viewMode = state.viewMode,
                        key = { it.key },
                        contentType = { if (it is LibraryEntry.Ad) "ad" else "folder" },
                        isFullWidth = { it is LibraryEntry.Ad },
                        contentPadding = listPadding,
                        header = header,
                        listItem = { entry, itemModifier ->
                            when (entry) {
                                is LibraryEntry.Folder -> FolderListItem(entry.folder, onClick = { onFolderClick(entry.folder) }, modifier = itemModifier)
                                is LibraryEntry.Ad -> adSlot(entry.slot, itemModifier)
                            }
                        },
                        gridItem = { entry, itemModifier ->
                            when (entry) {
                                is LibraryEntry.Folder -> FolderGridItem(entry.folder, onClick = { onFolderClick(entry.folder) }, modifier = itemModifier)
                                is LibraryEntry.Ad -> adSlot(entry.slot, itemModifier)
                            }
                        },
                    )
                }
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

/** The ⋮ menu. For now it holds "Privacy and ads choices" (Settings joins it in a later phase). */
@Composable
private fun OverflowMenu(
    privacyOptionsRequired: Boolean,
    onPrivacyOptionsClick: () -> Unit,
    onAboutClick: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.action_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            // Shown only to people whose privacy law lets them change their ad choice.
            if (privacyOptionsRequired) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_privacy_options)) },
                    leadingIcon = { Icon(Icons.Rounded.PrivacyTip, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onPrivacyOptionsClick()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_about)) },
                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                onClick = {
                    expanded = false
                    onAboutClick()
                },
            )
        }
    }
}
