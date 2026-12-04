package su.sv.books.catalog.presentation.bookmarks.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import su.sv.commonarchitecture.di.module.DispatcherProvider
import javax.inject.Inject
import javax.inject.Singleton

private val Context.bookmarksViewModeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bookmarks_view_mode",
)

/**
 * Repository для сохранения режима просмотра закладок.
 */
@Singleton
class BookmarksViewModePrefsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatcherProvider: DispatcherProvider,
) {

    private object PreferencesKeys {
        val VIEW_MODE = stringPreferencesKey("view_mode")
    }

    /**
     * Получить сохранённый режим просмотра.
     */
    val viewMode: Flow<String> = context.bookmarksViewModeDataStore.data
        .map { preferences -> preferences[PreferencesKeys.VIEW_MODE] ?: DEFAULT_VIEW_MODE }

    /**
     * Сохранить режим просмотра.
     */
    suspend fun saveViewMode(mode: String) {
        context.bookmarksViewModeDataStore.edit { preferences ->
            preferences[PreferencesKeys.VIEW_MODE] = mode
        }
    }

    /**
     * Однократный перенос режима из legacy SharedPreferences в DataStore, чтобы пользователи
     * не теряли выбранный режим после миграции. Старый файл после переноса очищается.
     */
    suspend fun migrateLegacyPrefs() = withContext(dispatcherProvider.io) {
        val legacy = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        val legacyMode = legacy.getString(LEGACY_KEY_VIEW_MODE, null) ?: return@withContext
        context.bookmarksViewModeDataStore.edit { preferences ->
            if (preferences[PreferencesKeys.VIEW_MODE] == null) {
                preferences[PreferencesKeys.VIEW_MODE] = legacyMode
            }
        }
        legacy.edit().clear().apply()
    }

    companion object {
        private const val LEGACY_PREFS_NAME = "bookmarks_view_mode"
        private const val LEGACY_KEY_VIEW_MODE = "view_mode"

        const val MODE_LIST = "LIST"
        const val MODE_BY_BOOK = "BY_BOOK"

        private const val DEFAULT_VIEW_MODE = MODE_LIST
    }
}
