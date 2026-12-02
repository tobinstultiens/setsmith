package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.day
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
 * A backup made by an older app version is restored through Room's registered migrations.
 *
 * For every schema version from the first up to the app's own, a database is created from the exported
 * schema in `core/data/schemas` (exactly what that app version wrote), filled with rows, packed into a
 * backup file with that version in its manifest, and restored. While the app is at version 1 this covers
 * version 1 only, through the same path; every later schema version is covered as soon as its schema
 * JSON and migration exist.
 */
@RunWith(AndroidJUnit4::class)
class RestoreMigrationTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a backup from every exported schema version is restored and migrated to the current one`() =
        runBlocking {
            for (version in BackupRules.FIRST_SCHEMA_VERSION..SetsmithDatabase.VERSION) {
                val backup = backupAtVersion(version)

                wipeAppData()
                val app = TestApp()
                val preparation = app.backups.prepareRestore(backup.absolutePath)
                assertTrue("version $version: $preparation", preparation is RestorePreparation.Ready)
                assertEquals(
                    version < SetsmithDatabase.VERSION,
                    (preparation as RestorePreparation.Ready).summary.needsMigration,
                )
                assertTrue(app.backups.commitRestore())
                app.stop()

                val restored = TestApp()
                assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
                val database = restored.database
                assertEquals(
                    listOf("Legacy Chest"),
                    database
                        .categoryDao()
                        .observeAll()
                        .first()
                        .map { it.name },
                )
                assertEquals("Legacy Bench", database.exerciseDao().getById(7)!!.name)
                val sets = database.workoutSetDao().observeByDate(day).first()
                assertEquals(listOf(80.0, 85.0), sets.map { it.weightKg })
                assertEquals(
                    "Old comment",
                    database
                        .workoutCommentDao()
                        .observe(day)
                        .first()!!
                        .comment,
                )
                // Room opened the restored file at the app's version without falling back to an empty database.
                assertEquals(SetsmithDatabase.VERSION, SqliteHeader.userVersion(restored.locations.databaseFile))
                restored.stop()
            }
        }

    /** A backup file whose database was created from the exported schema of [version]. */
    private suspend fun backupAtVersion(version: Int): File {
        val databaseFile = folder.root.resolve("v$version.db")
        val helper =
            MigrationTestHelper(
                instrumentation = InstrumentationRegistry.getInstrumentation(),
                file = databaseFile,
                driver = AndroidSQLiteDriver(),
                databaseClass = SetsmithDatabase::class,
            )
        helper.createDatabase(version).use { connection ->
            connection.execSQL("INSERT INTO category (id, name, color) VALUES (3, 'Legacy Chest', -1)")
            connection.execSQL(
                "INSERT INTO exercise (id, name, category_id, type) VALUES (7, 'Legacy Bench', 3, 'WEIGHT_AND_REPS')",
            )
            connection.execSQL(
                "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps) VALUES " +
                    "(7, '$day', 1, 80, 8), (7, '$day', 2, 85, 6)",
            )
            connection.execSQL("INSERT INTO workout_comment (date, comment) VALUES ('$day', 'Old comment')")
            // Everything into the main file, so the file alone is the whole database.
            connection.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
        }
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
                    // Settings never stored: an empty settings file.
                    BackupArchive.SETTINGS_ENTRY to ByteArray(0),
                ),
            )
        }
    }
}
