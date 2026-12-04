package io.github.tobinstultiens.setsmith.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureStatistics
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.CompleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.training.HistoryViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.restTimerTools
import io.github.tobinstultiens.setsmith.feature.progress.records.RecordsRoute
import io.github.tobinstultiens.setsmith.feature.progress.records.RecordsViewModel
import io.github.tobinstultiens.setsmith.feature.progress.statistics.StatisticsRoute
import io.github.tobinstultiens.setsmith.feature.progress.statistics.StatisticsViewModel
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The main flow of PRG-04 across screens: open the training screen of an exercise of the fixture dataset, open
 * its statistics from the menu, read the values of a period, change the period, tap a max to see the set behind
 * it, pick a custom range and see the empty state of a period without sets.
 */
@Config(qualifiers = "w400dp-h1200dp")
@RunWith(RobolectricTestRunner::class)
class StatisticsFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository(FixtureDataset.sets)
    private val exercises = FakeExerciseRepository(FixtureDataset.exercises, sharedWorkouts = workouts)
    private val clock = fixedClock("2026-09-01T12:00:00Z")

    @Composable
    private fun Training(
        key: TrainingKey,
        onBack: () -> Unit,
        onNavigate: (NavKey) -> Unit,
    ) {
        TrainingRoute(
            key = key,
            recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
            onBack = onBack,
            onNavigate = onNavigate,
            viewModel =
                remember {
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
                        completeSet = CompleteSetUseCase(workouts, FakeSetAutomation()),
                        restTimerTools = restTimerTools(),
                    )
                },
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
        )
    }

    private fun setContent(exerciseId: Long = FixtureDataset.benchPress.id) {
        val trainingKey = TrainingKey(exerciseId, FixtureStatistics.ANCHOR.toString())
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate ->
                        Button(onClick = { onNavigate(trainingKey) }) { Text("Open exercise") }
                    },
                    training = { key, onBack, onNavigate -> Training(key, onBack, onNavigate) },
                    records = { key, onGoToDay, onNavigate, onBack ->
                        RecordsRoute(
                            key = key,
                            onGoToDay = onGoToDay,
                            onNavigate = onNavigate,
                            onBack = onBack,
                            recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                            viewModel = remember { RecordsViewModel(key, SavedStateHandle(), settings, exercises) },
                        )
                    },
                    statistics = { key, onGoToDay, onBack ->
                        StatisticsRoute(
                            key = key,
                            onGoToDay = onGoToDay,
                            onBack = onBack,
                            viewModel =
                                remember {
                                    StatisticsViewModel(
                                        key,
                                        SavedStateHandle(),
                                        settings,
                                        exercises,
                                        clock,
                                    )
                                },
                        )
                    },
                )
            }
        }
        composeRule.onNodeWithText("Open exercise").performClick()
    }

    // The six periods are in a scrolling row, which is scrolled to the chosen one; a tab may be out of sight.
    private fun openPeriod(title: String) {
        composeRule.onNodeWithText(title).performScrollTo().performClick()
    }

    private fun openStatistics(title: String) {
        composeRule.onNodeWithContentDescription("Records").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Statistics").performClick()
        composeRule.onNodeWithText(title).assertIsDisplayed()
    }

    @Test
    fun `read the values of a weight exercise, change the period, open the set behind a max and pick a custom range`() {
        setContent()
        openStatistics("Statistics: Bench press")

        // All time is the first period: 24 sets in 16 workouts, volume 10675 kg, best estimate 70 x 16 (no rep cap).
        composeRule.onNodeWithText("All dates").assertIsDisplayed()
        composeRule.onNodeWithText("10675 kg").assertIsDisplayed()
        composeRule.onNodeWithText("204").assertIsDisplayed()
        composeRule.onNodeWithText("107.33 kg").assertIsDisplayed()

        // The week of Tuesday 1 September from Monday: 31 August to 6 September, the two sets of 31 August.
        openPeriod("Week")
        composeRule.onNodeWithText("Aug 31, 2026 to Sep 6, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("650 kg").assertIsDisplayed()
        composeRule.onNodeWithText("73.13 kg").assertIsDisplayed()

        // Tapping the max weight shows the set behind it: set 31, the earlier of the two 65 kg x 5 sets.
        composeRule.onNodeWithText("Max weight").performClick()
        composeRule.onNodeWithText("Date: Aug 31, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Set: 65 kg × 5").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("Set: 65 kg × 5").assertDoesNotExist()

        // The month is September: 4 sets, volume 500 + 500 + 362.5 + 340 = 1702.5 kg.
        openPeriod("Month")
        composeRule.onNodeWithText("Sep 1, 2026 to Sep 30, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("1702.5 kg").assertIsDisplayed()

        // A custom range starts as today to today; picking the last day of September makes it 1 to 30 September.
        openPeriod("Custom")
        composeRule.onNodeWithText("No sets in this period.").assertIsDisplayed()
        composeRule.onNodeWithText("To").performClick()
        composeRule.onNodeWithText("Wednesday, September 30, 2026").performClick()
        composeRule.onNodeWithText("OK").performClick()
        composeRule.onNodeWithText("Sep 30, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("1702.5 kg").assertIsDisplayed()
    }

    @Test
    fun `a period without sets shows the empty state and not zeros`() {
        setContent()
        openStatistics("Statistics: Bench press")

        // The bench press has no set on Tuesday 1 September.
        openPeriod("This workout")

        composeRule.onNodeWithText("No sets in this period.").assertIsDisplayed()
        composeRule.onNodeWithText("Workouts").assertDoesNotExist()
        composeRule.onNodeWithText("Max weight").assertDoesNotExist()
    }

    @Test
    fun `a distance and time exercise shows speed and pace and its statistics menu has no records entry`() {
        setContent(FixtureDataset.run.id)
        composeRule.onNodeWithContentDescription("Records").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Statistics").performClick()

        // All time: the best speed is 1.6 km in 8:00 and the best pace 5:00 per km.
        composeRule.onNodeWithText("Statistics: Run").assertIsDisplayed()
        composeRule.onNodeWithText("12 km/h").assertIsDisplayed()
        composeRule.onNodeWithText("5:00 min/km").assertIsDisplayed()
        composeRule.onNodeWithText("Max speed").performClick()
        composeRule.onNodeWithText("Date: Aug 29, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Set: 1600 m · 8:00").assertIsDisplayed()
    }
}
