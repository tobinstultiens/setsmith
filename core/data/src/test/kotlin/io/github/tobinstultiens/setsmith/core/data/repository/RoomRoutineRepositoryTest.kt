package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.data.db.dumpAll
import io.github.tobinstultiens.setsmith.core.data.db.exercise
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDay
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDaySummary
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSummary
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineNameTakenException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Routines, their days and the exercises of the days through the repository, on an in-memory database. */
@RunWith(AndroidJUnit4::class)
class RoomRoutineRepositoryTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var routines: RoomRoutineRepository
    private lateinit var exercises: RoomExerciseRepository
    private var bench = 0L
    private var squat = 0L
    private var row = 0L

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        routines = RoomRoutineRepository(database.routineDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        runBlocking {
            val categoryId = database.categoryDao().insertAtEnd(category("Chest"))
            bench = database.exerciseDao().insert(exercise(categoryId, "Bench"))
            squat = database.exerciseDao().insert(exercise(categoryId, "Squat"))
            row = database.exerciseDao().insert(exercise(categoryId, "Row"))
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun dayNames(routine: Long) = routines.observeDays(routine).first().map { it.day.name }

    private suspend fun exercisesOf(day: Long) = routines.observeDayExercises(day).first().map { it.exerciseId }

    private suspend fun entryIds(day: Long) = routines.observeDayExercises(day).first().map { it.id }

    @Test
    fun routinesAreStoredReadBackAndListedByNameWithTheirDayCount() =
        runTest {
            val upper = routines.addRoutine(Routine(name = "upper / lower", notes = "Four days"))
            val full = routines.addRoutine(Routine(id = 99, name = "Full body"))
            routines.addDay(upper, "Upper")
            routines.addDay(upper, "Lower")

            assertEquals(Routine(upper, "upper / lower", "Four days"), routines.observeRoutine(upper).first())
            assertEquals(
                listOf(
                    RoutineSummary(Routine(full, "Full body"), 0),
                    RoutineSummary(Routine(upper, "upper / lower", "Four days"), 2),
                ),
                routines.observeRoutines().first(),
            )
            assertNull(routines.observeRoutine(12345).first())
        }

    @Test
    fun aTakenNameIsRefusedIgnoringCaseAndARenameKeepsItsOwnName() =
        runTest {
            val push = routines.addRoutine(Routine(name = "Push"))
            routines.addRoutine(Routine(name = "Pull"))

            assertTrue(
                runCatching {
                    routines.addRoutine(
                        Routine(name = "PUSH"),
                    )
                }.exceptionOrNull() is RoutineNameTakenException,
            )
            assertTrue(
                runCatching {
                    routines.updateRoutine(
                        Routine(push, "pull"),
                    )
                }.exceptionOrNull() is RoutineNameTakenException,
            )
            assertTrue(routines.updateRoutine(Routine(push, "PUSH", "Heavy")))
            assertFalse(routines.updateRoutine(Routine(4242, "Other")))
            assertEquals(Routine(push, "PUSH", "Heavy"), routines.observeRoutine(push).first())
            assertEquals(2, routines.observeRoutines().first().size)
        }

    @Test
    fun twoRoutinesCreatedAtTheSameMomentWithTheSameNameAreNotBothStored() =
        runTest {
            val results =
                (1..12)
                    .map { attempt ->
                        async(Dispatchers.IO) {
                            runCatching {
                                routines.addRoutine(
                                    Routine(
                                        name =
                                            if (attempt % 2 ==
                                                0
                                            ) {
                                                "Core"
                                            } else {
                                                "CORE"
                                            },
                                    ),
                                )
                            }
                        }
                    }.awaitAll()

            assertEquals(1, results.count { it.isSuccess })
            assertTrue(results.filter { it.isFailure }.all { it.exceptionOrNull() is RoutineNameTakenException })
            assertEquals(1, routines.observeRoutines().first().size)
        }

    @Test
    fun renamesAndCopiesToTheSameNameAtTheSameMomentStoreItOnce() =
        runTest {
            val source = routines.addRoutine(Routine(name = "Source"))
            val other = routines.addRoutine(Routine(name = "Other"))
            routines.addDay(source, "A")

            val results =
                (1..10)
                    .map { attempt ->
                        async(Dispatchers.IO) {
                            runCatching {
                                if (attempt % 2 ==
                                    0
                                ) {
                                    routines.copyRoutine(source, "Target")
                                } else {
                                    routines.updateRoutine(Routine(other, "target"))
                                }
                            }
                        }
                    }.awaitAll()

            assertEquals(1, results.count { it.isSuccess })
            assertEquals(
                1,
                routines.observeRoutines().first().count { it.routine.name.equals("target", ignoreCase = true) },
            )
        }

    @Test
    fun daysAreAddedAtTheEndRenamedAndMayShareAName() =
        runTest {
            val routine = routines.addRoutine(Routine(name = "Split"))
            val a = routines.addDay(routine, "Rest")!!
            val b = routines.addDay(routine, "Rest")!!

            assertNull(routines.addDay(9999, "Lost"))
            assertTrue(routines.renameDay(b, "Legs"))
            assertFalse(routines.renameDay(9999, "Lost"))
            assertEquals(
                listOf(
                    RoutineDaySummary(RoutineDay(a, routine, "Rest", 0), 0),
                    RoutineDaySummary(RoutineDay(b, routine, "Legs", 1), 0),
                ),
                routines.observeDays(routine).first(),
            )
            assertEquals(RoutineDay(b, routine, "Legs", 1), routines.observeDay(b).first())
        }

    @Test
    fun reorderingDaysStoresTheOrderAndReconcilesWithDaysAddedOrDeletedMeanwhile() =
        runTest {
            val routine = routines.addRoutine(Routine(name = "Split"))
            val (a, b, c) = listOf("A", "B", "C").map { routines.addDay(routine, it)!! }

            routines.reorderDays(routine, listOf(c, a, b))
            assertEquals(listOf("C", "A", "B"), dayNames(routine))

            // The list on screen was C A B; meanwhile B was deleted and D added. The drop asked for B C A.
            routines.deleteDay(b, confirmedExerciseCount = 0)
            routines.addDay(routine, "D")
            routines.reorderDays(routine, listOf(b, c, a))
            assertEquals(listOf("C", "A", "D"), dayNames(routine))
            assertEquals(listOf(0, 1, 2), routines.observeDays(routine).first().map { it.day.position })
        }

    @Test
    fun aReorderIsOneTransactionThatLeavesEverythingAsItWasWhenAWriteInItFails() =
        runTest {
            val routine = routines.addRoutine(Routine(name = "Split"))
            val ids = listOf("A", "B", "C", "D").map { routines.addDay(routine, it)!! }
            val day = ids.first()
            routines.addExercisesToDay(day, listOf(bench, squat, row))
            val entries = entryIds(day)
            // Fail the third position write of each reorder, after two have been made.
            database.useWriterConnection { connection ->
                connection.usePrepared(
                    "CREATE TEMP TRIGGER fail_day BEFORE UPDATE OF position ON routine_day WHEN NEW.id = ${ids[1]} " +
                        "BEGIN SELECT RAISE(ABORT, 'interrupted'); END",
                ) { it.step() }
                connection.usePrepared(
                    "CREATE TEMP TRIGGER fail_exercise BEFORE UPDATE OF position ON routine_exercise " +
                        "WHEN NEW.id = ${entries[0]} BEGIN SELECT RAISE(ABORT, 'interrupted'); END",
                ) { it.step() }
            }
            val before = database.dumpAll()

            assertTrue(runCatching { routines.reorderDays(routine, ids.reversed()) }.isFailure)
            assertTrue(runCatching { routines.reorderDayExercises(day, entries.reversed()) }.isFailure)

            assertEquals(before, database.dumpAll())
            assertEquals(listOf("A", "B", "C", "D"), dayNames(routine))
        }

    @Test
    fun exercisesAreAddedAtTheEndInOrderWithRepeatsAndSkippingDeletedOnes() =
        runTest {
            val routine = routines.addRoutine(Routine(name = "Split"))
            val day = routines.addDay(routine, "A")!!

            assertTrue(routines.addExercisesToDay(day, listOf(squat, bench)))
            assertTrue(routines.addExercisesToDay(day, listOf(bench, 9999, squat)))
            assertFalse(routines.addExercisesToDay(4242, listOf(bench)))

            assertEquals(listOf(squat, bench, bench, squat), exercisesOf(day))
            assertEquals(listOf(0, 1, 2, 3), routines.observeDayExercises(day).first().map { it.position })
            assertEquals(4, routines.getDayExerciseCount(day))
            assertEquals(
                4,
                routines
                    .observeDays(routine)
                    .first()
                    .single()
                    .exerciseCount,
            )
        }

    @Test
    fun exercisesOfADayAreReorderedAndRemoved() =
        runTest {
            val routine = routines.addRoutine(Routine(name = "Split"))
            val day = routines.addDay(routine, "A")!!
            routines.addExercisesToDay(day, listOf(bench, squat, row))
            val (first, second, third) = entryIds(day)

            routines.reorderDayExercises(day, listOf(third, first, second))
            assertEquals(listOf(row, bench, squat), exercisesOf(day))

            routines.removeExerciseFromDay(first)
            routines.removeExerciseFromDay(first)
            assertEquals(listOf(row, squat), exercisesOf(day))
            assertEquals(
                3,
                database
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .size,
            )
        }

    @Test
    fun anExerciseMovesToTheEndOfAnotherDayOfTheSameRoutineOnly() =
        runTest {
            val routine = routines.addRoutine(Routine(name = "Split"))
            val other = routines.addRoutine(Routine(name = "Other"))
            val a = routines.addDay(routine, "A")!!
            val b = routines.addDay(routine, "B")!!
            val foreign = routines.addDay(other, "X")!!
            routines.addExercisesToDay(a, listOf(bench, squat))
            routines.addExercisesToDay(b, listOf(row))
            val moved = entryIds(a).first()

            assertFalse(routines.moveExerciseToDay(moved, foreign))
            assertFalse(routines.moveExerciseToDay(moved, 9999))
            assertFalse(routines.moveExerciseToDay(9999, b))
            assertEquals(listOf(bench, squat), exercisesOf(a))

            assertTrue(routines.moveExerciseToDay(moved, b))
            assertEquals(listOf(squat), exercisesOf(a))
            assertEquals(listOf(row, bench), exercisesOf(b))
            assertEquals(listOf(0, 1), routines.observeDayExercises(b).first().map { it.position })
            assertTrue(routines.moveExerciseToDay(moved, b))
            assertEquals(listOf(row, bench), exercisesOf(b))
        }

    @Test
    fun aCopyHoldsEveryDayAndExerciseInOrderAndChangesNothingOfTheOriginal() =
        runTest {
            val source = routines.addRoutine(Routine(name = "Push", notes = "Heavy\nweek"))
            val a = routines.addDay(source, "A")!!
            val b = routines.addDay(source, "B")!!
            val c = routines.addDay(source, "C")!!
            routines.addExercisesToDay(a, listOf(bench, squat, bench))
            routines.addExercisesToDay(c, listOf(row))
            routines.reorderDays(source, listOf(c, a, b))
            val before = database.dumpAll()

            val copy = routines.copyRoutine(source, "Push (copy)")!!

            assertEquals(Routine(copy, "Push (copy)", "Heavy\nweek"), routines.observeRoutine(copy).first())
            assertEquals(listOf("C", "A", "B"), dayNames(copy))
            val copiedDays = routines.observeDays(copy).first().map { it.day.id }
            assertEquals(
                listOf(listOf(row), listOf(bench, squat, bench), emptyList()),
                copiedDays.map { exercisesOf(it) },
            )
            assertTrue(copiedDays.none { it in listOf(a, b, c) })
            val after = database.dumpAll()
            listOf("routine", "routine_day", "routine_exercise").forEach { table ->
                assertTrue(table, after.getValue(table).containsAll(before.getValue(table)))
            }
            assertEquals(RoutineContents(3, 4), routines.getRoutineContents(copy))
            assertNull(routines.copyRoutine(9999, "Nothing"))
            assertTrue(
                runCatching { routines.copyRoutine(source, "push") }.exceptionOrNull() is RoutineNameTakenException,
            )
            assertEquals(after, database.dumpAll())
        }

    @Test
    fun aRoutineIsDeletedWithItsDaysAndExercisesOnlyWhenTheCountsAreTheConfirmedOnes() =
        runTest {
            val routine = routines.addRoutine(Routine(name = "Split"))
            val a = routines.addDay(routine, "A")!!
            routines.addDay(routine, "B")
            routines.addExercisesToDay(a, listOf(bench, squat))
            val shown = routines.getRoutineContents(routine)!!
            assertEquals(RoutineContents(dayCount = 2, exerciseCount = 2), shown)

            routines.addExercisesToDay(a, listOf(row))
            assertEquals(RoutineDeletion.Changed(RoutineContents(2, 3)), routines.deleteRoutine(routine, shown))
            assertEquals(2, dayNames(routine).size)

            assertEquals(
                RoutineDeletion.Deleted(RoutineContents(2, 3)),
                routines.deleteRoutine(routine, RoutineContents(2, 3)),
            )
            assertEquals(RoutineDeletion.NotFound, routines.deleteRoutine(routine, RoutineContents(2, 3)))
            assertNull(routines.getRoutineContents(routine))
            assertTrue(database.dumpAll().getValue("routine_day").isEmpty())
            assertTrue(database.dumpAll().getValue("routine_exercise").isEmpty())
            assertEquals(
                3,
                database
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .size,
            )
        }

    @Test
    fun aDayIsDeletedWithItsExercisesOnlyWhenTheCountIsTheConfirmedOne() =
        runTest {
            val routine = routines.addRoutine(Routine(name = "Split"))
            val a = routines.addDay(routine, "A")!!
            val b = routines.addDay(routine, "B")!!
            routines.addExercisesToDay(a, listOf(bench))
            routines.addExercisesToDay(b, listOf(squat))

            assertEquals(RoutineDayDeletion.Changed(1), routines.deleteDay(a, confirmedExerciseCount = 0))
            assertEquals(RoutineDayDeletion.Deleted(1), routines.deleteDay(a, confirmedExerciseCount = 1))
            assertEquals(RoutineDayDeletion.NotFound, routines.deleteDay(a, confirmedExerciseCount = 1))
            assertNull(routines.getDayExerciseCount(a))
            assertNull(routines.observeDay(a).first())
            assertEquals(listOf("B"), dayNames(routine))
            assertEquals(listOf(squat), exercisesOf(b))
        }

    @Test
    fun deletingAnExerciseFromTheDatabaseRemovesItFromEveryRoutineDay() =
        runTest {
            val first = routines.addRoutine(Routine(name = "First"))
            val second = routines.addRoutine(Routine(name = "Second"))
            val a = routines.addDay(first, "A")!!
            val b = routines.addDay(second, "B")!!
            routines.addExercisesToDay(a, listOf(bench, squat, bench))
            routines.addExercisesToDay(b, listOf(bench, row))

            exercises.deleteExercise(bench, ExerciseContents(setCount = 0))

            assertEquals(listOf(squat), exercisesOf(a))
            assertEquals(listOf(row), exercisesOf(b))
            assertEquals(
                listOf(1, 1),
                listOf(first, second).map {
                    routines
                        .observeDays(it)
                        .first()
                        .single()
                        .exerciseCount
                },
            )
        }
}
