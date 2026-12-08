package com.hxplayer.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.hxplayer.app.R
import com.hxplayer.app.data.model.Video
import com.hxplayer.app.ui.library.FolderScreen
import com.hxplayer.app.ui.library.HomeScreen
import com.hxplayer.app.ui.library.LibraryViewModel
import com.hxplayer.app.ui.library.SearchScreen
import com.hxplayer.app.ui.permission.MediaAccess
import com.hxplayer.app.ui.permission.MediaPermissionGate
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

/** Speed of the slide/fade between screens. */
private const val TRANSITION_MS = 260

/**
 * The root of the library UI: permission check first, then the screens.
 */
@Composable
fun HxApp() {
    Box(Modifier.fillMaxSize()) {
        MediaPermissionGate { access, requestAccess ->
            LibraryNavHost(partialAccess = access == MediaAccess.Partial, onRequestFullAccess = requestAccess, accessKey = access)
        }
    }
}

@Composable
private fun LibraryNavHost(
    partialAccess: Boolean,
    onRequestFullAccess: () -> Unit,
    accessKey: MediaAccess,
) {
    // One ViewModel shared by all library screens, so they show the same data.
    val viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Coming back to HX Player: re-scan quietly (new downloads, or more videos shared).
    LifecycleResumeEffect(accessKey) {
        viewModel.reloadSilently()
        onPauseOrDispose { }
    }

    // Phase 1 placeholder: the real player is added in Phase 2.
    val comingSoon = stringResource(R.string.player_coming_soon)
    val playVideo: (Video) -> Unit = {
        scope.launch { snackbarHostState.showSnackbar(comingSoon) }
    }

    Box(Modifier.fillMaxSize()) {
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
                HomeScreen(
                    state = state,
                    partialAccess = partialAccess,
                    onRequestFullAccess = onRequestFullAccess,
                    onRefresh = viewModel::refresh,
                    onToggleViewMode = viewModel::toggleViewMode,
                    onSortOrderChange = viewModel::setSortOrder,
                    onSearchClick = { navController.navigate(SearchRoute) { launchSingleTop = true } },
                    onFolderClick = { folder -> navController.navigate(FolderRoute(folder.id)) { launchSingleTop = true } },
                )
            }
            composable<FolderRoute> { entry ->
                val route = entry.toRoute<FolderRoute>()
                FolderScreen(
                    folder = state.folder(route.folderId),
                    viewMode = state.viewMode,
                    sortOrder = state.sortOrder,
                    onBack = { navController.popBackStack() },
                    onToggleViewMode = viewModel::toggleViewMode,
                    onSortOrderChange = viewModel::setSortOrder,
                    onVideoClick = playVideo,
                )
            }
            composable<SearchRoute> {
                val query by viewModel.searchQuery.collectAsStateWithLifecycle()
                val results by viewModel.searchResults.collectAsStateWithLifecycle()
                SearchScreen(
                    query = query,
                    results = results,
                    onQueryChange = viewModel::onSearchQueryChange,
                    onBack = { navController.popBackStack() },
                    onVideoClick = playVideo,
                )
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
        )
    }
}
