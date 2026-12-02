package io.github.tobinstultiens.setsmith

import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** A restore that could not be installed is reported when the app starts, not only on the backup screen (DAT-01). */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val backups = FakeBackupRepository()
    private val settings = FakeSettingsRepository(initialThemeMode = ThemeMode.DARK)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): MainViewModel =
        MainViewModel(settings, backups).also {
            it.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        }

    @Test
    fun `a normal start reports nothing`() =
        runTest {
            assertEquals(MainUiState.Ready(ThemeMode.DARK, restoreFailed = false), viewModel().uiState.value)
        }

    @Test
    fun `a failed restore is reported at start, once`() =
        runTest {
            backups.failedRestore = true
            val viewModel = viewModel()
            assertEquals(MainUiState.Ready(ThemeMode.DARK, restoreFailed = true), viewModel.uiState.value)

            viewModel.onRestoreFailureShown()

            assertEquals(MainUiState.Ready(ThemeMode.DARK, restoreFailed = false), viewModel.uiState.value)
            assertEquals(MainUiState.Ready(ThemeMode.DARK, restoreFailed = false), viewModel().uiState.value)
        }
}
