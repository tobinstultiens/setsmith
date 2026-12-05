package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.MoveWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Moving part of a workout (GAP-02) on the real repositories and a seeded database, with the bundled SQLite driver
 * the app ships ([BundledDriverPartialMoveTest]) and the framework driver ([InMemoryPartialMoveTest]).
 *
 * Every move is checked against a full dump of every table: no set is lost or duplicated (the sets of both days,
 * without their date, order, position and record mark, are the same multiset before and after), only the moved rows
 * change their date, the rows left behind only their order and position, and the workout comment and time stay. A
 * failure injected at any write leaves the whole database as it was. The record marks are right on both days, and the
 * supersets follow the rule for fewer than two exercises on both days.
 */
abstract class PartialMoveStorageTest {
    internal lateinit var database: SetsmithDatabase
    private lateinit var workouts: RoomWorkoutRepository
    private lateinit var supersets: RoomSupersetRepository
    private lateinit var times: RoomWorkoutTimeRepository
    private lateinit var move: MoveWorkoutUseCase
    private lateinit var save: SaveSetUseCase
    private lateinit var bench: Exercise
    private lateinit var squat: Exercise
    private lateinit var row: Exercise
    private lateinit var run: Exercise
    private lateinit var logged: Map<String, WorkoutSet>

    /** The day moved from: bench (two sets), squat (two), row and a run, a workout comment and a workout time. */
    private val day = LocalDate.of(2026, 12, 2)

    /** The day moved to: a lower bench set and a squat. */
    private val later = LocalDate.of(2026, 12, 4)

    internal abstract fun openDatabase(): SetsmithDatabase

    internal abstract fun deleteDatabase()

    @Before
    fun setUp() {
        deleteDatabase()
        database = openDatabase()
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        val transfers = RoomWorkoutTransferRepository(database.workoutTransferDao(), Dispatchers.IO)
        supersets = RoomSupersetRepository(database.supersetDao(), database.workoutTransferDao(), Dispatchers.IO)
        times = RoomWorkoutTimeRepository(database.workoutTimeDao(), Dispatchers.IO)
        move = MoveWorkoutUseCase(workouts, transfers, supersets, times)
        save =
            SaveSetUseCase(
                workouts,
                RebuildPersonalRecordsUseCase(
                    RoomRecordMarkRepository(database.workoutSetDao(), database, Dispatchers.IO),
                ),
                FakeSetAutomation(),
            )
        runBlocking { fill() }
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabase()
    }

    private suspend fun fill() {
        val exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        val all = exercises.observeExercises().first()
        bench = all.single { it.name == "Barbell Bench Press" }
        squat = all.single { it.name == "Barbell Squat" }
        run = all.single { it.name == "Running" }
        row = all.first { it.type == ExerciseType.WEIGHT_AND_REPS && it.id !in listOf(bench.id, squat.id) }
        logged =
            linkedMapOf(
                "bench1" to log(bench, day, 100.0, comment = "Belt on", completed = true),
                "bench2" to log(bench, day, 102.5, comment = "Paused"),
                "squat1" to log(squat, day, 140.0, completed = true),
                "squat2" to log(squat, day, 145.0),
                "row1" to log(row, day, 60.0),
                "run1" to log(run, day, 0.0, comment = "Easy"),
                "laterBench" to log(bench, later, 90.0),
                "laterSquat" to log(squat, later, 150.0, completed = true),
            )
        workouts.saveWorkoutComment(WorkoutComment(day, "Heavy day"))
        val start = TimePoint(day.atTime(17, 0).toInstant(ZoneOffset.UTC), ZoneOffset.ofHours(1))
        times.saveWorkoutTime(WorkoutTime(day, start, start.copy(instant = start.instant.plusSeconds(4500))), null)
        database.rebuildAndStampMarks()
    }

    private suspend fun log(
        exercise: Exercise,
        date: LocalDate,
        kg: Double,
        comment: String = "",
        completed: Boolean = false,
    ): WorkoutSet {
        val values =
            if (exercise.type == ExerciseType.WEIGHT_AND_REPS) {
                SetValues(weightKg = kg, reps = 5)
            } else {
                SetValues(distanceMetres = 5000.0, durationSeconds = 1500)
            }
        val set = (save(exercise, date, values) as SaveSetResult.Saved).set
        if (comment.isNotEmpty()) workouts.updateSetComment(set.id, comment)
        if (completed) workouts.updateSetCompleted(set.id, true)
        return set
    }

    private fun id(name: String) = logged.getValue(name).id

    /** Every set of the day except the sets [moved]: what the review leaves unticked. */
    private suspend fun keepingAllBut(vararg moved: String): Set<Long> =
        sets(day).map { it.id }.toSet() - moved.map(::id).toSet()

    private suspend fun sets(date: LocalDate) = workouts.observeSetsOn(date).first()

