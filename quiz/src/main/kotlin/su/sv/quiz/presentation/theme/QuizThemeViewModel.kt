package su.sv.quiz.presentation.theme

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import su.sv.commonarchitecture.presentation.base.BaseViewModel
import su.sv.quiz.domain.model.Quiz
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.model.QuizResult
import su.sv.quiz.domain.model.QuizState
import su.sv.quiz.domain.usecase.GetQuizStateFlowUseCase
import su.sv.quiz.domain.usecase.GetQuizzesByThemeUseCase
import javax.inject.Inject

/**
 * ViewModel экрана списка квизов по теме + метки прогресса/результатов.
 */
@HiltViewModel
class QuizThemeViewModel @Inject constructor(
    private val getQuizzesByThemeUseCase: GetQuizzesByThemeUseCase,
    private val getQuizStateFlowUseCase: GetQuizStateFlowUseCase,
) : BaseViewModel() {

    private val _state = MutableStateFlow<QuizThemeState>(QuizThemeState.Loading)
    val state: StateFlow<QuizThemeState> = _state.asStateFlow()

    private var quizState: QuizState = QuizState()
    private var loadedQuizzes: List<Quiz>? = null

    init {
        viewModelScope.launch {
            getQuizStateFlowUseCase().collect { state ->
                quizState = state
                emitContent()
            }
        }
    }

    fun load(themeId: String) {
        viewModelScope.launch {
            _state.value = QuizThemeState.Loading
            loadedQuizzes = null
            getQuizzesByThemeUseCase(themeId).fold(
                onSuccess = {
                    loadedQuizzes = it
                    emitContent()
                },
                onFailure = { _state.value = QuizThemeState.Error(it.message ?: UNKNOWN_ERROR) },
            )
        }
    }

    private fun emitContent() {
        val quizzes = loadedQuizzes ?: return
        _state.value = QuizThemeState.Content(
            quizzes = quizzes,
            progress = quizState.progress,
            results = quizState.results,
        )
    }

    private companion object {
        const val UNKNOWN_ERROR = "Неизвестная ошибка"
    }
}

/**
 * Состояние экрана списка квизов по теме.
 */
sealed class QuizThemeState {

    object Loading : QuizThemeState()

    data class Content(
        val quizzes: List<Quiz>,
        val progress: Map<String, QuizProgress> = emptyMap(),
        val results: Map<String, QuizResult> = emptyMap(),
    ) : QuizThemeState()

    data class Error(val message: String) : QuizThemeState()
}
