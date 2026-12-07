package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private const val MIN_TOUCH = 47.5f

/**
 * The layout of the calendar (UI-11): the bar, the month row, the cells, the day panel and the fit on a 360 x 640 dp
 * screen. The flows (filter, list view, picker, going to a day) are in [CalendarScreenTest].
 */
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class CalendarLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clock = fixedClock("2026-12-02T12:00:00Z")
    private val settings = FakeSettingsRepository()
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt())
    private val back = Category(id = 3, name = "Back", color = 0xFF1E88E5.toInt())
    private val arms = Category(id = 4, name = "Arms", color = 0xFF43A047.toInt())
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 3, name = "Barbell Row", categoryId = 3, type = ExerciseType.WEIGHT_AND_REPS)
    private val curl = Exercise(id = 4, name = "Curl", categoryId = 4, type = ExerciseType.WEIGHT_AND_REPS)
    private val extra =
        (10L..19L).map {
            Exercise(
                id = it,
                name = "Extra $it",
                categoryId = 1,
                type = ExerciseType.REPS,
            )
        }
    private val exercises = FakeExerciseRepository(listOf(bench, squat, row, curl) + extra)
    private val categories = FakeCategoryRepository(listOf(chest, legs, back, arms))
    private val workouts = FakeWorkoutRepository()
    private val times = FakeWorkoutTimeRepository(workouts)
    private val supersets = FakeSupersetRepository(workouts)
    private val opened = mutableListOf<Long>()
    private val wentTo = mutableListOf<String>()

    private fun log(
        exercise: Exercise,
        date: LocalDate,
        weightKg: Double = 60.0,
        reps: Int = 5,
    ) = runBlocking {
        workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = date, weightKg = weightKg, reps = reps))
    }

    private fun day(
        month: Int,
        day: Int,
        year: Int = 2026,
    ) = LocalDate.of(year, month, day)

    @Composable
    private fun TestCalendar(key: CalendarKey) {
        val viewModel =
            remember(key) {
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
                    times,
                )
            }
        CalendarRoute(key, { wentTo += it }, {}, { opened += it }, {}, viewModel)
    }

    private fun show(key: CalendarKey = CalendarKey()) {
        composeRule.setContent { SetsmithTheme { TestCalendar(key) } }
    }

    private fun useListView() =
        runBlocking {
            settings.setCalendarDisplayOptions(settings.calendarDisplayOptions.first().copy(view = CalendarView.LIST))
        }

    /** Material keeps a 40 dp icon button and extends its touch area to 48 dp, so the touch bounds are measured. */
    private fun assertTouchTarget(description: String) {
        val touch = composeRule.onNodeWithContentDescription(description).fetchSemanticsNode().touchBoundsInRoot
        val density = composeRule.density.density
        assertTrue("$description touch width ${touch.width / density}", touch.width / density >= MIN_TOUCH)
        assertTrue("$description touch height ${touch.height / density}", touch.height / density >= MIN_TOUCH)
    }

    private fun tap(date: LocalDate) = composeRule.onNodeWithTag("calendar-day-$date").performClick()

    @Test
    fun `the top bar has back, the title and the three icons, and the overflow menu`() {
        show()

        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNodeWithText("Calendar").assertIsDisplayed()
        for (description in listOf("Back", "Go to today", "Show as list", "Filter", "Display options")) {
            composeRule.onNodeWithContentDescription(description).assertIsDisplayed()
            assertTouchTarget(description)
        }
    }

    @Test
    fun `the view icon shows the view it switches to`() {
        log(bench, day(12, 1))
        show()

        composeRule.onNodeWithContentDescription("Show as list").performClick()

        composeRule.onNodeWithTag(WORKOUT_LIST_TAG).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Show as month").performClick()
        composeRule.onNodeWithTag(MONTH_PAGER_TAG).assertIsDisplayed()
    }

    @Test
    fun `an active filter is marked on the filter icon by a different icon and its name, and clearing removes it`() {
        log(bench, day(12, 1))
        show()
        composeRule.onNodeWithContentDescription("Filter on").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Filter").performClick()
        composeRule.onNodeWithText("Chest").performClick()
        composeRule.onNodeWithText("Done").performClick()

        composeRule.onNodeWithContentDescription("Filter, on").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Filter").assertDoesNotExist()
        composeRule.onNodeWithText("Clear filter").performClick()
        composeRule.onNodeWithContentDescription("Filter").assertIsDisplayed()
    }

    @Test
    fun `one month row with the count, then the grid, and no leftover rows`() {
        log(bench, day(12, 1))
        log(squat, day(12, 15))
        log(bench, day(12, 20))
        show()

        composeRule.onNodeWithText("December 2026 · 3 workouts").assertIsDisplayed()
        assertTouchTarget("Previous month")
        assertTouchTarget("Next month")
        // The rows of the old layout are gone: no text buttons for the view, the filter or the workout steps.
        composeRule.onNodeWithText("List").assertDoesNotExist()
        composeRule.onNodeWithText("Filter").assertDoesNotExist()
        composeRule.onNodeWithText("Month").assertDoesNotExist()
        composeRule.onNodeWithText("Previous workout").assertDoesNotExist()
        composeRule.onNodeWithText("Next workout").assertDoesNotExist()
        composeRule.onNodeWithText("Today").assertDoesNotExist()
        // Bar (56 dp), month row, weekday names, grid, one under the other.
        val monthRow = composeRule.onNodeWithText("December 2026 · 3 workouts").getBoundsInRoot()
        val weekday = composeRule.onNodeWithText("Mon").getBoundsInRoot()
        val grid = composeRule.onNodeWithTag(MONTH_PAGER_TAG).getBoundsInRoot()
        assertTrue(monthRow.top >= 56.dp)
        assertTrue(weekday.top >= monthRow.bottom)
        assertTrue(grid.top >= weekday.bottom)
    }

    @Test
    fun `a day cell is at least 48 dp high and its TalkBack text names date, workout, today and selected`() {
        log(bench, day(12, 1))
        log(squat, day(12, 1))
        show()

        composeRule.onNodeWithTag("calendar-day-2026-12-01").assertHeightIsAtLeast(48.dp)
        composeRule
            .onNodeWithTag("calendar-day-2026-12-01")
            .assertContentDescriptionContains("Tuesday, December 1, 2026", substring = true)
            .assertContentDescriptionContains("workout: Chest, Legs", substring = true)
        composeRule
            .onNodeWithTag(
                "calendar-day-2026-12-05",
            ).assertContentDescriptionContains("no workout", substring = true)
        composeRule.onNodeWithTag("calendar-day-2026-12-02").assertContentDescriptionContains("today", substring = true)
        composeRule
            .onNodeWithTag(
                "calendar-day-2026-12-02",
            ).assertContentDescriptionContains("no workout", substring = true)

        tap(day(12, 1))
        composeRule
            .onNodeWithTag(
                "calendar-day-2026-12-01",
            ).assertContentDescriptionContains("selected", substring = true)
        composeRule.onNodeWithTag("calendar-day-2026-12-02").assertContentDescriptionContains("today", substring = true)
        tap(day(12, 2))
        composeRule
            .onNodeWithTag(
                "calendar-day-2026-12-02",
            ).assertContentDescriptionContains("today, no workout, selected", substring = true)
    }

    @Test
    fun `a day shows up to three dots, one dot with the option`() {
        log(bench, day(12, 1))
        log(squat, day(12, 1))
        log(row, day(12, 1))
        log(curl, day(12, 1))
        log(bench, day(12, 3))
        log(squat, day(12, 3))
        show()

        composeRule.onAllNodesWithTag("calendar-dot-2026-12-01", useUnmergedTree = true).assertCountEquals(3)
        composeRule.onNodeWithText("+1").assertIsDisplayed()
        composeRule.onAllNodesWithTag("calendar-dot-2026-12-03", useUnmergedTree = true).assertCountEquals(2)

        composeRule.onNodeWithContentDescription("Display options").performClick()
        composeRule.onNodeWithText("One dot per day").performClick()
        composeRule.waitForIdle()

        assertEquals(true, runBlocking { settings.calendarDisplayOptions.first().oneDot })
        composeRule.onAllNodesWithTag("calendar-dot-2026-12-01", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithTag("calendar-dot-2026-12-03", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun `the panel of a workout day has the date, categories and duration, a line per exercise and Open day`() {
        log(bench, day(12, 1), 60.0, 8)
        log(bench, day(12, 1), 67.5, 5)
        log(squat, day(12, 1), 100.0, 3)
        val start = Instant.parse("2026-12-01T10:00:00Z")
        times.put(
            WorkoutTime(
                day(12, 1),
                TimePoint(start, ZoneOffset.UTC),
                TimePoint(start.plusSeconds(52 * 60L), ZoneOffset.UTC),
            ),
        )
        show()

        tap(day(12, 1))

        composeRule.onNodeWithText("Tuesday, December 1").assertIsDisplayed()
        composeRule.onNodeWithText("Chest, Legs · 52 min").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("2 sets · top 67.5 kg × 5").assertIsDisplayed()
        composeRule.onNodeWithText("1 set · top 100 kg × 3").assertIsDisplayed()
        composeRule.onNodeWithText("Open day").assertHeightIsAtLeast(48.dp).assertIsDisplayed()

        composeRule.onNodeWithText("Open day").performClick()
        assertEquals(listOf("2026-12-01"), wentTo)
    }

    @Test
    fun `the calendar opens with today selected and its panel, with a workout today`() {
        log(bench, day(12, 2))
        show()

        composeRule
            .onNodeWithTag(
                "calendar-day-2026-12-02",
            ).assertContentDescriptionContains("selected", substring = true)
        composeRule.onNodeWithText("Wednesday, December 2").assertIsDisplayed()
        composeRule.onNodeWithText("1 set · top 60 kg × 5").assertIsDisplayed()
    }

    @Test
    fun `the calendar opens with today selected and the panel of an empty day, without a workout today`() {
        log(bench, day(12, 1))
        show()

        composeRule
            .onNodeWithTag(
                "calendar-day-2026-12-02",
            ).assertContentDescriptionContains("selected", substring = true)
        composeRule.onNodeWithText("Wednesday, December 2").assertIsDisplayed()
        composeRule.onNodeWithText("No workout").assertIsDisplayed()
        composeRule.onNodeWithText("Open day").assertIsDisplayed()
    }

    @Test
    fun `tapping an exercise line opens its overview`() {
        log(bench, day(12, 1))
        log(squat, day(12, 1))
        show()
        tap(day(12, 1))

        composeRule.onNodeWithText("Squat").assertHasClickAction().performClick()

        assertEquals(listOf(squat.id), opened)
    }

    @Test
    fun `the panel of an empty day says there is no workout and still offers Open day`() {
        log(bench, day(12, 1))
        show()

        tap(day(12, 9))

        composeRule.onNodeWithText("Wednesday, December 9").assertIsDisplayed()
        composeRule.onNodeWithText("No workout").assertIsDisplayed()
        composeRule.onNodeWithTag(DAY_PANEL_BLOCK_TAG).assertDoesNotExist()
        composeRule.onNodeWithText("Open day").assertIsDisplayed().performClick()
        assertEquals(listOf("2026-12-09"), wentTo)
    }

    @Test
    fun `a day with many exercises keeps the panel at most half the screen and scrolls the lines inside it`() {
        extra.forEach { log(it, day(12, 1), 0.0, 10) }
        log(bench, day(12, 1))
        show()

        tap(day(12, 1))

        val panel = composeRule.onNodeWithTag(DAY_PANEL_TAG).getBoundsInRoot()
        assertTrue("panel ${panel.height} is taller than half of 640 dp", panel.height <= 320.dp)
        composeRule.onNodeWithText("Open day").assertIsDisplayed()
        composeRule.onNodeWithText("Extra 19").assertIsNotDisplayed()
        composeRule.onNodeWithTag(DAY_PANEL_BLOCK_TAG).performScrollToNode(hasText("Extra 19"))
        composeRule.onNodeWithText("Extra 19").assertIsDisplayed()
        composeRule.onNodeWithText("Open day").assertIsDisplayed()
    }

    @Test
    fun `the arrows step to the previous and next workout across a month boundary and are off at the ends`() {
        log(bench, day(11, 20))
        log(squat, day(12, 1))
        log(bench, day(1, 10, 2027))
        show()
        tap(day(12, 1))

        composeRule.onNodeWithContentDescription("Previous workout, November 20").assertIsEnabled()
        assertTouchTarget("Previous workout, November 20")
        assertTouchTarget("Next workout, January 10")
        composeRule.onNodeWithContentDescription("Next workout, January 10").assertIsEnabled()

        composeRule.onNodeWithContentDescription("Previous workout, November 20").performClick()
        composeRule.onNodeWithText("November 2026", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Friday, November 20").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("No earlier workout").assertIsNotEnabled()

        composeRule.onNodeWithContentDescription("Next workout, December 1").performClick()
        composeRule.onNodeWithContentDescription("Next workout, January 10").performClick()
        composeRule.onNodeWithText("January 2027", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Sunday, January 10, 2027").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("No later workout").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Previous workout, December 1").assertIsEnabled()
    }

    @Test
    fun `the display options are checkable items of the overflow menu and nowhere else on the screen`() {
        show()

        // Nothing on the page itself: no switch, no checkbox, no option text.
        composeRule.onNodeWithText("One dot per day").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Display options").performClick()
        composeRule.onNodeWithText("One dot per day").assertIsDisplayed()
        composeRule.onNodeWithText("List: show sets").assertDoesNotExist()
    }

    @Test
    fun `in the list view the overflow holds the list options and the header is only the count`() {
        log(bench, day(12, 1))
        log(squat, day(12, 15))
        useListView()
        show()

        composeRule.onNodeWithText("2 workouts").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Previous month").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Next month").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Show as month").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Display options").performClick()
        composeRule.onNodeWithText("List: show dots").assertIsDisplayed()
        composeRule.onNodeWithText("List: show category names").assertIsDisplayed()
        composeRule.onNodeWithText("List: show sets").assertIsDisplayed()
        composeRule.onNodeWithText("One dot per day").assertDoesNotExist()
    }

    @Test
    fun `a six row month with the panel fits 360 by 640 dp without overlap`() {
        // August 2026 starts on a Saturday: six weeks with Monday first.
        log(bench, day(8, 14))
        log(squat, day(8, 14))
        log(row, day(8, 14))
        show(CalendarKey(date = "2026-08-14"))

        val monthRow = composeRule.onNodeWithText("August 2026 · 1 workout").getBoundsInRoot()
        val grid = composeRule.onNodeWithTag(MONTH_PAGER_TAG).getBoundsInRoot()
        val panel = composeRule.onNodeWithTag(DAY_PANEL_TAG).getBoundsInRoot()
        val open = composeRule.onNodeWithText("Open day").getBoundsInRoot()

        // Six rows and five gaps of 2 dp, lower than 50 dp so the panel has room for two lines (#146; more in
        // CalendarDayPanelFitTest).
        assertTrue("grid ${grid.height}", grid.height < 310.dp)
        assertTrue(monthRow.bottom <= grid.top)
        assertTrue("grid ${grid.bottom} overlaps panel ${panel.top}", grid.bottom <= panel.top)
        assertTrue("panel ends at ${panel.bottom}", panel.bottom <= 640.dp)
        assertTrue(open.top >= panel.top && open.bottom <= panel.bottom)
        composeRule.onNodeWithText("Open day").assertIsDisplayed()
        // Two exercise lines are whole on the screen, above Open day.
        val line = composeRule.onNodeWithText("Squat").getBoundsInRoot()
        assertTrue("second line ends at ${line.bottom}, Open day starts at ${open.top}", line.bottom <= open.top)
        composeRule.onNodeWithTag("calendar-day-2026-08-31").assertIsDisplayed()
    }

    @Test
    fun `a five row month with a three exercise panel fits 360 by 640 dp, the lines that do not fit scroll`() {
        log(bench, day(12, 1))
        log(squat, day(12, 1))
        log(row, day(12, 1))
        show()
        tap(day(12, 1))

        val grid = composeRule.onNodeWithTag(MONTH_PAGER_TAG).getBoundsInRoot()
        val panel = composeRule.onNodeWithTag(DAY_PANEL_TAG).getBoundsInRoot()

        assertEquals(258.dp, grid.height)
        assertTrue(grid.bottom <= panel.top)
        assertTrue(panel.bottom <= 640.dp)
        // The panel has what is left of the screen; the lines that do not fit scroll inside it.
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("Open day").assertIsDisplayed()
        composeRule.onNodeWithTag(DAY_PANEL_BLOCK_TAG).performScrollToNode(hasText("Squat"))
        composeRule.onNodeWithText("Squat").assertIsDisplayed()
    }
}
