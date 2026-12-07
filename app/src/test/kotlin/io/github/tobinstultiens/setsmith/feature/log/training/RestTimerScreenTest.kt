package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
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
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.FakeNotificationPermissionPrompt
import io.github.tobinstultiens.setsmith.shared.LocalClock
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant

/**
 * The rest timer's main flow on the training screen (TLS-01): the hourglass opens the panel, a duration is typed,
 * Start shows the time left in the top bar, which counts down, Pause and Resume, and Reset brings the hourglass back.
 */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class RestTimerScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts = FakeWorkoutRepository()
    private val clock = MutableClock(Instant.parse("2026-12-02T18:00:00Z"))
    private val timer = FakeRestTimerStateRepository()
    private val settings = FakeSettingsRepository()

    private fun setContent() {
        val exercises = FakeExerciseRepository(listOf(bench))
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(bench.id, "2026-12-02"),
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
                restTimerTools = restTimerTools(timer, clock, FakeNotificationPermissionPrompt(granted = true)),
                addDrop = AddDropUseCase(workouts, settings, FakeSetAutomation()),
                markDone = MarkPlannedSetDoneUseCase(workouts, settings, FakeSetAutomation()),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
                history = FakeExerciseHistoryRepository(workouts),
            )
        composeRule.setContent {
            CompositionLocalProvider(LocalClock provides clock) {
                SetsmithTheme {
                    TrainingRoute(
                        key = TrainingKey(bench.id, "2026-12-02"),
                        recordHistoryViewModel = { remember { recordHistoryViewModel(1) } },
                        onBack = {},
                        onNavigate = {},
                        viewModel = viewModel,
                        historyViewModel = { error("History is not opened") },
                        graphViewModel = { error("Graph is not opened") },
                    )
                }
            }
        }
    }

    @Test
    fun `start, watch it count down in the top bar, pause, resume and reset`() {
        setContent()
        composeRule.onNodeWithContentDescription("Rest timer").performClick()

        // The panel: idle, with the default duration of 1:30.
        composeRule.onNodeWithText("Ready").assertIsDisplayed()
        composeRule.onNodeWithText("1:30").assertIsDisplayed()
        composeRule.onNodeWithText("Start automatically").assertIsDisplayed()

        // A duration of 0:00 cannot be started.
        composeRule.onNodeWithContentDescription("Minutes").performTextReplacement("0")
        composeRule.onNodeWithContentDescription("Seconds").performTextReplacement("0")
        composeRule.onNodeWithText("At least 0:01.").assertIsDisplayed()
        composeRule.onNodeWithText("Start").assertIsNotEnabled()

        composeRule.onNodeWithContentDescription("Seconds").performTextReplacement("45")
        composeRule.onNodeWithText("Start").performClick()
        composeRule.waitForIdle()
        assertEquals(RestTimerState.Running(clock.instant().plusSeconds(45), 45), timer.current)
        composeRule.onNodeWithText("Running").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Rest timer, 0:45 left").assertIsDisplayed()

        // Ten seconds later both the top bar and the panel show 0:35.
        clock.advance(Duration.ofSeconds(10))
        composeRule.mainClock.advanceTimeBy(10_000)
        composeRule.onNodeWithContentDescription("Rest timer, 0:35 left").assertIsDisplayed()

        composeRule.onNodeWithText("Pause").performClick()
        composeRule.waitForIdle()
        assertEquals(RestTimerState.Paused(35_000, 45), timer.current)
        composeRule.onNodeWithText("Paused").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Rest timer paused, 0:35 left").assertIsDisplayed()

        composeRule.onNodeWithText("Resume").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Running").assertIsDisplayed()

        composeRule.onNodeWithText("Reset").performClick()
        composeRule.waitForIdle()
        assertEquals(RestTimerState.Idle, timer.current)
        composeRule.onNodeWithText("Ready").assertIsDisplayed()
        composeRule.onNodeWithText("Start").assertIsDisplayed()
    }
}
