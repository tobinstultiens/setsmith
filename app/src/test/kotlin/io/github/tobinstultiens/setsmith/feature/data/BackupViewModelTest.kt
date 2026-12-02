package io.github.tobinstultiens.setsmith.feature.data

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupAttempt
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupHealth
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupSchedule
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeAutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupFolderRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupRepository
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ChooseBackupFolderUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class BackupViewModelTest {
    private val backups = FakeBackupRepository()
    private val automatic = FakeAutomaticBackupStateRepository()
    private val folders = FakeBackupFolderRepository()
    private val scheduler = FakeAutomaticBackupScheduler()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): BackupViewModel {
        val viewModel =
            BackupViewModel(
                backups,
                fixedClock("2026-12-02T15:30:00Z"),
                automatic,
                folders,
                scheduler,
                ChooseBackupFolderUseCase(automatic, folders),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private val BackupViewModel.state get() = uiState.value

    @Test
    fun `starts idle`() =
        runTest {
            val state = viewModel().state
            assertEquals(BackupUiState(), state)
            assertFalse(state.isBusy)
        }

    @Test
    fun `back up asks for a destination with a timestamped name and writes there`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onBackUpClick()
            assertEquals("setsmith_backup_2026-12-02_1530.setsmith", viewModel.state.saveRequest)
            viewModel.onSaveRequestShown()
            assertNull(viewModel.state.saveRequest)

            viewModel.onBackupDestinationChosen("content://docs/backup")
            assertEquals(listOf("content://docs/backup"), backups.writtenTo)
            assertEquals(BackupMessage.BackupSaved, viewModel.state.message)
            assertNull(viewModel.state.work)
        }

    @Test
    fun `a cancelled destination picker writes nothing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onBackUpClick()
            viewModel.onSaveRequestShown()

            viewModel.onBackupDestinationChosen(null)

            assertTrue(backups.writtenTo.isEmpty())
            assertEquals(BackupUiState(), viewModel.state)
        }

    @Test
    fun `a failed write is reported`() =
        runTest {
            backups.writeSucceeds = false
            val viewModel = viewModel()

            viewModel.onBackupDestinationChosen("content://docs/backup")

            assertEquals(BackupMessage.BackupFailed, viewModel.state.message)
        }

    @Test
    fun `while a backup is written it shows as busy and other actions are ignored`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            backups.gate = gate
            val viewModel = viewModel()

            viewModel.onBackupDestinationChosen("content://docs/backup")
            assertEquals(BackupWork.BACKING_UP, viewModel.state.work)
            assertTrue(viewModel.state.isBusy)

            viewModel.onBackUpClick()
            viewModel.onShareClick()
            viewModel.onRestoreFileChosen("content://docs/other")
            assertNull(viewModel.state.saveRequest)

            gate.complete(Unit)
            assertEquals(BackupMessage.BackupSaved, viewModel.state.message)
            assertTrue(backups.sharedFileNames.isEmpty())
            assertTrue(backups.preparedFrom.isEmpty())
        }

    @Test
    fun `share writes a timestamped backup and hands its uri to the share sheet once`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onShareClick()

            assertEquals(listOf("setsmith_backup_2026-12-02_1530.setsmith"), backups.sharedFileNames)
            assertEquals(backups.shareUri, viewModel.state.shareRequest)
            viewModel.onShareRequestShown()
            assertNull(viewModel.state.shareRequest)
            assertFalse(viewModel.state.isBusy)
        }

    @Test
    fun `a share that cannot be written is reported`() =
        runTest {
            backups.shareUri = null
            val viewModel = viewModel()

            viewModel.onShareClick()

            assertNull(viewModel.state.shareRequest)
            assertEquals(BackupMessage.BackupFailed, viewModel.state.message)
        }

    @Test
    fun `a checked backup waits for confirmation, and confirming commits it and asks for a restart`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            backups.gate = gate
            val viewModel = viewModel()

            viewModel.onRestoreFileChosen("content://docs/backup")
            assertEquals(BackupWork.CHECKING, viewModel.state.work)
            gate.complete(Unit)

            assertEquals(FakeBackupRepository.DEFAULT_SUMMARY, viewModel.state.restoreCandidate)
            assertEquals(0, backups.commits)
            assertFalse(viewModel.state.restartRequired)

            viewModel.onRestoreConfirmed()

            assertEquals(1, backups.commits)
            assertNull(viewModel.state.restoreCandidate)
            assertTrue(viewModel.state.restartRequired)
            assertTrue(viewModel.state.isBusy)
        }

    @Test
    fun `dismissing the confirmation discards the checked backup and commits nothing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onRestoreFileChosen("content://docs/backup")

            viewModel.onRestoreDismissed()

            assertNull(viewModel.state.restoreCandidate)
            assertEquals(1, backups.discards)
            assertEquals(0, backups.commits)
            assertFalse(viewModel.state.restartRequired)
            // A second confirm after the dismissal does nothing.
            viewModel.onRestoreConfirmed()
            assertEquals(0, backups.commits)
        }

    @Test
    fun `a refused file is reported with its reason and nothing is offered for restore`() =
        runTest {
            for (reason in RestoreRefusal.entries) {
                backups.preparation = RestorePreparation.Refused(reason)
                val viewModel = viewModel()

                viewModel.onRestoreFileChosen("content://docs/file")

                assertEquals(BackupMessage.RestoreRefused(reason), viewModel.state.message)
                assertNull(viewModel.state.restoreCandidate)
                assertFalse(viewModel.state.isBusy)
            }
            assertEquals(0, backups.commits)
        }

    @Test
    fun `a commit that fails is reported and does not restart`() =
        runTest {
            backups.commitSucceeds = false
            val viewModel = viewModel()
            viewModel.onRestoreFileChosen("content://docs/backup")

            viewModel.onRestoreConfirmed()

            assertEquals(BackupMessage.RestoreFailed, viewModel.state.message)
            assertFalse(viewModel.state.restartRequired)
            assertFalse(viewModel.state.isBusy)
        }

    @Test
    fun `a cancelled restore picker does nothing`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRestoreFileChosen(null)

            assertTrue(backups.preparedFrom.isEmpty())
            assertEquals(BackupUiState(), viewModel.state)
        }

    @Test
    fun `starting a new action clears the last message`() =
        runTest {
            backups.writeSucceeds = false
            val viewModel = viewModel()
            viewModel.onBackupDestinationChosen("content://docs/backup")
            assertEquals(BackupMessage.BackupFailed, viewModel.state.message)

            viewModel.onBackUpClick()

            assertNull(viewModel.state.message)
        }

    // --- Automatic backup (DAT-02) ---

    private val folderUri = "content://com.android.externalstorage.documents/tree/primary%3ABackups"
    private val at = Instant.parse("2026-12-02T19:45:00Z")

    @Test
    fun `without a folder automatic backup is not set up and cannot run`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(AutomaticBackupUiState(), viewModel.state.automatic)
            assertFalse(viewModel.state.automatic.canBackUpNow)

            viewModel.onBackUpNowClick()
            assertEquals(0, scheduler.runs)
        }

    @Test
    fun `a chosen folder is kept with its name and the permission`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onFolderChosen(folderUri)

            assertEquals(BackupFolder(folderUri, "primary%3ABackups"), automatic.value.folder)
            assertEquals("primary%3ABackups", viewModel.state.automatic.folderName)
            assertEquals(AutomaticBackupHealth.NoBackupYet, viewModel.state.automatic.health)
            assertTrue(viewModel.state.automatic.canBackUpNow)
        }

    @Test
    fun `a cancelled folder picker changes nothing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onFolderChosen(null)
            assertNull(automatic.value.folder)
        }

    @Test
    fun `a folder whose permission cannot be kept is refused and the earlier one stays`() =
        runTest {
            automatic.setFolder(folders.adopt("content://tree/old"))
            folders.adoptable = false
            val viewModel = viewModel()

            viewModel.onFolderChosen(folderUri)

            assertEquals(BackupMessage.FolderNotKept, viewModel.state.message)
            assertEquals("content://tree/old", automatic.value.folder?.uri)
            assertTrue(folders.released.isEmpty())
        }

    @Test
    fun `choosing another folder gives up the permission of the old one`() =
        runTest {
            automatic.setFolder(folders.adopt("content://tree/old"))
            val viewModel = viewModel()

            viewModel.onFolderChosen(folderUri)

            assertEquals(listOf("content://tree/old"), folders.released)
            assertEquals(folderUri, automatic.value.folder?.uri)
        }

    @Test
    fun `back up now runs the scheduled work immediately`() =
        runTest {
            automatic.setFolder(folders.adopt(folderUri))
            val viewModel = viewModel()

            viewModel.onBackUpNowClick()
            assertEquals(1, scheduler.runs)

            // While it runs the button is off and the screen says so.
            scheduler.current.value = AutomaticBackupSchedule(running = true)
            assertTrue(viewModel.state.automatic.running)
            assertFalse(viewModel.state.automatic.canBackUpNow)
            viewModel.onBackUpNowClick()
            assertEquals(1, scheduler.runs)

            scheduler.current.value = AutomaticBackupSchedule()
            automatic.recordAttempt(folderUri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))
            assertEquals(AutomaticBackupHealth.Succeeded(at), viewModel.state.automatic.health)
        }

    @Test
    fun `the time and result of the last backup and the next one are shown`() =
        runTest {
            automatic.setFolder(folders.adopt(folderUri))
            automatic.recordAttempt(folderUri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))
            val later = at.plusSeconds(86_400)
            automatic.recordAttempt(folderUri, AutomaticBackupAttempt(later, AutomaticBackupOutcome.WRITE_FAILED))
            val next = later.plusSeconds(3_600)
            scheduler.current.value = AutomaticBackupSchedule(nextRunAt = next)

            val state = viewModel().state.automatic

            assertEquals(AutomaticBackupHealth.Failed(later, lastSuccessAt = at, willRetry = true), state.health)
            assertEquals(next, state.nextRunAt)
        }

    @Test
    fun `a failed backup is no longer said to be retried once nothing waits`() =
        runTest {
            automatic.setFolder(folders.adopt(folderUri))
            automatic.recordAttempt(folderUri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITE_FAILED))
            scheduler.current.value = AutomaticBackupSchedule(nextRunAt = at.plusSeconds(300))
            val viewModel = viewModel()
            assertEquals(
                AutomaticBackupHealth.Failed(at, lastSuccessAt = null, willRetry = true),
                viewModel.state.automatic.health,
            )

            // The worker gave up after its last attempt.
            scheduler.current.value = AutomaticBackupSchedule()

            assertEquals(
                AutomaticBackupHealth.Failed(at, lastSuccessAt = null, willRetry = false),
                viewModel.state.automatic.health,
            )
        }

    @Test
    fun `choosing the same folder again after a lost permission clears the problem and keeps its backups`() =
        runTest {
            automatic.setFolder(folders.adopt(folderUri))
            repeat(5) {
                automatic.seedWritten(
                    folderUri,
                    folders.put(folderUri, "setsmith_autobackup_2026-12-0${it + 1}_194500.setsmith"),
                )
            }
            automatic.recordAttempt(folderUri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))
            automatic.recordAttempt(folderUri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.PERMISSION_LOST))
            folders.problem = FolderProblem.PERMISSION_LOST
            val viewModel = viewModel()
            assertEquals(
                AutomaticBackupHealth.FolderUnavailable(FolderProblem.PERMISSION_LOST, lastSuccessAt = at),
                viewModel.state.automatic.health,
            )

            folders.problem = null
            viewModel.onFolderChosen(folderUri)

            assertEquals(AutomaticBackupHealth.Succeeded(at), viewModel.state.automatic.health)
            assertEquals(5, automatic.writtenBackups().size)
            assertTrue(folders.released.isEmpty())
        }

    @Test
    fun `the same folder chosen again before any backup is checked again`() =
        runTest {
            automatic.setFolder(folders.adopt(folderUri))
            folders.problem = FolderProblem.PERMISSION_LOST
            val viewModel = viewModel()
            assertEquals(
                AutomaticBackupHealth.FolderUnavailable(FolderProblem.PERMISSION_LOST, lastSuccessAt = null),
                viewModel.state.automatic.health,
            )

            // Nothing in the stored status changes, but the folder is checked again.
            folders.problem = null
            viewModel.onFolderChosen(folderUri)

            assertEquals(AutomaticBackupHealth.NoBackupYet, viewModel.state.automatic.health)
        }

    @Test
    fun `a revoked permission is shown when the screen opens, before any backup runs`() =
        runTest {
            automatic.setFolder(folders.adopt(folderUri))
            automatic.recordAttempt(folderUri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))
            folders.problem = FolderProblem.PERMISSION_LOST

            assertEquals(
                AutomaticBackupHealth.FolderUnavailable(FolderProblem.PERMISSION_LOST, lastSuccessAt = at),
                viewModel().state.automatic.health,
            )
        }

    @Test
    fun `a folder found missing by a backup stays a problem until a folder is chosen again`() =
        runTest {
            automatic.setFolder(folders.adopt(folderUri))
            val viewModel = viewModel()
            folders.removeFolder(folderUri)
            automatic.recordAttempt(folderUri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.FOLDER_MISSING))
            assertEquals(
                AutomaticBackupHealth.FolderUnavailable(FolderProblem.MISSING, lastSuccessAt = null),
                viewModel.state.automatic.health,
            )

            viewModel.onFolderChosen("content://tree/new")

            assertEquals(AutomaticBackupHealth.NoBackupYet, viewModel.state.automatic.health)
        }

    @Test
    fun `turning automatic backup off cancels the waiting backup and gives up the folder`() =
        runTest {
            automatic.setFolder(folders.adopt(folderUri))
            val viewModel = viewModel()

            viewModel.onTurnOffAutomaticClick()

            assertEquals(1, scheduler.cancels)
            assertNull(automatic.value.folder)
            assertEquals(listOf(folderUri), folders.released)
            assertEquals(AutomaticBackupUiState(), viewModel.state.automatic)
        }

    @Test
    fun `a restore picked while another waits for the restart is refused as pending`() =
        runTest {
            backups.preparation = RestorePreparation.Refused(RestoreRefusal.RESTORE_PENDING)
            val viewModel = viewModel()

            viewModel.onRestoreFileChosen("content://docs/file")

            assertEquals(BackupMessage.RestoreRefused(RestoreRefusal.RESTORE_PENDING), viewModel.state.message)
        }
}
