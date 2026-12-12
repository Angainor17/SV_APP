package su.sv.quiz.domain.usecase

import kotlinx.coroutines.flow.Flow
import su.sv.quiz.domain.model.QuizState
import su.sv.quiz.domain.repository.QuizRepository
import javax.inject.Inject

/**
 * Горячий поток персистентного состояния квизов (прогресс + лучшие результаты).
 *
 * Подписка в ViewModel обновляет метки в списках при любом изменении прогресса/результата
 * (в т.ч. при возврате с экрана прохождения — создаётся новый VM и ловит свежее состояние).
 */
class GetQuizStateFlowUseCase @Inject constructor(
    private val repository: QuizRepository,
) {
    operator fun invoke(): Flow<QuizState> = repository.getQuizStateFlow()
}
