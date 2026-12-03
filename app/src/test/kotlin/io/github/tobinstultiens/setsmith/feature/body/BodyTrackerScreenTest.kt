package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDateTime
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.navigation.MeasurementEntryKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementHistoryKey
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BodyTrackerScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()

    /** The body tracker's real entries, with ViewModels built from fakes instead of Hilt. */
    private val fakeViewModels =
        object : BodyTrackerViewModels {
            @Composable
            override fun tracker() = viewModel { BodyTrackerViewModel(repository, settings) }

            @Composable
            override fun history(key: MeasurementHistoryKey) =
                viewModel { MeasurementHistoryViewModel(key.measurementId, repository, settings) }

            @Composable
            override fun entryEditor(key: MeasurementEntryKey) =
                viewModel {
                    EntryEditorViewModel(
                        key,
                        repository,
                        settings,
                        createSavedStateHandle(),
                        CurrentDateTime(fixedClock("2026-12-02T07:30:00Z")),
                    )
                }

            @Composable
            override fun manage() = viewModel { ManageMeasurementsViewModel(repository, settings) }
        }

    /** The app's navigation, starting on the home screen; the body tracker is opened from its menu. */
    private fun openTrackerFromHomeMenu() {
        val home =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T07:30:00Z")),
                settings,
                FakeWorkoutRepository(),
                FakeExerciseRepository(),
                FakeCategoryRepository(),
                replaceExerciseIn(),
                deleteExercisesIn(),
                workoutTransfersIn(),
            )
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                    bodyTracker = fakeViewModels,
                )
            }
        }
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Body tracker").performClick()
        composeRule.onNodeWithText("Body tracker").assertIsDisplayed()
    }

    @Test
    fun `adding an entry shows it as the latest value and in the history`() {
        openTrackerFromHomeMenu()
        composeRule.onNodeWithText("Body Weight").assertIsDisplayed()
        composeRule.onNodeWithText("Body Fat").assertIsDisplayed()
        composeRule.onNodeWithText("Neck").assertDoesNotExist()

        composeRule.onNodeWithText("Body Weight").performClick()
        composeRule.onNodeWithText("No entries yet.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add entry").performClick()

        composeRule.onNodeWithText("New entry").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Value").performTextReplacement("81.5")
        composeRule.onNode(hasSetTextAction() and hasText("Comment")).performTextInput("morning weigh-in")
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithText("81.5 kg").assertIsDisplayed()
        composeRule.onNodeWithText("morning weigh-in").assertIsDisplayed()
        composeRule.onNodeWithText("No entries yet.").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("81.5 kg").assertIsDisplayed()
        val stored = runBlocking { repository.observeEntries(1).first().single() }
        assertEquals(81.5, stored.value, 0.0)
        assertEquals("morning weigh-in", stored.comment)
    }

    @Test
    fun `reset asks for confirmation and then deletes the entries`() {
        openTrackerFromHomeMenu()
        composeRule.onNodeWithText("Body Weight").performClick()
        composeRule.onNodeWithContentDescription("Add entry").performClick()
        composeRule.onNodeWithContentDescription("Value").performTextReplacement("80")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("80 kg").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Reset").performClick()
        composeRule.onNodeWithText("Reset Body Weight?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("80 kg").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Reset").performClick()
        composeRule.onNodeWithText("Reset").performClick()

        composeRule.onNodeWithText("No entries yet.").assertIsDisplayed()
    }

    @Test
    fun `a measurement enabled under manage measurements appears in the tracker`() {
        openTrackerFromHomeMenu()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Manage measurements").performClick()

        composeRule.onNodeWithContentDescription("Show Neck in the body tracker").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Neck").assertIsDisplayed()
    }
}
