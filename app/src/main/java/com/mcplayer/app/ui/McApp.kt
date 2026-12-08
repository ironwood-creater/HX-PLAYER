package com.mcplayer.app.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.mcplayer.app.R
import com.mcplayer.app.ads.AdsManager
import com.mcplayer.app.ads.NativeAdSlot
import com.mcplayer.app.ads.NativeAdsViewModel
import com.mcplayer.app.data.model.MediaItem
import com.mcplayer.app.ui.library.FolderScreen
import com.mcplayer.app.ui.library.HomeScreen
import com.mcplayer.app.ui.library.LibraryViewModel
import com.mcplayer.app.ui.library.SearchScreen
import com.mcplayer.app.ui.permission.MediaAccess
import com.mcplayer.app.ui.permission.MediaPermissionGate
import com.mcplayer.app.ui.photo.PhotoViewerScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/*
 * The app's screens ("routes") and how to move between them.
 * @Serializable lets Navigation pass these safely, e.g. which folder to open.
 */
@Serializable
data object HomeRoute

@Serializable
data class FolderRoute(val folderId: Long)

@Serializable
data object SearchRoute

/** The photo viewer, opened on one photo of one folder. */
@Serializable
data class PhotoRoute(val folderId: Long, val photoId: Long)

/** Speed of the slide/fade between screens. */
private const val TRANSITION_MS = 260

/**
 * The root of the app's UI: permission check first, then the screens.
 *
 * [onReady] is called once the first real screen can be shown (the folder
 * list has loaded, or the permission screen is up). MainActivity keeps the
 * launch logo on screen until then.
 */
@Composable
fun McApp(adsManager: AdsManager, onReady: () -> Unit = {}) {
    Box(Modifier.fillMaxSize()) {
        MediaPermissionGate(onPermissionScreenShown = onReady) { access, requestAccess ->
            LibraryNavHost(
                adsManager = adsManager,
                partialAccess = access == MediaAccess.Partial,
                onRequestFullAccess = requestAccess,
                accessKey = access,
                onReady = onReady,
            )
        }
    }
}

@Composable
private fun LibraryNavHost(
    adsManager: AdsManager,
    partialAccess: Boolean,
    onRequestFullAccess: () -> Unit,
    accessKey: MediaAccess,
    onReady: () -> Unit,
) {
    // One ViewModel shared by all library screens, so they show the same data.
    val viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val showAds by adsManager.canShowAds.collectAsStateWithLifecycle()
    val privacyOptionsRequired by adsManager.privacyOptionsRequired.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // The folders are ready: the launch logo can go away.
    val currentOnReady by rememberUpdatedState(onReady)
    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) currentOnReady()
    }

    // Coming back to MC Player: re-scan quietly (new downloads, or more files shared).
    LifecycleResumeEffect(accessKey) {
        viewModel.reloadSilently()
        onPauseOrDispose { }
    }

    // Videos: the player is added in Phase 2. Photos: open the photo viewer.
    val comingSoon = stringResource(R.string.player_coming_soon)
    val openItem: (MediaItem) -> Unit = { item ->
        if (item.isPhoto) {
            navController.navigateOnce(PhotoRoute(folderId = item.folderId, photoId = item.id))
        } else {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(comingSoon)
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        enterTransition = { fadeIn(tween(TRANSITION_MS)) + slideIntoContainer(SlideDirection.Start, tween(TRANSITION_MS)) { it / 8 } },
        exitTransition = { fadeOut(tween(TRANSITION_MS)) },
        popEnterTransition = { fadeIn(tween(TRANSITION_MS)) },
        popExitTransition = { fadeOut(tween(TRANSITION_MS)) + slideOutOfContainer(SlideDirection.End, tween(TRANSITION_MS)) { it / 8 } },
        modifier = Modifier.fillMaxSize(),
    ) {
        composable<HomeRoute> {
            // Ad cards live as long as the home screen, so scrolling doesn't reload them.
            val nativeAds: NativeAdsViewModel = viewModel(factory = NativeAdsViewModel.Factory)
            HomeScreen(
                state = state,
                partialAccess = partialAccess,
                showAds = showAds,
                privacyOptionsRequired = privacyOptionsRequired,
                onRequestFullAccess = onRequestFullAccess,
                onRefresh = viewModel::refresh,
                onToggleViewMode = viewModel::toggleViewMode,
                onSortOrderChange = viewModel::setSortOrder,
                onSearchClick = { navController.navigateOnce(SearchRoute) },
                onFolderClick = { folder -> navController.navigateOnce(FolderRoute(folder.id)) },
                onPrivacyOptionsClick = { activity?.let(adsManager::showPrivacyOptions) },
                snackbarHostState = snackbarHostState,
                adSlot = { slot, slotModifier -> NativeAdSlot(slot, nativeAds, slotModifier) },
            )
        }
        composable<FolderRoute> { entry ->
            val route = entry.toRoute<FolderRoute>()
            FolderScreen(
                folder = state.folder(route.folderId),
                viewMode = state.viewMode,
                sortOrder = state.sortOrder,
                showAds = showAds,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onToggleViewMode = viewModel::toggleViewMode,
                onSortOrderChange = viewModel::setSortOrder,
                onItemClick = openItem,
                snackbarHostState = snackbarHostState,
            )
        }
        composable<SearchRoute> {
            val query by viewModel.searchQuery.collectAsStateWithLifecycle()
            val results by viewModel.searchResults.collectAsStateWithLifecycle()
            SearchScreen(
                query = query,
                results = results,
                onQueryChange = viewModel::onSearchQueryChange,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onItemClick = openItem,
                snackbarHostState = snackbarHostState,
            )
        }
        composable<PhotoRoute>(
            enterTransition = { fadeIn(tween(TRANSITION_MS)) },
            popExitTransition = { fadeOut(tween(TRANSITION_MS)) },
        ) { entry ->
            val route = entry.toRoute<PhotoRoute>()
            PhotoViewerScreen(
                photos = state.folder(route.folderId)?.photos.orEmpty(),
                startPhotoId = route.photoId,
                isLoading = state.isLoading,
                onBack = dropUnlessResumed { navController.popBackStack() },
            )
        }
    }
}

/*
 * About dropUnlessResumed { } on the Back buttons: it ignores taps while a
 * screen is already closing, so a quick double tap on Back can never close
 * the home screen too (which would leave a blank window).
 */

/** Opens [route], ignoring a double tap that would open the same screen twice. */
private fun NavHostController.navigateOnce(route: Any) {
    navigate(route) { launchSingleTop = true }
}
