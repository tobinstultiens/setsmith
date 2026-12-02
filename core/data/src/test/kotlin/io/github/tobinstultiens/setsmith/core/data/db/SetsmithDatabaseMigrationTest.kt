package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterData
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterMeasurements
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The migration harness. Each schema change adds tests here that create the previous version from
 * its exported schema, fill it with rows, migrate, validate against the new exported schema and
 * check the rows.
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

    /** The tables of version 1, which version 2 must leave exactly as they were. */
    private val version1Tables = listOf("category", "exercise", "workout_comment", "workout_set")

    @Test
    fun version1IsCreatedFromTheExportedSchemaAndValidates() =
        runTest {
            helper.createDatabase(1).use { connection ->
                assertEquals(version1Tables, connection.tableNames())
            }

            helper.runMigrationsAndValidate(1, emptyList()).close()
        }

    @Test
    fun version1WithStarterDataMigratesTo2AndKeepsEveryRow() =
        runTest {
            val before =
                helper.createDatabase(1).use { connection ->
                    connection.fillLikeAVersion1Installation()
                    version1Tables.associateWith { connection.dump(it) }
                }

            helper.runMigrationsAndValidate(2, ALL_MIGRATIONS).use { connection ->
                assertEquals(
                    (version1Tables + listOf("measurement", "measurement_entry")).sorted(),
                    connection.tableNames(),
                )
                version1Tables.forEach { table -> assertEquals(table, before.getValue(table), connection.dump(table)) }
                assertEquals(9, connection.count("workout_set"))
                assertEquals(
                    listOf(
                        listOf("1", "Body Weight", "weight", "", "BODY_WEIGHT", "1", "0"),
                        listOf("2", "Body Fat", "%", "", "BODY_FAT", "1", "1"),
                        listOf("3", "Neck", "length", "", "NECK", "0", "2"),
                        listOf("4", "Shoulders", "length", "", "SHOULDERS", "0", "3"),
                        listOf("5", "Chest", "length", "", "CHEST", "0", "4"),
                        listOf("6", "Upper Arm", "length", "", "UPPER_ARM", "0", "5"),
                        listOf("7", "Forearm", "length", "", "FOREARM", "0", "6"),
                        listOf("8", "Waist", "length", "", "WAIST", "0", "7"),
                        listOf("9", "Hips", "length", "", "HIPS", "0", "8"),
                        listOf("10", "Thigh", "length", "", "THIGH", "0", "9"),
                        listOf("11", "Calf", "length", "", "CALF", "0", "10"),
                    ),
                    connection.dump("measurement"),
                )
                assertEquals(0, connection.count("measurement_entry"))
            }
        }

    @Test
    fun aFreshInstallAndAnUpgradedInstallEndWithTheSameSchemaAndMeasurements() =
        runTest {
            helper.createDatabase(1).use { it.fillLikeAVersion1Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install.db")
            try {
                val upgradedMeasurements = upgraded.measurementDao().observeAll().first()
                val freshMeasurements = fresh.measurementDao().observeAll().first()

                assertEquals(freshMeasurements, upgradedMeasurements)
                assertEquals(StarterMeasurements.measurements.size, upgradedMeasurements.size)
                assertEquals(fresh.schema(), upgraded.schema())
            } finally {
                upgraded.close()
                fresh.close()
            }
        }

    @Test
    fun anUpgradedDatabaseDoesNotRecreateDisabledOrResetMeasurements() =
        runTest {
            helper.createDatabase(1).use { it.fillLikeAVersion1Installation() }
            val first = fileDatabase(databaseName)
            val bodyWeight =
                first
                    .measurementDao()
                    .observeAll()
                    .first()
                    .single { it.builtIn == "BODY_WEIGHT" }
            val entryDao = first.measurementEntryDao()
            entryDao.insert(entry(bodyWeight.id))
            first.measurementDao().setEnabled(bodyWeight.id, false)
            entryDao.deleteAllOf(bodyWeight.id)
            val stored = first.measurementDao().observeAll().first()
            first.close()

            val reopened = fileDatabase(databaseName)
            try {
                assertEquals(stored, reopened.measurementDao().observeAll().first())
                assertEquals(false, reopened.measurementDao().getById(bodyWeight.id)?.isEnabled)
                assertTrue(
                    reopened
                        .measurementEntryDao()
                        .observeByMeasurement(bodyWeight.id)
                        .first()
                        .isEmpty(),
                )
            } finally {
                reopened.close()
            }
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

    /** Starter data as version 1 seeded it, plus a user's own category, sets and comment. */
    private fun SQLiteConnection.fillLikeAVersion1Installation() {
        StarterData.insertInto(this)
        execSQL("INSERT INTO category (name, color) VALUES ('Mobility', -16777216)")
        execSQL("INSERT INTO exercise (name, category_id, type) SELECT 'Hip Opener', MAX(id), 'TIME' FROM category")
        for (order in 1..8) {
            execSQL(
                "INSERT INTO workout_set " +
                    "(exercise_id, date, set_order, weight_kg, reps, comment, is_personal_record) " +
                    "SELECT id, '2026-01-15', $order, ${80 + order * 2.5}, 8, 'set $order', ${order % 2} " +
                    "FROM exercise WHERE name = 'Barbell Bench Press'",
            )
        }
        execSQL(
            "INSERT INTO workout_set (exercise_id, date, set_order, duration_s) " +
                "SELECT id, '2026-01-16', 1, 90 FROM exercise WHERE name = 'Hip Opener'",
        )
        execSQL("INSERT INTO workout_comment (date, comment) VALUES ('2026-01-15', 'felt strong')")
    }

    private suspend fun SetsmithDatabase.schema(): List<List<String>> =
        useReaderConnection { connection ->
            connection.usePrepared(
                "SELECT type, name, tbl_name, sql FROM sqlite_master " +
                    "WHERE name NOT IN ('room_master_table', 'android_metadata', 'sqlite_sequence') " +
                    "AND sql IS NOT NULL ORDER BY name",
            ) { statement ->
                buildList {
                    while (statement.step()) add((0..3).map { statement.getText(it) })
                }
            }
        }

    private fun SQLiteConnection.tableNames(): List<String> =
        prepare(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
                "AND name NOT IN ('room_master_table', 'android_metadata') ORDER BY name",
        ).use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    /** Every row of [table] ordered by its first column, each column as text (NULL as "null"). */
    private fun SQLiteConnection.dump(table: String): List<List<String>> =
        prepare("SELECT * FROM $table ORDER BY 1").use { statement ->
            buildList {
                while (statement.step()) {
                    add(
                        (0 until statement.getColumnCount()).map {
                            if (statement.isNull(it)) "null" else statement.getText(it)
                        },
                    )
                }
            }
        }

    private fun SQLiteConnection.count(table: String): Int =
        prepare("SELECT COUNT(*) FROM $table").use { statement ->
            statement.step()
            statement.getLong(0).toInt()
        }
}
