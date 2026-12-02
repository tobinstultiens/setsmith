package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = HomeViewModel(CurrentDate(fixedClock("2026-12-02T23:30:00Z")), settings)

    @Test
    fun `state holds the date of the injected clock`() =
        runTest {
            val viewModel = viewModel()
            viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))

            assertEquals(LocalDate.of(2026, 12, 2), viewModel.uiState.value.date)
        }

    @Test
    fun `state follows the stored theme`() =
        runTest {
            val viewModel = viewModel()
            viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))

            settings.setThemeMode(ThemeMode.DARK)

            assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
        }

    @Test
    fun `theme click cycles system, light, dark and around`() =
        runTest {
            val viewModel = viewModel()
            viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
            val seen = mutableListOf(viewModel.uiState.value.themeMode)

            repeat(3) {
                viewModel.onThemeClick()
                seen += viewModel.uiState.value.themeMode
            }

            assertEquals(listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM), seen)
            assertEquals(ThemeMode.SYSTEM, settings.themeMode.first())
        }
}
