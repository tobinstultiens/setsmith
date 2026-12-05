package io.github.tobinstultiens.setsmith.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsRoute
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The progress screen of one exercise (UI-07) in the app's navigation, on fakes: the tabs for three exercise types,
 * a subdued record with its TalkBack text, the record history from a row, the goals of the exercise (add, change,
 * delete) and their place in the list of all goals.
 */
@Config(qualifiers = "w360dp-h800dp")
@RunWith(RobolectricTestRunner::class)
class ProgressFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val clock = fixedClock("2026-12-04T12:00:00Z")
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC)
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val cardio = Category(id = 2, name = "Cardio", color = 0xFF43A047.toInt())
    private val bench = Exercise(id = 1, name = "Bench press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 2, name = "Run", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val pushUps = Exercise(id = 3, name = "Push-ups", categoryId = 1, type = ExerciseType.REPS)
    private val exercises =
        FakeExerciseRepository(
            listOf(bench, run, pushUps),
            listOf(
                WorkoutSet(id = 1, exerciseId = 1, date = LocalDate.of(2026, 11, 2), weightKg = 80.0, reps = 5),
                WorkoutSet(id = 2, exerciseId = 1, date = LocalDate.of(2026, 11, 9), weightKg = 80.0, reps = 6),
                WorkoutSet(id = 3, exerciseId = 1, date = LocalDate.of(2026, 11, 16), weightKg = 90.0, reps = 3),
                WorkoutSet(id = 4, exerciseId = 3, date = LocalDate.of(2026, 11, 16), reps = 20),
            ),
        )
    private val categories = FakeCategoryRepository(listOf(chest, cardio))
    private val goals = FakeGoalRepository(exercises)

    private fun setContent(exercise: Exercise = bench) {
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { key, onNavigate ->
                        Column {
                            Text("Home on ${key.date ?: "today"}")
                            Button(onClick = { onNavigate(ProgressKey(exercise.id, "2026-12-04")) }) {
                                Text("Open progress")
                            }
                            Button(onClick = { onNavigate(GoalsKey) }) { Text("Open all goals") }
                        }
                    },
                    progress = { key, onGoToDay, onBack ->
                        ProgressUnderTest(key, onGoToDay, onBack, settings, exercises, categories, goals, clock)
                    },
                    goals = { onNavigate, onGoToDay, onBack ->
                        GoalsRoute(
                            onNavigate = onNavigate,
                            onGoToDay = onGoToDay,
                            onBack = onBack,
                            viewModel =
                                viewModel {
                                    GoalsViewModel(null, createSavedStateHandle(), goals, exercises, settings, clock)
                                },
                        )
                    },
                )
            }
        }
        composeRule.onNodeWithText("Open progress").performClick()
    }

    @Test
    fun `a weight and reps exercise has Records, Statistics and Goals, opens on Records, with its category`() {
        setContent(bench)

        composeRule.onNodeWithText("Bench press").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()
        composeRule.onNode(isTab("Records")).assertIsSelected()
        composeRule.onNode(isTab("Statistics")).assertIsDisplayed()
        composeRule.onNode(isTab("Goals")).assertIsDisplayed()
        composeRule.onNodeWithText("Actual").assertIsDisplayed()
    }

    @Test
    fun `a distance and time exercise has no Records tab and opens on Statistics`() {
        setContent(run)

        composeRule.onNodeWithText("Cardio").assertIsDisplayed()
        composeRule.onNode(isTab("Records")).assertDoesNotExist()
        composeRule.onNode(isTab("Statistics")).assertIsSelected()
        composeRule.onNode(isTab("Goals")).assertIsDisplayed()
    }

    @Test
    fun `a reps only exercise has no Records tab either`() {
        setContent(pushUps)

        composeRule.onNode(isTab("Records")).assertDoesNotExist()
        composeRule.onNode(isTab("Statistics")).assertIsSelected()
        composeRule.onNode(isTab("Goals")).assertIsDisplayed()
    }

    @Test
    fun `a record that more reps match is subdued, without the mark, and TalkBack gets the reason`() {
        setContent(bench)

        // 80 kg x 5 is beaten by 80 kg x 6; 90 kg x 3 and 80 kg x 6 are the current records.
        val subdued =
            composeRule
                .onNodeWithTag("record-row-5")
                .fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription]
        assertEquals(
            listOf("5 reps, 80 kg on Nov 2, 2026, Beaten by the same or more weight at more reps"),
            subdued,
        )
        val current =
            composeRule
                .onNodeWithTag("record-row-6")
                .fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription]
        // The current record is read with its mark.
        assertEquals(listOf("6 reps, 80 kg on Nov 9, 2026", "Personal record"), current)
        // Two marks: the subdued row has none, and colour or fading is not the only sign.
        composeRule.onAllNodesWithContentDescription("Personal record", useUnmergedTree = true).assertCountEquals(2)
        composeRule
            .onNodeWithText("A faded record was matched or beaten with more reps.", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `a row opens the record history of its rep count, which goes to its day`() {
        setContent(bench)

        composeRule.onNodeWithTag("record-row-6").performClick()
        composeRule.onNodeWithText("Record history: 6 reps").assertIsDisplayed()
        composeRule.onNodeWithText("Go to day").performClick()

        composeRule.onNodeWithText("Home on 2026-11-09").assertIsDisplayed()
    }

    @Test
    fun `the date range dialog opens from the bar and closes with Done`() {
        setContent(bench)

        composeRule.onNodeWithContentDescription("Date range: all time").performClick()
        composeRule.onNodeWithText("Date range").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithText("3 reps").assertIsDisplayed()
    }

    @Test
    fun `add, change and delete a goal of the exercise, which is in the list of all goals too`() {
        runBlocking {
            goals.addGoal(
                Goal(exerciseId = run.id, type = GoalType.MAX_WORKOUT_DISTANCE, target = 10_000.0),
            )
        }
        setContent(bench)
        composeRule.onNode(isTab("Goals")).performClick()

        // Only this exercise's goals are listed; the empty state says how to add one.
        composeRule.onNodeWithText("No goals for this exercise yet", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Run").assertDoesNotExist()

        composeRule.onNodeWithText("Add goal").performClick()
        composeRule.onNodeWithText("New goal").assertIsDisplayed()
        // The exercise is the screen's own: it is shown, and tapping it picks nothing.
        composeRule.onNode(hasText("Bench press") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        composeRule.onNodeWithText("Max weight").performScrollTo().performClick()
        composeRule
            .onNode(hasSetTextAction() and hasContentDescription("Target (kg)"))
            .performScrollTo()
            .performTextInput("100")
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(run.id, bench.id), goals.all.map { it.exerciseId })
        composeRule.onNodeWithText("Max weight").assertIsDisplayed()
        composeRule.onNodeWithText("90 kg → 100 kg · 90%").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("More options for the Max weight goal of Bench press").performClick()
        composeRule.onNodeWithText("Change").performClick()
        composeRule
            .onNode(hasSetTextAction() and hasContentDescription("Target (kg)"))
            .performScrollTo()
            .performTextReplacement("120")
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("90 kg → 120 kg · 75%").assertIsDisplayed()

        // The global list holds both exercises' goals.
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Open all goals").performClick()
        composeRule.onNodeWithText("Max weight · 90 kg → 120 kg · 75%").assertIsDisplayed()
        composeRule.onNodeWithText("Run").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Open progress").performClick()
        composeRule.onNode(isTab("Goals")).performClick()
        composeRule.onNodeWithContentDescription("More options for the Max weight goal of Bench press").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete this goal?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(run.id), goals.all.map { it.exerciseId })
        composeRule.onNodeWithText("No goals for this exercise yet", substring = true).assertIsDisplayed()
    }
}
