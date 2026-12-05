package io.github.tobinstultiens.setsmith.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.settings.SettingsActions
import io.github.tobinstultiens.setsmith.feature.settings.SettingsScreen
import io.github.tobinstultiens.setsmith.feature.settings.SettingsUiState
import io.github.tobinstultiens.setsmith.feature.update.UpdateNotice
import io.github.tobinstultiens.setsmith.feature.update.UpdateTestRig
import io.github.tobinstultiens.setsmith.feature.update.UpdatesSection
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Where the update shows (UPD-01): the notice of a ready update on Home under the date bar, and nowhere else (not on
 * the screen opened from Home, where a workout is logged); the section at the end of Settings.
 */
@RunWith(RobolectricTestRunner::class)
class UpdateFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository()

    private fun setHome(rig: UpdateTestRig) {
        val homeViewModel =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                FakeSettingsRepository(),
                workouts,
                exercises,
                FakeCategoryRepository(),
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts),
            )
        val updateViewModel = rig.viewModel()
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate ->
                        HomeRoute(
                            onNavigate = onNavigate,
                            viewModel = homeViewModel,
                            updateNotice = { UpdateNotice(viewModel = updateViewModel) },
                        )
                    },
                    picker = { _, _, onBack, _ -> PlaceholderScreen("Exercise picker", onBack) },
                )
            }
        }
    }

    @Test
    fun `a ready update shows on Home under the date bar and not on the screen opened from it`() {
        val rig = UpdateTestRig(readyAtStart = true).start()
        setHome(rig)
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Version 1.1.0 is ready").assertIsDisplayed()
        // The day is still there under it, and usable.
        composeRule.onNodeWithText("Start new workout").performClick()
        composeRule.onNodeWithText("Exercise picker").assertIsDisplayed()
        composeRule.onNodeWithText("Version 1.1.0 is ready").assertDoesNotExist()
    }

    @Test
    fun `Later keeps the notice away on Home for the rest of the run`() {
        val rig = UpdateTestRig(readyAtStart = true).start()
        setHome(rig)
        composeRule.onNodeWithText("Later").performClick()
        composeRule.onNodeWithText("Version 1.1.0 is ready").assertDoesNotExist()
        composeRule.onNodeWithText("Start new workout").performClick()
        composeRule.onNodeWithText("Exercise picker").assertIsDisplayed()
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Version 1.1.0 is ready").assertDoesNotExist()
    }

    @Test
    fun `no notice without a ready update`() {
        val rig = UpdateTestRig().start()
        setHome(rig)
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Install").assertDoesNotExist()
    }

    @Test
    fun `Settings shows the section Updates after the others`() {
        val rig = UpdateTestRig(readyAtStart = true).start()
        val viewModel = rig.viewModel()
        composeRule.setContent {
            SetsmithTheme {
                SettingsScreen(
                    state = SettingsUiState(),
                    actions = SettingsActions(),
                    onBack = {},
                    updatesSection = { UpdatesSection(viewModel) },
                )
            }
        }
        composeRule.onNodeWithText("Updates").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Version 1.1.0 is downloaded, checked and ready to install.").performScrollTo()
        composeRule.onNodeWithText("Install").performScrollTo().assertIsDisplayed()
    }
}
