package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The migration from schema version 10 to 11 (RTN-02): the table `predefined_set`. It is additive: every existing row
 * of a populated installation with routines keeps every value, no predefined set exists afterwards, the three triggers
 * of version 8 are still there and still work, and the record stamp in the file header stays; on the framework driver
 * and on the bundled driver the app ships. A new installation ends with exactly the same schema, and the new table's
 * foreign key deletes a routine exercise's sets with it.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration10To11Test {
    private val databaseName = "migration-10-11.db"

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
            file = context.getDatabasePath("migration-10-11-bundled.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    private val version8Triggers =
        listOf(
            "superset_dissolves_below_two",
            "superset_exercise_leaves_with_last_set",
            "superset_exercise_leaves_with_moved_set",
        )

    private suspend fun migratesAndKeepsEveryRow(helper: MigrationTestHelper) {
        val before =
            helper.createDatabase(10).use { connection ->
                connection.fillLikeAVersion10Installation()
                version10Tables.associateWith { connection.dump(it) }
            }
        assertTrue(before.getValue("workout_set").size > 20)
        assertEquals(2, before.getValue("routine").size)
        assertEquals(4, before.getValue("routine_day").size)
        assertEquals(10, before.getValue("routine_exercise").size)
        assertEquals(listOf("1"), before.getValue("superset").map { it[5] })

        helper.runMigrationsAndValidate(11, ALL_MIGRATIONS).use { connection ->
            assertEquals(dataTables, connection.tableNames())
            // Every table of version 10 is kept exactly as it was, the routines included.
            version10Tables.forEach { table -> assertEquals(table, before.getValue(table), connection.dump(table)) }
            assertEquals(0, connection.count(PREDEFINED_SET_TABLE))
            assertEquals(
                listOf(
                    "id",
                    "routine_exercise_id",
                    "position",
                    "weight_kg",
                    "reps",
                    "distance_m",
                    "distance_unit",
                    "duration_s",
                ),
                connection.columnNames(PREDEFINED_SET_TABLE),
            )
            assertEquals(version8Triggers, connection.triggerNames())
            // The record stamp in the file header is untouched.
            assertEquals(RECORD_MARKS_STAMP.toLong(), connection.firstLong("PRAGMA application_id"))
            assertEquals(11L, connection.firstLong("PRAGMA user_version"))
            assertEquals(-1L, connection.firstLong("PRAGMA foreign_key_check"))
            assertTheTriggersStillWork(connection)
        }
    }

    /** A member whose last set of the day is deleted leaves its superset, which dissolves with one member left. */
    private fun assertTheTriggersStillWork(connection: SQLiteConnection) {
        val members = connection.longs("SELECT exercise_id FROM superset_exercise WHERE superset_id = 1 ORDER BY 1")
        assertEquals(2, members.size)
        connection.execSQL("DELETE FROM workout_set WHERE date = '2026-02-03' AND exercise_id = ${members[0]}")
        assertEquals(0, connection.count("superset_exercise"))
        assertEquals(0, connection.count("superset"))
    }

    @Test
    fun version10WithRoutinesMigratesTo11AndKeepsEveryRow() = runTest { migratesAndKeepsEveryRow(helper) }

    @Test
    fun theMigrationTo11RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest { migratesAndKeepsEveryRow(bundledHelper) }

    @Test
    fun aFreshInstallAndAnUpgradedOneHaveTheSameSchemaAndKeepPredefinedSetsAcrossAppStarts() =
        runTest {
            helper.createDatabase(10).use { it.fillLikeAVersion10Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install-11.db")
            val stored: Map<String, List<List<String>>>
            val squat = PredefinedSetValues(weightKg = 100.0)
            val run = PredefinedSetValues(distanceMetres = 5000.0, distanceUnit = DistanceUnit.KILOMETRES)
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                assertEquals(version8Triggers, upgraded.schema().filter { it[0] == "trigger" }.map { it[1] })
                // Predefined sets are written to and read from the routines the upgraded file already had.
                val routines = RoomRoutineRepository(upgraded.routineDao(), Dispatchers.IO)
                val sets = RoomPredefinedSetRepository(upgraded.routineDao(), Dispatchers.IO)
                val lowerDay =
                    routines
                        .observeDays(1)
                        .first()
                        .single { it.day.name == "Lower" }
                        .day.id
                val (squatEntry, _, runEntry) = routines.observeDayExercises(lowerDay).first()
                sets.addPredefinedSet(squatEntry.id, squat)
                sets.addPredefinedSet(squatEntry.id, PredefinedSetValues.Blank)
                sets.addPredefinedSet(runEntry.id, run)
                assertEquals(
                    listOf(squat, PredefinedSetValues.Blank, run),
                    sets.observeDayPredefinedSets(lowerDay).first().map(PredefinedSet::values),
                )
                assertEquals(emptyList<String>(), upgraded.pragmaRows("PRAGMA foreign_key_check"))
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }
            assertEquals(3, stored.getValue(PREDEFINED_SET_TABLE).size)

            // Two more app starts: the rows stay and no migration runs again; then the copied routine's delete
            // leaves the first routine's sets, and its own delete takes them with it.
            repeat(2) {
                val reopened = fileDatabase(databaseName)
                try {
                    assertEquals(stored, reopened.dumpAll())
                } finally {
                    reopened.close()
                }
            }
            val reopened = fileDatabase(databaseName)
            try {
                val routines = RoomRoutineRepository(reopened.routineDao(), Dispatchers.IO)
                val copy = routines.getRoutineContents(2)!!
                assertEquals(RoutineDeletion.Deleted(copy), routines.deleteRoutine(2, copy))
                assertEquals(3, reopened.dumpAll().getValue(PREDEFINED_SET_TABLE).size)
                val original = RoutineContents(dayCount = 2, exerciseCount = 5)
                assertEquals(RoutineDeletion.Deleted(original), routines.deleteRoutine(1, original))
                assertEquals(emptyList<List<String>>(), reopened.dumpAll().getValue(PREDEFINED_SET_TABLE))
            } finally {
                reopened.close()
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
