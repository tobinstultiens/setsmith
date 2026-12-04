package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutToRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.navigation.RoutineDayKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class RoutineDayViewModelTest {
    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt(), position = 0)
    private val back = Category(id = 2, name = "Back", color = 0xFF1976D2.toInt(), position = 1)
    private val bench = Exercise(id = 10, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 11, name = "Barbell Row", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val fly = Exercise(id = 12, name = "Cable Fly", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val monday = LocalDate.of(2026, 11, 30)

    private val categories = FakeCategoryRepository(listOf(chest, back))
    private val exercises = FakeExerciseRepository(listOf(bench, row, fly))
    private val workouts =
        FakeWorkoutRepository(
            listOf(
                WorkoutSet(id = 1, exerciseId = row.id, date = monday, order = 0),
                WorkoutSet(id = 2, exerciseId = bench.id, date = monday, order = 1),
                WorkoutSet(id = 3, exerciseId = row.id, date = monday, order = 2),
            ),
        )
    private val routines = FakeRoutineRepository()
    private val routineId = runBlocking { routines.addRoutine(Routine(name = "Upper / Lower")) }
    private val upper = runBlocking { routines.addDay(routineId, "Upper")!! }
    private val lower = runBlocking { routines.addDay(routineId, "Lower")!! }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        dayId: Long = upper,
        savedState: SavedStateHandle = SavedStateHandle(),
        date: LocalDate = monday,
    ): RoutineDayViewModel {
        val viewModel =
            RoutineDayViewModel(
                RoutineDayKey(dayId, date.toString()),
                routines,
                routines,
                routines,
                exercises,
                categories,
                SaveRoutineDayUseCase(routines),
                AddWorkoutToRoutineDayUseCase(workouts, exercises, FakeSupersetRepository(workouts), routines),
                workouts,
                routines,
                savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun exerciseIdsOf(dayId: Long) = routines.observeDayExercises(dayId).first().map { it.exerciseId }

    @Test
    fun `an empty day shows no exercises and offers the routine's other days`() =
        runTest {
            val state = viewModel().uiState.value

            assertEquals("Upper", state.name)
            assertEquals(emptyList<DayExerciseRow>(), state.exercises)
            assertEquals(listOf(RoutineDayRow(lower, "Lower", 0)), state.otherDays)
        }

    @Test
    fun `picked exercises are added at the end and shown with their category`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onExercisePicked(bench.id)
            viewModel.onExercisePicked(row.id)
            viewModel.onExercisePicked(bench.id)

            val rows = viewModel.uiState.value.exercises
            assertEquals(listOf(bench.id, row.id, bench.id), rows.map { it.exerciseId })
            assertEquals(
                DayExerciseRow(rows[1].id, row.id, "Barbell Row", "Back", back.color, 0),
                rows[1],
            )
        }

    @Test
    fun `add from workout adds the day's exercises once each, in workout order, after the others`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onExercisePicked(bench.id)

            viewModel.onWorkoutPicked(monday)

            assertEquals(
                "an exercise already in the day is added again",
                listOf(bench.id, row.id, bench.id),
                exerciseIdsOf(upper),
            )
            assertEquals(2, viewModel.uiState.value.addedFromWorkout)
            viewModel.onNoticeShown()
            assertNull(viewModel.uiState.value.addedFromWorkout)
        }

    @Test
    fun `add from a day without a workout adds nothing and says so`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onWorkoutPicked(monday.plusDays(1))

            assertEquals(emptyList<Long>(), exerciseIdsOf(upper))
            assertEquals(0, viewModel.uiState.value.addedFromWorkout)
        }

    @Test
    fun `a drop stores the new order in one write, and talkback moves one place`() =
        runTest {
            routines.addExercisesToDay(upper, listOf(bench.id, row.id, fly.id))
            val viewModel = viewModel()
            val ids =
                viewModel.uiState.value.exercises
                    .map { it.id }

            viewModel.onReorder(listOf(ids[2], ids[0], ids[1]))
            assertEquals(listOf(fly.id, bench.id, row.id), exerciseIdsOf(upper))
            assertEquals(listOf(listOf(ids[2], ids[0], ids[1])), routines.reorders)

            viewModel.onMove(ids[1], -1)
            assertEquals(listOf(fly.id, row.id, bench.id), exerciseIdsOf(upper))
        }

    @Test
    fun `an exercise is moved to the end of another day of the routine`() =
        runTest {
            routines.addExercisesToDay(upper, listOf(bench.id, row.id))
            routines.addExercisesToDay(lower, listOf(fly.id))
            val viewModel = viewModel()
            val benchRow =
                viewModel.uiState.value.exercises
                    .first()
                    .id

            viewModel.onMoveClick(benchRow)
            assertEquals(benchRow, viewModel.uiState.value.movingId)
            viewModel.onMoveTo(lower)

            assertNull(viewModel.uiState.value.movingId)
            assertEquals(listOf(row.id), exerciseIdsOf(upper))
            assertEquals(listOf(fly.id, bench.id), exerciseIdsOf(lower))
            assertEquals(listOf(RoutineDayRow(lower, "Lower", 2)), viewModel.uiState.value.otherDays)
        }

    @Test
    fun `an exercise is removed from the day only`() =
        runTest {
            routines.addExercisesToDay(upper, listOf(bench.id, row.id))
            routines.addExercisesToDay(lower, listOf(bench.id))
            val viewModel = viewModel()

            viewModel.onRemove(
                viewModel.uiState.value.exercises
                    .first()
                    .id,
            )

            assertEquals(listOf(row.id), exerciseIdsOf(upper))
            assertEquals(listOf(bench.id), exerciseIdsOf(lower))
        }

    @Test
    fun `an exercise deleted from the database disappears from the day`() =
        runTest {
            routines.addExercisesToDay(upper, listOf(bench.id, row.id))
            val viewModel = viewModel()

            routines.removeExerciseEverywhere(bench.id)

            assertEquals(
                listOf(row.id),
                viewModel.uiState.value.exercises
                    .map { it.exerciseId },
            )
        }

    @Test
    fun `the day is renamed trimmed, and an empty name is refused`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRenameClick()
            assertEquals(
                "Upper",
                viewModel.uiState.value.renameDraft
                    ?.name,
            )
            viewModel.onRenameChange(" ")
            viewModel.onSaveRename()
            assertTrue(
                viewModel.uiState.value.renameDraft!!
                    .showError,
            )
            viewModel.onRenameChange(" Lower ")
            viewModel.onSaveRename()

            assertNull(viewModel.uiState.value.renameDraft)
            assertEquals("a name another day has is allowed", "Lower", viewModel.uiState.value.name)
        }

    @Test
    fun `deleting the day shows its exercise count and closes the screen once confirmed`() =
        runTest {
            routines.addExercisesToDay(upper, listOf(bench.id, row.id))
            val viewModel = viewModel()

            viewModel.onDeleteClick()
            assertEquals(DayDeletionUi(exerciseCount = 2, countsChanged = false), viewModel.uiState.value.deletion)
            routines.addExercisesToDay(upper, listOf(fly.id))
            viewModel.onConfirmDelete()
            assertEquals(DayDeletionUi(exerciseCount = 3, countsChanged = true), viewModel.uiState.value.deletion)
            viewModel.onConfirmDelete()

            assertNull(routines.observeDay(upper).first())
            assertEquals(listOf(lower), routines.observeDays(routineId).first().map { it.day.id })
            assertTrue(viewModel.uiState.value.isFinished)
        }

    @Test
    fun `a day whose routine was deleted closes the screen`() =
        runTest {
            val viewModel = viewModel()

            routines.deleteRoutine(routineId, routines.getRoutineContents(routineId)!!)

            assertTrue(viewModel.uiState.value.isFinished)
        }

    @Test
    fun `open dialogs survive the process being restored`() =
        runTest {
            routines.addExercisesToDay(upper, listOf(bench.id))
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            first.onMoveClick(
                first.uiState.value.exercises
                    .single()
                    .id,
            )
            first.onRenameClick()
            first.onRenameChange("Push")
            first.onDeleteClick()

            val restored = viewModel(savedState = copyOf(savedState)).uiState.value

            assertEquals(restored.exercises.single().id, restored.movingId)
            assertEquals("Push", restored.renameDraft?.name)
            assertEquals(1, restored.deletion?.exerciseCount)
        }

    @Test
    fun `each exercise shows its number of predefined sets, and add from workout brings the logged sets`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onExercisePicked(bench.id)
            val benchRow =
                viewModel.uiState.value.exercises
                    .single()
                    .id
            routines.addPredefinedSet(benchRow, PredefinedSetValues(reps = 5))
            routines.addPredefinedSet(benchRow, PredefinedSetValues.Blank)

            viewModel.onWorkoutPicked(monday)

            // Bench Press has its own two sets; the workout's Barbell Row comes with its two logged sets.
            assertEquals(
                listOf(bench.id to 2, row.id to 2, bench.id to 1),
                viewModel.uiState.value.exercises
                    .map { it.exerciseId to it.setCount },
            )
        }

    private fun RoutineDayViewModel.withExercises(vararg ids: Long): List<Long> {
        ids.forEach { onExercisePicked(it) }
        return uiState.value.exercises.map { it.id }
    }

    @Test
    fun `a long press starts selection, a tap toggles, and superset follows the rule`() =
        runTest {
            val viewModel = viewModel()
            val (a, b, c) = viewModel.withExercises(bench.id, row.id, fly.id)

            viewModel.onLongClick(a)
            assertEquals(DaySelectionUi(1, SupersetSelection.None), viewModel.uiState.value.selection)
            viewModel.onToggleSelected(b)
            assertEquals(DaySelectionUi(2, SupersetSelection.Create), viewModel.uiState.value.selection)
            assertEquals(
                listOf(true, true, false),
                viewModel.uiState.value.exercises
                    .map { it.isSelected },
            )

            viewModel.onToggleSelected(a)
            viewModel.onToggleSelected(b)
            assertNull("nothing selected ends selection mode", viewModel.uiState.value.selection)
            viewModel.onLongClick(c)
            viewModel.onCloseSelection()
            assertNull(viewModel.uiState.value.selection)
        }

    @Test
    fun `grouping two exercises names the superset, ends selection, and the rows show it`() =
        runTest {
            val viewModel = viewModel()
            val (a, b, c) = viewModel.withExercises(bench.id, row.id, fly.id)
            viewModel.onLongClick(a)
            viewModel.onToggleSelected(c)

            viewModel.onSupersetClick()
            val dialog = viewModel.uiState.value.supersets.create!!
            assertEquals(emptyList<String>(), dialog.usedNames)
            viewModel.supersets.creation.onColorChange(CategoryRules.palette[3])
            viewModel.supersets.creation.onConfirm("Push pair")

            val state = viewModel.uiState.value
            assertNull(state.supersets.create)
            assertNull("grouping ends selection mode", state.selection)
            assertEquals("the members are put next to each other", listOf(a, c, b), state.exercises.map { it.id })
            val label = state.exercises.first().superset!!
            assertEquals("Push pair", label.name)
            assertEquals(CategoryRules.palette[3], label.color)
            assertEquals(listOf(a, c), label.exerciseIds)
            assertNull(state.exercises.last().superset)

            // A member and another exercise selected together: "Add to superset".
            viewModel.onLongClick(a)
            viewModel.onToggleSelected(b)
            assertTrue(
                viewModel.uiState.value.selection!!
                    .supersetAction is SupersetSelection.AddTo,
            )
            viewModel.onSupersetClick()
            assertEquals(
                listOf(a, c, b),
                routines
                    .observeDaySupersets(upper)
                    .first()
                    .single()
                    .routineExerciseIds,
            )
            assertNull(viewModel.uiState.value.selection)
        }

    @Test
    fun `the editor saves name, colour and rest option, and removing down to one member dissolves the superset`() =
        runTest {
            val viewModel = viewModel()
            val (a, b) = viewModel.withExercises(bench.id, row.id)
            routines.createRoutineSuperset(upper, listOf(a, b), SupersetSettings("Pair", CategoryRules.palette[0]))
            val id =
                routines
                    .observeDaySupersets(upper)
                    .first()
                    .single()
                    .id

            viewModel.supersets.editor.onOpen(id)
            val editor = viewModel.uiState.value.supersets.editor!!
            assertEquals(listOf("Bench Press", "Barbell Row"), editor.members.map { it.name })
            viewModel.supersets.editor.onNameChange("Heavy pair")
            viewModel.supersets.editor.onRestAfterRoundChange(true)
            viewModel.supersets.editor.onSave(
                viewModel.uiState.value.supersets.editor!!
                    .settings,
            )
            val saved = routines.observeDaySupersets(upper).first().single()
            assertEquals("Heavy pair", saved.name)
            assertTrue(saved.restAfterFullRound)

            viewModel.supersets.editor.onOpen(id)
            viewModel.supersets.editor.onRemove(b)

            assertEquals(emptyList<Any>(), routines.observeDaySupersets(upper).first())
            assertNull("the editor closes with the superset", viewModel.uiState.value.supersets.editor)
            assertEquals(
                "both exercises stay",
                listOf(a, b),
                viewModel.uiState.value.exercises
                    .map { it.id },
            )
        }

    @Test
    fun `the selection and an open superset dialog survive the process being killed`() =
        runTest {
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState = savedState)
            val (a, b) = viewModel.withExercises(bench.id, row.id)
            viewModel.onLongClick(a)
            viewModel.onToggleSelected(b)
            viewModel.onSupersetClick()
            viewModel.supersets.creation.onNameChange("Pull")

            val restored = viewModel(savedState = copyOf(savedState)).uiState.value

            assertEquals(2, restored.selection?.count)
            assertEquals("Pull", restored.supersets.create?.name)
        }

    @Test
    fun `log all opens the review at once on a day without the exercises, and asks first on one that has some`() =
        runTest {
            val empty = viewModel(date = monday.plusDays(1))
            empty.withExercises(bench.id, fly.id)
            empty.onLogAllClick()
            assertTrue(empty.uiState.value.openLog)
            assertNull(empty.uiState.value.logWarning)
            empty.onLogOpened()
            assertFalse(empty.uiState.value.openLog)

            // Monday has Barbell Row and Bench Press logged: one of the day's two exercises.
            val logged = viewModel(date = monday)
            assertEquals(monday, logged.uiState.value.date)
            logged.onLogAllClick()
            assertEquals(1, logged.uiState.value.logWarning)
            assertFalse(logged.uiState.value.openLog)
            logged.onDismissLogWarning()
            assertNull(logged.uiState.value.logWarning)

            logged.onLogAllClick()
            logged.onConfirmLog()
            assertNull(logged.uiState.value.logWarning)
            assertTrue(logged.uiState.value.openLog)
        }
}
