package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.PlaceholderScreen
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.shared.FakeNotificationPermissionPrompt
import io.github.tobinstultiens.setsmith.shared.LocalClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * The workout timer (LOG-10) on the real home screen, with fakes and a clock the test moves: Start and Stop, the
 * elapsed time ticking from the stored start, the reason for the notification once, a timer left running yesterday,
 * entering times by hand, the options in the timer's menu, and the open dialogs surviving a recreation.
 */
@RunWith(RobolectricTestRunner::class)
class HomeTimerScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val offset = ZoneOffset.ofHours(1)

    // 12:00 at +01:00 on Wednesday 2 December 2026.
    private val clock = MutableClock(Instant.parse("2026-12-02T11:00:00Z"), offset)
    private val today = LocalDate.of(2026, 12, 2)
    private val yesterday = today.minusDays(1)
    private val settings = FakeSettingsRepository()
    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = today, order = 1, weightKg = 80.0, reps = 5),
                ),
        )
    private val times = FakeWorkoutTimeRepository(workouts)
    private val exercises =
        FakeExerciseRepository(
            listOf(Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)),
        )
    private lateinit var viewModel: HomeViewModel

    private fun setContent(restoration: StateRestorationTester? = null) {
        viewModel =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(clock),
                settings,
                workouts,
                exercises,
                FakeCategoryRepository(listOf(Category(id = 1, name = "Chest", color = 0))),
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(
                    workouts,
                    exercises,
                    settings,
                    FakeWorkoutTransferRepository(workouts),
                    timer = homeTimerIn(workouts, clock, FakeNotificationPermissionPrompt(), times),
                ),
            )
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            CompositionLocalProvider(LocalClock provides clock) {
                SetsmithTheme {
                    SetsmithNavDisplay(
                        home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = viewModel) },
                        training = { _, onBack, _ -> PlaceholderScreen("Training", onBack) },
                        calendar = { _, _, _, _, onBack -> PlaceholderScreen("Calendar", onBack) },
                    )
                }
            }
        }
        if (restoration != null) restoration.setContent(content) else composeRule.setContent(content)
    }

    private fun at(iso: String) = TimePoint(Instant.parse(iso), offset)

    private fun timerValue() = composeRule.onNodeWithTag(TIMER_VALUE_TAG)

    /** The timer's part of the overflow menu: "More options", then "Workout time". */
    private fun openTimerMenu() {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Workout time").performClick()
    }

    private fun menuItem(label: String) {
        openTimerMenu()
        composeRule.onNodeWithText(label).performClick()
    }

    private fun dialogText(text: String) =
        composeRule.onNode(hasText(text, substring = true) and hasAnyAncestor(isDialog()))

    @Test
    fun `start shows the elapsed time ticking from the stored start, and stop the duration`() {
        setContent()
        // Nothing is shown of a timer that was not started: the slim line is only there when there is a record.
        composeRule.onNodeWithTag(WORKOUT_LINE_TAG).assertDoesNotExist()
        composeRule.onNodeWithText("Not started").assertDoesNotExist()

        menuItem("Start")

        timerValue().assertTextEquals("0:00:00")
        assertEquals(WorkoutTime(today, at("2026-12-02T11:00:00Z")), times.all.single())
        // The reason for the notification, once; refused, the timer runs the same.
        dialogText("Show the timer in a notification?").assertIsDisplayed()
        composeRule.onNodeWithText("Not now").performClick()

        clock.advance(Duration.ofSeconds(65))
        composeRule.mainClock.advanceTimeBy(1_000)
        timerValue().assertTextEquals("0:01:05")
        assertEquals("only the display moves: nothing was written", null, times.all.single().end)

        clock.advance(Duration.ofMinutes(41))
        menuItem("Stop")

        timerValue().assertTextEquals("42 min")
        assertEquals(at("2026-12-02T11:42:05Z"), times.all.single().end)
        // A finished timer cannot be started again the same day: the menu offers neither Start nor Stop.
        openTimerMenu()
        composeRule.onNodeWithText("Start").assertDoesNotExist()
        composeRule.onNodeWithText("Stop").assertDoesNotExist()
    }

    @Test
    fun `a timer left running yesterday is announced on today, and starting today's asks first`() {
        times.put(WorkoutTime(yesterday, at("2026-12-01T17:30:00Z")))
        setContent()

        composeRule.onNodeWithText("A timer from Dec 1, 2026 is still running.").assertIsDisplayed()
        menuItem("Start")
        dialogText("Another timer is running").assertIsDisplayed()

        composeRule.onNodeWithText("Stop it and start").performClick()

        assertEquals(at("2026-12-02T11:00:00Z"), times.all.first().end)
        assertTrue(times.all.last().isRunning)
        composeRule.onNodeWithText("A timer from Dec 1, 2026 is still running.").assertDoesNotExist()
    }

    @Test
    fun `the leftover is shown running on its own day, with Stop`() {
        times.put(WorkoutTime(yesterday, at("2026-12-01T17:30:00Z")))
        setContent()

        composeRule.onNodeWithText("Show").performClick()

        composeRule.onNodeWithText("Yesterday").assertIsDisplayed()
        timerValue().assertTextEquals("17:30:00")
        menuItem("Stop")
        timerValue().assertTextEquals("17 h 30 min")
        assertEquals(at("2026-12-02T11:00:00Z"), times.all.single().end)
    }

    @Test
    fun `times entered by hand for yesterday show the duration past midnight, and are saved`() {
        setContent()
        composeRule.onNodeWithContentDescription("Previous day").performClick()
        composeRule.onNodeWithTag(WORKOUT_LINE_TAG).assertDoesNotExist()

        menuItem("Enter times…")
        dialogText("Workout times of Dec 1, 2026").assertIsDisplayed()
        dialogText("An end before the start is on the next day.").assertIsDisplayed()

        // The pickers hand the times over; what the dialog does with them is the point here.
        viewModel.timer.entry.onStartChange(LocalTime.of(23, 40))
        viewModel.timer.entry.onEndChange(LocalTime.of(0, 55))
        composeRule.waitForIdle()
        dialogText("on the next day, Dec 2, 2026").assertIsDisplayed()
        dialogText("Duration: 1:15:00").assertIsDisplayed()

        composeRule.onNodeWithText("Save").performClick()

        timerValue().assertTextEquals("1 h 15 min")
        assertEquals(
            WorkoutTime(yesterday, at("2026-12-01T22:40:00Z"), at("2026-12-01T23:55:00Z")),
            times.all.single(),
        )
    }

    @Test
    fun `tapping the time on the slim line opens the dialog to correct the times`() {
        times.put(WorkoutTime(today, at("2026-12-02T09:00:00Z"), at("2026-12-02T10:00:00Z")))
        setContent()

        timerValue().performClick()

        dialogText("Workout times of Dec 2, 2026").assertIsDisplayed()
        dialogText("Duration: 1:00:00").assertIsDisplayed()
    }

    @Test
    fun `the menu offers Start only on today and Enter times on any day, and Resume and Restart for a finished one`() {
        setContent()
        openTimerMenu()
        composeRule.onNodeWithText("Start").assertIsDisplayed()
        composeRule.onNodeWithText("Enter times…").assertIsDisplayed()
        composeRule.onNodeWithText("Resume…").assertDoesNotExist()

        times.put(WorkoutTime(today, at("2026-12-02T09:00:00Z"), at("2026-12-02T10:00:00Z")))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Start").assertDoesNotExist()
        composeRule.onNodeWithText("Correct times…").assertIsDisplayed()
        composeRule.onNodeWithText("Resume…").assertIsDisplayed()
        composeRule.onNodeWithText("Restart…").assertIsDisplayed()
    }

    @Test
    fun `the menu says since when a running timer runs and from when to when a finished one ran`() {
        setContent()
        openTimerMenu()
        composeRule.onNodeWithTag(TIMER_DETAIL_TAG).assertDoesNotExist()
        composeRule.onNodeWithText("Start").performClick()
        composeRule.onNodeWithText("Not now").performClick()

        openTimerMenu()
        composeRule.onNodeWithTag(TIMER_DETAIL_TAG).assertTextContains("Running since 12:00", substring = true)
        clock.advance(Duration.ofMinutes(52))
        composeRule.onNodeWithText("Stop").performClick()

        openTimerMenu()
        val detail = composeRule.onNodeWithTag(TIMER_DETAIL_TAG)
        detail.assertTextContains("12:00", substring = true)
        detail.assertTextContains("12:52", substring = true)
        detail.assertTextContains("–", substring = true)
        detail.assert(!hasText("Running since", substring = true))
    }

    @Test
    fun `clear in the timer's menu asks first`() {
        times.put(WorkoutTime(today, at("2026-12-02T09:00:00Z"), at("2026-12-02T10:00:00Z")))
        setContent()
        timerValue().assertTextEquals("1 h 00 min")

        menuItem("Clear times…")
        dialogText("Clear the workout times?").assertIsDisplayed()
        assertEquals(1, times.all.size)
        composeRule.onNode(hasText("Clear") and hasAnyAncestor(isDialog())).performClick()

        composeRule.onNodeWithTag(WORKOUT_LINE_TAG).assertDoesNotExist()
        assertTrue(times.all.isEmpty())
    }

    @Test
    fun `the two options are switched in the timer's menu, auto-stop saying what it needs`() {
        setContent()
        openTimerMenu()
        composeRule.onNodeWithText("Works while “Mark sets complete” is on").assertIsDisplayed()

        composeRule.onNodeWithText("Stop when all sets of today are ticked").performClick()

        assertTrue(runBlocking { settings.workoutTimerOptions.first() }.autoStop)
        option("Stop when all sets of today are ticked").assertIsOn()
        option("Start with the first set of today").assertIsOff()
        composeRule.onNodeWithText("Start with the first set of today").performClick()
        assertTrue(runBlocking { settings.workoutTimerOptions.first() }.autoStart)
    }

    @Test
    fun `the open dialog and the open time picker survive a recreation`() {
        val restoration = StateRestorationTester(composeRule)
        setContent(restoration)
        menuItem("Enter times…")
        viewModel.timer.entry.onStartChange(LocalTime.of(10, 15))
        composeRule.onNodeWithText("Choose").performClick()
        composeRule.onNodeWithText("OK").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("OK").assertIsDisplayed()
        assertEquals(
            LocalTime.of(10, 15),
            viewModel.uiState.value.timer
                ?.entry
                ?.start,
        )
    }

    @Test
    fun `the move question says the moved day's workout time is dropped when the target has its own`() {
        val later = today.plusDays(3)
        times.put(WorkoutTime(today, at("2026-12-02T09:00:00Z"), at("2026-12-02T10:00:00Z")))
        times.put(WorkoutTime(later, at("2026-12-05T17:00:00Z"), at("2026-12-05T18:00:00Z")))
        setContent()

        // The calendar hands the picked day over; that is what this does.
        viewModel.onMoveTargetPicked(later)

        dialogText("Move to Dec 5, 2026?").assertIsDisplayed()
        dialogText(
            "That day already has a workout time. It keeps its own, and the workout time of the day you move from " +
                "is deleted.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Move").performClick()

        assertEquals(listOf(later), times.all.map { it.date })
    }

    @Test
    fun `both options are off by default`() {
        setContent()
        openTimerMenu()

        option("Start with the first set of today").assertIsOff()
        option("Stop when all sets of today are ticked").assertIsOff()
    }

    private fun option(label: String) = composeRule.onNode(hasText(label, substring = true) and isToggleable())
}
