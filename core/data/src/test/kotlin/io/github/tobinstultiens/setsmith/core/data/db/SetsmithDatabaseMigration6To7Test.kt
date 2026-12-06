package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.toEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The migration from schema version 6 to 7 (EXR-03): an exercise's link, own increment, default rest time, default
 * graph and star. Every existing row keeps every value, the new columns read as "not set", and the record stamp in
 * the file header stays; on the framework driver and on the bundled driver the app ships.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration6To7Test {
    private val databaseName = "migration-6-7.db"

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
            file = context.getDatabasePath("migration-6-7-bundled.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    /** The values the five new columns have on every migrated row: empty link, NULL, NULL, NULL, not starred. */
    private val notSet = listOf("", "null", "null", "null", "0")

    @Test
    fun version6WithStarterAndUserDataMigratesTo7AndKeepsEveryRowAndValue() =
        runTest {
            val before =
                helper.createDatabase(6).use { connection ->
                    connection.fillLikeAVersion6Installation()
                    version7Tables.associateWith { connection.dump(it) }
                }
            assertTrue(before.getValue("exercise").size > 40)
            assertTrue(before.getValue("workout_set").size > 20)

            helper.runMigrationsAndValidate(7, ALL_MIGRATIONS).use { connection ->
                assertEquals(version7Tables, connection.tableNames())
                // Every other table is kept exactly as it was.
                (version7Tables - "exercise").forEach { table ->
                    assertEquals(table, before.getValue(table), connection.dump(table))
                }
                // Every exercise keeps every value; the five new last columns mean "not set".
                val exercises = connection.dump("exercise")
                assertEquals(before.getValue("exercise"), exercises.map { it.dropLast(notSet.size) })
                assertEquals(listOf(notSet), exercises.map { it.takeLast(notSet.size) }.distinct())
                // The record stamp in the file header is untouched.
                assertEquals(RECORD_MARKS_STAMP.toLong(), connection.applicationId())
            }

            // The app reads every exercise as before, with none of the new extras set.
            val upgraded = fileDatabase(databaseName)
            try {
                val repository = RoomExerciseRepository(upgraded.exerciseDao(), Dispatchers.IO)
                val all = repository.observeExercises().first()
                // Every exercise there was, and the 122 that Migration16To17 adds on the way to the current version.
                assertEquals(before.getValue("exercise").size + 122, all.size)
                assertEquals(
                    before.getValue("exercise").map { it[0].toLong() },
                    all.map { it.id }.sorted().take(before.getValue("exercise").size),
                )
                all.forEach { assertNoExtras(it) }
                val squat = all.single { it.name == "Barbell Squat" }
                assertEquals("Knees out\nbrace", squat.notes)
                assertEquals("Slow", all.single { it.name == "Wrist Curl" }.notes)
                assertTrue(upgraded.marksAreCurrent())
            } finally {
                upgraded.close()
            }
        }

    @Test
    fun theMigrationTo7RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest {
            val before =
                bundledHelper.createDatabase(6).use { connection ->
                    connection.fillLikeAVersion6Installation()
                    version7Tables.associateWith { connection.dump(it) }
                }
            bundledHelper.runMigrationsAndValidate(7, ALL_MIGRATIONS).use { connection ->
                (version7Tables - "exercise").forEach { table ->
                    assertEquals(table, before.getValue(table), connection.dump(table))
                }
                val exercises = connection.dump("exercise")
                assertEquals(before.getValue("exercise"), exercises.map { it.dropLast(notSet.size) })
                assertEquals(listOf(notSet), exercises.map { it.takeLast(notSet.size) }.distinct())
                assertEquals(RECORD_MARKS_STAMP.toLong(), connection.applicationId())
            }
        }

    @Test
    fun aFreshInstallAndAnInstallUpgradedFromVersion6HaveTheSameSchemaAndStarterExercises() =
        runTest {
            helper.createDatabase(6).use { it.fillLikeAVersion6Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install-7.db")
            val stored: Map<String, List<List<String>>>
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                // Seeded exercises get no notes, link, star or defaults, on either path.
                val freshExercises =
                    RoomExerciseRepository(
                        fresh.exerciseDao(),
                        Dispatchers.IO,
                    ).observeExercises().first()
                assertTrue(freshExercises.isNotEmpty())
                freshExercises.forEach {
                    assertNoExtras(it)
                    assertEquals(it.name, "", it.notes)
                }
                assertEquals(
                    listOf(notSet),
                    fresh
                        .useReaderConnection { connection ->
                            connection.usePrepared(
                                "SELECT link, weight_increment_kg, rest_seconds, default_graph, is_favourite " +
                                    "FROM exercise",
                            ) { statement ->
                                buildList {
                                    while (statement.step()) {
                                        add((0..4).map { if (statement.isNull(it)) "null" else statement.getText(it) })
                                    }
                                }
                            }
                        }.distinct(),
                )
                // The new columns are written and read back on the upgraded file.
                val repository = RoomExerciseRepository(upgraded.exerciseDao(), Dispatchers.IO)
                val squat = repository.observeExercises().first().single { it.name == "Barbell Squat" }
                val extras =
                    squat.copy(
                        link = "https://example.com/squat",
                        weightIncrementKg = 1.25,
                        restSeconds = 150,
                        defaultGraph = GraphMetric.ESTIMATED_ONE_REP_MAX,
                        isFavourite = true,
                    )
                upgraded.exerciseDao().update(extras.toEntity())
                assertEquals(extras, repository.getExercise(squat.id))
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }

            // Two more app starts: the values stay and no migration runs again.
            repeat(2) {
                val reopened = fileDatabase(databaseName)
                try {
                    assertEquals(stored, reopened.dumpAll())
                } finally {
                    reopened.close()
                }
            }
        }

    private fun assertNoExtras(exercise: Exercise) {
        assertEquals(exercise.name, "", exercise.link)
        assertEquals(exercise.name, null, exercise.weightIncrementKg)
        assertEquals(exercise.name, null, exercise.restSeconds)
        assertEquals(exercise.name, null, exercise.defaultGraph)
        assertEquals(exercise.name, false, exercise.isFavourite)
    }

    private fun SQLiteConnection.applicationId(): Long =
        prepare("PRAGMA application_id").use { statement ->
            statement.step()
            statement.getLong(0)
        }
}
