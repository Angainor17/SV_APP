package su.sv.quiz.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import su.sv.quiz.data.source.QuizDataSource
import su.sv.quiz.data.storage.QuizStateStorage
import su.sv.quiz.domain.model.Quiz
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.model.QuizQuestion
import su.sv.quiz.domain.model.QuizResult
import su.sv.quiz.domain.model.QuizState
import su.sv.quiz.domain.model.QuizTheme

/**
 * Unit-тесты репозитория квизов на фейковом источнике данных.
 */
class QuizRepositoryImplTest {

    private class FakeDataSource(
        var themes: List<QuizTheme> = emptyList(),
        var quizzes: List<Quiz> = emptyList(),
        var failure: Throwable? = null,
    ) : QuizDataSource {
        override suspend fun getThemes(): List<QuizTheme> = failure?.let { throw it } ?: themes
        override suspend fun getQuizzes(): List<Quiz> = failure?.let { throw it } ?: quizzes
        override suspend fun getQuiz(quizId: String): Quiz? =
            failure?.let { throw it } ?: quizzes.firstOrNull { it.id == quizId }
    }

    /** In-memory реализация, повторяющая контракт [QuizStateStorage] без DataStore. */
    private class FakeQuizStateStorage : QuizStateStorage {
        private val progress = mutableMapOf<String, QuizProgress>()
        private val results = mutableMapOf<String, QuizResult>()
        private val state = MutableStateFlow(QuizState())

        override val stateFlow: Flow<QuizState> = state

        override suspend fun snapshot(): QuizState = state.value

        override suspend fun saveProgress(progress: QuizProgress) {
            this.progress[progress.quizId] = progress
            publish()
        }

        override suspend fun clearProgress(quizId: String) {
            progress.remove(quizId)
            publish()
        }

        override suspend fun saveResult(result: QuizResult) {
            val existing = results[result.quizId]
            if (existing == null || result.percentage > existing.percentage) {
                results[result.quizId] = result
                publish()
            }
        }

        override suspend fun clearAll() {
            progress.clear()
            results.clear()
            publish()
        }

        private fun publish() {
            state.value = QuizState(progress = progress.toMap(), results = results.toMap())
        }
    }

    private val storage = FakeQuizStateStorage()

    private val dayMs = 24L * 60 * 60 * 1000

    private fun quiz(id: String, themeId: String? = null, createdAt: Long = System.currentTimeMillis()) = Quiz(
        id = id,
        title = "Quiz $id",
        themeId = themeId,
        questions = emptyList<QuizQuestion>(),
        createdAtEpochMillis = createdAt,
    )

    private fun result(quizId: String, percentage: Int, completedAt: Long) = QuizResult(
        quizId = quizId,
        quizTitle = "Quiz $quizId",
        totalQuestions = 10,
        correctAnswers = percentage / 10,
        percentage = percentage,
        completedAtEpochMillis = completedAt,
    )

    // ========== Themes ==========

    @Test
    fun `themes get quiz count recalculated from quizzes`() = runTest {
        val source = FakeDataSource(
            themes = listOf(QuizTheme("t1", "One", quizCount = 99), QuizTheme("t2", "Two"), QuizTheme("t3", "Three")),
            quizzes = listOf(quiz("a", "t1"), quiz("b", "t1"), quiz("c", "t2"), quiz("d", null)),
        )

        val themes = QuizRepositoryImpl(source, storage).getThemes().getOrThrow()

        assertEquals(listOf(2, 1, 0), themes.map { it.quizCount })
    }

    @Test
    fun `data source failure is wrapped into result`() = runTest {
        val error = IllegalStateException("boom")
        val repository = QuizRepositoryImpl(FakeDataSource(failure = error), storage)

        assertEquals(error, repository.getThemes().exceptionOrNull())
        assertEquals(error, repository.getQuizzesByTheme("t1").exceptionOrNull())
        assertEquals(error, repository.getNewQuizzes(5).exceptionOrNull())
    }

    // ========== Quizzes ==========

    @Test
    fun `quizzes are filtered by theme`() = runTest {
        val source = FakeDataSource(quizzes = listOf(quiz("a", "t1"), quiz("b", "t2"), quiz("c", "t1")))

        val result = QuizRepositoryImpl(source, storage).getQuizzesByTheme("t1").getOrThrow()

        assertEquals(listOf("a", "c"), result.map { it.id })
    }

    @Test
    fun `new quizzes include only those created within 14 days and respect limit`() = runTest {
        val now = System.currentTimeMillis()
        val source = FakeDataSource(
            quizzes = listOf(
                quiz("old", createdAt = now - 20 * dayMs),
                quiz("fresh1", createdAt = now - 1 * dayMs),
                quiz("fresh2", createdAt = now - 10 * dayMs),
                quiz("fresh3", createdAt = now),
            )
        )
        val repository = QuizRepositoryImpl(source, storage)

        assertEquals(listOf("fresh1", "fresh2", "fresh3"), repository.getNewQuizzes(10).getOrThrow().map { it.id })
        assertEquals(listOf("fresh1", "fresh2"), repository.getNewQuizzes(2).getOrThrow().map { it.id })
    }

    @Test
    fun `getQuiz returns quiz or fails with no such element`() = runTest {
        val repository = QuizRepositoryImpl(FakeDataSource(quizzes = listOf(quiz("a"))), storage)

        assertEquals("a", repository.getQuiz("a").getOrThrow().id)
        val error = repository.getQuiz("missing").exceptionOrNull()
        assertTrue(error is NoSuchElementException)
        assertTrue(error!!.message!!.contains("missing"))
    }

    // ========== History ==========

    @Test
    fun `history is empty initially`() = runTest {
        assertTrue(QuizRepositoryImpl(FakeDataSource(), storage).getHistory().getOrThrow().isEmpty())
    }

    @Test
    fun `only the best result per quiz is kept`() = runTest {
        val repository = QuizRepositoryImpl(FakeDataSource(), storage)

        repository.saveResult(result("a", percentage = 50, completedAt = 100))
        repository.saveResult(result("a", percentage = 80, completedAt = 200))
        repository.saveResult(result("a", percentage = 60, completedAt = 300))
        repository.saveResult(result("a", percentage = 80, completedAt = 400))

        val history = repository.getHistory().getOrThrow()

        assertEquals(1, history.size)
        assertEquals(80, history.single().percentage)
        assertEquals(200, history.single().completedAtEpochMillis)
    }

    @Test
    fun `history is sorted by completion time descending`() = runTest {
        val repository = QuizRepositoryImpl(FakeDataSource(), storage)

        repository.saveResult(result("a", 50, completedAt = 100))
        repository.saveResult(result("b", 50, completedAt = 300))
        repository.saveResult(result("c", 50, completedAt = 200))

        assertEquals(listOf("b", "c", "a"), repository.getHistory().getOrThrow().map { it.quizId })
    }
}
