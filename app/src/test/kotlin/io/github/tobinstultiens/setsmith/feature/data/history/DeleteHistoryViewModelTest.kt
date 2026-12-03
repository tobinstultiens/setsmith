package io.github.tobinstultiens.setsmith.feature.data.history

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupAttempt
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryRangeProblem
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeAutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteWorkoutHistoryUseCase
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
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DeleteHistoryViewModelTest {
    private val mon = LocalDate.of(2026, 11, 30)
    private val tue = mon.plusDays(1)
    private val wed = mon.plusDays(2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = mon, weightKg = 100.0, reps = 5, comment = "paused"),
                    WorkoutSet(id = 2, exerciseId = 1, date = tue, weightKg = 90.0, reps = 5),
                    WorkoutSet(id = 3, exerciseId = 2, date = tue, weightKg = 140.0, reps = 5),
                ),
            initialComments = listOf(WorkoutComment(mon, "short"), WorkoutComment(wed, "rest")),
        )
    private val deletions = FakeHistoryDeletionRepository(workouts)
    private val exercises = FakeExerciseRepository(listOf(bench, squat))
    private val backups = FakeAutomaticBackupStateRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(handle: SavedStateHandle = SavedStateHandle()): DeleteHistoryViewModel {
        val viewModel =
            DeleteHistoryViewModel(handle, deletions, exercises, backups, DeleteWorkoutHistoryUseCase(deletions))
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private val DeleteHistoryViewModel.state get() = uiState.value

    @Test
    fun `starts with no choice and offers no delete`() =
        runTest {
            val state = viewModel().state

            assertNull(state.choice)
            assertNull(state.scope)
            assertNull(state.counts)
            assertFalse(state.canDelete)
            assertEquals(AutomaticBackupInfo(isOn = false, lastSuccessAt = null), state.automaticBackup)
        }

    @Test
    fun `all history shows its counts, and the first tap only opens the confirmation`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onChoiceSelected(HistoryChoice.ALL)
            val counts = HistoryCounts(sets = 3, setsWithComments = 1, emptiedDays = 2, workoutComments = 2)
            assertEquals(counts, viewModel.state.counts)
            assertTrue(viewModel.state.canDelete)

            viewModel.onDeleteClick()

            assertEquals(HistoryConfirmation(HistoryScope.All, counts), viewModel.state.confirmation)
            assertTrue(viewModel.state.confirmation!!.needsTypedWord)
            assertEquals(3, workouts.allSets.size)
            assertTrue(deletions.requests.isEmpty())
        }

    @Test
    fun `all history is deleted only once the word is typed`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onChoiceSelected(HistoryChoice.ALL)
            viewModel.onDeleteClick()

            viewModel.onConfirmDelete("DELETE")
            viewModel.onTypedWordChange("DELET")
            viewModel.onConfirmDelete("DELETE")
            assertEquals(3, workouts.allSets.size)
            assertTrue(deletions.requests.isEmpty())

            viewModel.onTypedWordChange("delete")
            viewModel.onConfirmDelete("DELETE")

            assertTrue(workouts.allSets.isEmpty())
            assertTrue(workouts.allComments.isEmpty())
            val state = viewModel.state
            assertNull(state.confirmation)
            assertEquals("", state.typedWord)
            assertEquals(DeleteHistoryResult.Deleted(HistoryCounts(3, 1, 2, 2)), state.result)
            // What is left to delete now is nothing, and no delete is offered.
            assertEquals(HistoryCounts.None, state.counts)
            assertFalse(state.canDelete)
        }

    @Test
    fun `a range needs both days in order and deletes with the confirmation alone`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onChoiceSelected(HistoryChoice.RANGE)
            assertEquals(HistoryRangeProblem.MISSING_START, viewModel.state.rangeProblem)
            viewModel.onRangeStartPicked(wed)
            viewModel.onRangeEndPicked(tue)
            assertEquals(HistoryRangeProblem.END_BEFORE_START, viewModel.state.rangeProblem)
            assertNull(viewModel.state.scope)
            viewModel.onDeleteClick()
            assertNull(viewModel.state.confirmation)

            viewModel.onRangeStartPicked(tue)
            viewModel.onRangeEndPicked(wed)
            assertNull(viewModel.state.rangeProblem)
            val counts = HistoryCounts(sets = 2, setsWithComments = 0, emptiedDays = 1, workoutComments = 1)
            assertEquals(counts, viewModel.state.counts)
            viewModel.onDeleteClick()
            assertFalse(viewModel.state.confirmation!!.needsTypedWord)

            viewModel.onConfirmDelete("ignored")

            assertEquals(listOf(1L), workouts.allSets.map { it.id })
            assertEquals(listOf(mon), workouts.allComments.map { it.date })
            assertEquals(DeleteHistoryResult.Deleted(counts), viewModel.state.result)
        }

    @Test
    fun `one exercise deletes only its sets and keeps the workout comments`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onExercisePicked(bench.id)
            assertEquals(HistoryChoice.EXERCISE, viewModel.state.choice)
            assertEquals("Bench Press", viewModel.state.exerciseName)
            assertEquals(
                HistoryCounts(sets = 2, setsWithComments = 1, emptiedDays = 1, workoutComments = 0),
                viewModel.state.counts,
            )

            viewModel.onDeleteClick()
            viewModel.onConfirmDelete("")

            assertEquals(listOf(3L), workouts.allSets.map { it.id })
            assertEquals(2, workouts.allComments.size)
        }

    @Test
    fun `a choice that deletes nothing says so and offers no delete`() =
        runTest {
            exercises.addExercise(Exercise(name = "Plank", categoryId = 1, type = ExerciseType.TIME))
            val viewModel = viewModel()
            viewModel.onExercisePicked(3)

            assertEquals(HistoryCounts.None, viewModel.state.counts)
            assertFalse(viewModel.state.canDelete)
            viewModel.onDeleteClick()
            assertNull(viewModel.state.confirmation)
        }

    @Test
    fun `counts that changed after the confirmation delete nothing and show the new numbers`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onExercisePicked(bench.id)
            viewModel.onDeleteClick()
            val shown = viewModel.state.confirmation!!.counts
            deletions.beforeDelete =
                { workouts.addSet(WorkoutSet(exerciseId = 1, date = wed, weightKg = 95.0, reps = 5)) }

            viewModel.onConfirmDelete("")

            assertEquals(4, workouts.allSets.size)
            val state = viewModel.state
            assertEquals(DeleteHistoryResult.Changed, state.result)
            assertNull(state.confirmation)
            assertEquals(shown.copy(sets = 3, emptiedDays = 2), state.counts)
            assertTrue(state.canDelete)
        }

    @Test
    fun `cancelling the confirmation deletes nothing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onChoiceSelected(HistoryChoice.ALL)
            viewModel.onDeleteClick()
            viewModel.onTypedWordChange("DELETE")

            viewModel.onDismissConfirmation()

            assertNull(viewModel.state.confirmation)
            assertEquals("", viewModel.state.typedWord)
            assertEquals(3, workouts.allSets.size)
        }

    @Test
    fun `the choice, the range, the open confirmation with its numbers and the typed word survive a restore`() =
        runTest {
            val handle = SavedStateHandle()
            val first = viewModel(handle)
            first.onRangeStartPicked(mon)
            first.onRangeEndPicked(tue)
            first.onExercisePicked(bench.id)
            first.onChoiceSelected(HistoryChoice.ALL)
            first.onDeleteClick()
            first.onTypedWordChange("DEL")
            val before = first.state

            // A new ViewModel on the same saved state, as after the process was killed and the app restored.
            val restored = viewModel(SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) }))

            assertEquals(before, restored.state)
            assertEquals(HistoryChoice.ALL, restored.state.choice)
            assertEquals(mon, restored.state.rangeStart)
            assertEquals(tue, restored.state.rangeEnd)
            assertEquals(bench.id, restored.state.exerciseId)
            assertEquals(HistoryConfirmation(HistoryScope.All, HistoryCounts(3, 1, 2, 2)), restored.state.confirmation)
            assertEquals("DEL", restored.state.typedWord)
        }

    @Test
    fun `a restored confirmation deletes with the numbers it showed, not the numbers of now`() =
        runTest {
            val handle = SavedStateHandle()
            val first = viewModel(handle)
            first.onChoiceSelected(HistoryChoice.RANGE)
            first.onRangeStartPicked(mon)
            first.onRangeEndPicked(tue)
            first.onDeleteClick()
            workouts.addSet(WorkoutSet(exerciseId = 2, date = mon, weightKg = 120.0, reps = 5))

            val restored = viewModel(SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) }))
            assertEquals(
                3,
                restored.state.confirmation!!
                    .counts.sets,
            )
            assertEquals(4, restored.state.counts!!.sets)
            restored.onConfirmDelete("")

            assertEquals(DeleteHistoryResult.Changed, restored.state.result)
            assertEquals(4, workouts.allSets.size)
        }

    @Test
    fun `the result survives a restore and a new choice clears it`() =
        runTest {
            val handle = SavedStateHandle()
            val first = viewModel(handle)
            first.onExercisePicked(squat.id)
            first.onDeleteClick()
            first.onConfirmDelete("")
            val result = DeleteHistoryResult.Deleted(HistoryCounts(1, 0, 0, 0))
            assertEquals(result, first.state.result)

            val restored = viewModel(SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) }))
            assertEquals(result, restored.state.result)
            restored.onChoiceSelected(HistoryChoice.ALL)
            assertNull(restored.state.result)
        }

    @Test
    fun `shows when the last automatic backup was made`() =
        runTest {
            val folder = BackupFolder("content://tree/backups", "Backups")
            backups.setFolder(folder)
            val viewModel = viewModel()
            assertEquals(AutomaticBackupInfo(isOn = true, lastSuccessAt = null), viewModel.state.automaticBackup)

            val at = Instant.parse("2026-12-01T19:45:00Z")
            backups.recordAttempt(folder.uri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))

            assertEquals(AutomaticBackupInfo(isOn = true, lastSuccessAt = at), viewModel.state.automaticBackup)
        }

    @Test
    fun `an exercise that no longer exists cannot be deleted`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onExercisePicked(42)

            assertNull(viewModel.state.exerciseName)
            assertNull(viewModel.state.scope)
            assertFalse(viewModel.state.canDelete)
        }
}
