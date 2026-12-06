package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeightRule
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.PlanWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The migration from schema version 15 to 16 (EFF-01): effort, drop sets, planned targets and planned sets. It only
 * adds: every table of a populated version 15 installation (workouts with comments, ticks and marks, supersets,
 * workout times, routines with predefined sets and supersets, goals, plates, the body tracker with goals) keeps every
 * row and value; `workout_set` gains six columns and every existing set reads as done, with no effort, no plan and no
 * drop; `predefined_set` gains three and every predefined set plans nothing more than its values. The triggers and the
 * record stamp stay. On the framework driver and on the bundled driver the app ships; a new installation ends with
 * exactly the same schema, and the upgraded file takes drops, efforts, plans and planned sets.
 */
@RunWith(AndroidJUnit4::class)
class SetsmithDatabaseMigration15To16Test {
    private val databaseName = "migration-15-16.db"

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
            file = context.getDatabasePath("migration-15-16-bundled.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = SetsmithDatabase::class,
        )

    private suspend fun migratesAndKeepsEveryRow(helper: MigrationTestHelper) {
        val before =
            helper.createDatabase(15).use { connection ->
                connection.fillLikeAVersion15Installation()
                dataTables.associateWith { connection.dump(it) }
            }
        val sets = before.getValue("workout_set")
        val predefined = before.getValue("predefined_set")
        // Real rows: sets of several days and exercises, with comments, ticks and marks; predefined sets with fixed and
        // blank fields.
        assertTrue(sets.size >= 10)
        assertEquals(5, predefined.size)
        assertTrue(sets.any { it[COMMENT] != "" } && sets.any { it[COMPLETED] == "1" } && sets.any { it[MARK] == "1" })

        helper.runMigrationsAndValidate(16, ALL_MIGRATIONS).use { connection ->
            assertEquals(dataTables, connection.tableNames())
            // Every other table is kept exactly as it was.
            (dataTables - "workout_set" - "predefined_set").forEach { table ->
                assertEquals(table, before.getValue(table), connection.dump(table))
            }
            // `workout_set` keeps every row and value and gains six columns: no effort, no plan, no drop percentage,
            // and done.
            val migratedSets = connection.dump("workout_set")
            assertEquals(sets, migratedSets.map { it.dropLast(SET_COLUMNS_ADDED.size) })
            assertEquals(
                setOf(listOf("null", "null", "null", "null", "null", "0")),
                migratedSets.map { it.takeLast(SET_COLUMNS_ADDED.size) }.toSet(),
            )
            assertEquals(SET_COLUMNS_ADDED, connection.columnNames("workout_set").takeLast(SET_COLUMNS_ADDED.size))
            // `predefined_set` keeps every row and value and gains three columns, all empty.
            val migratedPredefined = connection.dump("predefined_set")
            assertEquals(predefined, migratedPredefined.map { it.dropLast(PREDEFINED_COLUMNS_ADDED.size) })
            assertEquals(
                setOf(listOf("null", "null", "null")),
                migratedPredefined.map { it.takeLast(PREDEFINED_COLUMNS_ADDED.size) }.toSet(),
            )
            assertEquals(
                PREDEFINED_COLUMNS_ADDED,
                connection.columnNames("predefined_set").takeLast(PREDEFINED_COLUMNS_ADDED.size),
            )
            assertEquals(currentTriggers, connection.triggerNames())
            // The record stamp in the file header is untouched: no migrated set is a drop or planned.
            assertEquals(RECORD_MARKS_STAMP.toLong(), connection.firstLong("PRAGMA application_id"))
            assertEquals(16L, connection.firstLong("PRAGMA user_version"))
            assertEquals(-1L, connection.firstLong("PRAGMA foreign_key_check"))
        }
    }

    @Test
    fun version15WithWorkoutsAndRoutinesMigratesTo16AndKeepsEveryRow() = runTest { migratesAndKeepsEveryRow(helper) }

    @Test
    fun theMigrationTo16RunsOnTheBundledDriverTheAppShipsAndKeepsEveryRow() =
        runTest { migratesAndKeepsEveryRow(bundledHelper) }

