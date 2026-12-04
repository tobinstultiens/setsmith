package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The migration from schema version 8 to 9 (LOG-10): the table `workout_time`. It is additive: every existing row
 * keeps every value, the new table starts empty, the triggers of version 8 stay, and the record stamp in the file
 * header stays; on the framework driver and on the bundled driver the app ships. A new installation ends with exactly
 * the same schema.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration8To9Test {
    private val databaseName = "migration-8-9.db"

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
            file = context.getDatabasePath("migration-8-9-bundled.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    private val version8Triggers =
        listOf(
            "superset_dissolves_below_two",
            "superset_exercise_leaves_with_last_set",
            "superset_exercise_leaves_with_moved_set",
        )

    private suspend fun migratesAndKeepsEveryRow(helper: MigrationTestHelper) {
        val before =
            helper.createDatabase(8).use { connection ->
                connection.fillLikeAVersion8Installation()
                version8Tables.associateWith { connection.dump(it) }
            }
        assertTrue(before.getValue("workout_set").size > 20)
        assertEquals(2, before.getValue("superset_exercise").size)

        helper.runMigrationsAndValidate(9, ALL_MIGRATIONS).use { connection ->
            assertEquals(version10Tables, connection.tableNames())
            // Every existing table is kept exactly as it was; the new one is empty.
            version8Tables.forEach { table -> assertEquals(table, before.getValue(table), connection.dump(table)) }
            assertEquals(0, connection.count(WORKOUT_TIME_TABLE))
            assertEquals(version8Triggers, connection.triggerNames())
            // The record stamp in the file header is untouched.
            assertEquals(RECORD_MARKS_STAMP.toLong(), connection.firstLong("PRAGMA application_id"))
            assertEquals(9L, connection.firstLong("PRAGMA user_version"))
            assertEquals(-1L, connection.firstLong("PRAGMA foreign_key_check"))
        }
    }

    @Test
    fun version8WithStarterAndUserDataMigratesTo9AndKeepsEveryRow() = runTest { migratesAndKeepsEveryRow(helper) }

    @Test
    fun theMigrationTo9RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest { migratesAndKeepsEveryRow(bundledHelper) }

    @Test
    fun aFreshInstallAndAnInstallUpgradedFromVersion8HaveTheSameSchemaAndKeepTimesAcrossAppStarts() =
        runTest {
            helper.createDatabase(8).use { it.fillLikeAVersion8Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install-9.db")
            val stored: Map<String, List<List<String>>>
            val date = LocalDate.parse("2026-02-03")
            val start = TimePoint(Instant.parse("2026-02-03T17:00:00.250Z"), ZoneOffset.ofHours(1))
            val end = TimePoint(Instant.parse("2026-02-03T18:10:00Z"), ZoneOffset.ofHours(1))
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                // The new table is written and read back on the upgraded file, to the millisecond and offset.
                val times = RoomWorkoutTimeRepository(upgraded.workoutTimeDao(), Dispatchers.IO)
                assertEquals(TimerStart.STARTED, times.startWorkoutTime(date, start))
                assertTrue(times.stopWorkoutTime(date, end))
                assertEquals(WorkoutTime(date, start, end), times.observeWorkoutTime(date).first())
                assertTrue(upgraded.marksAreCurrent())
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }
            assertEquals(
                listOf(listOf("2026-02-03", "1770138000250", "3600", "1770142200000", "3600")),
                stored.getValue(WORKOUT_TIME_TABLE),
            )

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

    /** The first value of [sql], or -1 when it gives no row. */
    private fun SQLiteConnection.firstLong(sql: String): Long =
        prepare(sql).use { statement -> if (statement.step()) statement.getLong(0) else -1L }
}
