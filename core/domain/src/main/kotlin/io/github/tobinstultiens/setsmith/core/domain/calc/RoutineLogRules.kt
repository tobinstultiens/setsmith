package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/**
 * What the "Log all" review of a routine day (RTN-03, [RoutineLogReview]) can save and what it saves;
 * `docs/calculations.md`, "Logging a routine day".
 *
 * - A ticked set that the training screen would refuse to save is missing a value ([isMissing]): exactly
 *   [SetValidation], with an empty field counted as zero, as the Track tab stores it. So a weight-and-reps set with
 *   reps and no weight is not missing (a bodyweight set: it is logged with weight 0), and one with neither is.
 * - Saving is possible once at least one set is ticked and no ticked set is missing a value ([canSave]); what is
 *   saved is [toLog].
 * - Before the review opens, a warning names how many of the routine day's exercises the date already has
 *   ([alreadyLogged]).
 */
object RoutineLogRules {
    /**
     * Whether a set with [values] of an exercise of [type] lacks a value the type needs: the training screen would
     * not save it ([SetValidation.validate] of the set as it is stored, see [stored]).
     */
    fun isMissing(
        values: PredefinedSetValues,
        type: ExerciseType,
    ): Boolean {
        val stored = stored(values, type)
        val set =
            WorkoutSet(
                exerciseId = 0,
                date = LocalDate.MIN,
                weightKg = stored.weightKg,
                reps = stored.reps,
                distanceMetres = stored.distanceMetres,
                durationSeconds = stored.durationSeconds,
            )
        return SetValidation.validate(type, set) != null
    }

    /**
     * The places (exercise index to set indexes) of the ticked sets of [review] that lack a value ([isMissing]), with
     * [typeOf] the type of each exercise. Exercises whose type is unknown (deleted meanwhile) are left out.
     */
    fun missing(
        review: List<LogReviewExercise>,
        typeOf: (Long) -> ExerciseType?,
    ): Map<Int, List<Int>> =
        review
            .mapIndexedNotNull { index, exercise ->
                val type = typeOf(exercise.exerciseId) ?: return@mapIndexedNotNull null
                val sets =
                    exercise.sets.indices.filter {
                        exercise.sets[it].isTicked &&
                            isMissing(exercise.sets[it].values, type)
                    }
                if (sets.isEmpty()) null else index to sets
            }.toMap()

    /** Whether [review] can be saved: a set is ticked and no ticked set lacks a value ([missing]). */
    fun canSave(
        review: List<LogReviewExercise>,
        typeOf: (Long) -> ExerciseType?,
    ): Boolean = RoutineLogReview.tickedCount(review) > 0 && missing(review, typeOf).isEmpty()

    /**
     * The sets "Log all" adds for [review]: every ticked set of an exercise whose type [typeOf] knows, in the review's
     * order, with its values as the Track tab stores them ([stored]). Comments, ticks and record marks are not part of
     * a logged set.
     */
    fun toLog(
        review: List<LogReviewExercise>,
        typeOf: (Long) -> ExerciseType?,
    ): List<RoutineLogSet> =
        review.flatMap { exercise ->
            val type = typeOf(exercise.exerciseId) ?: return@flatMap emptyList()
            exercise.sets.filter { it.isTicked }.map { RoutineLogSet(exercise.exerciseId, stored(it.values, type)) }
        }

    /** The routine exercises of [review] that get at least one set, each with its exercise. */
    fun loggedExercises(review: List<LogReviewExercise>): Map<Long, Long> =
        review.filter(RoutineLogReview::isTicked).associate { it.routineExerciseId to it.exerciseId }

    /**
     * [values] as a set of [type] is stored: an empty field is zero, as the Track tab stores it, an empty distance in
     * metres, and only the fields of [type] kept ([SetValues.forType]).
     */
    fun stored(
        values: PredefinedSetValues,
        type: ExerciseType,
    ): SetValues =
        SetValues(
            weightKg = values.weightKg ?: 0.0,
            reps = values.reps ?: 0,
            distanceMetres = values.distanceMetres ?: 0.0,
            distanceUnit = values.distanceUnit ?: DistanceUnit.METRES,
            durationSeconds = values.durationSeconds ?: 0,
        ).forType(type)

    /**
     * How many different exercises of a routine day with the exercises [routineExerciseIds] (exercise ids, in any
     * order, repeats allowed) already have a set on a day whose sets are [daySets]: the number the warning before the
     * review names. Zero means no warning.
     */
    fun alreadyLogged(
        routineExerciseIds: Collection<Long>,
        daySets: List<WorkoutSet>,
    ): Int {
        val logged = daySets.mapTo(mutableSetOf()) { it.exerciseId }
        return routineExerciseIds.distinct().count { it in logged }
    }
}
