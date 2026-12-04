package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.repository.RoomSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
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
import java.time.LocalDate

/**
 * The migration from schema version 7 to 8 (LOG-11): the tables `superset` and `superset_exercise` and the three
 * triggers that keep supersets whole. It is additive: every existing row keeps every value, the new tables start
 * empty, and the record stamp in the file header stays; on the framework driver and on the bundled driver the app
 * ships. A new installation ends with exactly the same schema, triggers included.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration7To8Test {
    private val databaseName = "migration-7-8.db"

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
            file = context.getDatabasePath("migration-7-8-bundled.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    private val triggers =
        listOf(
            "superset_dissolves_below_two",
            "superset_exercise_leaves_with_last_set",
            "superset_exercise_leaves_with_moved_set",
        )

    private suspend fun migratesAndKeepsEveryRow(helper: MigrationTestHelper) {
        val before =
            helper.createDatabase(7).use { connection ->
                connection.fillLikeAVersion7Installation()
                version7Tables.associateWith { connection.dump(it) }
            }
        assertTrue(before.getValue("workout_set").size > 20)
        assertTrue(before.getValue("exercise").any { "https://example.com/squat" in it })

        helper.runMigrationsAndValidate(8, ALL_MIGRATIONS).use { connection ->
            assertEquals(version8Tables, connection.tableNames())
            // Every existing table is kept exactly as it was; the new ones are empty.
            version7Tables.forEach { table -> assertEquals(table, before.getValue(table), connection.dump(table)) }
            supersetTables.forEach { table -> assertEquals(table, 0, connection.count(table)) }
            assertEquals(triggers, connection.triggerNames())
            // The record stamp in the file header is untouched.
            assertEquals(RECORD_MARKS_STAMP.toLong(), connection.pragma("PRAGMA application_id"))
            assertEquals(-1L, connection.pragma("PRAGMA foreign_key_check"))
        }
    }

    @Test
    fun version7WithStarterAndUserDataMigratesTo8AndKeepsEveryRow() = runTest { migratesAndKeepsEveryRow(helper) }

    @Test
    fun theMigrationTo8RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest { migratesAndKeepsEveryRow(bundledHelper) }

    @Test
    fun theTriggersOfAnUpgradedDatabaseDissolveASupersetLeftWithOneMember() =
        runTest {
            helper.createDatabase(7).use { it.fillLikeAVersion7Installation() }
            helper.runMigrationsAndValidate(8, ALL_MIGRATIONS).use { connection ->
                val date = "2026-02-03"
                val members = connection.exercisesOn(date)
                assertTrue(members.size >= 2)
                connection.execSQL("INSERT INTO superset (id, date, name, color) VALUES (1, '$date', 'Superset 1', -1)")
                members.take(2).forEach {
                    connection.execSQL(
                        "INSERT INTO superset_exercise (superset_id, date, exercise_id) VALUES (1, '$date', $it)",
                    )
                }
                // The jump option is on by default.
                assertEquals(1L, connection.pragma("SELECT jump_between_exercises FROM superset WHERE id = 1"))
                connection.execSQL("DELETE FROM workout_set WHERE date = '$date' AND exercise_id = ${members.first()}")
                assertEquals(0, connection.count("superset_exercise"))
                assertEquals(0, connection.count("superset"))
            }
        }

    @Test
    fun aFreshInstallAndAnInstallUpgradedFromVersion7HaveTheSameSchemaAndTriggers() =
        runTest {
            helper.createDatabase(7).use { it.fillLikeAVersion7Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install-8.db")
            val stored: Map<String, List<List<String>>>
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                assertEquals(currentTriggers, fresh.schema().filter { it[0] == "trigger" }.map { it[1] })
                // The new tables are written and read back on the upgraded file.
                val date = LocalDate.parse("2026-02-03")
                val supersets =
                    RoomSupersetRepository(
                        upgraded.supersetDao(),
                        upgraded.workoutTransferDao(),
                        Dispatchers.IO,
                    )
                val ids =
                    upgraded
                        .workoutSetDao()
                        .getByDate(date)
                        .map { it.exerciseId }
                        .distinct()
                        .take(2)
                val result =
                    supersets.createSuperset(
                        date,
                        ids,
                        SupersetSettings("Superset 1", CategoryRules.palette[0]),
                    )
                assertTrue(result is SupersetWriteResult.Done)
                val order = WorkoutOrder.exerciseIds(upgraded.workoutSetDao().getByDate(date).map { it.toDomain() })
                assertEquals(
                    order.filter { it in ids },
                    supersets
                        .observeSupersetsOn(date)
                        .first()
                        .single()
                        .exerciseIds,
                )
                assertTrue(upgraded.marksAreCurrent())
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }

            // Two more app starts: the rows stay and no migration runs again.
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

    private fun SQLiteConnection.exercisesOn(date: String): List<Long> =
        prepare("SELECT DISTINCT exercise_id FROM workout_set WHERE date = '$date' ORDER BY exercise_id").use {
            buildList { while (it.step()) add(it.getLong(0)) }
        }

    /** The first value of [sql], or -1 when it gives no row. */
    private fun SQLiteConnection.pragma(sql: String): Long =
        prepare(sql).use { statement -> if (statement.step()) statement.getLong(0) else -1L }
}
