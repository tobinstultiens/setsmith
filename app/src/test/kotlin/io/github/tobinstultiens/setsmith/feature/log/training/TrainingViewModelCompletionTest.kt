package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Ticking sets off (LOG-09) on the training screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelCompletionTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 3, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private val settings = FakeSettingsRepository(initialMarkSetsComplete = true)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, squat, row))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exercise: Exercise = bench,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(exercise.id, today.toString()),
                savedState = savedState,
                settings = settings,
                workouts = workouts,
                exercises = exercises,
                getInitialValues = GetInitialSetValuesUseCase(workouts),
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
                supersets = FakeSupersetRepository(workouts),
                completeSet = completeSetUseCase(workouts, FakeSetAutomation()),
                restTimerTools = restTimerTools(),
                addDrop = AddDropUseCase(workouts, settings, FakeSetAutomation()),
                markDone = MarkPlannedSetDoneUseCase(workouts, settings, FakeSetAutomation()),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
                history = FakeExerciseHistoryRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        exercise: Exercise,
        count: Int,
        weightKg: Double = 80.0,
    ): List<WorkoutSet> =
        (1..count).map {
            workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = today, weightKg = weightKg, reps = it))
        }

    private suspend fun stored(exercise: Exercise) = workouts.observeSetsOn(today, exercise.id).first()

    @Test
    fun `with the setting off there is no checkbox state, no progress and a tick does nothing`() =
        runTest {
            settings.setMarkSetsComplete(false)
            val sets = log(bench, 2)
            val viewModel = viewModel()

            assertFalse(viewModel.uiState.value.markSetsComplete)
            viewModel.onSetCompletedChange(sets[0].id, true)

            assertEquals(listOf(false, false), stored(bench).map { it.isCompleted })
        }

    @Test
    fun `ticking and unticking stores the flag and leaves the set alone`() =
        runTest {
            // 82.7 kg has no exact binary form: any conversion on the way would change the stored bits.
            val sets = log(bench, 2, weightKg = 82.7)
            workouts.updateSetComment(sets[0].id, "heavy")
            val before = stored(bench)
            val viewModel = viewModel()
            assertTrue(viewModel.uiState.value.markSetsComplete)

            viewModel.onSetCompletedChange(sets[0].id, true)

            val ticked = stored(bench)
            assertEquals(listOf(true, false), ticked.map { it.isCompleted })
            assertEquals(before[0].copy(isCompleted = true), ticked[0])
            assertEquals(before[0].weightKg.toRawBits(), ticked[0].weightKg.toRawBits())
            assertEquals(
                listOf(true, false),
                viewModel.uiState.value.sets
                    .map { it.set.isCompleted },
            )
            assertNull(viewModel.uiState.value.selectedSetId)

            viewModel.onSetCompletedChange(sets[0].id, false)

            assertEquals(before, stored(bench))
        }

    @Test
    fun `a new set starts unticked and updating its values keeps the tick`() =
        runTest {
            val sets = log(bench, 1)
            val viewModel = viewModel()
            viewModel.onSetCompletedChange(sets[0].id, true)

            viewModel.onSaveClick()
            assertEquals(listOf(true, false), stored(bench).map { it.isCompleted })

            viewModel.onSetClick(sets[0].id)
            viewModel.onRepsChange(9.0)
            viewModel.onUpdateClick()

            assertEquals(listOf(true, false), stored(bench).map { it.isCompleted })
            assertEquals(9, stored(bench)[0].reps)
        }

    @Test
    fun `ticking does not select the set when auto-select is off`() =
        runTest {
            val sets = log(bench, 3)
            val viewModel = viewModel()

            viewModel.onSetCompletedChange(sets[0].id, true)

            assertNull(viewModel.uiState.value.selectedSetId)
        }

    @Test
    fun `with auto-select a tick selects the next incomplete set and loads its values`() =
        runTest {
            settings.setAutoSelectNextSet(true)
            val sets = log(bench, 4)
            val viewModel = viewModel()
            viewModel.onSetCompletedChange(sets[0].id, true)
            assertEquals(sets[1].id, viewModel.uiState.value.selectedSetId)
            assertEquals(2, viewModel.uiState.value.reps)

            // The third set is ticked first; ticking the second then skips it and selects the fourth.
            viewModel.onSetCompletedChange(sets[2].id, true)
            viewModel.onSetCompletedChange(sets[1].id, true)
            assertEquals(sets[3].id, viewModel.uiState.value.selectedSetId)
            assertEquals(4, viewModel.uiState.value.reps)

            // With none after it, the first incomplete set is selected.
            viewModel.onSetCompletedChange(sets[0].id, false)
            viewModel.onSetCompletedChange(sets[3].id, true)
            assertEquals(sets[0].id, viewModel.uiState.value.selectedSetId)
        }

    @Test
    fun `unticking selects nothing even with auto-select`() =
        runTest {
            settings.setAutoSelectNextSet(true)
            val sets = log(bench, 3)
            val viewModel = viewModel()
            viewModel.onSetCompletedChange(sets[0].id, true)
            viewModel.onSetClick(sets[2].id)
            viewModel.onSetClick(sets[2].id)
            assertNull(viewModel.uiState.value.selectedSetId)

            viewModel.onSetCompletedChange(sets[0].id, false)

            assertNull(viewModel.uiState.value.selectedSetId)
        }

    @Test
    fun `turning the setting off hides the state and on again shows the same ticks`() =
        runTest {
            val sets = log(bench, 3)
            val viewModel = viewModel()
            viewModel.onSetCompletedChange(sets[0].id, true)
            viewModel.onSetCompletedChange(sets[2].id, true)

            settings.setMarkSetsComplete(false)
            assertFalse(viewModel.uiState.value.markSetsComplete)
            assertEquals(listOf(true, false, true), stored(bench).map { it.isCompleted })

            settings.setMarkSetsComplete(true)
            assertTrue(viewModel.uiState.value.markSetsComplete)
            assertEquals(
                listOf(true, false, true),
                viewModel.uiState.value.sets
                    .map { it.set.isCompleted },
            )
        }

    @Test
    fun `the exercise list shows the day in workout order with progress and marks the current one`() =
        runTest {
            val benchSets = log(bench, 3)
            log(squat, 2)
            val viewModel = viewModel(squat)
            viewModel.onSetCompletedChange(stored(squat)[0].id, true)
            workouts.updateSetCompleted(benchSets[0].id, true)
            workouts.updateSetCompleted(benchSets[1].id, true)

            assertEquals(
                listOf(
                    DayExerciseUi(1, "Bench Press", CompletionProgress(2, 3), isCurrent = false),
                    DayExerciseUi(2, "Squat", CompletionProgress(1, 2), isCurrent = true),
                ),
                viewModel.uiState.value.dayExercises,
            )
        }

    @Test
    fun `an exercise without sets yet is listed last as the current one and cannot be moved`() =
        runTest {
            log(bench, 1)

            val viewModel = viewModel(squat)

            assertEquals(
                listOf(
                    DayExerciseUi(1, "Bench Press", CompletionProgress(0, 1), isCurrent = false),
                    // Not part of the day's order before its first set, so it has no handle and no moves (LOG-07).
                    DayExerciseUi(2, "Squat", CompletionProgress(0, 0), isCurrent = true, canMove = false),
                ),
                viewModel.uiState.value.dayExercises,
            )
        }

    @Test
    fun `ticking the last set asks about the next exercise with incomplete sets`() =
        runTest {
            val benchSets = log(bench, 2)
            log(squat, 1)
            log(row, 1)
            workouts.updateSetCompleted(stored(squat)[0].id, true)
            val viewModel = viewModel()

            viewModel.onSetCompletedChange(benchSets[0].id, true)
            assertNull(viewModel.uiState.value.nextExerciseQuestion)

            viewModel.onSetCompletedChange(benchSets[1].id, true)

            assertEquals(NextExerciseQuestionUi(3, "Row"), viewModel.uiState.value.nextExerciseQuestion)
        }

    @Test
    fun `the question wraps around to an earlier exercise`() =
        runTest {
            log(bench, 1)
            val squatSets = log(squat, 1)
            workouts.updateSetCompleted(stored(squat).single().id, false)
            val viewModel = viewModel(squat)

            viewModel.onSetCompletedChange(squatSets[0].id, true)

            assertEquals(NextExerciseQuestionUi(1, "Bench Press"), viewModel.uiState.value.nextExerciseQuestion)
        }

    @Test
    fun `no question when no other exercise has incomplete sets`() =
        runTest {
            val benchSets = log(bench, 1)
            val squatSets = log(squat, 1)
            workouts.updateSetCompleted(squatSets[0].id, true)
            val viewModel = viewModel()

            viewModel.onSetCompletedChange(benchSets[0].id, true)

            assertNull(viewModel.uiState.value.nextExerciseQuestion)
        }

    @Test
    fun `no question for a single exercise`() =
        runTest {
            val sets = log(bench, 1)
            val viewModel = viewModel()

            viewModel.onSetCompletedChange(sets[0].id, true)

            assertNull(viewModel.uiState.value.nextExerciseQuestion)
        }

    @Test
    fun `answering closes the question and it is not asked again for the same completion`() =
        runTest {
            val benchSets = log(bench, 1)
            log(squat, 1)
            val viewModel = viewModel()
            viewModel.onSetCompletedChange(benchSets[0].id, true)
            assertEquals(
                2L,
                viewModel.uiState.value.nextExerciseQuestion
                    ?.exerciseId,
            )

            viewModel.onNextExerciseAnswered()
            assertNull(viewModel.uiState.value.nextExerciseQuestion)

            // Other changes to the day do not bring it back.
            workouts.updateSetCompleted(stored(squat)[0].id, true)
            workouts.updateSetCompleted(stored(squat)[0].id, false)
            viewModel.onSetClick(benchSets[0].id)
            assertNull(viewModel.uiState.value.nextExerciseQuestion)

            // Unticking and ticking again is a new completion.
            viewModel.onSetCompletedChange(benchSets[0].id, false)
            assertNull(viewModel.uiState.value.nextExerciseQuestion)
            viewModel.onSetCompletedChange(benchSets[0].id, true)
            assertEquals(
                2L,
                viewModel.uiState.value.nextExerciseQuestion
                    ?.exerciseId,
            )
        }

    @Test
    fun `the open question is restored from the saved state`() =
        runTest {
            val benchSets = log(bench, 1)
            log(squat, 1)
            val savedState = SavedStateHandle()
            viewModel(savedState = savedState).onSetCompletedChange(benchSets[0].id, true)

            val restored = viewModel(savedState = savedState)

            assertEquals(NextExerciseQuestionUi(2, "Squat"), restored.uiState.value.nextExerciseQuestion)
            restored.onNextExerciseAnswered()
            assertNull(viewModel(savedState = savedState).uiState.value.nextExerciseQuestion)
        }

    @Test
    fun `a question about an exercise that has no sets left any more is not shown`() =
        runTest {
            val benchSets = log(bench, 1)
            val squatSets = log(squat, 1)
            val viewModel = viewModel()
            viewModel.onSetCompletedChange(benchSets[0].id, true)
            assertEquals(
                2L,
                viewModel.uiState.value.nextExerciseQuestion
                    ?.exerciseId,
            )

            workouts.deleteSet(squatSets[0].id)

            assertNull(viewModel.uiState.value.nextExerciseQuestion)
        }

    @Test
    fun `the record notice and the next exercise question are both kept when saving and ticking come together`() =
        runTest {
            log(squat, 1)
            val viewModel = viewModel()
            viewModel.onWeightChange(100.0)
            viewModel.onRepsChange(5.0)
            viewModel.onSaveClick()
            val saved = stored(bench).single()

            viewModel.onSetCompletedChange(saved.id, true)

            val state = viewModel.uiState.value
            assertTrue(state.recordNotice)
            assertEquals(NextExerciseQuestionUi(2, "Squat"), state.nextExerciseQuestion)
            assertTrue(
                state.sets
                    .single()
                    .set.isPersonalRecord,
            )

            // Showing the notice clears only the notice; the question stays open until it is answered.
            viewModel.onRecordNoticeShown()
            assertFalse(viewModel.uiState.value.recordNotice)
            assertEquals(NextExerciseQuestionUi(2, "Squat"), viewModel.uiState.value.nextExerciseQuestion)
        }

    @Test
    fun `an unticked set counts for records like any other`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onWeightChange(100.0)
            viewModel.onRepsChange(5.0)
            viewModel.onSaveClick()

            val set =
                viewModel.uiState.value.sets
                    .single()
            assertFalse(set.set.isCompleted)
            assertTrue(set.set.isPersonalRecord)
        }

    @Test
    fun `keep screen on follows the setting, off until it is turned on`() =
        runTest {
            val viewModel = viewModel()
            assertFalse(viewModel.uiState.value.keepScreenOn)

            settings.setKeepScreenOn(true)
            assertTrue(viewModel.uiState.value.keepScreenOn)

            settings.setKeepScreenOn(false)
            assertFalse(viewModel.uiState.value.keepScreenOn)
        }
}
