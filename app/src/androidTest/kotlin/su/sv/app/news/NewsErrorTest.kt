package su.sv.app.news

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
import su.sv.commonarchitecture.mock.MockConfig

/**
 * Тесты состояния ошибки новостей.
 *
 * Отдельный класс, потому что [MockApiRule] с `failRequests = true` делает
 * невалидными все запросы на время теста — это не подходит остальным тестам News.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class NewsErrorTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val mockApiRule = MockApiRule(failRequests = true)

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
    fun newsList_showsErrorState_onFailure() {
        waitForTag(TestTags.News.ERROR)

        composeRule
            .onNodeWithTag(TestTags.News.ERROR, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    @ReleaseTest
    fun newsList_retryButton_works() {
        waitForTag(TestTags.News.ERROR)

        // «Починяем» сеть и повторяем запрос: список должен загрузиться.
        MockConfig.FAIL_REQUESTS = false

        val retryText =
            composeRule.activity.getString(su.sv.commonui.R.string.common_retry)
        composeRule
            .onAllNodesWithText(retryText)
            .onFirst()
            .performClick()

        composeRule.waitUntil(10000) {
            composeRule
                .onAllNodesWithTag(TestTags.News.ITEM, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule
            .onAllNodesWithTag(TestTags.News.ITEM, useUnmergedTree = true)
            .onFirst()
            .assertExists()
    }

    private fun waitForTag(
        tag: String,
        timeoutMs: Long = 10000,
    ) {
        composeRule.waitUntil(timeoutMs) {
            composeRule
                .onAllNodesWithTag(tag, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }
}
