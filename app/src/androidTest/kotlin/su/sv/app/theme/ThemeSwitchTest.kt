package su.sv.app.theme

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import su.sv.app.testing.BaseUiTest
import su.sv.app.testing.ReleaseTest
import su.sv.app.testing.SmokeTest
import su.sv.app.testing.TestTags

/**
 * UI тесты для переключения темы приложения.
 *
 * Тестируемые сценарии:
 * - Переключение темы на экране новостей
 * - Влияние темы на все экраны
 * - Сохранение состояния темы
 * - Тема читалки
 */
@HiltAndroidTest
class ThemeSwitchTest : BaseUiTest() {
    // ==================== Theme Toggle Tests ====================

    /**
     * Тест: Кнопка переключения темы существует.
     */
    @Test
    @SmokeTest
    fun themeToggle_exists() {
        composeRule.waitForIdle()

        composeRule
            .onNodeWithTag(TestTags.News.THEME_TOGGLE, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Кнопка переключения темы кликабельна.
     */
    @Test
    @SmokeTest
    fun themeToggle_isClickable() {
        composeRule.waitForIdle()

        composeRule
            .onNodeWithTag(TestTags.News.THEME_TOGGLE, useUnmergedTree = true)
            .assertHasClickAction()
    }

    /**
     * Тест: одно переключение меняет состояние темы.
     */
    @Test
    @ReleaseTest
    fun themeSwitch_toggleOnce() {
        composeRule.waitForIdle()

        val before = themeToggleDescription()

        composeRule
            .onNodeWithTag(TestTags.News.THEME_TOGGLE, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        assertNotEquals("Тема должна переключиться", before, themeToggleDescription())
    }

    /**
     * Тест: Двойное переключение возвращает исходную тему.
     */
    @Test
    @ReleaseTest
    fun themeSwitch_toggleTwice_returnsToOriginal() {
        composeRule.waitForIdle()

        val before = themeToggleDescription()

        repeat(2) {
            composeRule
                .onNodeWithTag(TestTags.News.THEME_TOGGLE, useUnmergedTree = true)
                .performClick()
            composeRule.waitForIdle()
        }

        assertEquals("Двойное переключение возвращает исходную тему", before, themeToggleDescription())
    }

    // ==================== Theme Persistence Tests ====================

    /**
     * Тест: Тема сохраняется при переключении экранов.
     */
    @Test
    @ReleaseTest
    fun themePersistence_acrossScreens() {
        composeRule.waitForIdle()

        val before = themeToggleDescription()

        // Переключаем тему
        composeRule
            .onNodeWithTag(TestTags.News.THEME_TOGGLE, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        val afterToggle = themeToggleDescription()

        // Переходим на другой экран и обратно
        navigateToBooksTab()
        navigateToNewsTab()

        composeRule.waitForIdle()

        // Тема должна сохраниться после навигации
        assertEquals("Тема должна сохраниться между экранами", afterToggle, themeToggleDescription())
        assertNotEquals(before, afterToggle)
    }

    /**
     * Тест: Тема применяется ко всем вкладкам.
     */
    @Test
    @ReleaseTest
    fun themeApplied_toAllTabs() {
        composeRule.waitForIdle()

        // Переключаем тему на News
        composeRule
            .onNodeWithTag(TestTags.News.THEME_TOGGLE, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        // Проверяем все вкладки
        navigateToBooksTab()
        composeRule.onNodeWithTag(TestTags.BooksCatalog.ROOT, useUnmergedTree = true).assertExists()

        navigateToWikiTab()
        composeRule.onNodeWithTag(TestTags.WikiRoot.ROOT, useUnmergedTree = true).assertExists()

        navigateToInfoTab()
        composeRule.onNodeWithTag(TestTags.Info.ROOT, useUnmergedTree = true).assertExists()
    }

    // ==================== Theme UI Tests ====================

    /**
     * Тест: Bottom navigation отображается с новой темой.
     */
    @Test
    @ReleaseTest
    fun themeUI_bottomNavigationWorks() {
        composeRule.waitForIdle()

        // Переключаем тему
        composeRule
            .onNodeWithTag(TestTags.News.THEME_TOGGLE, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        // Проверяем навигацию
        composeRule
            .onNodeWithTag(TestTags.BottomNav.ROOT, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    /**
     * Тест: Элементы списка отображаются с новой темой.
     */
    @Test
    @ReleaseTest
    fun themeUI_listItemsWork() {
        composeRule.waitForIdle()

        // Переключаем тему
        composeRule
            .onNodeWithTag(TestTags.News.THEME_TOGGLE, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        // Пропускаем тест, если новости не загрузились (VK API не отдаёт данные в эмуляторе)
        assumeTrue("Новости не загрузились (нет данных из VK API в эмуляторе)", newsItemsAvailable())

        // Проверяем, что элементы отображаются
        composeRule
            .onAllNodesWithTag(TestTags.News.ITEM, useUnmergedTree = true)
            .onFirst()
            .assertExists()
    }

    // ==================== Performance Tests ====================

    /**
     * Тест: быстрое многократное переключение темы не ломает UI.
     */
    @Test
    @ReleaseTest
    fun themeSwitch_rapidToggles() {
        composeRule.waitForIdle()

        // Быстро переключаем тему несколько раз
        val before = themeToggleDescription()

        repeat(3) {
            composeRule
                .onNodeWithTag(TestTags.News.THEME_TOGGLE, useUnmergedTree = true)
                .performClick()

            composeRule.waitForIdle()
        }

        // Нечётное число переключений меняет тему, а UI остаётся работоспособным
        assertNotEquals("После нечётного числа переключений тема меняется", before, themeToggleDescription())
        composeRule
            .onNodeWithTag(TestTags.News.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    // ==================== Helpers ====================

    /**
     * Возвращает contentDescription кнопки темы — он отражает текущий режим
     * (например, «Переключить на тёмную» / «Переключить на светлую»).
     */
    private fun themeToggleDescription(): String =
        composeRule
            .onNodeWithTag(TestTags.News.THEME_TOGGLE)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.ContentDescription)
            .orEmpty()
            .joinToString()
}
