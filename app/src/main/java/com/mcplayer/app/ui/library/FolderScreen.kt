package com.mcplayer.app.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mcplayer.app.R
import com.mcplayer.app.ads.BottomBannerBar
import com.mcplayer.app.data.library.MediaFilter
import com.mcplayer.app.data.library.SortOrder
import com.mcplayer.app.data.library.filteredBy
import com.mcplayer.app.data.model.MediaFolder
import com.mcplayer.app.data.model.MediaItem
import com.mcplayer.app.data.prefs.ViewMode
import com.mcplayer.app.ui.library.components.EmptyState
import com.mcplayer.app.ui.library.components.ListOrGrid
import com.mcplayer.app.ui.library.components.MediaGridItem
import com.mcplayer.app.ui.library.components.MediaListItem
import com.mcplayer.app.ui.library.components.PhotoTile
import com.mcplayer.app.ui.library.components.SectionCaption
import com.mcplayer.app.ui.library.components.SortButton
import com.mcplayer.app.ui.library.components.SortSheet
import com.mcplayer.app.ui.library.components.ViewModeButton
import com.mcplayer.app.ui.library.components.exceptBottom
import com.mcplayer.app.ui.library.components.folderDisplayName
import com.mcplayer.app.ui.library.components.folderSummary

/**
 * Shows the videos and photos inside one folder.
 * If the folder has both kinds, chips at the top filter them:
 * All / Videos / Photos. With "Photos" and grid view, photos appear as a
 * square gallery, like a phone's gallery app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderScreen(
    folder: MediaFolder?,
    viewMode: ViewMode,
    sortOrder: SortOrder,
    showAds: Boolean,
    onBack: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    initialFilter: MediaFilter = MediaFilter.All,
) {
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(initialFilter) }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                title = {
                    if (folder != null) {
                        Column {
                            Text(folderDisplayName(folder), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = folderSummary(folder),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    ViewModeButton(viewMode, onToggleViewMode)
                    SortButton(onClick = { showSortSheet = true })
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = { BottomBannerBar(visible = showAds) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding.exceptBottom())

        if (folder == null || folder.items.isEmpty()) {
            // The folder was emptied or deleted while open.
            EmptyState(
                icon = Icons.Rounded.FolderOff,
                title = stringResource(R.string.empty_folder),
                modifier = contentModifier,
            )
            return@Scaffold
        }

        // Only offer the chips when the folder has both videos and photos.
        val hasBothKinds = folder.videoCount > 0 && folder.photoCount > 0
        val activeFilter = if (hasBothKinds) filter else MediaFilter.All
        val items = remember(folder, activeFilter) { folder.items.filteredBy(activeFilter) }
        val photoGallery = activeFilter == MediaFilter.Photos || folder.videoCount == 0

        val header: @Composable () -> Unit = {
            Column {
                if (hasBothKinds) {
                    FilterChips(
                        selected = activeFilter,
                        videoCount = folder.videoCount,
                        photoCount = folder.photoCount,
                        onSelect = { filter = it },
                    )
                }
                if (folder.path.isNotEmpty()) SectionCaption(folder.path)
            }
        }

        if (items.isEmpty()) {
            EmptyState(
                icon = if (activeFilter == MediaFilter.Photos) Icons.Rounded.HideImage else Icons.Rounded.VideocamOff,
                title = stringResource(
                    if (activeFilter == MediaFilter.Photos) R.string.empty_filter_photos else R.string.empty_filter_videos,
                ),
                header = header,
                modifier = contentModifier,
            )
            return@Scaffold
        }

        ListOrGrid(
            items = items,
            viewMode = viewMode,
            key = { it.key },
            contentType = { it.type },
            contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 16.dp),
            header = header,
            gridMinSize = if (photoGallery) 104.dp else 160.dp,
            listItem = { item, itemModifier -> MediaListItem(item, onClick = { onItemClick(item) }, modifier = itemModifier) },
            gridItem = { item, itemModifier ->
                if (photoGallery && item.isPhoto) {
                    PhotoTile(item, onClick = { onItemClick(item) }, modifier = itemModifier)
                } else {
                    MediaGridItem(item, onClick = { onItemClick(item) }, modifier = itemModifier)
                }
            },
            modifier = contentModifier,
        )
    }

    if (showSortSheet) {
        SortSheet(current = sortOrder, onChange = onSortOrderChange, onDismiss = { showSortSheet = false })
    }
}

/** "All", "Videos · 12", "Photos · 40" */
@Composable
private fun FilterChips(
    selected: MediaFilter,
    videoCount: Int,
    photoCount: Int,
    onSelect: (MediaFilter) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        FilterChip(
            selected = selected == MediaFilter.All,
            onClick = { onSelect(MediaFilter.All) },
            label = { Text(stringResource(R.string.filter_all)) },
        )
        FilterChip(
            selected = selected == MediaFilter.Videos,
            onClick = { onSelect(MediaFilter.Videos) },
            label = { Text(stringResource(R.string.filter_videos, videoCount)) },
        )
        FilterChip(
            selected = selected == MediaFilter.Photos,
            onClick = { onSelect(MediaFilter.Photos) },
            label = { Text(stringResource(R.string.filter_photos, photoCount)) },
        )
    }
}
