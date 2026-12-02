package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.exercise
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.set
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutSetDaoTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var dao: WorkoutSetDao
    private var bench = 0L
    private var squat = 0L

    @Before
    fun setUp() =
        runTest {
            database = inMemoryDatabase()
            dao = database.workoutSetDao()
            val chest = database.categoryDao().insert(category("Chest"))
            val legs = database.categoryDao().insert(category("Legs"))
            bench = database.exerciseDao().insert(exercise(chest, "Barbell Bench Press"))
            squat = database.exerciseDao().insert(exercise(legs, "Barbell Squat"))
        }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertedSetIsReadBackWithAllColumns() =
        runTest {
            val stored =
                set(bench).copy(
                    weightKg = 102.5,
                    reps = 5,
                    distanceMetres = 1609.344,
                    durationSeconds = 3_725,
                    distanceUnit = "mi",
                    comment = "felt easy",
                    isCompleted = true,
                    isPersonalRecord = true,
                )

            val id = dao.insert(stored)

            assertEquals(stored.copy(id = id), dao.getById(id))
        }

    @Test
    fun columnsOmittedFromAnInsertGetTheirDefaults() =
        runTest {
            database.useWriterConnection { connection ->
                connection.usePrepared(
                    "INSERT INTO workout_set (exercise_id, date, set_order) VALUES ($bench, '2026-01-15', 1)",
                ) { it.step() }
            }

            val stored = dao.observeByDate(day).first().single()

            assertEquals(0.0, stored.weightKg, 0.0)
            assertEquals(0, stored.reps)
            assertEquals("m", stored.distanceUnit)
            assertEquals("", stored.comment)
            assertEquals(false, stored.isCompleted)
            assertEquals(false, stored.isPersonalRecord)
            assertEquals("NORMAL", stored.setType)
            assertNull(stored.parentSetId)
        }

    @Test
    fun queryByDateReturnsOnlyThatDate() =
        runTest {
            val today = dao.insert(set(bench, date = day))
            dao.insert(set(bench, date = day.minusDays(1)))
            dao.insert(set(bench, date = day.plusDays(1)))

            assertEquals(listOf(today), dao.observeByDate(day).first().map { it.id })
        }

    @Test
    fun setsOfADayAreInWorkoutOrderThenSetOrder() =
        runTest {
            // Bench is logged first, then squat, then more bench with its order out of insert order.
            val bench1 = dao.insert(set(bench, order = 1))
            val squat1 = dao.insert(set(squat, order = 1))
            val bench3 = dao.insert(set(bench, order = 3))
            val bench2 = dao.insert(set(bench, order = 2))

            assertEquals(listOf(bench1, bench2, bench3, squat1), dao.observeByDate(day).first().map { it.id })
        }

    @Test
    fun setsOfOneExerciseOnADayAreInSetOrder() =
        runTest {
            val second = dao.insert(set(bench, order = 2))
            val first = dao.insert(set(bench, order = 1))
            dao.insert(set(squat, order = 1))
            dao.insert(set(bench, date = day.plusDays(1)))

            assertEquals(listOf(first, second), dao.observeByDateAndExercise(day, bench).first().map { it.id })
        }

    @Test
    fun insertAtEndNumbersSetsPerExerciseAndDate() =
        runTest {
            val orders =
                listOf(
                    dao.insertAtEnd(set(bench, order = 42)),
                    dao.insertAtEnd(set(bench)),
                    dao.insertAtEnd(set(squat)),
                    dao.insertAtEnd(set(bench, date = day.plusDays(1))),
                    dao.insertAtEnd(set(bench)),
                ).map { it.order }

            assertEquals(listOf(1, 2, 1, 1, 3), orders)
        }

    @Test
    fun deletingAnExerciseDeletesItsSets() =
        runTest {
            dao.insert(set(bench))
            dao.insert(set(bench, date = day.minusDays(7)))
            val squatSet = dao.insert(set(squat))

            database.exerciseDao().deleteById(bench)

            assertEquals(listOf(squatSet), dao.observeByDate(day).first().map { it.id })
            assertTrue(dao.observeByDate(day.minusDays(7)).first().isEmpty())
        }

    @Test
    fun deletingAParentSetClearsTheReferenceOfItsChildren() =
        runTest {
            val parent = dao.insert(set(bench, order = 1))
            val child = dao.insert(set(bench, order = 2).copy(parentSetId = parent))

            dao.deleteById(parent)

            assertNull(dao.getById(child)?.parentSetId)
        }

    @Test
    fun aSetForAMissingExerciseIsRejected() =
        runTest {
            val failure = runCatching { dao.insert(set(exerciseId = 9_999)) }.exceptionOrNull()

            assertTrue(failure?.message.orEmpty(), failure?.message.orEmpty().contains("FOREIGN KEY"))
            assertTrue(dao.observeByDate(day).first().isEmpty())
        }
}
