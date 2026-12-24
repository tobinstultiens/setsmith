package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.CopyNaming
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
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutToRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyRoutineUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineUseCase
import io.github.tobinstultiens.setsmith.navigation.RoutinesKey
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
class RoutineViewModelTest {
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
    private val upperLower = runBlocking { routines.addRoutine(Routine(name = "Upper Lower", notes = "Four days")) }
    private val upper = runBlocking { routines.addDay(upperLower, "Upper")!! }
    private val lower = runBlocking { routines.addDay(upperLower, "Lower")!! }
    private val last = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        date: LocalDate = monday,
        settings: FakeSettingsRepository = last,
    ): RoutineViewModel {
        val viewModel =
            RoutineViewModel(
                RoutinesKey(date.toString()),
                routines,
                routines,
                routines,
                routines,
                exercises,
                categories,
                SaveRoutineUseCase(routines),
                SaveRoutineDayUseCase(routines),
                CopyRoutineUseCase(routines),
                AddWorkoutToRoutineDayUseCase(workouts, exercises, FakeSupersetRepository(workouts), routines),
                workouts,
                routines,
                settings,
                savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun exerciseIdsOf(dayId: Long) = routines.observeDayExercises(dayId).first().map { it.exerciseId }

    private fun RoutineViewModel.add(
        dayId: Long,
        vararg ids: Long,
    ): List<Long> {
        onPickTarget(dayId)
        ids.forEach { onExercisePicked(it) }
        return uiState.value.days
            .first { it.id == dayId }
            .exercises
            .map { it.id }
    }

    private fun RoutineViewModel.exercisesOf(dayId: Long) =
        uiState.value.days
            .first { it.id == dayId }
            .exercises

    @Test
    fun `the screen shows the first routine with every day as a block and its notes`() =
        runTest {
            routines.addExercisesToDay(upper, listOf(bench.id, row.id))
            routines.addExercisesToDay(lower, listOf(fly.id))
            val entry =
                routines
                    .observeDayExercises(upper)
                    .first()
                    .first()
                    .id
            routines.addPredefinedSet(entry, PredefinedSetValues(reps = 5))

            val state = viewModel().uiState.value

            assertEquals(upperLower, state.routineId)
            assertEquals("Upper Lower", state.name)
            assertEquals("Four days", state.notes)
            assertEquals(listOf("Upper", "Lower"), state.days.map { it.name })
            assertEquals(listOf(bench.id, row.id), state.days[0].exercises.map { it.exerciseId })
            assertEquals(listOf(1, 0), state.days[0].exercises.map { it.setCount })
            assertEquals(
                DayExerciseRow(state.days[1].exercises[0].id, fly.id, "Cable Fly", "Chest", chest.color, 0),
                state.days[1].exercises[0],
            )
            assertEquals(listOf(RoutineChoice(upperLower, "Upper Lower", true)), state.routines)
            assertFalse(state.isEditing)
        }

    @Test
    fun `switching routines shows the other one, and the entry opens the one shown last`() =
        runTest {
            val push = routines.addRoutine(Routine(name = "Zed"))
            routines.addDay(push, "Day A")
            val viewModel = viewModel()
            assertEquals(
                "Zed",
                viewModel.uiState.value.routines
                    .first { !it.isCurrent }
                    .name,
            )

            viewModel.onSelectRoutine(push)

            assertEquals("Zed", viewModel.uiState.value.name)
            assertEquals(
                listOf("Day A"),
                viewModel.uiState.value.days
                    .map { it.name },
            )
            assertEquals(
                listOf(true, false),
                viewModel.uiState.value.routines
                    .map { it.isCurrent }
                    .reversed(),
            )
            // A new screen (the entry again) opens on it.
            assertEquals("Zed", viewModel().uiState.value.name)
            // A routine that is gone is not opened: the first is shown.
            routines.deleteRoutine(push, routines.getRoutineContents(push)!!)
            assertEquals("Upper Lower", viewModel(settings = last).uiState.value.name)
        }

    @Test
    fun `the routine shown last is stored and opened again after a restart`() =
        runTest {
            val zed = routines.addRoutine(Routine(name = "Zed"))
            routines.addDay(zed, "Day A")
            val settings = FakeSettingsRepository()
            viewModel(settings = settings).onSelectRoutine(zed)
            assertEquals(zed, settings.lastRoutineId.first())

            // A new process: no saved state, only the stored setting.
            assertEquals("Zed", viewModel(settings = settings).uiState.value.name)
        }

    @Test
    fun `a stored last routine that no longer exists falls back to the first routine`() =
        runTest {
            val settings = FakeSettingsRepository()
            settings.setLastRoutineId(9999)

            assertEquals("Upper Lower", viewModel(settings = settings).uiState.value.name)
        }

    @Test
    fun `with no routine the state has none, and creating one shows it in edit mode`() =
        runTest {
            val empty = FakeRoutineRepository()
            val viewModel =
                RoutineViewModel(
                    RoutinesKey(monday.toString()),
                    empty,
                    empty,
                    empty,
                    empty,
                    exercises,
                    categories,
                    SaveRoutineUseCase(empty),
                    SaveRoutineDayUseCase(empty),
                    CopyRoutineUseCase(empty),
                    AddWorkoutToRoutineDayUseCase(workouts, exercises, FakeSupersetRepository(workouts), empty),
                    workouts,
                    empty,
                    FakeSettingsRepository(),
                    SavedStateHandle(),
                )
            viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
            assertNull(viewModel.uiState.value.routineId)
            assertFalse(viewModel.uiState.value.isLoading)

            viewModel.onNewRoutineClick()
            assertTrue(
                viewModel.uiState.value.draft!!
                    .isNew,
            )
            viewModel.onNameChange("Push")
            viewModel.onNotesChange("Heavy")
            viewModel.onSaveDraft()

            assertNull(viewModel.uiState.value.draft)
            assertEquals("Push", viewModel.uiState.value.name)
            assertEquals("Heavy", viewModel.uiState.value.notes)
            assertTrue(viewModel.uiState.value.isEditing)
        }

    @Test
    fun `name and notes are edited, a taken name is refused`() =
        runTest {
            routines.addRoutine(Routine(name = "Zed"))
            val viewModel = viewModel()

            viewModel.onEditNameClick()
            assertEquals(
                "Upper Lower",
                viewModel.uiState.value.draft
                    ?.name,
            )
            viewModel.onNameChange("zed")
            assertFalse(
                viewModel.uiState.value.draft!!
                    .canSave,
            )
            viewModel.onSaveDraft()
            assertEquals("Upper Lower", viewModel.uiState.value.name)
            viewModel.onNameChange("Upper")
            viewModel.onNotesChange("Deload")
            viewModel.onSaveDraft()

            assertNull(viewModel.uiState.value.draft)
            assertEquals("Upper", viewModel.uiState.value.name)
            assertEquals("Deload", viewModel.uiState.value.notes)
        }

    @Test
    fun `copying shows the copy with its days, and a taken copy name is reported`() =
        runTest {
            routines.addExercisesToDay(upper, listOf(bench.id))
            val viewModel = viewModel()
            val naming = CopyNaming { name, number -> if (number == 1) "$name (copy)" else "$name (copy $number)" }

            viewModel.onCopy(naming)

            assertEquals("Upper Lower (copy)", viewModel.uiState.value.name)
            assertEquals(
                listOf("Upper", "Lower"),
                viewModel.uiState.value.days
                    .map { it.name },
            )
            assertEquals(
                listOf(bench.id),
                viewModel.uiState.value.days[0]
                    .exercises
                    .map { it.exerciseId },
            )
            assertEquals(2, viewModel.uiState.value.routines.size)
            assertFalse(viewModel.uiState.value.copyFailed)

            val taken = CopyNaming { _, _ -> "Upper Lower" }
            viewModel.onCopy(taken)
            assertTrue(viewModel.uiState.value.copyFailed)
            viewModel.onCopyFailedShown()
            assertFalse(viewModel.uiState.value.copyFailed)
        }

    @Test
    fun `deleting the routine shows its counts, confirms the new ones, and shows another routine`() =
        runTest {
            val other = routines.addRoutine(Routine(name = "Zed"))
            routines.addExercisesToDay(upper, listOf(bench.id, row.id))
            val viewModel = viewModel()

            viewModel.onDeleteClick()
            assertEquals(
                2,
                viewModel.uiState.value.deletion
                    ?.contents
                    ?.dayCount,
            )
            assertEquals(
                2,
                viewModel.uiState.value.deletion
                    ?.contents
                    ?.exerciseCount,
            )
            routines.addExercisesToDay(lower, listOf(fly.id))
            viewModel.onConfirmDelete()
            assertTrue(
                viewModel.uiState.value.deletion!!
                    .countsChanged,
            )
            viewModel.onConfirmDelete()

            assertNull(viewModel.uiState.value.deletion)
            assertEquals(other, viewModel.uiState.value.routineId)
            assertEquals(listOf("Zed"), routines.observeRoutines().first().map { it.routine.name })
        }

    @Test
    fun `edit mode is kept, and leaving it ends selection`() =
        runTest {
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            val (a) = viewModel.add(upper, bench.id)

            viewModel.onEditingChange(true)
            viewModel.onSelectClick(a)
            assertTrue(viewModel.uiState.value.isEditing)
            assertEquals(
                1,
                viewModel.uiState.value.selection
                    ?.count,
            )
            assertTrue(viewModel(copyOf(savedState)).uiState.value.isEditing)

            viewModel.onEditingChange(false)
            assertFalse(viewModel.uiState.value.isEditing)
            assertNull(viewModel.uiState.value.selection)
        }

    @Test
    fun `days are added and renamed trimmed, an empty name is refused, and a day is deleted after its count`() =
        runTest {
            routines.addExercisesToDay(upper, listOf(bench.id, row.id))
            val viewModel = viewModel()

            viewModel.onAddDayClick()
            assertNull(
                viewModel.uiState.value.dayName
                    ?.dayId,
            )
            viewModel.onDayNameChange(" ")
            viewModel.onSaveDayName()
            assertTrue(
                viewModel.uiState.value.dayName!!
                    .draft.showError,
            )
            viewModel.onDayNameChange(" Legs ")
            viewModel.onSaveDayName()
            assertNull(viewModel.uiState.value.dayName)
            assertEquals(
                listOf("Upper", "Lower", "Legs"),
                viewModel.uiState.value.days
                    .map { it.name },
            )

            viewModel.onRenameDayClick(lower)
            assertEquals(
                lower,
                viewModel.uiState.value.dayName
                    ?.dayId,
            )
            assertEquals(
                "Lower",
                viewModel.uiState.value.dayName
                    ?.draft
                    ?.name,
            )
            viewModel.onDayNameChange("Pull")
            viewModel.onSaveDayName()
            assertEquals(
                listOf("Upper", "Pull", "Legs"),
                viewModel.uiState.value.days
                    .map { it.name },
            )

            viewModel.onDeleteDayClick(upper)
            assertEquals(DayDeletionUi(upper, "Upper", 2, countsChanged = false), viewModel.uiState.value.dayDeletion)
            routines.addExercisesToDay(upper, listOf(fly.id))
            viewModel.onConfirmDeleteDay()
            assertEquals(DayDeletionUi(upper, "Upper", 3, countsChanged = true), viewModel.uiState.value.dayDeletion)
            viewModel.onConfirmDeleteDay()
            assertNull(viewModel.uiState.value.dayDeletion)
            assertEquals(
                listOf("Pull", "Legs"),
                viewModel.uiState.value.days
                    .map { it.name },
            )
        }

    @Test
    fun `days are reordered by a drop in one write and moved one place for talkback`() =
        runTest {
            val legs = routines.addDay(upperLower, "Legs")!!
            val viewModel = viewModel()
            routines.reorders.clear()

            viewModel.onReorderDays(listOf(legs, upper, lower))
            assertEquals(
                listOf("Legs", "Upper", "Lower"),
                viewModel.uiState.value.days
                    .map { it.name },
            )
            assertEquals(1, routines.reorders.size)

            viewModel.onMoveDay(lower, -1)
            assertEquals(
                listOf("Legs", "Lower", "Upper"),
                viewModel.uiState.value.days
                    .map { it.name },
            )
        }

    @Test
    fun `picked exercises are added at the end of the day the picker was opened for`() =
        runTest {
            val viewModel = viewModel()

            viewModel.add(upper, bench.id, row.id)
            viewModel.add(lower, bench.id)

            assertEquals(listOf(bench.id, row.id), exerciseIdsOf(upper))
            assertEquals(listOf(bench.id), exerciseIdsOf(lower))
            assertEquals("Barbell Row", viewModel.exercisesOf(upper)[1].name)
            assertEquals(back.color, viewModel.exercisesOf(upper)[1].categoryColor)
        }

    @Test
    fun `add from workout adds the exercises once each after the others and says how many`() =
        runTest {
            val viewModel = viewModel()
            viewModel.add(upper, bench.id)

            viewModel.onWorkoutPicked(monday)

            assertEquals(listOf(bench.id, row.id, bench.id), exerciseIdsOf(upper))
            assertEquals(2, viewModel.uiState.value.addedFromWorkout)
            viewModel.onNoticeShown()
            assertNull(viewModel.uiState.value.addedFromWorkout)
            viewModel.onWorkoutPicked(monday.plusDays(1))
            assertEquals(0, viewModel.uiState.value.addedFromWorkout)
        }

    @Test
    fun `exercises are reordered by a drop in one write and moved one place for talkback`() =
        runTest {
            val viewModel = viewModel()
            val ids = viewModel.add(upper, bench.id, row.id, fly.id)
            routines.reorders.clear()

            viewModel.onReorderExercises(upper, listOf(ids[2], ids[0], ids[1]))
            assertEquals(listOf(fly.id, bench.id, row.id), exerciseIdsOf(upper))
            assertEquals(listOf(listOf(ids[2], ids[0], ids[1])), routines.reorders)

            viewModel.onMoveExercise(upper, ids[1], -1)
            assertEquals(listOf(fly.id, row.id, bench.id), exerciseIdsOf(upper))
        }

    @Test
    fun `an exercise is moved to the end of another day, and removed from its day only`() =
        runTest {
            routines.addExercisesToDay(lower, listOf(fly.id, bench.id))
            val viewModel = viewModel()
            val ids = viewModel.add(upper, bench.id, row.id)

            viewModel.onMoveClick(ids[0])
            assertEquals(ids[0], viewModel.uiState.value.movingId)
            assertEquals(
                listOf(lower),
                viewModel.uiState.value
                    .otherDays(upper)
                    .map { it.id },
            )
            viewModel.onMoveTo(lower)

            assertNull(viewModel.uiState.value.movingId)
            assertEquals(listOf(row.id), exerciseIdsOf(upper))
            assertEquals(listOf(fly.id, bench.id, bench.id), exerciseIdsOf(lower))

            viewModel.onRemove(ids[1])
            assertEquals(emptyList<Long>(), exerciseIdsOf(upper))
            assertEquals(3, exerciseIdsOf(lower).size)
        }

    @Test
    fun `a tap in selection mode toggles within one day, and superset follows the rule`() =
        runTest {
            val viewModel = viewModel()
            val (a, b, c) = viewModel.add(upper, bench.id, row.id, fly.id)
            val (d) = viewModel.add(lower, bench.id)

            viewModel.onSelectClick(a)
            assertEquals(DaySelectionUi(upper, 1, SupersetSelection.None), viewModel.uiState.value.selection)
            viewModel.onToggleSelected(d)
            assertEquals(
                "an exercise of another day is not selected",
                1,
                viewModel.uiState.value.selection
                    ?.count,
            )
            viewModel.onToggleSelected(b)
            assertEquals(DaySelectionUi(upper, 2, SupersetSelection.Create), viewModel.uiState.value.selection)
            assertEquals(listOf(true, true, false), viewModel.exercisesOf(upper).map { it.isSelected })

            viewModel.onToggleSelected(a)
            viewModel.onToggleSelected(b)
            assertNull("nothing selected ends selection mode", viewModel.uiState.value.selection)
            viewModel.onSelectClick(c)
            viewModel.onCloseSelection()
            assertNull(viewModel.uiState.value.selection)
        }

    @Test
    fun `grouping two exercises names the superset and the rows show it, then the editor changes it`() =
        runTest {
            val viewModel = viewModel()
            val (a, b, c) = viewModel.add(upper, bench.id, row.id, fly.id)
            viewModel.onSelectClick(a)
            viewModel.onToggleSelected(c)

            viewModel.onSupersetClick()
            assertEquals(
                emptyList<String>(),
                viewModel.uiState.value.supersets.create!!
                    .usedNames,
            )
            viewModel.supersets.creation.onColorChange(CategoryRules.palette[3])
            viewModel.supersets.creation.onConfirm("Push pair")

            val state = viewModel.uiState.value
            assertNull(state.supersets.create)
            assertNull("grouping ends selection mode", state.selection)
            assertEquals(listOf(a, c, b), viewModel.exercisesOf(upper).map { it.id })
            val label = viewModel.exercisesOf(upper).first().superset!!
            assertEquals("Push pair", label.name)
            assertEquals(CategoryRules.palette[3], label.color)
            assertNull(viewModel.exercisesOf(upper).last().superset)

            viewModel.supersets.editor.onOpen(label.id)
            assertEquals(
                listOf("Bench Press", "Cable Fly"),
                viewModel.uiState.value.supersets.editor!!
                    .members
                    .map { it.name },
            )
            viewModel.supersets.editor.onNameChange("Heavy pair")
            viewModel.supersets.editor.onSave(
                viewModel.uiState.value.supersets.editor!!
                    .settings,
            )
            assertEquals(
                "Heavy pair",
                routines
                    .observeDaySupersets(upper)
                    .first()
                    .single()
                    .name,
            )

            viewModel.supersets.editor.onOpen(label.id)
            viewModel.supersets.editor.onRemove(c)
            assertEquals(emptyList<Any>(), routines.observeDaySupersets(upper).first())
            assertNull("the editor closes with the superset", viewModel.uiState.value.supersets.editor)
        }

    @Test
    fun `a member and another exercise selected together are added to the superset`() =
        runTest {
            val viewModel = viewModel()
            val (a, b, c) = viewModel.add(upper, bench.id, row.id, fly.id)
            routines.createRoutineSuperset(upper, listOf(a, b), SupersetSettings("Pair", CategoryRules.palette[0]))

            viewModel.onSelectClick(a)
            viewModel.onToggleSelected(c)
            assertTrue(
                viewModel.uiState.value.selection!!
                    .supersetAction is SupersetSelection.AddTo,
            )
            viewModel.onSupersetClick()

            assertEquals(
                listOf(a, b, c),
                routines
                    .observeDaySupersets(upper)
                    .first()
                    .single()
                    .routineExerciseIds,
            )
            assertNull(viewModel.uiState.value.selection)
        }

    @Test
    fun `open dialogs, the selection and the chosen routine survive the process being killed`() =
        runTest {
            val push = routines.addRoutine(Routine(name = "Push"))
            val pushDay = routines.addDay(push, "Day A")!!
            routines.addExercisesToDay(pushDay, listOf(bench.id, row.id))
            val savedState = SavedStateHandle()
            val first = viewModel(savedState)
            first.onSelectRoutine(push)
            val (a, b) = first.exercisesOf(pushDay).map { it.id }
            first.onSelectClick(a)
            first.onToggleSelected(b)
            first.onSupersetClick()
            first.supersets.creation.onNameChange("Pull")
            first.onRenameDayClick(pushDay)
            first.onDayNameChange("Heavy")
            first.onDeleteClick()
            first.onMoveClick(a)
            first.onCopyDayClick(pushDay)

            val restored = viewModel(copyOf(savedState), settings = FakeSettingsRepository()).uiState.value

            assertEquals("Push", restored.name)
            assertEquals(2, restored.selection?.count)
            assertEquals("Pull", restored.supersets.create?.name)
            assertEquals("Heavy", restored.dayName?.draft?.name)
            assertEquals(1, restored.deletion?.contents?.dayCount)
            assertEquals(a, restored.movingId)
            assertEquals(pushDay, restored.copyingDayId)
        }

    @Test
    fun `log all opens the review of that day at once, and asks first when the date has some of its exercises`() =
        runTest {
            val empty = viewModel(date = monday.plusDays(1))
            empty.add(upper, bench.id, fly.id)
            empty.onLogAllClick(upper)
            assertEquals(upper, empty.uiState.value.openLogDayId)
            assertNull(empty.uiState.value.logWarning)
            empty.onLogOpened()
            assertNull(empty.uiState.value.openLogDayId)

            // Monday has Barbell Row and Bench Press logged: one of the day's two exercises.
            val logged = viewModel(date = monday)
            assertEquals(monday, logged.uiState.value.date)
            logged.onLogAllClick(upper)
            assertEquals(LogWarningUi(upper, 1), logged.uiState.value.logWarning)
            assertNull(logged.uiState.value.openLogDayId)
            logged.onDismissLogWarning()
            assertNull(logged.uiState.value.logWarning)

            logged.onLogAllClick(upper)
            logged.onConfirmLog()
            assertNull(logged.uiState.value.logWarning)
            assertEquals(upper, logged.uiState.value.openLogDayId)
        }
}
