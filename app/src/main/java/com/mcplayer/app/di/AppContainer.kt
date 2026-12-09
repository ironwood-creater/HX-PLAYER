package com.mcplayer.app.di

import android.content.Context
import com.mcplayer.app.ads.AdsManager
import com.mcplayer.app.ads.InterstitialAdController
import com.mcplayer.app.data.media.MediaRepository
import com.mcplayer.app.data.media.MediaStoreSource
import com.mcplayer.app.data.prefs.UserPreferencesRepository
import com.mcplayer.app.data.prefs.settingsDataStore

/**
 * Creates the app's shared objects once and hands them out.
 *
 * This is "manual dependency injection": instead of a framework, one simple
 * class builds everything. Screens get what they need from here (see
 * LibraryViewModel.Factory). New services (database, player settings...)
 * are added here in later phases.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** All videos and photos on the device. */
    val mediaRepository: MediaRepository by lazy {
        MediaRepository(MediaStoreSource(appContext.contentResolver))
    }

    /** Saved user choices (list/grid, sort order). */
    val preferences: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext.settingsDataStore)
    }

    /** Ad consent and the Google Mobile Ads SDK. */
    val adsManager: AdsManager by lazy { AdsManager(appContext) }

    /** The full-screen ad that may show after a video (shared, so its "every 3 minutes" rule works app-wide). */
    val interstitialAds: InterstitialAdController by lazy { InterstitialAdController(appContext, adsManager) }
}
