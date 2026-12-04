package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.repository.RoomMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupManifest
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import kotlinx.coroutines.Dispatchers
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
 * Goals of body tracker measurements (BDY-02, schema version 15) through a restore, the way `RestoreMigrationTest`
 * restores every older version: a database made from the exported schema of that version, packed with that version in
 * its manifest, restored and migrated. A backup from before version 15 keeps its measurements and entries and every
 * measurement reads as "no goal"; a backup at version 15 keeps each goal as stored with its start value, a goal kind
 * this version does not know, or a specific value without a valid number, reads as no goal instead of failing the
 * list, and a start value that is not a valid entry value reads as none.
 */
@RunWith(AndroidJUnit4::class)
class RestoreMeasurementGoalTest {
    /** The schema version that added the goals of body tracker measurements. */
    private val measurementGoalVersion = 15

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a backup from before measurement goals has none, a later one keeps its goals`() =
        runBlocking {
            for (version in measurementGoalVersion - 1..SetsmithDatabase.VERSION) {
                restoresMeasurementGoals(version)
            }
        }

    private suspend fun restoresMeasurementGoals(version: Int) {
        val withGoals = version >= measurementGoalVersion
        val backup = backupAtVersion(version) { if (withGoals) insertGoals(it) }
        wipeAppData()
        val app = TestApp()
        assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
        assertTrue(app.backups.commitRestore())
        app.stop()

        val restored = TestApp()
        assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
        val repository =
            RoomMeasurementRepository(
                restored.database.measurementDao(),
                restored.database.measurementEntryDao(),
                Dispatchers.IO,
            )
        val measurements = repository.observeMeasurements().first()
        assertEquals(
            "version $version",
            listOf("Body Weight", "Body Fat", "Resting pulse", "Waist", "Arm"),
            measurements.map { it.name },
        )
        val expected =
            if (withGoals) {
                listOf(
                    MeasurementGoal.Decrease,
                    MeasurementGoal.SpecificValue(15.5, start = 18.0),
                    MeasurementGoal.None,
                    MeasurementGoal.None,
                    MeasurementGoal.SpecificValue(41.0, start = null),
                )
            } else {
                List(5) { MeasurementGoal.None }
            }
        assertEquals("version $version", expected, measurements.map { it.goal })
        assertEquals(listOf(81.2, 81.5), repository.observeEntries(1).first().map { it.value })
        // The restored measurements take a goal like any other, starting from their latest entry (52 bpm).
        assertTrue(repository.setGoal(3, MeasurementGoal.SpecificValue(50.0)))
        assertEquals(
            MeasurementGoal.SpecificValue(50.0, start = 52.0),
            repository.observeMeasurements().first()[2].goal,
        )
        restored.stop()
    }

    /**
     * Goals as version 15 stores them, with an unknown kind (3), a specific value without its number (4) and one with a
     * start value that no entry can have (5).
     */
    private fun insertGoals(connection: SQLiteConnection) {
        connection.execSQL("UPDATE measurement SET goal_kind = 'decrease' WHERE id = 1")
        connection.execSQL(
            "UPDATE measurement SET goal_kind = 'value', goal_value = 15.5, goal_start = 18.0 WHERE id = 2",
        )
        connection.execSQL("UPDATE measurement SET goal_kind = 'stone', goal_value = 3.0 WHERE id = 3")
        connection.execSQL("UPDATE measurement SET goal_kind = 'value', goal_value = NULL WHERE id = 4")
        connection.execSQL("UPDATE measurement SET goal_kind = 'value', goal_value = 41.0, goal_start = 0 WHERE id = 5")
    }

    /** A backup file of a database at [version] with five measurements and three entries, changed by [extra]. */
    private suspend fun backupAtVersion(
        version: Int,
        extra: (SQLiteConnection) -> Unit,
    ): File {
        val databaseFile = folder.root.resolve("v$version.db")
        val helper =
            MigrationTestHelper(
                instrumentation = InstrumentationRegistry.getInstrumentation(),
                file = databaseFile,
                driver = AndroidSQLiteDriver(),
                databaseClass = SetsmithDatabase::class,
            )
        helper.createDatabase(version).use { connection ->
            connection.execSQL(
                "INSERT INTO measurement (id, name, unit, custom_unit, built_in, is_enabled, position) VALUES " +
                    "(1, 'Body Weight', 'weight', '', 'BODY_WEIGHT', 1, 0), " +
                    "(2, 'Body Fat', '%', '', 'BODY_FAT', 1, 1), " +
                    "(3, 'Resting pulse', 'custom', 'bpm', NULL, 1, 2), " +
                    "(4, 'Waist', 'length', '', 'WAIST', 0, 3), " +
                    "(5, 'Arm', 'cm', '', NULL, 1, 4)",
            )
            connection.execSQL(
                "INSERT INTO measurement_entry (measurement_id, date_time, value, comment) VALUES " +
                    "(1, '2026-01-15T07:30', 81.5, 'morning'), (1, '2026-01-16T07:30', 81.2, ''), " +
                    "(3, '2026-01-16T07:31', 52, '')",
            )
            extra(connection)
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
                    BackupArchive.SETTINGS_ENTRY to ByteArray(0),
                ),
            )
        }
    }
}
