package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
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
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    private val press =
        Exercise(
            id = 3,
            name = "Overhead Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )
    private val exercises = FakeExerciseRepository(listOf(bench, running, press))
    private val day = java.time.LocalDate.of(2026, 12, 2)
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
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
                supersets = FakeSupersetRepository(workouts),
                completeSet = completeSetUseCase(workouts, FakeSetAutomation()),
                restTimerTools = restTimerTools(),
                addDrop = AddDropUseCase(workouts, FakeSettingsRepository(), FakeSetAutomation()),
                markDone = MarkPlannedSetDoneUseCase(workouts, FakeSettingsRepository(), FakeSetAutomation()),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
                history = FakeExerciseHistoryRepository(workouts),
            )
        composeRule.setContent {
            SetsmithTheme {
                TrainingRoute(
                    key = TrainingKey(exercise.id, "2026-12-02"),
                    recordHistoryViewModel = { remember { recordHistoryViewModel(1) } },
                    onBack = { backClicks++ },
                    onNavigate = {},
                    viewModel = viewModel,
                    historyViewModel = {
                        remember {
                            HistoryViewModel(
                                key = TrainingKey(exercise.id, "2026-12-02"),
                                savedState = SavedStateHandle(),
                                settings = FakeSettingsRepository(),
                                history = FakeExerciseHistoryRepository(workouts),
                                exercises = exercises,
                                copySets =
                                    CopySetsUseCase(
                                        SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                                    ),
                            )
                        }
                    },
                    graphViewModel = {
                        remember {
                            GraphViewModel(
                                key = TrainingKey(exercise.id, "2026-12-02"),
                                savedState = SavedStateHandle(),
                                settings = FakeSettingsRepository(),
                                exercises = exercises,
                                clock = fixedClock("2026-12-02T12:00:00Z"),
                            )
                        }
                    },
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
        composeRule.onNodeWithContentDescription("Weight (kg)").performTextReplacement("80")
        repeat(8) { composeRule.onNodeWithContentDescription("Increase Reps").performClick() }
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithContentDescription("80 kg, 8 reps", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("1").assertIsDisplayed()

        // Saving the same values again adds a second set.
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("2").assertIsDisplayed()

        // Select the first set: the buttons change and its values are loaded.
        composeRule.onAllNodesWithContentDescription("80 kg, 8 reps", substring = true)[0].performClick()
        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Increase Weight (kg)").performClick()
        composeRule.onNodeWithText("Update").performClick()
        composeRule.onNodeWithContentDescription("82.5 kg, 8 reps", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsDisplayed()

        // Select and delete it, after confirming.
        composeRule.onNodeWithContentDescription("82.5 kg, 8 reps", substring = true).performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete set?").assertIsDisplayed()
        composeRule
            .onAllNodesWithText("Delete")
            .filterToOne(hasAnyAncestor(isDialog()))
            .performClick()

        composeRule.onNodeWithContentDescription("82.5 kg, 8 reps", substring = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("80 kg, 8 reps", substring = true).assertIsDisplayed()
    }

    @Test
    fun `tapping a selected set again deselects it`() {
        setContent()
        composeRule.onNodeWithContentDescription("Weight (kg)").performTextReplacement("60")
        composeRule.onNodeWithContentDescription("Increase Reps").performClick()
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithContentDescription("60 kg, 1 rep", substring = true).performClick()
        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("60 kg, 1 rep", substring = true).performClick()

        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithText("Update").assertDoesNotExist()
    }

    @Test
    fun `the graph tab says there is nothing to draw yet and back leaves the screen`() {
        setContent()

        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("No history yet").assertIsDisplayed()
        composeRule.onNodeWithText("Graph").performClick()
        composeRule
            .onNodeWithText(
                "Nothing logged for this exercise yet, so there is nothing to draw.",
            ).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        assert(backClicks == 1)
    }

    @Test
    fun `a distance and time exercise shows its fields and nothing else`() {
        setContent(running)

        composeRule.onNodeWithText("Running").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Distance").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Minutes").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Weight (kg)").assertDoesNotExist()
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

        composeRule.onNodeWithContentDescription("5 mi, 25:00", substring = true).assertIsDisplayed()

        // Select it, step the distance up by half a mile and update.
        composeRule.onNodeWithContentDescription("5 mi, 25:00", substring = true).performClick()
        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Increase Distance").performClick()
        composeRule.onNodeWithContentDescription("Seconds").performTextReplacement("90")
        composeRule.onNodeWithText("Update").performClick()
        // 90 seconds were carried over to 1:30.
        composeRule.onNodeWithContentDescription("5.5 mi, 26:30", substring = true).assertIsDisplayed()

        // Select and delete it, after confirming.
        composeRule.onNodeWithContentDescription("5.5 mi, 26:30", substring = true).performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete set?").assertIsDisplayed()
        composeRule
            .onAllNodesWithText("Delete")
            .filterToOne(hasAnyAncestor(isDialog()))
            .performClick()

        composeRule.onNodeWithContentDescription("5.5 mi, 26:30", substring = true).assertDoesNotExist()
    }

    @Test
    fun `an hour or more is shown with hours`() {
        setContent(running)

        composeRule.onNodeWithContentDescription("Distance").performTextReplacement("10")
        composeRule.onNodeWithContentDescription("Hours").performTextReplacement("1")
        composeRule.onNodeWithContentDescription("Minutes").performTextReplacement("2")
        composeRule.onNodeWithContentDescription("Seconds").performTextReplacement("3")
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithContentDescription("10 km, 1:02:03", substring = true).assertIsDisplayed()
    }

    private fun logSets(vararg weights: Double) {
        runBlocking {
            weights.forEach { workouts.addSet(WorkoutSet(exerciseId = 1, date = day, weightKg = it, reps = 8)) }
        }
    }

    private fun inDialog(text: String) = composeRule.onAllNodesWithText(text).filterToOne(hasAnyAncestor(isDialog()))

    private fun commentField() = composeRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))

    @Test
    fun `every set row has a comment icon, and a set without a comment shows no text and no highlight`() {
        logSets(80.0, 82.5)
        setContent()

        composeRule.onAllNodesWithContentDescription("Add comment to set", substring = true).assertCountEquals(2)
        composeRule.onAllNodesWithContentDescription("Edit comment", substring = true).assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Add comment to set 1").assertHasClickAction()
        composeRule.onNodeWithContentDescription("Add comment to set 2").assertHasClickAction()
        // Touch target of at least 48 dp.
        val touch =
            composeRule
                .onNodeWithContentDescription("Add comment to set 1")
                .fetchSemanticsNode()
                .touchBoundsInRoot
        val density = composeRule.density.density
        assertTrue(touch.width / density >= 48f - 0.5f)
        assertTrue(touch.height / density >= 48f - 0.5f)
    }

    @Test
    fun `add, see, change and delete the comment of a set`() {
        logSets(80.0, 82.5)
        setContent()

        // Add: the dialog opens empty, without Delete.
        composeRule.onNodeWithContentDescription("Add comment to set 1").performClick()
        composeRule.onNodeWithText("Set comment").assertIsDisplayed()
        composeRule.onAllNodesWithText("Delete").assertCountEquals(0)
        commentField().performTextInput("Felt easy")
        inDialog("Save").performClick()

        // The text is on the Track tab under the row, the icon of that set is highlighted, the other is not.
        composeRule.onNodeWithText("Set comment").assertDoesNotExist()
        composeRule.onNodeWithText("Felt easy", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Edit comment of set 1").assertExists()
        composeRule.onNodeWithContentDescription("Add comment to set 2").assertExists()
        composeRule.onAllNodesWithContentDescription("Edit comment", substring = true).assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription("Add comment", substring = true).assertCountEquals(1)
        assertEquals("Felt easy", runBlocking { workouts.getSet(1)?.comment })

        // Change: the dialog starts with the stored text.
        composeRule.onNodeWithContentDescription("Edit comment of set 1").performClick()
        commentField().assertTextContains("Felt easy")
        composeRule.onAllNodesWithText("Delete").filterToOne(hasAnyAncestor(isDialog())).assertIsDisplayed()
        commentField().performTextReplacement("Felt heavy\nleft shoulder sore")
        inDialog("Save").performClick()
        composeRule.onNodeWithText("Felt easy", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Felt heavy", substring = true).assertIsDisplayed()
        assertEquals("Felt heavy\nleft shoulder sore", runBlocking { workouts.getSet(1)?.comment })

        // Cancel changes nothing.
        composeRule.onNodeWithContentDescription("Edit comment of set 1").performClick()
        commentField().performTextReplacement("discarded")
        inDialog("Cancel").performClick()
        composeRule.onNodeWithText("discarded", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Felt heavy", substring = true).assertIsDisplayed()

        // Delete: the text and the highlight are gone.
        composeRule.onNodeWithContentDescription("Edit comment of set 1").performClick()
        inDialog("Delete").performClick()
        composeRule.onNodeWithText("Felt heavy", substring = true).assertDoesNotExist()
        composeRule.onAllNodesWithContentDescription("Add comment", substring = true).assertCountEquals(2)
        composeRule.onAllNodesWithContentDescription("Edit comment", substring = true).assertCountEquals(0)
        assertEquals("", runBlocking { workouts.getSet(1)?.comment })
    }

    @Test
    fun `saving a blank comment stores no comment`() {
        logSets(80.0)
        setContent()

        composeRule.onNodeWithContentDescription("Add comment to set 1").performClick()
        commentField().performTextInput("   ")
        inDialog("Save").performClick()

        composeRule.onNodeWithContentDescription("Add comment to set 1").assertIsDisplayed()
        assertEquals("", runBlocking { workouts.getSet(1)?.comment })
    }

    @Test
    fun `tapping the comment icon does not select the row`() {
        logSets(80.0, 82.5)
        setContent()

        composeRule.onNodeWithContentDescription("Add comment to set 1").performClick()
        inDialog("Cancel").performClick()

        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithText("Update").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("80 kg, 8 reps", substring = true).assertIsNotSelected()

        // Tapping the row itself still selects it.
        composeRule.onNodeWithContentDescription("80 kg, 8 reps", substring = true).performClick()
        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("80 kg, 8 reps", substring = true).assertIsSelected()
    }

    @Test
    fun `editing a set's values keeps its comment, and deleting the set removes it`() {
        logSets(80.0)
        runBlocking { workouts.updateSetComment(1, "Felt easy") }
        setContent()

        composeRule.onNodeWithContentDescription("80 kg, 8 reps", substring = true).performClick()
        composeRule.onNodeWithContentDescription("Increase Weight (kg)").performClick()
        composeRule.onNodeWithText("Update").performClick()
        composeRule.onNodeWithText("Felt easy", substring = true).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("82.5 kg, 8 reps", substring = true).performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onAllNodesWithText("Delete").filterToOne(hasAnyAncestor(isDialog())).performClick()

        composeRule.onNodeWithText("Felt easy", substring = true).assertDoesNotExist()
        assertNull(runBlocking { workouts.getSet(1) })
        composeRule.onAllNodesWithContentDescription("Add comment", substring = true).assertCountEquals(0)
    }

    @Test
    fun `the comment dialog and the typed text survive the screen being recreated`() {
        logSets(80.0)
        val savedState = SavedStateHandle()
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            SetsmithTheme {
                // A new ViewModel on the same saved state, like the activity coming back after rotation.
                val viewModel =
                    remember {
                        TrainingViewModel(
                            key = TrainingKey(bench.id, "2026-12-02"),
                            savedState = savedState,
                            settings = FakeSettingsRepository(),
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
                            addDrop = AddDropUseCase(workouts, FakeSettingsRepository(), FakeSetAutomation()),
                            markDone =
                                MarkPlannedSetDoneUseCase(
                                    workouts,
                                    FakeSettingsRepository(),
                                    FakeSetAutomation(),
                                ),
                            finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
                            history = FakeExerciseHistoryRepository(workouts),
                        )
                    }
                TrainingRoute(
                    key = TrainingKey(bench.id, "2026-12-02"),
                    recordHistoryViewModel = { remember { recordHistoryViewModel(1) } },
                    onBack = {},
                    onNavigate = {},
                    viewModel = viewModel,
                )
            }
        }
        composeRule.onNodeWithContentDescription("Add comment to set 1").performClick()
        commentField().performTextInput("Felt easy,\nleft shoulder")

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Set comment").assertIsDisplayed()
        commentField().assertTextContains("Felt easy,\nleft shoulder")
        assertEquals("", runBlocking { workouts.getSet(1)?.comment })
    }

    @Test
    fun `an exercise set to pounds shows, steps and stores pounds in a metric app`() {
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = press.id, date = day, weightKg = 45.3592, reps = 5))
        }
        setContent(press)

        // The stored 45.3592 kg is shown, and pre-filled, as 100 lb; the field steps by the pound increment.
        composeRule.onNodeWithContentDescription("100 lb, 5 reps", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Increase Weight (lb)").performClick()
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithContentDescription("105 lb, 5 reps", substring = true).assertIsDisplayed()
        val stored = runBlocking { workouts.observeSetsOn(day, press.id).first() }.map { it.weightKg }
        assertEquals(listOf(45.3592, 47.6272), stored)
    }
}
