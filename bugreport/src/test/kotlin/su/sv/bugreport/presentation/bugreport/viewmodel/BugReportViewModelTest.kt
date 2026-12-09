package su.sv.bugreport.presentation.bugreport.viewmodel

import android.net.Uri
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import su.sv.bugreport.presentation.bugreport.viewmodel.model.BugReportAction
import su.sv.bugreport.presentation.bugreport.viewmodel.model.BugReportEffect
import su.sv.bugreport.presentation.bugreport.viewmodel.model.BugReportState
import su.sv.bugreport.testutil.MainDispatcherRule
import su.sv.commonarchitecture.managers.ResourcesRepository

/**
 * Unit-тесты логики формы баг-репорта (валидация, скриншоты, чекбокс, навигация).
 *
 * Путь отправки не покрыт: он читает Build.MODEL/MANUFACTURER, которые в JVM-заглушках android.jar
 * равны null и ломают конструктор BugReport.
 */
class BugReportViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val resources: ResourcesRepository = mockk {
        every { getString(any<Int>(), *anyVararg()) } returns "Минимум 10 символов"
    }

    private fun createViewModel() = BugReportViewModel(
        sendBugReportUseCase = mockk(),
        sendEmailReportUseCase = mockk(),
        resourcesRepository = resources,
        context = mockk(relaxed = true),
    )

    private fun BugReportViewModel.form() = state.value as BugReportState.Form

    // mockk даёт каждому моку уникальный toString ("Uri(#N)"), по которому ViewModel выполняет distinct
    private fun uri(): Uri = mockk()

    // ========== Description ==========

    @Test
    fun `initial state is empty form with disabled send button`() {
        val form = createViewModel().form()

        assertEquals("", form.description)
        assertNull(form.descriptionError)
        assertFalse(form.isSendButtonEnabled)
        assertFalse(form.sendEmailForFeedback)
    }

    @Test
    fun `short non empty description shows min length error and keeps button disabled`() {
        val viewModel = createViewModel()

        viewModel.onAction(BugReportAction.OnDescriptionChange("коротко"))

        val form = viewModel.form()
        assertEquals("Минимум 10 символов", form.descriptionError)
        assertFalse(form.isSendButtonEnabled)
    }

    @Test
    fun `empty description has no error but button is disabled`() {
        val viewModel = createViewModel()
        viewModel.onAction(BugReportAction.OnDescriptionChange("коротко"))

        viewModel.onAction(BugReportAction.OnDescriptionChange(""))

        val form = viewModel.form()
        assertNull(form.descriptionError)
        assertFalse(form.isSendButtonEnabled)
    }

    @Test
    fun `description of exactly minimum length is valid`() {
        val viewModel = createViewModel()

        viewModel.onAction(BugReportAction.OnDescriptionChange("a".repeat(BugReportViewModel.MIN_DESCRIPTION_LENGTH - 1)))
        assertFalse(viewModel.form().isSendButtonEnabled)

        viewModel.onAction(BugReportAction.OnDescriptionChange("a".repeat(BugReportViewModel.MIN_DESCRIPTION_LENGTH)))
        val form = viewModel.form()
        assertTrue(form.isSendButtonEnabled)
        assertNull(form.descriptionError)
    }

    // ========== Checkbox ==========

    @Test
    fun `email feedback checkbox is toggled`() {
        val viewModel = createViewModel()

        viewModel.onAction(BugReportAction.OnSendEmailForFeedbackChange(true))
        assertTrue(viewModel.form().sendEmailForFeedback)

        viewModel.onAction(BugReportAction.OnSendEmailForFeedbackChange(false))
        assertFalse(viewModel.form().sendEmailForFeedback)
    }

    // ========== Screenshots ==========

    @Test
    fun `selected screenshots are appended without duplicates`() {
        val viewModel = createViewModel()
        val a = uri()
        val b = uri()

        viewModel.onAction(BugReportAction.OnScreenshotsSelected(listOf(a, b)))
        viewModel.onAction(BugReportAction.OnScreenshotsSelected(listOf(a, b)))

        assertEquals(listOf(a, b), viewModel.form().screenshots)
    }

    @Test
    fun `screenshots are limited to maximum`() {
        val viewModel = createViewModel()
        val uris = (1..8).map { uri() }

        viewModel.onAction(BugReportAction.OnScreenshotsSelected(uris))

        val form = viewModel.form()
        assertEquals(BugReportState.MAX_SCREENSHOTS, form.screenshotCount)
        assertEquals(uris.take(BugReportState.MAX_SCREENSHOTS), form.screenshots)
        assertFalse(form.canAddMoreScreenshots)
    }

    @Test
    fun `removing screenshot frees a slot`() {
        val viewModel = createViewModel()
        val uris = (1..5).map { uri() }
        viewModel.onAction(BugReportAction.OnScreenshotsSelected(uris))

        viewModel.onAction(BugReportAction.OnRemoveScreenshot(uris[2]))

        val form = viewModel.form()
        assertEquals(uris - uris[2], form.screenshots)
        assertTrue(form.canAddMoreScreenshots)
    }

    // ========== Navigation ==========

    @Test
    fun `success dismiss emits close screen effect`() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(BugReportAction.OnSuccessDismiss)

        assertEquals(BugReportEffect.CloseScreen, viewModel.effect.first())
    }

    @Test
    fun `retry resets state to a fresh form`() {
        val viewModel = createViewModel()
        viewModel.onAction(BugReportAction.OnDescriptionChange("достаточно длинное описание"))

        viewModel.onAction(BugReportAction.OnRetry)

        assertEquals(BugReportState.Form(), viewModel.state.value)
    }
}
