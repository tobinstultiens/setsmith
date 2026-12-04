package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.repository.RoomMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The migration from schema version 14 to 15 (BDY-02): the goal columns of `measurement`. It only adds: every table of
 * a populated version 14 installation (body tracker entries, plates, goals, routines, supersets) keeps every row and
 * value, `measurement` gains only the three columns and every measurement reads as "no goal", the triggers of versions 8
 * and 12 are still there and still work, and the record stamp in the file header stays; on the framework driver and on
 * the bundled driver the app ships. A new installation ends with exactly the same schema.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration14To15Test {
    private val databaseName = "migration-14-15.db"

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = context.getDatabasePath(databaseName),
            driver = AndroidSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    /** The same harness on the bundled SQLite driver the app ships (its host build), on a file of its own. */
    @get:Rule
    val bundledHelper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = context.getDatabasePath("migration-14-15-bundled.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    private suspend fun migratesAndKeepsEveryRow(helper: MigrationTestHelper) {
        val before =
            helper.createDatabase(14).use { connection ->
                connection.fillLikeAVersion14Installation()
                version14Tables.associateWith { connection.dump(it) }
            }
        assertEquals(5, before.getValue("measurement").size)
        assertEquals(10, before.getValue("measurement_entry").size)
        assertEquals(3, before.getValue(PLATE_TABLE).size)
        assertEquals(2, before.getValue(GOAL_TABLE).size)

        helper.runMigrationsAndValidate(15, ALL_MIGRATIONS).use { connection ->
            assertEquals(dataTables, connection.tableNames())
            // Every table of version 14 but `measurement` is kept exactly as it was, the entries included.
            (version14Tables - "measurement").forEach { table ->
                assertEquals(table, before.getValue(table), connection.dump(table))
            }
            // `measurement` keeps every row and value and gains three columns: no goal, no value, no start value.
            val measurements = connection.dump("measurement")
            assertEquals(before.getValue("measurement"), measurements.map { it.dropLast(3) })
            assertEquals(setOf(listOf("none", "null", "null")), measurements.map { it.takeLast(3) }.toSet())
            assertEquals(
                listOf("goal_kind", "goal_value", "goal_start"),
                connection.columnNames("measurement").takeLast(3),
            )
            assertEquals(currentTriggers, connection.triggerNames())
            // The record stamp in the file header is untouched.
            assertEquals(RECORD_MARKS_STAMP.toLong(), connection.firstLong("PRAGMA application_id"))
            assertEquals(15L, connection.firstLong("PRAGMA user_version"))
            assertEquals(-1L, connection.firstLong("PRAGMA foreign_key_check"))
            assertTheTriggersStillWork(connection)
        }
    }

    /**
     * A workout superset member whose last set of the day is deleted leaves, and the superset dissolves; a routine
     * superset member deleted leaves, and that superset dissolves too.
     */
    private fun assertTheTriggersStillWork(connection: SQLiteConnection) {
        val members = connection.longs("SELECT exercise_id FROM superset_exercise WHERE superset_id = 1 ORDER BY 1")
        assertEquals(2, members.size)
        connection.execSQL("DELETE FROM workout_set WHERE date = '2026-02-03' AND exercise_id = ${members[0]}")
        assertEquals(0, connection.count("superset_exercise"))
        assertEquals(0, connection.count("superset"))

        val routineMembers = connection.longs("SELECT routine_exercise_id FROM routine_superset_exercise ORDER BY 1")
        connection.execSQL("DELETE FROM routine_exercise WHERE id = ${routineMembers[0]}")
        assertEquals(0, connection.count("routine_superset_exercise"))
        assertEquals(0, connection.count("routine_superset"))
    }

    @Test
    fun version14WithBodyEntriesMigratesTo15AndKeepsEveryRow() = runTest { migratesAndKeepsEveryRow(helper) }

    @Test
    fun theMigrationTo15RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest { migratesAndKeepsEveryRow(bundledHelper) }

    @Test
    fun aFreshInstallAndAnUpgradedOneHaveTheSameSchemaAndTheUpgradedOneTakesGoals() =
        runTest {
            helper.createDatabase(14).use { it.fillLikeAVersion14Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install-15.db")
            val stored: Map<String, List<List<String>>>
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                assertEquals(currentTriggers, upgraded.schema().filter { it[0] == "trigger" }.map { it[1] })
                val measurements =
                    RoomMeasurementRepository(upgraded.measurementDao(), upgraded.measurementEntryDao(), Dispatchers.IO)
                val all = measurements.observeMeasurements().first()
                assertEquals(
                    listOf("Body Weight", "Body Fat", "Resting pulse", "Waist", "Backpack"),
                    all.map { it.name },
                )
                assertTrue(all.all { it.goal == MeasurementGoal.None })
                // A new installation's built-ins have no goal either.
                val freshMeasurements =
                    RoomMeasurementRepository(fresh.measurementDao(), fresh.measurementEntryDao(), Dispatchers.IO)
                assertTrue(freshMeasurements.observeMeasurements().first().all { it.goal == MeasurementGoal.None })

                // The goal entries of body weight: the first, the one before the latest and the latest, where two
                // were entered in the same minute (the one added last is the latest).
                val bodyWeight = measurements.observeTrackedMeasurements().first().first()
                assertEquals(81.5, bodyWeight.firstEntry!!.value, 0.0)
                assertEquals(82.1, bodyWeight.previousEntry!!.value, 0.0)
                assertEquals(82.0, bodyWeight.latestEntry!!.value, 0.0)
                val pulse = measurements.observeTrackedMeasurements().first().single { it.measurement.id == 3L }
                assertEquals(pulse.latestEntry, pulse.firstEntry)
                assertNull(pulse.previousEntry)

                // The upgraded file takes goals on the measurements it already had; a specific value starts from the
                // latest entry the migrated rows hold (waist: 86.36 cm on 20 January).
                assertTrue(measurements.setGoal(1, MeasurementGoal.Decrease))
                assertTrue(measurements.setGoal(4, MeasurementGoal.SpecificValue(81.28)))
                assertEquals(
                    listOf(MeasurementGoal.Decrease, MeasurementGoal.SpecificValue(81.28, start = 86.36)),
                    measurements
                        .observeMeasurements()
                        .first()
                        .filter { it.id in listOf(1L, 4L) }
                        .map { it.goal },
                )
                assertEquals(emptyList<String>(), upgraded.pragmaRows("PRAGMA foreign_key_check"))
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }

            // Two more app starts: the goals stay and no migration runs again.
            repeat(2) {
                val reopened = fileDatabase(databaseName)
                try {
                    assertEquals(stored, reopened.dumpAll())
                } finally {
                    reopened.close()
                }
            }
        }

    private fun SQLiteConnection.triggerNames(): List<String> =
        prepare("SELECT name FROM sqlite_master WHERE type = 'trigger' ORDER BY name").use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    private fun SQLiteConnection.columnNames(table: String): List<String> =
        prepare("PRAGMA table_info($table)").use { statement ->
            buildList { while (statement.step()) add(statement.getText(1)) }
        }

    private fun SQLiteConnection.longs(sql: String): List<Long> =
        prepare(sql).use { statement -> buildList { while (statement.step()) add(statement.getLong(0)) } }

    /** The first value of [sql], or -1 when it gives no row. */
    private fun SQLiteConnection.firstLong(sql: String): Long =
        prepare(sql).use { statement -> if (statement.step()) statement.getLong(0) else -1L }
}
