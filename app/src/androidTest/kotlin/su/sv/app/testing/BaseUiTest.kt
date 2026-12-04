package su.sv.app.testing

import android.Manifest
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import su.sv.app.MainActivity

/**
 * Базовый класс для UI тестов с Hilt DI.
 *
 * Предоставляет:
 * - HiltAndroidRule для внедрения зависимостей
 * - GrantPermissionRule для POST_NOTIFICATIONS (иначе системный диалог блокирует тесты)
 * - ComposeRule с MainActivity для тестирования реального приложения
 * - Вспомогательные методы для навигации и ожиданий
 * - Интеграцию с [ScreenActions] для повторяемых операций
 *
 * Использование:
 * ```kotlin
 * @HiltAndroidTest
 * class MyScreenTest : BaseUiTest() {
 *
 *     @Test
 *     fun myTest() {
 *         // Используйте хелперы
 *         navigateToBooksTab()
 *         waitForItems(TestTags.BooksCatalog.ITEM)
 *
 *         // Или используйте ScreenActions
 *         screenActions.navigateToWiki()
 *         screenActions.searchWiki("Солнце")
 *     }
 * }
 * ```
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
abstract class BaseUiTest {
    // Hilt правило должно быть первым
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    // Моки API включаются до запуска Activity: тесты не зависят от сети.
    @get:Rule(order = 1)
    val mockApiRule = MockApiRule()

    // Разрешение на уведомления выдаётся до запуска Activity, иначе системный
    // диалог запроса разрешения перекрывает UI и тесты не находят Compose-дерево.
    @get:Rule(order = 2)
    val notificationPermissionRule: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    // Compose правило с MainActivity
    @get:Rule(order = 3)
    val composeRule = createAndroidComposeRule<MainActivity>()

    // Экземпляр ScreenActions для повторяемых операций
    protected val screenActions: ScreenActions by lazy { ScreenActions(composeRule) }

    @Before
    fun setup() {
        hiltRule.inject()
    }

    // ==================== Ожидания ====================

    /**
     * Ожидание появления элементов с указанным тегом.
     */
    protected fun waitForItems(
        tag: String,
        timeoutMs: Long = 10000,
        minCount: Int = 1,
    ) {
        composeRule.waitUntil(timeoutMs) {
            composeRule
                .onAllNodesWithTag(tag, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .size >= minCount
        }
    }

    // ==================== Navigation Helpers ====================

    /**
     * Переход на вкладку News.
     */
    protected fun navigateToNewsTab() {
        screenActions.navigateToNews()
    }

    /**
     * Переход на вкладку Books.
     */
    protected fun navigateToBooksTab() {
        screenActions.navigateToBooks()
    }

    /**
     * Переход на вкладку Wiki.
     */
    protected fun navigateToWikiTab() {
        screenActions.navigateToWiki()
    }

    /**
     * Переход на вкладку Info.
     */
    protected fun navigateToInfoTab() {
        screenActions.navigateToInfo()
    }

    /**
     * Открывает поле поиска в каталоге книг.
     *
     * Поле поиска скрыто за иконкой поиска в тулбаре. Иконка доступна всегда
     * (после загрузки контента каталога), поэтому перед вводом текста нужно
     * кликнуть по ней и дождаться появления самого поля.
     */
    protected fun openBooksSearch() {
        composeRule
            .onNodeWithTag(TestTags.BooksCatalog.SEARCH_BUTTON, useUnmergedTree = true)
            .performClick()
        composeRule.waitUntil(5000) {
            composeRule
                .onAllNodesWithTag(TestTags.BooksCatalog.SEARCH_FIELD, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }
}
