package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.SuggestionReason
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightSuggestion
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * "Suggest the next weight" on the training screen (EFF-05): the suggestion for the set the form stands on (the next
 * planned set, or a planned or done set tapped by hand) with a planned range, and none in the drop state, for a set
 * without a range, for a type without weight or with the setting off; the chip's tap only changes the form's weight,
 * the chip goes while the weights are equal and comes back when the weight changes; rotation; pounds and the
 * exercise's own step; and the planned sets keep the weights "Log all" gave them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelSuggestionTest {
    private val today = LocalDate.of(2026, 12, 7)
    private val lastTime = today.minusDays(2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val pushUps = Exercise(id = 2, name = "Push Up", categoryId = 1, type = ExerciseType.REPS)
    private val range = SetPlan(range = RepRange.of(8, 12))

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private var exercises = FakeExerciseRepository(listOf(bench, pushUps))
    private val supersets = FakeSupersetRepository(workouts)
    private val automation = FakeSetAutomation()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        exercise: Exercise = bench,
    ): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(exercise.id, today.toString()),
                savedState = savedState,
                settings = settings,
                workouts = workouts,
                exercises = exercises,
                getInitialValues = GetInitialSetValuesUseCase(workouts),
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), automation),
                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
                supersets = supersets,
                completeSet = completeSetUseCase(workouts, automation, exercises),
                restTimerTools = restTimerTools(),
                addDrop = AddDropUseCase(workouts, settings, automation),
                markDone = MarkPlannedSetDoneUseCase(workouts, settings, automation),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, automation),
                history = FakeExerciseHistoryRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    /** The last workout: one done set of [kg] for each of [reps], on [lastTime]. */
    private suspend fun lastWorkout(
        vararg reps: Int,
        kg: Double = 60.0,
        exercise: Exercise = bench,
    ) = reps.forEach {
        workouts.addSet(
            WorkoutSet(exerciseId = exercise.id, date = lastTime, weightKg = kg, reps = it),
        )
    }

    /** Today's sets as "Log all" leaves them: [count] planned sets of 60 kg for 8, planned [plan]. */
    private suspend fun plannedToday(
        count: Int = 3,
        plan: SetPlan = range,
        exercise: Exercise = bench,
    ) = (1..count).map {
        workouts.addSet(
            WorkoutSet(
                exerciseId = exercise.id,
                date = today,
                weightKg = 60.0,
                reps = 8,
                isPlanned = true,
                plan = plan,
            ),
        )
    }

    private suspend fun stored() = workouts.observeSetsOn(today, bench.id).first()

    private val TrainingViewModel.suggestion get() = uiState.value.suggestion

    @Test
    fun `every set reached the top last time gives one step up, and the planned weights stay as logged`() =
        runTest {
            lastWorkout(12, 12, 13)
            plannedToday()

            val viewModel = viewModel()

            assertEquals(WeightSuggestion(62.5, SuggestionReason.TOP_REACHED, 12), viewModel.suggestion)
            assertEquals("the form keeps the planned weight", 60.0, viewModel.uiState.value.weight, 0.0)
            assertEquals(listOf(60.0, 60.0, 60.0), stored().map { it.weightKg })
            assertTrue(stored().all { it.isPlanned })
        }

    @Test
    fun `a set that stayed below the bottom last time gives one step down`() =
        runTest {
            lastWorkout(10, 7, 9)
            plannedToday()

            assertEquals(WeightSuggestion(57.5, SuggestionReason.BELOW_BOTTOM, 8), viewModel().suggestion)
        }

    @Test
    fun `neither gives no suggestion`() =
        runTest {
            lastWorkout(12, 10, 8)
            plannedToday()

            assertNull(viewModel().suggestion)
        }

    @Test
    fun `no earlier workout, or one without set n, gives no suggestion`() =
        runTest {
            plannedToday()
            assertNull("no earlier workout", viewModel().suggestion)

            lastWorkout(12)
            val viewModel = viewModel()
            assertNotNull("set 1 has a set 1 last time", viewModel.suggestion)
            viewModel.onSetClick(stored()[2].id)
            assertNull("set 3 has none", viewModel.suggestion)
        }

    @Test
    fun `the most recent workout is the latest earlier day with done sets, not one with planned sets only`() =
        runTest {
            lastWorkout(12, 12, 12)
            workouts.addSet(
                WorkoutSet(
                    exerciseId = bench.id,
                    date = today.minusDays(1),
                    weightKg = 60.0,
                    reps = 0,
                    isPlanned = true,
                    plan = range,
                ),
            )
            plannedToday()

            assertEquals(62.5, viewModel().suggestion?.weight)
        }

    @Test
    fun `tapping the chip only puts the weight in the form, and the chip goes until the weight changes`() =
        runTest {
            lastWorkout(12, 12, 12)
            plannedToday()
            val viewModel = viewModel()

            viewModel.onWeightChange(viewModel.suggestion!!.weight)

            assertEquals(62.5, viewModel.uiState.value.weight, 0.0)
            assertNull("the weights are equal", viewModel.suggestion)
            assertEquals("nothing is stored", listOf(60.0, 60.0, 60.0), stored().map { it.weightKg })
            assertTrue(stored().all { it.isPlanned })

            viewModel.onWeightChange(65.0)
            assertEquals("back once the weight differs", 62.5, viewModel.suggestion?.weight)

            viewModel.onWeightChange(62.5)
            viewModel.onSaveClick()
            assertEquals("Save stores the suggested weight", 62.5, stored()[0].weightKg!!, 0.0)
        }

    @Test
    fun `the chip follows the form to the next planned set, and to a planned or done set tapped by hand`() =
        runTest {
            workouts.addSet(WorkoutSet(exerciseId = bench.id, date = lastTime, weightKg = 60.0, reps = 12))
            workouts.addSet(WorkoutSet(exerciseId = bench.id, date = lastTime, weightKg = 62.5, reps = 12))
            workouts.addSet(WorkoutSet(exerciseId = bench.id, date = lastTime, weightKg = 65.0, reps = 12))
            val (first, _, third) = plannedToday()
            val viewModel = viewModel()
            viewModel.onSaveClick()

            assertEquals("set 2 from set 2 of last time", 65.0, viewModel.suggestion?.weight)

            viewModel.onSetClick(third.id)
            assertEquals("planned set 3 tapped", 67.5, viewModel.suggestion?.weight)

            viewModel.onSetClick(third.id)
            viewModel.onSetClick(first.id)
            assertEquals("done set 1 tapped, it keeps its plan", 62.5, viewModel.suggestion?.weight)
        }

    @Test
    fun `no chip in the drop state`() =
        runTest {
            lastWorkout(12, 12, 12)
            plannedToday()
            val viewModel = viewModel()
            viewModel.onSaveClick()
            assertNotNull(viewModel.suggestion)

            viewModel.onDropClick()
            viewModel.onDropStepSelect(50)

            assertNotNull(viewModel.uiState.value.drop.active)
            assertNull(viewModel.suggestion)

            viewModel.onNotADropClick()
            assertNotNull("back with the form", viewModel.suggestion)
        }

    @Test
    fun `no chip for a set without a planned range`() =
        runTest {
            lastWorkout(12, 12, 12)
            plannedToday(plan = SetPlan.None)

            assertNull(viewModel().suggestion)
        }

    @Test
    fun `no chip when no planned set is left and none is selected`() =
        runTest {
            lastWorkout(12, 12, 12)
            plannedToday(count = 1)
            val viewModel = viewModel()

            viewModel.onSaveClick()

            assertNull(viewModel.uiState.value.standingSetId)
            assertNull(viewModel.suggestion)
        }

    @Test
    fun `no chip for a type that logs no weight`() =
        runTest {
            lastWorkout(12, 12, 12, kg = 0.0, exercise = pushUps)
            plannedToday(exercise = pushUps)

            assertNull(viewModel(exercise = pushUps).suggestion)
        }

    @Test
    fun `the setting off hides the chip, and on shows it again`() =
        runTest {
            lastWorkout(12, 12, 12)
            plannedToday()
            settings.setSuggestNextWeight(false)
            val viewModel = viewModel()

            assertNull(viewModel.suggestion)

            settings.setSuggestNextWeight(true)
            assertEquals(62.5, viewModel.suggestion?.weight)
        }

    @Test
    fun `the chip and a tapped weight survive rotation`() =
        runTest {
            lastWorkout(12, 12, 12)
            plannedToday()
            val savedState = SavedStateHandle()
            viewModel(savedState)

            val restored = viewModel(savedState)
            assertEquals(62.5, restored.suggestion?.weight)

            restored.onWeightChange(62.5)
            val again = viewModel(savedState)
            assertEquals(62.5, again.uiState.value.weight, 0.0)
            assertNull(again.suggestion)
        }

    @Test
    fun `in pounds the suggestion is worked out and shown in pounds with the pound step`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            lastWorkout(12, 12, 12, kg = UnitConverter.toStoredKilograms(135.0, UnitSystem.IMPERIAL))
            plannedToday()

            assertEquals(140.0, viewModel().suggestion?.weight)
        }

    @Test
    fun `the exercise's own weight step is used`() =
        runTest {
            exercises = FakeExerciseRepository(listOf(bench.copy(weightIncrementKg = 1.25), pushUps))
            lastWorkout(12, 12, 12)
            plannedToday()

            assertEquals(61.25, viewModel().suggestion?.weight)
        }
}
