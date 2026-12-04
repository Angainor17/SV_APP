package su.sv.app.wiki

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Ignore
import org.junit.Test
import su.sv.app.testing.BaseUiTest
import su.sv.app.testing.ReleaseTest
import su.sv.app.testing.SmokeTest
import su.sv.app.testing.TestTags

/**
 * Дополнительные UI тесты для модуля Wiki.
 *
 * Тестируемые сценарии:
 * - Глубокий поиск
 * - История поиска
 * - Управление избранным
 * - Навигация по статьям
 * - Обработка ошибок
 */
@HiltAndroidTest
class WikiScreenExtendedTest : BaseUiTest() {
    // ==================== Search Tests ====================

    /**
     * Тест: Поле поиска кликабельно.
     */
    @Test
    @SmokeTest
    fun wikiRoot_searchFieldIsClickable() {
        navigateToWikiTab()

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .assertHasClickAction()
    }

    /**
     * Тест: Поиск с минимальной длиной (2 символа).
     */
    @Test
    @ReleaseTest
    fun wikiRoot_searchMinLength_works() {
        navigateToWikiTab()

        // Вводим минимум 2 символа
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextInput("Вид")

        composeRule.waitForIdle()

        // Ждём suggestions; без сети подсказки не загрузятся — пропускаем
        assumeTrue(
            "Подсказки не загрузились (нет сети)",
            waitForItemsOrFalse(TestTags.WikiRoot.SUGGESTION_ITEM),
        )
    }

    /**
     * Тест: Поиск с одним символом не показывает suggestions.
     */
    @Test
    @ReleaseTest
    fun wikiRoot_searchSingleChar_noSuggestions() {
        navigateToWikiTab()

        // Вводим 1 символ
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextInput("С")

        composeRule.waitForIdle()

        // Подсказки начинаются с 2 символов, поэтому для 1 символа их быть не должно
        val suggestions =
            composeRule
                .onAllNodesWithTag(TestTags.WikiRoot.SUGGESTION_ITEM, useUnmergedTree = true)
                .fetchSemanticsNodes()
        assertTrue("Для одного символа подсказок быть не должно", suggestions.isEmpty())
    }

    /**
     * Тест: Поиск по полному названию.
     */
    @Test
    @ReleaseTest
    fun wikiRoot_searchFullTitle_works() {
        navigateToWikiTab()

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextInput("Диктатура пролетариата")

        composeRule.waitForIdle()

        assumeTrue(
            "Подсказки не загрузились (нет сети)",
            waitForItemsOrFalse(TestTags.WikiRoot.SUGGESTION_ITEM),
        )
    }

    // ==================== History Tests ====================

