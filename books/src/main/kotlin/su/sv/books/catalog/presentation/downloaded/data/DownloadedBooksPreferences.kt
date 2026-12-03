package su.sv.books.catalog.presentation.downloaded.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.downloadedBooksDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "downloaded_books_prefs",
)

/**
 * Настройки экрана скачанных книг.
 */
@Singleton
class DownloadedBooksPreferences @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {

    private object PreferencesKeys {
        val SWIPE_HINT_SHOWN = booleanPreferencesKey("downloaded_books_swipe_hint_shown")
    }

    /**
     * Показывалась ли подсказка о свайпе-удалении.
     */
    val swipeHintShown: Flow<Boolean> = context.downloadedBooksDataStore.data
        .map { preferences -> preferences[PreferencesKeys.SWIPE_HINT_SHOWN] ?: false }

    /**
     * Отметить подсказку о свайпе-удалении как показанную.
     */
    suspend fun markSwipeHintShown() {
        context.downloadedBooksDataStore.edit { preferences ->
            preferences[PreferencesKeys.SWIPE_HINT_SHOWN] = true
        }
    }
}
