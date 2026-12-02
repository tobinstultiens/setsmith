package io.github.tobinstultiens.setsmith.feature.data

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.navigation.PlaceholderScreen
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * The main flow from the home screen: Settings, Backup and restore, back up through the system file picker,
 * then restore a file picked the same way, confirm that all data is replaced, and the app restarts.
 */
@RunWith(RobolectricTestRunner::class)
class BackupScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val backups = FakeBackupRepository()
    private var restarts = 0

    private fun setContent() {
        val home =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                FakeSettingsRepository(),
                FakeWorkoutRepository(),
                FakeExerciseRepository(),
                FakeCategoryRepository(),
            )
        val backupViewModel = BackupViewModel(backups, fixedClock("2026-12-02T12:00:00Z"))
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { HomeRoute(onNavigate = it, viewModel = home) },
                    training = { _, onBack -> PlaceholderScreen("Training", onBack) },
                    backup = { onBack ->
                        BackupRoute(onBack = onBack, viewModel = backupViewModel, restartApp = { restarts++ })
                    },
                )
            }
        }
    }

    private fun openBackupScreen() {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Backup and restore").performClick()
        composeRule.onNodeWithText("Back up to file").assertIsDisplayed()
    }

    /** The intent the screen sent to the system, answered by the picker with [uri]. */
    private fun answerPicker(
        expectedAction: String,
        uri: String,
    ): Intent {
        composeRule.waitForIdle()
        val activity = shadowOf(composeRule.activity)
        val started = activity.nextStartedActivityForResult
        assertEquals(expectedAction, started.intent.action)
        activity.receiveResult(started.intent, Activity.RESULT_OK, Intent().setData(Uri.parse(uri)))
        composeRule.waitForIdle()
        return started.intent
    }

    @Test
    fun `back up to a picked file, then restore a picked file after confirming that all data is replaced`() {
        setContent()
        openBackupScreen()

        composeRule.onNodeWithText("Back up to file").performClick()
        val create = answerPicker(Intent.ACTION_CREATE_DOCUMENT, "content://docs/document/backup")
        assertEquals("setsmith_backup_2026-12-02_1200.setsmith", create.getStringExtra(Intent.EXTRA_TITLE))
        assertEquals(listOf("content://docs/document/backup"), backups.writtenTo)
        composeRule.onNodeWithText("Backup saved.").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Restore from file").performClick()
        answerPicker(Intent.ACTION_OPEN_DOCUMENT, "content://docs/document/old-backup")
        assertEquals(listOf("content://docs/document/old-backup"), backups.preparedFrom)

        composeRule.onNodeWithText("Replace all data?").assertIsDisplayed()
        composeRule
            .onNodeWithText("All current workouts, exercises and settings on this phone are replaced", substring = true)
            .assertIsDisplayed()
        assertEquals(0, backups.commits)
        assertEquals(0, restarts)

        composeRule.onNodeWithText("Replace").performClick()
        composeRule.waitForIdle()

        assertEquals(1, backups.commits)
        assertEquals(1, restarts)
        composeRule.onNodeWithText("Restoring. The app restarts when it is done.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `cancelling the confirmation keeps the current data`() {
        setContent()
        openBackupScreen()

        composeRule.onNodeWithText("Restore from file").performClick()
        answerPicker(Intent.ACTION_OPEN_DOCUMENT, "content://docs/document/old-backup")
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Replace all data?").assertDoesNotExist()
        assertEquals(0, backups.commits)
        assertEquals(1, backups.discards)
        assertEquals(0, restarts)
    }

    @Test
    fun `a file that is not a backup is refused with a clear message`() {
        backups.preparation = RestorePreparation.Refused(RestoreRefusal.NOT_A_BACKUP)
        setContent()
        openBackupScreen()

        composeRule.onNodeWithText("Restore from file").performClick()
        answerPicker(Intent.ACTION_OPEN_DOCUMENT, "content://docs/document/photo.jpg")

        composeRule
            .onNodeWithText(
                "This file is not a Setsmith backup. Nothing was changed.",
            ).performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Replace all data?").assertDoesNotExist()
        assertEquals(0, backups.commits)
        assertEquals(0, restarts)
    }

    @Test
    fun `a backup from a newer app version is refused with a clear message`() {
        backups.preparation = RestorePreparation.Refused(RestoreRefusal.NEWER_SCHEMA)
        setContent()
        openBackupScreen()

        composeRule.onNodeWithText("Restore from file").performClick()
        answerPicker(Intent.ACTION_OPEN_DOCUMENT, "content://docs/document/newer")

        composeRule
            .onNodeWithText("made with a newer version of Setsmith", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals(0, backups.commits)
    }
}
