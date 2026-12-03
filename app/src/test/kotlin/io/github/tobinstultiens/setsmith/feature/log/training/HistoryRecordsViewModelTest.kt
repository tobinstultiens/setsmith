package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation

/** PRG-02 in the History tab: trophies, the estimated 1RM, and one tap on Copy copying once. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryRecordsViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val history = FakeExerciseHistoryRepository(workouts)
    private val exercises = FakeExerciseRepository(listOf(bench))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(saving: WorkoutRepository = workouts): HistoryViewModel {
        val viewModel =
            HistoryViewModel(
                key = TrainingKey(bench.id, today.toString()),
                savedState = SavedStateHandle(),
                settings = settings,
                history = history,
                exercises = exercises,
                copySets = CopySetsUseCase(SaveSetUseCase(saving, workouts.rebuildRecords(), FakeSetAutomation())),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        date: LocalDate,
        weightKg: Double,
        reps: Int,
        isRecord: Boolean = false,
    ) = workouts.addSet(
        WorkoutSet(exerciseId = bench.id, date = date, weightKg = weightKg, reps = reps, isPersonalRecord = isRecord),
    )

    @Test
    fun `the sets that carry the mark show it, and not when the setting is off`() =
        runTest {
            log(today.minusDays(7), 80.0, 5, isRecord = true)
            log(today.minusDays(7), 70.0, 5)
            val viewModel = viewModel()
            viewModel.onShown()

            val marked =
                viewModel.uiState.value.days
                    .single()
                    .sets
                    .map { it.set.isPersonalRecord }
            assertEquals(listOf(true, false), marked)
            assertTrue(viewModel.uiState.value.showRecords)

            settings.setTrackPersonalRecords(false)
            assertFalse(viewModel.uiState.value.showRecords)
        }

    @Test
    fun `the details of a weight and reps set hold its estimated 1RM`() =
        runTest {
            val set = log(today.minusDays(3), 59.0, 8)
            val viewModel = viewModel()
            viewModel.onShown()

            viewModel.onSetClick(set.id)

            val details =
                viewModel.uiState.value.details!!
                    .details
            assertEquals(73.26, UnitConverter.toDisplayWeight(details.oneRepMaxKg!!, UnitSystem.METRIC), 0.0)
        }

    @Test
    fun `the totals of a workout hold the best estimated 1RM`() =
        runTest {
            val date = today.minusDays(3)
            log(date, 59.0, 8)
            log(date, 32.0, 12)
            val viewModel = viewModel()
            viewModel.onShown()

            viewModel.onDateClick(date)

            val best =
                viewModel.uiState.value.totals!!
                    .totals.bestOneRepMaxKg!!
            assertEquals(73.26, UnitConverter.toDisplayWeight(best, UnitSystem.METRIC), 0.0)
        }

    @Test
    fun `a second tap on copy while the first copy runs does not copy twice`() =
        runTest {
            val first = log(today.minusDays(3), 80.0, 5)
            val second = log(today.minusDays(3), 82.5, 5)
            val gate = CompletableDeferred<Unit>()
            val gated =
                object : WorkoutRepository by workouts {
                    override suspend fun addSet(set: WorkoutSet): WorkoutSet {
                        gate.await()
                        return workouts.addSet(set)
                    }
                }
            val viewModel = viewModel(saving = gated)
            viewModel.onShown()
            viewModel.onSelectToggle()
            viewModel.onSetClick(first.id)
            viewModel.onSetClick(second.id)

            viewModel.onCopyClick()
            viewModel.onCopyClick()
            gate.complete(Unit)

            // Two sets copied once: four sets in all, not six.
            assertEquals(4, workouts.allSets.size)
            assertEquals(HistoryExit.ShowTrack, viewModel.uiState.value.exit)
        }

    @Test
    fun `copying again after the first copy finished works`() =
        runTest {
            val set = log(today.minusDays(3), 80.0, 5)
            val viewModel = viewModel()
            viewModel.onShown()
            viewModel.onSelectToggle()
            viewModel.onSetClick(set.id)
            viewModel.onCopyClick()
            assertEquals(2, workouts.allSets.size)

            viewModel.onSelectToggle()
            viewModel.onSetClick(set.id)
            viewModel.onCopyClick()

            assertEquals(3, workouts.allSets.size)
            assertNull(viewModel.uiState.value.details)
        }
}
