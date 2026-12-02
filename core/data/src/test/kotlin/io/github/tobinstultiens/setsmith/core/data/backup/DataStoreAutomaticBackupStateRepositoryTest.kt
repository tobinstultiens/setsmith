package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupAttempt
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupStatus
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.PendingBackup
import io.github.tobinstultiens.setsmith.core.domain.backup.WrittenBackup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant

class DataStoreAutomaticBackupStateRepositoryTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val folder = BackupFolder("content://tree/primary%3ABackups", "Backups")
    private val other = BackupFolder("content://tree/primary%3AElsewhere", "Elsewhere")
    private val at = Instant.parse("2026-12-02T19:45:03Z")

    /** One run of the app: a store on the same file, closed at the end like a process that stops. */
    private fun <T> withStore(block: suspend (DataStoreAutomaticBackupStateRepository) -> T): T =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val store =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                    ) { File(temporary.root, "state.preferences_pb") }
                block(DataStoreAutomaticBackupStateRepository(store))
            } finally {
                scope.coroutineContext.job.cancelAndJoin()
            }
        }

    private val document = FolderDocument("primary:Backups/a", "setsmith_autobackup_2026-12-02_194503.setsmith")

    /** A folder with one recorded backup, a successful last run and an unfinished document. */
    private suspend fun usedFolder(state: DataStoreAutomaticBackupStateRepository) {
        state.setFolder(folder)
        state.addWrittenBackup(folder.uri, document)
        state.recordAttempt(folder.uri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))
        state.setPendingBackup(PendingBackup(folder.uri, FolderDocument("primary:Backups/b", "unfinished")))
    }

    @Test
    fun `the same folder chosen again keeps its record and last backup, and forgets the last run`() =
        withStore { state ->
            usedFolder(state)

            state.setFolder(folder)

            assertEquals(listOf(WrittenBackup(folder.uri, document, 1)), state.writtenBackups())
            assertEquals(AutomaticBackupStatus(folder, lastAttempt = null, lastSuccessAt = at), state.status.first())
            assertEquals(folder.uri, state.pendingBackup()?.folderUri)
        }

    @Test
    fun `the same folder under another URI keeps its record under the new URI`() =
        withStore { state ->
            usedFolder(state)
            val sameFolder = BackupFolder("content://tree/primary:Backups", "Backups")

            state.setFolder(sameFolder, setOf(folder.uri))

            assertEquals(listOf(WrittenBackup(sameFolder.uri, document, 1)), state.writtenBackups())
            assertEquals(at, state.status.first().lastSuccessAt)
            // A run that was busy under the old URI cannot finish into the new one.
            assertNull(state.pendingBackup())
        }

    @Test
    fun `another folder forgets the record, the last backup and the pending document`() =
        withStore { state ->
            usedFolder(state)

            state.setFolder(other)

            assertEquals(emptyList<WrittenBackup>(), state.writtenBackups())
            assertEquals(AutomaticBackupStatus(other), state.status.first())
            assertNull(state.pendingBackup())
        }

    @Test
    fun `turning off keeps the record for a later choice of the same folder, across a restart`() {
        withStore { state ->
            usedFolder(state)
            state.setFolder(null)
            assertEquals(AutomaticBackupStatus(), state.status.first())
        }
        withStore { state ->
            state.setFolder(folder)
            assertEquals(listOf(WrittenBackup(folder.uri, document, 1)), state.writtenBackups())
        }
    }

    @Test
    fun `nothing is set up at first`() =
        withStore { state ->
            assertEquals(AutomaticBackupStatus(), state.status.first())
            assertEquals(emptyList<WrittenBackup>(), state.writtenBackups())
            assertNull(state.pendingBackup())
        }

    @Test
    fun `the folder, the last run and the record survive a restart`() {
        val odd = FolderDocument("primary:Backups/a b%2Fc\nd", "setsmith_autobackup_2026-12-02_194503.setsmith")
        withStore { state ->
            state.setFolder(folder)
            state.addWrittenBackup(folder.uri, odd)
            state.recordAttempt(folder.uri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))
        }
        withStore { state ->
            assertEquals(
                AutomaticBackupStatus(folder, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN), at),
                state.status.first(),
            )
            assertEquals(listOf(WrittenBackup(folder.uri, odd, 1)), state.writtenBackups())
        }
    }

    @Test
    fun `a failed run keeps the time of the last success`() =
        withStore { state ->
            state.setFolder(folder)
            state.recordAttempt(folder.uri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))
            val later = at.plusSeconds(3600)
            state.recordAttempt(folder.uri, AutomaticBackupAttempt(later, AutomaticBackupOutcome.PERMISSION_LOST))
            assertEquals(
                AutomaticBackupStatus(
                    folder,
                    AutomaticBackupAttempt(later, AutomaticBackupOutcome.PERMISSION_LOST),
                    at,
                ),
                state.status.first(),
            )
        }

    @Test
    fun `backups are numbered in the order written`() =
        withStore { state ->
            state.setFolder(folder)
            for (day in 1..3) state.addWrittenBackup(folder.uri, FolderDocument("id-$day", "name-$day"))
            assertEquals(listOf(1L, 2L, 3L), state.writtenBackups().map { it.sequence })
            state.forgetBackups(state.writtenBackups().take(1))
            assertEquals(listOf("id-2", "id-3"), state.writtenBackups().map { it.document.id })
        }

    @Test
    fun `choosing another folder forgets the old folder's record and run, but numbers keep growing`() =
        withStore { state ->
            state.setFolder(folder)
            state.addWrittenBackup(folder.uri, FolderDocument("id-1", "name-1"))
            state.setPendingBackup(PendingBackup(folder.uri, FolderDocument("id-2", "name-2")))
            state.recordAttempt(folder.uri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))

            state.setFolder(other)
            assertEquals(AutomaticBackupStatus(other), state.status.first())
            assertEquals(emptyList<WrittenBackup>(), state.writtenBackups())
            assertNull(state.pendingBackup())

            state.addWrittenBackup(other.uri, FolderDocument("id-3", "name-3"))
            assertEquals(listOf(2L), state.writtenBackups().map { it.sequence })
        }

    @Test
    fun `a run that finishes after the folder changed does not touch the new folder's record`() =
        withStore { state ->
            state.setFolder(other)
            state.addWrittenBackup(folder.uri, FolderDocument("id-1", "name-1"))
            state.recordAttempt(folder.uri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))
            assertEquals(emptyList<WrittenBackup>(), state.writtenBackups())
            assertEquals(AutomaticBackupStatus(other), state.status.first())
        }

    @Test
    fun `turning automatic backup off forgets the folder`() =
        withStore { state ->
            state.setFolder(folder)
            state.setFolder(null)
            assertEquals(AutomaticBackupStatus(), state.status.first())
        }

    @Test
    fun `a recorded backup clears the pending document`() =
        withStore { state ->
            state.setFolder(folder)
            val document = FolderDocument("id-1", "name-1")
            state.setPendingBackup(PendingBackup(folder.uri, document))
            assertEquals(PendingBackup(folder.uri, document), state.pendingBackup())
            state.addWrittenBackup(folder.uri, document)
            assertNull(state.pendingBackup())
        }
}
