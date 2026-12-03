package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseReplacement
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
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

/** Selection mode on the home screen (LOG-07): select, reorder, replace and delete exercises of the day. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelSelectionTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val yesterday = today.minusDays(1)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 3, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 4, name = "Run", categoryId = 1, type = ExerciseType.DISTANCE_AND_TIME)

    private val clock = MutableClock("2026-12-02T12:00:00Z")
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, squat, row, run))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): HomeViewModel {
        val viewModel =
            HomeViewModel(
                savedState,
                CurrentDate(clock),
                FakeSettingsRepository(),
                workouts,
                exercises,
                FakeCategoryRepository(listOf(Category(id = 1, name = "All", color = 0))),
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        exercise: Exercise,
        weightKg: Double = 80.0,
        date: LocalDate = today,
        comment: String = "",
        completed: Boolean = false,
    ) = workouts.addSet(
        WorkoutSet(
            exerciseId = exercise.id,
            date = date,
            weightKg = weightKg,
            reps = 5,
            distanceMetres = if (exercise == run) 5000.0 else 0.0,
            comment = comment,
            isCompleted = completed,
        ),
    )

    private suspend fun logDay() {
        log(squat, 100.0, comment = "Belt")
        log(bench, 80.0)
        log(squat, 105.0, completed = true)
        log(row, 60.0)
        log(bench, 82.5, date = yesterday)
    }

    private fun HomeViewModel.shownOrder() = uiState.value.exercises.map { it.exerciseId }

    private fun HomeViewModel.selected() = uiState.value.selection?.exerciseIds

    @Test
    fun `a long press starts selection mode, taps select more or deselect, and the last one ends it`() =
        runTest {
            logDay()
            val viewModel = viewModel()
            assertFalse(viewModel.uiState.value.isSelecting)

            viewModel.onExerciseLongClick(bench.id)
            assertEquals(listOf(bench.id), viewModel.selected())
            viewModel.onExerciseSelectionToggle(row.id)
            assertEquals(listOf(bench.id, row.id), viewModel.selected())
            assertEquals(
                listOf(false, true, true),
                viewModel.uiState.value.exercises
                    .map { it.isSelected },
            )
            assertFalse(
                viewModel.uiState.value.selection!!
                    .canReplace,
            )

            viewModel.onExerciseSelectionToggle(bench.id)
            assertTrue(
                viewModel.uiState.value.selection!!
                    .canReplace,
            )
            viewModel.onExerciseSelectionToggle(row.id)
            assertNull(viewModel.uiState.value.selection)
        }

    @Test
    fun `closing or changing the day ends selection mode and changes nothing`() =
        runTest {
            logDay()
            val viewModel = viewModel()
            val before = workouts.allSets

            viewModel.onExerciseLongClick(bench.id)
            viewModel.onCloseSelection()
            assertNull(viewModel.uiState.value.selection)

            viewModel.onExerciseLongClick(bench.id)
            viewModel.onPreviousDay()
            assertEquals(yesterday, viewModel.uiState.value.date)
            assertNull(viewModel.uiState.value.selection)
            viewModel.onNextDay()
            assertNull("the selection does not come back with the day", viewModel.uiState.value.selection)
            assertEquals(before, workouts.allSets)
        }

    @Test
    fun `selection, the reorder list and the delete question survive a restored process`() =
        runTest {
            logDay()
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.onExerciseLongClick(squat.id)
            viewModel.onExerciseSelectionToggle(row.id)
            viewModel.onReorderClick()
            viewModel.onDeleteClick()

            val restored = viewModel(savedState).uiState.value.selection!!

            assertEquals(listOf(squat.id, row.id), restored.exerciseIds)
            assertTrue(restored.isReordering)
            assertEquals(HomeDeletionUi(WorkoutExerciseRemoval(2, 3, 1)), restored.deletion)
        }

    @Test
    fun `reorder stores the day's new order, which the home list follows, and the selection stays`() =
        runTest {
            logDay()
            val viewModel = viewModel()
            assertEquals(listOf(squat.id, bench.id, row.id), viewModel.shownOrder())
            viewModel.onExerciseLongClick(row.id)
            viewModel.onReorderClick()

            viewModel.onExercisesReorder(listOf(row.id, squat.id, bench.id))
            assertEquals(listOf(row.id, squat.id, bench.id), viewModel.shownOrder())
            viewModel.onExerciseMove(bench.id, -1)
            assertEquals(listOf(row.id, bench.id, squat.id), viewModel.shownOrder())

            viewModel.onReorderDone()
            assertFalse(
                viewModel.uiState.value.selection!!
                    .isReordering,
            )
            assertEquals(listOf(row.id), viewModel.selected())
            assertEquals("the other day keeps its order", listOf(bench.id), workoutsOn(yesterday))
        }

    @Test
    fun `the picker offered by replace is exactly what the domain rule allows for the selected exercise`() =
        runTest {
            logDay()
            log(run)
            val viewModel = viewModel()
            val all = listOf(bench, squat, row, run)

            for (selected in listOf(bench, squat, row, run)) {
                viewModel.onExerciseLongClick(selected.id)
                val offered =
                    viewModel.uiState.value.selection!!
                        .replacement!!

                assertEquals(ExerciseReplacement.candidates(selected), offered)
                assertEquals(
                    "${selected.name}: the picker's list is the domain's",
                    all.filter { ExerciseReplacement.isAllowed(selected, it) },
                    offered.apply(all),
                )
                viewModel.onCloseSelection()
            }

            viewModel.onExerciseLongClick(bench.id)
            viewModel.onExerciseSelectionToggle(row.id)
            assertNull(
                "two selected cannot be replaced",
                viewModel.uiState.value.selection!!
                    .replacement,
            )
        }

    @Test
    fun `replace moves only this day's sets to the picked exercise and ends selection mode`() =
        runTest {
            logDay()
            val viewModel = viewModel()
            viewModel.onExerciseLongClick(bench.id)
            viewModel.onReplaceStarted(bench.id)

            viewModel.onReplacementPicked(squat.id)

            assertNull(viewModel.uiState.value.selection)
            assertEquals(
                "squat keeps its place, the bench set follows its sets",
                listOf(squat.id, row.id),
                viewModel.shownOrder(),
            )
            assertEquals(
                listOf(100.0, 105.0, 80.0),
                workouts.observeSetsOn(today, squat.id).first().map { it.weightKg },
            )
            assertEquals(listOf(bench.id), workoutsOn(yesterday))
        }

    @Test
    fun `replace by an exercise of another type is refused and changes nothing`() =
        runTest {
            logDay()
            val viewModel = viewModel()
            val before = workouts.allSets
            viewModel.onExerciseLongClick(bench.id)
            viewModel.onReplaceStarted(bench.id)

            viewModel.onReplacementPicked(run.id)

            assertEquals(before, workouts.allSets)
        }

    @Test
    fun `a picked exercise without a started replace does nothing`() =
        runTest {
            logDay()
            val viewModel = viewModel()
            val before = workouts.allSets

            viewModel.onReplacementPicked(squat.id)

            assertEquals(before, workouts.allSets)
        }

    @Test
    fun `delete asks with the counts, removes only this day's sets of the selected exercises and keeps the comment`() =
        runTest {
            logDay()
            workouts.saveWorkoutComment(WorkoutComment(today, "Good day"))
            val viewModel = viewModel()
            viewModel.onExerciseLongClick(squat.id)
            viewModel.onExerciseSelectionToggle(bench.id)

            viewModel.onDeleteClick()
            assertEquals(
                HomeDeletionUi(WorkoutExerciseRemoval(exerciseCount = 2, setCount = 3, commentCount = 1)),
                viewModel.uiState.value.selection!!
                    .deletion,
            )
            viewModel.onDeleteDismiss()
            assertNull(
                viewModel.uiState.value.selection!!
                    .deletion,
            )
            assertEquals(listOf(squat.id, bench.id, row.id), viewModel.shownOrder())

            viewModel.onDeleteClick()
            viewModel.onDeleteConfirm()

            assertNull(viewModel.uiState.value.selection)
            assertEquals(listOf(row.id), viewModel.shownOrder())
            assertEquals("Good day", viewModel.uiState.value.workoutComment)
            assertEquals(listOf(bench.id), workoutsOn(yesterday))
        }

    @Test
    fun `when the day changed after the question was asked nothing is deleted and the new counts are asked`() =
        runTest {
            logDay()
            val viewModel = viewModel()
            viewModel.onExerciseLongClick(squat.id)
            viewModel.onDeleteClick()
            log(squat, 110.0, comment = "Extra")
            val before = workouts.allSets

            viewModel.onDeleteConfirm()

            assertEquals(before, workouts.allSets)
            assertEquals(
                HomeDeletionUi(WorkoutExerciseRemoval(1, 3, 2), hasChanged = true),
                viewModel.uiState.value.selection!!
                    .deletion,
            )
            viewModel.onDeleteConfirm()
            assertEquals(listOf(bench.id, row.id), viewModel.shownOrder())
        }

    @Test
    fun `an exercise that leaves the day leaves the selection`() =
        runTest {
            logDay()
            val viewModel = viewModel()
            viewModel.onExerciseLongClick(row.id)
            viewModel.onExerciseSelectionToggle(bench.id)

            workouts.observeSetsOn(today, row.id).first().forEach { workouts.deleteSet(it.id) }

            assertEquals(listOf(bench.id), viewModel.selected())
        }

    private suspend fun workoutsOn(date: LocalDate) =
        workouts
            .observeSetsOn(date)
            .first()
            .map { it.exerciseId }
            .distinct()
}
