package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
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
import io.github.tobinstultiens.setsmith.core.domain.usecase.LogPlannedRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ResolveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SavePredefinedSetUseCase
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
import io.github.tobinstultiens.setsmith.navigation.RoutineExerciseKey
import io.github.tobinstultiens.setsmith.navigation.RoutinesKey
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.navigation.openFromDrawer
import io.github.tobinstultiens.setsmith.shared.dayLabel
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
            override fun routine(key: RoutinesKey) =
                viewModel(key = key.toString()) {
                    RoutineViewModel(
                        key,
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
                        createSavedStateHandle(),
                    )
                }

            @Composable
            override fun exercise(key: RoutineExerciseKey) =
                viewModel(key = key.toString()) {
                    PredefinedSetsViewModel(
                        key,
                        routines,
                        routines,
                        routines,
                        routines,
                        exercises,
                        settings,
                        SavePredefinedSetUseCase(routines, settings),
                        createSavedStateHandle(),
                    )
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
                        LogPlannedRoutineDayUseCase(transfers, exercises, settings),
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
        composeRule.openFromDrawer("Routines")
    }

    private fun dialogButton(text: String) = composeRule.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun menu(item: String) {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText(item).performClick()
    }

    /** The title of the routine screen (the button that opens the list of routines) while that list is closed. */
    private fun title(name: String) = composeRule.onNode(hasText(name) and hasClickAction())

    private fun edit() = composeRule.onNodeWithContentDescription("Edit routine").performClick()

    private fun done() = composeRule.onNodeWithContentDescription("Done editing").performClick()

    private fun addDay(name: String) {
        composeRule.onNodeWithText("Add day").performClick()
        composeRule.onNodeWithTag(DAY_NAME_TAG).performTextInput(name)
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.waitForIdle()
    }

    /** Adds an exercise to the day shown [index]th through the picker. */
    private fun pickExercise(
        index: Int,
        category: String,
        exercise: String,
    ) {
        composeRule.onAllNodesWithText("Add exercise")[index].performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithText(category).performClick()
        composeRule.onNodeWithText(exercise).performClick()
    }

    /** Presses and holds [item], then drags it up by one row: to where [above] is. */
    private fun holdAndDragUp(
        item: SemanticsNodeInteraction,
        above: SemanticsNodeInteraction,
    ) {
        val distance = item.fetchSemanticsNode().boundsInRoot.top - above.fetchSemanticsNode().boundsInRoot.top
        item.performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 200)
            val step = (distance + viewConfiguration.touchSlop) / 20
            repeat(20) { moveBy(Offset(0f, -step)) }
            up()
        }
        composeRule.waitForIdle()
    }

    private fun tagged(tag: String) = composeRule.onNodeWithTag(tag, useUnmergedTree = true)

    private suspend fun routineNamed(name: String) =
        routines
            .observeRoutines()
            .first()
            .map { it.routine }
            .single { it.name == name }

    // The ViewModels write on the main thread: what a tap stored is read once the UI is idle.
    private suspend fun dayNames(routineId: Long): List<String> {
        composeRule.waitForIdle()
        return routines.observeDays(routineId).first().map { it.day.name }
    }

    private suspend fun exerciseIdsOf(dayId: Long): List<Long> {
        composeRule.waitForIdle()
        return routines.observeDayExercises(dayId).first().map { it.exerciseId }
    }

    @Test
    fun `no routine offers to create one, and a new routine opens in edit mode`() {
        setContent()
        openRoutines()
        composeRule.onNodeWithText("No routines yet", substring = true).assertIsDisplayed()

        composeRule.onNodeWithText("New routine").performClick()
        composeRule.onNodeWithTag(ROUTINE_NAME_TAG).performTextInput("Push")
        composeRule.onNodeWithTag(ROUTINE_NOTES_TAG).performTextInput("Heavy first")
        composeRule.onNodeWithContentDescription("Save").performClick()

        composeRule.onNodeWithText("Push").assertIsDisplayed()
        composeRule.onNodeWithText("Heavy first").assertIsDisplayed()
        composeRule.onNodeWithText("No days yet", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Editing.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Done editing").assertIsDisplayed()
    }

    @Test
    fun `build a routine in edit mode with days, exercises from the picker, reorder by press and hold, move, rename`() {
        setContent()
        openRoutines()
        composeRule.onNodeWithText("New routine").performClick()
        composeRule.onNodeWithTag(ROUTINE_NAME_TAG).performTextInput("Push")
        composeRule.onNodeWithContentDescription("Save").performClick()
        addDay("Day A")
        addDay("Day B")
        val pushId = runBlocking { routineNamed("Push").id }
        assertEquals(listOf("Day A", "Day B"), runBlocking { dayNames(pushId) })
        val (dayA, dayB) = runBlocking { routines.observeDays(pushId).first().map { it.day.id } }

        // Leaving the picker without choosing adds nothing.
        composeRule.onAllNodesWithText("Add exercise")[0].performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(emptyList<Long>(), runBlocking { exerciseIdsOf(dayA) })

        pickExercise(0, "Chest", "Bench Press")
        pickExercise(0, "Legs", "Squat")
        assertEquals(listOf(bench.id, squat.id), runBlocking { exerciseIdsOf(dayA) })
        composeRule.onAllNodesWithText("No sets yet").assertCountEquals(2)

        // Press and hold Squat and drag it above Bench Press: one write.
        val (benchRow, squatRow) = runBlocking { routines.observeDayExercises(dayA).first().map { it.id } }
        routines.reorders.clear()
        holdAndDragUp(tagged(exerciseRowTag(squatRow)), tagged(exerciseRowTag(benchRow)))
        assertEquals(listOf(squat.id, bench.id), runBlocking { exerciseIdsOf(dayA) })
        assertEquals(1, routines.reorders.size)

        // Move Bench Press to Day B from its menu.
        composeRule.onNodeWithContentDescription("Options for Bench Press").performClick()
        composeRule.onNodeWithText("Move to another day").performClick()
        dialogButton("Day B").performClick()
        assertEquals(listOf(squat.id), runBlocking { exerciseIdsOf(dayA) })
        assertEquals(listOf(bench.id), runBlocking { exerciseIdsOf(dayB) })

        // Press and hold Day B and drag it above Day A.
        routines.reorders.clear()
        holdAndDragUp(tagged(dayHeaderTag(dayB)), tagged(dayHeaderTag(dayA)))
        assertEquals(listOf("Day B", "Day A"), runBlocking { dayNames(pushId) })
        assertEquals(1, routines.reorders.size)

        // Rename and delete a day, each with the confirmation of the old day screen.
        composeRule.onNodeWithContentDescription("Options for Day A").performClick()
        composeRule.onNodeWithText("Rename day").performClick()
        composeRule.onNodeWithTag(DAY_NAME_TAG).performTextReplacement("Legs")
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("Legs").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Options for Legs").performClick()
        composeRule.onNodeWithText("Delete day").performClick()
        composeRule.onNodeWithText("1 exercise", substring = true).assertIsDisplayed()
        dialogButton("Delete").performClick()
        assertEquals(listOf("Day B"), runBlocking { dayNames(pushId) })

        // Remove an exercise from its day.
        composeRule.onNodeWithContentDescription("Options for Bench Press").performClick()
        composeRule.onNodeWithText("Remove").performClick()
        composeRule.onNodeWithText("Bench Press").assertDoesNotExist()
        assertEquals(emptyList<Long>(), runBlocking { exerciseIdsOf(dayB) })

        // Name and notes, then Done leaves edit mode.
        composeRule.onNodeWithText("Edit name and notes").performClick()
        composeRule.onNodeWithTag(ROUTINE_NAME_TAG).performTextReplacement("Push A")
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("Push A").assertIsDisplayed()
        done()
        composeRule.onNodeWithText("Edit name and notes").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Edit routine").assertIsDisplayed()
    }

    @Test
    fun `copy and delete routine are in the overflow, the switcher lists the routines and New routine`() {
        upperDay(bench.id to emptyList())
        runBlocking { routines.addRoutine(Routine(name = "Zed")) }
        setContent()
        openRoutines()
        composeRule.onNodeWithText("Upper").assertIsDisplayed()

        // The title switches routines; the shown one is marked.
        title("Upper").performClick()
        composeRule.onNodeWithText("Zed").performClick()
        title("Zed").assertIsDisplayed()
        title("Zed").performClick()
        composeRule.onNodeWithText("New routine").assertIsDisplayed()
        composeRule.onNodeWithText("Upper").performClick()

        // Copy opens the copy with both its day's exercise.
        menu("Copy routine")
        title("Upper (copy)").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        val copy = runBlocking { routineNamed("Upper (copy)") }
        assertEquals(listOf("Day A"), runBlocking { dayNames(copy.id) })

        // Delete the copy after its counts; another routine is shown.
        menu("Delete routine")
        composeRule.onNodeWithText("1 day with 1 exercise", substring = true).assertIsDisplayed()
        dialogButton("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Upper", "Zed"), runBlocking { routines.observeRoutines().first().map { it.routine.name } })
        title("Upper").assertIsDisplayed()

        // New routine from the overflow.
        menu("New routine")
        composeRule.onNodeWithTag(ROUTINE_NAME_TAG).performTextInput("Pull")
        composeRule.onNodeWithContentDescription("Save").performClick()
        title("Pull").assertIsDisplayed()
    }

    @Test
    fun `a day is copied to another routine from its menu, and a snackbar says where it went`() {
        upperDay(bench.id to listOf(PredefinedSetValues(weightKg = 80.0, reps = 5)))
        val zed = runBlocking { routines.addRoutine(Routine(name = "Zed")) }
        setContent()
        openRoutines()
        edit()

        // Dismissing the list copies nothing.
        composeRule.onNodeWithContentDescription("Options for Day A").performClick()
        composeRule.onNodeWithText("Copy to another routine").performClick()
        composeRule.onNodeWithText("Copy Day A to").assertIsDisplayed()
        dialogButton("Cancel").performClick()
        assertEquals(emptyList<String>(), runBlocking { dayNames(zed) })

        composeRule.onNodeWithContentDescription("Options for Day A").performClick()
        composeRule.onNodeWithText("Copy to another routine").performClick()
        // Only the other routine is in the list.
        composeRule.onAllNodes(hasText("Upper") and hasAnyAncestor(isDialog())).assertCountEquals(0)
        dialogButton("Zed").performClick()

        composeRule.onNodeWithText("Day A copied to Zed").assertIsDisplayed()
        // Still on the routine, in edit mode; the other one has the day in full.
        title("Upper").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Done editing").performClick()
        title("Upper").performClick()
        composeRule.onNodeWithText("Zed").performClick()
        composeRule.onNodeWithText("Day A").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("1 set").assertIsDisplayed()
    }

    @Test
    fun `add from workout picks a logged day in the calendar and adds its exercises to the day`() {
        val monday = LocalDate.of(2026, 11, 30)
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = squat.id, date = monday, weightKg = 100.0, reps = 5))
            workouts.addSet(WorkoutSet(exerciseId = bench.id, date = monday, weightKg = 80.0, reps = 8))
            workouts.addSet(WorkoutSet(exerciseId = squat.id, date = monday, weightKg = 100.0, reps = 5))
        }
        val dayId = upperDay(bench.id to emptyList())
        setContent()
        openRoutines()
        edit()

        composeRule.onNodeWithContentDescription("Options for Day A").performClick()
        composeRule.onNodeWithText("Add from workout").performClick()
        composeRule.onNodeWithText("Pick a date").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        composeRule.onNodeWithTag("calendar-day-2026-11-30").performClick()

        composeRule.onNodeWithText("2 exercises added.").assertIsDisplayed()
        assertEquals(listOf(bench.id, squat.id, bench.id), runBlocking { exerciseIdsOf(dayId) })
        composeRule.onNodeWithText("2 sets").assertIsDisplayed()
        composeRule.onNodeWithText("1 set").assertIsDisplayed()
    }

    @Test
    fun `an exercise's predefined sets open from edit mode, are added, changed to blank, reordered and deleted`() {
        val dayId = upperDay(bench.id to emptyList())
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
        composeRule.onNodeWithText("No sets yet").assertIsDisplayed()
        edit()
        composeRule.onNodeWithText("Bench Press").performClick()
        composeRule.onNodeWithText("No sets yet", substring = true).assertIsDisplayed()

        // The plan form (EFF-04): large steppers, the reps as a range, Add and Update under the fields.
        composeRule.onNodeWithContentDescription("Weight (kg)").performTextReplacement("100")
        composeRule.onNodeWithContentDescription("Fewest reps").performTextReplacement("5")
        composeRule.onNodeWithText("Add").performClick()
        composeRule.onNodeWithContentDescription("Fewest reps").performTextReplacement("3")
        composeRule.onNodeWithText("Add").performClick()
        composeRule.onNodeWithText("100 kg × 3 reps").assertIsDisplayed()
        assertEquals(
            listOf(PredefinedSetValues(100.0, 5), PredefinedSetValues(100.0, 3)),
            stored().map { it.values },
        )

        composeRule.onNodeWithText("100 kg × 5 reps").performClick()
        composeRule.onNodeWithContentDescription("Weight (kg)").performTextReplacement("")
        composeRule.onNodeWithText("Update").performClick()
        composeRule.onNodeWithText("– kg × 5 reps").assertIsDisplayed()
        assertEquals(PredefinedSetValues(reps = 5), stored().first().values)

        val (first, second) = stored().map { it.id }
        routines.reorders.clear()
        holdAndDragUp(
            tagged(predefinedSetDragHandleTag(second)),
            tagged(predefinedSetDragHandleTag(first)),
        )
        assertEquals(listOf(second, first), stored().map { it.id })
        assertEquals(1, routines.reorders.size)

        composeRule.onNodeWithText("– kg × 5 reps").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        dialogButton("Delete").performClick()
        composeRule.onNodeWithText("– kg × 5 reps").assertDoesNotExist()
        assertEquals(listOf(second), stored().map { it.id })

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

    private val tuesday = LocalDate.of(2026, 12, 1)

    private fun setsOn(date: LocalDate) =
        workouts.allSets.filter { it.date == date }.sortedWith(compareBy({ it.exercisePosition }, { it.order }))

    @Test
    fun `tapping an exercise opens it for the day selected at home`() {
        upperDay(bench.id to emptyList())
        setContent()
        composeRule.onNodeWithContentDescription("Previous day").performClick()
        openRoutines()

        composeRule.onNodeWithText("Bench Press").performClick()

        composeRule.onNodeWithText("Training ${bench.id} on 2026-12-01").assertIsDisplayed()
    }

    @Test
    fun `log all is two taps, Log all then Save in the review, and lands on the saved workout at home`() {
        val dayId = upperDay(bench.id to listOf(PredefinedSetValues(100.0, 5)))
        setContent()
        openRoutines()

        composeRule.onNodeWithText("Log all").performClick()
        composeRule.onNodeWithText("Log 1 set").performClick()

        composeRule.onNodeWithText("Log 1 set").assertDoesNotExist()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        val today = LocalDate.of(2026, 12, 2)
        assertEquals(listOf(100.0 to 5), setsOn(today).map { it.weightKg to it.reps })
        val planned = runBlocking { routines.observeDayPredefinedSets(dayId).first() }
        assertEquals(PredefinedSetValues(100.0, 5), planned.first().values)
    }

    @Test
    fun `log all warns, reviews the sets, blocks a missing value and logs after the day's own sets`() {
        val dayId =
            upperDay(bench.id to listOf(PredefinedSetValues(100.0, 5)), squat.id to listOf(PredefinedSetValues.Blank))
        runBlocking { workouts.addSet(WorkoutSet(exerciseId = bench.id, date = tuesday, weightKg = 60.0, reps = 10)) }
        setContent()
        composeRule.onNodeWithContentDescription("Previous day").performClick()
        openRoutines()

        // The day already has the bench press: asked first.
        composeRule.onNodeWithText("Log all").performClick()
        composeRule.onNodeWithText("already has 1 of this day's exercises", substring = true).assertIsDisplayed()
        dialogButton("Log anyway").performClick()

        // The review names the day; the squat's set has no value to log, which blocks logging.
        composeRule.onNodeWithText("Log to ${dayLabel(tuesday, Locale.getDefault())}").assertIsDisplayed()
        composeRule.onNodeWithText("A value is missing", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Log 2 sets").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Log Squat").performClick()
        composeRule.onNodeWithText("Log 1 set").assertIsEnabled()

        // Change the bench press set's reps for this log only.
        composeRule.onNodeWithTag(logSetTag(0, 0)).performClick()
        composeRule.onNodeWithText("Set 1 of Bench Press").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reps").performTextReplacement("6")
        dialogButton("Done").performClick()
        composeRule
            .onNodeWithTag(logSetTag(0, 0))
            .assert(hasContentDescription("Log set 1, 100 kg, 6 reps"))
            .assertIsDisplayed()

        composeRule.onNodeWithText("Log 1 set").performClick()

        composeRule.onNodeWithText("Log 1 set").assertDoesNotExist()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        val day = setsOn(tuesday)
        assertEquals(listOf(60.0 to 10, 100.0 to 6), day.map { it.weightKg to it.reps })
        assertTrue(day.none { it.isCompleted })
        val planned = runBlocking { routines.observeDayPredefinedSets(dayId).first() }
        assertEquals("the routine keeps its own values", PredefinedSetValues(100.0, 5), planned.first().values)
    }

    @Test
    fun `two exercises grouped into a superset in edit mode are shown with their name and logged as a superset`() {
        val dayId =
            upperDay(
                bench.id to listOf(PredefinedSetValues(100.0, 5)),
                squat.id to listOf(PredefinedSetValues(140.0, 3)),
            )
        setContent()
        openRoutines()
        edit()

        composeRule.onNodeWithContentDescription("Options for Bench Press").performClick()
        composeRule.onNodeWithText("Superset").performClick()
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Squat").performClick()
        composeRule.onNodeWithText("Superset").performClick()
        dialogButton("Create").performClick()

        val superset = runBlocking { routines.observeDaySupersets(dayId).first().single() }
        assertEquals("Superset 1", superset.name)
        composeRule.onNodeWithTag(supersetHeaderTag(superset.id)).assertIsDisplayed()

        // The name opens its editor.
        composeRule.onNodeWithTag(supersetHeaderTag(superset.id)).performClick()
        composeRule.onNodeWithText("Dissolve", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        done()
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

    @Test
    fun `the old routine list and day screens have no key left`() {
        for (name in listOf("RoutineKey", "RoutineDayKey")) {
            val missing =
                runCatching { Class.forName("io.github.tobinstultiens.setsmith.navigation.$name") }
                    .exceptionOrNull() is ClassNotFoundException
            assertTrue("$name is gone", missing)
        }
    }
}
