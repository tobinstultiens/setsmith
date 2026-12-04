package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.ResolvedRoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The rules of the "Log all" review (RTN-03): ticks, missing values and what is saved. */
class RoutineLogReviewTest {
    private val bench = FixtureDataset.benchPress
    private val run = FixtureDataset.run
    private val plank = FixtureDataset.plank
    private val types = FixtureDataset.exercises.associate { it.id to it.type }

    private fun resolved(
        id: Long,
        exercise: Exercise,
        vararg sets: PredefinedSetValues,
    ) = ResolvedRoutineExercise(RoutineExercise(id, 1, exercise.id, id.toInt()), exercise, sets.toList())

    private val review =
        RoutineLogReview.start(
            listOf(
                resolved(10, bench, PredefinedSetValues(90.0, 4), PredefinedSetValues(reps = 12)),
                resolved(11, run),
                resolved(12, plank, PredefinedSetValues(durationSeconds = 60), PredefinedSetValues.Blank),
            ),
        )

    @Test
    fun `the review starts with every exercise in order and every set ticked, an exercise without sets empty`() {
        assertEquals(listOf(10L, 11L, 12L), review.map { it.routineExerciseId })
        assertEquals(listOf(bench.id, run.id, plank.id), review.map { it.exerciseId })
        assertEquals(listOf(2, 0, 2), review.map { it.sets.size })
        assertTrue(review.flatMap { it.sets }.all { it.isTicked })
        assertEquals(4, RoutineLogReview.tickedCount(review))
        // An exercise without sets is never ticked and adds nothing.
        assertFalse(RoutineLogReview.isTicked(review[1]))
    }

    @Test
    fun `unticking an exercise unticks its sets, ticking it ticks them all, and a single set can be unticked`() {
        val untickedBench = RoutineLogReview.withExerciseTicked(review, 0, ticked = false)
        assertEquals(listOf(false, false), untickedBench[0].sets.map { it.isTicked })
        assertFalse(RoutineLogReview.isTicked(untickedBench[0]))
        assertEquals(review.drop(1), untickedBench.drop(1))

        val oneBack = RoutineLogReview.withSetTicked(untickedBench, 0, 1, ticked = true)
        assertEquals(listOf(false, true), oneBack[0].sets.map { it.isTicked })
        assertTrue(RoutineLogReview.isTicked(oneBack[0]))

        val allBack = RoutineLogReview.withExerciseTicked(oneBack, 0, ticked = true)
        assertEquals(review, allBack)
    }

    @Test
    fun `a ticked set is missing a value exactly when the training screen would refuse it`() {
        val weightAndReps = ExerciseType.WEIGHT_AND_REPS
        // Reps without a weight is a bodyweight set: the Track tab saves it with weight 0.
        assertFalse(RoutineLogRules.isMissing(PredefinedSetValues(reps = 12), weightAndReps))
        assertFalse(RoutineLogRules.isMissing(PredefinedSetValues(weightKg = 0.0, reps = 12), weightAndReps))
        // A weight without reps is saved too (SetValidation needs one value above zero).
        assertFalse(RoutineLogRules.isMissing(PredefinedSetValues(weightKg = 60.0), weightAndReps))
        assertTrue(RoutineLogRules.isMissing(PredefinedSetValues.Blank, weightAndReps))
        assertTrue(RoutineLogRules.isMissing(PredefinedSetValues(weightKg = 0.0, reps = 0), weightAndReps))
        // Values the type does not record do not count.
        assertTrue(RoutineLogRules.isMissing(PredefinedSetValues(weightKg = 50.0), ExerciseType.TIME))
        assertFalse(RoutineLogRules.isMissing(PredefinedSetValues(durationSeconds = 1), ExerciseType.TIME))
        // Every type agrees with SetValidation on the stored set.
        for (type in ExerciseType.entries) {
            for (values in listOf(
                PredefinedSetValues.Blank,
                PredefinedSetValues(1.0, 1, 1.0, DistanceUnit.METRES, 1),
            )) {
                val stored = RoutineLogRules.stored(values, type)
                val set =
                    WorkoutSet(
                        exerciseId = 1,
                        date = LocalDate.MIN,
                        weightKg = stored.weightKg,
                        reps = stored.reps,
                        distanceMetres = stored.distanceMetres,
                        durationSeconds = stored.durationSeconds,
                    )
                assertEquals(
                    "$type $values",
                    SetValidation.validate(type, set) != null,
                    RoutineLogRules.isMissing(values, type),
                )
            }
        }
    }

