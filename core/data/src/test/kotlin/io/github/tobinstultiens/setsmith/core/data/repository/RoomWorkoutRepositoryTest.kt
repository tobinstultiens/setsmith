package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.emissionsOf
import io.github.tobinstultiens.setsmith.core.data.db.exercise
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.receiveUntil
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RoomWorkoutRepositoryTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: SetsmithDatabase
    private lateinit var repository: RoomWorkoutRepository
    private var bench = 0L
    private var running = 0L

    @Before
    fun setUp() =
        runTest(dispatcher) {
            database = inMemoryDatabase()
            repository = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), dispatcher)
            val chest = database.categoryDao().insert(category("Chest"))
            val cardio = database.categoryDao().insert(category("Cardio"))
            bench = database.exerciseDao().insert(exercise(chest, "Barbell Bench Press"))
            running = database.exerciseDao().insert(exercise(cardio, "Running").copy(type = "DISTANCE_AND_TIME"))
        }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `workout dates lists each date with a set once, and not comment only dates`() =
        runTest(dispatcher) {
            assertEquals(emptySet<java.time.LocalDate>(), repository.getWorkoutDates())

            repository.addSet(WorkoutSet(exerciseId = bench, date = day))
            repository.addSet(WorkoutSet(exerciseId = bench, date = day))
            repository.addSet(WorkoutSet(exerciseId = running, date = day.plusDays(3)))
            repository.saveWorkoutComment(WorkoutComment(date = day.minusDays(2), text = "rest"))

            assertEquals(setOf(day, day.plusDays(3)), repository.getWorkoutDates())
        }

    @Test
    fun everyFieldSurvivesTheRoundTrip() =
        runTest(dispatcher) {
            DistanceUnit.entries.forEach { unit ->
                val set =
                    WorkoutSet(
                        exerciseId = running,
                        date = day,
                        weightKg = 12.5,
                        reps = 3,
                        distanceMetres = 5_000.0,
                        durationSeconds = 1_500,
                        distanceUnit = unit,
                        comment = "windy",
                        isCompleted = true,
                        isPersonalRecord = true,
                    )

                val stored = repository.addSet(set)

                assertEquals(stored, repository.getSet(stored.id))
                assertEquals(set.copy(id = stored.id, order = stored.order), stored)
            }
        }

    @Test
    fun addSetAppendsAfterTheExercisesSetsOfThatDay() =
        runTest(dispatcher) {
            val first = repository.addSet(WorkoutSet(exerciseId = bench, date = day, order = 7, weightKg = 80.0))
            val second = repository.addSet(WorkoutSet(exerciseId = bench, date = day, weightKg = 82.5))
            val other = repository.addSet(WorkoutSet(exerciseId = running, date = day))

            assertEquals(listOf(1, 2, 1), listOf(first.order, second.order, other.order))
            assertEquals(listOf(first, second), repository.observeSetsOn(day, bench).first())
            assertEquals(listOf(first, second, other), repository.observeSetsOn(day).first())
        }

    @Test
    fun firstSetOfPreviousWorkoutIsTheFirstSetOfTheLatestEarlierDay() =
        runTest(dispatcher) {
            repository.addSet(WorkoutSet(exerciseId = bench, date = day.minusDays(9), weightKg = 50.0, reps = 10))
            val first =
                repository.addSet(
                    WorkoutSet(exerciseId = bench, date = day.minusDays(3), weightKg = 80.0, reps = 8),
                )
            repository.addSet(WorkoutSet(exerciseId = bench, date = day.minusDays(3), weightKg = 90.0, reps = 3))
            repository.addSet(WorkoutSet(exerciseId = running, date = day.minusDays(1), reps = 1))
            // Today and later days never count as "previous".
            repository.addSet(WorkoutSet(exerciseId = bench, date = day, weightKg = 70.0, reps = 5))
            repository.addSet(WorkoutSet(exerciseId = bench, date = day.plusDays(2), weightKg = 60.0, reps = 5))

            assertEquals(first, repository.getFirstSetOfPreviousWorkout(bench, day))
            assertNull(repository.getFirstSetOfPreviousWorkout(bench, day.minusDays(9)))
            assertNull(repository.getFirstSetOfPreviousWorkout(running, day.minusDays(1)))
        }

    @Test
    fun setsAddedAtTheSameTimeGetDistinctPositions() =
        runTest(dispatcher) {
            val pool = Executors.newFixedThreadPool(4).asCoroutineDispatcher()
            try {
                val parallel = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), pool)

                val orders =
                    (1..20)
                        .map { async(pool) { parallel.addSet(WorkoutSet(exerciseId = bench, date = day)).order } }
                        .awaitAll()

                assertEquals((1..20).toList(), orders.sorted())
            } finally {
                pool.close()
            }
        }

    @Test
    fun observedSetsUpdateWhenSetsChange() =
        runTest(dispatcher) {
            val emissions = backgroundScope.emissionsOf(repository.observeSetsOn(day))
            assertEquals(emptyList<WorkoutSet>(), emissions.receive())

            val added = repository.addSet(WorkoutSet(exerciseId = bench, date = day, weightKg = 80.0, reps = 8))
            assertEquals(listOf(added), emissions.receiveUntil { it.isNotEmpty() })

            val updated = added.copy(reps = 10, comment = "felt easy")
            repository.updateSet(updated)
            assertEquals(listOf(updated), emissions.receiveUntil { it == listOf(updated) })

            repository.deleteSet(added.id)
            assertTrue(emissions.receiveUntil { it.isEmpty() }.isEmpty())
            assertNull(repository.getSet(added.id))
        }

    @Test
    fun observedSetsUpdateWhenTheirExerciseIsDeleted() =
        runTest(dispatcher) {
            repository.addSet(WorkoutSet(exerciseId = bench, date = day))
            val kept = repository.addSet(WorkoutSet(exerciseId = running, date = day))
            val emissions = backgroundScope.emissionsOf(repository.observeSetsOn(day))
            assertEquals(2, emissions.receive().size)

            database.exerciseDao().deleteById(bench)

            assertEquals(listOf(kept), emissions.receiveUntil { it.size == 1 })
        }

    @Test
    fun latestSetIsTheLastSetOfTheLatestDateOfTheExercise() =
        runTest(dispatcher) {
            assertNull(repository.getLatestSet(running))
            repository.addSet(WorkoutSet(exerciseId = running, date = day.minusDays(8), distanceMetres = 100.0))
            repository.addSet(WorkoutSet(exerciseId = running, date = day.minusDays(2), distanceMetres = 200.0))
            val expected =
                repository.addSet(
                    WorkoutSet(
                        exerciseId = running,
                        date = day.minusDays(2),
                        distanceMetres = 1609.344,
                        distanceUnit = DistanceUnit.MILES,
                        durationSeconds = 1500,
                    ),
                )
            repository.addSet(WorkoutSet(exerciseId = bench, date = day))

            assertEquals(expected, repository.getLatestSet(running))
            assertEquals(DistanceUnit.MILES, repository.getLatestSet(running)?.distanceUnit)
        }

    @Test
    fun workoutCommentIsSavedReplacedAndDeleted() =
        runTest(dispatcher) {
            val emissions = backgroundScope.emissionsOf(repository.observeWorkoutComment(day))
            assertNull(emissions.receive())

            repository.saveWorkoutComment(WorkoutComment(day, "short on time"))
            assertEquals("short on time", emissions.receiveUntil { it != null }?.text)

            repository.saveWorkoutComment(WorkoutComment(day, "felt strong"))
            assertEquals("felt strong", emissions.receiveUntil { it?.text == "felt strong" }?.text)
            assertNull(repository.observeWorkoutComment(day.plusDays(1)).first())

            repository.deleteWorkoutComment(day)
            assertNull(emissions.receiveUntil { it == null })
        }
}
