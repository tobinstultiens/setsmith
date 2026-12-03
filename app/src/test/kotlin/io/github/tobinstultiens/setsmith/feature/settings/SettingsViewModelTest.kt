package io.github.tobinstultiens.setsmith.feature.settings

import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): SettingsViewModel {
        val viewModel = SettingsViewModel(settings, FakeWorkoutRepository().rebuildRecords())
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `both completion settings start off`() =
        runTest {
            assertEquals(
                SettingsUiState(markSetsComplete = false, autoSelectNextSet = false),
                viewModel().uiState.value,
            )
        }

    @Test
    fun `each switch is stored at once and independently`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onMarkSetsCompleteChange(true)
            assertEquals(SettingsUiState(markSetsComplete = true, autoSelectNextSet = false), viewModel.uiState.value)
            assertEquals(true, settings.markSetsComplete.first())

            viewModel.onAutoSelectNextSetChange(true)
            viewModel.onMarkSetsCompleteChange(false)
            assertEquals(SettingsUiState(markSetsComplete = false, autoSelectNextSet = true), viewModel.uiState.value)
            assertEquals(true, settings.autoSelectNextSet.first())
        }
}