    private suspend fun supersetsOn(date: LocalDate) = supersets.observeSupersetsOn(date).first()

    private suspend fun group(
        vararg exercises: Exercise,
        name: String = "Arms",
    ): Superset {
        val result = supersets.createSuperset(day, exercises.map { it.id }, SupersetSettings(name, RED))
        val id = (result as SupersetWriteResult.Done).supersetId!!
        return supersetsOn(day).single { it.id == id }
    }

    private suspend fun marked(): Set<Long> =
        database.useReaderConnection { connection ->
            connection.usePrepared("SELECT id FROM workout_set WHERE is_personal_record = 1") {
                buildSet { while (it.step()) add(it.getLong(0)) }
            }
        }

    /** Makes the next matching write of the writer connection fail, as a crash or a full disk would. */
    private suspend fun failOn(trigger: String) =
        database.useWriterConnection { connection ->
            connection.usePrepared("DROP TRIGGER IF EXISTS temp.fail") { it.step() }
            connection.usePrepared("CREATE TEMP TRIGGER fail $trigger BEGIN SELECT RAISE(ABORT, 'interrupted'); END") {
                it.step()
            }
        }

    /** The rows of `workout_set` in [dump] without the columns a move may change, sorted: the multiset of sets. */
    private fun setContents(dump: Map<String, List<List<String>>>): List<List<String>> {
        val table = dump.getValue("workout_set")
        val changing = setOf("date", "set_order", "exercise_position", "is_personal_record")
        val kept =
            table
                .first()
                .withIndex()
                .filter { it.value !in changing }
                .map { it.index }
        return table.drop(1).map { row -> kept.map { row[it] } }.sortedBy { it.joinToString("|") }
    }

    /** No set was lost, duplicated or changed in its values, comment, tick, type or exercise. */
    private fun assertNoSetLostOrDuplicated(
        before: Map<String, List<List<String>>>,
        after: Map<String, List<List<String>>>,
    ) {
        assertEquals(before.getValue("workout_set").size, after.getValue("workout_set").size)
        assertEquals(setContents(before), setContents(after))
    }

    /** Every superset has at least two members, next to each other, each with sets that day; the file is sound. */
    private suspend fun assertSupersetInvariants() {
        val all = database.dumpEverything()
        val members = all.getValue("superset_exercise").drop(1)
        for (superset in all.getValue("superset").drop(1)) {
            val id = superset[0]
            val ofIt = members.filter { it[0] == id }
            assertTrue("superset $id has ${ofIt.size} members", ofIt.size >= 2)
            val order = WorkoutOrder.exerciseIds(sets(LocalDate.parse(superset[1])))
            val places = ofIt.map { order.indexOf(it[2].toLong()) }.sorted()
            assertTrue("members of $id have sets that day: $places", places.first() >= 0)
            assertEquals("members of $id are next to each other", ofIt.size - 1, places.last() - places.first())
        }
        assertEquals(listOf("ok"), database.pragmaRows("PRAGMA integrity_check"))
        assertEquals(emptyList<String>(), database.pragmaRows("PRAGMA foreign_key_check"))
    }

    /** The positions are 0, 1, 2, ... and each exercise's sets are numbered 1, 2, 3, ... on [date]. */
    private suspend fun assertRanksClosed(date: LocalDate) {
        val daySets = WorkoutOrder.sort(sets(date))
        val exercises = daySets.map { it.exerciseId }.distinct()
        val positions = exercises.map { id -> daySets.first { it.exerciseId == id }.exercisePosition }
        assertEquals("positions on $date", exercises.indices.toList(), positions)
        for (exerciseId in exercises) {
            val orders = daySets.filter { it.exerciseId == exerciseId }.map { it.order }
            assertEquals(orders.sorted(), orders)
            assertEquals(orders.toSet().size, orders.size)
        }
    }

    @Test
    fun aMoveOfOneSetChangesOnlyThatRowAndTheRanksItLeaves() =
        runBlocking {
            val before = database.dumpEverything()
            val plan = move.plan(day, later, keepingAllBut("bench1"))

            assertEquals(WorkoutMoveResult.Moved(plan), move(plan))

            val after = database.dumpEverything()
            assertNoSetLostOrDuplicated(before, after)
            assertEquals(
                "comment, time, supersets, the header and the rest as they were",
                before - "workout_set",
                after - "workout_set",
            )
            val moved = workouts.getSet(id("bench1"))!!
            assertEquals(listOf(later, 2), listOf(moved.date, moved.order))
            assertEquals(listOf("Belt on", true), listOf(moved.comment, moved.isCompleted))
            // The bench is on both days now; on the day it came from, its other set is set 1.
            assertEquals(listOf(id("bench2")), sets(day).filter { it.exerciseId == bench.id }.map { it.id })
            assertEquals(1, workouts.getSet(id("bench2"))!!.order)
            assertRanksClosed(day)
            assertTrue(database.marksAreCurrent())
            assertEquals(0, database.workoutSetDao().rebuildAllMarks(recordRule))
        }

