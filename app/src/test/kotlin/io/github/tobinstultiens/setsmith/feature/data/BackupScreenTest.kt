package io.github.tobinstultiens.setsmith.feature.data

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupAttempt
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupHealth
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome.PERMISSION_LOST
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome.WRITTEN
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeAutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupFolderRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ChooseBackupFolderUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.settings.SettingsFixture
import io.github.tobinstultiens.setsmith.feature.settings.SettingsRoute
import io.github.tobinstultiens.setsmith.feature.settings.SettingsViewModel
import io.github.tobinstultiens.setsmith.navigation.ExportKey
import io.github.tobinstultiens.setsmith.navigation.PlaceholderScreen
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.navigation.openFromDrawer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Instant

/**
 * The main flow from the home screen: Settings, Backup and restore, back up through the system file picker,
 * then restore a file picked the same way, confirm that all data is replaced, and the app restarts. And automatic
 * backup (DAT-02): choose a folder with the system folder picker, back up now, see the result and a lost folder.
 */
@RunWith(RobolectricTestRunner::class)
class BackupScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val backups = FakeBackupRepository()
    private val automatic = FakeAutomaticBackupStateRepository()
    private val folders = FakeBackupFolderRepository()
    private val scheduler = FakeAutomaticBackupScheduler()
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
                replaceExerciseIn(),
                deleteExercisesIn(),
                workoutTransfersIn(),
            )
        val backupViewModel =
            BackupViewModel(
                backups,
                fixedClock("2026-12-02T12:00:00Z"),
                automatic,
                folders,
                scheduler,
                ChooseBackupFolderUseCase(automatic, folders),
            )
        val settingsViewModel = SettingsFixture().viewModel()
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                    settings = { onNavigate, onBack ->
                        SettingsRoute(onNavigate, onBack, settingsViewModel)
                    },
                    training = { _, onBack, _ -> PlaceholderScreen("Training", onBack) },
                    export = { onBack -> PlaceholderScreen("Export screen", onBack) },
                    backup = { onBack, onNavigate ->
                        BackupRoute(onBack = onBack, onExportClick = {
                            onNavigate(ExportKey)
                        }, viewModel = backupViewModel, restartApp = { restarts++ })
                    },
                )
            }
        }
    }

    private fun openBackupScreen() {
        composeRule.openFromDrawer("Settings")
        composeRule.onNodeWithText("Backup and restore").performScrollTo().performClick()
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

        composeRule.onNodeWithText("Restore from file").performScrollTo().performClick()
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
    fun `an Export to CSV row after the restore row opens the export screen, and back returns`() {
        setContent()
        openBackupScreen()

        val restore = composeRule.onNodeWithText("Restore from file").performScrollTo().fetchSemanticsNode()
        composeRule.onNodeWithText("Export to CSV").performScrollTo().assertIsDisplayed()
        val export = composeRule.onNodeWithText("Export to CSV").fetchSemanticsNode()
        assertTrue("export row is after restore", export.positionInRoot.y > restore.positionInRoot.y)
        composeRule.onNodeWithText("Delete workout history").assertDoesNotExist()

        composeRule.onNodeWithText("Export to CSV").performClick()

        composeRule.onNodeWithText("Export screen").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Back up to file").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `cancelling the confirmation keeps the current data`() {
        setContent()
        openBackupScreen()

        composeRule.onNodeWithText("Restore from file").performScrollTo().performClick()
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

        composeRule.onNodeWithText("Restore from file").performScrollTo().performClick()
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

        composeRule.onNodeWithText("Restore from file").performScrollTo().performClick()
        answerPicker(Intent.ACTION_OPEN_DOCUMENT, "content://docs/document/newer")

        composeRule
            .onNodeWithText("made with a newer version of Setsmith", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals(0, backups.commits)
    }

    @Test
    fun `choose a backup folder, back up now, see the result, and see a lost permission as a problem`() {
        setContent()
        openBackupScreen()
        composeRule.onNodeWithText("Not set.", substring = true).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Backup folder").performScrollTo().performClick()
        val tree = "content://com.android.externalstorage.documents/tree/Backups"
        answerPicker(Intent.ACTION_OPEN_DOCUMENT_TREE, tree)
        // Notifications are asked for once a folder is chosen (Android 13 and later).
        assertEquals(
            listOf(Manifest.permission.POST_NOTIFICATIONS),
            shadowOf(composeRule.activity).lastRequestedPermission?.requestedPermissions?.toList(),
        )
        composeRule.onNodeWithText("Backups.", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No automatic backup yet.").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Back up now").performScrollTo().performClick()
        assertEquals(1, scheduler.runs)
        runBlocking {
            automatic.recordAttempt(tree, AutomaticBackupAttempt(Instant.parse("2026-12-02T11:00:00Z"), WRITTEN))
        }
        composeRule.onNodeWithText("Saved.", substring = true).performScrollTo().assertIsDisplayed()

        // The user takes the permission away; a backup finds out, or the screen does when it opens.
        folders.problem = FolderProblem.PERMISSION_LOST
        runBlocking {
            automatic.recordAttempt(
                tree,
                AutomaticBackupAttempt(Instant.parse("2026-12-02T12:00:00Z"), PERMISSION_LOST),
            )
        }
        composeRule
            .onNodeWithText("Setsmith may no longer write to the backup folder", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Last saved backup:", substring = true).performScrollTo().assertIsDisplayed()
    }

    /** A failed backup says it is tried again only while a run waits; after the last attempt it says what starts one. */
    @Test
    fun `a failed backup tells whether it is still tried again`() {
        val at = Instant.parse("2026-12-02T19:45:00Z")

        fun state(willRetry: Boolean) =
            BackupUiState(
                automatic =
                    AutomaticBackupUiState(
                        folderName = "Backups",
                        health = AutomaticBackupHealth.Failed(at, lastSuccessAt = null, willRetry = willRetry),
                    ),
            )
        var current by mutableStateOf(state(willRetry = true))
        composeRule.setContent {
            SetsmithTheme {
                BackupScreen(
                    state = current,
                    onBack = {},
                    onBackUpClick = {},
                    onShareClick = {},
                    onRestoreClick = {},
                    onRestoreConfirm = {},
                    onRestoreDismiss = {},
                    onChooseFolderClick = {},
                    onBackUpNowClick = {},
                    onTurnOffAutomaticClick = {},
                )
            }
        }
        composeRule.onNodeWithText("It could not be written and is tried again.", substring = true).assertIsDisplayed()

        current = state(willRetry = false)

        composeRule
            .onNodeWithText(
                "It is tried again after the next change to your workouts, or tap Back up now.",
                substring = true,
            ).assertIsDisplayed()
        composeRule.onNodeWithText("and is tried again.", substring = true).assertDoesNotExist()
    }
}
