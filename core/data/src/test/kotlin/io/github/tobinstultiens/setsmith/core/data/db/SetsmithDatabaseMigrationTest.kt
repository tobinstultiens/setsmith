package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The migration harness. Each schema change adds a test here that creates the previous
 * version from its exported schema, fills it with rows, migrates and checks the rows.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigrationTest {
    private val databaseName = "migration-test.db"

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = context.getDatabasePath(databaseName),
            driver = AndroidSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    @Test
    fun version1IsCreatedFromTheExportedSchemaAndValidates() =
        runTest {
            helper.createDatabase(1).use { connection ->
                assertEquals(
                    listOf("category", "exercise", "workout_comment", "workout_set"),
                    connection.tableNames(),
                )
            }

            helper.runMigrationsAndValidate(1, ALL_MIGRATIONS).close()
        }

    @Test
    fun anExistingVersion1DatabaseKeepsItsRowsAndIsNotSeededAgain() =
        runTest {
            helper.createDatabase(1).use { connection ->
                connection.execSQL("INSERT INTO category (id, name, color) VALUES (1, 'Chest', -1)")
                connection.execSQL(
                    "INSERT INTO exercise (id, name, category_id, type) VALUES (1, 'Bench', 1, 'WEIGHT_AND_REPS')",
                )
                connection.execSQL(
                    "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps) " +
                        "VALUES (1, '2026-01-15', 1, 80, 8)",
                )
            }

            val database = fileDatabase(databaseName)
            try {
                assertEquals(
                    listOf("Chest"),
                    database
                        .categoryDao()
                        .observeAll()
                        .first()
                        .map { it.name },
                )
                val set =
                    database
                        .workoutSetDao()
                        .observeByDate(day)
                        .first()
                        .single()
                assertEquals(80.0, set.weightKg, 0.0)
                assertEquals("NORMAL", set.setType)
            } finally {
                database.close()
            }
        }

    private fun SQLiteConnection.tableNames(): List<String> =
        prepare(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
                "AND name NOT IN ('room_master_table', 'android_metadata') ORDER BY name",
        ).use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }
}
