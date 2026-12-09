package com.mcplayer.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.github.takahirom.roborazzi.captureRoboImage
import com.mcplayer.app.data.library.MediaFilter
import com.mcplayer.app.data.library.SortField
import com.mcplayer.app.data.library.SortOrder
import com.mcplayer.app.data.library.search
import com.mcplayer.app.data.library.sortedBy
import com.mcplayer.app.data.model.MediaItem
import com.mcplayer.app.data.prefs.ViewMode
import com.mcplayer.app.ui.library.FolderScreen
import com.mcplayer.app.ui.library.HomeScreen
import com.mcplayer.app.ui.library.LibraryUiState
import com.mcplayer.app.ui.library.SearchScreen
import com.mcplayer.app.ui.permission.PermissionScreen
import com.mcplayer.app.ui.photo.PhotoViewerScreen
import com.mcplayer.app.ui.theme.McTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws each screen with sample data and saves a picture to
 * app/src/test/screenshots/. Useful to check the design without a phone.
 * Ads show as grey stand-ins here (real ads only load on a phone).
 *
 * Record new pictures:  ./gradlew recordRoborazziDebug
 * Check nothing changed: ./gradlew verifyRoborazziDebug
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val state = LibraryUiState(
        isLoading = false,
        folders = SampleLibrary.folders(),
        totalVideos = SampleLibrary.videoCount,
        totalPhotos = SampleLibrary.photoCount,
        viewMode = ViewMode.List,
        sortOrder = SortOrder(),
    )

    private fun folder(name: String, order: SortOrder = SortOrder()) = SampleLibrary.folders(order).first { it.name == name }

    @OptIn(ExperimentalCoilApi::class)
    private fun screen(content: @Composable () -> Unit) {
        // Give Coil fake pictures instead of reading real files.
        val previewHandler = AsyncImagePreviewHandler { request ->
            when (val data = request.data) {
                is MediaItem -> SampleLibrary.fakePicture(data.id + if (data.isPhoto) 3 else 0)
                is Uri -> SampleLibrary.fakePicture((data.lastPathSegment?.toLongOrNull() ?: 0L) + 3, 900, 1200)
                else -> SampleLibrary.fakePicture(0)
            }.asImage()
        }
        compose.setContent {
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalAsyncImagePreviewHandler provides previewHandler,
            ) {
                McTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
                }
            }
        }
    }

    private fun save(name: String) = compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")

    @Composable
    private fun Home(state: LibraryUiState, partialAccess: Boolean = false, showAds: Boolean = true) {
        HomeScreen(
            state = state,
            partialAccess = partialAccess,
            showAds = showAds,
            privacyOptionsRequired = true,
            onRequestFullAccess = {},
            onRefresh = {},
            onToggleViewMode = {},
            onSortOrderChange = {},
            onSearchClick = {},
            onFolderClick = {},
            onPrivacyOptionsClick = {},
            onAboutClick = {},
        )
    }

    @Composable
    private fun Folder(name: String, viewMode: ViewMode, order: SortOrder = SortOrder(), filter: MediaFilter = MediaFilter.All) {
        FolderScreen(
            folder = folder(name, order),
            viewMode = viewMode,
            sortOrder = order,
            showAds = true,
            onBack = {},
            onToggleViewMode = {},
            onSortOrderChange = {},
            onItemClick = {},
            initialFilter = filter,
        )
    }

    @Test
    fun permission() {
        screen { PermissionScreen(blockedBySystem = false, onAllowClick = {}, onOpenSettingsClick = {}) }
        save("01_permission")
    }

    @Test
    fun homeList() {
        screen { Home(state) }
        save("02_home_list")
    }

    @Test
    fun homeGridWithPartialAccess() {
        screen { Home(state.copy(viewMode = ViewMode.Grid), partialAccess = true) }
        save("03_home_grid_partial_access")
    }

    @Test
    fun folderVideosList() {
        screen { Folder("Movies", ViewMode.List, SortOrder(SortField.Name, descending = false)) }
        save("04_folder_videos_list")
    }

    @Test
    fun folderMixedGrid() {
        screen { Folder("Camera", ViewMode.Grid) }
        save("05_folder_videos_and_photos_grid")
    }

    @Test
    fun folderPhotoGallery() {
        screen { Folder("Camera", ViewMode.Grid, filter = MediaFilter.Photos) }
        save("06_folder_photo_gallery")
    }

    @Test
    fun photoViewer() {
        val camera = folder("Camera")
        screen { PhotoViewerScreen(photos = camera.photos, startPhotoId = camera.photos[1].id, isLoading = false, onBack = {}) }
        save("07_photo_viewer")
    }

    @Test
    fun search() {
        val results = SampleLibrary.items.search("2025").sortedBy(SortOrder()) // newest first, like the app
        screen { SearchScreen(query = "2025", results = results, onQueryChange = {}, onBack = {}, onItemClick = {}) }
        save("08_search")
    }

    @Test
    fun emptyLibrary() {
        screen { Home(LibraryUiState(isLoading = false), showAds = false) }
        save("09_empty")
    }
}
