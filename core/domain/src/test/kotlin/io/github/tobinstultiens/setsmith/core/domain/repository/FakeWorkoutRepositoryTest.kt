package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** The fake must keep the contract of the Room repository, or tests built on it prove nothing. */
class FakeWorkoutRepositoryTest {
    private val day = LocalDate.of(2026, 1, 15)
    private val repository = FakeWorkoutRepository()

    @Test
    fun `added sets are appended per exercise and date`() =
        runTest {
            val first = repository.addSet(WorkoutSet(exerciseId = 1, date = day, order = 99))
            val second = repository.addSet(WorkoutSet(exerciseId = 1, date = day))
            val otherExercise = repository.addSet(WorkoutSet(exerciseId = 2, date = day))
            val otherDay = repository.addSet(WorkoutSet(exerciseId = 1, date = day.plusDays(1)))

            assertEquals(listOf(1, 2, 1, 1), listOf(first, second, otherExercise, otherDay).map { it.order })
        }

    @Test
    fun `sets of a day are in workout order`() =
        runTest {
            val bench = repository.addSet(WorkoutSet(exerciseId = 7, date = day))
            val squat = repository.addSet(WorkoutSet(exerciseId = 3, date = day))
            val benchAgain = repository.addSet(WorkoutSet(exerciseId = 7, date = day))

            assertEquals(listOf(bench, benchAgain, squat), repository.observeSetsOn(day).first())
        }

    @Test
    fun `workout dates are the dates with a set, without duplicates or comment only dates`() =
        runTest {
            repository.addSet(WorkoutSet(exerciseId = 1, date = day))
            repository.addSet(WorkoutSet(exerciseId = 2, date = day))
            repository.addSet(WorkoutSet(exerciseId = 1, date = day.plusDays(2)))
            repository.saveWorkoutComment(WorkoutComment(date = day.minusDays(1), text = "rest"))

            assertEquals(setOf(day, day.plusDays(2)), repository.getWorkoutDates())
        }

    @Test
    fun `workout comment is saved, replaced and deleted`() =
        runTest {
            repository.saveWorkoutComment(WorkoutComment(day, "short on time"))
            repository.saveWorkoutComment(WorkoutComment(day, "felt strong"))
            assertEquals("felt strong", repository.observeWorkoutComment(day).first()?.text)

            repository.deleteWorkoutComment(day)
            assertNull(repository.observeWorkoutComment(day).first())
        }
}
