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
    fun `sets between two dates include both edges and are ordered by date then id`() =
        runTest {
            val before = repository.addSet(WorkoutSet(exerciseId = 1, date = day.minusDays(1)))
            val late = repository.addSet(WorkoutSet(exerciseId = 1, date = day.plusDays(2)))
            val edge = repository.addSet(WorkoutSet(exerciseId = 2, date = day))
            val after = repository.addSet(WorkoutSet(exerciseId = 1, date = day.plusDays(3)))

            assertEquals(listOf(edge, late), repository.observeSetsBetween(day, day.plusDays(2)).first())
            assertEquals(emptyList<WorkoutSet>(), repository.observeSetsBetween(day.plusDays(2), day).first())
            assertEquals(listOf(before), repository.observeSetsBetween(day.minusDays(1), day.minusDays(1)).first())
            assertEquals(listOf(after), repository.observeSetsBetween(day.plusDays(3), day.plusDays(3)).first())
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
    fun `first set of the previous workout is the first set of the latest earlier day`() =
        runTest {
            repository.addSet(WorkoutSet(exerciseId = 1, date = day.minusDays(8), weightKg = 50.0))
            val expected = repository.addSet(WorkoutSet(exerciseId = 1, date = day.minusDays(2), weightKg = 80.0))
            repository.addSet(WorkoutSet(exerciseId = 1, date = day.minusDays(2), weightKg = 90.0))
            repository.addSet(WorkoutSet(exerciseId = 1, date = day, weightKg = 70.0))
            repository.addSet(WorkoutSet(exerciseId = 2, date = day.minusDays(1), weightKg = 20.0))

            assertEquals(expected, repository.getFirstSetOfPreviousWorkout(1, day))
            assertNull(repository.getFirstSetOfPreviousWorkout(1, day.minusDays(8)))
        }

    @Test
    fun `latest set is the last set of the latest date of the exercise`() =
        runTest {
            assertNull(repository.getLatestSet(1))
            repository.addSet(WorkoutSet(exerciseId = 1, date = day.minusDays(8), weightKg = 50.0))
            repository.addSet(WorkoutSet(exerciseId = 1, date = day.minusDays(2), weightKg = 80.0))
            val expected = repository.addSet(WorkoutSet(exerciseId = 1, date = day.minusDays(2), weightKg = 90.0))
            repository.addSet(WorkoutSet(exerciseId = 2, date = day, weightKg = 20.0))

            assertEquals(expected, repository.getLatestSet(1))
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

    @Test
    fun `set comment is added, changed and removed without touching other fields`() =
        runTest {
            val set = repository.addSet(WorkoutSet(exerciseId = 1, date = day, weightKg = 80.0, reps = 8))
            val other = repository.addSet(WorkoutSet(exerciseId = 1, date = day, weightKg = 82.5, reps = 6))

            repository.updateSetComment(set.id, "felt easy\nleft shoulder sore")
            assertEquals(set.copy(comment = "felt easy\nleft shoulder sore"), repository.getSet(set.id))
            assertEquals(
                "felt easy\nleft shoulder sore",
                repository
                    .observeSetsOn(day, 1)
                    .first()
                    .first()
                    .comment,
            )

            repository.updateSetComment(set.id, "felt heavy")
            assertEquals("felt heavy", repository.getSet(set.id)?.comment)

            repository.updateSetComment(set.id, null)
            assertEquals(set, repository.getSet(set.id))
            assertEquals(other, repository.getSet(other.id))
            repository.updateSetComment(404, "nobody home")
            assertNull(repository.getSet(404))
        }

    @Test
    fun `deleting a set deletes its comment`() =
        runTest {
            val set = repository.addSet(WorkoutSet(exerciseId = 1, date = day))
            repository.updateSetComment(set.id, "sore")

            repository.deleteSet(set.id)

            assertNull(repository.getSet(set.id))
            assertEquals(emptyList<WorkoutSet>(), repository.observeSetsOn(day).first())
            assertEquals("", repository.addSet(WorkoutSet(exerciseId = 1, date = day)).comment)
        }

    @Test
    fun `workout comment is read by date and for a range of dates in date order`() =
        runTest {
            assertNull(repository.observeWorkoutComment(day).first())
            repository.saveWorkoutComment(WorkoutComment(day.plusDays(5), "e"))
            repository.saveWorkoutComment(WorkoutComment(day.minusDays(1), "before"))
            repository.saveWorkoutComment(WorkoutComment(day, "a"))
            repository.saveWorkoutComment(WorkoutComment(day.plusDays(2), "c"))

            assertEquals(WorkoutComment(day, "a"), repository.observeWorkoutComment(day).first())
            assertEquals(
                listOf(WorkoutComment(day, "a"), WorkoutComment(day.plusDays(2), "c")),
                repository.getWorkoutComments(day, day.plusDays(4)),
            )
            assertEquals(
                listOf(WorkoutComment(day.plusDays(5), "e")),
                repository.getWorkoutComments(day.plusDays(5), day.plusDays(5)),
            )
            assertEquals(emptyList<WorkoutComment>(), repository.getWorkoutComments(day.plusDays(4), day))
        }

    @Test
    fun `completing a set changes only its flag`() =
        runTest {
            val first = repository.addSet(WorkoutSet(exerciseId = 1, date = day, weightKg = 82.7, comment = "heavy"))
            val second = repository.addSet(WorkoutSet(exerciseId = 1, date = day))

            repository.updateSetCompleted(first.id, true)

            assertEquals(listOf(first.copy(isCompleted = true), second), repository.observeSetsOn(day, 1).first())
            repository.updateSetCompleted(first.id, false)
            assertEquals(listOf(first, second), repository.observeSetsOn(day, 1).first())
            repository.updateSetCompleted(99, true)
            assertEquals(listOf(first, second), repository.observeSetsOn(day, 1).first())
        }
}
