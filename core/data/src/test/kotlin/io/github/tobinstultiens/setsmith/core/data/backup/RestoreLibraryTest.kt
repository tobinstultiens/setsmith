package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupManifest
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant

/**
 * The larger built-in exercise library (LIB-01) and backups. A restore runs the registered migrations while the backup
 * is checked (`RestoreStager`), so a backup from before version 17 gets what an update gives an installed app, once:
 * Forearms and Glutes after its own categories, and the list's exercises for the categories it has under the list's
 * names (here its own "Legs", where its own "goblet squat" keeps the list's Goblet Squat out), and nothing for the
 * ones it lacks (it has no Chest, so no chest exercise is added). A backup at version 17 is installed as it is:
 * nothing is added, so library exercises deleted before it was made stay deleted.
 */
@RunWith(AndroidJUnit4::class)
class RestoreLibraryTest {
    /** The schema version whose migration adds the larger library. */
    private val libraryVersion = 17

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a backup from before the larger library gets it once, a later one keeps exactly its own exercises`() =
        runBlocking {
            for (version in libraryVersion - 1..SetsmithDatabase.VERSION) {
                restoresLibrary(version)
            }
        }

    private suspend fun restoresLibrary(version: Int) {
        val backup = backupAtVersion(version)
        wipeAppData()
        val app = TestApp()
        val preparation = app.backups.prepareRestore(backup.absolutePath)
        assertTrue(preparation is RestorePreparation.Ready)
        // A later migration (equipment, version 18) also runs on a backup made at the library's version.
        assertEquals(
            version < SetsmithDatabase.VERSION,
            (preparation as RestorePreparation.Ready).summary.needsMigration,
        )
        assertTrue(app.backups.commitRestore())
        app.stop()

        val restored = TestApp()
        assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
        val categories =
            restored.database
                .categoryDao()
                .observeAll()
                .first()
        val exercises =
            restored.database
                .exerciseDao()
                .observeAll()
                .first()
        val perCategory = exercises.groupingBy { exercise -> categories.single { it.id == exercise.categoryId }.name }
        if (version < libraryVersion) {
            assertEquals(listOf("Forearms", "Glutes", "Legacy Chest", "Legs"), categories.map { it.name })
            // After the backup's own categories in the manual order.
            assertEquals(
                listOf(2, 3),
                categories.filter { it.name in listOf("Forearms", "Glutes") }.map { it.position },
            )
            assertEquals(
                mapOf("Forearms" to 7, "Glutes" to 8, "Legacy Chest" to 1, "Legs" to 22),
                perCategory.eachCount(),
            )
            assertEquals(1, exercises.count { it.name.trim().equals("goblet squat", ignoreCase = true) })
        } else {
            assertEquals("version $version", listOf("Legacy Chest", "Legs"), categories.map { it.name })
            assertEquals(listOf("goblet squat", "Legacy Bench"), exercises.map { it.name })
        }
        restored.stop()
    }

    /** A backup file of a database at [version] with two categories of its own, one named as a library category. */
    private suspend fun backupAtVersion(version: Int): File {
        val databaseFile = folder.root.resolve("v$version.db")
        val helper =
            MigrationTestHelper(
                instrumentation = InstrumentationRegistry.getInstrumentation(),
                file = databaseFile,
                driver = AndroidSQLiteDriver(),
                databaseClass = SetsmithDatabase::class,
            )
        helper.createDatabase(version).use { connection -> fill(connection) }
        assertEquals(version, SqliteHeader.userVersion(databaseFile))
        val manifest =
            BackupManifest(
                format = BackupRules.FORMAT,
                formatVersion = BackupRules.FORMAT_VERSION,
                schemaVersion = version,
                appVersion = "0.0.$version",
                createdAt = Instant.parse("2026-06-01T08:00:00Z"),
            )
        return folder.newFile("v$version.setsmith").also { file ->
            writeArchive(
                file,
                BackupArchive.encodeManifest(manifest),
                mapOf(
                    BackupArchive.DATABASE_ENTRY to databaseFile.readBytes(),
                    BackupArchive.SETTINGS_ENTRY to ByteArray(0),
                ),
            )
        }
    }

    private fun fill(connection: SQLiteConnection) {
        connection.execSQL("INSERT INTO category (id, name, color, position) VALUES (3, 'Legacy Chest', -1, 0)")
        connection.execSQL("INSERT INTO category (id, name, color, position) VALUES (4, 'Legs', -1, 1)")
        connection.execSQL(
            "INSERT INTO exercise (id, name, category_id, type) VALUES " +
                "(7, 'Legacy Bench', 3, 'WEIGHT_AND_REPS'), (8, 'goblet squat', 4, 'WEIGHT_AND_REPS')",
        )
        // Everything into the main file, so the file alone is the whole database.
        connection.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
    }
}
