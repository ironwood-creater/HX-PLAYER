package com.hxplayer.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hxplayer.app.data.library.SortField
import com.hxplayer.app.data.library.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

/** The one settings file for the whole app (stored privately on the device). */
val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** How the library shows items. */
enum class ViewMode { List, Grid }

/** Choices the user made on the library screens. */
data class LibraryPreferences(
    val viewMode: ViewMode = ViewMode.List,
    val sortOrder: SortOrder = SortOrder(),
)

/**
 * Saves and loads user choices with Jetpack DataStore, so they survive
 * closing the app. More settings (theme, decoder, gestures...) join in Phase 6.
 */
class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    val libraryPreferences: Flow<LibraryPreferences> = dataStore.data
        .catch { error ->
            // A damaged settings file should never crash the app: fall back to defaults.
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs ->
            LibraryPreferences(
                viewMode = enumValueOrDefault(prefs[Keys.VIEW_MODE], ViewMode.List),
                sortOrder = SortOrder(
                    field = enumValueOrDefault(prefs[Keys.SORT_FIELD], SortField.Date),
                    descending = prefs[Keys.SORT_DESCENDING] ?: true,
                ),
            )
        }
        .distinctUntilChanged()

    suspend fun setViewMode(mode: ViewMode) {
        dataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setSortOrder(order: SortOrder) {
        dataStore.edit {
            it[Keys.SORT_FIELD] = order.field.name
            it[Keys.SORT_DESCENDING] = order.descending
        }
    }

    private object Keys {
        val VIEW_MODE = stringPreferencesKey("library_view_mode")
        val SORT_FIELD = stringPreferencesKey("library_sort_field")
        val SORT_DESCENDING = booleanPreferencesKey("library_sort_descending")
    }
}

/** Reads a saved enum name safely; unknown or missing values give [default]. */
private inline fun <reified T : Enum<T>> enumValueOrDefault(name: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
