package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.repository.RoomGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalValues
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The migration from schema version 12 to 13 (PRG-07): the table `goal`. It is additive: every existing row of a
 * populated installation with routines, predefined sets and supersets of both kinds keeps every value, no goal exists
 * afterwards, the triggers of versions 8 and 12 are still there and still work, the goal's foreign key deletes goals
 * with their exercise, and the record stamp in the file header stays; on the framework driver and on the bundled
 * driver the app ships. A new installation ends with exactly the same schema.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration12To13Test {
    private val databaseName = "migration-12-13.db"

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
            file = context.getDatabasePath("migration-12-13-bundled.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    private suspend fun migratesAndKeepsEveryRow(helper: MigrationTestHelper) {
        val before =
            helper.createDatabase(12).use { connection ->
                connection.fillLikeAVersion12Installation()
                version12Tables.associateWith { connection.dump(it) }
            }
        assertTrue(before.getValue("workout_set").size > 20)
        assertEquals(10, before.getValue("routine_exercise").size)
        assertEquals(5, before.getValue(PREDEFINED_SET_TABLE).size)
        assertEquals(1, before.getValue("superset").size)
        assertEquals(1, before.getValue("routine_superset").size)
        assertEquals(2, before.getValue("routine_superset_exercise").size)

        helper.runMigrationsAndValidate(13, ALL_MIGRATIONS).use { connection ->
            assertEquals(version13Tables, connection.tableNames())
            // Every table of version 12 is kept exactly as it was.
            version12Tables.forEach { table -> assertEquals(table, before.getValue(table), connection.dump(table)) }
            assertEquals(0, connection.count(GOAL_TABLE))
            assertEquals(
                listOf("id", "exercise_id", "goal_type", "target", "start_date", "end_date", "position"),
                connection.columnNames(GOAL_TABLE),
            )
            assertEquals(currentTriggers, connection.triggerNames())
            // The record stamp in the file header is untouched.
            assertEquals(RECORD_MARKS_STAMP.toLong(), connection.firstLong("PRAGMA application_id"))
            assertEquals(13L, connection.firstLong("PRAGMA user_version"))
            assertEquals(-1L, connection.firstLong("PRAGMA foreign_key_check"))
            assertTheTriggersStillWork(connection)
            assertGoalsGoWithTheirExercise(connection)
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

    /** With foreign keys on (as the app has them), deleting an exercise deletes its goals and leaves the others. */
    private fun assertGoalsGoWithTheirExercise(connection: SQLiteConnection) {
        connection.execSQL("PRAGMA foreign_keys = ON")
        val squat = connection.longs("SELECT id FROM exercise WHERE name = 'Barbell Squat'").single()
        val row = connection.longs("SELECT id FROM exercise WHERE name = 'Barbell Row'").single()
        connection.execSQL(
            "INSERT INTO goal (exercise_id, goal_type, target, start_date, end_date, position) VALUES " +
                "($squat, 'MAX_WEIGHT', 140.0, '2026-01-01', NULL, 0), ($row, 'WORKOUT_REPS', 50.0, NULL, NULL, 1)",
        )
        connection.execSQL("DELETE FROM exercise WHERE id = $squat")
        assertEquals(listOf(row), connection.longs("SELECT exercise_id FROM goal"))
        assertEquals(0, connection.longs("SELECT id FROM workout_set WHERE exercise_id = $squat").size)
    }

    @Test
    fun version12WithRoutineSupersetsMigratesTo13AndKeepsEveryRow() = runTest { migratesAndKeepsEveryRow(helper) }

    @Test
    fun theMigrationTo13RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest { migratesAndKeepsEveryRow(bundledHelper) }

    @Test
    fun aFreshInstallAndAnUpgradedOneHaveTheSameSchemaAndKeepGoalsAcrossAppStarts() =
        runTest {
            helper.createDatabase(12).use { it.fillLikeAVersion12Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install-13.db")
            val stored: Map<String, List<List<String>>>
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                assertEquals(currentTriggers, upgraded.schema().filter { it[0] == "trigger" }.map { it[1] })
                // Goals are written for, and computed from, the exercises and sets the upgraded file already had.
                val goals = RoomGoalRepository(upgraded.goalDao, Dispatchers.IO)
                val squat =
                    upgraded
                        .exerciseDao()
                        .observeAll()
                        .first()
                        .single { it.name == "Barbell Squat" }
                val id =
                    goals.addGoal(
                        Goal(
                            exerciseId = squat.id,
                            type = GoalType.MAX_WEIGHT,
                            target = 200.0,
                            start = LocalDate.of(2026, 2, 1),
                        ),
                    )
                assertNotNull(id)
                val goal = goals.observeGoals().first().single()
                val sets = goals.observeGoalSets().first()
                assertTrue(sets.isNotEmpty())
                assertEquals(setOf(squat.id), sets.map { it.exerciseId }.toSet())
                val current = GoalValues.current(goal, ExerciseType.WEIGHT_AND_REPS, sets, 15)
                val inWindow = sets.filter { it.date >= LocalDate.of(2026, 2, 1) && it.reps > 0 }
                assertEquals(inWindow.maxOf { it.weightKg }, current?.value)
                assertEquals(emptyList<String>(), upgraded.pragmaRows("PRAGMA foreign_key_check"))
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }
            assertEquals(1, stored.getValue(GOAL_TABLE).size)

            // Two more app starts: the goal stays and no migration runs again.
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
