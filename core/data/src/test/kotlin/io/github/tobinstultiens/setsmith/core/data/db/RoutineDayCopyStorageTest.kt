package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDay
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Copying a day to another routine (RTN-04) on an in-memory database: the copy is complete and goes last, nothing else
 * changes, the two days are independent, and it is written as a whole or not at all.
 */
@RunWith(AndroidJUnit4::class)
class RoutineDayCopyStorageTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var routines: RoomRoutineRepository
    private lateinit var sets: RoomPredefinedSetRepository
    private lateinit var supersets: RoomRoutineSupersetRepository
    private var bench = 0L
    private var row = 0L
    private var run = 0L
    private var source = 0L
    private var target = 0L

    /** The day that is copied: bench, row, run, bench again; bench and row have sets, row and run are a superset. */
    private var day = 0L
    private var firstTargetDay = 0L
    private var lastTargetDay = 0L

    private val planned = PredefinedSetPlan(12, Effort.of(8), PlannedDrops.of(listOf(70, 50))!!)
    private val pair = SupersetSettings("Pair", CategoryRules.palette[1], restAfterFullRound = true)

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        routines = RoomRoutineRepository(database.routineDao(), Dispatchers.IO)
        sets = RoomPredefinedSetRepository(database.routineDao(), Dispatchers.IO)
        supersets = RoomRoutineSupersetRepository(database.routineDao(), Dispatchers.IO)
        runBlocking {
            val categoryId = database.categoryDao().insertAtEnd(category("Chest"))
            bench = database.exerciseDao().insert(exercise(categoryId, "Bench"))
            row = database.exerciseDao().insert(exercise(categoryId, "Row"))
            run = database.exerciseDao().insert(exercise(categoryId, "Run"))
            source = routines.addRoutine(Routine(name = "Split"))
            target = routines.addRoutine(Routine(name = "Full body"))
            routines.addDay(source, "Before")
            day = routines.addDay(source, "Upper")!!
            firstTargetDay = routines.addDay(target, "A")!!
            lastTargetDay = routines.addDay(target, "B")!!
            routines.addExercisesToDay(lastTargetDay, listOf(row))
            routines.addExercisesToDay(day, listOf(bench, row, run, bench))
            val (first, second, third) = entryIds(day)
            val type = ExerciseType.WEIGHT_AND_REPS
            sets.addPredefinedSetWithPlan(first, PredefinedSetValues(weightKg = 100.0, reps = 8), planned, type)
            sets.addPredefinedSet(first, PredefinedSetValues.Blank)
            sets.addPredefinedSet(
                second,
                PredefinedSetValues(
                    distanceMetres = 5000.0,
                    distanceUnit = DistanceUnit.KILOMETRES,
                    durationSeconds = 1500,
                ),
            )
            supersets.createRoutineSuperset(day, listOf(second, third), pair)
        }
    }

    @After
    fun tearDown() = database.close()

    private suspend fun days(routine: Long): List<RoutineDay> = routines.observeDays(routine).first().map { it.day }

    private suspend fun entryIds(dayId: Long) = routines.observeDayExercises(dayId).first().map { it.id }

    private suspend fun exercisesOf(dayId: Long) =
        routines.observeDayExercises(dayId).first().map { it.exerciseId to it.position }

    /** The sets of each exercise of the day, in order, without what ties them to that day. */
    private suspend fun setsOf(dayId: Long) =
        entryIds(dayId).map { entry ->
            sets.observePredefinedSets(entry).first().map { Triple(it.position, it.values, it.plan) }
        }

    /** The supersets of the day: the places of their members in the day, and their settings. */
    private suspend fun supersetsOf(dayId: Long): List<Pair<List<Int>, SupersetSettings>> {
        val order = entryIds(dayId)
        return supersets.observeDaySupersets(dayId).first().map { superset ->
            superset.routineExerciseIds.map(order::indexOf) to superset.settings
        }
    }

    @Test
    fun theCopyIsTheLastDayOfTheOtherRoutineWithEverythingInItAndNothingElseChanges() =
        runTest {
            val before = database.dumpAll()

            val copy = routines.copyDay(day, target)!!

            assertEquals(RoutineDay(copy, target, "Upper", 2), days(target).last())
            assertEquals(listOf(firstTargetDay, lastTargetDay, copy), days(target).map { it.id })
            assertEquals(listOf(bench to 0, row to 1, run to 2, bench to 3), exercisesOf(copy))
            val copiedSets = setsOf(copy)
            assertEquals(listOf(2, 1, 0, 0), copiedSets.map { it.size })
            assertEquals(planned, copiedSets.first().first().third)
            assertEquals(setsOf(day), copiedSets)
            assertEquals(listOf(listOf(1, 2) to pair), supersetsOf(copy))

            // Every row that was there is still there, unchanged.
            val after = database.dumpAll()
            before.forEach { (table, rows) -> assertTrue(table, after.getValue(table).containsAll(rows)) }
            assertEquals(2, days(source).size)
            assertEquals(emptyList<String>(), database.pragmaRows("PRAGMA foreign_key_check"))
        }

    @Test
    fun changingOrDeletingOneOfTheTwoDaysLeavesTheOtherAsItWas() =
        runTest {
            val copy = routines.copyDay(day, target)!!
            val expectedSets = setsOf(day)
            val expectedExercises = exercisesOf(day)

            // The copy is changed in every way.
            val copied = entryIds(copy)
            val copiedSet =
                sets
                    .observePredefinedSets(copied[0])
                    .first()
                    .first()
                    .id
            routines.renameDay(copy, "Changed")
            sets.updatePredefinedSet(copiedSet, PredefinedSetValues(weightKg = 1.0, reps = 1))
            val superset =
                supersets
                    .observeDaySupersets(copy)
                    .first()
                    .single()
                    .id
            assertEquals(SupersetWriteResult.Done(null), supersets.dissolveRoutineSuperset(superset))
            routines.removeExerciseFromDay(copied[3])
            routines.reorderDayExercises(copy, copied.take(3).reversed())

            assertEquals("Upper", days(source).last().name)
            assertEquals(expectedExercises, exercisesOf(day))
            assertEquals(expectedSets, setsOf(day))
            assertEquals(listOf(listOf(1, 2) to pair), supersetsOf(day))

            // The original is deleted; the copy keeps what it has.
            val copyExercises = exercisesOf(copy)
            val copySets = setsOf(copy)
            assertTrue(routines.deleteDay(day, confirmedExerciseCount = 4) is RoutineDayDeletion.Deleted)
            assertEquals(copyExercises, exercisesOf(copy))
            assertEquals(copySets, setsOf(copy))
        }

    @Test
    fun theSameDayCopiedTwiceGivesTwoDaysAndAnEmptyDayOrRoutineWorksToo() =
        runTest {
            val first = routines.copyDay(day, target)!!
            val second = routines.copyDay(day, target)!!
            assertEquals(listOf("A", "B", "Upper", "Upper"), days(target).map { it.name })
            assertEquals(listOf(0, 1, 2, 3), days(target).map { it.position })
            assertEquals(setsOf(first), setsOf(second))

            // After a day in the middle was deleted the copy still goes last.
            routines.deleteDay(firstTargetDay, confirmedExerciseCount = 0)
            val emptyDay = routines.addDay(source, "Rest")!!
            val rest = routines.copyDay(emptyDay, target)!!
            assertEquals(rest, days(target).last().id)
            assertEquals(emptyList<Pair<Long, Int>>(), exercisesOf(rest))

            val emptyRoutine = routines.addRoutine(Routine(name = "New"))
            val only = routines.copyDay(day, emptyRoutine)!!
            assertEquals(listOf(RoutineDay(only, emptyRoutine, "Upper", 0)), days(emptyRoutine))
        }

    @Test
    fun aMissingDayOrRoutineWritesNothing() =
        runTest {
            val before = database.dumpAll()

            assertNull(routines.copyDay(9999, target))
            assertNull(routines.copyDay(day, 9999))

            assertEquals(before, database.dumpAll())
        }

    @Test
    fun aCopyThatFailsHalfwayLeavesNothingBehind() =
        runTest {
            // The superset is written last: by then the day, its exercises and their sets are.
            database.useWriterConnection { connection ->
                connection.usePrepared(
                    "CREATE TEMP TRIGGER fail_superset BEFORE INSERT ON routine_superset " +
                        "BEGIN SELECT RAISE(ABORT, 'interrupted'); END",
                ) { it.step() }
            }
            val before = database.dumpAll()

            assertTrue(runCatching { routines.copyDay(day, target) }.isFailure)

            assertEquals(before, database.dumpAll())
        }
}
