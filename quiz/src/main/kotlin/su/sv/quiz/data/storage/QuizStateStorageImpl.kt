package su.sv.quiz.data.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.model.QuizResult
import su.sv.quiz.domain.model.QuizState
import javax.inject.Inject
import javax.inject.Singleton

private val Context.quizStateDataStore: DataStore<Preferences> by preferencesDataStore(name = "quiz_state")

/**
 * Реализация [QuizStateStorage] на DataStore Preferences.
 *
 * Две карты (`quizId → QuizProgress`, `quizId → QuizResult`) сериализуются в JSON (Gson)
 * и лежат в одном файле `quiz_state`. DataStore сам разруливает IO-поток и сериализует
 * записи, поэтому методы можно вызывать из любого диспатчера.
 *
 * Заменяет прежнюю in-memory карту `bestResults` — состояние теперь переживает рестарт.
 */
@Singleton
class QuizStateStorageImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val gson: Gson,
) : QuizStateStorage {

    private val progressKey = stringPreferencesKey("progress_json")
    private val resultsKey = stringPreferencesKey("results_json")

    override val stateFlow: Flow<QuizState> = context.quizStateDataStore.data.map { prefs ->
        QuizState(
            progress = decodeMap(prefs[progressKey]),
            results = decodeMap(prefs[resultsKey]),
        )
    }

    override suspend fun snapshot(): QuizState = stateFlow.first()

    override suspend fun saveProgress(progress: QuizProgress) {
        context.quizStateDataStore.edit { prefs ->
            val current = decodeMap<QuizProgress>(prefs[progressKey]).toMutableMap()
            current[progress.quizId] = progress
            prefs[progressKey] = encodeMap(current)
        }
    }

    override suspend fun clearProgress(quizId: String) {
        context.quizStateDataStore.edit { prefs ->
            val current = decodeMap<QuizProgress>(prefs[progressKey]).toMutableMap()
            if (current.remove(quizId) != null) {
                prefs[progressKey] = encodeMap(current)
            }
        }
    }

    override suspend fun saveResult(result: QuizResult) {
        context.quizStateDataStore.edit { prefs ->
            val current = decodeMap<QuizResult>(prefs[resultsKey]).toMutableMap()
            val existing = current[result.quizId]
            if (existing == null || result.percentage > existing.percentage) {
                current[result.quizId] = result
                prefs[resultsKey] = encodeMap(current)
            }
        }
    }

    override suspend fun clearAll() {
        context.quizStateDataStore.edit { prefs -> prefs.clear() }
    }

    private inline fun <reified V> decodeMap(json: String?): Map<String, V> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val type = object : TypeToken<Map<String, V>>() {}.type
            gson.fromJson<Map<String, V>>(json, type) ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    private inline fun <reified V> encodeMap(map: Map<String, V>): String = gson.toJson(map)
}
