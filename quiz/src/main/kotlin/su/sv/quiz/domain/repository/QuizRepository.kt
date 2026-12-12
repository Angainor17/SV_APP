package su.sv.quiz.domain.repository

import kotlinx.coroutines.flow.Flow
import su.sv.quiz.domain.model.Quiz
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.model.QuizResult
import su.sv.quiz.domain.model.QuizState
import su.sv.quiz.domain.model.QuizTheme

/**
 * Репозиторий квизов.
 *
 * Единственная точка доступа презентационного слоя к данным квизов.
 * Контент квизов отдаёт [su.sv.quiz.data.source.QuizDataSource] (API svremya.su);
 * прогресс прохождений и лучшие результаты персистит
 * [su.sv.quiz.data.storage.QuizStateStorage] (DataStore).
 */
interface QuizRepository {

    /** Получить список тем с количеством квизов в каждой. */
    suspend fun getThemes(): Result<List<QuizTheme>>

    /** Получить новые квизы (созданные за последние 14 дней), не более [limit]. */
    suspend fun getNewQuizzes(limit: Int): Result<List<Quiz>>

    /** Получить квизы указанной темы. */
    suspend fun getQuizzesByTheme(themeId: String): Result<List<Quiz>>

    /** Получить квиз по идентификатору. */
    suspend fun getQuiz(quizId: String): Result<Quiz>

    /** Получить историю прохождений (лучшие результаты), новые — сверху. */
    suspend fun getHistory(): Result<List<QuizResult>>

    /** Сохранить результат прохождения (хранится лучший результат по квизу). */
    suspend fun saveResult(result: QuizResult): Result<Unit>

    /** Горячий поток персистентного состояния (незавершённые прохождения + лучшие результаты). */
    fun getQuizStateFlow(): Flow<QuizState>

    /** Сохранить/обновить прогресс прохождения квиза. */
    suspend fun saveProgress(progress: QuizProgress): Result<Unit>

    /** Удалить прогресс прохождения квиза (при завершении). */
    suspend fun clearProgress(quizId: String): Result<Unit>
}
