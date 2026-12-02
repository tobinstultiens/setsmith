package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.data.db.exercise
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.set
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWorkout
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RoomExerciseHistoryRepositoryTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: SetsmithDatabase
    private lateinit var history: RoomExerciseHistoryRepository
    private lateinit var workouts: RoomWorkoutRepository
    private var bench = 0L
    private var squat = 0L
    private val newest = LocalDate.of(2026, 12, 2)

    @Before
    fun setUp() =
        runTest(dispatcher) {
            database = inMemoryDatabase()
            history = RoomExerciseHistoryRepository(database.workoutSetDao(), dispatcher)
            workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), dispatcher)
            val chest = database.categoryDao().insert(category("Chest"))
            bench = database.exerciseDao().insert(exercise(chest, "Barbell Bench Press"))
            squat = database.exerciseDao().insert(exercise(chest, "Squat"))
        }

    @After
    fun tearDown() {
        database.close()
    }

    /** Logs [count] sets of [exerciseId] on [date]; the reps say which set it is. */
    private suspend fun log(
        date: LocalDate,
        count: Int = 1,
        exerciseId: Long = bench,
    ) = repeat(count) { index -> workouts.addSet(WorkoutSet(exerciseId = exerciseId, date = date, reps = index + 1)) }

    private fun List<ExerciseWorkout>.dates() = map { it.date }

    @Test
    fun `an exercise without sets has an empty history`() =
        runTest(dispatcher) {
            log(newest, exerciseId = squat)

            assertTrue(history.getHistoryPage(bench, null, 10).isEmpty())
        }

    @Test
    fun `the first page is the newest days with their sets in set order, and only this exercise's`() =
        runTest(dispatcher) {
            log(newest.minusDays(10), count = 2)
            log(newest.minusDays(4), count = 3)
            log(newest.minusDays(4), exerciseId = squat)
            log(newest, count = 1)

            val page = history.getHistoryPage(bench, null, 2)

            assertEquals(listOf(newest, newest.minusDays(4)), page.dates())
            assertEquals(listOf(1, 2, 3), page[1].sets.map { it.reps })
            assertEquals(listOf(1, 2, 3), page[1].sets.map { it.order })
            assertTrue(page.flatMap { it.sets }.all { it.exerciseId == bench })
        }

    @Test
    fun `later pages continue after the date of the last workout, and the last page is partial`() =
        runTest(dispatcher) {
            (0 until 5).forEach { log(newest.minusDays(it.toLong() * 3)) }

            val first = history.getHistoryPage(bench, null, 2)
            val second = history.getHistoryPage(bench, first.last().date, 2)
            val third = history.getHistoryPage(bench, second.last().date, 2)
            val fourth = history.getHistoryPage(bench, third.last().date, 2)

            assertEquals(listOf(0L, 3L), first.dates().map { newest.toEpochDay() - it.toEpochDay() })
            assertEquals(listOf(6L, 9L), second.dates().map { newest.toEpochDay() - it.toEpochDay() })
            assertEquals(listOf(12L), third.dates().map { newest.toEpochDay() - it.toEpochDay() })
            assertTrue(fourth.isEmpty())
        }

    @Test
    fun `a page of exactly the limit is followed by an empty one`() =
        runTest(dispatcher) {
            log(newest)
            log(newest.minusDays(1))

            val page = history.getHistoryPage(bench, null, 2)

            assertEquals(2, page.size)
            assertTrue(history.getHistoryPage(bench, page.last().date, 2).isEmpty())
        }

    @Test
    fun `sets added between two page loads cause no duplicates and no gaps`() =
        runTest(dispatcher) {
            (0 until 6).forEach { log(newest.minusDays(it.toLong() * 2), count = 2) }
            val first = history.getHistoryPage(bench, null, 3)

            // A set on a day already loaded, a new newer day, and a new day inside the part not loaded yet.
            log(newest.minusDays(2))
            log(newest.plusDays(1))
            log(newest.minusDays(7))
            val second = history.getHistoryPage(bench, first.last().date, 3)
            val third = history.getHistoryPage(bench, second.last().date, 3)

            val loaded = (first + second + third).dates()
            assertEquals(loaded.distinct(), loaded)
            // Everything older than the cursor is there exactly once, including the day added in between.
            val expected = (0 until 6).map { newest.minusDays(it.toLong() * 2) }.drop(3) + newest.minusDays(7)
            assertEquals(expected.sortedDescending(), (second + third).dates())
            // The days of the first page are not repeated even though one of them gained a set.
            assertTrue((second + third).dates().none { it >= first.last().date })
        }

    @Test
    fun `a day of the exercise whose sets were all deleted is not listed`() =
        runTest(dispatcher) {
            val only = workouts.addSet(WorkoutSet(exerciseId = bench, date = newest))
            log(newest.minusDays(1))
            workouts.deleteSet(only.id)

            assertEquals(listOf(newest.minusDays(1)), history.getHistoryPage(bench, null, 10).dates())
        }

    @Test
    fun `a history of 1500 days pages without gaps or duplicates and every page is fast`() =
        runTest(dispatcher) {
            val dao = database.workoutSetDao()
            val days = 1_500
            repeat(days) { offset ->
                val date = newest.minusDays(offset.toLong())
                repeat(3) { index -> dao.insert(set(bench, date, order = index + 1, reps = index + 1)) }
                dao.insert(set(squat, date))
            }

            val pageSize = 30
            var cursor: LocalDate? = null
            val seen = mutableListOf<LocalDate>()
            val timings = mutableListOf<Long>()
            while (true) {
                val start = System.nanoTime()
                val page = history.getHistoryPage(bench, cursor, pageSize)
                timings += (System.nanoTime() - start) / NANOS_PER_MILLI
                seen += page.dates()
                assertTrue(page.all { it.sets.size == 3 })
                if (page.size < pageSize) break
                cursor = page.last().date
            }

            assertEquals(days, seen.size)
            assertEquals(seen.distinct(), seen)
            assertEquals(seen.sortedDescending(), seen)
            println(
                "HISTORY-1500: first page ${timings.first()} ms, page 26 of ${timings.size} ${timings[25]} ms, " +
                    "slowest ${timings.max()} ms, all ${timings.size} pages ${timings.sum()} ms",
            )
            assertTrue("slowest page ${timings.max()} ms", timings.max() < SLOWEST_PAGE_MILLIS)
        }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
        const val SLOWEST_PAGE_MILLIS = 1_000L
    }
}
