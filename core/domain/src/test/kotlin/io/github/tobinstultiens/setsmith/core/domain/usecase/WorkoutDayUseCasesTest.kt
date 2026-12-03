package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Reordering sets, replacing and deleting exercises of one day's workout (LOG-07), on the fakes. */
class WorkoutDayUseCasesTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val otherDay = day.minusDays(2)
    private val bench = Exercise(id = 1, name = "Bench", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val incline = Exercise(id = 2, name = "Incline", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 3, name = "Run", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, incline, run))
    private val marks =
        FakeRecordMarkRepository(workouts) { id -> listOf(bench, incline, run).first { it.id == id }.type }
    private val rebuild = RebuildPersonalRecordsUseCase(marks)
    private val replace = ReplaceExerciseInWorkoutUseCase(workouts, exercises, rebuild)
    private val delete = DeleteExercisesFromWorkoutUseCase(workouts, rebuild)
    private val reorder = ReorderSetsUseCase(workouts, rebuild)

    /** Logs a set and rebuilds the marks of its exercise, as saving a set does. */
    private suspend fun log(
        exerciseId: Long,
        date: LocalDate = day,
        weightKg: Double = 80.0,
        reps: Int = 5,
        comment: String = "",
        completed: Boolean = false,
    ): WorkoutSet {
        val added =
            workouts.addSet(
                WorkoutSet(
                    exerciseId = exerciseId,
                    date = date,
                    weightKg = weightKg,
                    reps = reps,
                    distanceMetres = if (exerciseId == run.id) 5000.0 else 0.0,
                    comment = comment,
                    isCompleted = completed,
                ),
            )
        rebuild(exerciseId)
        return workouts.getSet(added.id)!!
    }

    private suspend fun daySets() = workouts.observeSetsOn(day).first()

    private fun marked(exerciseId: Long) =
        workouts.allSets
            .filter { it.exerciseId == exerciseId && it.isPersonalRecord }
            .map { it.id }
            .toSet()

    @Test
    fun `replace moves the day's sets with their values, comments, ticks and order into the old place`() =
        runTest {
            log(run.id)
            val first = log(bench.id, comment = "Felt easy")
            val second = log(bench.id, weightKg = 82.5, completed = true)
            log(run.id)
            val earlier = log(bench.id, date = otherDay, weightKg = 60.0)

            assertEquals(ReplaceExerciseResult.Replaced(2), replace(day, bench.id, incline.id))

            assertEquals(listOf(run.id, run.id, incline.id, incline.id), daySets().map { it.exerciseId })
            val moved = workouts.observeSetsOn(day, incline.id).first()
            assertEquals(listOf(first.id, second.id), moved.map { it.id })
            assertEquals(listOf("Felt easy", ""), moved.map { it.comment })
            assertEquals(listOf(false, true), moved.map { it.isCompleted })
            assertEquals(listOf(80.0, 82.5), moved.map { it.weightKg })
            assertEquals(listOf(1, 2), moved.map { it.order })
            assertEquals("other days are untouched", earlier.copy(isPersonalRecord = true), workouts.getSet(earlier.id))
        }

    @Test
    fun `replace hands a moved record to the old exercise's next best set and judges the moved sets anew`() =
        runTest {
            val oldBest = log(bench.id, date = otherDay, weightKg = 90.0)
            val record = log(bench.id, weightKg = 100.0)
            val inclineHistory = log(incline.id, date = otherDay, weightKg = 120.0)
            assertEquals(setOf(record.id), marked(bench.id))

            replace(day, bench.id, incline.id)

            assertEquals("the trophy goes back to the old best", setOf(oldBest.id), marked(bench.id))
            assertEquals("100 kg x 5 is no record next to 120 kg x 5", setOf(inclineHistory.id), marked(incline.id))
            assertEquals("both exercises are rebuilt", listOf(bench.id, incline.id), marks.rebuilt.takeLast(2))
        }

    @Test
    fun `replace into an exercise that already has sets that day appends them and keeps its place`() =
        runTest {
            val inclineFirst = log(incline.id)
            log(run.id)
            val benchSet = log(bench.id, weightKg = 70.0, comment = "Last one")

            replace(day, bench.id, incline.id)

            assertEquals(listOf(incline.id, run.id), daySets().map { it.exerciseId }.distinct())
            assertEquals(
                listOf(
                    inclineFirst,
                    benchSet.copy(exerciseId = incline.id, order = 2, exercisePosition = 0, isPersonalRecord = false),
                ),
                workouts.observeSetsOn(day, incline.id).first(),
            )
        }

    @Test
    fun `replace by another type, by itself or by a missing exercise changes nothing`() =
        runTest {
            log(bench.id)
            val before = workouts.allSets

            assertEquals(ReplaceExerciseResult.NotAllowed, replace(day, bench.id, run.id))
            assertEquals(ReplaceExerciseResult.NotAllowed, replace(day, bench.id, bench.id))
            assertEquals(ReplaceExerciseResult.NotFound, replace(day, bench.id, 99))
            assertEquals(ReplaceExerciseResult.NotFound, replace(day, 99, bench.id))
            assertEquals(before, workouts.allSets)
        }

    @Test
    fun `delete removes only that day's sets of the chosen exercises and keeps the workout comment`() =
        runTest {
            log(bench.id, comment = "Felt easy", weightKg = 100.0)
            log(bench.id)
            val kept = log(run.id)
            log(incline.id)
            val earlier = log(bench.id, date = otherDay, weightKg = 90.0)
            workouts.saveWorkoutComment(WorkoutComment(day, "Good session"))
            assertEquals(false, workouts.getSet(earlier.id)!!.isPersonalRecord)

            val removal = delete.removal(day, listOf(bench.id, incline.id))
            assertEquals(WorkoutExerciseRemoval(exerciseCount = 2, setCount = 3, commentCount = 1), removal)

            assertEquals(
                WorkoutExerciseDeletion.Deleted(removal),
                delete(day, listOf(bench.id, incline.id), removal),
            )
            assertEquals(listOf(kept), daySets())
            assertEquals("the record of another day takes the trophy back", setOf(earlier.id), marked(bench.id))
            assertEquals("Good session", workouts.observeWorkoutComment(day).first()?.text)
        }

    @Test
    fun `delete removes nothing and rebuilds nothing when the sets changed after they were counted`() =
        runTest {
            log(bench.id)
            val removal = delete.removal(day, listOf(bench.id))
            log(bench.id)
            val before = workouts.allSets
            val rebuilds = marks.rebuilt.size

            assertEquals(
                WorkoutExerciseDeletion.Changed(WorkoutExerciseRemoval(1, 2, 0)),
                delete(day, listOf(bench.id), removal),
            )
            assertEquals(before, workouts.allSets)
            assertEquals(rebuilds, marks.rebuilt.size)
        }

    @Test
    fun `reordering two tied sets hands the trophy to the one now first, with comments and ticks staying`() =
        runTest {
            val first = log(bench.id, weightKg = 100.0, comment = "First")
            val second = log(bench.id, weightKg = 100.0, completed = true)
            assertEquals(setOf(first.id), marked(bench.id))

            reorder(day, bench.id, listOf(second.id, first.id))

            val sets = workouts.observeSetsOn(day, bench.id).first()
            assertEquals(listOf(second.id, first.id), sets.map { it.id })
            assertEquals(listOf(1, 2), sets.map { it.order })
            assertEquals(listOf("", "First"), sets.map { it.comment })
            assertEquals(listOf(true, false), sets.map { it.isCompleted })
            assertEquals(setOf(second.id), marked(bench.id))
        }

    @Test
    fun `reordering the day's exercises changes no record mark`() =
        runTest {
            log(bench.id, weightKg = 100.0)
            log(incline.id, weightKg = 60.0)
            val before = workouts.allSets.associate { it.id to it.isPersonalRecord }

            workouts.reorderExercises(day, listOf(incline.id, bench.id))

            assertEquals(listOf(incline.id, bench.id), daySets().map { it.exerciseId })
            assertEquals(before, workouts.allSets.associate { it.id to it.isPersonalRecord })
        }
}
