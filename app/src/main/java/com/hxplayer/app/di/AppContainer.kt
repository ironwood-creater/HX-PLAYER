package com.hxplayer.app.di

import android.content.Context
import com.hxplayer.app.data.media.MediaStoreVideoSource
import com.hxplayer.app.data.media.VideoRepository
import com.hxplayer.app.data.prefs.UserPreferencesRepository
import com.hxplayer.app.data.prefs.settingsDataStore

/**
 * Creates the app's shared objects once and hands them out.
 *
 * This is "manual dependency injection": instead of a framework, one simple
 * class builds everything. Screens get what they need from here (see
 * LibraryViewModel.Factory). New services (database, player settings, ads...)
 * are added here in later phases.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val videoRepository: VideoRepository by lazy {
        VideoRepository(MediaStoreVideoSource(appContext.contentResolver))
    }

    val preferences: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext.settingsDataStore)
    }
}
