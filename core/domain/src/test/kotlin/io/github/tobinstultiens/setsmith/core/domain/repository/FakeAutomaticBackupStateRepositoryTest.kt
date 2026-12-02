package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupAttempt
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.PendingBackup
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** The fake keeps the record of written backups across a new choice exactly as the real store does (DAT-02). */
class FakeAutomaticBackupStateRepositoryTest {
    private val folder = BackupFolder("content://tree/backups", "Backups")
    private val sameFolder = BackupFolder("content://tree/backups%2F", "Backups")
    private val other = BackupFolder("content://tree/elsewhere", "Elsewhere")
    private val at = Instant.parse("2026-12-02T19:45:03Z")
    private val document = FolderDocument("doc-1", "setsmith_autobackup_2026-12-02_194503.setsmith")
    private val state = FakeAutomaticBackupStateRepository(folder)

    private suspend fun written() {
        state.addWrittenBackup(folder.uri, document)
        state.recordAttempt(folder.uri, AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN))
        state.setPendingBackup(PendingBackup(folder.uri, FolderDocument("doc-2", "unfinished")))
    }

    @Test
    fun `the same folder chosen again keeps its record and last backup, and forgets the last run`() =
        runTest {
            written()

            state.setFolder(folder)

            assertEquals(listOf(document), state.writtenBackups().map { it.document })
            assertEquals(at, state.value.lastSuccessAt)
            assertNull(state.value.lastAttempt)
            assertEquals(folder.uri, state.pending?.folderUri)
        }

    @Test
    fun `the same folder under another URI keeps its record under the new URI`() =
        runTest {
            written()

            state.setFolder(sameFolder, setOf(folder.uri))

            assertEquals(listOf(sameFolder.uri), state.writtenBackups().map { it.folderUri })
            assertEquals(at, state.value.lastSuccessAt)
            assertNull(state.pending)
        }

    @Test
    fun `another folder forgets everything of the old one`() =
        runTest {
            written()

            state.setFolder(other)

            assertEquals(emptyList<Any>(), state.writtenBackups())
            assertNull(state.value.lastSuccessAt)
            assertNull(state.pending)
        }

    @Test
    fun `turning off keeps the record for a later choice of the same folder`() =
        runTest {
            written()

            state.setFolder(null)
            assertNull(state.value.folder)
            assertEquals(1, state.writtenBackups().size)

            state.setFolder(folder)
            assertEquals(listOf(document), state.writtenBackups().map { it.document })
        }
}
