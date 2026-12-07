package io.github.tobinstultiens.setsmith.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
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
import io.github.tobinstultiens.setsmith.feature.log.training.HistoryViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.restTimerTools
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The main flow of PRG-02 across screens: log a set that is a record, see the trophy and the notice, open the
 * Records tab from the training screen, read the actual view (with a faded record) and the estimated view, and
 * limit the date range. With the setting off there are no trophies and no notice.
 */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class RecordsFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench), sharedWorkouts = workouts)
    private val trainingKey = TrainingKey(bench.id, "2026-12-02")
    private val categories =
        FakeCategoryRepository(listOf(Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())))
    private val goals = FakeGoalRepository(exercises)
    private val clock = fixedClock("2026-12-02T12:00:00Z")

    private fun saveSetUseCase() = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation())

    private fun trainingViewModel(key: TrainingKey) =
        TrainingViewModel(
            key = key,
            savedState = SavedStateHandle(),
            settings = settings,
            workouts = workouts,
            exercises = exercises,
            getInitialValues = GetInitialSetValuesUseCase(workouts),
            saveSet = saveSetUseCase(),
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

    private fun historyViewModel(key: TrainingKey) =
        HistoryViewModel(
            key = key,
            savedState = SavedStateHandle(),
            settings = settings,
            history = FakeExerciseHistoryRepository(workouts),
            exercises = exercises,
            copySets = CopySetsUseCase(saveSetUseCase()),
        )

    private fun setContent(recordsState: Map<String, Any?> = emptyMap()) {
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate ->
                        Button(onClick = { onNavigate(trainingKey) }) { Text("Open bench") }
                    },
                    training = { key, onBack, onNavigate ->
                        TrainingRoute(
                            key = key,
                            recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                            onBack = onBack,
                            onNavigate = onNavigate,
                            viewModel = remember { trainingViewModel(key) },
                            historyViewModel = {
                                remember { historyViewModel(key) }
                            },
                        )
                    },
                    progress = { key, onGoToDay, onBack ->
                        ProgressUnderTest(
                            key,
                            onGoToDay,
                            onBack,
                            settings,
                            exercises,
                            categories,
                            goals,
                            clock,
                            recordsInitial = recordsState,
                        )
                    },
                )
            }
        }
        composeRule.onNodeWithText("Open bench").performClick()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
    }

    private fun saveSet(
        weight: String,
        extraReps: Int = 0,
    ) {
        composeRule.onNodeWithContentDescription("Weight (kg)").performTextReplacement(weight)
        repeat(extraReps) { composeRule.onNodeWithContentDescription("Increase Reps").performClick() }
        composeRule.onNodeWithText("Save").performClick()
    }

    private fun trophies() =
        composeRule.onAllNodesWithContentDescription("Personal record", substring = true, useUnmergedTree = true)

    @Test
    fun `log record sets, see the trophy and the notice, then read both records views and limit the dates`() {
        setContent()

        saveSet("80", extraReps = 5)
        composeRule.onNodeWithContentDescription("80 kg, 5 reps", substring = true).assertIsDisplayed()
        trophies().assertCountEquals(1)
        composeRule.onNodeWithText("New personal record").assertIsDisplayed()

        // The same weight at one more rep is a new record and fades the 5 rep record, which loses its trophy.
        composeRule.onNodeWithContentDescription("Increase Reps").performClick()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithContentDescription("80 kg, 6 reps", substring = true).assertIsDisplayed()
        trophies().assertCountEquals(1)

        composeRule.onNodeWithContentDescription("Records").performClick()

        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()
        composeRule.onNodeWithText("5 reps").assertIsDisplayed()
        composeRule.onNodeWithText("6 reps").assertIsDisplayed()
        // Only the 5 rep record is faded: the same weight was lifted at more reps.
        composeRule
            .onAllNodesWithContentDescription("Beaten by the same or more weight at more reps", substring = true)
            .assertCountEquals(1)
        composeRule.onNodeWithContentDescription("5 reps, 80 kg on", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("6 reps, 80 kg on", substring = true).assertIsDisplayed()

        composeRule.onNodeWithText("Estimated").performClick()
        // 80 kg x 6 is the best estimate: 80 / 0.861 = 92.92 kg, from which 1RM to 15RM are derived.
        composeRule.onNodeWithText("Best estimated 1RM from 80 kg × 6", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("1RM").assertIsDisplayed()
        composeRule.onNodeWithText("92.92 kg").assertIsDisplayed()
        // 9RM is Brzycki, 92.9152 x 0.7776 = 72.25; 10RM is Epley, 92.9152 / (1 + 10 / 30) = 69.69.
        composeRule.onNodeWithText("72.25 kg").assertIsDisplayed()
        composeRule.onNodeWithText("69.69 kg").assertIsDisplayed()

        // The dates that limit both views are chosen in a date picker dialog, opened from the bar's calendar action.
        composeRule.onNodeWithContentDescription("Date range: all time").performClick()
        composeRule.onNodeWithText("From").performClick()
        composeRule.onNodeWithText("OK").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("From").assertIsDisplayed()
    }

    @Test
    fun `a date range that holds no sets shows the empty message and clearing it shows the records again`() {
        val range = mapOf("recordsStart" to "2027-01-01")
        runBlocking {
            workouts.addSet(
                WorkoutSet(
                    exerciseId = bench.id,
                    date = LocalDate.of(2026, 12, 1),
                    weightKg = 100.0,
                    reps = 3,
                ),
            )
            workouts.rebuildRecords()(bench.id)
        }
        setContent(range)
        composeRule.onNodeWithContentDescription("Records").performClick()

        composeRule.onNodeWithText("No records yet. Log a set with weight and reps to start.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Date range: from Jan 1, 2027").performClick()
        composeRule.onNodeWithText("Clear dates").performClick()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithText("3 reps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Date range: all time").assertIsDisplayed()
    }

    @Test
    fun `with the setting off there are no trophies and no notice, and switching it on shows them at once`() {
        runBlocking { settings.setTrackPersonalRecords(false) }
        setContent()

        saveSet("80", extraReps = 5)

        composeRule.onNodeWithContentDescription("80 kg, 5 reps", substring = true).assertIsDisplayed()
        trophies().assertCountEquals(0)
        composeRule.onNodeWithText("New personal record").assertDoesNotExist()

        runBlocking { settings.setTrackPersonalRecords(true) }
        composeRule.waitForIdle()

        trophies().assertCountEquals(1)
        composeRule.onNodeWithText("New personal record").assertDoesNotExist()
    }
}
