package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupAttempt
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import io.github.tobinstultiens.setsmith.core.domain.backup.PendingBackup
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeAutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupFolderRepository
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class RunAutomaticBackupUseCaseTest {
    private val folderUri = "content://tree/backups"
    private val clock = MutableClock("2026-12-02T19:45:03Z")
    private val state = FakeAutomaticBackupStateRepository(BackupFolder(folderUri, "Backups"))
    private val folders = FakeBackupFolderRepository().apply { put(folderUri, "readme.txt") }
    private val runBackup = RunAutomaticBackupUseCase(state, folders, clock)

    private val manual = "setsmith_backup_2026-11-30_1800.setsmith"
    private val unrelated = "holiday.jpg"

    /** Runs [count] backups a day apart. */
    private suspend fun runDaily(count: Int) {
        repeat(count) {
            assertEquals(AutomaticBackupOutcome.WRITTEN, runBackup())
            clock.advance(Duration.ofDays(1))
        }
    }

    private fun automaticNames() = folders.names(folderUri).filter { it.startsWith("setsmith_autobackup_") }

    @Test
    fun `without a folder nothing runs and nothing is recorded`() =
        runTest {
            state.setFolder(null)
            assertNull(runBackup())
            assertNull(state.value.lastAttempt)
        }

    @Test
    fun `a backup is written with a timestamped name and recorded as the last run`() =
        runTest {
            assertEquals(AutomaticBackupOutcome.WRITTEN, runBackup())

            val name = "setsmith_autobackup_2026-12-02_194503.setsmith"
            assertEquals(FakeBackupFolderRepository.COMPLETE, folders.contents(folderUri)[name])
            val at = Instant.parse("2026-12-02T19:45:03Z")
            assertEquals(AutomaticBackupAttempt(at, AutomaticBackupOutcome.WRITTEN), state.value.lastAttempt)
            assertEquals(at, state.value.lastSuccessAt)
            assertEquals(listOf(name), state.writtenBackups().map { it.document.name })
            assertNull(state.pending)
        }

    @Test
    fun `only the five newest automatic backups are kept, manual backups and other files stay`() =
        runTest {
            folders.put(folderUri, manual)
            folders.put(folderUri, unrelated)
            // Has the pattern, but this app did not write it into this folder.
            folders.put(folderUri, "setsmith_autobackup_2020-01-01_000000.setsmith")

            runDaily(8)

            assertEquals(
                (5..9).map { "setsmith_autobackup_2026-12-0${it}_194503.setsmith" },
                automaticNames().filter { !it.startsWith("setsmith_autobackup_2020") },
            )
            assertTrue(manual in folders.names(folderUri))
            assertTrue(unrelated in folders.names(folderUri))
            assertTrue("readme.txt" in folders.names(folderUri))
            assertTrue("setsmith_autobackup_2020-01-01_000000.setsmith" in folders.names(folderUri))
            assertEquals(5, state.writtenBackups().size)
        }

    @Test
    fun `a failed backup deletes nothing but its own unfinished document`() =
        runTest {
            runDaily(5)
            folders.put(folderUri, manual)
            val before = folders.contents(folderUri)

            folders.writeSucceeds = false
            assertEquals(AutomaticBackupOutcome.WRITE_FAILED, runBackup())

            assertEquals(before, folders.contents(folderUri))
            assertEquals(listOf("setsmith_autobackup_2026-12-07_194503.setsmith"), folders.deleted.map { it.name })
            assertEquals(AutomaticBackupOutcome.WRITE_FAILED, state.value.lastAttempt?.outcome)
            assertEquals(Instant.parse("2026-12-06T19:45:03Z"), state.value.lastSuccessAt)
            assertEquals(5, state.writtenBackups().size)
            assertNull(state.pending)
        }

    @Test
    fun `a document that cannot be created is a failure that deletes nothing`() =
        runTest {
            runDaily(6)
            val before = folders.contents(folderUri)
            folders.createSucceeds = false

            assertEquals(AutomaticBackupOutcome.WRITE_FAILED, runBackup())
            assertEquals(before, folders.contents(folderUri))
        }

    @Test
    fun `a missing folder is reported and nothing is written or deleted`() =
        runTest {
            runDaily(3)
            folders.removeFolder(folderUri)
            val deletedBefore = folders.deleted.size

            assertEquals(AutomaticBackupOutcome.FOLDER_MISSING, runBackup())
            assertEquals(AutomaticBackupOutcome.FOLDER_MISSING, state.value.lastAttempt?.outcome)
            assertEquals(deletedBefore, folders.deleted.size)
            assertEquals(3, state.writtenBackups().size)
        }

    @Test
    fun `a revoked permission is reported and nothing is written or deleted`() =
        runTest {
            runDaily(6)
            val before = folders.contents(folderUri)
            folders.problem = FolderProblem.PERMISSION_LOST

            assertEquals(AutomaticBackupOutcome.PERMISSION_LOST, runBackup())
            assertEquals(before, folders.contents(folderUri))
        }

    @Test
    fun `the document of an interrupted run is deleted by the next run`() =
        runTest {
            val leftover = folders.put(folderUri, "setsmith_autobackup_2026-12-01_120000.setsmith", content = "partial")
            state.setPendingBackup(PendingBackup(folderUri, leftover))

            assertEquals(AutomaticBackupOutcome.WRITTEN, runBackup())

            assertTrue(leftover in folders.deleted)
            assertEquals(listOf("setsmith_autobackup_2026-12-02_194503.setsmith"), automaticNames())
        }

    @Test
    fun `a pending document the user renamed is left alone`() =
        runTest {
            val created = FolderDocument("doc-x", "setsmith_autobackup_2026-12-01_120000.setsmith")
            state.setPendingBackup(PendingBackup(folderUri, created))
            folders.put(folderUri, "my copy.setsmith")

            assertEquals(AutomaticBackupOutcome.WRITTEN, runBackup())
            assertTrue(folders.deleted.isEmpty())
            assertTrue("my copy.setsmith" in folders.names(folderUri))
            assertNull(state.pending)
        }

    @Test
    fun `a cancelled run removes its own document and nothing else`() =
        runTest {
            runDaily(5)
            val before = folders.contents(folderUri)
            folders.writeGate = CompletableDeferred()

            val running = async { runBackup() }
            runCurrent()
            assertTrue(state.pending != null)
            running.cancel()
            runCurrent()

            assertEquals(before, folders.contents(folderUri))
            assertNull(state.pending)
            assertEquals(5, state.writtenBackups().size)
        }

    @Test
    fun `when the clock is set back the newest backups by order of writing are kept`() =
        runTest {
            runDaily(3)
            clock.instant = Instant.parse("2025-06-01T08:00:00Z")
            runDaily(4)

            // The three written first had the "newest" names; two of them are gone, the last written five stay.
            assertEquals(
                listOf(
                    "setsmith_autobackup_2025-06-01_080000.setsmith",
                    "setsmith_autobackup_2025-06-02_080000.setsmith",
                    "setsmith_autobackup_2025-06-03_080000.setsmith",
                    "setsmith_autobackup_2025-06-04_080000.setsmith",
                    "setsmith_autobackup_2026-12-04_194503.setsmith",
                ),
                automaticNames(),
            )
        }

    @Test
    fun `two backups in the same second get different names`() =
        runTest {
            runBackup()
            runBackup()
            assertEquals(
                listOf(
                    "setsmith_autobackup_2026-12-02_194503.setsmith",
                    "setsmith_autobackup_2026-12-02_194503_2.setsmith",
                ),
                automaticNames(),
            )
        }

    @Test
    fun `a backup that cannot be deleted is tried again next time`() =
        runTest {
            runDaily(5)
            folders.deleteSucceeds = false
            runDaily(1)
            assertEquals(6, automaticNames().size)
            folders.deleteSucceeds = true
            runDaily(1)
            assertEquals(5, automaticNames().size)
        }

    @Test
    fun `backups the user deleted are forgotten`() =
        runTest {
            runDaily(3)
            val gone = state.writtenBackups().first()
            folders.removeDocument(folderUri, gone.document.name)

            runDaily(1)
            assertEquals(3, state.writtenBackups().size)
            assertTrue(state.writtenBackups().none { it.document == gone.document })
        }
}
