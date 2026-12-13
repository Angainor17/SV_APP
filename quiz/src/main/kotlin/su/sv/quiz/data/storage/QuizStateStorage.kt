package su.sv.quiz.data.storage

import kotlinx.coroutines.flow.Flow
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.model.QuizResult
import su.sv.quiz.domain.model.QuizState

/**
 * Персистентное хранилище прогресса и лучших результатов квизов.
 *
 * Интерфейс выделен, чтобы data-layer и unit-тесты не зависели от Android Context/DataStore:
 * в тестах используется in-memory реализация, в приложении — [QuizStateStorageImpl].
 */
interface QuizStateStorage {

    /** Горячий поток актуального состояния; эмитит при каждом изменении. */
    val stateFlow: Flow<QuizState>

    /** One-shot снимок состояния. */
    suspend fun snapshot(): QuizState

    /** Сохранить/обновить прогресс прохождения квиза (upsert по [QuizProgress.quizId]). */
    suspend fun saveProgress(progress: QuizProgress)

    /** Удалить прогресс прохождения (вызывается при завершении квиза). */
    suspend fun clearProgress(quizId: String)

    /** Сохранить результат, оставляя лучший по проценту (upsert по [QuizResult.quizId]). */
    suspend fun saveResult(result: QuizResult)

    /** Полностью очистить хранилище. Используется в UI-тестах для изоляции. */
    suspend fun clearAll()
}
