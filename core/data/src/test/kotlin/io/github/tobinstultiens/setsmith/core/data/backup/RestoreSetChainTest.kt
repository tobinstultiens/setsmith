package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.marksAreCurrent
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupManifest
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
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
import java.time.LocalDate

/**
 * Effort, drop sets, planned targets and planned sets (EFF-01, schema version 16) through a restore, the way
 * `RestoreMigrationTest` restores every older version. A backup from version 15 restores with every set done, without
 * effort, plan or drop, and every predefined set without a plan. A backup at version 16 keeps each set's state (done or
 * planned), effort, plan, drop chain and drop percentage, and each predefined set's range, target effort and drops; a
 * stored value outside the limits (an effort of 15, a broken list of drops) reads as none instead of failing the list.
 * The restore rebuilds the record marks, and drops and planned sets hold none.
 */
@RunWith(AndroidJUnit4::class)
class RestoreSetChainTest {
    /** The schema version that added effort, drops, plans and planned sets. */
    private val chainVersion = 16

    private val day = LocalDate.of(2026, 1, 15)
    private val plannedDay = day.plusDays(1)

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a backup from before effort and drops restores every set done, a later one keeps them`() =
        runBlocking {
            for (version in chainVersion - 1..SetsmithDatabase.VERSION) {
                restoresSetChains(version)
            }
        }

    private suspend fun restoresSetChains(version: Int) {
        val withChains = version >= chainVersion
        val backup = backupAtVersion(version) { if (withChains) insertChains(it) else insertPlainSets(it) }
        wipeAppData()
        val app = TestApp()
        assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
        assertTrue(app.backups.commitRestore())
        app.stop()

        val restored = TestApp()
        assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
        val database = restored.database
        val workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        val predefined = RoomPredefinedSetRepository(database.routineDao(), Dispatchers.IO).observePredefinedSets(9)
        val sets = workouts.observeSetsOn(day).first()
        assertTrue(database.marksAreCurrent())
        if (withChains) {
            assertEquals(
                "version $version",
                listOf(
                    listOf(1L, SetType.NORMAL, null, Effort.of(9), false, true),
                    listOf(2L, SetType.DROP, 1L, null, false, false),
                    // An effort outside 6 to 10 reads as none.
                    listOf(5L, SetType.NORMAL, null, null, false, true),
                ),
                sets.map { listOf(it.id, it.setType, it.parentSetId, it.effort, it.isPlanned, it.isPersonalRecord) },
            )
            assertEquals(SetPlan(RepRange.of(8, 12), Effort.of(8)), sets[0].plan)
            assertEquals(70, sets[1].dropPercent)
            // The planned chain is kept planned, and its day is not a workout but is not empty either.
            val planned = workouts.observeSetsOn(plannedDay).first()
            assertEquals(listOf(true, true), planned.map { it.isPlanned })
            assertEquals(listOf(null, 3L), planned.map { it.parentSetId })
            assertEquals(listOf(false, false), planned.map { it.isPersonalRecord })
            assertEquals(setOf(day), workouts.getWorkoutDates())
            assertEquals(setOf(day, plannedDay), workouts.getDatesWithSets())
            assertEquals(
                listOf(
                    PredefinedSetPlan(12, Effort.of(8), PlannedDrops.of(listOf(70, 50))!!),
                    // Broken drops read as none.
                    PredefinedSetPlan(null, null, PlannedDrops.None),
                ),
                predefined.first().map { it.plan },
            )
        } else {
            assertEquals(listOf(100.0, 60.0), sets.map { it.weightKg })
            assertTrue(sets.all { !it.isPlanned && it.effort == null && it.plan == SetPlan.None })
            assertTrue(sets.all { it.setType == SetType.NORMAL && it.dropPercent == null })
            assertTrue(sets.all { it.isPersonalRecord })
            assertEquals(workouts.getWorkoutDates(), workouts.getDatesWithSets())
            assertTrue(predefined.first().all { it.plan == PredefinedSetPlan.None })
        }
        restored.stop()
    }

    /** Two done sets and two predefined sets, as any version before 16 can store them. */
    private fun insertPlainSets(connection: SQLiteConnection) {
        connection.execSQL(
            "INSERT INTO workout_set (id, exercise_id, date, set_order, weight_kg, reps) VALUES " +
                "(1, 7, '$day', 1, 100, 5), (5, 7, '$day', 2, 60, 8)",
        )
        connection.execSQL(
            "INSERT INTO predefined_set (id, routine_exercise_id, position, weight_kg, reps) VALUES " +
                "(20, 9, 0, 100, 8), (21, 9, 1, 60, 10)",
        )
    }

    /**
     * Sets as version 16 stores them: a done set with effort and a plan and its drop, a set with an effort outside the
     * limits, and on the next day a planned set with its planned drop; a predefined set with a range, effort and
     * drops, and one with drops that break the limits.
     */
    private fun insertChains(connection: SQLiteConnection) {
        connection.execSQL(
            "INSERT INTO workout_set (id, exercise_id, date, set_order, weight_kg, reps, set_type, parent_set_id, " +
                "effort, plan_reps_min, plan_reps_max, plan_effort, drop_percent, is_planned) VALUES " +
                "(1, 7, '$day', 1, 100, 5, 'NORMAL', NULL, 9, 8, 12, 8, NULL, 0), " +
                "(2, 7, '$day', 2, 70, 5, 'DROP', 1, NULL, NULL, NULL, NULL, 70, 0), " +
                "(5, 7, '$day', 3, 60, 8, 'NORMAL', NULL, 15, NULL, NULL, NULL, NULL, 0), " +
                "(3, 7, '$plannedDay', 1, 120, 5, 'NORMAL', NULL, NULL, NULL, NULL, 9, NULL, 1), " +
                "(4, 7, '$plannedDay', 2, 84, 5, 'DROP', 3, NULL, NULL, NULL, NULL, 70, 1)",
        )
        connection.execSQL(
            "INSERT INTO predefined_set " +
                "(id, routine_exercise_id, position, weight_kg, reps, reps_max, effort, drops) VALUES " +
                "(20, 9, 0, 100, 8, 12, 8, '70,50'), (21, 9, 1, 60, 10, NULL, NULL, '70,x')",
        )
    }

    /** A backup file of a database at [version] with an exercise in a routine, changed by [extra]. */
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
            connection.execSQL("INSERT INTO category (id, name, color) VALUES (3, 'Legacy Chest', -1)")
            connection.execSQL(
                "INSERT INTO exercise (id, name, category_id, type) VALUES (7, 'Legacy Bench', 3, 'WEIGHT_AND_REPS')",
            )
            connection.execSQL("INSERT INTO routine (id, name) VALUES (2, 'Legacy split')")
            connection.execSQL("INSERT INTO routine_day (id, routine_id, name, position) VALUES (5, 2, 'A', 0)")
            connection.execSQL(
                "INSERT INTO routine_exercise (id, routine_day_id, exercise_id, position) VALUES (9, 5, 7, 0)",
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
