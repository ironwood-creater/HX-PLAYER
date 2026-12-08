package com.mcplayer.app.ui.library.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mcplayer.app.R
import com.mcplayer.app.data.library.SortField
import com.mcplayer.app.data.library.SortOrder
import com.mcplayer.app.data.prefs.ViewMode

/*
 * Shared pieces used by the library screens: the brand title, toolbar buttons,
 * the list/grid switcher, the sort sheet, and the loading/empty states.
 */

/** Logo + "MC Player" shown in the home screen's top bar. */
@Composable
fun BrandTitle() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.mc_logo),
            contentDescription = null,
            modifier = Modifier.size(30.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
    }
}

/** Switches between list and grid. The icon shows what you'll switch TO. */
@Composable
fun ViewModeButton(viewMode: ViewMode, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        if (viewMode == ViewMode.List) {
            Icon(Icons.Rounded.GridView, contentDescription = stringResource(R.string.action_grid_view))
        } else {
            Icon(Icons.AutoMirrored.Rounded.ViewList, contentDescription = stringResource(R.string.action_list_view))
        }
    }
}

@Composable
fun SortButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = stringResource(R.string.action_sort))
    }
}

/**
 * Shows [items] as a list or a grid, with a smooth cross-fade when switching.
 * Used by every library screen, so list/grid behave the same everywhere.
 *
 * - [contentType] tells Compose which rows look alike, so it can reuse them
 *   while scrolling (this keeps long lists smooth).
 * - [isFullWidth] items (like ad cards) span the whole grid row.
 * - [gridMinSize] is the smallest width of one grid cell; the grid fits as many
 *   columns as it can (2 on most phones, more on tablets).
 */
@Composable
fun <T> ListOrGrid(
    items: List<T>,
    viewMode: ViewMode,
    key: (T) -> Any,
    contentPadding: PaddingValues,
    listItem: @Composable (T, Modifier) -> Unit,
    gridItem: @Composable (T, Modifier) -> Unit,
    modifier: Modifier = Modifier,
    contentType: (T) -> Any? = { null },
    isFullWidth: (T) -> Boolean = { false },
    gridMinSize: Dp = 160.dp,
    header: (@Composable () -> Unit)? = null,
) {
    Crossfade(targetState = viewMode, label = "list-grid", modifier = modifier) { mode ->
        when (mode) {
            ViewMode.List -> LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
                if (header != null) item(key = "header", contentType = "header") { header() }
                items(items, key = key, contentType = contentType) { item -> listItem(item, Modifier.animateItem()) }
            }
            ViewMode.Grid -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = gridMinSize),
                contentPadding = PaddingValues(
                    start = 10.dp,
                    end = 10.dp,
                    top = contentPadding.calculateTopPadding(),
                    bottom = contentPadding.calculateBottomPadding(),
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (header != null) item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") { header() }
                items(
                    items = items,
                    key = key,
                    span = { if (isFullWidth(it)) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                    contentType = contentType,
                ) { item -> gridItem(item, Modifier.animateItem()) }
            }
        }
    }
}

/**
 * The Scaffold's safe-area padding minus the bottom part. Lists use this so
 * they scroll behind the navigation bar (edge-to-edge) while still avoiding
 * the status bar, side navigation buttons and camera cutouts in landscape.
 */
@Composable
fun PaddingValues.exceptBottom(): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        top = calculateTopPadding(),
        end = calculateEndPadding(direction),
    )
}

/** Small grey line above a list, e.g. "128 videos · 2,040 photos in 12 folders". */
@Composable
fun SectionCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Android 14+: shown when the user shared only some videos or photos with MC Player. */
@Composable
fun PartialAccessBanner(onAllowAll: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 8.dp)) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                text = stringResource(R.string.partial_access_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 14.dp),
            )
            TextButton(onClick = onAllowAll) { Text(stringResource(R.string.partial_access_action)) }
        }
    }
}

/** Spinner + "Looking for videos and photos…" */
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.loading_library), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Friendly message for an empty screen. It scrolls, so pull-to-refresh still
 * works when there is nothing in the list.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    header: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        header?.invoke()
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 72.dp),
        ) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.size(88.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            if (body != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 360.dp),
                )
            }
        }
    }
}

/** Bottom sheet to choose the sort field and direction. Changes apply instantly. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortSheet(
    current: SortOrder,
    onChange: (SortOrder) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.sort_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        SortField.entries.forEach { field ->
            val selected = field == current.field
            ListItem(
                headlineContent = { Text(stringResource(field.labelRes)) },
                leadingContent = { Icon(field.icon, contentDescription = null) },
                trailingContent = { RadioButton(selected = selected, onClick = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .selectable(selected = selected, role = Role.RadioButton) { onChange(current.copy(field = field)) },
            )
        }
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .navigationBarsPadding(),
        ) {
            SegmentedButton(
                selected = !current.descending,
                onClick = { onChange(current.copy(descending = false)) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            ) { Text(stringResource(R.string.sort_ascending)) }
            SegmentedButton(
                selected = current.descending,
                onClick = { onChange(current.copy(descending = true)) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            ) { Text(stringResource(R.string.sort_descending)) }
        }
    }
}

private val SortField.labelRes: Int
    get() = when (this) {
        SortField.Name -> R.string.sort_name
        SortField.Date -> R.string.sort_date
        SortField.Size -> R.string.sort_size
        SortField.Length -> R.string.sort_length
    }

private val SortField.icon: ImageVector
    get() = when (this) {
        SortField.Name -> Icons.Rounded.SortByAlpha
        SortField.Date -> Icons.Rounded.CalendarMonth
        SortField.Size -> Icons.Rounded.SdStorage
        SortField.Length -> Icons.Rounded.Timer
    }
