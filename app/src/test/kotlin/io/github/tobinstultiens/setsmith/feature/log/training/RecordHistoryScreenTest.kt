package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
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
import io.github.tobinstultiens.setsmith.navigation.HomeKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The record trophy on the training screen: tapping it opens the record history of the set's rep count, in the Track
 * list and in the History tab, while tapping the rest of the row does what it always did.
 */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class RecordHistoryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val running = Exercise(id = 2, name = "Running", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, running), sharedWorkouts = workouts)
    private val settings = FakeSettingsRepository()
    private val navigated = mutableListOf<Any>()
    private lateinit var training: TrainingViewModel

    private fun set(
        exercise: Exercise,
        date: LocalDate,
        weightKg: Double = 0.0,
        reps: Int = 0,
        distanceMetres: Double = 0.0,
        seconds: Long = 0,
    ) = WorkoutSet(
        exerciseId = exercise.id,
        date = date,
        weightKg = weightKg,
        reps = reps,
        distanceMetres = distanceMetres,
        durationSeconds = seconds,
    )

    // 5 reps: 60 (Nov 2) and 70 (Nov 20) were records, 70 again on Nov 28 only tied, 80 today is the record now.
    // 75 x 3 today is a record that 80 x 5 fades, so it has no trophy.
    private fun logSets() =
        runBlocking {
            workouts.addSet(set(bench, LocalDate.of(2026, 11, 2), 60.0, 5))
            workouts.addSet(set(bench, LocalDate.of(2026, 11, 20), 70.0, 5))
            workouts.addSet(set(bench, LocalDate.of(2026, 11, 28), 70.0, 5))
            workouts.addSet(set(bench, today, 80.0, 5))
            workouts.addSet(set(bench, today, 75.0, 3))
            workouts.addSet(set(running, today, distanceMetres = 5000.0, seconds = 1800))
            workouts.rebuildRecords()(bench.id)
            workouts.rebuildRecords()(running.id)
        }

    private fun setContent(exercise: Exercise = bench) {
        logSets()
        val key = TrainingKey(exercise.id, today.toString())
        training =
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
        composeRule.setContent {
            SetsmithTheme {
                TrainingRoute(
                    key = key,
                    onBack = {},
                    onNavigate = { navigated += it },
                    viewModel = training,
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
                                        SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                                    ),
                            )
                        }
                    },
                    recordHistoryViewModel = {
                        remember {
                            recordHistoryViewModel(
                                key.exerciseId,
                                exercises,
                                settings,
                            )
                        }
                    },
                )
            }
        }
    }

    private fun assertHistoryShown() {
        composeRule.onNodeWithText("Record history: 5 reps").assertIsDisplayed()
        composeRule.onNodeWithText("80 kg on Dec 2, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("70 kg on Nov 20, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("60 kg on Nov 2, 2026").assertIsDisplayed()
        // The tie of Nov 28 was no new record.
        composeRule.onNodeWithText("70 kg on Nov 28, 2026").assertDoesNotExist()
    }

    @Test
    fun `the trophy in the Track list opens the record history of its rep count, newest first`() {
        setContent()

        composeRule.onNodeWithContentDescription("Record history for 5 reps").performClick()

        assertHistoryShown()
        // Only the trophy of the 5-rep record is a button: the faded 3-rep record has no trophy at all.
        composeRule.onNodeWithContentDescription("Record history for 3 reps").assertDoesNotExist()
        // Nothing was selected by the tap.
        assertNull(training.uiState.value.selectedSetId)
    }

    @Test
    fun `tapping the rest of a set row still selects the set and opens no history`() {
        setContent()

        composeRule.onNodeWithContentDescription("80 kg, 5 reps", substring = true).performClick()

        assertEquals(
            training.uiState.value.sets
                .first()
                .set.id,
            training.uiState.value.selectedSetId,
        )
        composeRule.onNodeWithText("Record history: 5 reps").assertDoesNotExist()
    }

    @Test
    fun `a row of the history opens that day on the home screen`() {
        setContent()
        composeRule.onNodeWithContentDescription("Record history for 5 reps").performClick()

        composeRule.onNodeWithContentDescription("Go to day Nov 20, 2026 on the home screen").performClick()

        assertEquals(listOf<Any>(HomeKey(date = "2026-11-20")), navigated)
    }

    @Test
    fun `Close closes the panel`() {
        setContent()
        composeRule.onNodeWithContentDescription("Record history for 5 reps").performClick()

        composeRule.onNodeWithText("Close").performClick()

        composeRule.onNodeWithText("Record history: 5 reps").assertDoesNotExist()
        assertEquals(emptyList<Any>(), navigated)
    }

    @Test
    fun `the trophy in the History tab opens the same history, the row opens the details`() {
        setContent()
        composeRule.onNodeWithText("History").performClick()

        composeRule.onNodeWithContentDescription("80 kg, 5 reps", substring = true).performClick()
        composeRule.onNodeWithText("Volume: 400 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Record history: 5 reps").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Record history for 5 reps").performClick()
        assertHistoryShown()
    }

    @Test
    fun `an exercise type without records has no record history button`() {
        setContent(running)

        composeRule.onNodeWithContentDescription("Record history for 0 reps").assertDoesNotExist()
    }
}
