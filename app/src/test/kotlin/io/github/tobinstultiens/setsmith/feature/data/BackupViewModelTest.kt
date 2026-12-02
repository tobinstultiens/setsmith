package io.github.tobinstultiens.setsmith.feature.data

import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupRepository
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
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

@OptIn(ExperimentalCoroutinesApi::class)
class BackupViewModelTest {
    private val backups = FakeBackupRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): BackupViewModel {
        val viewModel = BackupViewModel(backups, fixedClock("2026-12-02T15:30:00Z"))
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
    fun `a restore that failed at the last start is reported once`() =
        runTest {
            backups.failedRestore = true

            assertEquals(BackupMessage.PreviousRestoreFailed, viewModel().state.message)
            assertNull(viewModel().state.message)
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
}
