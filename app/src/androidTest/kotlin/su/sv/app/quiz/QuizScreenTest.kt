package su.sv.app.quiz

import android.content.Context
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import su.sv.app.testing.BaseUiTest
import su.sv.app.testing.ReleaseTest
import su.sv.app.testing.SmokeTest
import su.sv.app.testing.TestTags
import su.sv.featureflags.FeatureFlags
import su.sv.quiz.data.storage.QuizStateStorage
import su.sv.quiz.testing.QuizTestTags
import javax.inject.Inject

/**
 * UI-тесты экранов квизов.
 *
 * Мок-данные API — [su.sv.commonarchitecture.mock.MockDataProvider.getQuizMock]:
 * два квиза по теме «Марксизм-ленинизм». Основной — `test-quiz-ml` (2 вопроса:
 * столица СССР → Москва; автор «Капитала» → Карл Маркс).
 *
 * Изоляция состояния:
 * - FeatureFlags включается вручную — в тестах приложение `HiltTestApplication`,
 *   `SvApp.onCreate` не выполняется, квиз выключен по умолчанию;
 * - DataStore квиз-состояния чистится перед каждым тестом ([enableQuiz]),
 *   иначе сохранённый ответ восстанавливается и блокирует клики по вариантам.
 *
 * Системный диалог запроса уведомлений не блокирует тесты: `BaseUiTest` выдаёт
 * `POST_NOTIFICATIONS` через `GrantPermissionRule` (порядок правил 2).
 */
@HiltAndroidTest
class QuizScreenTest : BaseUiTest() {

    @Inject
    @ApplicationContext
    lateinit var appContext: Context

    @Inject
    lateinit var quizStateStorage: QuizStateStorage

    @Before
    fun enableQuiz() {
        // BaseUiTest.setup() уже вызвал hiltRule.inject() — @Inject-поля готовы.
        // isDebug=true выставляет Flags(quizEnabled=true) до раннего возврата
        // по blank appId, RuStore не трогается.
        FeatureFlags.init(appContext, appId = "", appVersion = "", isDebug = true)

        // DataStore переживает тест-методы в одном процессе — чистим прогресс и результаты.
        runBlocking { quizStateStorage.clearAll() }

        composeRule.waitForIdle()
    }

    // ==================== Smoke ====================

    /**
     * Дым: корневой экран квизов открывается и показывает карточки из мока.
     */
    @Test
    @SmokeTest
    fun quizRoot_displaysQuizCards() {
        navigateToQuizRoot()

        // Карточка тестового квиза появилась → контент загрузился из мока
        waitForItems(QuizTestTags.quizCard(TEST_QUIZ_ML), timeoutMs = 10000)
        composeRule
            .onNodeWithTag(QuizTestTags.quizCard(TEST_QUIZ_ML), useUnmergedTree = true)
            .assertExists()
    }

    // ==================== Release: полный сценарий ====================

    /**
     * Полный проход квиза: 2 правильных ответа → результат «2 из 2», «100%».
     */
    @Test
    @ReleaseTest
    fun quizFullFlow_showsCorrectResult() {
        openQuiz(TEST_QUIZ_ML)

        // Q1: «Какой город был столицей СССР?» → «Москва» (правильный), затем «Вперёд»
        answerAndNext(answerId = "q1a1")

        // Q2: «Кто автор «Капитала»?» → «Карл Маркс» (правильный, последний вопрос)
        answer(answerId = "q2a1")
        finishQuiz()

        // Экран результата
        waitForItems(QuizTestTags.RESULT, timeoutMs = 5000)
        composeRule.onNodeWithText("2 из 2", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("100%", useUnmergedTree = true).assertExists()
    }

    // ==================== Release: прогресс и возобновление ====================

    /**
     * Частичный проход: бейдж «В процессе · 1 / 2» в списке + возобновление на Q2.
     */
    @Test
    @ReleaseTest
    fun quizProgress_showsBadgeAndResumes() {
        openQuiz(TEST_QUIZ_ML)

        // Q1: отвечаем правильно, переходим к Q2 (goTo сохраняет прогресс с currentIndex=1)
        answer(answerId = "q1a1")
        composeRule
            .onNodeWithTag(QuizTestTags.NAV_NEXT, useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()

        // Возвращаемся в список (прогресс уже сохранён в selectAnswer/goTo)
        composeRule
            .onNodeWithTag(TestTags.Common.BACK_BUTTON, useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()

        // В карточке появился бейдж «В процессе · 1 / 2»
        waitForItems(QuizTestTags.quizCard(TEST_QUIZ_ML), timeoutMs = 10000)
        composeRule.waitUntil(5000) {
            composeRule
                .onAllNodesWithText("В процессе · 1 / 2", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        // Открываем квиз заново — должны возобновиться на Q2 (последний вопрос)
        composeRule
            .onNodeWithTag(QuizTestTags.quizCard(TEST_QUIZ_ML), useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
        waitForItems(QuizTestTags.DETAIL, timeoutMs = 10000)

        // Q2 — последний вопрос → кнопка «Результат» присутствует.
        // Сам факт её наличия доказывает восстановление позиции (currentIndex=1),
        // т.к. на Q1 была бы кнопка «Вперёд».
        composeRule
            .onNodeWithTag(QuizTestTags.NAV_RESULT, useUnmergedTree = true)
            .assertExists()
    }

    // ==================== Helpers ====================

    /** Открывает корневой экран квизов и ждёт появления ROOT. */
    private fun navigateToQuizRoot() {
        // Приложение стартует на вкладке News — кнопка квиза в тулбаре новостей.
        navigateToNewsTab()

        // Ждём, пока кнопка квиза появится (FeatureFlags включён в @Before → recompose).
        composeRule.waitUntil(5000) {
            composeRule
                .onAllNodesWithTag(QuizTestTags.QUIZ_ENTRY, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule
            .onNodeWithTag(QuizTestTags.QUIZ_ENTRY, useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
        waitForItems(QuizTestTags.ROOT, timeoutMs = 10000)
    }

    /** Открывает квиз [quizId] из корневого списка и ждёт экран вопроса. */
    private fun openQuiz(quizId: String) {
        navigateToQuizRoot()
        waitForItems(QuizTestTags.quizCard(quizId), timeoutMs = 10000)
        composeRule
            .onNodeWithTag(QuizTestTags.quizCard(quizId), useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
        waitForItems(QuizTestTags.DETAIL, timeoutMs = 10000)
    }

    /** Выбирает вариант ответа [answerId] на текущем вопросе. */
    private fun answer(answerId: String) {
        composeRule
            .onNodeWithTag(QuizTestTags.answer(answerId), useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
    }

    /** Отвечает и переходит к следующему вопросу (кнопка «Вперёд»). */
    private fun answerAndNext(answerId: String) {
        answer(answerId)
        composeRule
            .onNodeWithTag(QuizTestTags.NAV_NEXT, useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
    }

    /** Завершает квиз (кнопка «Результат» на последнем вопросе). */
    private fun finishQuiz() {
        composeRule
            .onNodeWithTag(QuizTestTags.NAV_RESULT, useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
    }

    private companion object {
        const val TEST_QUIZ_ML = "test-quiz-ml"
    }
}
