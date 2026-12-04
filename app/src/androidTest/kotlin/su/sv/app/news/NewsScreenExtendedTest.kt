package su.sv.app.news

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assume.assumeTrue
import org.junit.Ignore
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
 * Часть проверок зависит от данных VK API: если новости не загрузились
 * (эмулятор без сети), тесты пропускаются через [assumeTrue].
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
        composeRule.waitForIdle()

        assumeTrue("Новости не загрузились (нет данных из VK API в эмуляторе)", newsItemsAvailable())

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
        composeRule.waitForIdle()

        assumeTrue("Новости не загрузились (нет данных из VK API в эмуляторе)", newsItemsAvailable())

        val videoNodes =
            composeRule
                .onAllNodesWithTag(TestTags.News.ITEM_VIDEO, useUnmergedTree = true)
                .fetchSemanticsNodes()

        assumeTrue("В загруженных новостях нет видео", videoNodes.isNotEmpty())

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
        composeRule.waitForIdle()

        assumeTrue("Новости не загрузились (нет данных из VK API в эмуляторе)", newsItemsAvailable())

        val videoNodes =
            composeRule
                .onAllNodesWithTag(TestTags.News.ITEM_VIDEO, useUnmergedTree = true)
                .fetchSemanticsNodes()

        assumeTrue("В загруженных новостях нет видео", videoNodes.isNotEmpty())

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
        composeRule.waitForIdle()

        assumeTrue("Новости не загрузились (нет данных из VK API в эмуляторе)", newsItemsAvailable())

        val mediaNodes =
            composeRule
                .onAllNodesWithTag(TestTags.News.ITEM_IMAGE, useUnmergedTree = true)
                .fetchSemanticsNodes() +
                composeRule
                    .onAllNodesWithTag(TestTags.News.ITEM_VIDEO, useUnmergedTree = true)
                    .fetchSemanticsNodes()

        assumeTrue("В загруженных новостях нет медиа-элементов", mediaNodes.isNotEmpty())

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
        composeRule.waitForIdle()

        assumeTrue("Новости не загрузились (нет данных из VK API в эмуляторе)", newsItemsAvailable())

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
        composeRule.waitForIdle()

        assumeTrue("Новости не загрузились (нет данных из VK API в эмуляторе)", newsItemsAvailable())

        val imageNodes =
            composeRule
                .onAllNodesWithTag(TestTags.News.ITEM_IMAGE, useUnmergedTree = true)
                .fetchSemanticsNodes()

        assumeTrue("В загруженных новостях нет картинок", imageNodes.isNotEmpty())

        composeRule
            .onAllNodesWithTag(TestTags.News.ITEM_IMAGE, useUnmergedTree = true)
            .onFirst()
            .assertExists()
    }

    // ==================== Error Handling Tests ====================

    /**
     * Тест: сообщение об ошибке отображается при ошибке загрузки.
     *
     * Нужна подмена API-клиента на мок, возвращающий ошибку сети.
     */
    @Test
    @Ignore("Нужна подмена API-клиента на мок, возвращающий ошибку сети")
    @ReleaseTest
    fun newsList_showsErrorState_onFailure() {
        composeRule.waitForIdle()
    }

    /**
     * Тест: повторная попытка загрузки при ошибке.
     *
     * Нужна подмена API-клиента на мок, возвращающий ошибку сети.
     */
    @Test
    @Ignore("Нужна подмена API-клиента на мок, возвращающий ошибку сети")
    @ReleaseTest
    fun newsList_retryButton_works() {
        composeRule.waitForIdle()
    }
}
