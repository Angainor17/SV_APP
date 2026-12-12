package su.sv.quiz.domain.usecase

import kotlinx.coroutines.withContext
import su.sv.commonarchitecture.di.module.DispatcherProvider
import su.sv.quiz.domain.repository.QuizRepository
import javax.inject.Inject

/**
 * Удалить прогресс прохождения квиза (при завершении).
 */
class ClearQuizProgressUseCase @Inject constructor(
    private val dispatcherProvider: DispatcherProvider,
    private val repository: QuizRepository,
) {
    suspend operator fun invoke(quizId: String): Result<Unit> =
        withContext(dispatcherProvider.io) { repository.clearProgress(quizId) }
}
