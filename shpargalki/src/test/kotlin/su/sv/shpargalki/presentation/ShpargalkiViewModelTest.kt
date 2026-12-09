package su.sv.shpargalki.presentation

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import su.sv.shpargalki.domain.model.DialecticsDocument
import su.sv.shpargalki.domain.usecase.GetDialecticsUseCase
import su.sv.shpargalki.presentation.model.ShpargalkiState
import su.sv.shpargalki.testutil.MainDispatcherRule

class ShpargalkiViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val useCase: GetDialecticsUseCase = mockk()
    private val document = DialecticsDocument("Диалектика", mapOf("bytie" to "Бытие"), emptyList())

    @Test
    fun `document is loaded on creation`() {
        coEvery { useCase.execute() } returns Result.success(document)

        val viewModel = ShpargalkiViewModel(useCase)

        assertEquals(ShpargalkiState.Content(document), viewModel.state.value)
    }

    @Test
    fun `failure is exposed as error with message`() {
        coEvery { useCase.execute() } returns Result.failure(IllegalStateException("битый json"))

        val viewModel = ShpargalkiViewModel(useCase)

        assertEquals(ShpargalkiState.Error("битый json"), viewModel.state.value)
    }

    @Test
    fun `failure without message falls back to unknown error`() {
        coEvery { useCase.execute() } returns Result.failure(RuntimeException())

        val viewModel = ShpargalkiViewModel(useCase)

        assertEquals(ShpargalkiState.Error("Неизвестная ошибка"), viewModel.state.value)
    }

    @Test
    fun `retry after failure reloads content`() {
        coEvery { useCase.execute() } returnsMany listOf(
            Result.failure(RuntimeException("x")),
            Result.success(document),
        )
        val viewModel = ShpargalkiViewModel(useCase)
        assertTrue(viewModel.state.value is ShpargalkiState.Error)

        viewModel.load()

        assertEquals(ShpargalkiState.Content(document), viewModel.state.value)
        coVerify(exactly = 2) { useCase.execute() }
    }
}
