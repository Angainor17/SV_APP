package su.sv.quiz.presentation.detail

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import su.sv.commonarchitecture.presentation.base.BaseViewModel
import su.sv.quiz.domain.model.Quiz
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.model.QuizQuestion
import su.sv.quiz.domain.model.QuizResult
import su.sv.quiz.domain.usecase.ClearQuizProgressUseCase
import su.sv.quiz.domain.usecase.GetQuizStateFlowUseCase
import su.sv.quiz.domain.usecase.GetQuizUseCase
import su.sv.quiz.domain.usecase.SaveQuizProgressUseCase
import su.sv.quiz.domain.usecase.SaveQuizResultUseCase
import javax.inject.Inject

/**
 * ViewModel прохождения квиза.
 *
 * Ответ на вопрос финальный (ТЗ): повторный выбор не сохраняется.
 * Прогресс (выбранные ответы + позиция) персистится в DataStore, поэтому при
 * повторном открытии незавершённого квиза прохождение возобновляется с того же вопроса.
 */
@HiltViewModel
class QuizDetailViewModel @Inject constructor(
    private val getQuizUseCase: GetQuizUseCase,
    private val saveQuizResultUseCase: SaveQuizResultUseCase,
    private val saveQuizProgressUseCase: SaveQuizProgressUseCase,
    private val clearQuizProgressUseCase: ClearQuizProgressUseCase,
    private val getQuizStateFlowUseCase: GetQuizStateFlowUseCase,
) : BaseViewModel() {

    private val _state = MutableStateFlow(QuizDetailState())
    val state: StateFlow<QuizDetailState> = _state.asStateFlow()

    fun load(quizId: String) {
        viewModelScope.launch {
            _state.value = QuizDetailState(loading = true)
            _state.value = getQuizUseCase(quizId).fold(
                onSuccess = { quiz ->
                    val saved = getQuizStateFlowUseCase().first().progress[quizId]
                    restoreState(quiz, saved)
                },
                onFailure = { QuizDetailState(loading = false, error = it.message ?: UNKNOWN_ERROR) },
            )
        }
    }

    /** Сохранить ответ на текущий вопрос. Повторный выбор игнорируется. */
    fun selectAnswer(answerId: String) {
        val current = _state.value
        val question = current.currentQuestion ?: return
        if (current.answers.containsKey(question.id)) return
        val newAnswers = current.answers + (question.id to answerId)
        _state.value = current.copy(answers = newAnswers)
        persistProgress()
    }

    /** Перейти к вопросу по индексу (индикатор прогресса). */
    fun goTo(index: Int) {
        val current = _state.value
        val count = current.quiz?.questions?.size ?: return
        if (index !in 0 until count) return
        _state.value = current.copy(currentIndex = index)
        persistProgress()
    }

    /** Посчитать результат по сохранённым ответам (null, если квиз не загружен). */
    fun computeResult(): QuizResult? {
        val current = _state.value
        val quiz = current.quiz ?: return null
        val correct = quiz.questions.count { question ->
            question.answers.firstOrNull { it.id == current.answers[question.id] }?.isCorrect == true
        }
        val total = quiz.questions.size
        val percentage = if (total > 0) correct * 100 / total else 0
        return QuizResult(
            quizId = quiz.id,
            quizTitle = quiz.title,
            totalQuestions = total,
            correctAnswers = correct,
            percentage = percentage,
            completedAtEpochMillis = System.currentTimeMillis(),
        )
    }

    /** Сохранить лучший результат и очистить незавершённый прогресс (квиз завершён). */
    fun saveResult(result: QuizResult) {
        viewModelScope.launch {
            saveQuizResultUseCase(result)
            clearQuizProgressUseCase(result.quizId)
        }
    }

    /** Восстановить answers/currentIndex из сохранённого прогресса с валидацией по текущим вопросам. */
    private fun restoreState(quiz: Quiz, saved: QuizProgress?): QuizDetailState {
        if (saved == null || saved.answers.isEmpty()) {
            return QuizDetailState(loading = false, quiz = quiz)
        }
        val validIds = quiz.questions.map { it.id }.toSet()
        val answers = saved.answers.filterKeys { it in validIds }
        if (answers.isEmpty()) {
            return QuizDetailState(loading = false, quiz = quiz)
        }
        val index = saved.currentIndex.coerceIn(0, quiz.questions.lastIndex)
        return QuizDetailState(
            loading = false,
            quiz = quiz,
            answers = answers,
            currentIndex = index,
        )
    }

    /** Записать текущее незавершённое прохождение в DataStore. */
    private fun persistProgress() {
        val current = _state.value
        val quiz = current.quiz ?: return
        if (current.answers.isEmpty()) return
        val progress = QuizProgress(
            quizId = quiz.id,
            answers = current.answers,
            currentIndex = current.currentIndex,
            totalQuestions = quiz.questions.size,
            updatedAtEpochMillis = System.currentTimeMillis(),
        )
        viewModelScope.launch { saveQuizProgressUseCase(progress) }
    }

    private companion object {
        const val UNKNOWN_ERROR = "Неизвестная ошибка"
    }
}

/**
 * Состояние прохождения квиза.
 */
data class QuizDetailState(
    val loading: Boolean = true,
    val error: String? = null,
    val quiz: Quiz? = null,
    val currentIndex: Int = 0,
    val answers: Map<String, String> = emptyMap(),
) {
    val currentQuestion: QuizQuestion?
        get() = quiz?.questions?.getOrNull(currentIndex)

    val isAllAnswered: Boolean
        get() = quiz != null && answers.size == quiz.questions.size
}
