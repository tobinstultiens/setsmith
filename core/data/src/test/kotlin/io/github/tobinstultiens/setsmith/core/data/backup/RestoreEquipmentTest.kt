package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupManifest
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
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
 * Equipment (EQP-01) and backups. A restore runs the registered migrations while the backup is checked
 * (`RestoreStager`), so a backup made before version 18 gets what an update gives an installed app: the library's
 * equipment by exact name, the guess for the rest (and a version 16 backup first gets the larger library, with its
 * equipment). A backup made at version 18 is installed as it is: its equipment is kept, also where it differs from the
 * library's.
 */
@RunWith(AndroidJUnit4::class)
class RestoreEquipmentTest {
    /** The schema version that added equipment. */
    private val equipmentVersion = 18

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a backup from before version 18 gets the equipment on restore, a later one keeps its own`() =
        runBlocking {
            for (version in equipmentVersion - 2..SetsmithDatabase.VERSION) {
                restoresEquipment(version)
            }
        }

    private suspend fun restoresEquipment(version: Int) {
        val backup = backupAtVersion(version)
        wipeAppData()
        val app = TestApp()
        val preparation = app.backups.prepareRestore(backup.absolutePath)
        assertTrue(preparation is RestorePreparation.Ready)
        assertEquals(version < equipmentVersion, (preparation as RestorePreparation.Ready).summary.needsMigration)
        assertTrue(app.backups.commitRestore())
        app.stop()

        val restored = TestApp()
        assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
        val equipment =
            RoomExerciseRepository(restored.database.exerciseDao(), Dispatchers.IO)
                .observeExercises()
                .first()
                .associate { it.name to it.equipment }
        if (version < equipmentVersion) {
            assertEquals("version $version", setOf(Equipment.MACHINE, Equipment.CABLE), equipment["Lat Pulldown"])
            assertEquals("version $version", setOf(Equipment.KETTLEBELL), equipment["Kettlebell Halo"])
            assertEquals("version $version", emptySet<Equipment>(), equipment["Stretching"])
        } else {
            assertEquals("version $version", emptySet<Equipment>(), equipment["Lat Pulldown"])
            assertEquals("version $version", emptySet<Equipment>(), equipment["Kettlebell Halo"])
            assertEquals("version $version", setOf(Equipment.BODYWEIGHT), equipment["Stretching"])
        }
        if (version < equipmentVersion - 1) {
            // The larger library (version 17) comes first, with its equipment.
            assertEquals(setOf(Equipment.MACHINE), equipment["Machine Row"])
            assertEquals(setOf(Equipment.DUMBBELL, Equipment.KETTLEBELL), equipment["Renegade Row"])
        } else {
            assertEquals(listOf("Kettlebell Halo", "Lat Pulldown", "Stretching"), equipment.keys.toList())
        }
        restored.stop()
    }

    /**
     * A backup file of a database at [version] with a library exercise, an own exercise whose name names equipment and
     * one whose name names none; at version 18 the first two have none and the third has bodyweight.
     */
    private suspend fun backupAtVersion(version: Int): File {
        val databaseFile = folder.root.resolve("v$version.db")
        val helper =
            MigrationTestHelper(
                instrumentation = InstrumentationRegistry.getInstrumentation(),
                file = databaseFile,
                driver = AndroidSQLiteDriver(),
                databaseClass = SetsmithDatabase::class,
            )
        helper.createDatabase(version).use { connection -> fill(connection, version) }
        assertEquals(version, SqliteHeader.userVersion(databaseFile))
        val manifest =
            BackupManifest(
                format = BackupRules.FORMAT,
                formatVersion = BackupRules.FORMAT_VERSION,
                schemaVersion = version,
                appVersion = "0.0.$version",
                createdAt = Instant.parse("2026-12-01T08:00:00Z"),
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

    private fun fill(
        connection: SQLiteConnection,
        version: Int,
    ) {
        connection.execSQL("INSERT INTO category (id, name, color, position) VALUES (3, 'Back', -1, 0)")
        connection.execSQL("INSERT INTO category (id, name, color, position) VALUES (4, 'Mobility', -1, 1)")
        connection.execSQL(
            "INSERT INTO exercise (id, name, category_id, type) VALUES " +
                "(7, 'Lat Pulldown', 3, 'WEIGHT_AND_REPS'), (8, 'Kettlebell Halo', 3, 'WEIGHT_AND_REPS'), " +
                "(9, 'Stretching', 4, 'TIME')",
        )
        if (version >= equipmentVersion) {
            connection.execSQL("UPDATE exercise SET equipment = 'bodyweight' WHERE id = 9")
        }
        // Everything into the main file, so the file alone is the whole database.
        connection.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
    }
}
