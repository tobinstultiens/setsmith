package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutToRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyRoutineUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.LogRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ResolveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerViewModel
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarRoute
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarViewModel
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.navigation.LogRoutineDayKey
import io.github.tobinstultiens.setsmith.navigation.PlaceholderScreen
import io.github.tobinstultiens.setsmith.navigation.RoutineDayKey
import io.github.tobinstultiens.setsmith.navigation.RoutineExerciseKey
import io.github.tobinstultiens.setsmith.navigation.RoutineKey
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.shared.supersetHeaderTag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Locale

/**
 * Routines end to end in the app's navigation, from the home screen's menu, with the real routine screens, the real
 * exercise picker and the real calendar on fakes. It runs on a phone-sized screen, which the calendar's grid needs.
 */
@Config(qualifiers = "w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class RoutinesFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clock = fixedClock("2026-12-02T12:00:00Z")
    private val settings = FakeSettingsRepository()
    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt(), position = 0)
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt(), position = 1)
    private val bench = Exercise(id = 10, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 11, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val categories = FakeCategoryRepository(listOf(chest, legs))
    private val exercises = FakeExerciseRepository(listOf(bench, squat))
    private val workouts = FakeWorkoutRepository()
    private val routines = FakeRoutineRepository(exerciseExists = { exercises.getExercise(it) != null })
    private val orderedCategories = ObserveCategoriesInOrderUseCase(categories, settings)
    private val exercisesById = listOf(bench, squat).associateBy { it.id }
    private val transfers = FakeWorkoutTransferRepository(workouts) { id -> exercisesById[id]?.type }

    private val fakeViewModels =
        object : RoutineViewModels {
            @Composable
            override fun list() =
                viewModel {
                    RoutineListViewModel(routines, SaveRoutineUseCase(routines), createSavedStateHandle())
                }

            @Composable
            override fun routine(key: RoutineKey) =
                viewModel(key = key.toString()) {
                    RoutineViewModel(
                        key,
                        routines,
                        routines,
                        SaveRoutineUseCase(routines),
                        SaveRoutineDayUseCase(routines),
                        CopyRoutineUseCase(routines),
                        createSavedStateHandle(),
                    )
                }

            @Composable
            override fun day(key: RoutineDayKey) =
                viewModel(key = key.toString()) {
                    RoutineDayViewModel(
                        key,
                        routines,
                        routines,
                        routines,
                        exercises,
                        categories,
                        SaveRoutineDayUseCase(routines),
                        AddWorkoutToRoutineDayUseCase(workouts, exercises, FakeSupersetRepository(workouts), routines),
                        workouts,
                        routines,
                        createSavedStateHandle(),
                    )
                }

            @Composable
            override fun exercise(key: RoutineExerciseKey) =
                viewModel(key = key.toString()) {
                    PredefinedSetsViewModel(key, routines, routines, exercises, settings, createSavedStateHandle())
                }

            @Composable
            override fun log(key: LogRoutineDayKey) =
                viewModel(key = key.toString()) {
                    LogRoutineDayViewModel(
                        key,
                        routines,
                        routines,
                        exercises,
                        settings,
                        ResolveRoutineDayUseCase(
                            routines,
                            routines,
                            exercises,
                            FakeExerciseHistoryRepository(workouts),
                        ),
                        LogRoutineDayUseCase(transfers, exercises),
                        createSavedStateHandle(),
                    )
                }
        }

    private fun setContent() {
        val home =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(clock),
                settings,
                workouts,
                exercises,
                categories,
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts),
            )
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                    exercisePicker = { _, onPicked, onBack, onNavigate ->
                        ExercisePickerRoute(
                            onExercisePicked = onPicked,
                            onNavigate = onNavigate,
                            onBack = onBack,
                            viewModel =
                                viewModel {
                                    ExercisePickerViewModel(
                                        createSavedStateHandle(),
                                        orderedCategories,
                                        exercises,
                                        settings,
                                    )
                                },
                        )
                    },
                    calendar = { key, onGoToDay, onPicked, _, onBack ->
                        CalendarRoute(
                            key,
                            onGoToDay,
                            onPicked,
                            {},
                            onBack,
                            viewModel { calendarViewModel(key, createSavedStateHandle()) },
                        )
                    },
                    // The real training screen needs Hilt; a stand-in says which exercise and day it was opened on.
                    training = { key, onBack, _ ->
                        PlaceholderScreen("Training ${key.exerciseId} on ${key.date}", onBack)
                    },
                    routines = fakeViewModels,
                )
            }
        }
    }

    private fun calendarViewModel(
        key: CalendarKey,
        savedState: SavedStateHandle,
    ) = CalendarViewModel(
        key,
        savedState,
        CurrentDate(clock),
        settings,
        workouts,
        workouts,
        exercises,
        orderedCategories,
        FakeSupersetRepository(workouts),
        FakeWorkoutTimeRepository(workouts),
    )

    private fun openRoutines() {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Routines").performClick()
    }

    private fun dialogButton(text: String) = composeRule.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun menu(item: String) {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText(item).performClick()
    }

    private fun createRoutine(
        name: String,
        notes: String,
    ) {
        composeRule.onNodeWithContentDescription("New routine").performClick()
        composeRule.onNodeWithTag(ROUTINE_NAME_TAG).performTextInput(name)
        composeRule.onNodeWithTag(ROUTINE_NOTES_TAG).performTextInput(notes)
        dialogButton("Save").performClick()
    }

    private fun addDay(name: String) {
        composeRule.onNodeWithContentDescription("Add day").performClick()
        composeRule.onNodeWithTag(DAY_NAME_TAG).performTextInput(name)
        dialogButton("Save").performClick()
    }

    private fun pickExercise(
        category: String,
        exercise: String,
    ) {
        composeRule.onNodeWithContentDescription("Add exercise").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithText(category).performClick()
        composeRule.onNodeWithText(exercise).performClick()
    }

    /** Drags the row whose handle is [handle] up by one row: to where the handle [above] is. */
    private fun dragUpOneRow(
        handle: SemanticsNodeInteraction,
        above: SemanticsNodeInteraction,
    ) {
        val distance = handle.fetchSemanticsNode().boundsInRoot.top - above.fetchSemanticsNode().boundsInRoot.top
        handle.performTouchInput {
            down(center)
            val step = (distance + viewConfiguration.touchSlop) / 20
            repeat(20) { moveBy(Offset(0f, -step)) }
            up()
        }
        composeRule.waitForIdle()
    }

    private suspend fun routineNamed(name: String) =
        routines
            .observeRoutines()
            .first()
            .map { it.routine }
            .single { it.name == name }

    private suspend fun dayNames(routineId: Long) = routines.observeDays(routineId).first().map { it.day.name }

    private suspend fun exerciseIdsOf(dayId: Long) = routines.observeDayExercises(dayId).first().map { it.exerciseId }

    @Test
    fun `create a routine with two days, fill them through the picker, reorder, move, rename, copy and delete`() {
        setContent()
        openRoutines()
        composeRule.onNodeWithText("No routines yet", substring = true).assertIsDisplayed()

        // Create: the new routine opens, without days yet.
        createRoutine("Push", "Heavy first")
        composeRule.onNodeWithText("No days yet", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Heavy first").assertIsDisplayed()

        addDay("Day A")
        addDay("Day B")
        val pushId = runBlocking { routineNamed("Push").id }
        assertEquals(listOf("Day A", "Day B"), runBlocking { dayNames(pushId) })
        val (dayA, dayB) = runBlocking { routines.observeDays(pushId).first().map { it.day.id } }

        // Day A: two exercises through the picker, each added at the end.
        composeRule.onNodeWithText("Day A").performClick()
        composeRule.onNodeWithText("No exercises yet", substring = true).assertIsDisplayed()
        // Leaving the picker without choosing adds nothing.
        composeRule.onNodeWithContentDescription("Add exercise").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("No exercises yet", substring = true).assertIsDisplayed()
        pickExercise("Chest", "Bench Press")
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        pickExercise("Legs", "Squat")
        composeRule.onNodeWithText("Squat").assertIsDisplayed()
        assertEquals(listOf(bench.id, squat.id), runBlocking { exerciseIdsOf(dayA) })

        // Drag Squat above Bench Press: one write.
        val (benchRow, squatRow) = runBlocking { routines.observeDayExercises(dayA).first().map { it.id } }
        routines.reorders.clear()
        dragUpOneRow(
            composeRule.onNodeWithTag(exerciseDragHandleTag(squatRow), useUnmergedTree = true),
            composeRule.onNodeWithTag(exerciseDragHandleTag(benchRow), useUnmergedTree = true),
        )
        assertEquals(listOf(squat.id, bench.id), runBlocking { exerciseIdsOf(dayA) })
        assertEquals(1, routines.reorders.size)

        // Move Bench Press to Day B.
        composeRule.onNodeWithContentDescription("Options for Bench Press").performClick()
        composeRule.onNodeWithText("Move to another day").performClick()
        dialogButton("Day B").performClick()
        composeRule.onNodeWithText("Bench Press").assertDoesNotExist()
        assertEquals(listOf(squat.id), runBlocking { exerciseIdsOf(dayA) })
        assertEquals(listOf(bench.id), runBlocking { exerciseIdsOf(dayB) })

        // Back on the routine: the counts, then drag Day B above Day A.
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Day A").assertIsDisplayed()
        dragUpOneRow(
            composeRule.onNodeWithTag(dayDragHandleTag(dayB), useUnmergedTree = true),
            composeRule.onNodeWithTag(dayDragHandleTag(dayA), useUnmergedTree = true),
        )
        assertEquals(listOf("Day B", "Day A"), runBlocking { dayNames(pushId) })

        // Rename.
        menu("Edit")
        composeRule.onNodeWithTag(ROUTINE_NAME_TAG).performTextReplacement("Push A")
        dialogButton("Save").performClick()
        composeRule.onNodeWithText("Push A").assertIsDisplayed()

        // Copy: the copy opens, with both days.
        menu("Copy")
        composeRule.onNodeWithText("Push A (copy)").assertIsDisplayed()
        val copy = runBlocking { routineNamed("Push A (copy)") }
        assertEquals(listOf("Day B", "Day A"), runBlocking { dayNames(copy.id) })

        // Delete the copy after confirming its counts; the original stays.
        menu("Delete")
        composeRule.onNodeWithText("2 days with 2 exercises", substring = true).assertIsDisplayed()
        dialogButton("Delete").performClick()
        composeRule.onNodeWithText("Push A").assertIsDisplayed()
        assertEquals(listOf("Push A"), runBlocking { routines.observeRoutines().first().map { it.routine.name } })
        assertEquals(listOf(squat.id), runBlocking { exerciseIdsOf(dayA) })
    }

    @Test
    fun `add from workout picks a logged day in the calendar and adds its exercises to the routine day`() {
        val monday = LocalDate.of(2026, 11, 30)
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = squat.id, date = monday, weightKg = 100.0, reps = 5))
            workouts.addSet(WorkoutSet(exerciseId = bench.id, date = monday, weightKg = 80.0, reps = 8))
            workouts.addSet(WorkoutSet(exerciseId = squat.id, date = monday, weightKg = 100.0, reps = 5))
        }
        val routineId = runBlocking { routines.addRoutine(Routine(name = "Lower body")) }
        val dayId = runBlocking { routines.addDay(routineId, "Day A")!! }
        runBlocking { routines.addExercisesToDay(dayId, listOf(bench.id)) }
        setContent()
        openRoutines()
        composeRule.onNodeWithText("Lower body").performClick()
        composeRule.onNodeWithText("Day A").performClick()

        menu("Add from workout")
        composeRule.onNodeWithText("Pick a date").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        composeRule.onNodeWithTag("calendar-day-2026-11-30").performClick()

        // Back on the day: the workout's exercises once each, in workout order, after the one already there, each
        // with its logged sets as predefined sets.
        composeRule.onNodeWithText("2 exercises added.").assertIsDisplayed()
        composeRule.onNodeWithText("Squat").assertIsDisplayed()
        assertEquals(listOf(bench.id, squat.id, bench.id), runBlocking { exerciseIdsOf(dayId) })
        composeRule.onNodeWithText("2 sets").assertIsDisplayed()
        composeRule.onNodeWithText("1 set").assertIsDisplayed()
        composeRule.onNodeWithText("2 sets").performClick()
        composeRule.onAllNodesWithText("100 kg × 5").assertCountEquals(2)
    }

    @Test
    fun `predefined sets are added, changed to blank, reordered by dragging and deleted`() {
        val routineId = runBlocking { routines.addRoutine(Routine(name = "Push")) }
        val dayId = runBlocking { routines.addDay(routineId, "Day A")!! }
        runBlocking { routines.addExercisesToDay(dayId, listOf(bench.id)) }
        val entry =
            runBlocking {
                routines
                    .observeDayExercises(dayId)
                    .first()
                    .single()
                    .id
            }

        fun stored() = runBlocking { routines.observePredefinedSets(entry).first() }
        setContent()
        openRoutines()
        composeRule.onNodeWithText("Push").performClick()
        composeRule.onNodeWithText("Day A").performClick()
        // Without predefined sets the button offers to add them.
        composeRule.onNodeWithTag(exerciseSetsTag(entry)).assertTextEquals("Add sets")

        // Add: 100 kg × 5, then a second set from the same fields (they keep their values).
        composeRule.onNodeWithContentDescription("Add predefined sets to Bench Press").performClick()
        composeRule.onNodeWithText("No sets yet", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("100")
        composeRule.onNodeWithContentDescription("Reps").performTextReplacement("5")
        composeRule.onNodeWithText("Add").performClick()
        composeRule.onNodeWithContentDescription("Reps").performTextReplacement("3")
        composeRule.onNodeWithText("Add").performClick()
        composeRule.onNodeWithText("100 kg × 3").assertIsDisplayed()
        assertEquals(
            listOf(PredefinedSetValues(100.0, 5), PredefinedSetValues(100.0, 3)),
            stored().map { it.values },
        )

        // Change the first set's weight to blank: an emptied field.
        composeRule.onNodeWithText("100 kg × 5").performClick()
        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("")
        composeRule.onNodeWithText("Update").performClick()
        composeRule.onNodeWithText("– × 5").assertIsDisplayed()
        assertEquals(PredefinedSetValues(reps = 5), stored().first().values)

        // Drag the second set above the first: one write.
        val (first, second) = stored().map { it.id }
        routines.reorders.clear()
        dragUpOneRow(
            composeRule.onNodeWithTag(predefinedSetDragHandleTag(second), useUnmergedTree = true),
            composeRule.onNodeWithTag(predefinedSetDragHandleTag(first), useUnmergedTree = true),
        )
        assertEquals(listOf(second, first), stored().map { it.id })
        assertEquals(1, routines.reorders.size)

        // Delete the blank-weight set after confirming.
        composeRule.onNodeWithText("– × 5").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        dialogButton("Delete").performClick()
        composeRule.onNodeWithText("– × 5").assertDoesNotExist()
        assertEquals(listOf(second), stored().map { it.id })

        // Back on the day: the count.
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("1 set").assertIsDisplayed()
    }

    /** A routine "Upper" with the day "Day A" and [exercises] in it, each with its predefined sets; the day's id. */
    private fun upperDay(vararg exercises: Pair<Long, List<PredefinedSetValues>>): Long =
        runBlocking {
            val routineId = routines.addRoutine(Routine(name = "Upper"))
            val dayId = routines.addDay(routineId, "Day A")!!
            routines.addExercisesToDay(dayId, exercises.map { it.first })
            routines.observeDayExercises(dayId).first().zip(exercises).forEach { (entry, planned) ->
                planned.second.forEach { routines.addPredefinedSet(entry.id, it) }
            }
            dayId
        }

    private fun openDay() {
        openRoutines()
        composeRule.onNodeWithText("Upper").performClick()
        composeRule.onNodeWithText("Day A").performClick()
    }

    private val tuesday = LocalDate.of(2026, 12, 1)

    private fun setsOn(date: LocalDate) =
        workouts.allSets.filter { it.date == date }.sortedWith(compareBy({ it.exercisePosition }, { it.order }))

    @Test
    fun `an exercise opens its training screen on the day selected at home, its sets button its predefined sets`() {
        upperDay(bench.id to emptyList())
        setContent()
        composeRule.onNodeWithContentDescription("Previous day").performClick()
        openDay()

        composeRule.onNodeWithText("Bench Press").performClick()
        composeRule.onNodeWithText("Training ${bench.id} on 2026-12-01").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithContentDescription("Add predefined sets to Bench Press").performClick()
        composeRule.onNodeWithText("No sets yet", substring = true).assertIsDisplayed()
    }

    @Test
    fun `log all warns, reviews the sets, blocks a missing value and logs after the day's own sets`() {
        val dayId =
            upperDay(bench.id to listOf(PredefinedSetValues(100.0, 5)), squat.id to listOf(PredefinedSetValues.Blank))
        runBlocking { workouts.addSet(WorkoutSet(exerciseId = bench.id, date = tuesday, weightKg = 60.0, reps = 10)) }
        setContent()
        composeRule.onNodeWithContentDescription("Previous day").performClick()
        openDay()

        // The day already has the bench press: asked first.
        composeRule.onNodeWithText("Log all").performClick()
        composeRule.onNodeWithText("already has 1 of this day's exercises", substring = true).assertIsDisplayed()
        dialogButton("Log anyway").performClick()

        // The review names the day; the squat's set has no value to log, which blocks logging.
        composeRule.onNodeWithText("Log to ${dayLabel(tuesday, Locale.getDefault())}").assertIsDisplayed()
        composeRule.onNodeWithText("A value is missing", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Log 2 sets").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Log Squat").performClick()
        composeRule.onNodeWithText("Log 1 set").assertIsEnabled()

        // Change the bench press set's reps for this log only.
        composeRule.onNodeWithTag(logSetTag(0, 0)).performClick()
        composeRule.onNodeWithText("Set 1 of Bench Press").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reps").performTextReplacement("6")
        dialogButton("Done").performClick()
        composeRule.onNodeWithText("100 kg × 6").assertIsDisplayed()

        composeRule.onNodeWithText("Log 1 set").performClick()

        // Home on that day, the logged set after the one already there, not completed.
        composeRule.onNodeWithText("Log 1 set").assertDoesNotExist()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        val day = setsOn(tuesday)
        assertEquals(listOf(60.0 to 10, 100.0 to 6), day.map { it.weightKg to it.reps })
        assertTrue(day.none { it.isCompleted })
        val planned = runBlocking { routines.observeDayPredefinedSets(dayId).first() }
        assertEquals("the routine keeps its own values", PredefinedSetValues(100.0, 5), planned.first().values)
    }

    @Test
    fun `two routine exercises grouped into a superset are logged as a superset`() {
        val dayId =
            upperDay(
                bench.id to listOf(PredefinedSetValues(100.0, 5)),
                squat.id to listOf(PredefinedSetValues(140.0, 3)),
            )
        setContent()
        openDay()

        composeRule.onNodeWithText("Bench Press").performTouchInput { longClick() }
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Squat").performClick()
        composeRule.onNodeWithText("Superset").performClick()
        dialogButton("Create").performClick()

        val superset = runBlocking { routines.observeDaySupersets(dayId).first().single() }
        assertEquals("Superset 1", superset.name)
        composeRule.onNodeWithTag(supersetHeaderTag(superset.id)).assertIsDisplayed()
        composeRule.onNodeWithText("Log all").performClick()
        composeRule.onNodeWithTag(supersetHeaderTag(superset.id)).assertIsDisplayed()
        composeRule.onNodeWithText("Log 2 sets").performClick()

        composeRule.onNodeWithText("Log 2 sets").assertDoesNotExist()
        val today = LocalDate.of(2026, 12, 2)
        val logged = workouts.supersetsOn(today).single()
        assertEquals("Superset 1", logged.name)
        assertEquals(superset.color, logged.color)
        assertEquals(listOf(bench.id, squat.id), logged.exerciseIds)
        assertEquals(listOf(bench.id, squat.id), setsOn(today).map { it.exerciseId })
    }
}
