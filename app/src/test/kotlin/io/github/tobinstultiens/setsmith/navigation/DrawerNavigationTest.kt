package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/**
 * Each item of the home screen's navigation drawer (UI-02) opens its screen through the real shell, and Back comes
 * back to the home screen with the drawer shut. The screens are stand-ins (the real ones are tested with their own
 * flows: the routines, the body tracker and the settings through the drawer in their own tests); what is checked is
 * which key each item opens and what that screen is given.
 */
@RunWith(RobolectricTestRunner::class)
class DrawerNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository()
    private val categories = FakeCategoryRepository()
    private var pickerDate: String? = null
    private var plateCalculatorKey: PlateCalculatorKey? = null

    private fun setContent() {
        val viewModel =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                FakeSettingsRepository(),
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
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = viewModel) },
                    picker = { key, _, onBack, _ ->
                        pickerDate = key.date
                        PlaceholderScreen("Exercise picker", onBack)
                    },
                    calendar = { _, _, _, _, onBack -> PlaceholderScreen("Calendar screen", onBack) },
                    analysis = { onBack -> PlaceholderScreen("Analysis screen", onBack) },
                    goals = { _, _, onBack -> PlaceholderScreen("Goals screen", onBack) },
                    plateCalculator = { key, onBack, _ ->
                        plateCalculatorKey = key
                        PlaceholderScreen("Plate calculator screen", onBack)
                    },
                    backup = { onBack, _ -> PlaceholderScreen("Backup screen", onBack) },
                    settings = { _, onBack -> PlaceholderScreen("Settings screen", onBack) },
                )
            }
        }
    }

    @Test
    fun `each item opens its screen and back returns to the home screen with the drawer shut`() {
        setContent()
        val opens =
            listOf(
                "Calendar" to "Calendar screen",
                "Exercises" to "Exercise picker",
                "Analysis" to "Analysis screen",
                "Goals" to "Goals screen",
                "Plate calculator" to "Plate calculator screen",
                "Backup and export" to "Backup screen",
                "Settings" to "Settings screen",
            )

        for ((item, screen) in opens) {
            composeRule.openFromDrawer(item)
            composeRule.onNodeWithText(screen).assertIsDisplayed()
            composeRule.onNodeWithContentDescription("Back").performClick()

            composeRule.onNodeWithText("Today").assertIsDisplayed()
            composeRule.onNodeWithText("Workout log").assertIsNotDisplayed()
        }
        assertEquals("the exercises are opened for the selected day", "2026-12-02", pickerDate)
        assertEquals("the plate calculator is the one without an exercise", PlateCalculatorKey(), plateCalculatorKey)
    }

    @Test
    fun `the workout log item shuts the drawer and stays on the home screen`() {
        setContent()

        composeRule.openFromDrawer("Workout log")

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Workout log").assertIsNotDisplayed()
    }

    @Test
    fun `the keys the items open, for the selected day`() {
        val date = LocalDate.of(2026, 12, 4).toString()

        assertEquals(
            listOf(
                null,
                CalendarKey(),
                RoutinesKey(date),
                AddExerciseKey(date, ExerciseListMode.MANAGE),
                BodyTrackerKey,
                AnalysisKey,
                GoalsKey,
                PlateCalculatorKey(),
                BackupKey,
                SettingsKey,
            ),
            DrawerDestination.entries.map { it.key(date) },
        )
    }
}
