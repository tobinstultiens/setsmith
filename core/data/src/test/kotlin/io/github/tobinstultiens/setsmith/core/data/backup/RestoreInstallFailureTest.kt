package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

/**
 * Failures injected while a committed restore is installed at app start. A failure that the installer
 * sees (an exception) must roll back to the current data; a process death at any rename must resume on the
 * next start and end in one complete data set, never a mix.
 */
@RunWith(AndroidJUnit4::class)
class RestoreInstallFailureTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var backup: File
    private lateinit var backedUp: DataSnapshot

    @Before
    fun createBackup() =
        runBlocking {
            val source = TestApp()
            source.populate()
            backedUp = source.snapshot()
            backup = folder.newFile("backup.setsmith")
            check(source.backups.writeBackup(backup.absolutePath))
            source.stop()
        }

    /** Starts from other data than the backup's, checks and commits the backup, and returns the current data. */
    private fun commitOverCurrentData(): DataSnapshot =
        runBlocking {
            wipeAppData()
            val app = TestApp()
            app.database.categoryDao().insert(category("Current only"))
            app.settings.setThemeMode(ThemeMode.LIGHT)
            val current = app.snapshot()
            assertNotEquals(backedUp, current)
            assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
            assertTrue(app.backups.commitRestore())
            app.stop()
            current
        }

    /** How many renames a successful install makes. */
    private fun renamesOfAnInstall(): Int {
        commitOverCurrentData()
        val counting = CountingMover()
        val app = TestApp(mover = counting)
        assertEquals(RestoreInstaller.Outcome.INSTALLED, app.installOutcome)
        runBlocking { app.stop() }
        // The live database and settings move aside, and the staged ones move in: at least four renames.
        assertTrue("only ${counting.calls} renames", counting.calls >= 4)
        return counting.calls
    }

    @Test
    fun `an error at any rename rolls back to the current data and reports the failed restore`() {
        val renames = renamesOfAnInstall()
        for (failAt in 1..renames) {
            val current = commitOverCurrentData()

            val app = TestApp(mover = CountingMover(failAt = failAt, failure = { IOException("injected at $failAt") }))
            assertEquals("rename $failAt", RestoreInstaller.Outcome.ROLLED_BACK, app.installOutcome)
            runBlocking {
                assertEquals("rename $failAt", current, app.snapshot())
                assertNoRestoreFilesLeft(app.locations)
                assertTrue(app.backups.takeFailedRestore())
                assertFalse(app.backups.takeFailedRestore())
                app.stop()
            }
        }
    }

    @Test
    fun `a process death at any rename resumes on the next start and installs the backup`() {
        val renames = renamesOfAnInstall()
        for (dieAt in 1..renames) {
            commitOverCurrentData()

            runCatching { TestApp(mover = CountingMover(failAt = dieAt, failure = { SimulatedDeath() })) }
                .onSuccess { error("rename $dieAt: the process should have died") }
                .onFailure { assertTrue(it is SimulatedDeath) }

            val app = TestApp()
            assertEquals("rename $dieAt", RestoreInstaller.Outcome.INSTALLED, app.installOutcome)
            runBlocking {
                assertEquals("rename $dieAt", backedUp, app.snapshot())
                assertNoRestoreFilesLeft(app.locations)
                assertFalse(app.backups.takeFailedRestore())
                app.stop()
            }
        }
    }

    @Test
    fun `a process death during a rollback finishes the rollback on the next start`() {
        val renames = renamesOfAnInstall()
        for (failAt in 1..renames) {
            val current = commitOverCurrentData()

            // The install fails at one rename and the process dies at the first rename of the rollback.
            val mover =
                CountingMover(failAt = failAt, failure = { IOException("injected at $failAt") }, dieAfterFailure = true)
            val first = runCatching { TestApp(mover = mover) }
            // A failure before anything was moved aside needs no rename to roll back, so nothing dies.
            val app =
                first.getOrNull() ?: run {
                    assertTrue(first.exceptionOrNull() is SimulatedDeath)
                    TestApp()
                }
            assertEquals("rename $failAt", RestoreInstaller.Outcome.ROLLED_BACK, app.installOutcome)
            runBlocking {
                assertEquals("rename $failAt", current, app.snapshot())
                assertNoRestoreFilesLeft(app.locations)
                assertTrue(app.backups.takeFailedRestore())
                app.stop()
            }
        }
    }

    @Test
    fun `an installed database that does not match the checked one is rolled back`() {
        val current = commitOverCurrentData()
        val locations = BackupLocations.of(io.github.tobinstultiens.setsmith.core.data.db.context)
        // Changed between the commit and the start, for example by a storage fault.
        locations.stagedDatabase.appendBytes(ByteArray(16))

        val app = TestApp()
        assertEquals(RestoreInstaller.Outcome.ROLLED_BACK, app.installOutcome)
        runBlocking {
            assertEquals(current, app.snapshot())
            assertTrue(app.backups.takeFailedRestore())
            app.stop()
        }
    }

    @Test
    fun `the install runs only once per process`() {
        commitOverCurrentData()
        val installer = RestoreInstaller(BackupLocations.of(io.github.tobinstultiens.setsmith.core.data.db.context))
        assertEquals(RestoreInstaller.Outcome.INSTALLED, installer.installPendingRestore())
        assertEquals(RestoreInstaller.Outcome.NOTHING_PENDING, installer.installPendingRestore())
    }

    /** Stands for the process being killed: an [Error] the installer does not catch. */
    private class SimulatedDeath : Error("process killed")

    /** Counts renames; throws [failure] at rename number [failAt], and dies at the next one if asked to. */
    private class CountingMover(
        private val failAt: Int = 0,
        private val failure: () -> Throwable = { IOException() },
        private val dieAfterFailure: Boolean = false,
    ) : FileMover {
        var calls = 0
            private set

        override fun move(
            from: File,
            to: File,
        ) {
            calls++
            if (calls == failAt) throw failure()
            if (dieAfterFailure && calls == failAt + 1) throw SimulatedDeath()
            FileMover.Atomic.move(from, to)
        }
    }
}
