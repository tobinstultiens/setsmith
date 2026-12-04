package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.CompleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Reordering the sets (Track tab) and the day's exercises ("Exercises" panel) on the training screen (LOG-07). */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelReorderTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 3, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private val settings = FakeSettingsRepository(initialMarkSetsComplete = true)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, squat, row))
    private val rebuild = workouts.rebuildRecords()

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
                saveSet = SaveSetUseCase(workouts, rebuild, FakeSetAutomation()),
                updateSet = UpdateSetUseCase(workouts, rebuild),
                deleteSet = DeleteSetUseCase(workouts, rebuild),
                reorderSets = ReorderSetsUseCase(workouts, rebuild),
                supersets = FakeSupersetRepository(workouts),
                completeSet = CompleteSetUseCase(workouts, FakeSetAutomation()),
                restTimerTools = restTimerTools(),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        exercise: Exercise,
        weightKg: Double,
        comment: String = "",
        completed: Boolean = false,
    ): WorkoutSet {
        val added =
            workouts.addSet(
                WorkoutSet(
                    exerciseId = exercise.id,
                    date = today,
                    weightKg = weightKg,
                    reps = 5,
                    comment = comment,
                    isCompleted = completed,
                ),
            )
        rebuild(exercise.id)
        return added
    }

    private suspend fun storedIds(exercise: Exercise = bench) =
        workouts.observeSetsOn(today, exercise.id).first().map { it.id }

    private suspend fun dayOrder() = WorkoutOrder.exerciseIds(workouts.observeSetsOn(today).first())

    @Test
    fun `reorder mode is offered from two sets on, and is kept across a restored process`() =
        runTest {
            log(bench, 60.0)
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState = savedState)

            viewModel.onReorderSetsClick()
            assertFalse("one set has nothing to reorder", viewModel.uiState.value.isReorderingSets)
            log(bench, 70.0)
            assertFalse("a tap with one set is not remembered", viewModel.uiState.value.isReorderingSets)

            viewModel.onReorderSetsClick()
            assertTrue(viewModel.uiState.value.isReorderingSets)
            assertTrue(
                "restored with the same saved state",
                viewModel(savedState = savedState).uiState.value.isReorderingSets,
            )

            viewModel.onReorderSetsClick()
            assertFalse(viewModel.uiState.value.isReorderingSets)
        }

    @Test
    fun `reorder mode ends when the sets drop below two and stays off when a set is added again`() =
        runTest {
            val first = log(bench, 60.0)
            log(bench, 70.0)
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState = savedState)
            viewModel.onReorderSetsClick()
            assertTrue(viewModel.uiState.value.isReorderingSets)

            // Deleted elsewhere (the home screen), not through this screen.
            workouts.deleteSet(first.id)
            assertFalse(viewModel.uiState.value.isReorderingSets)
            assertFalse("the stored flag is cleared too", savedState.get<Boolean>("reorderingSets")!!)

            log(bench, 80.0)
            assertFalse("the handles do not come back on their own", viewModel.uiState.value.isReorderingSets)
        }

    @Test
    fun `a drop stores the new order, renumbered, and comments and ticks stay with their sets`() =
        runTest {
            val first = log(bench, 60.0, comment = "Warm-up")
            val second = log(bench, 70.0, completed = true)
            val third = log(bench, 80.0)
            val viewModel = viewModel()

            viewModel.onSetsReorder(listOf(third.id, first.id, second.id))

            assertEquals(listOf(third.id, first.id, second.id), storedIds())
            val shown = viewModel.uiState.value.sets
            assertEquals(listOf(1, 2, 3), shown.map { it.number })
            assertEquals(listOf(third.id, first.id, second.id), shown.map { it.set.id })
            assertEquals(listOf("", "Warm-up", ""), shown.map { it.set.comment })
            assertEquals(listOf(false, false, true), shown.map { it.set.isCompleted })
        }

    @Test
    fun `TalkBack moves go one place at a time and stop at the ends`() =
        runTest {
            val (a, b, c) = listOf(60.0, 70.0, 80.0).map { log(bench, it) }
            val viewModel = viewModel()

            viewModel.onSetMove(a.id, 1)
            assertEquals(listOf(b.id, a.id, c.id), storedIds())
            viewModel.onSetMove(c.id, -1)
            viewModel.onSetMove(c.id, -1)
            assertEquals(listOf(c.id, b.id, a.id), storedIds())
            viewModel.onSetMove(c.id, -1)
            viewModel.onSetMove(a.id, 1)
            assertEquals("nothing moves past an end", listOf(c.id, b.id, a.id), storedIds())
        }

    @Test
    fun `moving the later of two tied sets first hands it the trophy`() =
        runTest {
            val earlier = log(bench, 100.0)
            val later = log(bench, 100.0)
            val viewModel = viewModel()
            assertEquals(
                listOf(true, false),
                viewModel.uiState.value.sets
                    .map { it.set.isPersonalRecord },
            )

            viewModel.onSetMove(later.id, -1)

            assertEquals(
                listOf(later.id to true, earlier.id to false),
                viewModel.uiState.value.sets
                    .map { it.set.id to it.set.isPersonalRecord },
            )
        }

    @Test
    fun `the exercises panel reorders the day and keeps the open exercise without sets out of the order`() =
        runTest {
            log(squat, 100.0)
            log(bench, 80.0)
            log(row, 60.0)
            val viewModel = viewModel(bench)

            viewModel.onExercisesReorder(listOf(row.id, squat.id, bench.id))
            assertEquals(listOf(row.id, squat.id, bench.id), dayOrder())
            assertEquals(
                listOf(row.id, squat.id, bench.id),
                viewModel.uiState.value.dayExercises
                    .map { it.exerciseId },
            )

            viewModel.onExerciseMove(bench.id, -1)
            viewModel.onExerciseMove(bench.id, -1)
            assertEquals(listOf(bench.id, row.id, squat.id), dayOrder())

            workouts.observeSetsOn(today, row.id).first().forEach { workouts.deleteSet(it.id) }
            val opened = viewModel(row)
            val listed = opened.uiState.value.dayExercises
            assertEquals(listOf(bench.id, squat.id, row.id), listed.map { it.exerciseId })
            assertEquals(listOf(true, true, false), listed.map { it.canMove })
        }

    @Test
    fun `quick moves one after the other all count`() =
        runTest {
            val sets = (1..5).map { log(bench, 50.0 + it) }
            val viewModel = viewModel()

            // The last set to the top, one place per move, as fast as TalkBack can send them.
            repeat(4) { viewModel.onSetMove(sets.last().id, -1) }

            assertEquals(listOf(sets.last().id) + sets.dropLast(1).map { it.id }, storedIds())
        }
}
