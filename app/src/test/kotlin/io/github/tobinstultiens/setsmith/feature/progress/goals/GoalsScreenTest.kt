package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.GoalsKey
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The goals screen in the app's navigation, on fakes: add a goal (the exercise picker first, then type and target),
 * see current → target and the percentage, tap it to see the set behind it and open that day, reorder, delete.
 */
@RunWith(RobolectricTestRunner::class)
class GoalsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 4)
    private val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val bench = Exercise(id = 1, name = "Bench press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 2, name = "Run", categoryId = 1, type = ExerciseType.DISTANCE_AND_TIME)
    private val exercises =
        FakeExerciseRepository(
            listOf(bench, run),
            listOf(
                WorkoutSet(id = 1, exerciseId = 1, date = LocalDate.of(2026, 11, 2), weightKg = 80.0, reps = 5),
                WorkoutSet(id = 2, exerciseId = 1, date = LocalDate.of(2026, 11, 9), weightKg = 90.0, reps = 3),
            ),
        )
    private val goals = FakeGoalRepository(exercises)
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC)

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { key, onNavigate ->
                        Column {
                            Text("Home on ${key.date ?: "today"}")
                            Button(onClick = { onNavigate(GoalsKey) }) { Text("Open goals") }
                        }
                    },
                    exercisePicker = { _, onPicked, _, _ ->
                        Column {
                            Text("Pick an exercise")
                            listOf(bench, run).forEach { Button(onClick = { onPicked(it.id) }) { Text(it.name) } }
                        }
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
        composeRule.onNodeWithText("Open goals").performClick()
    }

    private fun addGoal(
        exercise: String,
        type: String,
        target: String,
        targetLabel: String,
    ) {
        composeRule.onNodeWithContentDescription("Add goal").performClick()
        composeRule.onNodeWithText("Pick an exercise").assertIsDisplayed()
        composeRule.onNodeWithText(exercise).performClick()
        composeRule.onNodeWithText("New goal").assertIsDisplayed()
        composeRule.onNodeWithText(type).performScrollTo().performClick()
        composeRule
            .onNode(hasSetTextAction() and hasContentDescription(targetLabel))
            .performScrollTo()
            .performTextInput(target)
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.waitForIdle()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun addSeeProgressOpenTheSetBehindItReorderAndDelete() {
        setContent()
        composeRule.onNodeWithText("No goals yet", substring = true).assertIsDisplayed()

        // Save without a target: the error is at the field and nothing is stored.
        composeRule.onNodeWithContentDescription("Add goal").performClick()
        composeRule.onNodeWithText("Bench press").performClick()
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("Enter a target above zero.").performScrollTo().assertIsDisplayed()
        assertEquals(0, goals.all.size)
        composeRule.onNode(hasContentDescription("Back") and hasAnyAncestor(isDialog())).performClick()

        addGoal("Bench press", "Max weight", "100", "Target")
        addGoal("Bench press", "Workout reps", "10", "Target")
        assertEquals(listOf(GoalType.MAX_WEIGHT, GoalType.WORKOUT_REPS), goals.all.map { it.type })
        val (weight, reps) = goals.all.map { it.id }

        composeRule.onNodeWithText("Max weight · 90 kg → 100 kg · 90%").assertIsDisplayed()
        composeRule.onNodeWithText("Workout reps · 5 reps → 10 reps · 50%").assertIsDisplayed()

        // Tap: the set behind the current value, then its day on the home screen.
        composeRule.onNodeWithTag(goalRowTag(weight)).performClick()
        composeRule.onNodeWithText("The best set, on", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("90 kg × 3").assertIsDisplayed()
        composeRule.onNodeWithText("Go to day").performClick()
        composeRule.onNodeWithText("Home on 2026-11-09").assertIsDisplayed()
        composeRule.onNodeWithText("Open goals").performClick()

        // Reorder by drag, then back with TalkBack's move action.
        composeRule.onNodeWithTag(goalDragHandleTag(reps), useUnmergedTree = true).performTouchInput {
            down(center)
            repeat(25) { moveBy(Offset(0f, -10f)) }
            up()
        }
        composeRule.waitForIdle()
        assertEquals(listOf(reps, weight), goals.all.map { it.id })
        composeRule
            .onNodeWithTag(goalRowTag(reps))
            .performCustomAccessibilityActionWithLabel("Move the Workout reps goal of Bench press down")
        composeRule.waitForIdle()
        assertEquals(listOf(weight, reps), goals.all.map { it.id })

        // Delete asks first.
        composeRule.onNodeWithTag(goalMenuTag(weight)).performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete this goal?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(reps), goals.all.map { it.id })
    }

    @Test
    fun deleteAGoalFromTheOverflowMenuOfItsForm() {
        setContent()
        addGoal("Bench press", "Max weight", "100", "Target")
        val id = goals.all.single().id

        composeRule.onNodeWithTag(goalMenuTag(id)).performClick()
        composeRule.onNodeWithText("Change").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete this goal?").assertIsDisplayed()
        assertEquals(1, goals.all.size)
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        assertEquals(0, goals.all.size)
    }
}
