package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// A tall screen so the list under the input fields is composed without scrolling.
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class TrainingScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val running = Exercise(id = 2, name = "Running", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, running))
    private var backClicks = 0

    private fun setContent(exercise: Exercise = bench) {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(exercise.id, "2026-12-02"),
                savedState = SavedStateHandle(),
                settings = FakeSettingsRepository(),
                workouts = workouts,
                exercises = exercises,
                getInitialValues = GetInitialSetValuesUseCase(workouts),
                saveSet = SaveSetUseCase(workouts),
                updateSet = UpdateSetUseCase(workouts),
            )
        composeRule.setContent {
            SetsmithTheme {
                TrainingRoute(
                    key = TrainingKey(exercise.id, "2026-12-02"),
                    onBack = { backClicks++ },
                    viewModel = viewModel,
                )
            }
        }
    }

    @Test
    fun `log a set, select it, update it and delete it`() {
        setContent()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("Track").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithText("Clear").assertIsDisplayed()

        // Enter weight by typing and reps with the plus button, then save.
        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("80")
        repeat(8) { composeRule.onNodeWithContentDescription("Increase Reps").performClick() }
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithText("80 kg × 8").assertIsDisplayed()
        composeRule.onNodeWithText("1").assertIsDisplayed()

        // Saving the same values again adds a second set.
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("2").assertIsDisplayed()

        // Select the first set: the buttons change and its values are loaded.
        composeRule.onAllNodesWithText("80 kg × 8")[0].performClick()
        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Increase Weight").performClick()
        composeRule.onNodeWithText("Update").performClick()
        composeRule.onNodeWithText("82.5 kg × 8").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsDisplayed()

        // Select and delete it, after confirming.
        composeRule.onNodeWithText("82.5 kg × 8").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete set?").assertIsDisplayed()
        composeRule
            .onAllNodesWithText("Delete")
            .filterToOne(hasAnyAncestor(isDialog()))
            .performClick()

        composeRule.onNodeWithText("82.5 kg × 8").assertDoesNotExist()
        composeRule.onNodeWithText("80 kg × 8").assertIsDisplayed()
    }

    @Test
    fun `tapping a selected set again deselects it`() {
        setContent()
        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("60")
        composeRule.onNodeWithContentDescription("Increase Reps").performClick()
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithText("60 kg × 1").performClick()
        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithText("60 kg × 1").performClick()

        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithText("Update").assertDoesNotExist()
    }

    @Test
    fun `history and graph are placeholders and back leaves the screen`() {
        setContent()

        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("Coming soon.").assertIsDisplayed()
        composeRule.onNodeWithText("Graph").performClick()
        composeRule.onNodeWithText("Coming soon.").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        assert(backClicks == 1)
    }

    @Test
    fun `a distance and time exercise shows its fields and nothing else`() {
        setContent(running)

        composeRule.onNodeWithText("Running").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Distance").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Minutes").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Weight").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Reps").assertDoesNotExist()
        composeRule.onNodeWithText("Enter at least one value above zero to save this set.").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun `log a run, pick a unit, select it, update it and delete it`() {
        setContent(running)

        // Kilometres are offered first in metric; pick miles, type the distance and 25 minutes.
        composeRule.onNodeWithText("km").assertIsSelected()
        composeRule.onNodeWithText("mi").performClick()
        composeRule.onNodeWithText("mi").assertIsSelected()
        composeRule.onNodeWithContentDescription("Distance").performTextReplacement("5")
        composeRule.onNodeWithContentDescription("Minutes").performTextReplacement("25")
        composeRule.onNodeWithText("Enter at least one value above zero to save this set.").assertDoesNotExist()
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithText("5 mi · 25:00").assertIsDisplayed()

        // Select it, step the distance up by half a mile and update.
        composeRule.onNodeWithText("5 mi · 25:00").performClick()
        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Increase Distance").performClick()
        composeRule.onNodeWithContentDescription("Seconds").performTextReplacement("90")
        composeRule.onNodeWithText("Update").performClick()
        // 90 seconds were carried over to 1:30.
        composeRule.onNodeWithText("5.5 mi · 26:30").assertIsDisplayed()

        // Select and delete it, after confirming.
        composeRule.onNodeWithText("5.5 mi · 26:30").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete set?").assertIsDisplayed()
        composeRule
            .onAllNodesWithText("Delete")
            .filterToOne(hasAnyAncestor(isDialog()))
            .performClick()

        composeRule.onNodeWithText("5.5 mi · 26:30").assertDoesNotExist()
    }

    @Test
    fun `an hour or more is shown with hours`() {
        setContent(running)

        composeRule.onNodeWithContentDescription("Distance").performTextReplacement("10")
        composeRule.onNodeWithContentDescription("Hours").performTextReplacement("1")
        composeRule.onNodeWithContentDescription("Minutes").performTextReplacement("2")
        composeRule.onNodeWithContentDescription("Seconds").performTextReplacement("3")
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithText("10 km · 1:02:03").assertIsDisplayed()
    }
}
