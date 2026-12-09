package com.mcplayer.app.ui.player

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mcplayer.app.McApplication
import com.mcplayer.app.R
import com.mcplayer.app.ads.InterstitialAdController
import com.mcplayer.app.data.model.MediaItem
import com.mcplayer.app.ui.theme.McTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The full-screen video player.
 *
 * It opens in two ways:
 *  1. Tapping a video in MC Player's library ([newIntent]).
 *  2. "Open with MC Player" from another app (a file manager, WhatsApp...),
 *     through the intent filter in AndroidManifest.xml.
 *
 * The screen turns to match the video's shape, hides the status and navigation
 * bars, and keeps the display on while playing.
 */
class PlayerActivity : ComponentActivity() {

    private val viewModel: PlayerViewModel by viewModels { PlayerViewModel.Factory }
    private val interstitialAds: InterstitialAdController
        get() = (application as McApplication).container.interstitialAds

    private var source: PlaybackSource? = null

    /** True once the player is closing (maybe showing an ad first). */
    private var closing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        if (!openFrom(intent)) return
        hideSystemBars()

        // Back button / gesture: close the player (maybe with an ad first).
        onBackPressedDispatcher.addCallback(this) { close() }

        // Turn the screen to match the video's shape (landscape for wide videos).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState
                    .map { screenOrientationFor(it.videoWidth, it.videoHeight, it.pixelRatio) }
                    .distinctUntilChanged()
                    .collect { orientation -> requestedOrientation = orientation }
            }
        }

        setContent {
            McTheme(darkTheme = true) {
                PlayerScreen(viewModel = viewModel, onClose = ::close)
            }
        }
    }

    /** A second video opened while this one is on screen: switch to it. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!closing) {
            setIntent(intent)
            openFrom(intent)
        }
    }

    /**
     * Reads the video to play from [intent] and starts it.
     * Returns false (and closes) if the intent has no video.
     */
    private fun openFrom(intent: Intent): Boolean {
        val newSource = sourceFrom(intent)
        if (newSource == null) {
            Toast.makeText(this, R.string.player_open_failed, Toast.LENGTH_LONG).show()
            finish()
            return false
        }
        source = newSource
        viewModel.open(newSource)
        // Get a full-screen ad ready for when this video closes.
        if (newSource.fromLibrary) interstitialAds.preload()
        return true
    }

    private fun sourceFrom(intent: Intent): PlaybackSource? {
        val uri = intent.data ?: return null
        val fromLibrary = intent.getBooleanExtra(EXTRA_FROM_LIBRARY, false)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: displayNameOf(uri)
        return PlaybackSource(uri = uri, title = title, fromLibrary = fromLibrary)
    }

    /** The file name of a video shared by another app, e.g. "Movie.mkv". */
    private fun displayNameOf(uri: Uri): String {
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            try {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getString(0)
                }
            } catch (_: Exception) {
                // Some apps don't share the name (or the permission expired): use the address instead.
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: getString(R.string.player_untitled)
    }

    /**
     * Closes the player. For videos opened from the library, a full-screen ad
     * may show first (see InterstitialPolicy for the rules); the player
     * closes when the ad does.
     */
    private fun close() {
        if (closing) return
        closing = true
        viewModel.pause()
        val showingAd = source?.fromLibrary == true &&
            interstitialAds.showIfAllowed(this, viewModel.watchedMs(), onClosed = ::finish)
        if (!showingAd) finish()
    }

    override fun onStart() {
        super.onStart()
        if (!closing) viewModel.onVisible()
    }

    override fun onStop() {
        super.onStop()
        // Phase 5 adds background play; for now the video pauses when you leave.
        if (!isChangingConfigurations) viewModel.onHidden()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Dialogs and other apps can bring the bars back; hide them again.
        if (hasFocus) hideSystemBars()
    }

    /** Full screen: hides the status and navigation bars. A swipe from the edge shows them briefly. */
    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        private const val EXTRA_TITLE = "com.mcplayer.app.extra.TITLE"
        private const val EXTRA_FROM_LIBRARY = "com.mcplayer.app.extra.FROM_LIBRARY"

        /** Opens [video] from MC Player's library. */
        fun newIntent(context: Context, video: MediaItem): Intent =
            Intent(context, PlayerActivity::class.java)
                .setData(video.uri)
                .putExtra(EXTRA_TITLE, video.title)
                .putExtra(EXTRA_FROM_LIBRARY, true)
    }
}
