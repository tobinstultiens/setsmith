package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPlateRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The migration from schema version 13 to 14 (TLS-03): the exercise's bar weight column and the table `plate` with the
 * default plates. It only adds: every table of a populated version 13 installation (routines, predefined sets,
 * supersets of both kinds, goals) keeps every row and value, `exercise` gains only the new column and every exercise
 * reads it as "default bar", the triggers of versions 8 and 12 are still there and still work, and the record stamp in
 * the file header stays; on the framework driver and on the bundled driver the app ships. A new installation ends with
 * exactly the same schema and the same default plates, row for row.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration13To14Test {
    private val databaseName = "migration-13-14.db"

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
            file = context.getDatabasePath("migration-13-14-bundled.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    private suspend fun migratesAndKeepsEveryRow(helper: MigrationTestHelper) {
        val before =
            helper.createDatabase(13).use { connection ->
                connection.fillLikeAVersion13Installation()
                version13Tables.associateWith { connection.dump(it) }
            }
        assertTrue(before.getValue("workout_set").size > 20)
        assertEquals(2, before.getValue(GOAL_TABLE).size)
        assertEquals(1, before.getValue("routine_superset").size)

        helper.runMigrationsAndValidate(14, ALL_MIGRATIONS).use { connection ->
            assertEquals(dataTables, connection.tableNames())
            // Every table of version 13 but `exercise` is kept exactly as it was.
            (version13Tables - "exercise").forEach { table ->
                assertEquals(table, before.getValue(table), connection.dump(table))
            }
            // `exercise` keeps every row and value and gains one column, read as "default bar" everywhere.
            val exercises = connection.dump("exercise")
            assertEquals(before.getValue("exercise"), exercises.map { it.dropLast(1) })
            assertEquals(setOf("null"), exercises.map { it.last() }.toSet())
            assertEquals("bar_weight_kg", connection.columnNames("exercise").last())
            assertEquals(
                listOf("id", "weight", "unit", "color", "quantity", "is_enabled", "position", "is_default"),
                connection.columnNames(PLATE_TABLE),
            )
            assertEquals(expectedDefaultPlateRows, connection.dump(PLATE_TABLE).withReadWeights())
            assertEquals(currentTriggers, connection.triggerNames())
            // The record stamp in the file header is untouched.
            assertEquals(RECORD_MARKS_STAMP.toLong(), connection.firstLong("PRAGMA application_id"))
            assertEquals(14L, connection.firstLong("PRAGMA user_version"))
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
    fun version13WithGoalsMigratesTo14AndKeepsEveryRow() = runTest { migratesAndKeepsEveryRow(helper) }

    @Test
    fun theMigrationTo14RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest { migratesAndKeepsEveryRow(bundledHelper) }

    @Test
    fun aFreshInstallAndAnUpgradedOneHaveTheSameSchemaAndTheSameDefaultPlates() =
        runTest {
            helper.createDatabase(13).use { it.fillLikeAVersion13Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install-14.db")
            val stored: Map<String, List<List<String>>>
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                assertEquals(currentTriggers, upgraded.schema().filter { it[0] == "trigger" }.map { it[1] })
                // The seed of a new installation and the migration give the same plates, row for row.
                val freshPlates =
                    fresh.useReaderConnection {
                        it.usePrepared(
                            "SELECT * FROM plate",
                        ) { s -> s.dumpRows() }
                    }
                val upgradedPlates =
                    upgraded.useReaderConnection { it.usePrepared("SELECT * FROM plate") { s -> s.dumpRows() } }
                assertEquals(expectedDefaultPlateRows, freshPlates.withReadWeights())
                assertEquals(freshPlates, upgradedPlates)
                // Both read as the domain's default plates.
                val plates = RoomPlateRepository(upgraded.plateDao, Dispatchers.IO)
                assertEquals(
                    DefaultPlates.all,
                    plates.observePlates().first().map { it.copy(id = 0) },
                )
                assertEquals(
                    plates.observePlates().first(),
                    RoomPlateRepository(fresh.plateDao, Dispatchers.IO).observePlates().first(),
                )
                // The upgraded file takes plates and a bar weight for the exercises it already had.
                val custom =
                    Plate(
                        weight = 7.5,
                        unit = UnitSystem.METRIC,
                        color = DefaultPlates.kilograms[0].color,
                        quantity = 2,
                    )
                assertNotNull(plates.addPlate(custom))
                val exercises = RoomExerciseRepository(upgraded.exerciseDao(), Dispatchers.IO)
                val squat = exercises.observeExercises().first().single { it.name == "Barbell Squat" }
                assertTrue(exercises.setBarWeight(squat.id, 15.0))
                assertEquals(15.0, exercises.getExercise(squat.id)!!.barWeightKg!!, 0.0)
                assertEquals(emptyList<String>(), upgraded.pragmaRows("PRAGMA foreign_key_check"))
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }
            assertEquals(24, stored.getValue(PLATE_TABLE).size)

            // Two more app starts: the plates and the bar weight stay and no migration runs again.
            repeat(2) {
                val reopened = fileDatabase(databaseName)
                try {
                    assertEquals(stored, reopened.dumpAll())
                } finally {
                    reopened.close()
                }
            }
        }

    /** The default plates at version 14 as `dump` gives them: id, weight, unit, colour, quantity, on, position, default. */
    private val expectedDefaultPlateRows: List<List<String>> =
        DefaultPlates.all.mapIndexed { index, plate ->
            listOf(
                (index + 1).toString(),
                plate.weight.toString(),
                if (plate.unit == UnitSystem.METRIC) "kg" else "lb",
                plate.color.toString(),
                "10",
                "1",
                plate.position.toString(),
                "1",
            )
        }

    /**
     * The rows with their weight (the second column) read as a number: the framework driver gives a whole REAL as
     * `50`, the bundled one as `50.0`.
     */
    private fun List<List<String>>.withReadWeights(): List<List<String>> =
        map { row -> row.mapIndexed { column, value -> if (column == 1) value.toDouble().toString() else value } }

    private fun androidx.sqlite.SQLiteStatement.dumpRows(): List<List<String>> =
        buildList { while (step()) add((0 until getColumnCount()).map { getText(it) }) }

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
