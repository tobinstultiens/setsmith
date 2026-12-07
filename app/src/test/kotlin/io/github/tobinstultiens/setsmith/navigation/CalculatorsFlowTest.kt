package io.github.tobinstultiens.setsmith.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.training.HistoryViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.restTimerTools
import io.github.tobinstultiens.setsmith.feature.tools.OneRepMaxCalculatorRoute
import io.github.tobinstultiens.setsmith.feature.tools.OneRepMaxCalculatorViewModel
import io.github.tobinstultiens.setsmith.feature.tools.SetCalculatorRoute
import io.github.tobinstultiens.setsmith.feature.tools.SetCalculatorViewModel
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The main flows of the calculators (TLS-02) across screens: log a set on the Track tab, open a calculator from the
 * training screen's menu pre-filled from it, read the results, add sets from the set calculator and find them on
 * the Track tab. Time exercises do not offer the calculators.
 */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class CalculatorsFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val plank = Exercise(id = 2, name = "Plank", categoryId = 1, type = ExerciseType.TIME)
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, plank), sharedWorkouts = workouts)
    private val day = "2026-12-02"

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate ->
                        Column {
                            Button(onClick = { onNavigate(TrainingKey(bench.id, day)) }) { Text("Open bench") }
                            Button(onClick = { onNavigate(TrainingKey(plank.id, day)) }) { Text("Open plank") }
                        }
                    },
                    training = { key, onBack, onNavigate ->
                        TrainingRoute(
                            key = key,
                            recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                            onBack = onBack,
                            onNavigate = onNavigate,
                            viewModel = remember { trainingViewModel(key) },
                            historyViewModel = {
                                remember {
                                    HistoryViewModel(
                                        key = key,
                                        savedState = SavedStateHandle(),
                                        settings = settings,
                                        history = FakeExerciseHistoryRepository(workouts),
                                        exercises = exercises,
                                        copySets =
                                            CopySetsUseCase(
                                                SaveSetUseCase(
                                                    workouts,
                                                    workouts.rebuildRecords(),
                                                    FakeSetAutomation(),
                                                ),
                                            ),
                                    )
                                }
                            },
                        )
                    },
                    oneRepMaxCalculator = { key, onBack ->
                        OneRepMaxCalculatorRoute(key, onBack, remember { oneRepMaxViewModel(key) })
                    },
                    setCalculator = { key, onBack ->
                        SetCalculatorRoute(key, onBack, remember { setCalculatorViewModel(key) })
                    },
                )
            }
        }
    }

    private fun oneRepMaxViewModel(key: OneRepMaxCalculatorKey) =
        OneRepMaxCalculatorViewModel(
            key,
            SavedStateHandle(),
            settings,
            exercises,
            workouts,
            SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
        )

    private fun setCalculatorViewModel(key: SetCalculatorKey) =
        SetCalculatorViewModel(
            key,
            SavedStateHandle(),
            settings,
            exercises,
            SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
        )

    private fun trainingViewModel(key: TrainingKey) =
        TrainingViewModel(
            key = key,
            savedState = SavedStateHandle(),
            settings = settings,
            workouts = workouts,
            exercises = exercises,
            getInitialValues = GetInitialSetValuesUseCase(workouts),
            saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
            updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
            deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
            reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
            supersets = FakeSupersetRepository(workouts),
            completeSet = completeSetUseCase(workouts, FakeSetAutomation()),
            restTimerTools = restTimerTools(),
            addDrop = AddDropUseCase(workouts, settings, FakeSetAutomation()),
            markDone = MarkPlannedSetDoneUseCase(workouts, settings, FakeSetAutomation()),
            finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
            history = FakeExerciseHistoryRepository(workouts),
        )

    private fun openBenchAndLog(
        weight: String,
        reps: Int,
    ) {
        setContent()
        composeRule.onNodeWithText("Open bench").performClick()
        composeRule.onNodeWithContentDescription("Weight (kg)").performTextReplacement(weight)
        repeat(reps) { composeRule.onNodeWithContentDescription("Increase Reps").performClick() }
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithContentDescription("$weight kg, $reps reps", substring = true).assertIsDisplayed()
    }

    /** The result list is longer than the screen: scrolls to the row with [text] and returns it. */
    private fun scrollTo(text: String) =
        composeRule
            .onNode(
                hasScrollToNodeAction(),
            ).performScrollToNode(hasText(text))
            .let { composeRule.onNodeWithText(text) }

    private fun openFromMenu(entry: String) {
        composeRule.onNodeWithContentDescription("Calculators").performClick()
        composeRule.onNodeWithText(entry).performClick()
    }

    @Test
    fun `the 1RM calculator opens with the last set, shows 73_26 and its table, and 32 times 12 shows 44_8`() {
        openBenchAndLog("59", reps = 8)

        openFromMenu("1RM calculator")

        composeRule.onNodeWithText("1RM calculator: Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("73.26 kg").assertIsDisplayed()
        // The table of 2RM to 15RM: 2RM is 73.2555 x 0.9722 = 71.22, 15RM is Epley, 73.2555 / 1.5 = 48.84.
        composeRule.onNodeWithText("2RM").assertIsDisplayed()
        composeRule.onNodeWithText("71.22 kg").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("32")
        composeRule.onNodeWithContentDescription("Reps").performTextReplacement("12")
        composeRule.onNodeWithText("44.8 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Up to 100 reps", substring = true).assertIsDisplayed()
    }

    @Test
    fun `no result is shown for empty input`() {
        setContent()
        composeRule.onNodeWithText("Open bench").performClick()
        openFromMenu("1RM calculator")

        composeRule.onNodeWithText("Enter a weight and reps to see the estimate.").assertIsDisplayed()
    }

    @Test
    fun `the set calculator adds two sets to the workout and they show on the Track tab`() {
        openBenchAndLog("59", reps = 8)

        openFromMenu("Set calculator")

        composeRule.onNodeWithText("Set calculator: Bench Press").assertIsDisplayed()
        // The maximum starts as the best estimate, 73.26 kg, which is also the 100% row.
        composeRule.onNodeWithText("Best estimated 1RM: 73.26 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Heaviest weight: 59 kg").assertIsDisplayed()
        scrollTo("100%").assertIsDisplayed()
        composeRule.onNodeWithText("Add to workout").assertDoesNotExist()

        composeRule.onNodeWithText("5 kg").performClick()
        scrollTo("75%").performClick()
        composeRule.onNodeWithText("Add 55 kg to the workout").assertIsDisplayed()
        composeRule.onNodeWithText("Add to workout").assertIsNotEnabled()
        repeat(5) { composeRule.onNodeWithContentDescription("Increase Reps of the set").performClick() }
        composeRule.onNodeWithText("Add to workout").assertIsEnabled().performClick()
        composeRule.onNodeWithText("Set added: 55 kg × 5").assertIsDisplayed()

        scrollTo("80%").performClick()
        composeRule.onNodeWithText("Add to workout").performClick()
        // 60 kg x 5 beats 55 kg x 5, so the message also tells it is a personal record.
        composeRule.onNodeWithText("Set added: 60 kg × 5. New personal record").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithContentDescription("59 kg, 8 reps", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("55 kg, 5 reps", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("60 kg, 5 reps", substring = true).assertIsDisplayed()
    }

    @Test
    fun `an exercise without weight and reps does not offer the calculators`() {
        setContent()
        composeRule.onNodeWithText("Open plank").performClick()

        composeRule.onNodeWithText("Plank").assertIsDisplayed()
        // No overflow menu at all; the trophy opens the statistics, as there are no records.
        composeRule.onNodeWithContentDescription("Calculators").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Statistics").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Records").assertDoesNotExist()
    }
}
