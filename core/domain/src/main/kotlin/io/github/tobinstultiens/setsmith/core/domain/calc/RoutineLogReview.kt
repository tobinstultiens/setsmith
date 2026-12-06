package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewSet
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.ResolvedRoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan

/**
 * The rules of the review "Log all" opens on a routine day (RTN-03); `docs/calculations.md`, "Logging a routine day".
 *
 * - The review starts with the day's exercises in their order, each with its resolved sets
 *   (`ResolveRoutineDayUseCase`), every set ticked ([start]).
 * - A set can be unticked on its own; unticking an exercise unticks all its sets and ticking it ticks them all
 *   ([withExerciseTicked]). An exercise counts as ticked while any of its sets is.
 * - What can be saved and what is saved: [RoutineLogRules].
 */
object RoutineLogReview {
    /**
     * The review of the [resolved] routine day: every exercise in order with its sets, all ticked, each with what its
     * predefined set plans (EFF-04), so the plan is taken once with the values.
     */
    fun start(resolved: List<ResolvedRoutineExercise>): List<LogReviewExercise> =
        resolved.map { entry ->
            LogReviewExercise(
                routineExerciseId = entry.routineExercise.id,
                exerciseId = entry.exercise.id,
                sets =
                    entry.sets.mapIndexed { index, values ->
                        LogReviewSet(
                            values = values,
                            plan = entry.plans.getOrNull(index) ?: SetPlan.None,
                            drops = entry.drops.getOrNull(index) ?: PlannedDrops.None,
                        )
                    },
            )
        }

    /** Whether [exercise] is ticked: any of its sets is. */
    fun isTicked(exercise: LogReviewExercise): Boolean = exercise.sets.any { it.isTicked }

    /** [review] with every set of the exercise at [exerciseIndex] ticked or unticked. */
    fun withExerciseTicked(
        review: List<LogReviewExercise>,
        exerciseIndex: Int,
        ticked: Boolean,
    ): List<LogReviewExercise> =
        review.mapIndexed { index, exercise ->
            if (index ==
                exerciseIndex
            ) {
                exercise.copy(sets = exercise.sets.map { it.copy(isTicked = ticked) })
            } else {
                exercise
            }
        }

    /** [review] with the set at [setIndex] of the exercise at [exerciseIndex] ticked or unticked. */
    fun withSetTicked(
        review: List<LogReviewExercise>,
        exerciseIndex: Int,
        setIndex: Int,
        ticked: Boolean,
    ): List<LogReviewExercise> = withSet(review, exerciseIndex, setIndex) { it.copy(isTicked = ticked) }

    /**
     * [review] with the values of the set at [setIndex] of the exercise at [exerciseIndex] replaced by [values], only
     * the fields of [type] kept ([PredefinedSetRules.forType]). The set's tick stays.
     */
    fun withSetValues(
        review: List<LogReviewExercise>,
        exerciseIndex: Int,
        setIndex: Int,
        values: PredefinedSetValues,
        type: ExerciseType,
    ): List<LogReviewExercise> =
        withSet(review, exerciseIndex, setIndex) { it.copy(values = PredefinedSetRules.forType(values, type)) }

    /** How many sets of [review] are ticked. */
    fun tickedCount(review: List<LogReviewExercise>): Int =
        review.sumOf { exercise -> exercise.sets.count { it.isTicked } }

    private fun withSet(
        review: List<LogReviewExercise>,
        exerciseIndex: Int,
        setIndex: Int,
        change: (LogReviewSet) -> LogReviewSet,
    ): List<LogReviewExercise> =
        review.mapIndexed { index, exercise ->
            if (index != exerciseIndex) {
                exercise
            } else {
                exercise.copy(sets = exercise.sets.mapIndexed { i, set -> if (i == setIndex) change(set) else set })
            }
        }
}
