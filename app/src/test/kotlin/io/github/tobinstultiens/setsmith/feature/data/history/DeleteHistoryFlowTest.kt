package io.github.tobinstultiens.setsmith.feature.data.history

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeAutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteExercisesFromWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteWorkoutHistoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReplaceExerciseInWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerViewModel
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarRoute
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarViewModel
import io.github.tobinstultiens.setsmith.feature.settings.SettingsFixture
import io.github.tobinstultiens.setsmith.feature.settings.SettingsRoute
import io.github.tobinstultiens.setsmith.feature.settings.SettingsViewModel
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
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

/**
 * DAT-04 end to end in the app's navigation, from the home screen's menu through Settings, with the real delete
 * history screen, exercise picker, calendar and home screen on shared fakes: each of the three choices, the first tap
 * that deletes nothing, the typed word for all history, the backup link, and the home screen and the calendar showing
 * the new state afterwards without being opened again.
 */
@Config(qualifiers = "w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class DeleteHistoryFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clock = fixedClock("2026-12-02T12:00:00Z")
    private val today = LocalDate.of(2026, 12, 2)
    private val yesterday = today.minusDays(1)
    private val settings = FakeSettingsRepository()
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt(), position = 0)
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt(), position = 1)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val categories = FakeCategoryRepository(listOf(chest, legs))
    private val exercises = FakeExerciseRepository(listOf(bench, squat))
    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = yesterday, order = 1, weightKg = 80.0, reps = 5),
                    WorkoutSet(
                        id = 2,
                        exerciseId = 1,
                        date = today,
                        order = 1,
                        weightKg = 100.0,
                        reps = 5,
                        comment = "paused",
                    ),
                    WorkoutSet(id = 3, exerciseId = 2, date = today, order = 1, weightKg = 140.0, reps = 5),
                    WorkoutSet(
                        id = 4,
                        exerciseId = 2,
                        date = LocalDate.of(2026, 11, 20),
                        order = 1,
                        weightKg = 120.0,
                        reps = 5,
                    ),
                ),
            initialComments =
                listOf(
                    WorkoutComment(today, "Short on time"),
                    WorkoutComment(LocalDate.of(2026, 11, 25), "Rest"),
                ),
        )
    private val deletions = FakeHistoryDeletionRepository(workouts)
    private val backups = FakeAutomaticBackupStateRepository(BackupFolder("content://tree/backups", "Backups"))
    private var backupOpened = false

    private fun setContent() {
        val home =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(clock),
                settings,
                workouts,
                exercises,
                categories,
                ReplaceExerciseInWorkoutUseCase(workouts, exercises, workouts.rebuildRecords()),
                DeleteExercisesFromWorkoutUseCase(workouts, workouts.rebuildRecords()),
                workoutTransfersIn(workouts),
            )
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                    settings = { onNavigate, onBack ->
                        SettingsRoute(
                            onNavigate = onNavigate,
                            onBack = onBack,
                            viewModel =
                                viewModel {
                                    SettingsFixture(
                                        settings = settings,
                                        workouts = workouts,
                                    ).viewModel()
                                },
                        )
                    },
                    backup = {
                        backupOpened = true
                        Text("Backup screen")
                    },
                    deleteHistory = { onNavigate, onBack -> TestDeleteHistory(onNavigate, onBack) },
                    exercisePicker = { _, onPicked, onBack, onNavigate -> TestPicker(onPicked, onBack, onNavigate) },
                    calendar = {
                        key,
                        onGoToDay,
                        onPicked,
                        _,
                        onBack,
                        ->
                        TestCalendar(key, onGoToDay, onPicked, onBack)
                    },
                )
            }
        }
    }

    @Composable
    private fun TestDeleteHistory(
        onNavigate: (NavKey) -> Unit,
        onBack: () -> Unit,
    ) = DeleteHistoryRoute(
        onNavigate = onNavigate,
        onBack = onBack,
        viewModel =
            viewModel {
                DeleteHistoryViewModel(
                    createSavedStateHandle(),
                    deletions,
                    exercises,
                    backups,
                    DeleteWorkoutHistoryUseCase(deletions),
                )
            },
    )

    @Composable
    private fun TestPicker(
        onPicked: (Long) -> Unit,
        onBack: () -> Unit,
        onNavigate: (NavKey) -> Unit,
    ) = ExercisePickerRoute(
        onExercisePicked = onPicked,
        onNavigate = onNavigate,
        onBack = onBack,
        viewModel =
            viewModel {
                ExercisePickerViewModel(
                    createSavedStateHandle(),
                    ObserveCategoriesInOrderUseCase(categories, settings),
                    exercises,
                    settings,
                )
            },
    )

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

    private fun openDeleteHistory() {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Delete workout history").performScrollTo().performClick()
        composeRule.onNodeWithText("Removes logged workouts in bulk. There is no undo.").assertIsDisplayed()
    }

    private fun backToHome() {
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
    }

    private fun dialogButton(text: String): SemanticsNodeInteraction =
        composeRule.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun text(text: String) = composeRule.onNodeWithText(text).performScrollTo()

    /** Opens the calendar from the home screen and returns how many category dots each day has. */
    private fun dotsOn(vararg days: LocalDate): List<Int> =
        days.map {
            composeRule
                .onAllNodesWithTag(
                    "calendar-dot-$it",
                    useUnmergedTree = true,
                ).fetchSemanticsNodes()
                .size
        }

    @Test
    fun `one exercise's history is deleted after the second step, and home and calendar follow`() {
        setContent()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Calendar").performClick()
        assertEquals(listOf(1, 2), dotsOn(yesterday, today))
        composeRule.onNodeWithContentDescription("Back").performClick()
        openDeleteHistory()

        text("One exercise's history").performClick()
        text("Choose an exercise").performClick()
        composeRule.onNodeWithText("Chest").performClick()
        composeRule.onNodeWithText("Bench Press").performClick()

        text("Bench Press").assertIsDisplayed()
        text("Workout comments and workout times stay, also on days that are left without sets.", substring = true)
        text("2 sets").assertIsDisplayed()
        text("1 of the sets has a comment").assertIsDisplayed()
        text("1 day will be left without sets").assertIsDisplayed()
        text("Workout comments and workout times are kept").assertIsDisplayed()

        // The first tap only opens the second step.
        text("Delete…").performClick()
        dialogButton("Delete these workouts?").assertIsDisplayed()
        assertEquals(4, workouts.allSets.size)

        dialogButton("Delete 2 sets").performClick()
        text("Deleted 2 sets and 0 workout comments. Personal records were recalculated.").assertIsDisplayed()
        assertEquals(listOf(3L, 4L), workouts.allSets.map { it.id })
        assertEquals(2, workouts.allComments.size)
        text("Nothing to delete for this choice.").assertIsDisplayed()

        backToHome()
        composeRule.onNodeWithText("Bench Press").assertDoesNotExist()
        composeRule.onNodeWithText("Squat").assertIsDisplayed()
        composeRule.onNodeWithText("Short on time").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Calendar").performClick()
        assertEquals(listOf(0, 1), dotsOn(yesterday, today))
    }

    @Test
    fun `a date range is chosen in the calendar and deleted with its workout comments and workout times`() {
        // A workout time (LOG-10) in the range, one outside it.
        val inRange = WorkoutTime(yesterday, TimePoint(Instant.parse("2026-12-01T17:00:00Z"), ZoneOffset.UTC))
        val outside =
            WorkoutTime(
                LocalDate.of(2026, 11, 25),
                TimePoint(Instant.parse("2026-11-25T17:00:00Z"), ZoneOffset.UTC),
                TimePoint(Instant.parse("2026-11-25T18:00:00Z"), ZoneOffset.UTC),
            )
        workouts.workoutTimes.value = mapOf(inRange.date to inRange, outside.date to outside)
        setContent()
        openDeleteHistory()

        text("A date range").performClick()
        text("Choose the first day of the range.").assertIsDisplayed()
        composeRule.onAllNodesWithText("Choose a day")[0].performScrollTo().performClick()
        composeRule.onNodeWithText("Pick a date").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar-day-2026-12-01").performClick()
        text("Choose the last day of the range.").assertIsDisplayed()
        text("Choose a day").performClick()
        composeRule.onNodeWithTag("calendar-day-2026-12-02").performClick()

        text("Both days are included.").assertIsDisplayed()
        text("3 sets").assertIsDisplayed()
        text("2 days will be left without sets").assertIsDisplayed()
        text("1 workout comment").assertIsDisplayed()
        text("1 workout time").assertIsDisplayed()

        text("Delete…").performClick()
        assertEquals(4, workouts.allSets.size)
        dialogButton("Delete 3 sets").performClick()

        text("Deleted 3 sets and 1 workout comment. Personal records were recalculated.").assertIsDisplayed()
        assertEquals(listOf(4L), workouts.allSets.map { it.id })
        assertEquals(listOf(LocalDate.of(2026, 11, 25)), workouts.allComments.map { it.date })
        assertEquals(
            "the running timer in the range went too",
            listOf(outside),
            workouts.workoutTimes.value.values
                .toList(),
        )

        backToHome()
        composeRule.onNodeWithText("No workout logged for this day.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Calendar").performClick()
        assertEquals(listOf(0, 0), dotsOn(yesterday, today))
    }

    @Test
    fun `all history needs the typed word, and suggests and links to a backup first`() {
        setContent()
        openDeleteHistory()

        text("All workout history").performClick()
        text("4 sets").assertIsDisplayed()
        text("2 workout comments").assertIsDisplayed()
        text("Automatic backup is on; no automatic backup has been made yet.").assertIsDisplayed()
        text("Automatic backups keep the five newest files.", substring = true).assertIsDisplayed()
        text("This cannot be undone. Make a backup first", substring = true).assertIsDisplayed()

        text("Delete…").performClick()
        dialogButton("Delete all workout history?").assertIsDisplayed()
        dialogButton("Delete 4 sets").assertIsNotEnabled()
        dialogButton("Delete 4 sets").performClick()
        assertEquals(4, workouts.allSets.size)

        composeRule.onNode(hasText("Confirmation word") and hasAnyAncestor(isDialog())).performTextInput("DELETE")
        dialogButton("Delete 4 sets").assertIsEnabled()
        dialogButton("Delete 4 sets").performClick()

        text("Deleted 4 sets and 2 workout comments. Personal records were recalculated.").assertIsDisplayed()
        assertTrue(workouts.allSets.isEmpty())
        assertTrue(workouts.allComments.isEmpty())

        text("Backup and restore").performScrollTo().performClick()
        composeRule.onNodeWithText("Backup screen").assertIsDisplayed()
        assertTrue(backupOpened)
    }

    @Test
    fun `cancelling the second step deletes nothing`() {
        setContent()
        openDeleteHistory()
        text("All workout history").performClick()
        text("Delete…").performClick()

        dialogButton("Cancel").performClick()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        assertEquals(4, workouts.allSets.size)
        assertTrue(deletions.requests.isEmpty())
    }

    private fun text(
        text: String,
        substring: Boolean,
    ) = composeRule.onNodeWithText(text, substring = substring).performScrollTo()
}
