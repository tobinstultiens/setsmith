package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogRequest
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.usecase.LogRoutineDayUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * "Log all" of a routine day (RTN-03) on the real repositories, on a seeded database: the bundled SQLite driver the
 * app ships ([BundledDriverRoutineLogTest]) and the framework driver of the in-memory test database
 * ([InMemoryRoutineLogTest]). The sets land after the day's exercises in routine order (an exercise the day has keeps
 * its place and gets them after its own), not completed, in one transaction with the supersets and the record marks:
 * a write interrupted midway leaves every table as it was. No workout time is started.
 */
abstract class RoutineLogStorageTest {
    internal lateinit var database: SetsmithDatabase
    private lateinit var workouts: RoomWorkoutRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var transfers: RoomWorkoutTransferRepository
    private lateinit var log: LogRoutineDayUseCase
    private lateinit var bench: Exercise
    private lateinit var squat: Exercise
    private lateinit var row: Exercise

    /** The day logged on: a bench press (two sets, ticked) and then a run, already there. */
    private val day = LocalDate.of(2026, 12, 2)
    private val red = CategoryRules.palette[0]

    internal abstract fun openDatabase(): SetsmithDatabase

    internal abstract fun deleteDatabase()

    @Before
    fun setUp() {
        deleteDatabase()
        database = openDatabase()
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        transfers = RoomWorkoutTransferRepository(database.workoutTransferDao(), Dispatchers.IO)
        log =
            LogRoutineDayUseCase(
                transfers,
                exercises,
                RoomPredefinedSetRepository(database.routineDao(), Dispatchers.IO),
            )
        runBlocking {
            val all = exercises.observeExercises().first()
            bench = all.single { it.name == "Barbell Bench Press" }
            squat = all.single { it.name == "Barbell Squat" }
            row = all.single { it.name == "Barbell Row" }
            val run = all.single { it.name == "Running" }
            workouts.addSet(
                WorkoutSet(exerciseId = bench.id, date = day, weightKg = 100.0, reps = 5, isCompleted = true),
            )
            workouts.addSet(
                WorkoutSet(exerciseId = bench.id, date = day, weightKg = 90.0, reps = 5, isCompleted = true),
            )
            workouts.addSet(
                WorkoutSet(exerciseId = run.id, date = day, distanceMetres = 5000.0, durationSeconds = 1500),
            )
            // An older, lighter bench press day.
            workouts.addSet(WorkoutSet(exerciseId = bench.id, date = day.minusDays(7), weightKg = 80.0, reps = 5))
        }
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabase()
    }

    private fun exercise(
        routineExerciseId: Long,
        exerciseId: Long,
        vararg sets: PredefinedSetValues,
    ) = LogReviewExercise(routineExerciseId, exerciseId, sets.map { LogReviewSet(it) })

    /** Squat (two sets), bench press (one heavier set), row (one set): routine exercises 1, 2, 3. */
    private val review
        get() =
            listOf(
                exercise(1, squat.id, PredefinedSetValues(120.0, 5), PredefinedSetValues(reps = 8)),
                exercise(2, bench.id, PredefinedSetValues(105.0, 5)),
                exercise(3, row.id, PredefinedSetValues(70.0, 10)),
            )

    private suspend fun daySets() = workouts.observeSetsOn(day).first()

    private suspend fun supersetsOn(date: LocalDate): List<Superset> =
        RoomSupersetRepository(database.supersetDao(), database.workoutTransferDao(), Dispatchers.IO)
            .observeSupersetsOn(date)
            .first()

    /** Makes the next matching write of the writer connection fail, as a crash or a full disk would. */
    private suspend fun failOn(trigger: String) =
        database.useWriterConnection { connection ->
            connection.usePrepared("CREATE TEMP TRIGGER fail $trigger BEGIN SELECT RAISE(ABORT, 'interrupted'); END") {
                it.step()
            }
        }

    @Test
    fun theSetsLandAfterTheDayInRoutineOrderNotCompletedAndAnExerciseThereKeepsItsPlace() =
        runBlocking {
            val before = daySets()

            val result = log(day, review, emptyList())

            assertTrue(result is RoutineLogResult.Logged)
            val sets = daySets()
            assertEquals(listOf(bench.id, before.last().exerciseId, squat.id, row.id), WorkoutOrder.exerciseIds(sets))
            val added = sets - before.toSet()
            assertEquals(4, added.size)
            assertTrue(added.none { it.isCompleted })
            assertTrue(added.all { it.comment.isEmpty() })
            // The bench press goes on after its own two sets; the bodyweight squat set is stored with weight 0.
            assertEquals(listOf(100.0, 90.0, 105.0), sets.filter { it.exerciseId == bench.id }.map { it.weightKg })
            assertEquals(listOf(1, 2, 3), sets.filter { it.exerciseId == bench.id }.map { it.order })
            assertEquals(
                listOf(120.0 to 5, 0.0 to 8),
                sets.filter { it.exerciseId == squat.id }.map {
                    it.weightKg to
                        it.reps
                },
            )
            // The ticks of the sets already there are kept.
            assertEquals(before, sets.filter { it.id in before.map(WorkoutSet::id) })
        }

    @Test
    fun theRecordMarksAreRightAfterwards() =
        runBlocking {
            log(day, review, emptyList())

            for (exercise in listOf(bench, squat, row)) {
                val all = database.workoutTransferDao().getByExercise(exercise.id).map { it.toDomain() }
                assertEquals(
                    exercise.name,
                    PersonalRecords.recordSetIds(exercise.type, all),
                    all.filter { it.isPersonalRecord }.map { it.id }.toSet(),
                )
            }
            // 105 x 5 beats 100 x 5.
            assertTrue(daySets().single { it.exerciseId == bench.id && it.weightKg == 105.0 }.isPersonalRecord)
        }

