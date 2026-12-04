package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Supersets of routine days (RTN-03) on the real repositories: on the bundled SQLite driver the app ships
 * ([BundledDriverRoutineSupersetTest]) and on the framework driver of the in-memory test database
 * ([InMemoryRoutineSupersetTest]). Every write keeps the rules: members next to each other in the day, an exercise in
 * at most one superset, no superset with fewer than two members whatever write caused it (removing a member, removing
 * or moving the exercise, deleting it from the database), copies carry supersets along, deletes clean up.
 */
abstract class RoutineSupersetStorageTest {
    internal lateinit var database: SetsmithDatabase
    private lateinit var routines: RoomRoutineRepository
    private lateinit var supersets: RoomRoutineSupersetRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var lifts: List<Exercise>
    private var routine = 0L
    private var dayA = 0L
    private var dayB = 0L

    /** The routine exercises of day A: five, in order. */
    private lateinit var a: List<Long>

    private val red = CategoryRules.palette[0]
    private val blue = CategoryRules.palette[1]
    private val pair = SupersetSettings("Pair", red, restAfterFullRound = true)

    internal abstract fun openDatabase(): SetsmithDatabase

    internal abstract fun deleteDatabase()

    @Before
    fun setUp() {
        deleteDatabase()
        database = openDatabase()
        routines = RoomRoutineRepository(database.routineDao(), Dispatchers.IO)
        supersets = RoomRoutineSupersetRepository(database.routineDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        runBlocking {
            lifts =
                exercises
                    .observeExercises()
                    .first()
                    .filter { it.type == ExerciseType.WEIGHT_AND_REPS }
                    .take(5)
            routine = routines.addRoutine(Routine(name = "Split"))
            dayA = routines.addDay(routine, "A")!!
            dayB = routines.addDay(routine, "B")!!
            routines.addExercisesToDay(dayA, lifts.map { it.id })
            routines.addExercisesToDay(dayB, listOf(lifts[0].id))
            a = order(dayA)
        }
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabase()
    }

    private suspend fun order(dayId: Long) = routines.observeDayExercises(dayId).first().map { it.id }

    private suspend fun daySupersets(dayId: Long = dayA) = supersets.observeDaySupersets(dayId).first()

    private suspend fun group(
        vararg ids: Long,
        settings: SupersetSettings = pair,
    ): Long = (supersets.createRoutineSuperset(dayA, ids.toList(), settings) as SupersetWriteResult.Done).supersetId!!

    @Test
    fun groupingStoresTheSupersetAndMovesItsMembersNextToEachOtherWhereTheFirstIs() =
        runBlocking {
            val id = group(a[1], a[3])

            assertEquals(listOf(a[0], a[1], a[3], a[2], a[4]), order(dayA))
            assertEquals(listOf(RoutineSuperset(id, dayA, "Pair", red, listOf(a[1], a[3]), true)), daySupersets())
            // The predefined sets and the other day are untouched.
            assertEquals(1, order(dayB).size)
        }

    @Test
    fun aGroupingTheRulesRefuseWritesNothing() =
        runBlocking {
            group(a[0], a[1])
            val before = database.dumpAll()

            val refused =
                listOf(
                    supersets.createRoutineSuperset(dayA, listOf(a[2]), pair),
                    // Already in a superset: that is "add to superset", not a new one.
                    supersets.createRoutineSuperset(dayA, listOf(a[1], a[2]), pair),
                    // Not in the day.
                    supersets.createRoutineSuperset(dayA, listOf(a[2], order(dayB).single()), pair),
                    supersets.createRoutineSuperset(dayA, listOf(a[2], a[3]), SupersetSettings(" ", red)),
                    supersets.createRoutineSuperset(dayA, listOf(a[2], a[3]), SupersetSettings("X", 0x12345678)),
                )

            assertEquals(List(refused.size) { SupersetWriteResult.Refused }, refused)
            assertEquals(before, database.dumpAll())
        }

    @Test
    fun addingRenamingAndRemovingMembersKeepTheRules() =
        runBlocking {
            val id = group(a[0], a[2])
            assertEquals(SupersetWriteResult.Done(id), supersets.addToRoutineSuperset(id, listOf(a[4])))
            assertEquals(listOf(a[0], a[2], a[4], a[1], a[3]), order(dayA))
            assertEquals(listOf(a[0], a[2], a[4]), daySupersets().single().routineExerciseIds)

            val renamed = SupersetSettings("Arms", blue, restAfterFullRound = false)
            assertEquals(SupersetWriteResult.Done(id), supersets.updateRoutineSuperset(id, renamed))
            assertEquals(renamed, daySupersets().single().settings)

            // A removed member stays in the day, directly after the superset.
            assertEquals(SupersetWriteResult.Done(id), supersets.removeFromRoutineSuperset(id, a[0]))
            assertEquals(listOf(a[2], a[4], a[0], a[1], a[3]), order(dayA))
            // With one member left the superset dissolves itself.
            assertEquals(SupersetWriteResult.Done(null), supersets.removeFromRoutineSuperset(id, a[2]))
            assertEquals(emptyList<RoutineSuperset>(), daySupersets())
            assertEquals(5, order(dayA).size)
            assertEquals(SupersetWriteResult.Refused, supersets.updateRoutineSuperset(id, renamed))
        }

    @Test
    fun dissolvingKeepsTheExercisesAndTheirPredefinedSets() =
        runBlocking {
            database.routineDao().insertPredefinedSetAtEnd(a[1], PredefinedSetValues(80.0, 5))
            val id = group(a[1], a[2])

            assertEquals(SupersetWriteResult.Done(null), supersets.dissolveRoutineSuperset(id))
            assertEquals(SupersetWriteResult.Refused, supersets.dissolveRoutineSuperset(id))
            assertEquals(emptyList<RoutineSuperset>(), daySupersets())
            assertEquals(a, order(dayA))
            assertEquals(1, database.routineDao().predefinedSetsOf(a[1]).size)
        }

    @Test
    fun anExerciseMovedToAnotherDayOrRemovedLeavesItsSupersetWhichDissolvesBelowTwo() =
        runBlocking {
            val trio = group(a[0], a[1], a[2])
            val duo = group(a[3], a[4], settings = SupersetSettings("Duo", blue))

            assertTrue(routines.moveExerciseToDay(a[1], dayB))
            assertEquals(listOf(a[0], a[2]), daySupersets().first { it.id == trio }.routineExerciseIds)
            assertEquals(emptyList<RoutineSuperset>(), daySupersets(dayB))

            routines.removeExerciseFromDay(a[4])
            assertEquals(listOf(trio), daySupersets().map { it.id })
            assertTrue(duo !in daySupersets().map { it.id })

            assertTrue(routines.moveExerciseToDay(a[2], dayB))
            assertEquals(emptyList<RoutineSuperset>(), daySupersets())
            assertEquals(0, database.dumpAll().getValue("routine_superset_exercise").size)
        }

    @Test
    fun reorderingKeepsEverySupersetTogether() =
        runBlocking {
            group(a[1], a[2])

            // A request that splits the superset (from a list shown before it was made) cannot.
            routines.reorderDayExercises(dayA, listOf(a[1], a[0], a[2], a[3], a[4]))
            val stored = order(dayA)
            assertEquals(stored.indexOf(a[1]) + 1, stored.indexOf(a[2]))
            routines.reorderDayExercises(dayA, listOf(a[3], a[4], a[1], a[2], a[0]))
            assertEquals(listOf(a[3], a[4], a[1], a[2], a[0]), order(dayA))
        }

    @Test
    fun copyingARoutineCopiesItsSupersetsWithTheirSettings() =
        runBlocking {
            group(a[3], a[1])
            val copy = routines.copyRoutine(routine, "Split (copy)")!!

            val copiedDay =
                routines
                    .observeDays(copy)
                    .first()
                    .first { it.day.name == "A" }
                    .day.id
            val copied = order(copiedDay)
            val superset = daySupersets(copiedDay).single()
            assertEquals(listOf(copied[1], copied[2]), superset.routineExerciseIds)
            assertEquals(pair, superset.settings)
            // The original keeps its own.
            assertEquals(listOf(a[1], a[3]), daySupersets().single().routineExerciseIds)
            assertTrue(superset.id != daySupersets().single().id)
        }

    @Test
    fun deletingTheDayTheRoutineOrTheExerciseCleansUp() =
        runBlocking {
            group(a[0], a[1])
            group(a[2], a[3], settings = SupersetSettings("Two", blue))

            // Deleting the exercise from the database takes its places in routine days along.
            val contents = exercises.getExerciseContents(lifts[0].id)!!
            exercises.deleteExercise(lifts[0].id, contents)
            assertEquals(listOf(listOf(a[2], a[3])), daySupersets().map { it.routineExerciseIds })

            assertTrue(routines.deleteDay(dayA, 4) is RoutineDayDeletion.Deleted)
            assertEquals(emptyList<List<String>>(), database.dumpAll().getValue("routine_superset"))

            val other = routines.addDay(routine, "C")!!
            routines.addExercisesToDay(other, lifts.drop(1).map { it.id })
            val (first, second) = order(other)
            supersets.createRoutineSuperset(other, listOf(first, second), pair)
            val held = routines.getRoutineContents(routine)!!
            assertEquals(RoutineDeletion.Deleted(held), routines.deleteRoutine(routine, held))
            assertEquals(emptyList<List<String>>(), database.dumpAll().getValue("routine_superset"))
            assertEquals(emptyList<List<String>>(), database.dumpAll().getValue("routine_superset_exercise"))
            assertEquals(emptyList<String>(), database.pragmaRows("PRAGMA foreign_key_check"))
        }

    @Test
    fun addFromWorkoutStoresTheSupersetsWithTwoOrMoreAddedMembers() =
        runBlocking {
            val planned = lifts.take(3).map { PlannedExercise(it.id, listOf(PredefinedSetValues(50.0, 10))) }
            val plannedSupersets =
                listOf(
                    PlannedSuperset(SupersetSettings("Kept", red), listOf(0, 2)),
                    // Index 9 was not added: one member, not stored.
                    PlannedSuperset(SupersetSettings("Gone", blue), listOf(1, 9)),
                )

            assertTrue(routines.addPlannedExercisesToDay(dayB, planned, plannedSupersets))

            val entries = order(dayB)
            assertEquals(4, entries.size)
            // The superset's members stand together: the added third exercise follows the first.
            val superset = daySupersets(dayB).single()
            assertEquals("Kept", superset.name)
            assertEquals(listOf(entries[1], entries[2]), superset.routineExerciseIds)
            assertEquals(
                listOf(lifts[0].id, lifts[0].id, lifts[2].id, lifts[1].id),
                routines.observeDayExercises(dayB).first().map { it.exerciseId },
            )
        }

    @Test
    fun addFromWorkoutTwiceGivesTwoSupersetsOfTheSameExercisesAndACopyKeepsBoth() =
        runBlocking {
            // The same logged day with its superset added twice: each time new routine exercises and a new superset.
            val day = routines.addDay(routine, "Twice")!!
            val planned = lifts.take(2).map { PlannedExercise(it.id, listOf(PredefinedSetValues(50.0, 10))) }
            val plannedSupersets = listOf(PlannedSuperset(pair, listOf(0, 1)))
            assertTrue(routines.addPlannedExercisesToDay(day, planned, plannedSupersets))
            assertTrue(routines.addPlannedExercisesToDay(day, planned, plannedSupersets))

            val entries = order(day)
            assertEquals(
                listOf(lifts[0].id, lifts[1].id, lifts[0].id, lifts[1].id),
                routines.observeDayExercises(day).first().map { it.exerciseId },
            )
            assertEquals(
                listOf(entries.take(2), entries.drop(2)),
                daySupersets(day).map { it.routineExerciseIds },
            )

            // Copying the routine copies both, each with its own copied entries.
            val copy = routines.copyRoutine(routine, "Split (copy)")!!
            val copiedDay =
                routines
                    .observeDays(copy)
                    .first()
                    .first { it.day.name == "Twice" }
                    .day.id
            val copied = order(copiedDay)
            assertEquals(
                listOf(copied.take(2), copied.drop(2)),
                daySupersets(copiedDay).map { it.routineExerciseIds },
            )
            assertEquals(emptyList<String>(), database.pragmaRows("PRAGMA foreign_key_check"))
        }
}

/** [RoutineSupersetStorageTest] on a database file opened with the bundled SQLite driver, as the app opens it. */
@RunWith(AndroidJUnit4::class)
class BundledDriverRoutineSupersetTest : RoutineSupersetStorageTest() {
    override fun openDatabase(): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
            .applySetsmithConfiguration(BundledSQLiteDriver())
            .build()

    override fun deleteDatabase() {
        context.deleteDatabase(FILE)
    }

    private companion object {
        const val FILE = "routine-supersets.db"
    }
}

/** [RoutineSupersetStorageTest] on the in-memory test database (framework driver), seeded like the app's. */
@RunWith(AndroidJUnit4::class)
class InMemoryRoutineSupersetTest : RoutineSupersetStorageTest() {
    override fun openDatabase(): SetsmithDatabase = inMemoryDatabase(seeded = true)

    override fun deleteDatabase() = Unit
}
