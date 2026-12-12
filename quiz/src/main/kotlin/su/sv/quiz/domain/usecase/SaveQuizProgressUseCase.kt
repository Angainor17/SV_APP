package su.sv.quiz.domain.usecase

import kotlinx.coroutines.withContext
import su.sv.commonarchitecture.di.module.DispatcherProvider
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.repository.QuizRepository
import javax.inject.Inject

/**
 * Сохранить/обновить прогресс прохождения квиза.
 */
class SaveQuizProgressUseCase @Inject constructor(
    private val dispatcherProvider: DispatcherProvider,
    private val repository: QuizRepository,
) {
    suspend operator fun invoke(progress: QuizProgress): Result<Unit> =
        withContext(dispatcherProvider.io) { repository.saveProgress(progress) }
}
