package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureAnalysis
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetWorkoutDurationsUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset

/**
 * The main flow of the analysis screen (PRG-06) over the fixture dataset: the breakdown of a year per category and
 * exercise, the drill from the year into August and into its last week and back, the yearly comparison with a filter
 * and the workout duration graph with its average.
 */
@Config(qualifiers = "w400dp-h1200dp")
@RunWith(RobolectricTestRunner::class)
class AnalysisScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository(FixtureDataset.sets)
    private val times = FakeWorkoutTimeRepository(workouts)
    private val categories = FakeCategoryRepository(FixtureAnalysis.categories)
    private val exercises = FakeExerciseRepository(FixtureDataset.exercises, sharedWorkouts = workouts)
    private var left = 0

    private fun show(themeMode: ThemeMode = ThemeMode.LIGHT) {
        FixtureAnalysis.durations.forEach {
            val start = it.date.atTime(10, 0).toInstant(ZoneOffset.UTC)
            val end = start.plus(it.duration)
            times.put(WorkoutTime(it.date, TimePoint(start, ZoneOffset.UTC), TimePoint(end, ZoneOffset.UTC)))
        }
        composeRule.setContent {
            SetsmithTheme(themeMode) {
                AnalysisRoute(
                    onBack = { left++ },
                    viewModel =
                        remember {
                            AnalysisViewModel(
                                SavedStateHandle(),
                                settings,
                                categories,
                                exercises,
                                workouts,
                                workouts,
                                GetWorkoutDurationsUseCase(times),
                                fixedClock("2026-09-01T12:00:00Z"),
                            )
                        },
                )
            }
        }
    }

    private fun tag(tag: String) = composeRule.onNodeWithTag(tag)

    private fun scrollTo(childTag: String) =
        tag(childTag).also {
            tag(ANALYSIS_LIST_TAG).performScrollToNode(hasTestTag(childTag))
        }

    private fun systemBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun assertTotal(description: String) = tag(TOTAL_ROW_TAG).assertContentDescriptionEquals(description)

    @Test
    fun `the year breakdown per category and exercise, and the drill from the year into a month and a week and back`() {
        show()
        composeRule.onNodeWithText("September 2026").assertIsDisplayed()
        tag("analysis_row_1").assertContentDescriptionEquals(
            "Strength: 9 workouts (75%), 11 sets (64.7%), 74 reps (32.7%), volume 2,315 kg (100%)",
        )

        composeRule.onNodeWithText("Year").performClick()
        composeRule.onNodeWithText("2026").assertIsDisplayed()
        assertTotal("Total: 51 workouts, 76 sets, 778 reps, volume 14,485 kg")
        tag("analysis_row_1").assertContentDescriptionEquals(
            "Strength: 37 workouts (72.5%), 54 sets (71.1%), 366 reps (47%), volume 14,485 kg (100%)",
        )
        tag("analysis_row_2").assertContentDescriptionEquals(
            "Cardio: 20 workouts (39.2%), 22 sets (28.9%), 412 reps (53%), volume 0 kg (0%)",
        )

        // A category opens into its exercises, with the category's figures as the total.
        tag("analysis_row_1").performClick()
        composeRule.onNodeWithText("Exercises of Strength").assertIsDisplayed()
        tag("analysis_row_1").assertContentDescriptionEquals(
            "Bench press: 16 workouts (43.2%), 24 sets (44.4%), 204 reps (55.7%), volume 10,675 kg (73.7%)",
        )
        tag("analysis_row_2").assertContentDescriptionEquals(
            "Back squat: 6 workouts (16.2%), 8 sets (14.8%), 42 reps (11.5%), volume 3,810 kg (26.3%)",
        )
        composeRule.onNodeWithContentDescription("Back to the previous level").performClick()
        composeRule.onNodeWithText("Exercises of Strength").assertDoesNotExist()

        // The months of the year: August opens, and its last week.
        scrollTo("analysis_child_2026-08-01").performClick()
        composeRule.onNodeWithText("August 2026").assertIsDisplayed()
        assertTotal("Total: 17 workouts, 33 sets, 270 reps, volume 6,563 kg")
        scrollTo("analysis_child_2026-08-31").performClick()
        composeRule.onNodeWithText("Aug 31, 2026 to Sep 6, 2026").assertIsDisplayed()
        assertTotal("Total: 7 workouts, 14 sets, 212 reps, volume 1,262 kg")

        // Back goes up one level at a time, with the arrow and with the system's back; then it leaves.
        composeRule.onNodeWithContentDescription("Back to the previous level").performClick()
        composeRule.onNodeWithText("August 2026").assertIsDisplayed()
        systemBack()
        composeRule.onNodeWithText("2026").assertIsDisplayed()
        assertTotal("Total: 51 workouts, 76 sets, 778 reps, volume 14,485 kg")
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, left)
    }

    @Test
    fun `the arrows step through the periods and the next one stops at today`() {
        show()
        composeRule.onNodeWithContentDescription("Next period").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Previous period").performClick()
        composeRule.onNodeWithText("August 2026").assertIsDisplayed()
        assertTotal("Total: 17 workouts, 33 sets, 270 reps, volume 6,563 kg")
        composeRule.onNodeWithContentDescription("Previous period").performClick()
        composeRule.onNodeWithText("July 2026").assertIsDisplayed()
        composeRule.onNodeWithText("No sets in this period.").assertIsDisplayed()
    }

    @Test
    fun `volume is shown in pounds in an imperial app`() {
        runBlocking { settings.setUnitSystem(UnitSystem.IMPERIAL) }
        show(ThemeMode.DARK)
        composeRule.onNodeWithText("Year").performClick()
        // 14485.1764 kg is 31,934 lb.
        assertTotal("Total: 51 workouts, 76 sets, 778 reps, volume 31,934 lb")
    }

    @Test
    fun `the yearly comparison shows bars and a table, limited to a category and to an exercise`() {
        show()
        composeRule.onNodeWithText("Yearly").performClick()
        tag(YEARLY_CHART_TAG).assertIsDisplayed()
        tag(YEARLY_TABLE_TAG).assertIsDisplayed()

        composeRule.onNodeWithText("Cardio").performClick()
        composeRule.onNodeWithText("Jumping jacks").assertIsDisplayed()
        composeRule.onNodeWithText("Jumping jacks").performClick()
        tag(YEARLY_CHART_TAG).assertIsDisplayed()

        // Jumping jacks were only logged in 2026: with 2026 unticked, only 2025 is left and it has no sets.
        composeRule.onAllNodesWithText("2026").onFirst().performClick()
        composeRule.onNodeWithText("No sets in these years for this choice.").assertIsDisplayed()
    }

    @Test
    fun `the duration graph shows one point per workout time and the average as a number`() {
        show()
        composeRule.onNodeWithText("Duration").performClick()
        tag(DURATION_AVERAGE_TAG).assertTextEquals("Average: 1:06:00 over 5 workouts")
        tag(DURATION_CHART_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("1 month").performClick()
        tag(DURATION_AVERAGE_TAG).assertTextEquals("Average: 1:00:00 over 3 workouts")
        composeRule.onNodeWithText("3 months").performClick()
        composeRule.onNodeWithText("Custom").performClick()
        composeRule.onNodeWithText("From").assertIsDisplayed()
    }
}
