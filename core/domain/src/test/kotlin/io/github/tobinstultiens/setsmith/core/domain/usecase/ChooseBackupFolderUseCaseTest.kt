package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeAutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupFolderRepository
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * Choosing the backup folder (DAT-02). Choosing the same folder again, which the app asks for after a lost
 * permission, must keep pruning the backups already in it; choosing another folder must never touch the old one.
 */
class ChooseBackupFolderUseCaseTest {
    private val folderUri = "content://tree/backups"
    private val otherUri = "content://tree/elsewhere"
    private val clock = MutableClock("2026-12-02T19:45:03Z")
    private val state = FakeAutomaticBackupStateRepository()
    private val folders = FakeBackupFolderRepository()
    private val chooseFolder = ChooseBackupFolderUseCase(state, folders)
    private val runBackup = RunAutomaticBackupUseCase(state, folders, clock)

    private val manual = "setsmith_backup_2026-11-30_1800.setsmith"
    private val unrelated = "holiday.jpg"

    private suspend fun runDaily(count: Int) {
        repeat(count) {
            assertEquals(AutomaticBackupOutcome.WRITTEN, runBackup())
            clock.advance(Duration.ofDays(1))
        }
    }

    private fun automaticNames(uri: String = folderUri) =
        folders.names(uri).filter { it.startsWith("setsmith_autobackup_") }

    private fun day(n: Int) = "setsmith_autobackup_2026-12-%02d_194503.setsmith".format(n)

    @Test
    fun `five backups, the same folder chosen again, one more backup, exactly five remain`() =
        runTest {
            chooseFolder(folderUri)
            folders.put(folderUri, manual)
            folders.put(folderUri, unrelated)
            runDaily(5)

            chooseFolder(folderUri)
            assertEquals(5, state.writtenBackups().size)
            runDaily(1)

            assertEquals((3..7).map(::day), automaticNames())
            assertEquals(listOf(manual, unrelated).sorted(), folders.names(folderUri) - automaticNames().toSet())
            assertEquals(emptyList<String>(), folders.released)
        }

    @Test
    fun `choosing the same folder again keeps its last backup but forgets the last run's problem`() =
        runTest {
            chooseFolder(folderUri)
            runDaily(1)
            val savedAt = Instant.parse("2026-12-02T19:45:03Z")
            folders.removeFolder(folderUri)
            assertEquals(AutomaticBackupOutcome.FOLDER_MISSING, runBackup())

            folders.put(folderUri, unrelated)
            chooseFolder(folderUri)

            assertNull(state.value.lastAttempt)
            assertEquals(savedAt, state.value.lastSuccessAt)
        }

    @Test
    fun `the same folder under another URI keeps its record, moved to the new URI`() =
        runTest {
            chooseFolder(folderUri)
            runDaily(5)
            val sameFolder = "content://tree/backups%2F"
            folders.alias(sameFolder, folderUri)

            chooseFolder(sameFolder)
            assertEquals(listOf(sameFolder), state.writtenBackups().map { it.folderUri }.distinct())
            runDaily(1)

            assertEquals((3..7).map(::day), automaticNames(sameFolder))
            // The old URI's permission is released; the new one is kept.
            assertEquals(listOf(folderUri), folders.released)
        }

    @Test
    fun `another folder forgets the old folder's record and never touches its files`() =
        runTest {
            chooseFolder(folderUri)
            runDaily(5)

            chooseFolder(otherUri)
            assertEquals(emptyList<Any>(), state.writtenBackups())
            assertNull(state.value.lastSuccessAt)
            assertEquals(listOf(folderUri), folders.released)
            runDaily(6)

            assertEquals((2..6).map(::day), automaticNames())
            assertEquals(5, automaticNames(otherUri).size)
        }

    @Test
    fun `turning off and choosing the same folder later still prunes it`() =
        runTest {
            chooseFolder(folderUri)
            runDaily(5)

            state.setFolder(null)
            assertNull(state.value.folder)
            chooseFolder(folderUri)
            runDaily(1)

            assertEquals((3..7).map(::day), automaticNames())
        }

    @Test
    fun `turning off and choosing another folder forgets the record`() =
        runTest {
            chooseFolder(folderUri)
            runDaily(5)

            state.setFolder(null)
            chooseFolder(otherUri)

            assertEquals(emptyList<Any>(), state.writtenBackups())
        }

    @Test
    fun `a folder whose permission cannot be kept changes nothing`() =
        runTest {
            chooseFolder(folderUri)
            runDaily(2)
            folders.adoptable = false

            assertNull(chooseFolder(otherUri))

            assertEquals(BackupFolder(folderUri, "backups"), state.value.folder)
            assertEquals(2, state.writtenBackups().size)
            assertEquals(emptyList<String>(), folders.released)
        }
}
