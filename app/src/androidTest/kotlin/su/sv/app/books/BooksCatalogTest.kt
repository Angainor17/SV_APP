package su.sv.app.books

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertNotEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import su.sv.app.testing.BaseUiTest
import su.sv.app.testing.ReleaseTest
import su.sv.app.testing.SmokeTest
import su.sv.app.testing.TestTags

/**
 * UI тесты для модуля книг (Books).
 *
 * Тестируемые экраны:
 * - RootBooksCatalog - каталог книг
 * - BookDetailScreen - детали книги
 * - DownloadedBooksScreen - скачанные книги
 * - BookmarksScreen - заметки
 */
@HiltAndroidTest
class BooksCatalogTest : BaseUiTest() {
    // ==================== Books Catalog Tests ====================

    /**
     * Тест: Каталог книг отображается при переходе на вкладку Books.
     */
    @Test
    @SmokeTest
    fun booksCatalog_isDisplayed_onTabClick() {
        navigateToBooksTab()

        // Проверяем, что корневой элемент каталога отображается
        composeRule
            .onNodeWithTag(TestTags.BooksCatalog.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Список книг загружается и отображается.
     */
    @Test
    @SmokeTest
    fun booksCatalog_displaysBooksList() {
        navigateToBooksTab()

        // Ждём загрузки книг
        waitForItems(TestTags.BooksCatalog.ITEM, timeoutMs = 10000)

        // Проверяем наличие хотя бы одной книги
        composeRule
            .onAllNodesWithTag(TestTags.BooksCatalog.ITEM, useUnmergedTree = true)
            .onFirst()
            .assertIsDisplayed()
    }

    /**
     * Тест: Поиск книги по названию работает.
     */
    @Test
    @ReleaseTest
    fun booksCatalog_search_filtersBooks() {
        navigateToBooksTab()
        waitForItems(TestTags.BooksCatalog.ITEM, timeoutMs = 10000)

        // Открываем поле поиска (оно скрыто за иконкой поиска в тулбаре)
        openBooksSearch()

        // Заведомо несуществующий запрос — каталог должен отфильтроваться полностью
        composeRule
            .onNodeWithTag(TestTags.BooksCatalog.SEARCH_FIELD, useUnmergedTree = true)
            .performTextInput("zzzznotabook")
        composeRule.waitForIdle()

        composeRule.waitUntil(5000) {
            composeRule
                .onAllNodesWithTag(TestTags.BooksCatalog.ITEM, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isEmpty()
        }

        // Очищаем поиск — книги снова отображаются
        composeRule
            .onNodeWithTag(TestTags.BooksCatalog.SEARCH_FIELD, useUnmergedTree = true)
            .performTextClearance()
        composeRule.waitForIdle()

        waitForItems(TestTags.BooksCatalog.ITEM, timeoutMs = 5000)
        composeRule
            .onAllNodesWithTag(TestTags.BooksCatalog.ITEM, useUnmergedTree = true)
            .onFirst()
            .assertExists()
    }

    /**
     * Тест: Фильтрация по категории работает.
     */
    @Test
    @ReleaseTest
    fun booksCatalog_categoryFilter_works() {
        navigateToBooksTab()
        waitForItems(TestTags.BooksCatalog.ITEM, timeoutMs = 10000)

        val chipCount =
            composeRule
                .onAllNodesWithTag(TestTags.BooksCatalog.CATEGORY_CHIP, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .size
        assumeTrue("Нет чипов категорий", chipCount > 1)

        // Кликаем на второй чип (первый — «Все»)
        composeRule
            .onAllNodesWithTag(TestTags.BooksCatalog.CATEGORY_CHIP, useUnmergedTree = true)[1]
            .performClick()

        composeRule.waitForIdle()

        // Выбранный чип помечен как selected
        composeRule
            .onAllNodesWithTag(TestTags.BooksCatalog.CATEGORY_CHIP, useUnmergedTree = true)[1]
            .assertIsSelected()

        // Книги по-прежнему отображаются
        composeRule
            .onAllNodesWithTag(TestTags.BooksCatalog.ITEM, useUnmergedTree = true)
            .onFirst()
            .assertExists()
    }

    // ==================== Book Detail Tests ====================

    /**
     * Тест: Детали книги отображаются при клике на книгу.
     */
    @Test
    @SmokeTest
    fun bookDetail_displays_onBookClick() {
        navigateToBookDetail()

        // Проверяем, что экран деталей отображается
        composeRule
            .onNodeWithTag(TestTags.BookDetail.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Информация о книге отображается.
     */
    @Test
    @ReleaseTest
    fun bookDetail_displaysBookInfo() {
        navigateToBookDetail()

        // Проверяем отображение информации
        composeRule
            .onNodeWithTag(TestTags.BookDetail.TITLE, useUnmergedTree = true)
            .assertExists()

        composeRule
            .onNodeWithTag(TestTags.BookDetail.AUTHOR, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Кнопка действия («Скачать»/«Читать») отображается.
     */
    @Test
    @ReleaseTest
    fun bookDetail_readButton_isVisible() {
        navigateToBookDetail()

        composeRule
            .onNodeWithTag(TestTags.BookDetail.READ_BUTTON, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    // ==================== Downloaded Books Tests ====================

    /**
     * Тест: Скачанные книги отображаются.
     *
     * Пропускается, если на устройстве нет скачанных книг (кнопка в тулбаре не видна).
     */
    @Test
    @ReleaseTest
    fun downloadedBooks_displays_onNavigate() {
        assumeTrue("Нет скачанных книг", openDownloadedBooks())

        composeRule
            .onNodeWithTag(TestTags.DownloadedBooks.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Удаление книги свайпом работает.
     *
     * Пропускается, если на устройстве нет скачанных книг.
     */
    @Test
    @ReleaseTest
    fun downloadedBooks_deleteOnSwipe_works() {
        assumeTrue("Нет скачанных книг", openDownloadedBooks())

        waitForItems(TestTags.DownloadedBooks.ITEM, timeoutMs = 5000)

        // На планшетах есть кнопка удаления, на телефонах — свайп влево
        val deleteButtons =
            composeRule
                .onAllNodesWithTag(TestTags.DownloadedBooks.DELETE_BUTTON, useUnmergedTree = true)
                .fetchSemanticsNodes()

        if (deleteButtons.isNotEmpty()) {
            composeRule
                .onAllNodesWithTag(TestTags.DownloadedBooks.DELETE_BUTTON, useUnmergedTree = true)
                .onFirst()
                .performClick()
        } else {
            composeRule
                .onAllNodesWithTag(TestTags.DownloadedBooks.ITEM, useUnmergedTree = true)
                .onFirst()
                .performTouchInput {
                    swipeLeft()
                }
        }

        composeRule.waitForIdle()

        // Открывается диалог подтверждения удаления
        val dialogTitle =
            composeRule.activity.getString(
                su.sv.books.R.string.books_downloaded_delete_dialog_title,
            )
        composeRule.waitUntil(5000) {
            composeRule
                .onAllNodesWithText(dialogTitle, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        // Отменяем удаление, чтобы не менять состояние устройства
        val cancelText =
            composeRule.activity.getString(
                su.sv.books.R.string.books_downloaded_delete_dialog_no,
            )
        composeRule.onNodeWithText(cancelText, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
    }

    // ==================== Bookmarks Tests ====================

    /**
     * Тест: Заметки отображаются.
     */
    @Test
    @ReleaseTest
    fun bookmarks_displays_onNavigate() {
        navigateToBookmarks()

        composeRule
            .onNodeWithTag(TestTags.Bookmarks.ROOT, useUnmergedTree = true)
            .assertExists()
    }

    /**
     * Тест: Переключение режимов LIST/BY_BOOK работает.
     *
     * Пропускается, если нет ни одной заметки (переключатель не отображается в пустом состоянии).
     */
    @Test
    @ReleaseTest
    fun bookmarks_modeToggle_works() {
        navigateToBookmarks()

        // Переключатель отображается только при наличии заметок
        val toggleExists =
            composeRule
                .onAllNodesWithTag(TestTags.Bookmarks.MODE_TOGGLE, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        assumeTrue("Нет заметок (переключатель не отображается)", toggleExists)

        val before = modeToggleStateDescription()

        composeRule
            .onNodeWithTag(TestTags.Bookmarks.MODE_TOGGLE, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()

        assertNotEquals("Режим просмотра заметок должен переключиться", before, modeToggleStateDescription())
    }

    // ==================== Helper Methods ====================

    /** Состояние режима просмотра заметок из semantics кнопки-переключателя. */
    private fun modeToggleStateDescription(): String =
        composeRule
            .onNodeWithTag(TestTags.Bookmarks.MODE_TOGGLE)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.StateDescription)
            .orEmpty()

    private fun navigateToBookDetail() {
        navigateToBooksTab()
        waitForItems(TestTags.BooksCatalog.ITEM, timeoutMs = 10000)

        composeRule
            .onAllNodesWithTag(TestTags.BooksCatalog.ITEM, useUnmergedTree = true)
            .onFirst()
            .performClick()

        composeRule.waitForIdle()
    }

    private fun navigateToBookmarks() {
        navigateToBooksTab()
        waitForItems(TestTags.BooksCatalog.ITEM, timeoutMs = 10000)

        composeRule
            .onNodeWithTag(TestTags.BooksCatalog.BOOKMARKS_BUTTON, useUnmergedTree = true)
            .performClick()

        composeRule.waitUntil(5000) {
            composeRule
                .onAllNodesWithTag(TestTags.Bookmarks.ROOT, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    /**
     * Открывает экран скачанных книг, если он доступен (кнопка видна только при наличии
     * скачанных книг). Возвращает true, если экран открыт.
     */
    private fun openDownloadedBooks(): Boolean {
        navigateToBooksTab()
        waitForItems(TestTags.BooksCatalog.ITEM, timeoutMs = 10000)

        val buttonExists =
            composeRule
                .onAllNodesWithTag(TestTags.BooksCatalog.DOWNLOADED_BUTTON, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()

        if (!buttonExists) return false

        composeRule
            .onNodeWithTag(TestTags.BooksCatalog.DOWNLOADED_BUTTON, useUnmergedTree = true)
            .performClick()

        composeRule.waitForIdle()
        return true
    }
}