    @Test
    fun aMoveOfWholeExercisesAppendsThemAndTheSourceDayClosesRanks() =
        runBlocking {
            val before = database.dumpEverything()
            val plan = move.plan(day, later, keepingAllBut("squat1", "squat2", "row1"))

            assertTrue(move(plan) is WorkoutMoveResult.Moved)

            assertNoSetLostOrDuplicated(before, database.dumpEverything())
            // The squat was already there: its sets follow its own. The row is new: after the day's exercises.
            assertEquals(listOf(bench.id, squat.id, row.id), WorkoutOrder.exerciseIds(sets(later)))
            assertEquals(
                listOf(id("laterSquat"), id("squat1"), id("squat2")),
                WorkoutOrder.sort(sets(later)).filter { it.exerciseId == squat.id }.map { it.id },
            )
            assertEquals(listOf(bench.id, run.id), WorkoutOrder.exerciseIds(sets(day)))
            assertRanksClosed(day)
            assertRanksClosed(later)
            assertEquals("Heavy day", workouts.observeWorkoutComment(day).first()?.text)
            assertEquals(day, times.observeWorkoutTime(day).first()?.date)
            assertEquals(null, times.observeWorkoutTime(later).first())
        }

    @Test
    fun aFailureAtAnyWriteOfAPartialMoveLeavesEverythingAsItWas() =
        runBlocking {
            // Part of the bench and the squat and all of the row: the superset stays on the day with the bench and
            // the squat (the row leaves it), and the three make a new one on the target day. Every kind of write runs.
            val arms = group(bench, squat, row)
            val kept = keepingAllBut("bench1", "squat1", "row1")
            val failures =
                listOf(
                    // A member leaving the superset that stays, written first.
                    "BEFORE DELETE ON superset_exercise",
                    // The last moved set: the earlier ones were moved already.
                    "BEFORE UPDATE OF date ON workout_set WHEN NEW.id = ${id("row1")}",
                    // A set that stays and is renumbered, after every moved set.
                    "BEFORE UPDATE OF set_order ON workout_set WHEN NEW.id = ${id("bench2")} AND NEW.date = OLD.date",
                    // The new superset on the target day, made after the sets.
                    "BEFORE INSERT ON superset",
                    // Its members.
                    "BEFORE INSERT ON superset_exercise",
                )
            for (failure in failures) {
                val plan = move.plan(day, later, kept)
                failOn(failure)
                val before = database.dumpEverything()

                assertTrue(failure, runCatching { move(plan) }.isFailure)

                assertEquals(failure, before, database.dumpEverything())
            }
            assertEquals(listOf(arms), supersetsOn(day))
            assertEquals(emptyList<Superset>(), supersetsOn(later))

            // Without a failure the same move goes through, as the failures above stopped it.
            database.useWriterConnection { connection ->
                connection.usePrepared("DROP TRIGGER IF EXISTS temp.fail") { it.step() }
            }
            assertTrue(move(move.plan(day, later, kept)) is WorkoutMoveResult.Moved)
            assertEquals(listOf(bench.id, squat.id), supersetsOn(day).single().exerciseIds)
            assertEquals(listOf(bench.id, squat.id, row.id), supersetsOn(later).single().exerciseIds)
            assertSupersetInvariants()
        }

    @Test
    fun aMoveAfterTheDayChangedMovesNothingAndASetLoggedMeanwhileCountsAsTicked() =
        runBlocking {
            val plan = move.plan(day, later, keepingAllBut("bench1"))
            val added = log(row, day, 62.5)
            val before = database.dumpEverything()

            val result = move(plan)

            assertTrue(result is WorkoutMoveResult.Changed)
            assertEquals(before, database.dumpEverything())
            assertEquals(listOf(id("bench1"), added.id), (result as WorkoutMoveResult.Changed).current.moved.setIds)
        }

    @Test
    fun theRecordsOfBothDaysFollowARecordThatLeavesTheDayAndArrivesOnADayWithALowerOne() =
        runBlocking {
            // 102.5 kg x 5 is the bench record, on the day moved from; the later day has a lower 90 kg x 5.
            assertTrue(id("bench2") in marked())
            assertTrue(id("laterBench") !in marked())

            move(move.plan(day, later, keepingAllBut("bench2")))

            assertTrue("the record goes with its set", id("bench2") in marked())
            assertTrue(id("laterBench") !in marked())
            assertTrue("the set left behind does not take it", id("bench1") !in marked())
            assertTrue(database.marksAreCurrent())
            assertEquals(0, database.workoutSetDao().rebuildAllMarks(recordRule))

            // Moved again, past a tie logged on a later day, the record hands the trophy to the earlier tie.
            val tie = log(bench, later.plusDays(1), 102.5)
            assertTrue(tie.id !in marked())
            move(move.plan(later, later.plusDays(2), sets(later).map { it.id }.toSet() - id("bench2")))
            assertTrue("moved after the tie, it hands the trophy over", tie.id in marked())
            assertTrue(id("bench2") !in marked())
            assertEquals(0, database.workoutSetDao().rebuildAllMarks(recordRule))
        }

