package com.hxplayer.app.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hxplayer.app.R
import com.hxplayer.app.data.library.SortOrder
import com.hxplayer.app.data.model.Video
import com.hxplayer.app.data.model.VideoFolder
import com.hxplayer.app.data.prefs.ViewMode
import com.hxplayer.app.ui.library.components.EmptyState
import com.hxplayer.app.ui.library.components.ListOrGrid
import com.hxplayer.app.ui.library.components.SectionCaption
import com.hxplayer.app.ui.library.components.SortButton
import com.hxplayer.app.ui.library.components.SortSheet
import com.hxplayer.app.ui.library.components.VideoGridItem
import com.hxplayer.app.ui.library.components.VideoListItem
import com.hxplayer.app.ui.library.components.ViewModeButton
import com.hxplayer.app.ui.library.components.exceptBottom
import com.hxplayer.app.ui.library.components.folderDisplayName
import com.hxplayer.app.ui.library.components.formatFileSize

/** Shows the videos inside one folder. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderScreen(
    folder: VideoFolder?,
    viewMode: ViewMode,
    sortOrder: SortOrder,
    onBack: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onVideoClick: (Video) -> Unit,
) {
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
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
                                text = pluralStringResource(R.plurals.video_count, folder.videoCount, folder.videoCount) +
                                    " · " + formatFileSize(folder.totalSizeBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding.exceptBottom())

        if (folder == null || folder.videos.isEmpty()) {
            // The folder was emptied or deleted while open.
            EmptyState(
                icon = Icons.Rounded.FolderOff,
                title = stringResource(R.string.empty_folder),
                modifier = contentModifier,
            )
        } else {
            ListOrGrid(
                items = folder.videos,
                viewMode = viewMode,
                key = { it.id },
                contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 16.dp),
                header = if (folder.path.isNotEmpty()) {
                    { SectionCaption(folder.path) }
                } else {
                    null
                },
                listItem = { video, modifier -> VideoListItem(video, onClick = { onVideoClick(video) }, modifier = modifier) },
                gridItem = { video, modifier -> VideoGridItem(video, onClick = { onVideoClick(video) }, modifier = modifier) },
                modifier = contentModifier,
            )
        }
    }

    if (showSortSheet) {
        SortSheet(current = sortOrder, onChange = onSortOrderChange, onDismiss = { showSortSheet = false })
    }
}
