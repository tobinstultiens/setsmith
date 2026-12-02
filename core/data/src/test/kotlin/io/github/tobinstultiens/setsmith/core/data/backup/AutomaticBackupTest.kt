package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import io.github.tobinstultiens.setsmith.core.domain.backup.PendingBackup
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import io.github.tobinstultiens.setsmith.core.domain.repository.FolderListing
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ChooseBackupFolderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.RunAutomaticBackupUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Duration

/**
 * Automatic backup (DAT-02) with the real backup writer, the real state store and a folder on disk: what lands in
 * the folder, what is kept and deleted, what happens when the folder or its permission is lost, and that an
 * automatic backup restores through the existing restore path.
 */
@RunWith(AndroidJUnit4::class)
class AutomaticBackupTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private lateinit var app: TestApp
    private lateinit var folder: File
    private val tree = FileDocumentTree()
    private val clock = MutableClock("2026-12-02T19:45:03Z")
    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var state: DataStoreAutomaticBackupStateRepository
    private lateinit var folders: DocumentTreeBackupFolders
    private lateinit var runBackup: RunAutomaticBackupUseCase
    private lateinit var chooseFolder: ChooseBackupFolderUseCase

    private val folderUri get() = folder.absolutePath

    @Before
    fun setUp() =
        runBlocking {
            wipeAppData()
            app = TestApp()
            folder = temporary.newFolder("Backups")
            val store =
                PreferenceDataStoreFactory.create(
                    scope = storeScope,
                ) { File(temporary.root, AUTOMATIC_BACKUP_STORE_FILE) }
            state = DataStoreAutomaticBackupStateRepository(store)
            folders = DocumentTreeBackupFolders(tree, app.backups, Dispatchers.IO)
            runBackup = RunAutomaticBackupUseCase(state, folders, clock)
            chooseFolder = ChooseBackupFolderUseCase(state, folders)
            state.setFolder(checkNotNull(folders.adopt(folderUri)))
        }

    @After
    fun tearDown() =
        runBlocking {
            app.stop()
            storeScope.coroutineContext.job.cancelAndJoin()
        }

    private fun files(): List<String> = folder.list()!!.sorted()

    private fun automaticFiles() = files().filter { it.startsWith("setsmith_autobackup_") }

    private suspend fun runDaily(count: Int) {
        repeat(count) {
            assertEquals(AutomaticBackupOutcome.WRITTEN, runBackup())
            clock.advance(Duration.ofDays(1))
        }
    }

    @Test
    fun `the folder is adopted with its name and the permission is kept`() =
        runBlocking {
            val status = state.status.first()
            assertEquals("Backups", status.folder?.name)
            assertNull(folders.check(folderUri))
        }

    @Test
    fun `an automatic backup is a complete backup that restores through the restore path and is identical`() =
        runBlocking {
            app.populate()
            val before = app.snapshot()
            assertEquals(AutomaticBackupOutcome.WRITTEN, runBackup())
            val written = File(folder, "setsmith_autobackup_2026-12-02_194503.setsmith")
            assertTrue(written.isFile)
            assertTrue(BackupCompleteness.isComplete(written, SetsmithDatabase.VERSION))
            // No private copy is left behind.
            assertFalse(app.locations.automaticDir.exists())
            app.stop()

            wipeAppData()
            app = TestApp()
            assertTrue(app.backups.prepareRestore(written.absolutePath) is RestorePreparation.Ready)
            assertTrue(app.backups.commitRestore())
            app.stop()

            app = TestApp()
            assertEquals(RestoreInstaller.Outcome.INSTALLED, app.installOutcome)
            assertEquals(before, app.snapshot())
        }

    @Test
    fun `only the five newest automatic backups are kept, a manual backup and other files stay`() =
        runBlocking {
            val manual = File(folder, "setsmith_backup_2026-11-30_1800.setsmith").apply { writeText("manual") }
            val unrelated = File(folder, "holiday.jpg").apply { writeText("photo") }
            // The pattern, but not written by this app into this folder.
            val copied = File(folder, "setsmith_autobackup_2020-01-01_000000.setsmith").apply { writeText("copy") }

            runDaily(7)

            assertEquals(
                (4..8).map { "setsmith_autobackup_2026-12-0${it}_194503.setsmith" },
                automaticFiles() - copied.name,
            )
            assertEquals("manual", manual.readText())
            assertEquals("photo", unrelated.readText())
            assertEquals("copy", copied.readText())
            assertEquals(5, state.writtenBackups().size)
        }

    @Test
    fun `five backups, the permission lost, the same folder chosen again, one more backup, exactly five remain`() =
        runBlocking {
            val manual = File(folder, "setsmith_backup_2026-11-30_1800.setsmith").apply { writeText("manual") }
            val unrelated = File(folder, "holiday.jpg").apply { writeText("photo") }
            runDaily(5)
            tree.revoke(folderUri)
            assertEquals(AutomaticBackupOutcome.PERMISSION_LOST, runBackup())

            // What the app asks the user to do: choose the folder again.
            assertEquals(folderUri, chooseFolder(folderUri)?.uri)
            runDaily(1)

            assertEquals((3..7).map { "setsmith_autobackup_2026-12-0${it}_194503.setsmith" }, automaticFiles())
            assertEquals("manual", manual.readText())
            assertEquals("photo", unrelated.readText())
            assertEquals(5, state.writtenBackups().size)
        }

    @Test
    fun `the same folder under another spelling keeps its record, another folder never loses a file`() =
        runBlocking {
            runDaily(5)
            val sameFolder = "$folderUri/."
            assertTrue(folders.isSameFolder(folderUri, sameFolder))

            chooseFolder(sameFolder)
            runDaily(1)
            assertEquals((3..7).map { "setsmith_autobackup_2026-12-0${it}_194503.setsmith" }, automaticFiles())

            val elsewhere = temporary.newFolder("Elsewhere").absolutePath
            assertFalse(folders.isSameFolder(sameFolder, elsewhere))
            chooseFolder(elsewhere)
            assertEquals(emptyList<Any>(), state.writtenBackups())
            runDaily(6)
            assertEquals((3..7).map { "setsmith_autobackup_2026-12-0${it}_194503.setsmith" }, automaticFiles())
        }

    @Test
    fun `a backup that does not read back complete is removed and nothing else is deleted`() =
        runBlocking {
            runDaily(5)
            val before = files().associateWith { File(folder, it).readBytes() }

            tree.truncateWrites = true
            assertEquals(AutomaticBackupOutcome.WRITE_FAILED, runBackup())

            assertEquals(before.keys.toList(), files())
            for ((name, bytes) in before) assertArrayEquals(bytes, File(folder, name).readBytes())
            assertNull(state.pendingBackup())
            assertEquals(
                AutomaticBackupOutcome.WRITE_FAILED,
                state.status
                    .first()
                    .lastAttempt
                    ?.outcome,
            )
        }

    @Test
    fun `a folder that is gone is reported and nothing is written`() =
        runBlocking {
            runDaily(2)
            folder.deleteRecursively()

            assertEquals(AutomaticBackupOutcome.FOLDER_MISSING, runBackup())
            assertEquals(FolderProblem.MISSING, folders.check(folderUri))
            assertEquals(FolderListing.Unavailable(FolderProblem.MISSING), folders.list(folderUri))
            assertFalse(folder.exists())
            assertEquals(
                AutomaticBackupOutcome.FOLDER_MISSING,
                state.status
                    .first()
                    .lastAttempt
                    ?.outcome,
            )
        }

    @Test
    fun `a revoked permission is reported and nothing in the folder changes`() =
        runBlocking {
            runDaily(6)
            val before = files()
            tree.revoke(folderUri)

            assertEquals(AutomaticBackupOutcome.PERMISSION_LOST, runBackup())
            assertEquals(FolderProblem.PERMISSION_LOST, folders.check(folderUri))
            assertEquals(before, files())
        }

    @Test
    fun `a name the storage app adjusted is never deleted`() =
        runBlocking {
            // A storage app that finds the name taken picks its own, without the automatic pattern.
            File(folder, "setsmith_autobackup_2026-12-02_194503.setsmith").writeText("foreign")
            val document = folders.create(folderUri, "setsmith_autobackup_2026-12-02_194503.setsmith")!!
            assertEquals("setsmith_autobackup_2026-12-02_194503 (1).setsmith", document.name)
            assertFalse(folders.delete(folderUri, document))
            assertTrue(File(folder, document.name).exists())
        }

    @Test
    fun `delete refuses manual backups, foreign files and documents that were renamed`() =
        runBlocking {
            val manual = File(folder, "setsmith_backup.setsmith").apply { writeText("manual") }
            val auto = File(folder, "setsmith_autobackup_2026-12-01_100000.setsmith").apply { writeText("auto") }
            assertFalse(folders.delete(folderUri, FolderDocument(manual.name, manual.name)))
            // The id now names a file with another name than the caller knows.
            assertFalse(folders.delete(folderUri, FolderDocument(manual.name, auto.name)))
            assertTrue(manual.exists())
            assertTrue(auto.exists())
            assertTrue(folders.delete(folderUri, FolderDocument(auto.name, auto.name)))
            assertFalse(auto.exists())
        }

    @Test
    fun `the unfinished document of an interrupted run is deleted by the next run`() =
        runBlocking {
            val leftover = folders.create(folderUri, "setsmith_autobackup_2026-12-01_120000.setsmith")!!
            File(folder, leftover.name).writeText("partial")
            state.setPendingBackup(PendingBackup(folderUri, leftover))

            assertEquals(AutomaticBackupOutcome.WRITTEN, runBackup())
            assertEquals(listOf("setsmith_autobackup_2026-12-02_194503.setsmith"), automaticFiles())
        }

    @Test
    fun `picking a restore file while a committed restore waits for the restart says so`() =
        runBlocking {
            runDaily(1)
            val backup = File(folder, automaticFiles().single()).absolutePath
            assertTrue(app.backups.prepareRestore(backup) is RestorePreparation.Ready)
            assertTrue(app.backups.commitRestore())

            assertEquals(
                RestorePreparation.Refused(RestoreRefusal.RESTORE_PENDING),
                app.backups.prepareRestore(backup),
            )
            // The committed restore is untouched and still installs.
            app.stop()
            app = TestApp()
            assertEquals(RestoreInstaller.Outcome.INSTALLED, app.installOutcome)
        }
}
