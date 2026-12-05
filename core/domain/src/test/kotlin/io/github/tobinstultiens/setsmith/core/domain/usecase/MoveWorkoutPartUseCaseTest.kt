package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Moving part of a workout (GAP-02) through [MoveWorkoutUseCase] on the fakes: the ticked sets move with their values,
 * comments and ticks, the unticked stay with the workout comment and time, the records of both days follow, and a
 * plan the day no longer matches moves nothing.
 */
class MoveWorkoutPartUseCaseTest {
    private val source = LocalDate.of(2026, 11, 30)
    private val target = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val curl = Exercise(id = 3, name = "Curl", categoryId = 3, type = ExerciseType.WEIGHT_AND_REPS)
    private val all = listOf(bench, squat, curl)
    private val workouts = FakeWorkoutRepository()
    private val typeOf = { id: Long -> all.first { it.id == id }.type }
    private val transfers = FakeWorkoutTransferRepository(workouts, typeOf)
    private val rebuild = RebuildPersonalRecordsUseCase(FakeRecordMarkRepository(workouts, typeOf))
    private val times = FakeWorkoutTimeRepository(workouts)
    private val supersets = FakeSupersetRepository(workouts, typeOf)
    private val move = MoveWorkoutUseCase(workouts, transfers, supersets, times)

    private suspend fun log(
        exercise: Exercise,
        date: LocalDate = source,
        weightKg: Double = 80.0,
        comment: String = "",
        completed: Boolean = false,
    ): WorkoutSet {
        val added =
            workouts.addSet(
                WorkoutSet(
                    exerciseId = exercise.id,
                    date = date,
                    weightKg = weightKg,
                    reps = 5,
                    comment = comment,
                    isCompleted = completed,
                ),
            )
        rebuild(exercise.id)
        return workouts.getSet(added.id)!!
    }

    private suspend fun day(date: LocalDate) = workouts.observeSetsOn(date).first()

    private fun marked() =
        workouts.allSets
            .filter { it.isPersonalRecord }
            .map { it.id }
            .toSet()

    @Test
    fun `the ticked sets move with their values, comments and ticks, the rest, the comment and time stay`() =
        runTest {
            val b1 = log(bench, weightKg = 100.0, comment = "Belt", completed = true)
            val b2 = log(bench, weightKg = 105.0)
            val s1 = log(squat, weightKg = 140.0, comment = "Deep", completed = true)
            workouts.saveWorkoutComment(WorkoutComment(source, "Heavy day"))
            val time = WorkoutTime(source, TimePoint(Instant.parse("2026-11-30T17:00:00Z"), ZoneOffset.UTC), null)
            times.saveWorkoutTime(time, seen = null)

            val before = workouts.allSets.associateBy { it.id }
            val plan = move.plan(source, target, kept = setOf(b2.id))
            assertEquals(WorkoutMoveResult.Moved(plan), move(plan))

            assertEquals(listOf(b2.id), day(source).map { it.id })
            assertEquals("the kept set closes ranks", 1, day(source).single().order)
            val moved = day(target)
            assertEquals(listOf(b1.id, s1.id), moved.map { it.id })
            // Only the date, set order and exercise position changed: values, comments, ticks and marks are the same.
            assertEquals(
                listOf(
                    before.getValue(b1.id).copy(date = target, order = 1, exercisePosition = 0),
                    before.getValue(s1.id).copy(date = target, order = 1, exercisePosition = 1),
                ),
                moved,
            )
            assertEquals("Heavy day", workouts.observeWorkoutComment(source).first()?.text)
            assertNull(workouts.observeWorkoutComment(target).first())
            assertEquals(time, times.observeWorkoutTime(source).first())
            assertNull(times.observeWorkoutTime(target).first())
        }

    @Test
    fun `the records of both days are rebuilt, one leaves the source day, one beats a lower one on the target day`() =
        runTest {
            // The source day holds the 100 kg x 5 record and a 95 kg set; the later target day a lower 90 kg x 5.
            val stays = log(bench, weightKg = 95.0)
            val record = log(bench, weightKg = 100.0)
            val lower = log(bench, date = target, weightKg = 90.0)
            assertEquals(setOf(record.id), marked())

            move(move.plan(source, target, kept = setOf(stays.id)))

            // The record left the source day and arrived after the lower set on the target day, where it still holds
            // the trophy; the set left behind does not get it.
            assertEquals(listOf(lower.id, record.id), WorkoutOrder.sort(day(target)).map { it.id })
            assertEquals(listOf(stays.id), day(source).map { it.id })
            assertEquals(setOf(record.id), marked())
        }

    @Test
    fun `a record set moved after a tie on another day hands the trophy to the tie`() =
        runTest {
            val record = log(bench, weightKg = 100.0)
            log(bench, weightKg = 95.0)
            val tie = log(bench, date = target, weightKg = 100.0)
            assertEquals("the earlier of tied sets holds it", setOf(record.id), marked())

            move(move.plan(source, target.plusDays(1), kept = day(source).map { it.id }.toSet() - record.id))

            assertEquals(setOf(tie.id), marked())
        }

    @Test
    fun `a superset with one of its two exercises moved dissolves, and the moved one arrives alone`() =
        runTest {
            log(bench)
            log(squat)
            log(curl)
            supersets.createSuperset(source, listOf(bench.id, squat.id), SupersetSettings("Arms", RED))
            val benchSets = day(source).filter { it.exerciseId == bench.id }.map { it.id }

            val plan = move.plan(source, target, kept = day(source).map { it.id }.toSet() - benchSets.toSet())
            assertTrue(move(plan) is WorkoutMoveResult.Moved)

            assertTrue(supersets.observeSupersetsOn(source).first().isEmpty())
            assertTrue(supersets.observeSupersetsOn(target).first().isEmpty())
        }

    @Test
    fun `some sets of two members make a new superset with the same name on the target, the old one stays`() =
        runTest {
            log(bench)
            val bench2 = log(bench)
            log(squat)
            val squat2 = log(squat)
            supersets.createSuperset(source, listOf(bench.id, squat.id), SupersetSettings("Arms", RED))
            val old = supersets.observeSupersetsOn(source).first().single()

            val kept = day(source).map { it.id }.toSet() - setOf(bench2.id, squat2.id)
            assertTrue(move(move.plan(source, target, kept = kept)) is WorkoutMoveResult.Moved)

            assertEquals(listOf(old), supersets.observeSupersetsOn(source).first())
            val made = supersets.observeSupersetsOn(target).first().single()
            assertTrue(made.id != old.id)
            assertEquals(listOf("Arms", RED), listOf(made.name, made.color))
            assertEquals(listOf(bench.id, squat.id), made.exerciseIds)
        }

    @Test
    fun `a plan the day no longer matches moves nothing`() =
        runTest {
            val b1 = log(bench)
            log(bench)
            val plan = move.plan(source, target, kept = setOf(b1.id))
            log(squat)
            val before = workouts.allSets

            val result = move(plan)

            assertTrue(result is WorkoutMoveResult.Changed)
            assertEquals(
                "the new set counts as ticked",
                2,
                (result as WorkoutMoveResult.Changed).current.moved.setCount,
            )
            assertEquals(before, workouts.allSets)
        }

    private companion object {
        const val RED = 0xFFE53935.toInt()
    }
}
