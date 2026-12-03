package su.sv.main.badge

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

private val Context.badgeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "navigation_badges",
)

/**
 * Менеджер для управления состоянием бейджей "new" в навигации.
 */
@Singleton
class BadgeManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {

    private object PreferencesKeys {
        val WIKI_VISITED = booleanPreferencesKey("wiki_visited")
    }

    /**
     * Посещал ли пользователь Wiki (бейдж "new" скрыт).
     */
    val wikiVisited: Flow<Boolean> = context.badgeDataStore.data
        .map { preferences -> preferences[PreferencesKeys.WIKI_VISITED] ?: false }

    /**
     * Отметить Wiki как посещённый (скрыть бейдж).
     */
    suspend fun markWikiAsVisited() {
        context.badgeDataStore.edit { preferences ->
            preferences[PreferencesKeys.WIKI_VISITED] = true
        }
    }
}
