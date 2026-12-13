package su.sv.quiz.presentation.detail

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import su.sv.quiz.domain.model.Quiz
import su.sv.quiz.domain.model.QuizAnswer
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.model.QuizQuestion
import su.sv.quiz.domain.model.QuizResult
import su.sv.quiz.domain.model.QuizState
import su.sv.quiz.domain.usecase.ClearQuizProgressUseCase
import su.sv.quiz.domain.usecase.GetQuizStateFlowUseCase
import su.sv.quiz.domain.usecase.GetQuizUseCase
import su.sv.quiz.domain.usecase.SaveQuizProgressUseCase
import su.sv.quiz.domain.usecase.SaveQuizResultUseCase
import su.sv.quiz.testutil.MainDispatcherRule

/**
 * Unit-тесты прохождения квиза: ответы финальные, подсчёт результата, навигация по вопросам.
 */
class QuizDetailViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val getQuiz: GetQuizUseCase = mockk()
    private val saveResult: SaveQuizResultUseCase = mockk(relaxed = true)
    private val saveProgress: SaveQuizProgressUseCase = mockk(relaxed = true)
    private val clearProgress: ClearQuizProgressUseCase = mockk(relaxed = true)
    private val getQuizStateFlow: GetQuizStateFlowUseCase = mockk()

    private fun createViewModel(): QuizDetailViewModel {
        every { getQuizStateFlow() } returns flowOf(QuizState())
        return QuizDetailViewModel(getQuiz, saveResult, saveProgress, clearProgress, getQuizStateFlow)
    }

    private fun question(id: String) = QuizQuestion(
        id = id,
        text = "Question $id",
        answers = listOf(
            QuizAnswer("$id-right", "right", isCorrect = true),
            QuizAnswer("$id-wrong", "wrong"),
        ),
    )

    private val quiz = Quiz(
        id = "quiz",
        title = "Quiz title",
        questions = listOf(question("q1"), question("q2"), question("q3")),
        createdAtEpochMillis = 0L,
    )

    private fun loadedViewModel(): QuizDetailViewModel {
        coEvery { getQuiz("quiz") } returns Result.success(quiz)
        return createViewModel().also { it.load("quiz") }
    }

    @Test
    fun `initial state is loading`() {
        val viewModel = createViewModel()

        assertTrue(viewModel.state.value.loading)
        assertNull(viewModel.state.value.quiz)
    }

    @Test
    fun `load success exposes quiz and stops loading`() {
        val viewModel = loadedViewModel()

        assertFalse(viewModel.state.value.loading)
        assertEquals(quiz, viewModel.state.value.quiz)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `load failure exposes error message`() {
        coEvery { getQuiz("quiz") } returns Result.failure(IllegalStateException("нет сети"))
        val viewModel = createViewModel()

        viewModel.load("quiz")

        assertFalse(viewModel.state.value.loading)
        assertEquals("нет сети", viewModel.state.value.error)
        assertNull(viewModel.state.value.quiz)
    }

    @Test
    fun `load failure without message falls back to unknown error`() {
        coEvery { getQuiz("quiz") } returns Result.failure(RuntimeException())
        val viewModel = createViewModel()

        viewModel.load("quiz")

        assertEquals("Неизвестная ошибка", viewModel.state.value.error)
    }

    @Test
    fun `saved progress is restored and validated against quiz questions`() {
        coEvery { getQuiz("quiz") } returns Result.success(quiz)
        every { getQuizStateFlow() } returns flowOf(
            QuizState(
                progress = mapOf(
                    "quiz" to QuizProgress(
                        quizId = "quiz",
                        answers = mapOf("q1" to "q1-right", "removed-question" to "x"),
                        currentIndex = 99,
                        totalQuestions = 3,
                        updatedAtEpochMillis = 1L,
                    ),
                ),
            ),
        )
        val viewModel = QuizDetailViewModel(getQuiz, saveResult, saveProgress, clearProgress, getQuizStateFlow)

        viewModel.load("quiz")

        assertEquals(mapOf("q1" to "q1-right"), viewModel.state.value.answers)
        assertEquals(2, viewModel.state.value.currentIndex)
    }

    @Test
    fun `answer is final and repeated selection is ignored`() {
        val viewModel = loadedViewModel()

        viewModel.selectAnswer("q1-wrong")
        viewModel.selectAnswer("q1-right")

        assertEquals(mapOf("q1" to "q1-wrong"), viewModel.state.value.answers)
    }

    @Test
    fun `answer is recorded for the current question after navigation`() {
        val viewModel = loadedViewModel()

        viewModel.goTo(2)
        viewModel.selectAnswer("q3-right")

        assertEquals(mapOf("q3" to "q3-right"), viewModel.state.value.answers)
        assertEquals("q3", viewModel.state.value.currentQuestion?.id)
    }

    @Test
    fun `goTo ignores out of range indexes`() {
        val viewModel = loadedViewModel()

        viewModel.goTo(3)
        viewModel.goTo(-1)

        assertEquals(0, viewModel.state.value.currentIndex)
    }

    @Test
    fun `goTo does nothing before quiz is loaded`() {
        val viewModel = createViewModel()

        viewModel.goTo(1)
        viewModel.selectAnswer("x")

        assertEquals(0, viewModel.state.value.currentIndex)
        assertTrue(viewModel.state.value.answers.isEmpty())
    }

    @Test
    fun `all answered flag turns on only after the last question is answered`() {
        val viewModel = loadedViewModel()

        listOf("q1", "q2").forEachIndexed { index, id ->
            viewModel.goTo(index)
            viewModel.selectAnswer("$id-right")
        }
        assertFalse(viewModel.state.value.isAllAnswered)

        viewModel.goTo(2)
        viewModel.selectAnswer("q3-wrong")
        assertTrue(viewModel.state.value.isAllAnswered)
    }

    @Test
    fun `result counts only correct answers and rounds percentage down`() {
        val viewModel = loadedViewModel()
        viewModel.selectAnswer("q1-right")
        viewModel.goTo(1)
        viewModel.selectAnswer("q2-wrong")
        viewModel.goTo(2)
        viewModel.selectAnswer("q3-right")

        val result = viewModel.computeResult()

        assertNotNull(result)
        assertEquals("quiz", result!!.quizId)
        assertEquals("Quiz title", result.quizTitle)
        assertEquals(3, result.totalQuestions)
        assertEquals(2, result.correctAnswers)
        assertEquals(66, result.percentage)
    }

    @Test
    fun `unanswered questions count as incorrect`() {
        val viewModel = loadedViewModel()

        val result = viewModel.computeResult()!!

        assertEquals(0, result.correctAnswers)
        assertEquals(0, result.percentage)
    }

    @Test
    fun `quiz without questions gives zero percent instead of division error`() {
        coEvery { getQuiz("quiz") } returns Result.success(quiz.copy(questions = emptyList()))
        val viewModel = createViewModel().also { it.load("quiz") }

        val result = viewModel.computeResult()!!

        assertEquals(0, result.totalQuestions)
        assertEquals(0, result.percentage)
    }

    @Test
    fun `result is not computed before quiz is loaded`() {
        assertNull(createViewModel().computeResult())
    }

    @Test
    fun `saveResult delegates to use case`() {
        val viewModel = loadedViewModel()
        val result = QuizResult("quiz", "Quiz title", 3, 3, 100, 1L)

        viewModel.saveResult(result)

        coVerify(exactly = 1) { saveResult(result) }
        coVerify(exactly = 1) { clearProgress("quiz") }
    }
}
