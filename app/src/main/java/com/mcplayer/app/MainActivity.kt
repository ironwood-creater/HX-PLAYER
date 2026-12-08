package com.mcplayer.app

import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.mcplayer.app.ui.McApp
import com.mcplayer.app.ui.theme.McTheme

/**
 * The screen Android opens when you tap the MC Player icon.
 * It shows the library (folders, videos, photos). The video player gets its
 * own screen in Phase 2.
 */
class MainActivity : ComponentActivity() {

    /** Becomes true when the folder list (or the permission screen) is ready. */
    @Volatile
    private var contentReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // The launch screen: the MC Player logo on the dark background.
        // It stays until the folders are loaded, so you go straight from the
        // logo to your folders. To never keep you waiting, it leaves after
        // MAX_SPLASH_MS even if loading takes longer (a spinner shows then).
        val splash = installSplashScreen()
        val start = SystemClock.uptimeMillis()
        splash.setKeepOnScreenCondition {
            !contentReady && SystemClock.uptimeMillis() - start < MAX_SPLASH_MS
        }
        // A short fade instead of a sudden cut.
        splash.setOnExitAnimationListener { provider ->
            provider.view.animate()
                .alpha(0f)
                .setDuration(SPLASH_FADE_MS)
                .withEndAction { provider.remove() }
                .start()
        }

        // Draw behind the status and navigation bars, with light icons on our dark theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val adsManager = (application as McApplication).container.adsManager
        // Once per app launch (not when the phone rotates): check the user's ad
        // privacy choice, showing Google's consent form if the law requires it.
        if (savedInstanceState == null) adsManager.gatherConsent(this)

        setContent {
            McTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    McApp(adsManager = adsManager, onReady = { contentReady = true })
                }
            }
        }
    }

    private companion object {
        const val MAX_SPLASH_MS = 1_500L
        const val SPLASH_FADE_MS = 220L
    }
}
