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

    @Test
    fun version2WithStarterUserAndBodyTrackerDataMigratesTo3AndKeepsEveryRow() =
        runTest {
            val (before, shownOrder) =
                helper.createDatabase(2).use { connection ->
                    connection.fillLikeAVersion2Installation()
                    version4Tables.associateWith { connection.dump(it) } to connection.idsInVersion2DisplayOrder()
                }

            helper.runMigrationsAndValidate(3, ALL_MIGRATIONS).use { connection ->
                assertEquals(version4Tables, connection.tableNames())
                (version4Tables - "category").forEach { table ->
                    assertEquals(table, before.getValue(table), connection.dump(table))
                }
                val categories = connection.dump("category")
                // Every category keeps id, name and colour; the new last column is its position.
                assertEquals(before.getValue("category"), categories.map { it.dropLast(1) })
                assertEquals(
                    "positions are 0..n-1",
                    categories.indices.map { it.toString() },
                    categories.map { it.last() }.sortedBy { it.toInt() },
                )
                assertEquals(shownOrder, connection.idsByPosition())
                assertEquals(
                    listOf(
                        "Abs",
                        "arms",
                        "Back",
                        "Biceps",
                        "Cardio",
                        "Chest",
                        "Legs",
                        "Mobility",
                        "Shoulders",
                        "Triceps",
                    ),
                    connection.namesByPosition(),
                )
                assertEquals(10, connection.count("workout_set"))
                assertEquals(3, connection.count("measurement_entry"))
            }
        }

    @Test
    fun categoriesWithTheSameNameIgnoringCaseKeepTheirIdOrder() =
        runTest {
            helper.createDatabase(2).use { connection ->
                listOf("chest", "Back", "CHEST", "back").forEach { name ->
                    connection.execSQL("INSERT INTO category (name, color) VALUES ('$name', 0)")
                }
            }

            helper.runMigrationsAndValidate(3, ALL_MIGRATIONS).use { connection ->
                assertEquals(listOf("Back", "back", "chest", "CHEST"), connection.namesByPosition())
            }
        }

    @Test
    fun aFreshInstallAndAnInstallUpgradedFromVersion2HaveTheSameCategoriesAndSchema() =
        runTest {
            helper.createDatabase(2).use { it.insertStarterDataAsVersion1Did() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install.db")
            try {
                val upgradedCategories = upgraded.categoryDao().observeAll().first()
                val freshCategories = fresh.categoryDao().observeAll().first()

                assertEquals(freshCategories, upgradedCategories)
                assertEquals(
                    StarterData.categories.map { it.name },
                    upgradedCategories.sortedBy { it.position }.map { it.name },
                )
                assertEquals(fresh.schema(), upgraded.schema())
            } finally {
                upgraded.close()
                fresh.close()
            }
        }

    @Test
    fun version3WithStarterUserAndBodyTrackerDataMigratesTo4AndKeepsEveryRow() =
        runTest {
            val before =
                helper.createDatabase(3).use { connection ->
                    connection.fillLikeAVersion3Installation()
                    version4Tables.associateWith { connection.dump(it) }
                }

            helper.runMigrationsAndValidate(4, ALL_MIGRATIONS).use { connection ->
                assertEquals(version4Tables, connection.tableNames())
                (version4Tables - "exercise").forEach { table ->
                    assertEquals(table, before.getValue(table), connection.dump(table))
                }
                // Every exercise keeps id, name, category and type; it gets empty notes and follows the app's unit.
                assertEquals(
                    before.getValue("exercise").map { it + listOf("", "app") },
                    connection.dump("exercise"),
                )
                assertEquals(StarterData.categories.sumOf { it.exercises.size } + 2, connection.count("exercise"))
                assertEquals(10, connection.count("workout_set"))
                assertEquals(3, connection.count("measurement_entry"))
            }
        }

    @Test
    fun aFreshInstallAndAnInstallUpgradedFromVersion3HaveTheSameExercisesAndSchema() =
        runTest {
            helper.createDatabase(3).use { it.insertStarterDataAsVersion3Did() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install.db")
            try {
                val upgradedExercises = upgraded.exerciseDao().observeAll().first()
                val freshExercises = fresh.exerciseDao().observeAll().first()

                assertEquals(freshExercises, upgradedExercises)
                assertTrue(upgradedExercises.all { it.notes == "" && it.weightUnit == "app" })
                assertEquals(fresh.categoryDao().observeAll().first(), upgraded.categoryDao().observeAll().first())
                assertEquals(fresh.schema(), upgraded.schema())
            } finally {
                upgraded.close()
                fresh.close()
            }
        }

    @Test
    fun deletedAndChangedStarterExercisesStayThatWayThroughTheUpgradeAndAppStarts() =
        runTest {
            helper.createDatabase(3).use { connection ->
                connection.insertStarterDataAsVersion3Did()
                // Changed and deleted at version 3, before the upgrade.
                connection.execSQL("UPDATE exercise SET name = 'Bench (paused)' WHERE name = 'Barbell Bench Press'")
                connection.execSQL("DELETE FROM exercise WHERE name = 'Running'")
            }
            val upgraded = fileDatabase(databaseName)
            // Changed and deleted at version 4, after the upgrade, the way the app does it.
            val squat =
                upgraded
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .single { it.name == "Barbell Squat" }
            upgraded.exerciseDao().update(squat.copy(name = "High-Bar Squat", notes = "Belt", weightUnit = "lb"))
            val plank =
                upgraded
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .single { it.name == "Plank" }
            assertEquals(0, upgraded.exerciseDao().deleteIfSetCountIs(plank.id, confirmedSetCount = 0))
            val stored = upgraded.exerciseDao().observeAll().first()
            upgraded.close()

            // Two more app starts: neither the seed nor a migration runs again.
            repeat(2) {
                val reopened = fileDatabase(databaseName)
                try {
                    val names =
                        reopened
                            .exerciseDao()
                            .observeAll()
                            .first()
                            .map { it.name }
                    assertEquals(stored, reopened.exerciseDao().observeAll().first())
                    assertTrue(names.containsAll(listOf("Bench (paused)", "High-Bar Squat")))
                    assertTrue(names.none { it in listOf("Barbell Bench Press", "Running", "Barbell Squat", "Plank") })
                    assertEquals(StarterData.categories.sumOf { it.exercises.size } - 2, names.size)
                } finally {
                    reopened.close()
                }
            }
        }

    @Test
    fun version4WithStarterUserAndBodyTrackerDataMigratesTo5AndKeepsEveryRow() =
        runTest {
            val before =
                helper.createDatabase(4).use { connection ->
                    connection.fillLikeAVersion4Installation()
                    version4Tables.associateWith { connection.dump(it) }
                }

            helper.runMigrationsAndValidate(5, ALL_MIGRATIONS).use { connection ->
                assertEquals(dataTables, connection.tableNames())
                // Every row of every existing table is kept exactly as it was.
                version4Tables.forEach { table -> assertEquals(table, before.getValue(table), connection.dump(table)) }
                assertEquals(StarterData.categories.sumOf { it.exercises.size } + 2, connection.count("exercise"))
                assertEquals(10, connection.count("workout_set"))
                assertEquals(3, connection.count("measurement_entry"))
                assertTrue(before.getValue("exercise").any { it.containsAll(listOf("Wrist Curl", "Slow", "lb")) })
                // The new tables start empty, and their foreign keys hold on the upgraded database.
                routineTables.forEach { table -> assertEquals(table, 0, connection.count(table)) }
                connection.execSQL("INSERT INTO routine (name) VALUES ('Upper / Lower')")
                connection.execSQL("INSERT INTO routine_day (routine_id, name, position) VALUES (1, 'Upper', 0)")
                connection.execSQL(
                    "INSERT INTO routine_exercise (routine_day_id, exercise_id, position) " +
                        "SELECT 1, id, 0 FROM exercise WHERE name = 'Wrist Curl'",
                )
                assertEquals(emptyList<List<String>>(), connection.foreignKeyCheck())
                assertEquals(1, connection.count("routine_exercise"))
            }
        }

    @Test
    fun aFreshInstallAndAnInstallUpgradedFromVersion4HaveTheSameSchemaAndCascades() =
        runTest {
            helper.createDatabase(4).use { it.insertStarterDataAsVersion3Did() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install.db")
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                assertEquals(fresh.exerciseDao().observeAll().first(), upgraded.exerciseDao().observeAll().first())
                // The app's routine writes work on the upgraded database, and deleting an exercise reaches into it.
                val dao = upgraded.routineDao()
                val bench =
                    upgraded
                        .exerciseDao()
                        .observeAll()
                        .first()
                        .single { it.name == "Barbell Bench Press" }
                val routine = dao.insertIfNameFree(routine("Push"))
                val day = dao.insertDayAtEnd(routine, "A")!!
                dao.appendExercises(day, listOf(bench.id, bench.id))
                assertEquals(2, dao.exerciseCountOf(day))
                upgraded.exerciseDao().deleteIfSetCountIs(bench.id, confirmedSetCount = 0)
                assertEquals(0, dao.exerciseCountOf(day))
            } finally {
                upgraded.close()
                fresh.close()
            }
        }

    @Test
    fun aVersion4DatabaseIsUpgradedOnceAndKeepsItsRoutinesAcrossAppStarts() =
        runTest {
            helper.createDatabase(4).use { it.fillLikeAVersion4Installation() }
            val first = fileDatabase(databaseName)
            val routine = first.routineDao().insertIfNameFree(routine("Full body"))
            first.routineDao().insertDayAtEnd(routine, "Monday")
            val stored = first.dumpAll()
            first.close()

            repeat(2) {
                val reopened = fileDatabase(databaseName)
                try {
                    assertEquals(stored, reopened.dumpAll())
                } finally {
                    reopened.close()
                }
            }
        }

    /** What a version 4 installation holds: version 3's data, and exercises with notes and their own unit. */
    private fun SQLiteConnection.fillLikeAVersion4Installation() {
        fillLikeAVersion3Installation()
        execSQL("UPDATE exercise SET notes = 'Slow', weight_unit = 'lb' WHERE name = 'Wrist Curl'")
        execSQL("UPDATE exercise SET weight_unit = 'kg' WHERE name = 'Barbell Bench Press'")
    }

    private fun SQLiteConnection.foreignKeyCheck(): List<List<String>> =
        prepare("PRAGMA foreign_key_check").use { statement ->
            buildList {
                while (statement.step()) add((0 until statement.getColumnCount()).map { statement.getText(it) })
            }
        }

    /** What a version 3 installation holds: version 2's data, its categories ordered, and sets with comments. */
    private fun SQLiteConnection.fillLikeAVersion3Installation() {
        fillLikeAVersion2Installation()
        execSQL(
            "UPDATE category SET position = (SELECT COUNT(*) FROM category AS earlier WHERE earlier.id < category.id)",
        )
    }

    /** The starter categories and exercises with the SQL version 3 seeded them with. */
    private fun SQLiteConnection.insertStarterDataAsVersion3Did() {
        insertStarterDataAsVersion1Did()
        StarterData.categories.forEachIndexed { index, category ->
            execSQL("UPDATE category SET position = ${StarterData.positions[index]} WHERE name = '${category.name}'")
        }
    }

    /**
     * What a version 2 installation holds: the starter data, a user's own categories (one in lower case, to
     * check the order ignores case), exercises, sets and a comment, and body tracker measurements with entries.
     */
    private fun SQLiteConnection.fillLikeAVersion2Installation() {
        fillLikeAVersion1Installation()
        execSQL("INSERT INTO category (name, color) VALUES ('arms', -1)")
        execSQL(
            "INSERT INTO exercise (name, category_id, type) " +
                "SELECT 'Wrist Curl', MAX(id), 'WEIGHT_AND_REPS' FROM category",
        )
        execSQL(
            "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps) " +
                "SELECT id, '2026-01-17', 1, 12.5, 15 FROM exercise WHERE name = 'Wrist Curl'",
        )
        execSQL(
            "INSERT INTO measurement (name, unit, custom_unit, built_in, is_enabled, position) VALUES " +
                "('Body Weight', 'weight', '', 'BODY_WEIGHT', 1, 0), ('Body Fat', '%', '', 'BODY_FAT', 1, 1), " +
                "('Resting pulse', 'custom', 'bpm', NULL, 1, 2)",
        )
        execSQL(
            "INSERT INTO measurement_entry (measurement_id, date_time, value, comment) VALUES " +
                "(1, '2026-01-15T07:30', 81.5, 'morning'), (1, '2026-01-16T07:30', 81.2, ''), " +
                "(3, '2026-01-16T07:31', 52, '')",
        )
    }

    /** The category ids in the order versions 1 and 2 listed them. */
    private fun SQLiteConnection.idsInVersion2DisplayOrder(): List<Long> =
        prepare("SELECT id FROM category ORDER BY name COLLATE NOCASE, id").use { statement ->
            buildList { while (statement.step()) add(statement.getLong(0)) }
        }

    private fun SQLiteConnection.idsByPosition(): List<Long> =
        prepare("SELECT id FROM category ORDER BY position").use { statement ->
            buildList { while (statement.step()) add(statement.getLong(0)) }
        }

    private fun SQLiteConnection.namesByPosition(): List<String> =
        prepare("SELECT name FROM category ORDER BY position").use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    /**
     * The starter categories and exercises with the SQL versions 1 and 2 seeded them with (categories had no
     * position yet). The rows come from today's [StarterData] definition, which has not changed since.
     */
    private fun SQLiteConnection.insertStarterDataAsVersion1Did() {
        val insertCategory = prepare("INSERT INTO category (name, color) VALUES (?, ?)")
        val insertExercise =
            prepare("INSERT INTO exercise (category_id, name, type) SELECT MAX(id), ?, ? FROM category")
        try {
            StarterData.categories.forEach { category ->
                insertCategory.reset()
                insertCategory.bindText(1, category.name)
                insertCategory.bindLong(2, category.color.toLong())
                insertCategory.step()
                category.exercises.forEach { exercise ->
                    insertExercise.reset()
                    insertExercise.bindText(1, exercise.name)
                    insertExercise.bindText(2, StorageCodes.of(exercise.type))
                    insertExercise.step()
                }
            }
        } finally {
            insertCategory.close()
            insertExercise.close()
        }
    }

    /** Starter data as version 1 seeded it, plus a user's own category, sets and comment. */
    private fun SQLiteConnection.fillLikeAVersion1Installation() {
        insertStarterDataAsVersion1Did()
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
}