    @Test
    fun aSupersetIsRecreatedWithTwoMembersAndNotWithOne() =
        runBlocking {
            val superset = RoutineSuperset(7, 1, "Legs and back", red, listOf(1, 3), restAfterFullRound = true)
            log(day, review, listOf(superset))

            val created = supersetsOn(day).single()
            assertEquals("Legs and back", created.name)
            assertEquals(red, created.color)
            assertTrue(created.restAfterFullRound && created.jumpBetweenExercises)
            assertEquals(listOf(squat.id, row.id), created.exerciseIds)
            val order = WorkoutOrder.exerciseIds(daySets())
            assertEquals(order.indexOf(squat.id) + 1, order.indexOf(row.id))

            // On another day with only the squat ticked: no superset.
            val other = day.plusDays(1)
            log(other, review.take(1), listOf(superset))
            assertEquals(emptyList<Superset>(), supersetsOn(other))
        }

    @Test
    fun twoSupersetsOfTheSameExercisesLogAsOneSupersetWithTheSetsOfBothEntries() =
        runBlocking {
            // Bench, row, bench, row with supersets {1, 2} and {3, 4}: "Add from workout" twice from a day with the
            // superset bench + row. The second superset would put bench and row in a second superset of the day.
            val empty = day.plusDays(3)
            val twice =
                listOf(
                    exercise(1, bench.id, PredefinedSetValues(100.0, 5)),
                    exercise(2, row.id, PredefinedSetValues(70.0, 10)),
                    exercise(3, bench.id, PredefinedSetValues(80.0, 8), PredefinedSetValues(70.0, 10)),
                    exercise(4, row.id, PredefinedSetValues(60.0, 12)),
                )
            val first = RoutineSuperset(1, 1, "Push pull", red, listOf(1, 2), restAfterFullRound = true)
            val second = RoutineSuperset(2, 1, "Push pull", CategoryRules.palette[4], listOf(3, 4))

            assertTrue(log(empty, twice, listOf(first, second)) is RoutineLogResult.Logged)

            val sets = workouts.observeSetsOn(empty).first().sortedBy { it.order }
            assertEquals(
                listOf(100.0, 80.0, 70.0),
                sets.filter { it.exerciseId == bench.id }.map { it.weightKg },
            )
            assertEquals(listOf(1, 2, 3), sets.filter { it.exerciseId == bench.id }.map { it.order })
            assertEquals(listOf(70.0, 60.0), sets.filter { it.exerciseId == row.id }.map { it.weightKg })
            assertEquals(listOf(bench.id, row.id), WorkoutOrder.exerciseIds(sets))
            val superset = supersetsOn(empty).single()
            assertEquals(listOf(bench.id, row.id), superset.exerciseIds)
            assertEquals(red, superset.color)
            assertTrue(superset.restAfterFullRound)
        }

    @Test
    fun loggingStartsNoWorkoutTime() =
        runBlocking {
            log(day, review, emptyList())
            log(LocalDate.now(), review, emptyList())

            val times = RoomWorkoutTimeRepository(database.workoutTimeDao(), Dispatchers.IO)
            assertNull(times.observeWorkoutTime(day).first())
            assertNull(times.observeWorkoutTime(LocalDate.now()).first())
            assertEquals(emptyList<List<String>>(), database.dumpAll().getValue("workout_time"))
        }

    @Test
    fun aLogWhoseRecordRebuildFailsAddsNothing() =
        runBlocking {
            val before = database.dumpEverything()
            val failing = RecordRule { _, _ -> error("interrupted") }
            val request = RoutineLogRequest(day, listOf(RoutineLogSet(squat.id, SetValues(weightKg = 100.0, reps = 5))))

            assertTrue(runCatching { transfers.logRoutineDay(request, failing) }.isFailure)

            assertEquals(before, database.dumpEverything())
        }

    @Test
    fun aLogWhoseSupersetWriteFailsAddsNothing() =
        runBlocking {
            failOn("BEFORE INSERT ON superset")
            val before = database.dumpEverything()
            val superset = RoutineSuperset(7, 1, "Pair", red, listOf(1, 3))

            assertTrue(runCatching { log(day, review, listOf(superset)) }.isFailure)

            assertEquals(before, database.dumpEverything())
        }

    @Test
    fun aDeletedExerciseIsLeftOutAndNothingLeftIsNothingToLog() =
        runBlocking {
            val gone = RoutineLogRequest(day, listOf(RoutineLogSet(9_999, SetValues(reps = 5))))
            val before = database.dumpEverything()

            assertEquals(
                RoutineLogResult.NothingToLog,
                transfers.logRoutineDay(gone, RecordRule { _, _ -> emptySet() }),
            )
            assertEquals(before, database.dumpEverything())
        }
}

/** [RoutineLogStorageTest] on a database file opened with the bundled SQLite driver, as the app opens it. */
@RunWith(AndroidJUnit4::class)
class BundledDriverRoutineLogTest : RoutineLogStorageTest() {
    override fun openDatabase(): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
            .applySetsmithConfiguration(BundledSQLiteDriver())
            .build()

    override fun deleteDatabase() {
        context.deleteDatabase(FILE)
    }

    private companion object {
        const val FILE = "routine-log.db"
    }
}

/** [RoutineLogStorageTest] on the in-memory test database (framework driver), seeded like the app's. */
@RunWith(AndroidJUnit4::class)
class InMemoryRoutineLogTest : RoutineLogStorageTest() {
    override fun openDatabase(): SetsmithDatabase = inMemoryDatabase(seeded = true)

    override fun deleteDatabase() = Unit
}
