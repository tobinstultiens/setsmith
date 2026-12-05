package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.navigation.ExerciseOverviewKey
import io.github.tobinstultiens.setsmith.navigation.ExerciseTabsKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** "Copy sets" of a day's totals and "Copy" of a set's details (GAP-04): the same copy as the selection's. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryDayActionsViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val earlier = today.minusDays(4)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(key: ExerciseTabsKey = TrainingKey(bench.id, today.toString())): HistoryViewModel {
        val viewModel =
            HistoryViewModel(
                key = key,
                savedState = SavedStateHandle(),
                settings = FakeSettingsRepository(),
                history = FakeExerciseHistoryRepository(workouts),
                exercises = exercises,
                copySets = CopySetsUseCase(SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation())),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        viewModel.onShown()
        return viewModel
    }

    private suspend fun log(
        date: LocalDate,
        weightKg: Double,
        comment: String = "",
    ) = workouts.addSet(WorkoutSet(exerciseId = 1, date = date, weightKg = weightKg, reps = 5, comment = comment))

    private suspend fun onToday() = workouts.observeSetsOn(today, bench.id).first()

    @Test
    fun `copy sets of a day copies all its sets in order, without comments, and shows the Track tab`() =
        runTest {
            log(earlier, 70.0, "Warm up")
            log(earlier, 75.0)
            log(earlier.minusDays(3), 40.0)
            val viewModel = viewModel()
            viewModel.onDateClick(earlier)
            assertEquals(
                earlier,
                viewModel.uiState.value.totals
                    ?.date,
            )

            viewModel.onCopyDayClick(earlier)

            assertEquals(listOf(70.0, 75.0), onToday().map { it.weightKg })
            assertEquals(listOf("", ""), onToday().map { it.comment })
            assertEquals(HistoryExit.ShowTrack, viewModel.uiState.value.exit)
            assertNull(viewModel.uiState.value.totals)
        }

    @Test
    fun `copy of a set copies only that set, closes its details and shows the Track tab`() =
        runTest {
            log(earlier, 70.0)
            val second = log(earlier, 75.0, "Felt heavy")
            val viewModel = viewModel()
            viewModel.onSetClick(second.id)
            assertEquals(
                second.id,
                viewModel.uiState.value.details
                    ?.set
                    ?.id,
            )

            viewModel.onCopySetClick(second.id)

            val copies = onToday()
            assertEquals(listOf(75.0), copies.map { it.weightKg })
            assertEquals("", copies.single().comment)
            assertEquals(HistoryExit.ShowTrack, viewModel.uiState.value.exit)
            assertNull(viewModel.uiState.value.details)
            assertEquals("Felt heavy", workouts.getSet(second.id)!!.comment)
        }

    @Test
    fun `the sets of the selected day itself are copied after its own, as the selection does`() =
        runTest {
            log(today, 60.0)
            val viewModel = viewModel()

            viewModel.onCopyDayClick(today)

            assertEquals(listOf(60.0, 60.0), onToday().map { it.weightKg })
        }

    @Test
    fun `a day that is not loaded, or the read-only overview, copies nothing`() =
        runTest {
            log(earlier, 70.0)
            val overview = viewModel(ExerciseOverviewKey(bench.id))
            overview.onCopyDayClick(earlier)
            val open = viewModel()
            open.onCopyDayClick(earlier.minusDays(9))

            assertTrue(onToday().isEmpty())
            assertNull(overview.uiState.value.exit)
            assertNull(open.uiState.value.exit)
        }

    @Test
    fun `the selection copy still works next to the day and set copies`() =
        runTest {
            val set = log(earlier, 70.0)
            val viewModel = viewModel()
            viewModel.onSetLongClick(set.id)

            viewModel.onCopyClick()

            assertEquals(listOf(70.0), onToday().map { it.weightKg })
            assertEquals(HistoryExit.ShowTrack, viewModel.uiState.value.exit)
            assertFalse(viewModel.uiState.value.isSelecting)
        }
}