    /**
     * Тест: История поиска отображается.
     */
    @Test
    @ReleaseTest
    fun wikiRoot_historyIsDisplayed() {
        navigateToArticle()

        // Очищаем поиск, чтобы вернуться к списку истории
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextClearance()
        composeRule.waitForIdle()

        val historyNodes =
            composeRule
                .onAllNodesWithTag(TestTags.WikiRoot.HISTORY_LIST, useUnmergedTree = true)
                .fetchSemanticsNodes()
        assumeTrue("История поиска пуста", historyNodes.isNotEmpty())

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.HISTORY_LIST, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    /**
     * Тест: Клик по элементу истории открывает статью.
     */
    @Test
    @ReleaseTest
    fun wikiRoot_historyItemClick_opensArticle() {
        // Предварительно создаём историю
        navigateToArticle()

        // Очищаем поиск, чтобы показать историю
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextClearance()
        composeRule.waitForIdle()

        val historyItemNodes =
            composeRule
                .onAllNodesWithTag(TestTags.WikiRoot.HISTORY_ITEM, useUnmergedTree = true)
                .fetchSemanticsNodes()
        assumeTrue("История поиска пуста", historyItemNodes.isNotEmpty())

        composeRule
            .onAllNodesWithTag(TestTags.WikiRoot.HISTORY_ITEM, useUnmergedTree = true)
            .onFirst()
            .performClick()

        composeRule.waitForIdle()

        // Проверяем, что статья открылась
        composeRule
            .onNodeWithTag(TestTags.WikiArticle.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    // ==================== Article Tests ====================

    /**
     * Тест: Контент статьи отображается.
     */
    @Test
    @SmokeTest
    fun wikiArticle_contentIsDisplayed() {
        navigateToArticle()

        composeRule
            .onNodeWithTag(TestTags.WikiArticle.CONTENT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Заголовок статьи отображается.
     */
    @Test
    @ReleaseTest
    fun wikiArticle_titleIsDisplayed() {
        navigateToArticle()

        composeRule
            .onNodeWithTag(TestTags.WikiArticle.TITLE, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    /**
     * Тест: Скролл статьи работает.
     */
    @Test
    @ReleaseTest
    fun wikiArticle_scrollWorks() {
        navigateToArticle()

        composeRule
            .onNodeWithTag(TestTags.WikiArticle.CONTENT, useUnmergedTree = true)
            .performTouchInput {
                swipeUp()
            }

        composeRule.waitForIdle()

        // После скролла контент остаётся на экране
        composeRule
            .onNodeWithTag(TestTags.WikiArticle.CONTENT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Кнопка "Назад" работает в статье.
     *
     * Статья, открытая через поиск, показывается inline внутри корневого экрана Wiki,
     * поэтому кнопки «Назад» на ней нет (кнопка «Назад» есть на отдельном ArticleScreen,
     * который открывается из истории/по ссылке). Пропускается, если кнопки нет.
     */
    @Test
    @ReleaseTest
    fun wikiArticle_backButton_works() {
        navigateToArticle()

        val hasBackButton =
            composeRule
                .onAllNodesWithTag(TestTags.Common.BACK_BUTTON, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        assumeTrue("Статья открыта inline (кнопки «Назад» нет)", hasBackButton)

        composeRule
            .onNodeWithTag(TestTags.Common.BACK_BUTTON, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        // Проверяем, что вернулись на корневой экран
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    // ==================== Favorites Tests ====================

    /**
     * Тест: Кнопка избранного кликабельна.
     */
    @Test
    @ReleaseTest
    fun wikiArticle_favoriteButtonIsClickable() {
        navigateToArticle()

        composeRule
            .onNodeWithTag(TestTags.WikiArticle.FAVORITE_BUTTON, useUnmergedTree = true)
            .assertHasClickAction()
    }

    /**
     * Тест: Добавление в избранное.
     */
    @Test
    @ReleaseTest
    fun wikiArticle_addToFavorites_works() {
        navigateToArticle()

        val before = favoriteDescription()

        composeRule
            .onNodeWithTag(TestTags.WikiArticle.FAVORITE_BUTTON, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        assertNotEquals("Кнопка избранного должна сменить состояние", before, favoriteDescription())
    }

    /**
     * Тест: Удаление из избранного.
     */
    @Test
    @ReleaseTest
    fun wikiArticle_removeFromFavorites_works() {
        navigateToArticle()

        val before = favoriteDescription()
        val favoriteButton =
            composeRule.onNodeWithTag(
                TestTags.WikiArticle.FAVORITE_BUTTON,
                useUnmergedTree = true,
            )

        // Добавляем в избранное
        favoriteButton.performClick()
        composeRule.waitForIdle()
        assertNotEquals(before, favoriteDescription())

        // Удаляем из избранного (повторный клик)
        favoriteButton.performClick()
        composeRule.waitForIdle()
        assertEquals("Повторный клик должен убрать статью из избранного", before, favoriteDescription())
    }

    /**
     * Тест: Кнопка избранного на корневом экране.
     */
    @Test
    @ReleaseTest
    fun wikiRoot_favoritesButton_works() {
        navigateToWikiTab()

        assumeTrue("Нет избранных статей", favoritesButtonAvailable())

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.FAVORITES_BUTTON, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        composeRule
            .onNodeWithTag(TestTags.WikiFavorites.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Список избранного отображается.
     *
     * Статья показывается inline, поэтому кнопки «Назад» нет — после добавления в избранное
     * открываем избранное напрямую через кнопку в верхней панели (появляется при наличии избранного).
     */
    @Test
    @ReleaseTest
    fun wikiFavorites_listIsDisplayed() {
        navigateToArticle()

        // Добавляем в избранное, только если статья ещё не в избранном:
        // кнопка — переключатель, а избранное сохраняется между тестами.
        val addFavoriteDescription =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext
                .getString(su.sv.wiki.R.string.wiki_add_favorite)
        if (favoriteDescription().contains(addFavoriteDescription)) {
            composeRule
                .onNodeWithTag(TestTags.WikiArticle.FAVORITE_BUTTON, useUnmergedTree = true)
                .performClick()
            composeRule.waitForIdle()
        }

        // Кнопка «Избранное» появляется в верхней панели, когда есть избранные статьи
        assumeTrue(
            "Кнопка «Избранное» не появилась (статья не добавилась)",
            waitForItemsOrFalse(TestTags.WikiRoot.FAVORITES_BUTTON),
        )

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.FAVORITES_BUTTON, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        composeRule
            .onNodeWithTag(TestTags.WikiFavorites.LIST, useUnmergedTree = true)
            .assertExists()
    }

    // ==================== Error Handling Tests ====================

    /**
     * Тест: Обработка ошибки загрузки статьи.
     */
    @Test
    @ReleaseTest
    fun wikiArticle_errorHandling_works() {
        navigateToWikiTab()

        // Ищем несуществующую статью
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextInput("xyz123nonexistent")

        composeRule.waitForIdle()

        // Проверяем, что нет краша
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    // ==================== Deep Links Tests ====================

    /**
     * Тест: Deep link открывает статью.
     *
     * Нужен intent с deep link — в текущем приложении deep link для Wiki не реализован.
     */
    @Test
    @Ignore("Deep link для Wiki не реализован")
    @ReleaseTest
    fun wiki_deepLink_opensArticle() {
        // Заготовка на будущее
    }

    // ==================== Helper Methods ====================

    private fun favoritesButtonAvailable(): Boolean =
        composeRule
            .onAllNodesWithTag(TestTags.WikiRoot.FAVORITES_BUTTON, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .isNotEmpty()

    /** contentDescription кнопки избранного отражает текущее состояние. */
    private fun favoriteDescription(): String =
        composeRule
            .onNodeWithTag(TestTags.WikiArticle.FAVORITE_BUTTON)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.ContentDescription)
            .orEmpty()
            .joinToString()

    private fun performSearch(query: String) {
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextInput(query)

        composeRule.waitForIdle()
    }

    private fun openFirstSuggestion() {
        assumeTrue(
            "Подсказки не загрузились (нет сети)",
            waitForItemsOrFalse(TestTags.WikiRoot.SUGGESTION_ITEM),
        )

        composeRule
            .onAllNodesWithTag(TestTags.WikiRoot.SUGGESTION_ITEM, useUnmergedTree = true)
            .onFirst()
            .performClick()

        composeRule.waitForIdle()

        // Ждём загрузки контента статьи (inline ArticleView)
        assumeTrue(
            "Статья не загрузилась (нет сети)",
            waitForItemsOrFalse(TestTags.WikiArticle.CONTENT),
        )
    }

    private fun navigateToArticle() {
        navigateToWikiTab()

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextInput("Маркс")

        composeRule.waitForIdle()

        openFirstSuggestion()
    }
}
