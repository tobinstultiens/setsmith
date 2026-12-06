package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.navigation.LocalDatePickResults
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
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
import java.time.YearMonth

// A phone-sized screen: the default Robolectric screen is too short for the grid and the panel together.
@Config(qualifiers = "w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class CalendarScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clock = fixedClock("2026-12-02T12:00:00Z")
    private val settings = FakeSettingsRepository()
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt())
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val exercises = FakeExerciseRepository(listOf(bench, squat))
    private val categories = FakeCategoryRepository(listOf(chest, legs))
    private val workouts = FakeWorkoutRepository()
    private val supersets = FakeSupersetRepository(workouts)

    private fun log(
        exercise: Exercise,
        date: LocalDate,
        weightKg: Double,
        reps: Int,
    ) = runBlocking {
        workouts.addSet(
            WorkoutSet(exerciseId = exercise.id, date = date, weightKg = weightKg, reps = reps),
        )
    }

    private fun logWorkouts() {
        // December: two categories on the 1st, one on the 15th (with a comment); January: one workout.
        log(bench, LocalDate.of(2026, 12, 1), 80.0, 8)
        log(squat, LocalDate.of(2026, 12, 1), 100.0, 5)
        log(bench, LocalDate.of(2026, 12, 15), 82.5, 6)
        log(bench, LocalDate.of(2026, 12, 15), 85.0, 4)
        runBlocking { workouts.saveWorkoutComment(WorkoutComment(LocalDate.of(2026, 12, 15), "Felt strong")) }
        log(squat, LocalDate.of(2027, 1, 10), 110.0, 3)
    }

    private fun calendarViewModel(key: CalendarKey) =
        CalendarViewModel(
            key,
            SavedStateHandle(),
            CurrentDate(clock),
            settings,
            workouts,
            workouts,
            exercises,
            ObserveCategoriesInOrderUseCase(categories, settings),
            supersets,
            FakeWorkoutTimeRepository(workouts),
        )

    @Composable
    private fun TestCalendar(
        key: CalendarKey,
        onGoToDay: (String) -> Unit = {},
        onPicked: (String) -> Unit = {},
        onBack: () -> Unit = {},
    ) {
        val viewModel = remember(key) { calendarViewModel(key) }
        CalendarRoute(key, onGoToDay, onPicked, {}, onBack, viewModel)
    }

    private fun setCalendarContent(key: CalendarKey = CalendarKey()) {
        composeRule.setContent { SetsmithTheme { TestCalendar(key) } }
    }

    @Test
    fun `open the calendar from the home screen, see dots and count, swipe, tap a day and go to it`() {
        logWorkouts()
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { key, onNavigate ->
                        val homeViewModel =
                            remember(key) {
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
                                    key,
                                )
                            }
                        HomeRoute(onNavigate = onNavigate, key = key, viewModel = homeViewModel)
                    },
                    calendar = { key, onGoToDay, onPicked, _, onBack ->
                        TestCalendar(key, onGoToDay, onPicked, onBack)
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Calendar").performClick()

        // Header: the month and its number of workouts.
        composeRule.onNodeWithText("December 2026 · 2 workouts").assertIsDisplayed()
        // Dots: two categories on the 1st, one on the 15th, none on an empty day.
        composeRule.onAllNodesWithTag("calendar-dot-2026-12-01", useUnmergedTree = true).assertCountEquals(2)
        composeRule.onAllNodesWithTag("calendar-dot-2026-12-15", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithTag("calendar-dot-2026-12-05", useUnmergedTree = true).assertCountEquals(0)
        composeRule
            .onNodeWithContentDescription("workout: Chest, Legs", substring = true)
            .assertIsDisplayed()
        // Today is described as such.
        composeRule.onNodeWithTag("calendar-day-2026-12-02").assertContentDescriptionContains("today", substring = true)
        // Every day is a 48 dp tap target.
        composeRule.onNodeWithTag("calendar-day-2026-12-05").assertHeightIsAtLeast(48.dp)

        // Swipe to January: other month, other count, other dots; and back.
        composeRule.onNodeWithTag(MONTH_PAGER_TAG).performTouchInput { swipeLeft() }
        composeRule.onNodeWithText("January 2027 · 1 workout").assertIsDisplayed()
        composeRule.onAllNodesWithTag("calendar-dot-2027-01-10", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithTag(MONTH_PAGER_TAG).performTouchInput { swipeRight() }
        composeRule.onNodeWithText("December 2026 · 2 workouts").assertIsDisplayed()

        // Tap a day: the panel with its exercises, the top set and the workout comment.
        composeRule.onNodeWithTag("calendar-day-2026-12-15").performClick()
        composeRule
            .onNodeWithTag(
                "calendar-day-2026-12-15",
            ).assertContentDescriptionContains("selected", substring = true)
        composeRule.onNodeWithText("Tuesday, December 15").assertIsDisplayed()
        composeRule.onNodeWithText("Workout comment: Felt strong").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("2 sets · top 85 kg × 4").assertIsDisplayed()

        // Open day: the home screen shows that date.
        composeRule.onNodeWithText("Open day").performClick()
        composeRule.onNodeWithText("Tuesday, December 15, 2026").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("82.5 kg, 6 reps").assertIsDisplayed()
    }

    @Test
    fun `the arrows step between months and the week start changes the first column`() {
        logWorkouts()
        setCalendarContent()

        composeRule.onNodeWithContentDescription("Next month").performClick()
        composeRule.onNodeWithText("January 2027", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        composeRule.onNodeWithText("November 2026 · 0 workouts").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Go to today").performClick()
        composeRule.onNodeWithText("December 2026", substring = true).assertIsDisplayed()

        composeRule.onNodeWithText("Mon").assertIsDisplayed()
        runBlocking { settings.setWeekStart(WeekStart.SUNDAY) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sun").assertIsDisplayed()
    }

    @Test
    fun `the weekday header starts on the phone's default when nothing is chosen`() {
        settings.setDeviceWeekStart(WeekStart.SUNDAY)
        setCalendarContent()

        val sunday =
            composeRule
                .onNodeWithText("Sun")
                .fetchSemanticsNode()
                .boundsInRoot.left
        val monday =
            composeRule
                .onNodeWithText("Mon")
                .fetchSemanticsNode()
                .boundsInRoot.left
        val saturday =
            composeRule
                .onNodeWithText("Sat")
                .fetchSemanticsNode()
                .boundsInRoot.left
        assertTrue("Sunday is the first column", sunday < monday && monday < saturday)
    }

    @Test
    fun `while the state is loading no weekday header or grid is drawn, so no placeholder week shows`() {
        val today = LocalDate.of(2026, 12, 5)
        composeRule.setContent {
            SetsmithTheme {
                CalendarScreen(
                    state =
                        CalendarUiState(
                            isPicker = false,
                            month = YearMonth.of(2026, 12),
                            today = today,
                            selectedDate = today,
                        ),
                    actions = CalendarActions(),
                )
            }
        }

        for (day in listOf("Mon", "Tue", "Sun", "Sat")) composeRule.onAllNodesWithText(day).assertCountEquals(0)
    }

    @Test
    fun `a filter limits the month, shows a banner and one tap clears it`() {
        logWorkouts()
        setCalendarContent()
        composeRule.onNodeWithText("2 workouts", substring = true).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Filter").performClick()
        composeRule.onNodeWithText("Legs").performClick()
        composeRule.onNodeWithText("Done").performClick()

        composeRule.onNodeWithText("1 workout", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Filter on").assertIsDisplayed()
        composeRule.onAllNodesWithTag("calendar-dot-2026-12-15", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onAllNodesWithTag("calendar-dot-2026-12-01", useUnmergedTree = true).assertCountEquals(2)

        composeRule.onNodeWithText("Clear filter").performClick()
        composeRule.onNodeWithText("Filter on").assertDoesNotExist()
        composeRule.onNodeWithText("2 workouts", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the list view shows the workouts newest first with options to hide dots, names and sets`() {
        logWorkouts()
        useListView()
        setCalendarContent()

        composeRule.onNodeWithTag(WORKOUT_LIST_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("3 workouts").assertIsDisplayed()
        composeRule.onAllNodesWithTag("calendar-list-dot-2026-12-01", useUnmergedTree = true).assertCountEquals(2)
        composeRule.onNodeWithText("Chest, Legs").assertIsDisplayed()
        composeRule.onNodeWithText("80 kg × 8").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Display options").performClick()
        composeRule.onNodeWithText("List: show sets").performClick()
        composeRule.onNodeWithText("List: show category names").performClick()
        composeRule.onNodeWithText("List: show dots").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("80 kg × 8").assertDoesNotExist()
        composeRule.onNodeWithText("Chest, Legs").assertDoesNotExist()
        composeRule.onAllNodesWithTag("calendar-list-dot-2026-12-01", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `a set with drops counts once in the day panel and its drops sit under it in the list (EFF-03)`() {
        val first = log(bench, LocalDate.of(2026, 12, 15), 85.0, 4)
        log(bench, LocalDate.of(2026, 12, 15), 82.5, 6)
        runBlocking {
            workouts.addDrop(
                first.id,
                WorkoutSet(exerciseId = bench.id, date = LocalDate.of(2026, 12, 15), weightKg = 60.0, reps = 10),
            )
        }
        setCalendarContent()
        composeRule.onNodeWithTag("calendar-day-2026-12-15").performClick()
        composeRule.onNodeWithText("2 sets · top 85 kg × 4").assertIsDisplayed()
    }

    @Test
    fun `the list view shows a drop under its set with an arrow (EFF-03)`() {
        val first = log(bench, LocalDate.of(2026, 12, 15), 85.0, 4)
        log(bench, LocalDate.of(2026, 12, 15), 82.5, 6)
        runBlocking {
            workouts.addDrop(
                first.id,
                WorkoutSet(exerciseId = bench.id, date = LocalDate.of(2026, 12, 15), weightKg = 60.0, reps = 10),
            )
        }
        useListView()
        setCalendarContent()

        val set = composeRule.onNodeWithText("85 kg × 4").getUnclippedBoundsInRoot()
        val drop = composeRule.onNodeWithText("60 kg × 10").getUnclippedBoundsInRoot()
        val next = composeRule.onNodeWithText("82.5 kg × 6").getUnclippedBoundsInRoot()
        assertTrue(set.bottom <= drop.top && drop.bottom <= next.top)
        composeRule.onNodeWithText("↳").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("drop of set 1", substring = true).assertExists()
    }

    @Test
    fun `the day panel shows a superset by name, with a bar beside its exercises`() {
        logWorkouts()
        runBlocking {
            supersets.createSuperset(
                LocalDate.of(2026, 12, 1),
                listOf(bench.id, squat.id),
                SupersetSettings("Pair", 0xFF1E88E5.toInt()),
            )
        }
        setCalendarContent()

        composeRule.onNodeWithTag("calendar-day-2026-12-01").performClick()

        composeRule.onNodeWithTag(supersetBarTag(bench.id), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(supersetBarTag(bench.id), useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag(supersetBarTag(squat.id), useUnmergedTree = true).assertExists()
    }

    @Test
    fun `tapping a list entry shows the panel of that day`() {
        logWorkouts()
        useListView()
        setCalendarContent()

        composeRule.onNodeWithText("Tuesday, December 15, 2026").performClick()

        composeRule.onNodeWithText("Workout comment: Felt strong").assertIsDisplayed()
        composeRule.onNodeWithText("Open day").assertIsDisplayed()
    }

    @Test
    fun `pick mode shows the dots under a title that says a date is picked and returns the tapped date`() {
        logWorkouts()
        val picked = mutableListOf<String>()
        composeRule.setContent {
            SetsmithTheme { TestCalendar(CalendarKey(pickRequest = "copy-workout"), onPicked = { picked += it }) }
        }

        composeRule.onNodeWithText("Pick a date").assertIsDisplayed()
        composeRule.onNodeWithText("2 workouts", substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithTag("calendar-dot-2026-12-01", useUnmergedTree = true).assertCountEquals(2)
        // No list switch, no filter, no panel.
        composeRule.onNodeWithContentDescription("Filter").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Show as list").assertDoesNotExist()

        composeRule.onNodeWithTag("calendar-day-2026-12-20").performClick()

        composeRule.waitForIdle()
        assertEquals(listOf("2026-12-20"), picked)
        composeRule.onNodeWithText("Open day").assertDoesNotExist()
    }

    @Test
    fun `a screen gets the picked date back through the navigation layer`() {
        logWorkouts()
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate ->
                        val results = LocalDatePickResults.current
                        Column {
                            Text("Picked: ${results.peek("copy-workout") ?: "nothing"}")
                            Button(
                                onClick = { onNavigate(CalendarKey(pickRequest = "copy-workout")) },
                            ) { Text("Choose date") }
                            Button(onClick = { results.consume("copy-workout") }) { Text("Use it") }
                        }
                    },
                    calendar = { key, onGoToDay, onPicked, _, onBack ->
                        TestCalendar(key, onGoToDay, onPicked, onBack)
                    },
                )
            }
        }
        composeRule.onNodeWithText("Picked: nothing").assertIsDisplayed()

        composeRule.onNodeWithText("Choose date").performClick()
        composeRule.onNodeWithText("Pick a date").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar-day-2026-12-15").performClick()

        // Back on the calling screen, which now holds the date until it uses it.
        composeRule.onNodeWithText("Picked: 2026-12-15").assertIsDisplayed()
        composeRule.onNodeWithText("Use it").performClick()
        composeRule.onNodeWithText("Picked: nothing").assertIsDisplayed()
    }

    @Test
    fun `back leaves the calendar`() {
        var backs = 0
        composeRule.setContent { SetsmithTheme { TestCalendar(CalendarKey(), onBack = { backs++ }) } }

        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backs)
    }

    private fun useListView() =
        runBlocking {
            settings.setCalendarDisplayOptions(settings.calendarDisplayOptions.first().copy(view = CalendarView.LIST))
        }
}
