package io.github.tobinstultiens.setsmith

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** A restore that could not be installed is reported when the app starts, not only on the backup screen (DAT-01). */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val backups = FakeBackupRepository()
    private val settings = FakeSettingsRepository(initialThemeMode = ThemeMode.DARK)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val workouts = FakeWorkoutRepository()
    private val marks = FakeRecordMarkRepository(workouts)

    private fun TestScope.viewModel(): MainViewModel =
        MainViewModel(settings, backups, RebuildPersonalRecordsUseCase(marks)).also {
            it.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        }

    @Test
    fun `a normal start reports nothing`() =
        runTest {
            assertEquals(MainUiState.Ready(ThemeMode.DARK, restoreFailed = false), viewModel().uiState.value)
        }

    @Test
    fun `a changed theme choice reaches the state the activity draws with, without a restart`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(MainUiState.Ready(ThemeMode.DARK), viewModel.uiState.value)

            settings.setThemeMode(ThemeMode.LIGHT)
            assertEquals(MainUiState.Ready(ThemeMode.LIGHT), viewModel.uiState.value)

            settings.setThemeMode(ThemeMode.SYSTEM)
            assertEquals(MainUiState.Ready(ThemeMode.SYSTEM), viewModel.uiState.value)
        }

    @Test
    fun `the start rebuilds the marks of sets logged before the feature, once`() =
        runTest {
            runBlocking {
                workouts.addSet(WorkoutSet(exerciseId = 1, date = LocalDate.of(2026, 12, 1), weightKg = 80.0, reps = 5))
            }
            assertEquals(listOf(false), workouts.allSets.map { it.isPersonalRecord })

            viewModel()

            assertEquals(listOf(true), workouts.allSets.map { it.isPersonalRecord })
            assertEquals(false, marks.isStale)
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
