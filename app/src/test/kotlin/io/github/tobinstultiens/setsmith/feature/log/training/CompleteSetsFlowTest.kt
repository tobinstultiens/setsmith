package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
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
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.settings.SettingsFixture
import io.github.tobinstultiens.setsmith.feature.settings.SettingsRoute
import io.github.tobinstultiens.setsmith.feature.settings.SettingsViewModel
import io.github.tobinstultiens.setsmith.navigation.HomeKey
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.navigation.openFromDrawer
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The main flow of LOG-09 through the real screens: Settings, home, training screen, question, exercise list. */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class CompleteSetsFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val day = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, squat))
    private val categories =
        FakeCategoryRepository(listOf(Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())))

    private fun logSets(
        exercise: Exercise,
        firstWeight: Double,
    ) = runBlocking {
        repeat(3) {
            workouts.addSet(
                WorkoutSet(exerciseId = exercise.id, date = day, weightKg = firstWeight + 10 * it, reps = 5),
            )
        }
    }

    private fun setContent() {
        val home =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                settings,
                workouts,
                exercises,
                categories,
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts),
                HomeKey(),
            )
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { key, onNavigate -> HomeRoute(onNavigate = onNavigate, key = key, viewModel = home) },
                    recordHistoryViewModel = { key -> remember(key) { recordHistoryViewModel(key.exerciseId) } },
                    trainingViewModel = { key ->
                        remember(key) {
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
                        }
                    },
                    settings = { onNavigate, onBack ->
                        SettingsRoute(
                            onNavigate = onNavigate,
                            onBack = onBack,
                            viewModel =
                                remember {
                                    SettingsFixture(settings = settings).viewModel()
                                },
                        )
                    },
                )
            }
        }
    }

    private fun tick(exerciseSet: Int) =
        composeRule.onNodeWithContentDescription("Mark set $exerciseSet complete").performClick()

    @Test
    fun `turn the setting on, tick sets, see progress, answer the question and finish the other exercise`() {
        logSets(bench, firstWeight = 50.0)
        logSets(squat, firstWeight = 100.0)
        setContent()

        // Off by default: no progress on the home screen and no checkboxes on the training screen.
        composeRule.onNodeWithText("0/3").assertDoesNotExist()
        composeRule.onNodeWithText("Bench Press").performClick()
        composeRule.onNodeWithContentDescription("Mark set 1 complete").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Back").performClick()

        // Settings: turn both switches on ("Auto-select next set" is only enabled once the first is on).
        composeRule.openFromDrawer("Settings")
        composeRule.onNodeWithText("Auto-select next set").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("Mark sets complete").performScrollTo().performClick()
        composeRule.onNodeWithText("Auto-select next set").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onAllNodesWithText("0/3").assertCountEquals(2)

        // Tick the first set: it is stored, the next set is selected, the home screen would show 1/3.
        composeRule.onNodeWithText("Bench Press").performClick()
        tick(1)
        composeRule.onNodeWithContentDescription("2, 60 kg, 5 reps").assertIsSelected()
        composeRule.onNodeWithContentDescription("1, 50 kg, 5 reps").assertIsNotSelected()

        // The exercise list shows the progress of both exercises and marks the current one.
        composeRule.openExerciseList()
        composeRule.onNodeWithText("Exercises of the day").assertIsDisplayed()
        composeRule.onNodeWithText("1/3").assertIsDisplayed()
        composeRule.onNodeWithText("0/3").assertIsDisplayed()
        // Tapping the current exercise only closes the list.
        composeRule.onNode(hasText("Bench Press") and isSelected()).performClick()
        composeRule.onNodeWithText("Exercises of the day").assertDoesNotExist()

        tick(2)
        composeRule.onNodeWithContentDescription("Mark set 2 complete").assertIsOn()
        tick(3)
        composeRule.onNodeWithContentDescription("Mark set 3 complete").assertIsOn()

        // The last tick asks whether to go on; "Go" lands on the other exercise on the same day.
        composeRule.onNodeWithText("Next exercise?").assertIsDisplayed()
        composeRule.onNodeWithText("Go").performClick()
        composeRule.onNodeWithText("Next exercise?").assertDoesNotExist()
        composeRule.onAllNodesWithText("Squat").assertCountEquals(1)
        composeRule.onNodeWithContentDescription("1, 100 kg, 5 reps").assertIsDisplayed()

        // Finishing the other exercise asks nothing: no exercise has sets left.
        tick(1)
        tick(2)
        tick(3)
        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Mark set 3 complete").assertIsOn()

        // "Go" replaced the first exercise's screen (LOG-11), so one Back leads to the home screen.
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onAllNodesWithText("3/3").assertCountEquals(2)
    }

    @Test
    fun `stay closes the question, and the ticks come back after turning the setting off and on`() {
        logSets(bench, firstWeight = 50.0)
        logSets(squat, firstWeight = 100.0)
        runBlocking {
            settings.setMarkSetsComplete(true)
        }
        setContent()

        composeRule.onNodeWithText("Bench Press").performClick()
        tick(1)
        tick(2)
        tick(3)
        composeRule.onNodeWithText("Next exercise?").assertIsDisplayed()
        composeRule.onNodeWithText("Stay").performClick()
        composeRule.onNodeWithText("Next exercise?").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Mark set 3 complete").assertIsOn()

        // Off: no checkboxes and no progress; on again: the same ticks.
        runBlocking { settings.setMarkSetsComplete(false) }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Mark set 1 complete").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("3/3").assertDoesNotExist()
        runBlocking { settings.setMarkSetsComplete(true) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("3/3").assertIsDisplayed()
        composeRule.onNodeWithText("0/3").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").performClick()
        for (set in 1..3) composeRule.onNodeWithContentDescription("Mark set $set complete").assertIsOn()
    }

    @Test
    fun `the exercise list switches to another exercise of the day and unticking works`() {
        logSets(bench, firstWeight = 50.0)
        logSets(squat, firstWeight = 100.0)
        runBlocking { settings.setMarkSetsComplete(true) }
        setContent()

        composeRule.onNodeWithText("Bench Press").performClick()
        // The checkbox is a comfortable target (48 dp each way) next to the comment icon.
        val bounds =
            composeRule
                .onNodeWithContentDescription("Mark set 1 complete")
                .fetchSemanticsNode()
                .touchBoundsInRoot
        val minimum = with(composeRule.density) { 48.dp.toPx() }
        assertTrue(
            "checkbox is ${bounds.width} x ${bounds.height} px",
            bounds.width >= minimum && bounds.height >= minimum,
        )
        tick(1)
        composeRule.onNodeWithContentDescription("Mark set 1 complete").assertIsOn()
        tick(1)
        composeRule.onNodeWithContentDescription("Mark set 1 complete").assertIsOff()

        composeRule.openExerciseList()
        composeRule.onNodeWithText("Squat").performClick()

        composeRule.onNodeWithContentDescription("1, 100 kg, 5 reps").assertIsDisplayed()
        // The switch replaced the bench press's screen (LOG-11): one Back leads home, where the untick is kept.
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").performClick()
        composeRule.onNodeWithContentDescription("Mark set 1 complete").assertIsOff()
    }

    @Test
    fun `the open question and the open exercise list survive the screen being recreated`() {
        logSets(bench, firstWeight = 50.0)
        logSets(squat, firstWeight = 100.0)
        runBlocking { settings.setMarkSetsComplete(true) }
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
        composeRule.openExerciseList()
        composeRule.onNodeWithText("Exercises of the day").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Exercises of the day").assertIsDisplayed()
        composeRule.onNode(hasText("Bench Press") and isSelected()).performClick()

        tick(1)
        tick(2)
        tick(3)
        composeRule.onNodeWithText("Next exercise?").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Next exercise?").assertIsDisplayed()
        composeRule.onNodeWithText("Stay").performClick()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Next exercise?").assertDoesNotExist()
    }
}
