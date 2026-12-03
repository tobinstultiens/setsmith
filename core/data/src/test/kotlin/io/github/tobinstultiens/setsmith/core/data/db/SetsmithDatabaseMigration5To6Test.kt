package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutSetDao
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The migration from schema version 5 to 6 (LOG-07): the position of each exercise within its day. Every existing
 * day must keep exactly the order it was shown in, on the framework driver and on the bundled driver the app ships.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration5To6Test {
    private val databaseName = "migration-5-6.db"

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
            file = context.getDatabasePath("migration-bundled.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    @Test
    fun version5WithLoggedWorkoutsMigratesTo6KeepsEveryRowAndShowsEveryDayInTheSameOrder() =
        runTest {
            val (before, shownOrder) =
                helper.createDatabase(5).use { connection ->
                    connection.fillLikeAVersion5Installation()
                    version7Tables.associateWith { connection.dump(it) } to connection.setIdsInVersion5DisplayOrder()
                }
            assertEquals(5, shownOrder.size)

            helper.runMigrationsAndValidate(6, ALL_MIGRATIONS).use { connection ->
                assertEquals(version7Tables, connection.tableNames())
                // Every other table is kept exactly as it was.
                (version7Tables - "workout_set").forEach { table ->
                    assertEquals(table, before.getValue(table), connection.dump(table))
                }
                // Every set keeps every value; the new last column is its exercise's place in the day.
                val sets = connection.dump("workout_set")
                assertEquals(before.getValue("workout_set"), sets.map { it.dropLast(1) })
                assertEquals(29, sets.size)
                // Positions are 0..n-1 per day, one per exercise, given in the order the exercises were first logged.
                assertEquals(shownOrder, connection.setIdsInVersion6DisplayOrder())
                assertEquals(
                    mapOf(
                        "2026-01-15" to listOf(0),
                        "2026-01-16" to listOf(0),
                        "2026-01-17" to listOf(0),
                        "2026-02-01" to listOf(0, 1, 2, 3),
                        "2026-02-03" to listOf(0, 1, 2),
                    ),
                    connection.positionsPerDay(),
                )
            }

            // The app's own queries show every day as version 5 did, day by day and over a range.
            val upgraded = fileDatabase(databaseName)
            try {
                val dao = upgraded.workoutSetDao()
                shownOrder.forEach { (date, ids) ->
                    assertEquals(date, ids, dao.observeByDate(LocalDate.parse(date)).first().map { it.id })
                }
                assertEquals(
                    shownOrder.values.flatten(),
                    dao
                        .observeBetween(
                            LocalDate.parse("2026-01-01"),
                            LocalDate.parse("2026-12-31"),
                        ).first()
                        .map { it.id },
                )
            } finally {
                upgraded.close()
            }
        }

    @Test
    fun theMigrationTo6RunsOnTheBundledDriverTheAppShipsAndKeepsTheOrder() =
        runTest {
            val shownOrder =
                bundledHelper.createDatabase(5).use { connection ->
                    connection.fillLikeAVersion5Installation()
                    connection.setIdsInVersion5DisplayOrder()
                }
            bundledHelper.runMigrationsAndValidate(6, ALL_MIGRATIONS).use { connection ->
                assertEquals(shownOrder, connection.setIdsInVersion6DisplayOrder())
            }
        }

    @Test
    fun aFreshInstallAndAnInstallUpgradedFromVersion5HaveTheSameSchemaAndPlaceNewExercisesAtTheEnd() =
        runTest {
            helper.createDatabase(5).use { it.fillLikeAVersion5Installation() }
            val date = LocalDate.parse("2026-02-03")
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install.db")
            val stored: Map<String, List<List<String>>>
            val expected: List<Long>
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                val dao = upgraded.workoutSetDao()
                val (row, squat, bench) =
                    listOf("Barbell Row", "Barbell Squat", "Barbell Bench Press").map { name ->
                        upgraded
                            .exerciseDao()
                            .observeAll()
                            .first()
                            .single { it.name == name }
                            .id
                    }
                val curl =
                    upgraded
                        .exerciseDao()
                        .observeAll()
                        .first()
                        .single { it.name == "Barbell Curl" }
                        .id
                // A migrated day: a new exercise goes to the end, a known one keeps its place.
                dao.insertAtEnd(set(curl, date = date))
                dao.insertAtEnd(set(squat, date = date))
                assertEquals(listOf(row, squat, bench, curl), dao.exerciseIdsOn(date))
                expected = listOf(curl, bench, squat, row)
                dao.reorderExercises(date, expected)
                assertEquals(expected, dao.exerciseIdsOn(date))
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }

            // Two more app starts: the order stays and no migration runs again.
            repeat(2) {
                val reopened = fileDatabase(databaseName)
                try {
                    assertEquals(stored, reopened.dumpAll())
                    assertEquals(expected, reopened.workoutSetDao().exerciseIdsOn(date))
                } finally {
                    reopened.close()
                }
            }
        }

    private suspend fun WorkoutSetDao.exerciseIdsOn(date: LocalDate): List<Long> =
        observeByDate(date).first().map { it.exerciseId }.distinct()

    /** The set ids of every day in the order version 5 showed them (`WorkoutSetDao.observeByDate` at version 5). */
    private fun SQLiteConnection.setIdsInVersion5DisplayOrder(): Map<String, List<Long>> =
        setIdsPerDay(
            "SELECT date, id FROM workout_set ORDER BY date, " +
                "(SELECT MIN(earliest.id) FROM workout_set AS earliest " +
                "WHERE earliest.date = workout_set.date AND earliest.exercise_id = workout_set.exercise_id), " +
                "set_order, id",
        )

    /** The set ids of every day in the order version 6 shows them (`WorkoutSetDao.observeByDate`). */
    private fun SQLiteConnection.setIdsInVersion6DisplayOrder(): Map<String, List<Long>> =
        setIdsPerDay(
            "SELECT date, id FROM workout_set ORDER BY date, exercise_position, " +
                "(SELECT MIN(earliest.id) FROM workout_set AS earliest " +
                "WHERE earliest.date = workout_set.date AND earliest.exercise_id = workout_set.exercise_id), " +
                "set_order, id",
        )

    private fun SQLiteConnection.setIdsPerDay(sql: String): Map<String, List<Long>> =
        prepare(sql)
            .use { statement ->
                buildList { while (statement.step()) add(statement.getText(0) to statement.getLong(1)) }
            }.groupBy({ it.first }, { it.second })

    /** The distinct exercise positions of each day, lowest first. */
    private fun SQLiteConnection.positionsPerDay(): Map<String, List<Int>> =
        prepare("SELECT DISTINCT date, exercise_position FROM workout_set ORDER BY date, exercise_position")
            .use {
                buildList { while (it.step()) add(it.getText(0) to it.getLong(1).toInt()) }
            }.groupBy({ it.first }, { it.second })
}
