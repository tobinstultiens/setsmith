package io.github.tobinstultiens.setsmith.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakePlateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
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
import io.github.tobinstultiens.setsmith.feature.tools.PLATE_BAR_TAG
import io.github.tobinstultiens.setsmith.feature.tools.PLATE_ROW_TAG
import io.github.tobinstultiens.setsmith.feature.tools.PlateCalculatorRoute
import io.github.tobinstultiens.setsmith.feature.tools.PlateCalculatorViewModel
import io.github.tobinstultiens.setsmith.feature.tools.PlatesRoute
import io.github.tobinstultiens.setsmith.feature.tools.PlatesViewModel
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The main flows of the plate calculator (TLS-03) across screens: opened from the training screen's menu with the
 * weight of the Track tab, from the home screen's drawer without an exercise; a target gives the plates as
 * text and as a drawing, an unreachable target the closest lower weight and what is missing; switching a plate off and
 * adding a custom plate in the plate list change the result.
 */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class PlateCalculatorFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val squat = Exercise(id = 1, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val press =
        Exercise(
            id = 2,
            name = "Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )
    private val plank = Exercise(id = 3, name = "Plank", categoryId = 1, type = ExerciseType.TIME)
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(squat, press, plank), sharedWorkouts = workouts)
    private val plates = FakePlateRepository()
    private val day = "2026-12-02"
    private val opened = mutableListOf<NavKey>()
    private val calculators = mutableMapOf<PlateCalculatorKey, PlateCalculatorViewModel>()

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate ->
                        Column {
                            Button(onClick = { onNavigate(TrainingKey(squat.id, day)) }) { Text("Open squat") }
                            Button(onClick = { onNavigate(TrainingKey(press.id, day)) }) { Text("Open press") }
                            Button(onClick = { onNavigate(TrainingKey(plank.id, day)) }) { Text("Open plank") }
                            Button(onClick = { onNavigate(PlateCalculatorKey()) }) { Text("Open plate calculator") }
                        }
                    },
                    training = { key, onBack, onNavigate ->
                        TrainingRoute(
                            key = key,
                            recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                            onBack = onBack,
                            onNavigate = onNavigate,
                            viewModel = remember { trainingViewModel(key) },
                            historyViewModel = { remember { historyViewModel(key) } },
                        )
                    },
                    plateCalculator = { key, onBack, onNavigate ->
                        if (opened.lastOrNull() != key) opened += key
                        PlateCalculatorRoute(
                            key = key,
                            onBack = onBack,
                            onNavigate = onNavigate,
                            // Kept per key like the app's ViewModel store keeps it while the entry is on the stack.
                            viewModel = calculatorViewModel(key),
                        )
                    },
                    plates = { key, onBack ->
                        PlatesRoute(
                            key = key,
                            onBack = onBack,
                            viewModel = remember { PlatesViewModel(key, SavedStateHandle(), settings, plates) },
                        )
                    },
                )
            }
        }
    }

    private fun calculatorViewModel(key: PlateCalculatorKey) =
        calculators.getOrPut(key) { PlateCalculatorViewModel(key, SavedStateHandle(), settings, exercises, plates) }

    private fun historyViewModel(key: TrainingKey) =
        HistoryViewModel(
            key = key,
            savedState = SavedStateHandle(),
            settings = settings,
            history = FakeExerciseHistoryRepository(workouts),
            exercises = exercises,
            copySets = CopySetsUseCase(SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation())),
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

    private fun barOf(id: Long) = runBlocking { exercises.getExercise(id)!!.barWeightKg }

    private fun openFromMenu(entry: String) {
        composeRule.onNodeWithContentDescription("Calculators").performClick()
        composeRule.onNodeWithText(entry).performClick()
    }

    /** The calculator is a list longer than the screen: scrolls to the node with [text] and returns it. */
    private fun scrollTo(text: String) =
        composeRule
            .onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText(text))
            .let { composeRule.onNodeWithText(text) }

    private fun drawing() =
        composeRule
            .onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag(PLATE_BAR_TAG))
            .let { composeRule.onNode(hasTestTag(PLATE_BAR_TAG)) }

    @Test
    fun `the training screen's weight is the target and gives the plates as text and as a drawing`() {
        setContent()
        composeRule.onNodeWithText("Open squat").performClick()
        composeRule.onNodeWithContentDescription("Weight (kg)").performTextReplacement("102.5")

        openFromMenu("Plate calculator")

        composeRule.onNodeWithText("Plates: Squat").assertIsDisplayed()
        assertEquals(PlateCalculatorKey(squat.id, 102.5), opened.single())
        composeRule.onNodeWithText("Default bar").assertIsDisplayed()
        // 41.25 kg a side: 25 + 15 + 1.25.
        drawing()
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Bar with, on each side: 1 × 25 kg, 1 × 15 kg, 1 × 1.25 kg")
        scrollTo("1 × 25 kg").assertIsDisplayed()
        scrollTo("1 × 1.25 kg").assertIsDisplayed()
        assertEquals(3, composeRule.onAllNodesWithTag(PLATE_ROW_TAG).fetchSemanticsNodes().size)
        scrollTo("41.25 kg").assertIsDisplayed()
        scrollTo("102.5 kg").assertIsDisplayed()
    }

    @Test
    fun `an unreachable target shows the closest lower weight and the remainder, below the bar says so`() {
        setContent()
        composeRule.onNodeWithText("Open squat").performClick()
        openFromMenu("Plate calculator")

        composeRule.onNodeWithText("Enter a target weight to see the plates.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Target").performTextReplacement("100.3")
        scrollTo("Closest lower weight").assertIsDisplayed()
        scrollTo("100 kg").assertIsDisplayed()
        scrollTo("Short of the target").assertIsDisplayed()
        scrollTo("0.3 kg").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Target").performTextReplacement("15")
        composeRule.onNodeWithText("The target is 5 kg lighter than the bar (20 kg).").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Target").performTextReplacement("20")
        composeRule.onNodeWithText("Just the bar, no plates.").assertIsDisplayed()
        drawing().assertContentDescriptionEquals("Bar without plates")
    }

    @Test
    fun `a pound exercise calculates with the pound plates and the 45 lb bar`() {
        setContent()
        composeRule.onNodeWithText("Open press").performClick()
        composeRule.onNodeWithContentDescription("Weight (lb)").performTextReplacement("135")
        openFromMenu("Plate calculator")

        composeRule.onNodeWithText("Plates: Press").assertIsDisplayed()
        drawing().assertContentDescriptionEquals("Bar with, on each side: 1 × 45 lb")
    }

    @Test
    fun `a bar set for one exercise is kept for it and only for it`() {
        setContent()
        composeRule.onNodeWithText("Open squat").performClick()
        openFromMenu("Plate calculator")

        composeRule.onNodeWithContentDescription("Bar").performTextReplacement("15")
        composeRule.onNodeWithText("Only for this calculation").assertIsDisplayed()
        composeRule.onNodeWithText("Use for this exercise").performClick()
        composeRule.onNodeWithText("The bar of this exercise").assertIsDisplayed()
        assertEquals(15.0, barOf(squat.id)!!, 0.0)
        assertEquals(null, barOf(press.id))

        composeRule.onNodeWithText("Use default bar (20 kg)").performClick()
        composeRule.onNodeWithText("Default bar").assertIsDisplayed()
        assertEquals(null, barOf(squat.id))
    }

    @Test
    fun `without an exercise, switching a plate off and adding a custom plate change the result`() {
        setContent()
        composeRule.onNodeWithText("Open plate calculator").performClick()

        composeRule.onNodeWithText("Plate calculator").assertIsDisplayed()
        assertEquals(PlateCalculatorKey(), opened.single())
        composeRule.onNodeWithContentDescription("Target").performTextReplacement("100")
        drawing().assertContentDescriptionEquals("Bar with, on each side: 1 × 25 kg, 1 × 15 kg")

        // Switch the 15 kg plate off: 40 kg a side becomes 20 + 20.
        composeRule.onNodeWithText("Plates").performClick()
        composeRule
            .onNodeWithContentDescription("15 kg")
            .assertIsOn()
            .performClick()
            .assertIsOff()
        composeRule.onNodeWithContentDescription("Back").performClick()
        drawing().assertContentDescriptionEquals("Bar with, on each side: 2 × 20 kg")

        // A custom 40 kg plate, two of them: one plate a side.
        composeRule.onNodeWithText("Plates").performClick()
        composeRule.onNodeWithText("Add plate").performClick()
        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("40")
        composeRule.onNodeWithContentDescription("Quantity owned").performTextReplacement("2")
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("40 kg").assertIsDisplayed()
        composeRule.onNodeWithText("2 owned, your own").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        drawing().assertContentDescriptionEquals("Bar with, on each side: 1 × 40 kg")
        assertEquals(UnitSystem.METRIC, plates.all.single { it.weight == 40.0 }.unit)
    }

    // The editor is a full-screen dialog over the Plates screen: its overflow is the last of the two.
    private fun editorMenu() = composeRule.onAllNodesWithContentDescription("More options").onLast()

    @Test
    fun `deleting an own plate asks first, Cancel keeps it and Delete removes it`() {
        setContent()
        composeRule.onNodeWithText("Open plate calculator").performClick()
        composeRule.onNodeWithText("Plates").performClick()
        composeRule.onNodeWithText("Add plate").performClick()
        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("40")
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("40 kg").performClick()

        editorMenu().performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete this plate?").assertIsDisplayed()
        assertEquals(1, plates.all.count { it.weight == 40.0 })

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Delete this plate?").assertDoesNotExist()
        composeRule.onNodeWithText("Edit plate").assertIsDisplayed()
        assertEquals(1, plates.all.count { it.weight == 40.0 })

        editorMenu().performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals(0, plates.all.count { it.weight == 40.0 })
    }

    @Test
    fun `an exercise that records no weight does not offer the plate calculator`() {
        setContent()
        composeRule.onNodeWithText("Open plank").performClick()

        composeRule.onNodeWithContentDescription("Calculators").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Statistics").assertIsDisplayed()
    }
}