    @Test
    fun aFreshInstallAndAnUpgradedOneHaveTheSameSchemaAndMigratedSetsReadAsDone() =
        runTest {
            helper.createDatabase(15).use { it.fillLikeAVersion15Installation() }
            val upgraded = fileDatabase(databaseName)
            val fresh = fileDatabase("fresh-install-16.db")
            val stored: Map<String, List<List<String>>>
            try {
                assertEquals(fresh.schema(), upgraded.schema())
                val workouts =
                    RoomWorkoutRepository(upgraded.workoutSetDao(), upgraded.workoutCommentDao(), Dispatchers.IO)
                val exercises = RoomExerciseRepository(upgraded.exerciseDao(), Dispatchers.IO)
                val routines = RoomPredefinedSetRepository(upgraded.routineDao(), Dispatchers.IO)
                val dates = workouts.getWorkoutDates()
                val all = dates.flatMap { workouts.observeSetsOn(it).first() }
                assertTrue(all.size >= 10)
                // Every migrated set is a done set without effort, plan or drop.
                all.forEach { set ->
                    assertFalse(set.isPlanned)
                    assertEquals(null, set.effort)
                    assertEquals(SetPlan.None, set.plan)
                    assertEquals(null, set.dropPercent)
                    assertEquals(SetType.NORMAL, set.setType)
                }
                // Done sets are every set, so the dates of workouts and the dates with sets are the same.
                assertEquals(dates, workouts.getDatesWithSets())
                // Every migrated predefined set plans nothing more than its values.
                val predefined = routines.observeDayPredefinedSets(2).first()
                assertTrue(predefined.isNotEmpty())
                assertTrue(predefined.all { it.plan == PredefinedSetPlan.None })

                takesTheNewData(workouts, exercises, routines, all)
                assertEquals(emptyList<String>(), upgraded.pragmaRows("PRAGMA foreign_key_check"))
                stored = upgraded.dumpAll()
            } finally {
                upgraded.close()
                fresh.close()
            }

            // Two more app starts: nothing changes and no migration runs again.
            repeat(2) {
                val reopened = fileDatabase(databaseName)
                try {
                    assertEquals(stored, reopened.dumpAll())
                } finally {
                    reopened.close()
                }
            }
        }

    /**
     * The upgraded file takes the new data on its migrated rows: an effort and a drop under a migrated set, a plan on
     * a migrated predefined set, and a planned set on a new day that is made done.
     */
    private suspend fun takesTheNewData(
        workouts: RoomWorkoutRepository,
        exercises: RoomExerciseRepository,
        routines: RoomPredefinedSetRepository,
        migrated: List<WorkoutSet>,
    ) {
        val heavy = migrated.filter { it.weightKg > 0 && it.reps > 0 }.maxBy { it.weightKg }
        workouts.updateSetValuesAndEffort(heavy, EffortEdit.To(Effort.of(9)))
        val drop = workouts.addDrop(heavy.id, heavy.copy(id = 0, weightKg = heavy.weightKg - 20, dropPercent = null))
        assertNotNull(drop)
        assertEquals(Effort.of(9), workouts.getSet(heavy.id)?.effort)
        assertEquals(heavy.id, drop?.parentSetId)
        assertEquals(SetType.DROP, drop?.setType)

        val predefined = routines.observeDayPredefinedSets(2).first().first { it.values.reps != null }
        val plan = PredefinedSetPlan(repsMax = predefined.values.reps!! + 3, effort = Effort.of(8))
        val bench = exercises.getExercise(heavy.exerciseId)!!
        assertTrue(routines.updatePredefinedSetPlan(predefined.id, plan, bench.type) is PlanWriteResult.Saved)

        val day = LocalDate.of(2026, 3, 1)
        val planned =
            workouts.addSetWithDrops(
                WorkoutSet(exerciseId = bench.id, date = day, weightKg = 100.0, reps = 5, isPlanned = true),
                listOf(WorkoutSet(exerciseId = bench.id, date = day, weightKg = 70.0, reps = 5, dropPercent = 70)),
            )
        // A day with only planned sets is not a workout, but it is not empty.
        assertFalse(day in workouts.getWorkoutDates())
        assertTrue(day in workouts.getDatesWithSets())
        val rule = DropWeightRule { parentKg, percent -> parentKg * percent / 100 }
        val done =
            workouts.markSetDone(planned.id, SetValues(weightKg = 110.0, reps = 5), EffortEdit.Keep, rule, RECORDS)
        assertTrue(done is SetDoneResult.Done)
        assertTrue(day in workouts.getWorkoutDates())
        val chain = workouts.observeSetsOn(day).first()
        assertEquals(listOf(false, true), chain.map { it.isPlanned })
        assertEquals(77.0, chain[1].weightKg, 0.0)
    }

    private fun SQLiteConnection.triggerNames(): List<String> =
        prepare("SELECT name FROM sqlite_master WHERE type = 'trigger' ORDER BY name").use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    private fun SQLiteConnection.columnNames(table: String): List<String> =
        prepare("PRAGMA table_info($table)").use { statement ->
            buildList { while (statement.step()) add(statement.getText(1)) }
        }

    /** The first value of [sql], or -1 when it gives no row. */
    private fun SQLiteConnection.firstLong(sql: String): Long =
        prepare(sql).use { statement -> if (statement.step()) statement.getLong(0) else -1L }

    private companion object {
        val SET_COLUMNS_ADDED =
            listOf("effort", "plan_reps_min", "plan_reps_max", "plan_effort", "drop_percent", "is_planned")
        val PREDEFINED_COLUMNS_ADDED = listOf("reps_max", "effort", "drops")

        /** Indexes of columns in a version 15 `workout_set` row. */
        const val COMMENT = 9
        const val COMPLETED = 10
        const val MARK = 11

        val RECORDS = RecordRule(PersonalRecords::recordSetIds)
    }
}
