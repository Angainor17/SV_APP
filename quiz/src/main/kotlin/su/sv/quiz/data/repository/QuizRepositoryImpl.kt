package su.sv.quiz.data.repository

import kotlinx.coroutines.flow.Flow
import su.sv.quiz.data.source.QuizDataSource
import su.sv.quiz.data.storage.QuizStateStorage
import su.sv.quiz.domain.model.Quiz
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.model.QuizResult
import su.sv.quiz.domain.model.QuizState
import su.sv.quiz.domain.model.QuizTheme
import su.sv.quiz.domain.repository.QuizRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Реализация [QuizRepository].
 *
 * Контент квизов — через [QuizDataSource] (API svremya.su).
 * Прогресс прохождений и лучшие результаты — через [QuizStateStorage] (DataStore),
 * состояние переживает рестарт приложения.
 */
@Singleton
class QuizRepositoryImpl @Inject constructor(
    private val dataSource: QuizDataSource,
    private val storage: QuizStateStorage,
) : QuizRepository {

    override suspend fun getThemes(): Result<List<QuizTheme>> = runCatching {
        val themes = dataSource.getThemes()
        val quizzes = dataSource.getQuizzes()
        themes.map { theme ->
            theme.copy(quizCount = quizzes.count { it.themeId == theme.id })
        }
    }

    override suspend fun getNewQuizzes(limit: Int): Result<List<Quiz>> = runCatching {
        val cutoff = System.currentTimeMillis() - NEW_QUIZ_WINDOW_MS
        dataSource.getQuizzes()
            .filter { it.createdAtEpochMillis >= cutoff }
            .take(limit)
    }

    override suspend fun getQuizzesByTheme(themeId: String): Result<List<Quiz>> = runCatching {
        dataSource.getQuizzes().filter { it.themeId == themeId }
    }

    override suspend fun getQuiz(quizId: String): Result<Quiz> = runCatching {
        dataSource.getQuiz(quizId) ?: throw NoSuchElementException("Квиз не найден: $quizId")
    }

    override suspend fun getHistory(): Result<List<QuizResult>> = runCatching {
        storage.snapshot().results.values.sortedByDescending { it.completedAtEpochMillis }
    }

    override suspend fun saveResult(result: QuizResult): Result<Unit> = runCatching {
        storage.saveResult(result)
    }

    override fun getQuizStateFlow(): Flow<QuizState> = storage.stateFlow

    override suspend fun saveProgress(progress: QuizProgress): Result<Unit> = runCatching {
        storage.saveProgress(progress)
    }

    override suspend fun clearProgress(quizId: String): Result<Unit> = runCatching {
        storage.clearProgress(quizId)
    }

    private companion object {
        const val NEW_QUIZ_WINDOW_MS = 14L * 24 * 60 * 60 * 1000
    }
}
