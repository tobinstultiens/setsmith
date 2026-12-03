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
    fun `sets between two dates include both edges, exclude outside dates and are ordered by date then id`() =
        runTest(dispatcher) {
            val before = repository.addSet(WorkoutSet(exerciseId = bench, date = day.minusDays(1)))
            val lastOfDay = repository.addSet(WorkoutSet(exerciseId = bench, date = day.plusDays(2)))
            val firstEdge = repository.addSet(WorkoutSet(exerciseId = running, date = day))
            val secondOfFirstEdge = repository.addSet(WorkoutSet(exerciseId = bench, date = day))
            val after = repository.addSet(WorkoutSet(exerciseId = bench, date = day.plusDays(3)))

            val between = repository.observeSetsBetween(day, day.plusDays(2)).first()

            assertEquals(listOf(firstEdge, secondOfFirstEdge, lastOfDay), between)
            assertTrue(before !in between && after !in between)
            assertEquals(emptyList<WorkoutSet>(), repository.observeSetsBetween(day.plusDays(2), day).first())
            assertEquals(listOf(firstEdge, secondOfFirstEdge), repository.observeSetsBetween(day, day).first())
        }

    @Test
    fun `a range across a year boundary uses date order, not text of the month`() =
        runTest(dispatcher) {
            val december =
                repository.addSet(
                    WorkoutSet(exerciseId = bench, date = java.time.LocalDate.of(2025, 12, 31)),
                )
            val january = repository.addSet(WorkoutSet(exerciseId = bench, date = java.time.LocalDate.of(2026, 1, 1)))

            val range =
                repository
                    .observeSetsBetween(java.time.LocalDate.of(2025, 12, 1), java.time.LocalDate.of(2026, 1, 31))
                    .first()

            assertEquals(listOf(december, january), range)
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

            val updated = added.copy(reps = 10)
            repository.updateSetValues(updated)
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

    @Test
    fun setCommentIsAddedChangedAndDeleted() =
        runTest(dispatcher) {
            val set = repository.addSet(WorkoutSet(exerciseId = bench, date = day, weightKg = 80.0, reps = 8))
            val other = repository.addSet(WorkoutSet(exerciseId = bench, date = day, weightKg = 82.5, reps = 6))
            assertEquals("", set.comment)
            val emissions = backgroundScope.emissionsOf(repository.observeSetsOn(day, bench))
            emissions.receive()

            repository.updateSetComment(set.id, "felt easy\nleft shoulder sore")
            assertEquals(
                "felt easy\nleft shoulder sore",
                emissions.receiveUntil { it.first().comment.isNotEmpty() }.first().comment,
            )

            repository.updateSetComment(set.id, "felt heavy")
            assertEquals("felt heavy", repository.getSet(set.id)?.comment)

            repository.updateSetComment(set.id, null)
            assertEquals("", repository.getSet(set.id)?.comment)
            // Only that set's comment column was written.
            assertEquals(set, repository.getSet(set.id))
            assertEquals(other, repository.getSet(other.id))
        }

    @Test
    fun updatingASetsValuesKeepsItsCommentWhenTheCallerKeepsTheSet() =
        runTest(dispatcher) {
            val set = repository.addSet(WorkoutSet(exerciseId = bench, date = day, weightKg = 80.0, reps = 8))
            repository.updateSetComment(set.id, "felt easy")

            val stored = checkNotNull(repository.getSet(set.id))
            repository.updateSetValues(stored.copy(weightKg = 85.0))

            assertEquals("felt easy", stored.comment)
            assertEquals("felt easy", repository.getSet(set.id)?.comment)
            assertEquals(85.0, repository.getSet(set.id)?.weightKg ?: 0.0, 0.0)
        }

    @Test
    fun updatingValuesWritesOnlyTheValuesEvenFromAStaleCopy() =
        runTest(dispatcher) {
            val stored = repository.addSet(WorkoutSet(exerciseId = bench, date = day, weightKg = 80.0, reps = 5))
            // A copy that differs from the stored set in every other field must not overwrite any of them.
            val stale =
                stored.copy(
                    exerciseId = running,
                    date = day.minusDays(1),
                    order = 9,
                    exercisePosition = 4,
                    comment = "stale",
                    isCompleted = true,
                    weightKg = 85.0,
                    reps = 6,
                )

            repository.updateSetValues(stale)

            assertEquals(stored.copy(weightKg = 85.0, reps = 6), repository.getSet(stored.id))
            repository.updateSetValues(stale.copy(id = stored.id + 100))
            assertEquals(listOf(stored.copy(weightKg = 85.0, reps = 6)), repository.observeSetsOn(day).first())
        }

    @Test
    fun commentOfAMissingSetIsIgnored() =
        runTest(dispatcher) {
            repository.updateSetComment(404, "nobody home")

            assertTrue(repository.observeSetsOn(day).first().isEmpty())
            assertNull(repository.getSet(404))
        }

    @Test
    fun deletingASetLeavesNothingOfItsCommentBehind() =
        runTest(dispatcher) {
            val set = repository.addSet(WorkoutSet(exerciseId = bench, date = day))
            val kept = repository.addSet(WorkoutSet(exerciseId = bench, date = day))
            repository.updateSetComment(set.id, "sore")
            repository.updateSetComment(kept.id, "fine")

            repository.deleteSet(set.id)

            assertNull(repository.getSet(set.id))
            assertEquals(listOf("fine"), repository.observeSetsOn(day).first().map { it.comment })
            // The comment is a column of the set row, so there is no row left that could hold it.
            val rowsWithText =
                database
                    .workoutSetDao()
                    .observeByDate(day)
                    .first()
                    .count { "sore" in it.comment }
            assertEquals(0, rowsWithText)
            // A set added later (it may get a new id) does not inherit the old text.
            assertEquals("", repository.addSet(WorkoutSet(exerciseId = bench, date = day)).comment)
        }

    @Test
    fun workoutCommentIsReadByDate() =
        runTest(dispatcher) {
            assertNull(repository.observeWorkoutComment(day).first())

            repository.saveWorkoutComment(WorkoutComment(day, "short on time"))
            repository.saveWorkoutComment(WorkoutComment(day.plusDays(1), "felt strong"))
            assertEquals(WorkoutComment(day, "short on time"), repository.observeWorkoutComment(day).first())

            repository.saveWorkoutComment(WorkoutComment(day, "short on time, skipped legs"))
            assertEquals("short on time, skipped legs", repository.observeWorkoutComment(day).first()?.text)

            repository.deleteWorkoutComment(day)
            assertNull(repository.observeWorkoutComment(day).first())
            assertEquals("felt strong", repository.observeWorkoutComment(day.plusDays(1)).first()?.text)
        }

    @Test
    fun workoutCommentsAreReadForARangeOfDatesInOrder() =
        runTest(dispatcher) {
            repository.saveWorkoutComment(WorkoutComment(day.plusDays(5), "e"))
            repository.saveWorkoutComment(WorkoutComment(day.minusDays(1), "before"))
            repository.saveWorkoutComment(WorkoutComment(day, "a"))
            repository.saveWorkoutComment(WorkoutComment(day.plusDays(2), "c"))
            repository.saveWorkoutComment(WorkoutComment(day.plusDays(9), "after"))

            assertEquals(
                listOf(WorkoutComment(day, "a"), WorkoutComment(day.plusDays(2), "c")),
                repository.getWorkoutComments(day, day.plusDays(4)),
            )
            // Both ends are included; a single day is a range; a reversed range is empty.
            assertEquals(
                listOf(WorkoutComment(day.plusDays(5), "e")),
                repository.getWorkoutComments(day.plusDays(5), day.plusDays(5)),
            )
            assertEquals(5, repository.getWorkoutComments(day.minusDays(1), day.plusDays(9)).size)
            assertTrue(repository.getWorkoutComments(day.plusDays(4), day).isEmpty())
            assertTrue(repository.getWorkoutComments(day.plusDays(20), day.plusDays(30)).isEmpty())
        }

    @Test
    fun workoutCommentsAcrossAMonthAndYearBoundaryAreInDateOrder() =
        runTest(dispatcher) {
            val newYear = java.time.LocalDate.of(2027, 1, 1)
            repository.saveWorkoutComment(WorkoutComment(newYear, "new year"))
            repository.saveWorkoutComment(WorkoutComment(newYear.minusDays(1), "eve"))
            repository.saveWorkoutComment(WorkoutComment(newYear.minusDays(40), "december"))

            assertEquals(
                listOf("december", "eve", "new year"),
                repository.getWorkoutComments(newYear.minusMonths(2), newYear.plusDays(1)).map { it.text },
            )
        }

    @Test
    fun aWorkoutCommentCanExistOnADayWithoutSets() =
        runTest(dispatcher) {
            repository.saveWorkoutComment(WorkoutComment(day, "rest day, walked"))

            assertEquals("rest day, walked", repository.observeWorkoutComment(day).first()?.text)
            assertTrue(repository.observeSetsOn(day).first().isEmpty())
        }

    @Test
    fun updateSetCompletedWritesOnlyTheFlag() =
        runTest(dispatcher) {
            // 82.7 kg is not exactly representable, so a rewrite through another unit would show up in the bits.
            val stored =
                repository.addSet(
                    WorkoutSet(exerciseId = bench, date = day, weightKg = 82.7, reps = 5, comment = "heavy"),
                )
            val other = repository.addSet(WorkoutSet(exerciseId = bench, date = day, weightKg = 80.0, reps = 5))

            repository.updateSetCompleted(stored.id, true)

            assertEquals(stored.copy(isCompleted = true), repository.getSet(stored.id))
            assertEquals(
                stored.weightKg.toRawBits(),
                repository
                    .getSet(stored.id)!!
                    .weightKg
                    .toRawBits(),
            )
            assertEquals(other, repository.getSet(other.id))

            repository.updateSetCompleted(stored.id, false)

            assertEquals(stored, repository.getSet(stored.id))
        }

    @Test
    fun updateSetCompletedOfAMissingSetDoesNothing() =
        runTest(dispatcher) {
            val stored = repository.addSet(WorkoutSet(exerciseId = bench, date = day, reps = 5))

            repository.updateSetCompleted(stored.id + 100, true)

            assertEquals(listOf(stored), repository.observeSetsOn(day).first())
        }

    @Test
    fun updatingTheValuesOfATickedSetKeepsTheTick() =
        runTest(dispatcher) {
            val stored = repository.addSet(WorkoutSet(exerciseId = bench, date = day, weightKg = 80.0, reps = 5))
            repository.updateSetCompleted(stored.id, true)

            repository.updateSetValues(repository.getSet(stored.id)!!.copy(reps = 6))

            assertEquals(true, repository.getSet(stored.id)!!.isCompleted)
        }
}
