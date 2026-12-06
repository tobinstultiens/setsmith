package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterData
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterMeasurements
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterPlates
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The migration from schema version 16 to 17 (LIB-01): the larger built-in exercise library reaches an installed app.
 * No table changes; it only adds the categories Forearms and Glutes and the exercises of the issue's list, and never
 * changes what is there. Checked on the framework driver and on the bundled driver the app ships:
 *
 * - a populated installation (workouts, routines, goals, plates, the body tracker, its own categories ordered by
 *   hand) keeps every row and value, and gets the two categories at the end of its manual order and all 122
 *   exercises;
 * - an installation with the untouched starter data ends, row for row and id for id, as a new installation;
 * - user data in the way: a renamed and a deleted starter category (their exercises are skipped, nothing is
 *   recreated), own exercises with list names in other categories, letter case and spaces (not added again), an own
 *   category "glutes" (used, not duplicated, not recoloured), a reversed manual order (Forearms goes to the end);
 * - an exercise deleted after the update stays deleted.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration16To17Test {
    private val databaseName = "migration-16-17.db"
    private val bundledName = "migration-16-17-bundled.db"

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
            file = context.getDatabasePath(bundledName),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    /** What LIB-01 adds, as the seed defines it: category name, exercise name and type code, in insertion order. */
    private val additions: List<List<String>> =
        StarterData.categories.flatMap { category ->
            category.exercises
                .filter { it.addedIn == StarterData.LIB_01_EDITION }
                .map { listOf(category.name, it.name, StorageCodes.of(it.type)) }
        }

    private suspend fun migratesAPopulatedInstallationAndKeepsEveryRow(helper: MigrationTestHelper) {
        val before =
            helper.createDatabase(16).use { connection ->
                connection.fillLikeAVersion16Installation()
                dataTables.associateWith { connection.dump(it) }
            }
        assertTrue(before.getValue("workout_set").size > 20)
        assertTrue(before.getValue("workout_set").any { it.contains("DROP") })
        assertEquals(5, before.getValue(PREDEFINED_SET_TABLE).size)
        val categoriesBefore = before.getValue("category")
        val exercisesBefore = before.getValue("exercise")
        // Its own categories Mobility and arms, after the starter ones in the manual order.
        assertEquals(10, categoriesBefore.size)

        helper.runMigrationsAndValidate(17, ALL_MIGRATIONS).use { connection ->
            assertEquals(dataTables, connection.tableNames())
            // Every other table is kept exactly as it was: sets, drops and planned sets, routines, goals, plates.
            (dataTables - "category" - "exercise").forEach { table ->
                assertEquals(table, before.getValue(table), connection.dump(table))
            }
            // Every category and exercise there was is kept exactly as it was; only rows are added after them.
            val categories = connection.dump("category")
            val exercises = connection.dump("exercise")
            assertEquals(categoriesBefore, categories.take(categoriesBefore.size))
            assertEquals(exercisesBefore, exercises.take(exercisesBefore.size))
            // Forearms and Glutes after all others, in palette colours no starter category has.
            assertEquals(
                listOf(
                    listOf("11", "Forearms", "-11243910", "10"),
                    listOf("12", "Glutes", "-2614432", "11"),
                ),
                categories.drop(categoriesBefore.size),
            )
            // The whole list, as the seed has it, each with the defaults of a new exercise.
            assertEquals(additions, connection.added(exercisesBefore.maxOf { it[0].toInt() }))
            assertEquals(
                setOf(listOf("", "app", "", "null", "null", "null", "0", "null")),
                exercises.drop(exercisesBefore.size).map { it.drop(4) }.toSet(),
            )
            assertEquals(currentTriggers, connection.triggerNames())
            assertEquals(RECORD_MARKS_STAMP.toLong(), connection.firstLong("PRAGMA application_id"))
            assertEquals(17L, connection.firstLong("PRAGMA user_version"))
            assertEquals(-1L, connection.firstLong("PRAGMA foreign_key_check"))
        }
    }

    @Test
    fun aPopulatedVersion16InstallationGetsTheLibraryAndKeepsEveryRow() =
        runTest { migratesAPopulatedInstallationAndKeepsEveryRow(helper) }

    @Test
    fun theMigrationTo17RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest { migratesAPopulatedInstallationAndKeepsEveryRow(bundledHelper) }

    /**
     * An installation whose starter data was never touched, opened by the app (Room runs the migration), ends with
     * exactly the rows of a new installation, ids included, in every data table; on both drivers.
     */
    private suspend fun anUntouchedInstallationEndsAsANewOne(
        helper: MigrationTestHelper,
        name: String,
        driver: SQLiteDriver,
    ) {
        helper.createDatabase(16).use { connection ->
            connection.insertStarterDataAsVersion16Did()
            StarterMeasurements.insertInto(connection)
            StarterPlates.insertInto(connection)
        }
        val upgraded = database(name, driver)
        val fresh = database("fresh-install-17-${driver::class.simpleName}.db", driver)
        try {
            val freshRows = fresh.dumpAll()
            assertEquals(freshRows, upgraded.dumpAll())
            assertEquals(fresh.schema(), upgraded.schema())
            assertEquals(10, freshRows.getValue("category").size)
            assertEquals(168, freshRows.getValue("exercise").size)
        } finally {
            upgraded.close()
            fresh.close()
        }
    }

    @Test
    fun anUntouchedInstallationEndsAsANewInstallationRowForRow() =
        runTest { anUntouchedInstallationEndsAsANewOne(helper, databaseName, AndroidSQLiteDriver()) }

    @Test
    fun anUntouchedInstallationEndsAsANewInstallationRowForRowOnTheBundledDriver() =
        runTest { anUntouchedInstallationEndsAsANewOne(bundledHelper, bundledName, BundledSQLiteDriver()) }

    /** Version 16 starter data, then what the user changed before the update. */
    private fun SQLiteConnection.fillWithUserDataInTheWay() {
        insertStarterDataAsVersion16Did()
        // A renamed starter category: its list exercises are skipped.
        execSQL("UPDATE category SET name = 'Pecs' WHERE name = 'Chest'")
        // A deleted starter category, with its exercises: skipped, and not recreated.
        execSQL("DELETE FROM exercise WHERE category_id = (SELECT id FROM category WHERE name = 'Cardio')")
        execSQL("DELETE FROM category WHERE name = 'Cardio'")
        // Its own category "glutes", with its own colour, before the starter ones in the manual order.
        execSQL("INSERT INTO category (name, color, position) VALUES ('glutes', -1, 3)")
        // Its own categories in reverse order (manual order), so the end is after the highest position, not the
        // newest id.
        execSQL("UPDATE category SET position = 20 - position")
        // Own exercises with names of the list, in other categories, letter case and spacing.
        execSQL(
            "INSERT INTO exercise (name, category_id, type, notes) " +
                "SELECT 'HIP THRUST', id, 'REPS', 'own' FROM category WHERE name = 'Legs'",
        )
        execSQL(
            "INSERT INTO exercise (name, category_id, type) " +
                "SELECT ' dumbbell squat ', id, 'WEIGHT_AND_REPS' FROM category WHERE name = 'Abs'",
        )
        // A starter exercise renamed to a name of the list, in its own category.
        execSQL("UPDATE exercise SET name = 'Front Squat' WHERE name = 'Barbell Squat'")
        // Logged sets and a routine.
        execSQL(
            "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps, exercise_position) " +
                "SELECT id, '2026-11-30', 1, 100.0, 5, 0 FROM exercise WHERE name IN ('Front Squat', 'HIP THRUST')",
        )
        execSQL("INSERT INTO routine (name) VALUES ('Lower')")
        execSQL("INSERT INTO routine_day (routine_id, name, position) VALUES (1, 'A', 0)")
        execSQL(
            "INSERT INTO routine_exercise (routine_day_id, exercise_id, position) " +
                "SELECT 1, id, 0 FROM exercise WHERE name = 'HIP THRUST'",
        )
    }

    private suspend fun leavesTheUsersDataAlone(helper: MigrationTestHelper) {
        val before =
            helper.createDatabase(16).use { connection ->
                connection.fillWithUserDataInTheWay()
                dataTables.associateWith { connection.dump(it) }
            }
        val categoriesBefore = before.getValue("category")
        val exercisesBefore = before.getValue("exercise")
        val highest = categoriesBefore.maxOf { it[POSITION].toInt() }

        helper.runMigrationsAndValidate(17, ALL_MIGRATIONS).use { connection ->
            (dataTables - "category" - "exercise").forEach { table ->
                assertEquals(table, before.getValue(table), connection.dump(table))
            }
            val categories = connection.dump("category")
            val exercises = connection.dump("exercise")
            assertEquals(categoriesBefore, categories.take(categoriesBefore.size))
            assertEquals(exercisesBefore, exercises.take(exercisesBefore.size))
            // Only Forearms is added, after the highest position; "glutes" is used, Cardio and Chest are not back.
            assertEquals(
                listOf(listOf("Forearms", "-11243910", (highest + 1).toString())),
                categories.drop(categoriesBefore.size).map { it.drop(1) },
            )
            val names = categories.map { it[NAME] }
            assertFalse(names.contains("Cardio") || names.contains("Chest") || names.contains("Glutes"))
            // The list without Chest's and Cardio's, without the two names the user has, and Glutes' into "glutes".
            val expected =
                additions
                    .filter { it[0] != "Chest" && it[0] != "Cardio" }
                    .filter { it[1] != "Hip Thrust" && it[1] != "Dumbbell Squat" && it[1] != "Front Squat" }
                    .map { if (it[0] == "Glutes") listOf("glutes") + it.drop(1) else it }
            // Cardio's exercises were deleted, so ids have a gap: the new ones come after the highest id there was.
            assertEquals(expected, connection.added(exercisesBefore.maxOf { it[0].toInt() }))
            assertEquals(122 - 16 - 7 - 3, expected.size)
            assertEquals(listOf("glutes", "-1"), categories.single { it[NAME] == "glutes" }.subList(1, 3))
            assertEquals(-1L, connection.firstLong("PRAGMA foreign_key_check"))
        }
    }

    @Test
    fun theUsersRenamedDeletedAndOwnDataIsLeftAloneAndSkipped() = runTest { leavesTheUsersDataAlone(helper) }

    @Test
    fun theUsersDataIsLeftAloneOnTheBundledDriverToo() = runTest { leavesTheUsersDataAlone(bundledHelper) }

    /** Two categories of one name, ignoring case: the list's exercises go into the first in the manual order. */
    @Test
    fun withTwoCategoriesOfOneNameTheFirstInTheManualOrderGetsTheExercises() =
        runTest {
            helper.createDatabase(16).use { connection ->
                connection.insertStarterDataAsVersion16Did()
                connection.execSQL("UPDATE category SET position = position + 1")
                connection.execSQL("INSERT INTO category (name, color, position) VALUES ('BACK', -1, 0)")
            }
            helper.runMigrationsAndValidate(17, ALL_MIGRATIONS).use { connection ->
                val back = additions.filter { it[0] == "Back" }.map { listOf("BACK") + it.drop(1) }
                assertEquals(back, connection.added(FirstEditionStarterData.exerciseCount).filter { it[0] == "BACK" })
                assertEquals(17, back.size)
            }
        }

    /** The migration runs once: an exercise deleted afterwards stays deleted, and nothing is added again. */
    @Test
    fun anExerciseDeletedAfterTheUpdateStaysDeletedAndNothingIsAddedTwice() =
        runTest {
            helper.createDatabase(16).use { it.fillWithUserDataInTheWay() }
            val upgraded = database(databaseName, AndroidSQLiteDriver())
            val stored: Map<String, List<List<String>>>
            try {
                val exercises = RoomExerciseRepository(upgraded.exerciseDao(), Dispatchers.IO)
                val goblet = exercises.observeExercises().first().single { it.name == "Goblet Squat" }
                exercises.deleteExercise(goblet.id, exercises.getExerciseContents(goblet.id)!!)
                stored = upgraded.dumpAll()
                assertFalse(stored.getValue("exercise").any { it[NAME] == "Goblet Squat" })
            } finally {
                upgraded.close()
            }
            repeat(2) {
                val reopened = database(databaseName, AndroidSQLiteDriver())
                try {
                    assertEquals(stored, reopened.dumpAll())
                } finally {
                    reopened.close()
                }
            }
        }

    private fun database(
        name: String,
        driver: SQLiteDriver,
    ): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, name)
            .applySetsmithConfiguration(driver)
            .build()

    /** Category name, name and type code of every exercise after the first [count] ids, in id order. */
    private fun SQLiteConnection.added(count: Int): List<List<String>> =
        prepare(
            "SELECT category.name, exercise.name, exercise.type FROM exercise " +
                "JOIN category ON category.id = exercise.category_id WHERE exercise.id > $count ORDER BY exercise.id",
        ).use { statement ->
            buildList { while (statement.step()) add((0 until 3).map { statement.getText(it) }) }
        }

    private fun SQLiteConnection.triggerNames(): List<String> =
        prepare("SELECT name FROM sqlite_master WHERE type = 'trigger' ORDER BY name").use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    /** The first value of [sql], or -1 when it gives no row. */
    private fun SQLiteConnection.firstLong(sql: String): Long =
        prepare(sql).use { statement -> if (statement.step()) statement.getLong(0) else -1L }

    private companion object {
        /** Indexes of columns in a `category` row. */
        const val NAME = 1
        const val POSITION = 3
    }
}
