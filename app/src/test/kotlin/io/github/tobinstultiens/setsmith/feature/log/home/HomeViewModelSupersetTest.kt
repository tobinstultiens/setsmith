package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * Supersets on the home screen (LOG-11): what "Superset" offers for a selection, creating one, its editor, dissolving,
 * "Copy superset", the TalkBack moves, and every dialog surviving the process being killed (a new ViewModel on the
 * same [SavedStateHandle]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelSupersetTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val lastWeek = today.minusDays(7)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 3, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val curl = Exercise(id = 4, name = "Curl", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private val clock = MutableClock("2026-12-02T12:00:00Z")
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, squat, row, curl))
    private val supersets = FakeSupersetRepository(workouts) { id -> runBlocking { exercises.getExercise(id)?.type } }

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
                workoutTransfersIn(workouts, exercises, supersets = supersets),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        exercise: Exercise,
        weightKg: Double = 80.0,
        date: LocalDate = today,
    ) = workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = date, weightKg = weightKg, reps = 5))

    /** Squat, bench, row, curl on today, in that order. */
    private suspend fun logDay() {
        log(squat, 100.0)
        log(bench)
        log(row, 60.0)
        log(curl, 20.0)
    }

    private fun HomeViewModel.shownOrder() = uiState.value.exercises.map { it.exerciseId }

    private fun HomeViewModel.select(vararg ids: Long) {
        onExerciseLongClick(ids.first())
        ids.drop(1).forEach(::onExerciseSelectionToggle)
    }

    private fun HomeViewModel.action() = uiState.value.selection?.supersetAction

    private fun HomeViewModel.state() = uiState.value.supersets

    private suspend fun group(
        vararg ids: Long,
        name: String = "Arms",
        color: Int = CategoryRules.palette[4],
        jump: Boolean = true,
        date: LocalDate = today,
        restAfterFullRound: Boolean = false,
    ) = supersets.createSuperset(date, ids.toList(), SupersetSettings(name, color, jump, restAfterFullRound))

    @Test
    fun `superset is offered for two or more free exercises, add to for members with free ones, else not`() =
        runTest {
            logDay()
            group(row.id, curl.id)
            val viewModel = viewModel()

            viewModel.select(squat.id)
            assertEquals("one exercise", SupersetSelection.None, viewModel.action())
            viewModel.onExerciseSelectionToggle(bench.id)
            assertEquals(SupersetSelection.Create, viewModel.action())
            viewModel.onExerciseSelectionToggle(row.id)
            val supersetId = workouts.allSupersets.single().id
            assertEquals(SupersetSelection.AddTo(supersetId, listOf(squat.id, bench.id)), viewModel.action())
            viewModel.onCloseSelection()

            viewModel.select(row.id, curl.id)
            assertEquals("only members: nothing to add", SupersetSelection.None, viewModel.action())
        }

    @Test
    fun `superset opens the dialog, create groups the selection at the first one's place and ends selection`() =
        runTest {
            logDay()
            val viewModel = viewModel()

            viewModel.select(squat.id, row.id)
            viewModel.onSupersetClick()
            val dialog = viewModel.state().create
            assertNotNull(dialog)
            assertNull("the screen offers the default name", dialog!!.name)
            assertEquals(emptyList<String>(), dialog.usedNames)
            assertEquals(CategoryRules.palette.first(), dialog.color)
            assertTrue(viewModel.uiState.value.isSelecting)

            viewModel.supersets.creation.onColorChange(CategoryRules.palette[2])
            viewModel.supersets.creation.onConfirm("Superset 1")

            val stored = workouts.allSupersets.single()
            assertEquals("Superset 1", stored.name)
            assertEquals(CategoryRules.palette[2], stored.color)
            assertTrue("the jump option is on by default", stored.jumpBetweenExercises)
            assertFalse("rest after a full round is off by default", stored.restAfterFullRound)
            assertEquals(listOf(squat.id, row.id), stored.exerciseIds)
            assertEquals(listOf(squat.id, row.id, bench.id, curl.id), viewModel.shownOrder())
            assertNull(viewModel.state().create)
            assertFalse(viewModel.uiState.value.isSelecting)
            val shown = viewModel.uiState.value.exercises
            assertEquals(listOf(stored.id, stored.id, null, null), shown.map { it.superset?.id })
            assertEquals(listOf("Superset 1", "Superset 1"), shown.mapNotNull { it.superset?.name })
        }

    @Test
    fun `the next superset dialog knows the names of the day and add to joins at once`() =
        runTest {
            logDay()
            group(squat.id, bench.id, name = "Superset 1")
            val viewModel = viewModel()

            viewModel.select(row.id, curl.id)
            viewModel.onSupersetClick()
            assertEquals(listOf("Superset 1"), viewModel.state().create!!.usedNames)
            assertEquals(
                "a colour the day does not use yet",
                CategoryRules.suggestedColor(listOf(CategoryRules.palette[4])),
                viewModel.state().create!!.color,
            )
            assertTrue(viewModel.state().create!!.color != CategoryRules.palette[4])
            viewModel.supersets.creation.onDismiss()
            assertNull(viewModel.state().create)
            assertEquals(1, workouts.allSupersets.size)
            viewModel.onCloseSelection()

            viewModel.select(row.id, squat.id)
            viewModel.onSupersetClick()
            assertNull("adding asks nothing", viewModel.state().create)
            assertEquals(listOf(squat.id, bench.id, row.id), workouts.allSupersets.single().exerciseIds)
            assertFalse(viewModel.uiState.value.isSelecting)
        }

    @Test
    fun `the create dialog with what was typed survives the process being killed`() =
        runTest {
            logDay()
            val savedState = SavedStateHandle()
            val first = viewModel(savedState)
            first.select(squat.id, bench.id)
            first.onSupersetClick()
            first.supersets.creation.onNameChange("Push pull")
            first.supersets.creation.onColorChange(CategoryRules.palette[6])

            val restored = viewModel(savedState)
            val dialog = restored.state().create!!
            assertEquals("Push pull", dialog.name)
            assertEquals(CategoryRules.palette[6], dialog.color)
            restored.supersets.creation.onConfirm("Push pull")
            assertEquals("Push pull", workouts.allSupersets.single().name)
        }

    @Test
    fun `the editor renames, recolours and switches both options, and survives the process being killed`() =
        runTest {
            logDay()
            group(bench.id, row.id)
            val id = workouts.allSupersets.single().id
            val savedState = SavedStateHandle()
            val first = viewModel(savedState)

            first.supersets.editor.onOpen(id)
            val editor = first.state().editor!!
            assertEquals("Arms", editor.name)
            assertEquals(listOf("Bench Press", "Row"), editor.members.map { it.name })
            first.supersets.editor.onNameChange("Back day")
            first.supersets.editor.onColorChange(CategoryRules.palette[8])
            first.supersets.editor.onJumpChange(false)
            assertFalse(first.state().editor!!.restAfterFullRound)
            first.supersets.editor.onRestAfterRoundChange(true)
            assertEquals("nothing is stored before Save", "Arms", workouts.allSupersets.single().name)
            assertFalse(workouts.allSupersets.single().restAfterFullRound)

            val restored = viewModel(savedState)
            val shown = restored.state().editor!!
            assertEquals("Back day", shown.name)
            assertEquals(CategoryRules.palette[8], shown.color)
            assertFalse(shown.jumpBetweenExercises)
            assertTrue(shown.restAfterFullRound)
            restored.supersets.editor.onSave(
                SupersetSettings(shown.name, shown.color, shown.jumpBetweenExercises, shown.restAfterFullRound),
            )

            val stored = workouts.allSupersets.single()
            assertEquals(SupersetSettings("Back day", CategoryRules.palette[8], false, true), stored.settings)
            assertNull(restored.state().editor)
            assertEquals(
                "Back day",
                restored.uiState.value.exercises[1]
                    .superset
                    ?.name,
            )
        }

    @Test
    fun `removing members leaves them in the day after the superset, down to it dissolving itself`() =
        runTest {
            logDay()
            group(squat.id, bench.id, row.id)
            val id = workouts.allSupersets.single().id
            val viewModel = viewModel()
            val before = workouts.allSets

            viewModel.supersets.editor.onOpen(id)
            viewModel.supersets.editor.onRemove(squat.id)
            assertEquals(listOf(bench.id, row.id), workouts.allSupersets.single().exerciseIds)
            assertEquals(listOf(bench.id, row.id, squat.id, curl.id), viewModel.shownOrder())
            assertEquals(
                "the editor stays open",
                listOf("Bench Press", "Row"),
                viewModel
                    .state()
                    .editor!!
                    .members
                    .map { it.name },
            )

            viewModel.supersets.editor.onRemove(row.id)
            assertEquals(emptyList<Long>(), workouts.allSupersets.map { it.id })
            assertNull("a dissolved superset has no editor", viewModel.state().editor)
            assertEquals(listOf(bench.id, row.id, squat.id, curl.id), viewModel.shownOrder())
            assertEquals(
                "no set value changed, only the day's order",
                before.map { it.copy(exercisePosition = 0) }.sortedBy { it.id },
                workouts.allSets.map { it.copy(exercisePosition = 0) }.sortedBy { it.id },
            )
            assertTrue(
                viewModel.uiState.value.exercises
                    .all { it.superset == null },
            )
        }

    @Test
    fun `dissolve keeps the exercises and their sets where they are`() =
        runTest {
            logDay()
            group(bench.id, curl.id)
            val viewModel = viewModel()
            val order = viewModel.shownOrder()
            val before = workouts.allSets

            viewModel.supersets.editor.onOpen(workouts.allSupersets.single().id)
            viewModel.supersets.editor.onDissolve()

            assertTrue(workouts.allSupersets.isEmpty())
            assertNull(viewModel.state().editor)
            assertEquals(order, viewModel.shownOrder())
            assertEquals(before, workouts.allSets)
        }

    @Test
    fun `copy superset lists earlier supersets newest first and adds the chosen one with its sets`() =
        runTest {
            log(squat, 90.0, date = lastWeek.minusDays(7))
            log(bench, 70.0, date = lastWeek.minusDays(7))
            group(squat.id, bench.id, name = "Old pair", date = lastWeek.minusDays(7))
            log(row, 55.0, date = lastWeek)
            log(curl, 18.0, date = lastWeek)
            log(curl, 19.0, date = lastWeek)
            group(
                row.id,
                curl.id,
                name = "Pull pair",
                color = CategoryRules.palette[7],
                jump = false,
                date = lastWeek,
                restAfterFullRound = true,
            )
            log(squat, 100.0)
            val savedState = SavedStateHandle()
            val first = viewModel(savedState)

            first.supersets.copy.onOpen()
            val restored = viewModel(savedState)
            val entries = restored.state().copyList!!.entries
            assertEquals(listOf("Pull pair", "Old pair"), entries.map { it.superset.name })
            assertEquals(listOf("Row", "Curl"), entries.first().exerciseNames)

            restored.supersets.copy.onPick(entries.first().superset)
            assertNull(restored.state().copyList)
            assertEquals(SupersetMessage.Copied(3), restored.state().message)
            val copied = workouts.supersetsOn(today).single()
            assertEquals("Pull pair", copied.name)
            assertEquals(CategoryRules.palette[7], copied.color)
            assertFalse(copied.jumpBetweenExercises)
            assertTrue("the rest timer option goes along", copied.restAfterFullRound)
            assertEquals(listOf(row.id, curl.id), copied.exerciseIds)
            val newSets = workouts.allSets.filter { it.date == today && it.exerciseId != squat.id }
            assertEquals(listOf(55.0, 18.0, 19.0), newSets.map { it.weightKg })
            assertTrue(newSets.none { it.isCompleted || it.comment.isNotEmpty() })
            restored.supersets.onMessageShown()
            assertNull(restored.state().message)
        }

    @Test
    fun `talkback moves keep a superset together`() =
        runTest {
            logDay()
            group(bench.id, row.id)
            val viewModel = viewModel()

            viewModel.onExerciseMove(row.id, -1)
            assertEquals(
                "a member within its superset",
                listOf(squat.id, row.id, bench.id, curl.id),
                viewModel.shownOrder(),
            )
            viewModel.onExerciseMove(row.id, -1)
            assertEquals("not out of it", listOf(squat.id, row.id, bench.id, curl.id), viewModel.shownOrder())
            viewModel.onExerciseMove(curl.id, -1)
            assertEquals("past the whole superset", listOf(squat.id, curl.id, row.id, bench.id), viewModel.shownOrder())
            viewModel.onSupersetMove(bench.id, -1)
            assertEquals(
                "the superset as one block",
                listOf(squat.id, row.id, bench.id, curl.id),
                viewModel.shownOrder(),
            )
            viewModel.onExercisesReorder(listOf(row.id, squat.id, curl.id, bench.id))
            assertEquals(
                "a dropped order keeps the members together",
                listOf(row.id, bench.id, squat.id, curl.id),
                viewModel.shownOrder(),
            )
        }

    @Test
    fun `another day closes the superset dialogs`() =
        runTest {
            logDay()
            group(bench.id, row.id)
            val viewModel = viewModel()
            viewModel.supersets.editor.onOpen(workouts.allSupersets.single().id)
            viewModel.supersets.copy.onOpen()

            viewModel.onPreviousDay()
            assertNull(viewModel.state().editor)
            assertNull(viewModel.state().copyList)
        }
}
