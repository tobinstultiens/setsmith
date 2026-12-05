package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CopySetsUseCaseTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val running = Exercise(id = 2, name = "Running", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val workouts = FakeWorkoutRepository()
    private val copy = CopySetsUseCase(SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()))

    private suspend fun log(
        date: LocalDate,
        weightKg: Double,
        reps: Int,
        comment: String = "",
    ) = workouts.addSet(WorkoutSet(exerciseId = 1, date = date, weightKg = weightKg, reps = reps, comment = comment))

    private suspend fun sets(exerciseId: Long = 1) = workouts.observeSetsOn(today, exerciseId).first()

    @Test
    fun `copies are appended after the sets of the day, in the order the sets had`() =
        runTest {
            log(today, 50.0, 10)
            val older = log(today.minusDays(7), 60.0, 8)
            val olderSecond = log(today.minusDays(7), 65.0, 6)
            val newer = log(today.minusDays(2), 70.0, 5)

            // Handed over in any order, they are added oldest first, then by set order.
            val count = copy(bench, listOf(newer, olderSecond, older), today)

            assertEquals(3, count)
            assertEquals(listOf(50.0, 60.0, 65.0, 70.0), sets().map { it.weightKg })
            assertEquals(listOf(1, 2, 3, 4), sets().map { it.order })
        }

    @Test
    fun `a copy carries the values only, not the comment`() =
        runTest {
            val source = log(today.minusDays(1), 80.0, 8, comment = "felt heavy")

            copy(bench, listOf(source), today)

            val copied = sets().single()
            assertEquals(80.0, copied.weightKg, 0.0)
            assertEquals(8, copied.reps)
            assertEquals("", copied.comment)
            assertEquals("felt heavy", workouts.getSet(source.id)!!.comment)
        }

    @Test
    fun `distance keeps the unit it was entered in`() =
        runTest {
            val run =
                workouts.addSet(
                    WorkoutSet(
                        exerciseId = 2,
                        date = today.minusDays(3),
                        distanceMetres = 3_218.688,
                        distanceUnit = DistanceUnit.MILES,
                        durationSeconds = 1_200,
                    ),
                )

            copy(running, listOf(run), today)

            val copied = sets(2).single()
            assertEquals(3_218.688, copied.distanceMetres, 0.0)
            assertEquals(DistanceUnit.MILES, copied.distanceUnit)
            assertEquals(1_200L, copied.durationSeconds)
        }

    @Test
    fun `values the type does not record are stored as zero, and refused sets are skipped`() =
        runTest {
            val withStrayDistance =
                WorkoutSet(
                    id = 90,
                    exerciseId = 1,
                    date = today.minusDays(1),
                    weightKg = 40.0,
                    reps = 5,
                    distanceMetres = 99.0,
                )
            val empty = WorkoutSet(id = 91, exerciseId = 1, date = today.minusDays(1))

            val count = copy(bench, listOf(withStrayDistance, empty), today)

            assertEquals(1, count)
            assertEquals(0.0, sets().single().distanceMetres, 0.0)
        }

    @Test
    fun `the weight unit of the exercise plays no part, the stored kilograms are copied`() =
        runTest {
            val pounds = bench.copy(weightUnit = ExerciseWeightUnit.POUNDS)
            val source = log(today.minusDays(1), 102.0582, 5)

            copy(pounds, listOf(source), today)

            assertEquals(102.0582, sets().single().weightKg, 0.0)
        }

    @Test
    fun `copies of ticked sets start unticked and the source stays ticked`() =
        runTest {
            val source = log(today.minusDays(7), 60.0, 8)
            workouts.updateSetCompleted(source.id, true)
            val ticked = workouts.getSet(source.id)!!

            copy(bench, listOf(ticked), today)

            assertEquals(listOf(false), sets().map { it.isCompleted })
            assertEquals(true, workouts.getSet(source.id)!!.isCompleted)
        }

    @Test
    fun `a whole day or one set of it is copied the same way, in pounds as in kilograms`() =
        runTest {
            val pounds = bench.copy(weightUnit = ExerciseWeightUnit.POUNDS)
            val day = today.minusDays(5)
            val first = log(day, 45.359237, 5)
            val second = log(day, 50.0, 3, comment = "slow")

            assertEquals(2, copy(pounds, listOf(second, first), today))
            assertEquals(listOf(45.359237, 50.0), sets().map { it.weightKg })
            assertEquals(listOf("", ""), sets().map { it.comment })

            val other = today.plusDays(1)
            assertEquals(1, copy(bench, listOf(second), other))
            val copied = workouts.observeSetsOn(other, 1).first().single()
            assertEquals(50.0, copied.weightKg, 0.0)
            assertEquals(3, copied.reps)
            assertEquals("", copied.comment)
        }

    @Test
    fun `records are recalculated for the copies, a tie does not take the trophy`() =
        runTest {
            val old = log(today.minusDays(10), 100.0, 5)
            val heavier = log(today.minusDays(3), 110.0, 5)
            workouts.rebuildRecords()(1)
            assertEquals(false, workouts.getSet(old.id)!!.isPersonalRecord)
            assertEquals(true, workouts.getSet(heavier.id)!!.isPersonalRecord)

            copy(bench, listOf(workouts.getSet(old.id)!!, workouts.getSet(heavier.id)!!), today)

            val copies = sets()
            assertEquals(listOf(100.0, 110.0), copies.map { it.weightKg })
            assertEquals(listOf(false, false), copies.map { it.isPersonalRecord })
            assertEquals(true, workouts.getSet(heavier.id)!!.isPersonalRecord)
        }

    @Test
    fun `the sets of the selected day itself are copied after the day's own sets`() =
        runTest {
            val own = log(today, 60.0, 8, comment = "own")

            copy(bench, listOf(workouts.getSet(own.id)!!), today)

            assertEquals(listOf(60.0, 60.0), sets().map { it.weightKg })
            assertEquals(listOf("own", ""), sets().map { it.comment })
            assertEquals(listOf(1, 2), sets().map { it.order })
        }
}
