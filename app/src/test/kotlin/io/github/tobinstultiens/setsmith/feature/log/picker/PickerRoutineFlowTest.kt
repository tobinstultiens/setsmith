package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.CountLoggedRoutineExercisesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.LogPlannedRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveRoutineContentsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ResolveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.routines.LogRoutineDayViewModel
import io.github.tobinstultiens.setsmith.feature.routines.PredefinedSetsViewModel
import io.github.tobinstultiens.setsmith.feature.routines.RoutineViewModel
import io.github.tobinstultiens.setsmith.feature.routines.RoutineViewModels
import io.github.tobinstultiens.setsmith.navigation.ExerciseListMode
import io.github.tobinstultiens.setsmith.navigation.LogRoutineDayKey
import io.github.tobinstultiens.setsmith.navigation.PlaceholderScreen
import io.github.tobinstultiens.setsmith.navigation.RoutineExerciseKey
import io.github.tobinstultiens.setsmith.navigation.RoutinesKey
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.navigation.openFromDrawer
import io.github.tobinstultiens.setsmith.shared.dayLabel
import io.github.tobinstultiens.setsmith.shared.routineDayTag
import io.github.tobinstultiens.setsmith.shared.routineLogAllTag
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.util.Locale

/** The exercise picker's routine view (GAP-06), through the app's navigation as it is wired in `SetsmithNavDisplay`. */
@RunWith(RobolectricTestRunner::class)
class PickerRoutineFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val restoration = StateRestorationTester(composeRule)
    private val settings = FakeSettingsRepository()
    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt(), position = 0)
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt(), position = 1)
    private val bench = Exercise(id = 10, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val fly = Exercise(id = 11, name = "Cable Fly", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 12, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val categories = FakeCategoryRepository(listOf(chest, legs))
    private val exercises = FakeExerciseRepository(listOf(bench, fly, squat))
    private val workouts = FakeWorkoutRepository()
    private val routines = FakeRoutineRepository(exerciseExists = { exercises.getExercise(it) != null })
    private val orderedCategories = ObserveCategoriesInOrderUseCase(categories, settings)
    private val exercisesById = listOf(bench, fly, squat).associateBy { it.id }
    private val transfers = FakeWorkoutTransferRepository(workouts) { id -> exercisesById[id]?.type }
    private val today = LocalDate.of(2026, 12, 2)

    /** When set, a picker's ViewModel gets the stored routine only once this completes. */
    private var slowRoutine: CompletableDeferred<Long?>? = null

    private var upperId = 0L
    private var lowerId = 0L

    /** "Upper Lower" with two days and "Push Pull" without any, unless a test starts with no routine at all. */
    private fun givenRoutines() =
        runBlocking {
            val routineId = routines.addRoutine(Routine(name = "Upper Lower"))
            routines.addRoutine(Routine(name = "Push Pull"))
            upperId = routines.addDay(routineId, "Day A")!!
            lowerId = routines.addDay(routineId, "Day B")!!
            routines.addExercisesToDay(upperId, listOf(bench.id, fly.id))
            routines.addExercisesToDay(lowerId, listOf(squat.id))
            val benchEntry = routines.observeDayExercises(upperId).first().first()
            routines.addPredefinedSet(benchEntry.id, PredefinedSetValues(100.0, 5))
            routines.addPredefinedSet(benchEntry.id, PredefinedSetValues(100.0, 5))
        }

    private val routineViewModels =
        object : RoutineViewModels {
            @Composable
            override fun routine(key: RoutinesKey): RoutineViewModel = error("not opened here")

            @Composable
            override fun exercise(key: RoutineExerciseKey): PredefinedSetsViewModel = error("not opened here")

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

    /** The picker's routine view on [date], wired as the app wires it. */
    private fun routineViewModel(
        date: LocalDate,
        savedState: SavedStateHandle,
    ) = PickerRoutineViewModel(
        date,
        savedState,
        routines,
        ObserveRoutineContentsUseCase(routines, routines, routines, routines),
        exercises,
        categories,
        CountLoggedRoutineExercisesUseCase(routines, workouts),
        slowRoutine?.let { stored ->
            object : SettingsRepository by settings {
                override val pickerRoutineId = flow { emit(stored.await()) }
            }
        } ?: settings,
    )

    private fun setContent() {
        val home =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                settings,
                workouts,
                exercises,
                categories,
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts),
            )
        restoration.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                    // As the app's own wiring: the routine view only when adding to a day; both ViewModels belong
                    // to the picker's entry.
                    picker = { key, onChoose, onBack, onNavigate ->
                        ExercisePickerRoute(
                            date = key.date,
                            onExerciseChosen = onChoose,
                            onNavigate = onNavigate,
                            onBack = onBack,
                            mode = key.mode,
                            viewModel =
                                viewModel {
                                    ExercisePickerViewModel(
                                        createSavedStateHandle(),
                                        orderedCategories,
                                        exercises,
                                        settings,
                                    )
                                },
                            routineViewModel =
                                if (key.mode == ExerciseListMode.ADD_TO_DAY) {
                                    viewModel { routineViewModel(LocalDate.parse(key.date), createSavedStateHandle()) }
                                } else {
                                    null
                                },
                        )
                    },
                    // The real training screen needs Hilt; a stand-in says which exercise and day it was opened on.
                    training = { key, onBack, _ ->
                        PlaceholderScreen("Training ${key.exerciseId} on ${key.date}", onBack)
                    },
                    routines = routineViewModels,
                )
            }
        }
    }

    private fun openPicker() {
        setContent()
        composeRule.onNodeWithContentDescription("Add exercise").performClick()
    }

    /** The title of the picker, the button that opens the menu, while the menu is closed. */
    private fun title(name: String) = composeRule.onNode(hasText(name) and hasClickAction())

    private fun chooseRoutine(name: String) {
        title("All exercises").performClick()
        composeRule.onNodeWithText(name).performClick()
    }

    private fun dialogButton(text: String) = composeRule.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun SemanticsNodeInteraction.isSelected() =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true

    @Test
    fun `the title menu lists all exercises and the routines in order, the current one marked`() {
        givenRoutines()
        openPicker()

        composeRule.onNodeWithText("Chest").assertIsDisplayed()
        title("All exercises").performClick()
        composeRule.onNodeWithTag(PICKER_ALL_EXERCISES_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Push Pull").assertIsDisplayed()
        composeRule.onNodeWithText("Upper Lower").assertIsDisplayed()
        val tops =
            listOf("Push Pull", "Upper Lower").map {
                composeRule
                    .onNodeWithText(it)
                    .fetchSemanticsNode()
                    .boundsInRoot.top
            }
        assertEquals(tops.sorted(), tops)
        assertEquals(true, composeRule.onNodeWithTag(PICKER_ALL_EXERCISES_TAG).isSelected())
        assertEquals(false, composeRule.onNode(hasText("Upper Lower") and hasClickAction()).isSelected())

        composeRule.onNodeWithText("Upper Lower").performClick()
        title("Upper Lower").performClick()
        // The menu is open again: the routine listed is the marked one, all exercises no longer.
        val marked =
            composeRule
                .onAllNodes(hasText("Upper Lower"))
                .fetchSemanticsNodes()
                .any { it.config.getOrNull(SemanticsProperties.Selected) == true }
        assertEquals(true, marked)
        assertEquals(false, composeRule.onNodeWithTag(PICKER_ALL_EXERCISES_TAG).isSelected())
    }

    @Test
    fun `with no routine the menu lists only all exercises`() {
        openPicker()

        title("All exercises").performClick()

        composeRule.onNodeWithTag(PICKER_ALL_EXERCISES_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Upper Lower").assertDoesNotExist()
        composeRule.onNodeWithText("Push Pull").assertDoesNotExist()
    }

    @Test
    fun `a chosen routine lists its days as blocks with set counts and Log all, without categories`() {
        givenRoutines()
        openPicker()

        chooseRoutine("Upper Lower")

        title("Upper Lower").assertIsDisplayed()
        composeRule.onNodeWithTag(routineDayTag(upperId)).assertIsDisplayed()
        composeRule.onNodeWithTag(routineDayTag(lowerId)).assertIsDisplayed()
        composeRule.onNodeWithText("Day A").assertIsDisplayed()
        composeRule.onNodeWithText("2 sets").assertIsDisplayed()
        composeRule.onAllNodesWithText("No sets yet").assertCountEquals(2)
        composeRule.onNodeWithTag(routineLogAllTag(upperId)).assertIsDisplayed()
        composeRule.onNodeWithTag(routineLogAllTag(lowerId)).assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertDoesNotExist()
        // The add action and the overflow stay, as does the search field and its hint.
        composeRule.onNodeWithContentDescription("New exercise").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed()
        composeRule.onNodeWithText("Search exercises").assertIsDisplayed()
    }

    @Test
    fun `a routine without days says so`() {
        givenRoutines()
        openPicker()

        chooseRoutine("Push Pull")

        composeRule.onNodeWithText("This routine has no days yet.").assertIsDisplayed()
    }

    @Test
    fun `tapping an exercise of the routine opens it for the day being edited, as the routine screen does`() {
        givenRoutines()
        openPicker()
        chooseRoutine("Upper Lower")

        composeRule.onNodeWithText("Bench Press").performClick()

        composeRule.onNodeWithText("Training ${bench.id} on 2026-12-02").assertIsDisplayed()
    }

    @Test
    fun `Log all opens the review for the day being edited`() {
        givenRoutines()
        openPicker()
        chooseRoutine("Upper Lower")

        composeRule.onNodeWithTag(routineLogAllTag(upperId)).performClick()

        composeRule.onNodeWithText("Log to ${dayLabel(today, Locale.getDefault())}").assertIsDisplayed()
        composeRule.onNodeWithText("Log 2 sets").assertIsDisplayed()
    }

    @Test
    fun `Log all asks first when the day already has some of the exercises`() {
        givenRoutines()
        runBlocking { workouts.addSet(WorkoutSet(exerciseId = bench.id, date = today, weightKg = 60.0, reps = 10)) }
        openPicker()
        chooseRoutine("Upper Lower")

        composeRule.onNodeWithTag(routineLogAllTag(upperId)).performClick()
        composeRule.onNodeWithText("already has 1 of this day's exercises", substring = true).assertIsDisplayed()
        dialogButton("Log anyway").performClick()

        composeRule.onNodeWithText("Log to ${dayLabel(today, Locale.getDefault())}").assertIsDisplayed()
    }

    @Test
    fun `search works within the chosen routine and hides the days without a match`() {
        givenRoutines()
        openPicker()
        chooseRoutine("Upper Lower")

        composeRule.onNodeWithText("Search exercises").performTextInput("squ")

        composeRule.onNodeWithText("Squat").assertIsDisplayed()
        composeRule.onNodeWithText("Day B").assertIsDisplayed()
        composeRule.onNodeWithText("Day A").assertDoesNotExist()
        composeRule.onNodeWithText("Bench Press").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("New exercise").assertIsDisplayed()
    }

    @Test
    fun `a search without a match says so`() {
        givenRoutines()
        openPicker()
        chooseRoutine("Upper Lower")

        composeRule.onNodeWithText("Search exercises").performTextInput("deadlift")

        composeRule.onNodeWithText("No exercises found.").assertIsDisplayed()
    }

    @Test
    fun `back leaves the search first, then the picker`() {
        givenRoutines()
        openPicker()
        chooseRoutine("Upper Lower")
        composeRule.onNodeWithText("Search exercises").performTextInput("squ")

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Day A").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
    }

    @Test
    fun `the choice survives rotation and coming back from the review, and a picker opened anew starts on it`() {
        givenRoutines()
        openPicker()
        chooseRoutine("Upper Lower")

        restoration.emulateSavedInstanceStateRestore()
        title("Upper Lower").assertIsDisplayed()
        composeRule.onNodeWithText("Day A").assertIsDisplayed()

        composeRule.onNodeWithTag(routineLogAllTag(lowerId)).performClick()
        composeRule.onNodeWithText("Log to ${dayLabel(today, Locale.getDefault())}").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        title("Upper Lower").assertIsDisplayed()
        composeRule.onNodeWithText("Day A").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Start new workout").performClick()
        title("Upper Lower").assertIsDisplayed()
        composeRule.onNodeWithText("Day A").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertDoesNotExist()
    }

    @Test
    fun `after choosing All exercises again a picker opened anew starts on them`() {
        givenRoutines()
        openPicker()
        chooseRoutine("Upper Lower")
        title("Upper Lower").performClick()
        composeRule.onNodeWithTag(PICKER_ALL_EXERCISES_TAG).performClick()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Start new workout").performClick()

        title("All exercises").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()
    }

    @Test
    fun `while the stored choice is being read no exercises are listed, and Back leaves the picker`() {
        givenRoutines()
        slowRoutine = CompletableDeferred()
        openPicker()

        composeRule.onNodeWithText("Chest").assertDoesNotExist()
        composeRule.onNodeWithText("All exercises").assertDoesNotExist()
        slowRoutine!!.complete(null)
        composeRule.onNodeWithText("Chest").assertIsDisplayed()
        title("All exercises").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        slowRoutine = CompletableDeferred()
        composeRule.onNodeWithText("Start new workout").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
    }

    @Test
    fun `the exercises of the drawer have no switch, no routine can be chosen`() {
        givenRoutines()
        setContent()

        composeRule.openFromDrawer("Exercises")

        composeRule.onNodeWithText("Chest").assertIsDisplayed()
        composeRule.onNode(hasText("Exercises") and hasClickAction()).assertDoesNotExist()
        composeRule.onNodeWithText("All exercises").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("New exercise").assertIsDisplayed()
        assertEquals(1, composeRule.onAllNodesWithContentDescription("More options").fetchSemanticsNodes().size)
    }
}
