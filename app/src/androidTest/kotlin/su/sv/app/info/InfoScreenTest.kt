package su.sv.app.info

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Test
import su.sv.app.testing.BaseUiTest
import su.sv.app.testing.ReleaseTest
import su.sv.app.testing.SmokeTest
import su.sv.app.testing.TestTags

/**
 * UI тесты для модуля информации (Info).
 *
 * Тестируемые сценарии:
 * - Отображение экрана информации
 * - Список ссылок
 * - Открытие ссылок в браузере
 */
@HiltAndroidTest
class InfoScreenTest : BaseUiTest() {
    // ==================== Info Screen Tests ====================

    /**
     * Тест: Экран Info отображается при переходе на вкладку.
     */
    @Test
    @SmokeTest
    fun infoScreen_isDisplayed_onTabClick() {
        navigateToInfoTab()

        // Проверяем, что корневой элемент Info отображается
        composeRule
            .onNodeWithTag(TestTags.Info.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Список ссылок отображается.
     */
    @Test
    @SmokeTest
    fun infoScreen_linksList_isDisplayed() {
        navigateToInfoTab()
        waitForInfoContent()

        composeRule
            .onNodeWithTag(TestTags.Info.LINKS_LIST, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    /**
     * Тест: Элементы ссылок отображаются.
     */
    @Test
    @ReleaseTest
    fun infoScreen_linkItems_areVisible() {
        navigateToInfoTab()
        waitForInfoContent()

        // Проверяем наличие хотя бы одной ссылки
        composeRule
            .onAllNodesWithTag(TestTags.Info.LINK_ITEM, useUnmergedTree = true)
            .onFirst()
            .assertExists()
    }

    /**
     * Тест: Версия приложения отображается.
     *
     * Версия — последний элемент списка, поэтому доскролливаем до неё.
     */
    @Test
    @ReleaseTest
    fun infoScreen_version_isDisplayed() {
        navigateToInfoTab()
        waitForInfoContent()

        composeRule
            .onNodeWithTag(TestTags.Info.LINKS_LIST, useUnmergedTree = true)
            .performScrollToNode(hasTestTag(TestTags.Info.VERSION))

        composeRule
            .onNodeWithTag(TestTags.Info.VERSION, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    /**
     * Тест: ссылка кликабельна.
     *
     * Открытие внешнего приложения (браузер/Telegram) в Compose-тесте
     * проверить нельзя без Espresso-Intents, поэтому проверяем действие клика.
     */
    @Test
    @ReleaseTest
    fun infoScreen_linkClick_works() {
        navigateToInfoTab()
        waitForInfoContent()

        val firstLink =
            composeRule
                .onAllNodesWithTag(TestTags.Info.LINK_ITEM, useUnmergedTree = true)
                .onFirst()

        firstLink.assertHasClickAction()
        firstLink.performClick()
    }

    // ==================== Helper Methods ====================

    /** Ожидает загрузки контента (списка ссылок). */
    private fun waitForInfoContent() {
        waitForItems(TestTags.Info.LINK_ITEM)
    }
}
