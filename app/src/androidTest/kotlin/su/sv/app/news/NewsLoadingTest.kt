package su.sv.app.news

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import su.sv.app.MainActivity
import su.sv.app.testing.MockApiRule
import su.sv.app.testing.ReleaseTest
import su.sv.app.testing.TestTags

/**
 * Тест состояния загрузки новостей.
 *
 * Мок отвечает с искусственной задержкой ([MockApiRule] с `delayMs`), поэтому
 * `LoadState.Loading` гарантированно виден до прихода данных.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class NewsLoadingTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val mockApiRule = MockApiRule(delayMs = 5000L)

    @get:Rule(order = 2)
    val notificationPermissionRule: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 3)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    @ReleaseTest
    fun newsList_showsLoadingIndicator_whileFetching() {
        composeRule
            .onNodeWithTag(TestTags.News.LOADING, useUnmergedTree = true)
            .assertIsDisplayed()

        composeRule.waitUntil(15000) {
            composeRule
                .onAllNodesWithTag(TestTags.News.ITEM, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule
            .onNodeWithTag(TestTags.News.LOADING, useUnmergedTree = true)
            .assertDoesNotExist()
    }
}
