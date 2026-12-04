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
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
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
 * The migration from schema version 9 to 10 (TLS-01): a superset's option "rest after a full round", the column
 * `rest_after_full_round`. It is additive: every existing row keeps every value, existing supersets get the option off,
 * the three triggers of version 8 are still there and still work, and the record stamp in the file header stays; on
 * the framework driver and on the bundled driver the app ships. A new installation ends with exactly the same schema.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration9To10Test {
    private val databaseName = "migration-9-10.db"
    private val date = "2026-02-03"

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
            file = context.getDatabasePath("migration-9-10-bundled.db"),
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
            helper.createDatabase(9).use { connection ->
                connection.fillLikeAVersion9Installation()
                version10Tables.associateWith { connection.dump(it) }
            }
        assertTrue(before.getValue("workout_set").size > 20)
        assertEquals(1, before.getValue("superset").size)
        assertEquals(2, before.getValue("superset_exercise").size)
        assertEquals(2, before.getValue(WORKOUT_TIME_TABLE).size)

        helper.runMigrationsAndValidate(10, ALL_MIGRATIONS).use { connection ->
            assertEquals(version10Tables, connection.tableNames())
            // Every table but `superset` is kept exactly as it was.
            (version10Tables - "superset").forEach { table ->
                assertEquals(table, before.getValue(table), connection.dump(table))
            }
            // The superset keeps every value and gets the new option, off.
            assertEquals(before.getValue("superset").map { it + "0" }, connection.dump("superset"))
            assertEquals(
                listOf("id", "date", "name", "color", "jump_between_exercises", "rest_after_full_round"),
                connection.columnNames("superset"),
            )
            assertEquals(version8Triggers, connection.triggerNames())
            // The record stamp in the file header is untouched.
            assertEquals(RECORD_MARKS_STAMP.toLong(), connection.firstLong("PRAGMA application_id"))
            assertEquals(10L, connection.firstLong("PRAGMA user_version"))
            assertEquals(-1L, connection.firstLong("PRAGMA foreign_key_check"))
            assertTheTriggersStillWork(connection)
        }
    }

    /**
     * The triggers of version 8 after the migration: a member whose last set of the day is deleted leaves its superset,
     * and the superset left with one member dissolves; its other exercise and its sets stay.
     */
    private fun assertTheTriggersStillWork(connection: SQLiteConnection) {
        val members = connection.longs("SELECT exercise_id FROM superset_exercise WHERE superset_id = 1 ORDER BY 1")
        assertEquals(2, members.size)
        val setsBefore = connection.count("workout_set")
        val leaving =
            connection.longs("SELECT id FROM workout_set WHERE date = '$date' AND exercise_id = ${members[0]}")
        // A set moved to another day leaves the member in place while it has sets left ...
        connection.execSQL("UPDATE workout_set SET date = '2026-02-05' WHERE id = ${leaving.first()}")
        assertEquals(2, connection.count("superset_exercise"))
        // ... and the last one deleted takes the member, and with it the superset, away.
        connection.execSQL("DELETE FROM workout_set WHERE date = '$date' AND exercise_id = ${members[0]}")
        assertEquals(0, connection.count("superset_exercise"))
        assertEquals(0, connection.count("superset"))
        assertEquals(setsBefore - leaving.size + 1, connection.count("workout_set"))
        assertTrue(connection.longs("SELECT id FROM workout_set WHERE exercise_id = ${members[1]}").isNotEmpty())
    }

    @Test
    fun version9WithStarterAndUserDataMigratesTo10AndKeepsEveryRow() = runTest { migratesAndKeepsEveryRow(helper) }

    @Test
    fun theMigrationTo10RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest { migratesAndKeepsEveryRow(bundledHelper) }

    @Test
    fun aFreshInstallAndAnInstallUpgradedFromVersion9HaveTheSameSchemaAndStoreTheOptionAcrossAppStarts() =
        runTest {
            helper.createDatabase(9).use { it.fillLikeAVersion9Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install-10.db")
            val stored: Map<String, List<List<String>>>
            val day = LocalDate.parse(date)
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                assertEquals(version8Triggers, upgraded.schema().filter { it[0] == "trigger" }.map { it[1] })
                // The option is read, written and read back on the upgraded file.
                val supersets =
                    RoomSupersetRepository(upgraded.supersetDao(), upgraded.workoutTransferDao(), Dispatchers.IO)
                val existing = supersets.observeSupersetsOn(day).first().single()
                assertEquals(false, existing.restAfterFullRound)
                val changed = existing.settings.copy(restAfterFullRound = true)
                assertEquals(SupersetWriteResult.Done(existing.id), supersets.updateSuperset(existing.id, changed))
                assertEquals(
                    listOf(existing.copy(restAfterFullRound = true)),
                    supersets.observeSupersetsOn(day).first(),
                )
                assertTrue(upgraded.marksAreCurrent())
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }
            assertEquals(
                listOf(listOf("1", date, "Superset 1", "-1739917", "0", "1")),
                stored.getValue("superset"),
            )

            // Two more app starts: the rows stay and no migration runs again.
            repeat(2) {
                val reopened = fileDatabase(databaseName)
                try {
                    assertEquals(stored, reopened.dumpAll())
                    val supersets =
                        RoomSupersetRepository(reopened.supersetDao(), reopened.workoutTransferDao(), Dispatchers.IO)
                    assertEquals(
                        listOf(true),
                        supersets.observeSupersetsOn(day).first().map(Superset::restAfterFullRound),
                    )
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
