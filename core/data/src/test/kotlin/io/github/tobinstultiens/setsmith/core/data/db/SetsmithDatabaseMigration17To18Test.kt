package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.db.migration.Migration16To17
import io.github.tobinstultiens.setsmith.core.data.db.migration.Migration17To18
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterData
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterMeasurements
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterPlates
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentGuess
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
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
 * The migration from schema version 17 to 18 (EQP-01): every exercise gets its equipment. Checked on the framework
 * driver and on the bundled driver the app ships, on a version 17 database made from the exported schema with what an
 * installation holds by then (workouts with record marks, drops and planned sets, routines with predefined sets and
 * supersets, goals, plates, the body tracker, its own categories and exercises, and the larger library that
 * `Migration16To17` added), and what the user changed:
 *
 * - library exercises left as they are get the library's equipment;
 * - a library exercise renamed ("Dumbbell Curl" to a name with an equipment word, and to one without; "Plank" to
 *   "plank", which is no longer exactly a library name) gets the guess from its new name;
 * - own exercises get the guess: "Kettlebell Halo" kettlebell, "My Machine Smith Thing" machine, "Stretching" none;
 * - a deleted library exercise stays deleted;
 * - nothing else changes: every other table row for row, and every other column of every exercise.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration17To18Test {
    private val databaseName = "migration-17-18.db"
    private val bundledName = "migration-17-18-bundled.db"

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

    /** The equipment of every library exercise as the seed stores it, by name. */
    private val seeded: Map<String, String> =
        StarterData.categories
            .flatMap { it.exercises }
            .associate { it.name to EquipmentCodes.encode(it.equipment) }

    /**
     * What a version 17 installation holds: version 16's data, the larger library as `Migration16To17` added it, and
     * then the user's changes; "Dumbbell Curl" is renamed to [curlName].
     */
    private suspend fun SQLiteConnection.fillLikeAVersion17Installation(curlName: String) {
        fillLikeAVersion16Installation()
        Migration16To17.migrate(this)
        execSQL("UPDATE exercise SET name = '$curlName' WHERE name = 'Dumbbell Curl'")
        execSQL("UPDATE exercise SET name = 'plank' WHERE name = 'Plank'")
        execSQL("DELETE FROM exercise WHERE name = 'Goblet Squat'")
        execSQL(
            "INSERT INTO exercise (name, category_id, type, notes) SELECT 'Kettlebell Halo', id, 'WEIGHT_AND_REPS', " +
                "'slow' FROM category WHERE name = 'Shoulders'",
        )
        execSQL(
            "INSERT INTO exercise (name, category_id, type, is_favourite) " +
                "SELECT 'My Machine Smith Thing', id, 'WEIGHT_AND_REPS', 1 FROM category WHERE name = 'Chest'",
        )
        execSQL(
            "INSERT INTO exercise (name, category_id, type) SELECT 'Stretching', id, 'TIME' FROM category " +
                "WHERE name = 'Mobility'",
        )
        // Sets of a renamed library exercise, of an own one and of an untouched library one, one a record.
        execSQL(
            "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps, is_personal_record) " +
                "SELECT id, '2026-12-01', 1, 16.0, 10, 1 FROM exercise " +
                "WHERE name IN ('$curlName', 'Kettlebell Halo', 'Lat Pulldown')",
        )
        execSQL(
            "INSERT INTO routine_exercise (routine_day_id, exercise_id, position) " +
                "SELECT (SELECT MIN(id) FROM routine_day), id, 9 FROM exercise WHERE name = 'Kettlebell Halo'",
        )
    }

    private suspend fun migratesAndKeepsEveryOtherValue(
        helper: MigrationTestHelper,
        curlName: String,
        curlEquipment: String,
    ) {
        var applicationId = 0L
        val before =
            helper.createDatabase(17).use { connection ->
                connection.fillLikeAVersion17Installation(curlName)
                applicationId = connection.firstLong("PRAGMA application_id")
                dataTables.associateWith { connection.dump(it) }
            }
        val exercisesBefore = before.getValue("exercise")
        assertTrue(before.getValue("workout_set").any { it.contains("DROP") })
        assertTrue(before.getValue(GOAL_TABLE).isNotEmpty())
        assertTrue(before.getValue("routine_exercise").isNotEmpty())
        assertTrue(exercisesBefore.size > 168)

        helper.runMigrationsAndValidate(18, ALL_MIGRATIONS).use { connection ->
            assertEquals(dataTables, connection.tableNames())
            // Every other table is kept exactly as it was: sets and their record marks, routines, goals, plates.
            (dataTables - "exercise").forEach { table ->
                assertEquals(table, before.getValue(table), connection.dump(table))
            }
            // Every exercise keeps every value it had, in the same rows; only the new last column is added.
            val exercises = connection.dump("exercise")
            assertEquals(exercisesBefore, exercises.map { it.dropLast(1) })
            val equipment = exercises.associate { it[NAME] to it.last() }

            // Untouched library exercises: the list's equipment.
            assertEquals("machine,cable", equipment["Lat Pulldown"])
            assertEquals("dumbbell,kettlebell", equipment["Farmer's Walk"])
            assertEquals("", equipment["Ab Wheel Rollout"])
            assertEquals("bodyweight", equipment["Push-Up"])
            // Renamed library exercises: the guess from the new name.
            assertEquals(curlEquipment, equipment[curlName])
            assertEquals("", equipment["plank"])
            // Own exercises, of this version and of earlier ones: the guess.
            assertEquals("kettlebell", equipment["Kettlebell Halo"])
            assertEquals("machine", equipment["My Machine Smith Thing"])
            assertEquals("", equipment["Stretching"])
            assertEquals("", equipment["Hip Opener"])
            assertEquals("", equipment["Wrist Curl"])
            // Deleted stays deleted, and nothing was added.
            assertFalse(equipment.containsKey("Goblet Squat"))
            assertFalse(equipment.containsKey("Dumbbell Curl"))
            // Every exercise as the rule says: the library's by exact name, else today's guess.
            exercises.forEach { row ->
                val name = row[NAME]
                val expected = seeded[name] ?: EquipmentCodes.encode(EquipmentGuess.fromName(name))
                assertEquals(name, expected, row.last())
            }
            assertEquals(18L, connection.firstLong("PRAGMA user_version"))
            assertEquals(applicationId, connection.firstLong("PRAGMA application_id"))
            assertEquals(-1L, connection.firstLong("PRAGMA foreign_key_check"))
            assertEquals(currentTriggers, connection.triggerNames())
        }
    }

    @Test
    fun aRenamedExerciseWithoutAnEquipmentWordGetsNoneAndEveryOtherValueIsKept() =
        runTest { migratesAndKeepsEveryOtherValue(helper, curlName = "Curl", curlEquipment = "") }

    @Test
    fun aRenamedExerciseWithAnEquipmentWordGetsTheGuess() =
        runTest {
            migratesAndKeepsEveryOtherValue(
                helper,
                curlName = "Seated Dumbbell Curl",
                curlEquipment = "dumbbell",
            )
        }

    @Test
    fun theMigrationTo18RunsOnTheBundledDriverTheAppShips() =
        runTest { migratesAndKeepsEveryOtherValue(bundledHelper, curlName = "Curl", curlEquipment = "") }

    /** The app opens the user's version 17 database as 18 (Room runs the migration) and reads the equipment back. */
    @Test
    fun theUsersVersion17DatabaseOpensAs18WithTheEquipment() =
        runTest {
            helper.createDatabase(17).use { it.fillLikeAVersion17Installation("Curl") }
            val upgraded = database(databaseName, AndroidSQLiteDriver())
            try {
                val exercises = RoomExerciseRepository(upgraded.exerciseDao(), Dispatchers.IO)
                val byName = exercises.observeExercises().first().associate { it.name to it.equipment }
                assertEquals(setOf(Equipment.MACHINE, Equipment.CABLE), byName["Lat Pulldown"])
                assertEquals(setOf(Equipment.KETTLEBELL), byName["Kettlebell Halo"])
                assertEquals(setOf(Equipment.MACHINE), byName["My Machine Smith Thing"])
                assertEquals(emptySet<Equipment>(), byName["Stretching"])
                assertEquals(emptySet<Equipment>(), byName["Curl"])
                assertTrue(byName.size > 168)
            } finally {
                upgraded.close()
            }
        }

    /**
     * An installation whose starter data was never touched ends, row for row and with the same schema, as a new
     * installation at version 18; on both drivers.
     */
    private suspend fun anUntouchedInstallationEndsAsANewOne(
        helper: MigrationTestHelper,
        name: String,
        driver: SQLiteDriver,
    ) {
        helper.createDatabase(17).use { connection ->
            connection.insertStarterDataAsVersion16Did()
            Migration16To17.migrate(connection)
            StarterMeasurements.insertInto(connection)
            StarterPlates.insertInto(connection)
        }
        val upgraded = database(name, driver)
        val fresh = database("fresh-install-18-${driver::class.simpleName}.db", driver)
        try {
            val freshRows = fresh.dumpAll()
            assertEquals(freshRows, upgraded.dumpAll())
            assertEquals(fresh.schema(), upgraded.schema())
            assertEquals(168, freshRows.getValue("exercise").size)
            assertEquals(162, freshRows.getValue("exercise").count { it.last().isNotEmpty() })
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

    /** The migration runs once: equipment changed after the update stays as changed when the app opens again. */
    @Test
    fun theMigrationRunsOnceAndALaterChangeIsKept() =
        runTest {
            helper.createDatabase(17).use { it.fillLikeAVersion17Installation("Curl") }
            val first = database(databaseName, AndroidSQLiteDriver())
            val stored: Map<String, List<List<String>>>
            try {
                first.exerciseDao().let { dao ->
                    val pulldown = dao.observeAll().first().single { it.name == "Lat Pulldown" }
                    dao.update(pulldown.copy(equipment = ""))
                }
                stored = first.dumpAll()
            } finally {
                first.close()
            }
            val reopened = database(databaseName, AndroidSQLiteDriver())
            try {
                assertEquals(stored, reopened.dumpAll())
                assertEquals(
                    "",
                    reopened
                        .exerciseDao()
                        .observeAll()
                        .first()
                        .single { it.name == "Lat Pulldown" }
                        .equipment,
                )
            } finally {
                reopened.close()
            }
        }

    /** The migration's frozen copy of the library is the seed's equipment, name by name, as stored. */
    @Test
    fun theFrozenLibraryIsTheSeedsEquipment() {
        assertEquals(seeded, Migration17To18.LIBRARY)
        assertEquals(168, Migration17To18.LIBRARY.size)
    }

    /** The migration's frozen copy of the guess gives what `EquipmentGuess` gives, as stored, on a list of names. */
    @Test
    fun theFrozenGuessAgreesWithTheDomainRule() {
        val names =
            seeded.keys +
                listOf(
                    "Kettlebell Halo",
                    "My Machine Smith Thing",
                    "Stretching",
                    "Seated Dumbbell Curl",
                    "Curl",
                    "plank",
                    "DUMBBELL",
                    "single-arm dUmBbElL row",
                    "Woodchop (cable)",
                    "Curl/ez-bar",
                    "EZ Bar Curl",
                    "ez  bar",
                    "EZBar Curl",
                    "EZ-Barbell",
                    "Dumbbells Press",
                    "Cables",
                    "Machined Row",
                    "Smithy Press",
                    "Dumbbell2 Press",
                    "Cableé",
                    "Übung Cable",
                    "Kettlebell or Dumbbell Cable Barbell Machine",
                    "Smith Machine Hack Squat",
                    "",
                    "   ",
                )
        names.forEach { name ->
            assertEquals(name, EquipmentCodes.encode(EquipmentGuess.fromName(name)), Migration17To18.guess(name))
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

    private fun SQLiteConnection.triggerNames(): List<String> =
        prepare("SELECT name FROM sqlite_master WHERE type = 'trigger' ORDER BY name").use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    /** The first value of [sql], or -1 when it gives no row. */
    private fun SQLiteConnection.firstLong(sql: String): Long =
        prepare(sql).use { statement -> if (statement.step()) statement.getLong(0) else -1L }

    private companion object {
        /** The index of the name in an `exercise` row. */
        const val NAME = 1
    }
}
