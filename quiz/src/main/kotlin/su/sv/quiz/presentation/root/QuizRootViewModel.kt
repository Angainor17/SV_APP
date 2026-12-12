package su.sv.quiz.presentation.root

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import su.sv.commonarchitecture.presentation.base.BaseViewModel
import su.sv.quiz.domain.model.Quiz
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.model.QuizResult
import su.sv.quiz.domain.model.QuizState
import su.sv.quiz.domain.model.QuizTheme
import su.sv.quiz.domain.usecase.GetNewQuizzesUseCase
import su.sv.quiz.domain.usecase.GetQuizStateFlowUseCase
import su.sv.quiz.domain.usecase.GetThemesUseCase
import javax.inject.Inject

/**
 * ViewModel корневого экрана квизов: темы + новые квизы + метки прогресса/результатов.
 */
@HiltViewModel
class QuizRootViewModel @Inject constructor(
    private val getThemesUseCase: GetThemesUseCase,
    private val getNewQuizzesUseCase: GetNewQuizzesUseCase,
    private val getQuizStateFlowUseCase: GetQuizStateFlowUseCase,
) : BaseViewModel() {

    private val _state = MutableStateFlow<QuizRootState>(QuizRootState.Loading)
    val state: StateFlow<QuizRootState> = _state.asStateFlow()

    private var quizState: QuizState = QuizState()
    private var loaded: LoadedData? = null

    init {
        viewModelScope.launch {
            getQuizStateFlowUseCase().collect { state ->
                quizState = state
                emitContent()
            }
        }
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = QuizRootState.Loading
            loaded = null
            val (data, error) = coroutineScope {
                val themesDeferred = async { getThemesUseCase() }
                val quizzesDeferred = async { getNewQuizzesUseCase(NEW_QUIZZES_LIMIT) }
                val themes = themesDeferred.await()
                val quizzes = quizzesDeferred.await()
                if (themes.isSuccess && quizzes.isSuccess) {
                    LoadedData(themes.getOrThrow(), quizzes.getOrThrow()) to null
                } else {
                    null to ((themes.exceptionOrNull() ?: quizzes.exceptionOrNull())?.message ?: UNKNOWN_ERROR)
                }
            }
            if (data != null) {
                loaded = data
                emitContent()
            } else {
                _state.value = QuizRootState.Error(error ?: UNKNOWN_ERROR)
            }
        }
    }

    private fun emitContent() {
        val data = loaded ?: return
        _state.value = QuizRootState.Content(
            themes = data.themes,
            newQuizzes = data.newQuizzes,
            progress = quizState.progress,
            results = quizState.results,
        )
    }

    private data class LoadedData(val themes: List<QuizTheme>, val newQuizzes: List<Quiz>)

    private companion object {
        const val NEW_QUIZZES_LIMIT = 3
        const val UNKNOWN_ERROR = "Неизвестная ошибка"
    }
}

/**
 * Состояние корневого экрана квизов.
 */
sealed class QuizRootState {

    object Loading : QuizRootState()

    data class Content(
        val themes: List<QuizTheme>,
        val newQuizzes: List<Quiz>,
        val progress: Map<String, QuizProgress> = emptyMap(),
        val results: Map<String, QuizResult> = emptyMap(),
    ) : QuizRootState()

    data class Error(val message: String) : QuizRootState()
}
