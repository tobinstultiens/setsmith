package io.github.tobinstultiens.setsmith.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.ExerciseOverviewRoute
import io.github.tobinstultiens.setsmith.feature.log.training.ExerciseOverviewViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.GraphViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.HistoryViewModel
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarRoute
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarViewModel
import io.github.tobinstultiens.setsmith.feature.progress.records.RecordsRoute
import io.github.tobinstultiens.setsmith.feature.progress.records.RecordsViewModel
import io.github.tobinstultiens.setsmith.feature.progress.statistics.StatisticsRoute
import io.github.tobinstultiens.setsmith.feature.progress.statistics.StatisticsViewModel
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The exercise overview across screens: opened from the exercise picker's menu and from the calendar's day panel,
 * it shows History and Graph, reaches Records, Statistics and the notes, goes to a day, returns to where it was opened,
 * has no Track tab and no way to log, and stores nothing.
 */
@Config(qualifiers = "w411dp-h1200dp")
@RunWith(RobolectricTestRunner::class)
class ExerciseOverviewFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val clock = fixedClock("2026-12-02T12:00:00Z")
    private val settings = FakeSettingsRepository()
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val cardio = Category(id = 2, name = "Cardio", color = 0xFF6D4C41.toInt())
    private val bench =
        Exercise(
            id = 1,
            name = "Bench Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            notes = "Elbows tucked",
        )
    private val run = Exercise(id = 2, name = "Run", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val lonely = Exercise(id = 3, name = "Cable Fly", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, run, lonely), sharedWorkouts = workouts)
    private val categories = FakeCategoryRepository(listOf(chest, cardio))
    private val benchDay = LocalDate.of(2026, 12, 1)
    private val calendarDay = LocalDate.of(2026, 12, 15)

    private fun log(
        exercise: Exercise,
        date: LocalDate,
        weightKg: Double = 0.0,
        reps: Int = 0,
        distanceMetres: Double = 0.0,
        durationSeconds: Long = 0,
    ) = runBlocking {
        workouts.addSet(
            WorkoutSet(
                exerciseId = exercise.id,
                date = date,
                weightKg = weightKg,
                reps = reps,
                distanceMetres = distanceMetres,
                durationSeconds = durationSeconds,
            ),
        )
    }

    private fun logWorkouts() {
        log(bench, benchDay, 80.0, 8)
        log(bench, calendarDay, 82.5, 6)
        log(run, calendarDay, distanceMetres = 5000.0, durationSeconds = 1500)
    }

    /** Everything the database would hold, to compare before and after. */
    private fun stored() =
        listOf(
            workouts.allSets,
            workouts.allComments,
            workouts.workoutTimes.value,
            workouts.allSupersets,
            runBlocking { exercises.observeExercises().first() },
            exercises.writtenUpdates.toList(),
        )

    @Composable
    private fun Calendar(
        key: CalendarKey,
        onGoToDay: (String) -> Unit,
        onPicked: (String) -> Unit,
        onOpenExercise: (Long) -> Unit,
        onBack: () -> Unit,
    ) {
        CalendarRoute(
            key,
            onGoToDay,
            onPicked,
            onOpenExercise,
            onBack,
            remember {
                CalendarViewModel(
                    key,
                    SavedStateHandle(),
                    CurrentDate(clock),
                    settings,
                    workouts,
                    workouts,
                    exercises,
                    ObserveCategoriesInOrderUseCase(categories, settings),
                    FakeSupersetRepository(workouts),
                    FakeWorkoutTimeRepository(workouts),
                )
            },
        )
    }

    @Composable
    private fun Overview(
        key: ExerciseOverviewKey,
        onBack: () -> Unit,
        onNavigate: (NavKey) -> Unit,
        onGoToDay: (String) -> Unit,
    ) {
        val history = FakeExerciseHistoryRepository(workouts)
        ExerciseOverviewRoute(
            key = key,
            recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
            onBack = onBack,
            onNavigate = onNavigate,
            onGoToDay = onGoToDay,
            viewModel = remember { ExerciseOverviewViewModel(key, SavedStateHandle(), exercises, history) },
            historyViewModel = {
                remember {
                    HistoryViewModel(
                        key,
                        SavedStateHandle(),
                        settings,
                        history,
                        exercises,
                        CopySetsUseCase(SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation())),
                        CurrentDate(clock),
                    )
                }
            },
            graphViewModel = { remember { GraphViewModel(key, SavedStateHandle(), settings, exercises, clock) } },
        )
    }

    private fun setContent() {
        val pickerViewModel =
            ExercisePickerViewModel(
                SavedStateHandle(),
                ObserveCategoriesInOrderUseCase(categories, settings),
                exercises,
                settings,
            )
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { key, onNavigate ->
                        Column {
                            Text("Home on ${key.date}")
                            Button(onClick = { onNavigate(AddExerciseKey("2026-12-02")) }) { Text("Open picker") }
                            Button(onClick = { onNavigate(CalendarKey()) }) { Text("Open calendar") }
                        }
                    },
                    picker = { key, onChoose, onBack, onNavigate ->
                        ExercisePickerRoute(
                            date = key.date,
                            onExerciseChosen = onChoose,
                            onNavigate = onNavigate,
                            onBack = onBack,
                            viewModel = pickerViewModel,
                        )
                    },
                    calendar = { key, onGoToDay, onPicked, onOpenExercise, onBack ->
                        Calendar(key, onGoToDay, onPicked, onOpenExercise, onBack)
                    },
                    exerciseOverview = { key, onBack, onNavigate, onGoToDay ->
                        Overview(key, onBack, onNavigate, onGoToDay)
                    },
                    records = { key, onGoToDay, onNavigate, onBack ->
                        RecordsRoute(
                            key = key,
                            onGoToDay = onGoToDay,
                            recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                            onBack = onBack,
                            onNavigate = onNavigate,
                            viewModel = remember { RecordsViewModel(key, SavedStateHandle(), settings, exercises) },
                        )
                    },
                    statistics = { key, onGoToDay, onBack ->
                        StatisticsRoute(
                            key = key,
                            onGoToDay = onGoToDay,
                            onBack = onBack,
                            viewModel =
                                remember { StatisticsViewModel(key, SavedStateHandle(), settings, exercises, clock) },
                        )
                    },
                    training = { _, onBack, _ -> PlaceholderScreen("Training", onBack) },
                )
            }
        }
    }

    private fun openOverviewFromPicker(
        category: String,
        exercise: String,
    ) {
        composeRule.onNodeWithText("Open picker").performClick()
        composeRule.onNodeWithText(category).performClick()
        composeRule.onNodeWithText(exercise).performTouchInput { longClick() }
        composeRule.onNodeWithText("View history").performClick()
    }

    private fun back() = composeRule.onNodeWithContentDescription("Back").performClick()

    @Test
    fun `the overview from the picker's menu shows History, Graph, Records, Statistics and notes and stores nothing`() {
        logWorkouts()
        val before = stored()
        setContent()
        openOverviewFromPicker("Chest", "Bench Press")

        // The overview of the exercise, on its History tab, without picking it for a day: no Track tab, no logging.
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("History").assertIsDisplayed()
        composeRule.onNodeWithText("Graph").assertIsDisplayed()
        composeRule.onNodeWithText("Track").assertDoesNotExist()
        composeRule.onNodeWithText("Save").assertDoesNotExist()
        composeRule.onNodeWithText("Training").assertDoesNotExist()
        // The same list as the training screen's, with day headers and set columns, but nothing to select.
        composeRule.onNodeWithText("Tuesday, December 1").assertIsDisplayed()
        composeRule.onNodeWithText("1 set · 640 kg").assertIsDisplayed()
        val set = composeRule.onNodeWithContentDescription("1, 80 kg, 8 reps", substring = true)
        set.assertIsDisplayed()
        // Pressing and holding starts no selection and is no click; TalkBack has no "Select".
        set.performTouchInput { longClick() }
        composeRule.onNodeWithText("1 selected").assertDoesNotExist()
        composeRule.onNodeWithText("Copy").assertDoesNotExist()
        composeRule.onNodeWithText("Volume: 640 kg").assertDoesNotExist()
        assertEquals(null, set.fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions))
        // A set can be looked at, not edited.
        set.performClick()
        composeRule.onNodeWithText("Volume: 640 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Edit set").assertDoesNotExist()
        composeRule.onNodeWithText("Close").performClick()

        composeRule.onNodeWithText("Graph").performClick()
        // The graph's controls: the metric dropdown, the options and the range row.
        composeRule.onNodeWithContentDescription("Graph: Estimated 1RM, change").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Graph options", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("All").assertIsDisplayed()

        // The trophy opens the records; their menu leads to the statistics, which keep the latest day.
        composeRule.onNodeWithContentDescription("Records").performClick()
        composeRule.onNodeWithText("Records: Bench Press").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Statistics").performClick()
        composeRule.onNodeWithText("Statistics: Bench Press").assertIsDisplayed()
        // The latest day is 15 December, so "this workout" is that day and is offered.
        composeRule.onNodeWithText("This workout").performScrollTo().performClick()
        composeRule.onNodeWithText("Dec 15, 2026").assertIsDisplayed()
        back()
        back()

        composeRule.onNodeWithContentDescription("Notes (this exercise has notes)").performClick()
        composeRule.onNodeWithText("Elbows tucked").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()

        // Back returns to the picker; nothing was chosen for the day and nothing was stored.
        back()
        composeRule.onNodeWithText("Cable Fly").assertIsDisplayed()
        composeRule.onNodeWithText("Training").assertDoesNotExist()
        assertEquals(before, stored())
    }

    @Test
    fun `Go to day opens the home screen on that day`() {
        logWorkouts()
        setContent()
        openOverviewFromPicker("Chest", "Bench Press")

        // Newest first: the 15th, then the 1st. The header of a day opens its totals with "Go to day".
        composeRule.onNodeWithText("Tuesday, December 1").performClick()
        composeRule.onNodeWithText("Volume: 640 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Go to day").performClick()

        composeRule.onNodeWithText("Home on 2026-12-01").assertIsDisplayed()
    }

    @Test
    fun `from the calendar's day panel the overview opens and Back returns to the calendar`() {
        logWorkouts()
        val before = stored()
        setContent()
        composeRule.onNodeWithText("Open calendar").performClick()
        composeRule.onNodeWithTag("calendar-day-2026-12-15").performClick()
        composeRule.onNodeWithText("Open day").assertIsDisplayed()

        // TalkBack announces what the tap does.
        composeRule
            .onNode(
                SemanticsMatcher("clicks with the label View history of Bench Press") {
                    it.config.getOrNull(SemanticsActions.OnClick)?.label == "View history of Bench Press"
                },
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").performClick()

        composeRule.onNodeWithText("Track").assertDoesNotExist()
        composeRule.onNodeWithText("Graph").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("1, 82.5 kg, 6 reps", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("1, 80 kg, 8 reps", substring = true).assertIsDisplayed()

        back()
        composeRule.onNodeWithText("December 2026", substring = true).assertIsDisplayed()
        assertEquals(before, stored())
    }

    @Test
    fun `a time and distance exercise has statistics but no records`() {
        logWorkouts()
        setContent()
        openOverviewFromPicker("Cardio", "Run")

        // No records for this type: the trophy opens the statistics, and there is no menu.
        composeRule.onNodeWithContentDescription("More options").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Records").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Statistics").assertIsDisplayed()
    }

    @Test
    fun `an exercise that was never logged shows the empty history and statistics without a workout period`() {
        setContent()
        openOverviewFromPicker("Chest", "Cable Fly")

        composeRule.onNodeWithText("No history yet").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Records").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Statistics").performClick()
        composeRule.onNodeWithText("Statistics: Cable Fly").assertIsDisplayed()
        composeRule.onNodeWithText("Week").assertIsDisplayed()
        composeRule.onNodeWithText("This workout").assertDoesNotExist()
    }
}
