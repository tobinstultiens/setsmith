package io.github.tobinstultiens.setsmith.navigation

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.BuildWorkoutShareUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.copy.CopyWorkoutRoute
import io.github.tobinstultiens.setsmith.feature.log.copy.CopyWorkoutViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.log.move.MoveWorkoutRoute
import io.github.tobinstultiens.setsmith.feature.log.move.MoveWorkoutViewModel
import io.github.tobinstultiens.setsmith.feature.log.share.ShareWorkoutRoute
import io.github.tobinstultiens.setsmith.feature.log.share.ShareWorkoutViewModel
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarRoute
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * LOG-08 end to end in the app's navigation, with the real home screen, calendar (in pick mode) and copy screen on
 * shared fakes: "Copy workout" through the calendar and the copy screen, a day without sets refused as the source,
 * "Copy previous workout" from the empty state, "Move workout" onto a day with a workout after the question, and
 * "Share workout" handing the exact text to the share sheet.
 */
@Config(qualifiers = "w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class WorkoutTransferFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val clock = fixedClock("2026-12-02T12:00:00Z")
    private val today = LocalDate.of(2026, 12, 2)
    private val source = LocalDate.of(2026, 11, 30)
    private val settings = FakeSettingsRepository()
    private val categories =
        FakeCategoryRepository(
            listOf(
                Category(id = 1, name = "Chest", color = 0xFFE53935.toInt(), position = 0),
                Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt(), position = 1),
                Category(id = 3, name = "Cardio", color = 0xFF1E88E5.toInt(), position = 2),
            ),
        )
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 3, name = "Run", categoryId = 3, type = ExerciseType.DISTANCE_AND_TIME)
    private val exercises = FakeExerciseRepository(listOf(bench, squat, run))
    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(
                        id = 1,
                        exerciseId = 1,
                        date = source,
                        order = 1,
                        weightKg = 100.0,
                        reps = 5,
                        comment = "Belt on",
                        isCompleted = true,
                    ),
                    WorkoutSet(id = 2, exerciseId = 1, date = source, order = 2, weightKg = 102.5, reps = 3),
                    WorkoutSet(
                        id = 3,
                        exerciseId = 3,
                        date = source,
                        order = 1,
                        distanceMetres = 5000.0,
                        distanceUnit = DistanceUnit.KILOMETRES,
                        durationSeconds = 1500,
                        exercisePosition = 1,
                    ),
                    WorkoutSet(id = 4, exerciseId = 2, date = today, order = 1, weightKg = 140.0, reps = 5),
                ),
            initialComments = listOf(WorkoutComment(source, "Heavy day"), WorkoutComment(today, "Short on time")),
        )
    private val transfers =
        FakeWorkoutTransferRepository(workouts) { id -> listOf(bench, squat, run).first { it.id == id }.type }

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
                workoutTransfersIn(workouts, exercises, transfers),
            )
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                    calendar = {
                        key,
                        onGoToDay,
                        onPicked,
                        _,
                        onBack,
                        ->
                        TestCalendar(key, onGoToDay, onPicked, onBack)
                    },
                    copyWorkout = { key, onBack -> TestCopy(key, onBack) },
                    shareWorkout = { key, onBack -> TestShare(key, onBack) },
                    moveWorkout = { key, onBack, onNavigate, onMove -> TestMove(key, onBack, onNavigate, onMove) },
                )
            }
        }
    }

    @Composable
    private fun TestCalendar(
        key: CalendarKey,
        onGoToDay: (String) -> Unit,
        onPicked: (String) -> Unit,
        onBack: () -> Unit,
    ) = CalendarRoute(
        key,
        onGoToDay,
        onPicked,
        {},
        onBack,
        viewModel(key = key.toString()) {
            CalendarViewModel(
                key,
                createSavedStateHandle(),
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

    @Composable
    private fun TestShare(
        key: ShareWorkoutKey,
        onBack: () -> Unit,
    ) = ShareWorkoutRoute(
        key = key,
        onBack = onBack,
        viewModel =
            viewModel(key = key.toString()) {
                ShareWorkoutViewModel(
                    createSavedStateHandle(),
                    settings,
                    workouts,
                    exercises,
                    BuildWorkoutShareUseCase(workouts, exercises, settings),
                    key,
                )
            },
    )

    @Composable
    private fun TestMove(
        key: MoveWorkoutKey,
        onBack: () -> Unit,
        onNavigate: (NavKey) -> Unit,
        onMove: (MoveRequest) -> Unit,
    ) = MoveWorkoutRoute(
        key = key,
        onBack = onBack,
        onNavigate = onNavigate,
        onMove = onMove,
        viewModel =
            viewModel(key = key.toString()) {
                MoveWorkoutViewModel(
                    createSavedStateHandle(),
                    settings,
                    workouts,
                    exercises,
                    FakeWorkoutTimeRepository(workouts),
                    key,
                )
            },
    )

    @Composable
    private fun TestCopy(
        key: CopyWorkoutKey,
        onBack: () -> Unit,
    ) = CopyWorkoutRoute(
        key = key,
        onBack = onBack,
        viewModel =
            viewModel(key = key.toString()) {
                CopyWorkoutViewModel(
                    createSavedStateHandle(),
                    settings,
                    workouts,
                    exercises,
                    FakeSupersetRepository(workouts),
                    CopyWorkoutUseCase(transfers, exercises),
                    key,
                )
            },
    )

    private fun menu(item: String) {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText(item).performClick()
    }

    /** Taps [date] in the calendar in pick mode, which opens on the selected day's month or the one before. */
    private fun pick(date: LocalDate) {
        composeRule.onNodeWithText("Pick a date").assertIsDisplayed()
        if (composeRule.onAllNodesWithTag("calendar-day-$date").fetchSemanticsNodes().isEmpty()) {
            composeRule.onNodeWithContentDescription("Previous month").performClick()
        }
        composeRule.onNodeWithTag("calendar-day-$date").performClick()
    }

    private fun dialog(text: String): SemanticsNodeInteraction =
        composeRule.onNode(hasText(text, substring = true) and hasAnyAncestor(isDialog()))

    /**
     * Runs [action] and checks that the snackbar with [text] shows; the clock is held meanwhile so the snackbar does
     * not time out before it is seen. Animations started before must have finished, since they are held too.
     */
    private fun assertSnackbar(
        text: String,
        action: () -> Unit,
    ) {
        composeRule.mainClock.autoAdvance = false
        action()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithText(text).assertIsDisplayed()
        composeRule.mainClock.autoAdvance = true
    }

    private fun setsOn(date: LocalDate) = workouts.allSets.filter { it.date == date }

    @Test
    fun `copy workout picks the source in the calendar, unticks and changes sets, and copies the rest`() {
        setContent()
        val before = workouts.allSets.filter { it.date == source }
        val step = runBlocking { settings.weightIncrement(UnitSystem.METRIC).first() }

        menu("Copy workout")
        pick(source)

        composeRule.onNodeWithText("From Nov 30, 2026 to Dec 2, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Copy 3 sets").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Copy set 2").performClick()
        composeRule.onNodeWithContentDescription("Copy Run").performClick()
        composeRule.onNodeWithContentDescription("1, 100 kg, 5 reps, Belt on").performClick()
        dialog("Only the copy gets these values").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Increase Weight").performClick()
        dialog("Done").performClick()
        composeRule.onNodeWithText("Changed for the copy").assertIsDisplayed()
        composeRule.onNodeWithText("Copy 1 set").performClick()

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        val copy = setsOn(today).single { it.exerciseId == bench.id }
        assertEquals(100.0 + step, copy.weightKg, 0.0)
        assertEquals(5, copy.reps)
        assertTrue(!copy.isCompleted && copy.comment.isEmpty())
        assertEquals("the source is untouched", before, workouts.allSets.filter { it.date == source })
        assertEquals("Short on time", runBlocking { workouts.observeWorkoutComment(today).first()?.text })
    }

    @Test
    fun `a day without sets cannot be the source, and the message says so`() {
        setContent()
        menu("Copy workout")
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        composeRule.onNodeWithTag("calendar-day-2026-11-29").assertExists()

        assertSnackbar("Nothing is logged on Nov 29, 2026. Pick a day with sets to copy from.") {
            composeRule.onNodeWithTag("calendar-day-2026-11-29").performClick()
        }
        composeRule.onNodeWithText("Copy workout").assertDoesNotExist()
        assertEquals(4, workouts.allSets.size)
    }

    @Test
    fun `the empty state offers copy previous workout, which copies the latest earlier day in one step`() {
        setContent()
        composeRule.onNodeWithContentDescription("Next day").performClick()
        composeRule.onNodeWithText("No workout logged for this day.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Move workout").assertDoesNotExist()
        composeRule.onNodeWithText("Share workout").assertDoesNotExist()
        // In the menu and in the empty state.
        composeRule.onAllNodesWithText("Copy previous workout").assertCountEquals(2)
        composeRule.onNodeWithText("Copy workout").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("No workout logged for this day.").assertIsDisplayed()

        assertSnackbar("Copied 1 set from Dec 2, 2026.") {
            composeRule.onNodeWithText("Copy previous workout").performClick()
        }
        composeRule.onNodeWithText("Squat").assertIsDisplayed()
        assertEquals(listOf(140.0), setsOn(today.plusDays(1)).map { it.weightKg })
    }

    @Test
    fun `move workout onto a day with a workout asks first, then appends and shows that day`() {
        setContent()
        menu("Move workout")
        // GAP-02: the review lists the day, everything ticked; the date is the next step.
        composeRule.onNodeWithText("Choose date").performClick()
        pick(source)

        dialog("Move to Nov 30, 2026?").assertIsDisplayed()
        dialog(
            "That day already has 2 exercises with 3 sets, and a workout comment. The moved workout is added after " +
                "it. The two workout comments are joined, that day's first.",
        ).assertIsDisplayed()
        assertSnackbar("Moved the workout of Dec 2, 2026 to this day.") {
            composeRule.onNode(hasText("Move") and hasAnyAncestor(isDialog())).performClick()
        }

        composeRule.onNodeWithText("Monday, November 30, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Squat").assertIsDisplayed()
        composeRule.onNodeWithText("Heavy day\nShort on time").assertIsDisplayed()
        assertEquals(listOf(1L, 2L, 3L, 4L), setsOn(source).map { it.id })
        assertTrue(setsOn(today).isEmpty())

        // The calendar follows: three categories on the day moved to, none on the day moved from.
        composeRule.onNodeWithContentDescription("Calendar").performClick()
        val dots = { date: LocalDate ->
            composeRule
                .onAllNodesWithTag("calendar-dot-$date", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .size
        }
        assertEquals(0, dots(today))
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        assertEquals(3, dots(source))
    }

    @Test
    fun `move workout with a set unticked moves the rest, leaves the comment, and says how many sets moved`() {
        val bench60 =
            runBlocking {
                workouts.addSet(
                    WorkoutSet(
                        exerciseId = 1,
                        date = today,
                        order = 1,
                        weightKg = 60.0,
                        reps = 10,
                        exercisePosition = 1,
                    ),
                )
            }
        setContent()
        menu("Move workout")
        composeRule.onNodeWithContentDescription("Move Squat", substring = true).performClick()
        composeRule.onNodeWithText("Only the ticked sets move", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Choose date").performClick()
        pick(source)

        dialog("Move to Nov 30, 2026?").assertIsDisplayed()
        dialog("The moved sets are added after it.").assertIsDisplayed()
        assertSnackbar("Moved 1 set of Dec 2, 2026 to this day.") {
            composeRule.onNode(hasText("Move") and hasAnyAncestor(isDialog())).performClick()
        }

        composeRule.onNodeWithText("Monday, November 30, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Heavy day").assertIsDisplayed()
        assertEquals(setOf(1L, 2L, 3L, bench60.id), setsOn(source).map { it.id }.toSet())
        assertEquals("appended after the bench sets there", 3, setsOn(source).single { it.id == bench60.id }.order)
        assertEquals(listOf(4L), setsOn(today).map { it.id })
        runBlocking {
            assertEquals("Short on time", workouts.observeWorkoutComment(today).first()?.text)
            assertEquals("Heavy day", workouts.observeWorkoutComment(source).first()?.text)
        }
    }

    @Test
    fun `move workout whose unticked sets are deleted before the confirmation says the whole workout moves now`() {
        runBlocking {
            workouts.addSet(
                WorkoutSet(exerciseId = 1, date = today, order = 1, weightKg = 60.0, reps = 10, exercisePosition = 1),
            )
        }
        setContent()
        menu("Move workout")
        composeRule.onNodeWithContentDescription("Move Squat", substring = true).performClick()
        composeRule
            .onNodeWithText(
                "Only the ticked sets move. The workout comment stays on this day.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Choose date").performClick()
        pick(source)
        dialog("The moved sets are added after it.").assertIsDisplayed()

        // The set that was left on the day (the squat) is deleted while the question is open.
        runBlocking { workouts.deleteSet(4) }
        composeRule.onNode(hasText("Move") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()

        dialog("One of the days changed meanwhile.").assertIsDisplayed()
        dialog(
            "The sets you left on this day are gone, so now the whole workout moves, with its workout comment.",
        ).assertIsDisplayed()
        dialog("The two workout comments are joined, that day's first.").assertIsDisplayed()
        assertEquals("nothing moved yet", 1, setsOn(today).size)
    }

    @Test
    fun `move workout to the day it is on says so and moves nothing`() {
        setContent()
        menu("Move workout")
        composeRule.onNodeWithText("Choose date").performClick()
        composeRule.onNodeWithTag("calendar-day-$today").assertIsDisplayed()

        assertSnackbar("The workout is already on that day. Pick another day to move it to.") {
            composeRule.onNodeWithTag("calendar-day-$today").performClick()
        }
        assertEquals(listOf(4L), setsOn(today).map { it.id })
        assertTrue(transfers.moveRequests.isEmpty())
    }

    @Test
    fun `share workout remembers the options and hands the plain text to the share sheet`() {
        setContent()
        menu("Share workout")
        // The review lists the day ticked: the options are on it, and Share is the second tap.
        composeRule.onNodeWithText("Include set counts").performClick()
        composeRule.onNodeWithText("Share").performClick()
        composeRule.waitForIdle()

        val chooser = shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        assertEquals(
            """
            Wednesday, December 2, 2026
            Short on time

            Squat
            1. 140 kg × 5
            1 set

            Total: 1 set
            """.trimIndent(),
            send.getStringExtra(Intent.EXTRA_TEXT),
        )
        assertEquals(
            WorkoutShareOptions(includeVolume = false, includeSetCounts = true),
            runBlocking { settings.workoutShareOptions.first() },
        )
    }
}
