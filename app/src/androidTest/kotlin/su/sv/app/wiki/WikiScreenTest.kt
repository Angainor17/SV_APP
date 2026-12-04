package su.sv.app.wiki

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import su.sv.app.testing.BaseUiTest
import su.sv.app.testing.ReleaseTest
import su.sv.app.testing.SmokeTest
import su.sv.app.testing.TestTags

/**
 * UI тесты для модуля Wiki.
 *
 * Тестируемые экраны:
 * - RootWiki - главный экран Wiki с поиском
 * - ArticleScreen - экран статьи
 * - FavoritesScreen - избранные статьи
 */
@HiltAndroidTest
class WikiScreenTest : BaseUiTest() {
    // ==================== Root Wiki Tests ====================

    /**
     * Тест: Экран Wiki отображается при переходе на вкладку.
     */
    @Test
    @SmokeTest
    fun wikiRoot_isDisplayed_onTabClick() {
        navigateToWikiTab()

        // Проверяем, что корневой элемент Wiki отображается
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Поле поиска отображается.
     */
    @Test
    @SmokeTest
    fun wikiRoot_searchField_isVisible() {
        navigateToWikiTab()

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    /**
     * Тест: Ввод запроса (≥2 символов) показывает suggestions.
     */
    @Test
    @ReleaseTest
    fun wikiRoot_search_showsSuggestions() {
        navigateToWikiTab()

        // Вводим минимум 2 символа для триггера поиска
        val searchQuery = "Маркс"

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextInput(searchQuery)

        // Подсказки приходят из мока Wiki API (MockApiRule)
        waitForItems(TestTags.WikiRoot.SUGGESTION_ITEM)

        // Проверяем наличие suggestions
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SUGGESTIONS_LIST, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Клик на suggestion открывает статью.
     */
    @Test
    @ReleaseTest
    fun wikiRoot_suggestionClick_opensArticle() {
        navigateToWikiTab()

        // Вводим запрос
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextInput("Маркс")

        // Подсказки приходят из мока Wiki API (MockApiRule)
        waitForItems(TestTags.WikiRoot.SUGGESTION_ITEM)

        // Кликаем на первый suggestion
        composeRule
            .onAllNodesWithTag(TestTags.WikiRoot.SUGGESTION_ITEM, useUnmergedTree = true)
            .onFirst()
            .performClick()

        composeRule.waitForIdle()

        // Проверяем, что статья открылась
        waitForItems(TestTags.WikiArticle.ROOT)
    }

    /**
     * Тест: История поиска отображается.
     *
     * История наполняется тестом: сначала открываем статью, затем очищаем поиск.
     */
    @Test
    @ReleaseTest
    fun wikiRoot_historyList_isVisible() {
        navigateToArticle()

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextClearance()
        composeRule.waitForIdle()

        waitForItems(TestTags.WikiRoot.HISTORY_LIST)

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.HISTORY_LIST, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    // ==================== Article Tests ====================

    /**
     * Тест: Статья отображается.
     */
    @Test
    @SmokeTest
    fun wikiArticle_displays_content() {
        navigateToArticle()

        // Проверяем, что контент отображается
        composeRule
            .onNodeWithTag(TestTags.WikiArticle.CONTENT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Заголовок статьи отображается.
     */
    @Test
    @ReleaseTest
    fun wikiArticle_displays_title() {
        navigateToArticle()

        composeRule
            .onNodeWithTag(TestTags.WikiArticle.TITLE, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    /**
     * Тест: Кнопка добавления в избранное отображается.
     */
    @Test
    @ReleaseTest
    fun wikiArticle_favoriteButton_isVisible() {
        navigateToArticle()

        composeRule
            .onNodeWithTag(TestTags.WikiArticle.FAVORITE_BUTTON, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    /**
     * Тест: Добавление статьи в избранное.
     */
    @Test
    @ReleaseTest
    fun wikiArticle_addToFavorites_works() {
        navigateToArticle()

        // Кликаем на кнопку "В избранное"
        val before = favoriteDescription()

        composeRule
            .onNodeWithTag(TestTags.WikiArticle.FAVORITE_BUTTON, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        assertNotEquals("Кнопка избранного должна сменить состояние", before, favoriteDescription())
    }

    // ==================== Favorites Tests ====================

    /**
     * Тест: Экран избранного отображается.
     */
    @Test
    @ReleaseTest
    fun wikiFavorites_isDisplayed_onNavigate() {
        ensureFavoriteArticle()

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.FAVORITES_BUTTON, useUnmergedTree = true)
            .performClick()

        waitForItems(TestTags.WikiFavorites.ROOT)

        composeRule
            .onNodeWithTag(TestTags.WikiFavorites.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Список избранного отображается.
     */
    @Test
    @ReleaseTest
    fun wikiFavorites_displays_list() {
        ensureFavoriteArticle()

        composeRule
            .onNodeWithTag(TestTags.WikiRoot.FAVORITES_BUTTON, useUnmergedTree = true)
            .performClick()

        waitForItems(TestTags.WikiFavorites.LIST)

        // Проверяем наличие списка
        composeRule
            .onNodeWithTag(TestTags.WikiFavorites.LIST, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Клик на статью из избранного открывает её.
     */
    @Test
    @ReleaseTest
    fun wikiFavorites_itemClick_opensArticle() {
        ensureFavoriteArticle()

        // Открываем избранное
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.FAVORITES_BUTTON, useUnmergedTree = true)
            .performClick()

        waitForItems(TestTags.WikiFavorites.ITEM)

        // Кликаем на первую статью
        composeRule
            .onAllNodesWithTag(TestTags.WikiFavorites.ITEM, useUnmergedTree = true)
            .onFirst()
            .performClick()

        composeRule.waitForIdle()

        // Проверяем, что статья открылась
        waitForItems(TestTags.WikiArticle.ROOT)
    }

    /**
     * Тест: Удаление из избранного.
     */
    @Test
    @ReleaseTest
    fun wikiFavorites_removeFromFavorites_works() {
        navigateToArticle()

        val before = favoriteDescription()
        val favoriteButton =
            composeRule.onNodeWithTag(
                TestTags.WikiArticle.FAVORITE_BUTTON,
                useUnmergedTree = true,
            )

        // Добавляем в избранное (если ещё не добавлено)
        favoriteButton.performClick()
        composeRule.waitForIdle()
        assertNotEquals(before, favoriteDescription())

        // Удаляем из избранного повторным кликом
        favoriteButton.performClick()
        composeRule.waitForIdle()

        assertEquals("Повторный клик должен убрать статью из избранного", before, favoriteDescription())
    }

    // ==================== Helper Methods ====================

    /**
     * Гарантирует, что открытая статья есть в избранном, и дожидается появления
     * кнопки «Избранное» в верхней панели.
     */
    private fun ensureFavoriteArticle() {
        navigateToArticle()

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

        waitForItems(TestTags.WikiRoot.FAVORITES_BUTTON)
    }

    /** contentDescription кнопки избранного отражает текущее состояние. */
    private fun favoriteDescription(): String =
        composeRule
            .onNodeWithTag(TestTags.WikiArticle.FAVORITE_BUTTON)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.ContentDescription)
            .orEmpty()
            .joinToString()

    private fun navigateToArticle() {
        navigateToWikiTab()

        // Вводим запрос для поиска статьи
        composeRule
            .onNodeWithTag(TestTags.WikiRoot.SEARCH_FIELD, useUnmergedTree = true)
            .performTextInput("Маркс")

        // Подсказки приходят из мока Wiki API (MockApiRule)
        waitForItems(TestTags.WikiRoot.SUGGESTION_ITEM)

        // Кликаем на первый suggestion
        composeRule
            .onAllNodesWithTag(TestTags.WikiRoot.SUGGESTION_ITEM, useUnmergedTree = true)
            .onFirst()
            .performClick()

        composeRule.waitForIdle()

        // Ждём загрузки контента статьи (inline ArticleView)
        waitForItems(TestTags.WikiArticle.CONTENT)
    }
}
