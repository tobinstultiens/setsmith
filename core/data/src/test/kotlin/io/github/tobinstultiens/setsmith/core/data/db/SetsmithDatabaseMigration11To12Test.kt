package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The migration from schema version 11 to 12 (RTN-03): the tables `routine_superset` and `routine_superset_exercise`
 * and their three triggers. It is additive: every existing row of a populated installation with routines and
 * predefined sets keeps every value, no routine superset exists afterwards, the three triggers of version 8 are still
 * there and still work, the new ones work, and the record stamp in the file header stays; on the framework driver and
 * on the bundled driver the app ships. A new installation ends with exactly the same schema.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration11To12Test {
    private val databaseName = "migration-11-12.db"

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
            file = context.getDatabasePath("migration-11-12-bundled.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    private suspend fun migratesAndKeepsEveryRow(helper: MigrationTestHelper) {
        val before =
            helper.createDatabase(11).use { connection ->
                connection.fillLikeAVersion11Installation()
                version11Tables.associateWith { connection.dump(it) }
            }
        assertTrue(before.getValue("workout_set").size > 20)
        assertEquals(10, before.getValue("routine_exercise").size)
        assertEquals(5, before.getValue(PREDEFINED_SET_TABLE).size)
        assertEquals(1, before.getValue("superset").size)

        helper.runMigrationsAndValidate(12, ALL_MIGRATIONS).use { connection ->
            assertEquals(version12Tables, connection.tableNames())
            // Every table of version 11 is kept exactly as it was.
            version11Tables.forEach { table -> assertEquals(table, before.getValue(table), connection.dump(table)) }
            routineSupersetTables.forEach { table -> assertEquals(table, 0, connection.count(table)) }
            assertEquals(
                listOf("id", "routine_day_id", "name", "color", "rest_after_full_round"),
                connection.columnNames("routine_superset"),
            )
            assertEquals(
                listOf("routine_exercise_id", "superset_id"),
                connection.columnNames("routine_superset_exercise"),
            )
            assertEquals(currentTriggers, connection.triggerNames())
            // The record stamp in the file header is untouched.
            assertEquals(RECORD_MARKS_STAMP.toLong(), connection.firstLong("PRAGMA application_id"))
            assertEquals(12L, connection.firstLong("PRAGMA user_version"))
            assertEquals(-1L, connection.firstLong("PRAGMA foreign_key_check"))
            assertTheWorkoutTriggersStillWork(connection)
            assertTheRoutineTriggersWork(connection)
        }
    }

    /** A member whose last set of the day is deleted leaves its superset, which dissolves with one member left. */
    private fun assertTheWorkoutTriggersStillWork(connection: SQLiteConnection) {
        val members = connection.longs("SELECT exercise_id FROM superset_exercise WHERE superset_id = 1 ORDER BY 1")
        assertEquals(2, members.size)
        connection.execSQL("DELETE FROM workout_set WHERE date = '2026-02-03' AND exercise_id = ${members[0]}")
        assertEquals(0, connection.count("superset_exercise"))
        assertEquals(0, connection.count("superset"))
    }

    /**
     * On the migrated file: a routine exercise moved to another day leaves its superset, a deleted one too, and a
     * superset below two members dissolves; the routine exercises and their predefined sets stay.
     */
    private fun assertTheRoutineTriggersWork(connection: SQLiteConnection) {
        val lower = connection.longs("SELECT id FROM routine_exercise WHERE routine_day_id = 2 ORDER BY position, id")
        assertEquals(4, lower.size)
        val sets = connection.count(PREDEFINED_SET_TABLE)
        connection.execSQL("INSERT INTO routine_superset (routine_day_id, name, color) VALUES (2, 'A', 1)")
        connection.execSQL("INSERT INTO routine_superset (routine_day_id, name, color) VALUES (2, 'B', 2)")
        val (a, b) = connection.longs("SELECT id FROM routine_superset ORDER BY id")
        connection.execSQL(
            "INSERT INTO routine_superset_exercise (routine_exercise_id, superset_id) VALUES " +
                "(${lower[0]}, $a), (${lower[1]}, $a), (${lower[2]}, $a), (${lower[3]}, $b)",
        )
        connection.execSQL("INSERT INTO routine_superset_exercise VALUES (${connection.longs(firstUpper)[0]}, $b)")
        // Moved to the other day: leaves A, which keeps two members.
        connection.execSQL("UPDATE routine_exercise SET routine_day_id = 1 WHERE id = ${lower[0]}")
        assertEquals(listOf(lower[1], lower[2]), connection.membersOf(a))
        // Reordering within the day is not a move.
        connection.execSQL("UPDATE routine_exercise SET position = 9 WHERE id = ${lower[1]}")
        assertEquals(listOf(lower[1], lower[2]), connection.membersOf(a))
        // Deleted: leaves A, which dissolves with one member left.
        connection.execSQL("DELETE FROM routine_exercise WHERE id = ${lower[2]}")
        assertEquals(emptyList<Long>(), connection.membersOf(a))
        assertEquals(listOf(b), connection.longs("SELECT id FROM routine_superset"))
        // B's members were in two days (written by hand); removing one dissolves it.
        connection.execSQL("DELETE FROM routine_superset_exercise WHERE routine_exercise_id = ${lower[3]}")
        assertEquals(0, connection.count("routine_superset"))
        assertEquals(0, connection.count("routine_superset_exercise"))
        // The exercises stay where the writes put them, with their predefined sets. The helper's connection has
        // foreign keys off, so the deleted run's set stays too: the triggers above did the work on their own.
        assertEquals(
            listOf(lower[1], lower[3]),
            connection.longs("SELECT id FROM routine_exercise WHERE routine_day_id = 2 ORDER BY id"),
        )
        assertEquals(sets, connection.count(PREDEFINED_SET_TABLE))
    }

    private val firstUpper = "SELECT id FROM routine_exercise WHERE routine_day_id = 1 ORDER BY position, id"

    @Test
    fun version11WithRoutinesMigratesTo12AndKeepsEveryRow() = runTest { migratesAndKeepsEveryRow(helper) }

    @Test
    fun theMigrationTo12RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest { migratesAndKeepsEveryRow(bundledHelper) }

    @Test
    fun aFreshInstallAndAnUpgradedOneHaveTheSameSchemaAndKeepRoutineSupersetsAcrossAppStarts() =
        runTest {
            helper.createDatabase(11).use { it.fillLikeAVersion11Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install-12.db")
            val stored: Map<String, List<List<String>>>
            val settings = SupersetSettings("Legs", CategoryRules.palette[2], restAfterFullRound = true)
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                assertEquals(currentTriggers, upgraded.schema().filter { it[0] == "trigger" }.map { it[1] })
                // Routine supersets are written to and read from the routines the upgraded file already had.
                val routines = RoomRoutineRepository(upgraded.routineDao(), Dispatchers.IO)
                val supersets = RoomRoutineSupersetRepository(upgraded.routineDao(), Dispatchers.IO)
                val lowerDay =
                    routines
                        .observeDays(1)
                        .first()
                        .single { it.day.name == "Lower" }
                        .day.id
                val entries = routines.observeDayExercises(lowerDay).first()
                val result = supersets.createRoutineSuperset(lowerDay, listOf(entries[0].id, entries[2].id), settings)
                assertTrue(result is SupersetWriteResult.Done)
                val created = supersets.observeDaySupersets(lowerDay).first().single()
                assertEquals(listOf(entries[0].id, entries[2].id), created.routineExerciseIds)
                assertEquals(settings, created.settings)
                // The members now stand together.
                assertEquals(
                    listOf(entries[0].id, entries[2].id, entries[1].id, entries[3].id),
                    routines.observeDayExercises(lowerDay).first().map { it.id },
                )
                assertEquals(emptyList<String>(), upgraded.pragmaRows("PRAGMA foreign_key_check"))
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }
            assertEquals(1, stored.getValue("routine_superset").size)
            assertEquals(2, stored.getValue("routine_superset_exercise").size)

            // Two more app starts: the rows stay and no migration runs again; deleting the routine takes them along.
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
                val original = RoutineContents(dayCount = 2, exerciseCount = 5)
                assertEquals(RoutineDeletion.Deleted(original), routines.deleteRoutine(1, original))
                assertEquals(emptyList<List<String>>(), reopened.dumpAll().getValue("routine_superset"))
                assertEquals(emptyList<List<String>>(), reopened.dumpAll().getValue("routine_superset_exercise"))
            } finally {
                reopened.close()
            }
        }

    private fun SQLiteConnection.membersOf(supersetId: Long): List<Long> =
        longs("SELECT routine_exercise_id FROM routine_superset_exercise WHERE superset_id = $supersetId ORDER BY 1")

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
