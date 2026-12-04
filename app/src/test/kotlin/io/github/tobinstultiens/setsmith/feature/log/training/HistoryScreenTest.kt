package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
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
import io.github.tobinstultiens.setsmith.core.domain.usecase.CompleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

// A tall screen so the lists are composed without scrolling.
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class HistoryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)
    private val earlier = LocalDate.of(2026, 11, 28)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val running = Exercise(id = 2, name = "Running", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val pounds = bench.copy(id = 3, name = "Pounds Press", weightUnit = ExerciseWeightUnit.POUNDS)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, running, pounds))
    private val navigated = mutableListOf<Any>()

    private fun setContent(exercise: Exercise = bench) {
        val key = TrainingKey(exercise.id, today.toString())
        val viewModel =
            TrainingViewModel(
                key = key,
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
                completeSet = CompleteSetUseCase(workouts, FakeSetAutomation()),
                restTimerTools = restTimerTools(),
            )
        composeRule.setContent {
            SetsmithTheme {
                TrainingRoute(
                    key = key,
                    recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                    onBack = {},
                    onNavigate = { navigated += it },
                    viewModel = viewModel,
                    historyViewModel = {
                        remember {
                            HistoryViewModel(
                                key = key,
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
                )
            }
        }
    }

    private fun logBench() =
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = 1, date = earlier, weightKg = 80.0, reps = 8))
            workouts.addSet(
                WorkoutSet(exerciseId = 1, date = earlier, weightKg = 82.5, reps = 6, comment = "Felt easy"),
            )
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today.minusDays(30), weightKg = 60.0, reps = 10))
        }

    @Test
    fun `main flow - days with sets and a comment, totals, details, then copy two sets to the open day`() {
        logBench()
        setContent()

        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("Nov 28, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Nov 2, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("80 kg × 8").assertIsDisplayed()
        composeRule.onNodeWithText("82.5 kg × 6").assertIsDisplayed()
        composeRule.onNodeWithText("Felt easy").assertIsDisplayed()

        // The date opens the totals: 80 x 8 + 82.5 x 6 = 1135.
        composeRule.onNodeWithText("Nov 28, 2026").performClick()
        composeRule.onNodeWithText("Volume: 1135 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Reps: 14").assertIsDisplayed()
        composeRule.onNodeWithText("Sets: 2").assertIsDisplayed()
        composeRule.onNodeWithText("Nov 28, 2026").performClick()
        composeRule.onNodeWithText("Volume: 1135 kg").assertDoesNotExist()

        // A set opens its details: 82.5 x 6 = 495.
        composeRule.onNodeWithText("82.5 kg × 6").performClick()
        composeRule.onNodeWithText("Volume: 495 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Weight: 82.5 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Edit set").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("Volume: 495 kg").assertDoesNotExist()

        // Select two sets and copy them.
        composeRule.onNodeWithText("Select sets").performClick()
        composeRule.onNodeWithText("Copy 0 sets to Dec 2, 2026").assertIsNotEnabled()
        composeRule.onNodeWithText("80 kg × 8").performClick()
        composeRule.onNodeWithText("82.5 kg × 6").performClick()
        composeRule.onNodeWithText("Copy 2 sets to Dec 2, 2026").assertIsEnabled().performClick()

        // The Track tab shows the copies, without the comment.
        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithText("Felt easy").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("80 kg, 8 reps", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("82.5 kg, 6 reps", substring = true).assertIsDisplayed()
        val copies = runBlocking { workouts.observeSetsOn(today, bench.id).first() }
        assertEquals(listOf(80.0, 82.5), copies.map { it.weightKg })
        assertEquals(listOf("", ""), copies.map { it.comment })
    }

    @Test
    fun `a set of the open day is edited in the Track tab`() {
        runBlocking { workouts.addSet(WorkoutSet(exerciseId = 1, date = today, weightKg = 90.0, reps = 3)) }
        setContent()

        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("90 kg × 3").performClick()
        composeRule.onNodeWithText("Edit set").performClick()

        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()
        assertEquals(emptyList<Any>(), navigated)
    }

    @Test
    fun `a set of another day opens that day's training screen with the set selected`() {
        logBench()
        setContent()

        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("82.5 kg × 6").performClick()
        composeRule.onNodeWithText("Edit set").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<Any>(TrainingKey(1, earlier.toString(), selectedSetId = 2)), navigated)
    }

    @Test
    fun `a run shows speed and pace in its details and distance and time in its totals`() {
        runBlocking {
            workouts.addSet(
                WorkoutSet(
                    exerciseId = 2,
                    date = earlier,
                    distanceMetres = 5_000.0,
                    durationSeconds = 1_500,
                    distanceUnit = DistanceUnit.KILOMETRES,
                ),
            )
        }
        setContent(running)

        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("Nov 28, 2026").performClick()
        composeRule.onNodeWithText("Distance: 5 km").assertIsDisplayed()
        composeRule.onNodeWithText("Duration: 25:00").assertIsDisplayed()

        composeRule.onNodeWithText("5 km · 25:00").performClick()
        composeRule.onNodeWithText("Speed: 12 km/h").assertIsDisplayed()
        composeRule.onNodeWithText("Pace: 5:00 min/km").assertIsDisplayed()
    }

    @Test
    fun `an exercise without history shows the empty state`() {
        setContent()

        composeRule.onNodeWithText("History").performClick()

        composeRule.onNodeWithText("No history yet").assertIsDisplayed()
        composeRule.onNodeWithText("Sets you log for this exercise show up here.").assertIsDisplayed()
        composeRule.onNodeWithText("Select sets").assertDoesNotExist()
    }

    @Test
    fun `an exercise set to pounds in a metric app shows rows, totals and details in pounds`() {
        runBlocking { workouts.addSet(WorkoutSet(exerciseId = 3, date = earlier, weightKg = 80.0, reps = 8)) }
        setContent(pounds)

        composeRule.onNodeWithText("History").performClick()
        // 80 kg = 176.37 lb; volume 640 kg = 1410.96 lb.
        composeRule.onNodeWithText("176.37 lb × 8").assertIsDisplayed()
        composeRule.onNodeWithText("Nov 28, 2026").performClick()
        composeRule.onNodeWithText("Volume: 1410.96 lb").assertIsDisplayed()
        composeRule.onNodeWithText("176.37 lb × 8").performClick()
        composeRule.onNodeWithText("Weight: 176.37 lb").assertIsDisplayed()
    }

    @Test
    fun `the selection and the open totals survive the screen being recreated`() {
        logBench()
        val key = TrainingKey(bench.id, today.toString())
        val trainingState = SavedStateHandle()
        val historyState = SavedStateHandle()
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            SetsmithTheme {
                // New ViewModels on the same saved state, like the activity coming back after rotation.
                val viewModel =
                    remember {
                        TrainingViewModel(
                            key = key,
                            savedState = trainingState,
                            settings = FakeSettingsRepository(),
                            workouts = workouts,
                            exercises = exercises,
                            getInitialValues = GetInitialSetValuesUseCase(workouts),
                            saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                            updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                            deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                            reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
                            supersets = FakeSupersetRepository(workouts),
                            completeSet = CompleteSetUseCase(workouts, FakeSetAutomation()),
                            restTimerTools = restTimerTools(),
                        )
                    }
                TrainingRoute(
                    key = key,
                    recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                    onBack = {},
                    onNavigate = {},
                    viewModel = viewModel,
                    historyViewModel = {
                        remember {
                            HistoryViewModel(
                                key = key,
                                savedState = historyState,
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
                )
            }
        }
        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("Nov 28, 2026").performClick()
        composeRule.onNodeWithText("Select sets").performClick()
        composeRule.onNodeWithText("80 kg × 8").performClick()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Volume: 1135 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Copy 1 set to Dec 2, 2026").assertIsEnabled()
    }
}