    @Test
    fun twoOfThreeExercisesMovedTakeTheSupersetAlongAndTheThirdStaysWithoutIt() =
        runBlocking {
            val arms = group(bench, squat, row)
            val before = database.dumpEverything()

            move(move.plan(day, later, keepingAllBut("bench1", "bench2", "squat1", "squat2")))

            assertNoSetLostOrDuplicated(before, database.dumpEverything())
            assertEquals(emptyList<Superset>(), supersetsOn(day))
            val moved = supersetsOn(later).single()
            assertEquals(listOf(arms.id, "Arms", RED), listOf(moved.id, moved.name, moved.color))
            assertEquals(listOf(bench.id, squat.id), moved.exerciseIds)
            assertEquals(listOf(row.id, run.id), WorkoutOrder.exerciseIds(sets(day)))
            assertSupersetInvariants()
            assertRanksClosed(day)
        }

    @Test
    fun oneOfTwoExercisesMovedDissolvesTheSupersetOnBothDays() =
        runBlocking {
            group(bench, row)

            move(move.plan(day, later, keepingAllBut("bench1", "bench2")))

            assertEquals(emptyList<Superset>(), supersetsOn(day))
            assertEquals(emptyList<Superset>(), supersetsOn(later))
            assertSupersetInvariants()
        }

    @Test
    fun someSetsOfAMemberMovedLeaveTheSupersetOnTheDayAndTheExerciseOnBothDays() =
        runBlocking {
            val arms = group(bench, row)

            move(move.plan(day, later, keepingAllBut("bench2")))

            assertEquals(listOf(arms), supersetsOn(day))
            assertEquals(emptyList<Superset>(), supersetsOn(later))
            assertTrue(sets(day).any { it.exerciseId == bench.id } && sets(later).any { it.exerciseId == bench.id })
            assertSupersetInvariants()
        }

    @Test
    fun someSetsOfTwoMembersMovedMakeANewSupersetOfThemOnTheTargetDay() =
        runBlocking {
            val arms = group(bench, row, squat)
            val before = database.dumpEverything()

            move(move.plan(day, later, keepingAllBut("bench2", "squat2")))

            assertNoSetLostOrDuplicated(before, database.dumpEverything())
            assertEquals(listOf(arms), supersetsOn(day))
            val made = supersetsOn(later).single()
            assertNotEquals(arms.id, made.id)
            assertEquals(listOf("Arms", RED), listOf(made.name, made.color))
            assertEquals(listOf(bench.id, squat.id), made.exerciseIds)
            assertSupersetInvariants()
        }

    @Test
    fun movingTheRestAfterwardsIsTheWholeMoveWithTheCommentAndTime() =
        runBlocking {
            move(move.plan(day, later, keepingAllBut("bench1")))
            val plan = move.plan(day, later)
            assertTrue(plan.isWholeWorkout)

            assertEquals(WorkoutMoveResult.Moved(plan), move(plan))

            assertEquals(emptyList<WorkoutSet>(), sets(day))
            assertEquals(8, sets(later).size)
            assertEquals("Heavy day", workouts.observeWorkoutComment(later).first()?.text)
            assertEquals(null, workouts.observeWorkoutComment(day).first())
            assertEquals(later, times.observeWorkoutTime(later).first()?.date)
            assertRanksClosed(later)
        }

    private companion object {
        const val RED = 0xFFE53935.toInt()
    }
}

/** [PartialMoveStorageTest] on a database file opened with the bundled SQLite driver, as the app opens it. */
@RunWith(AndroidJUnit4::class)
class BundledDriverPartialMoveTest : PartialMoveStorageTest() {
    override fun openDatabase(): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
            .applySetsmithConfiguration(BundledSQLiteDriver())
            .build()

    override fun deleteDatabase() {
        context.deleteDatabase(FILE)
    }

    private companion object {
        const val FILE = "partial-move.db"
    }
}

/** [PartialMoveStorageTest] on the in-memory test database (framework driver), seeded like the app's. */
@RunWith(AndroidJUnit4::class)
class InMemoryPartialMoveTest : PartialMoveStorageTest() {
    override fun openDatabase(): SetsmithDatabase = inMemoryDatabase(seeded = true)

    override fun deleteDatabase() = Unit
}
