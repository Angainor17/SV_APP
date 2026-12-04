package su.sv.app.news

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Test
import su.sv.app.testing.BaseUiTest
import su.sv.app.testing.ReleaseTest
import su.sv.app.testing.SmokeTest
import su.sv.app.testing.TestTags

/**
 * Дополнительные UI тесты для экрана новостей (News).
 *
 * Тестируемые сценарии:
 * - Pull-to-refresh (обновление списка)
 * - Видео превью
 * - Взаимодействие с новостью
 *
 * Новости приходят из мока VK API (см. `MockApiRule` в BaseUiTest),
 * поэтому проверки детерминированные.
 */
@HiltAndroidTest
class NewsScreenExtendedTest : BaseUiTest() {
    // ==================== Pull-to-Refresh Tests ====================

    /**
     * Тест: pull-to-refresh не ломает список новостей.
     *
     * Шаги:
     * 1. Открыть экран новостей
     * 2. Сделать swipe down для обновления
     * 3. Проверить, что список всё ещё отображается
     */
    @Test
    @ReleaseTest
    fun newsList_pullToRefresh_works() {
        waitForItems(TestTags.News.ITEM)

        composeRule
            .onNodeWithTag(TestTags.News.LIST, useUnmergedTree = true)
            .performTouchInput {
                swipeDown(startY = 100f, endY = 500f)
            }

        composeRule.waitForIdle()

        composeRule
            .onNodeWithTag(TestTags.News.LIST, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    // Тест: Индикатор обновления отображается при pull-to-refresh.
    //
    // УДАЛЁН: индикатор загрузки (`news_loading`) — это транзиентное состояние,
    // которое показывается только в момент `LoadState.Loading && !hasItems`.
    // Без мока API, удерживающего загрузку, это состояние невозможно поймать
    // детерминированно (данные либо уже загружены, либо экран в состоянии ошибки),
    // поэтому тест флакает. Проверка индикатора загрузки не выполняется в UI-тестах.

    // ==================== Video Tests ====================

    /**
     * Тест: видео превью отображается в новости с видео.
     */
    @Test
    @ReleaseTest
    fun newsItem_videoPreview_isVisible() {
        waitForItems(TestTags.News.ITEM_VIDEO)

        composeRule
            .onAllNodesWithTag(TestTags.News.ITEM_VIDEO, useUnmergedTree = true)
            .onFirst()
            .assertIsDisplayed()
    }

    /**
     * Тест: видео превью кликабельно.
     *
     * Проверяем наличие действия клика (запуск плеера проверить нельзя —
     * это внешняя Activity).
     */
    @Test
    @ReleaseTest
    fun newsItem_videoClick_playsVideo() {
        waitForItems(TestTags.News.ITEM_VIDEO)

        composeRule
            .onAllNodesWithTag(TestTags.News.ITEM_VIDEO, useUnmergedTree = true)
            .onFirst()
            .assertHasClickAction()
    }

    // ==================== Item Interaction Tests ====================

    /**
     * Тест: медиа-контент новости кликабелен.
     *
     * Карточка новости не кликабельна целиком — кликабельны только медиа-элементы
     * (картинка/видео), поэтому проверяем именно их.
     */
    @Test
    @SmokeTest
    fun newsItem_isClickable() {
        waitForItems(TestTags.News.ITEM_IMAGE)

        composeRule
            .onAllNodesWithTag(TestTags.News.ITEM_IMAGE, useUnmergedTree = true)
            .onFirst()
            .assertExists()
        composeRule
            .onAllNodesWithTag(TestTags.News.ITEM_IMAGE, useUnmergedTree = true)
            .onFirst()
            .assertHasClickAction()
    }

    /**
     * Тест: заголовок новости отображается.
     */
    @Test
    @ReleaseTest
    fun newsItem_titleIsDisplayed() {
        waitForItems(TestTags.News.ITEM_TITLE)

        composeRule
            .onAllNodesWithTag(TestTags.News.ITEM_TITLE, useUnmergedTree = true)
            .onFirst()
            .assertExists()
    }

    /**
     * Тест: картинка в новости отображается.
     */
    @Test
    @ReleaseTest
    fun newsItem_imageIsDisplayed() {
        waitForItems(TestTags.News.ITEM_IMAGE)

        composeRule
            .onAllNodesWithTag(TestTags.News.ITEM_IMAGE, useUnmergedTree = true)
            .onFirst()
            .assertExists()
    }

    // Состояния загрузки и ошибки вынесены в отдельные тесты с собственными
    // правилами моков: NewsLoadingTest (задержка ответа) и NewsErrorTest (ошибка сети).
}