    @Test
    fun `missing values block saving until the set is filled in or unticked`() {
        // The plank's second set is blank.
        assertEquals(mapOf(2 to listOf(1)), RoutineLogRules.missing(review, types::get))
        assertFalse(RoutineLogRules.canSave(review, types::get))

        val filled =
            RoutineLogReview.withSetValues(
                review,
                2,
                1,
                PredefinedSetValues(weightKg = 20.0, durationSeconds = 45),
                plank.type,
            )
        // Only the fields of the type are kept.
        assertEquals(PredefinedSetValues(durationSeconds = 45), filled[2].sets[1].values)
        assertTrue(filled[2].sets[1].isTicked)
        assertEquals(emptyMap<Int, List<Int>>(), RoutineLogRules.missing(filled, types::get))
        assertTrue(RoutineLogRules.canSave(filled, types::get))

        val unticked = RoutineLogReview.withSetTicked(review, 2, 1, ticked = false)
        assertTrue(RoutineLogRules.canSave(unticked, types::get))

        // Nothing ticked: nothing to save.
        val nothing =
            review.indices.fold(
                review,
            ) { all, index -> RoutineLogReview.withExerciseTicked(all, index, false) }
        assertFalse(RoutineLogRules.canSave(nothing, types::get))
    }

    @Test
    fun `what is saved is every ticked set in order with empty fields as zero, of exercises that still exist`() {
        val partly = RoutineLogReview.withSetTicked(review, 2, 1, ticked = false)

        assertEquals(
            listOf(
                RoutineLogSet(bench.id, SetValues(weightKg = 90.0, reps = 4)),
                // The bodyweight set: no weight is weight 0.
                RoutineLogSet(bench.id, SetValues(weightKg = 0.0, reps = 12)),
                RoutineLogSet(plank.id, SetValues(durationSeconds = 60)),
            ),
            RoutineLogRules.toLog(partly, types::get),
        )
        assertEquals(mapOf(10L to bench.id, 12L to plank.id), RoutineLogRules.loggedExercises(partly))
        // A deleted exercise is left out.
        assertEquals(
            listOf(RoutineLogSet(plank.id, SetValues(durationSeconds = 60))),
            RoutineLogRules.toLog(partly) { id -> types[id].takeIf { id != bench.id } },
        )
    }

    @Test
    fun `a distance is logged with its unit and only the fields of the exercise's type`() {
        val values =
            PredefinedSetValues(weightKg = 5.0, distanceMetres = 5000.0, distanceUnit = DistanceUnit.KILOMETRES)
        val logged =
            RoutineLogRules.toLog(
                listOf(LogReviewExercise(1, run.id, listOf(LogReviewSet(values.copy(durationSeconds = 1500))))),
                types::get,
            )
        assertEquals(
            listOf(
                RoutineLogSet(
                    run.id,
                    SetValues(distanceMetres = 5000.0, distanceUnit = DistanceUnit.KILOMETRES, durationSeconds = 1500),
                ),
            ),
            logged,
        )
    }

    @Test
    fun `the warning counts the routine day's different exercises that already have sets on the fixture day`() {
        // 31 August 2026 holds the bench press, the run, the farmer walk and the jumping jacks.
        val day = FixtureDataset.sets.filter { it.date == LocalDate.of(2026, 8, 31) }
        val squat = FixtureDataset.squat.id
        assertEquals(0, RoutineLogRules.alreadyLogged(listOf(squat, plank.id), day))
        // The bench press twice in the routine day is one exercise.
        assertEquals(2, RoutineLogRules.alreadyLogged(listOf(bench.id, squat, bench.id, run.id), day))
        assertEquals(0, RoutineLogRules.alreadyLogged(listOf(bench.id), emptyList()))
    }
}
