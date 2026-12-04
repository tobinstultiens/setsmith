package io.github.tobinstultiens.setsmith.feature.data.export

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.export.ExportDateRange
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCsvExportRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.settings.SettingsFixture
import io.github.tobinstultiens.setsmith.feature.settings.SettingsRoute
import io.github.tobinstultiens.setsmith.feature.settings.SettingsViewModel
import io.github.tobinstultiens.setsmith.navigation.PlaceholderScreen
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate

/**
 * The main flow from the home screen: Settings, Export to CSV, save the workouts through the system file picker,
 * see how many rows were exported, then share the body tracker file.
 */
@RunWith(RobolectricTestRunner::class)
class ExportScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val exports = FakeCsvExportRepository(rows = 12)

    private fun setContent(handle: SavedStateHandle = SavedStateHandle()) {
        val clock = fixedClock("2026-12-02T12:00:00Z")
        val home =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(clock),
                FakeSettingsRepository(),
                FakeWorkoutRepository(),
                FakeExerciseRepository(),
                FakeCategoryRepository(),
                replaceExerciseIn(),
                deleteExercisesIn(),
                workoutTransfersIn(),
            )
        val viewModel = ExportViewModel(handle, exports, CurrentDate(clock))
        val settingsViewModel = SettingsFixture().viewModel()
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                    settings = { onNavigate, onBack ->
                        SettingsRoute(onNavigate, onBack, settingsViewModel)
                    },
                    training = { _, onBack, _ -> PlaceholderScreen("Training", onBack) },
                    export = { onBack -> ExportRoute(onBack = onBack, viewModel = viewModel) },
                )
            }
        }
    }

    private fun answerPicker(uri: String): Intent {
        composeRule.waitForIdle()
        val activity = shadowOf(composeRule.activity)
        val started = activity.nextStartedActivityForResult
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, started.intent.action)
        activity.receiveResult(started.intent, Activity.RESULT_OK, Intent().setData(Uri.parse(uri)))
        composeRule.waitForIdle()
        return started.intent
    }

    @Test
    fun `save the workouts through the file picker, then share the body tracker file`() {
        setContent(SavedStateHandle(mapOf("export_start" to "2026-12-01")))
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Export to CSV").performScrollTo().performClick()

        composeRule.onNodeWithText("Date range").assertIsDisplayed()
        composeRule.onNodeWithText("Any day").assertIsDisplayed()

        composeRule.onNodeWithText("Save workouts to file").performClick()
        val create = answerPicker("content://docs/document/workouts")
        assertEquals("setsmith_workouts_2026-12-02.csv", create.getStringExtra(Intent.EXTRA_TITLE))
        assertEquals("text/csv", create.type)
        assertEquals(
            listOf(
                FakeCsvExportRepository.Call(
                    ExportKind.WORKOUTS,
                    ExportDateRange(LocalDate.of(2026, 12, 1), null),
                    "content://docs/document/workouts",
                ),
            ),
            exports.saved,
        )
        composeRule.onNodeWithText("Exported 12 rows.").performScrollTo().assertIsDisplayed()

        exports.rows = 0
        composeRule.onNodeWithText("Share body tracker").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("setsmith_body_2026-12-02.csv"), exports.shared.map { it.target })
        val share = shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, share.action)
        composeRule
            .onNodeWithText("Nothing in this range. The file has only the header row.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a range that ends before it starts disables the export`() {
        setContent(SavedStateHandle(mapOf("export_start" to "2026-12-05", "export_end" to "2026-12-01")))
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Export to CSV").performScrollTo().performClick()

        composeRule.onNodeWithText("The last day is before the first day", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Save workouts to file").assertIsNotEnabled()
    }
}
