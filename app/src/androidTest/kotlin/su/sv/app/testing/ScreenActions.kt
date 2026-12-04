package su.sv.app.testing

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick

/**
 * Общие действия для экранов приложения.
 * Содержит повторяемые операции (навигация, поиск, взаимодействие с UI).
 *
 * Использование:
 * ```kotlin
 * val screenActions = ScreenActions(composeRule)
 * screenActions.navigateToNews()
 * ```
 */
class ScreenActions(
    private val rule: ComposeTestRule,
) {
    // ==================== Навигация ====================

    /** Переход на вкладку News */
    fun navigateToNews() {
        rule.waitForIdle()
        rule.onNodeWithTag(TestTags.BottomNav.TAB_NEWS, useUnmergedTree = true).performClick()
        rule.waitForIdle()
    }

    /** Переход на вкладку Books */
    fun navigateToBooks() {
        rule.waitForIdle()
        rule.onNodeWithTag(TestTags.BottomNav.TAB_BOOKS, useUnmergedTree = true).performClick()
        rule.waitForIdle()
    }

    /** Переход на вкладку Wiki */
    fun navigateToWiki() {
        rule.waitForIdle()
        rule.onNodeWithTag(TestTags.BottomNav.TAB_WIKI, useUnmergedTree = true).performClick()
        rule.waitForIdle()
    }

    /** Переход на вкладку Info */
    fun navigateToInfo() {
        rule.waitForIdle()
        rule.onNodeWithTag(TestTags.BottomNav.TAB_INFO, useUnmergedTree = true).performClick()
        rule.waitForIdle()
    }

    /** Последовательный переход по всем вкладкам */
    fun navigateThroughAllTabs() {
        navigateToNews()
        navigateToBooks()
        navigateToWiki()
        navigateToInfo()
    }
}

/**
 * Функция-расширение для создания ScreenActions.
 */
fun ComposeTestRule.screenActions(): ScreenActions = ScreenActions(this)
