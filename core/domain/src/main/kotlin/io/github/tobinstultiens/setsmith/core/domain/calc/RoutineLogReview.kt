package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.ResolvedRoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/**
 * The rules of the review "Log all" opens on a routine day (RTN-03); `docs/calculations.md`, "Logging a routine day".
 *
 * - The review starts with the day's exercises in their order, each with its resolved sets
 *   (`ResolveRoutineDayUseCase`), every set ticked ([start]).
 * - A set can be unticked on its own; unticking an exercise unticks all its sets and ticking it ticks them all
 *   ([withExerciseTicked]). An exercise counts as ticked while any of its sets is.
 * - A ticked set that the training screen would refuse to save is missing a value ([isMissing]): exactly
 *   [SetValidation], with an empty field counted as zero, as the Track tab stores it. So a weight-and-reps set with
 *   reps and no weight is not missing (a bodyweight set: it is logged with weight 0), and one with neither is.
 * - Saving is possible once at least one set is ticked and no ticked set is missing a value ([canSave]); what is
 *   saved is [toLog].
 */
object RoutineLogReview {
    /** The review of the [resolved] routine day: every exercise in order with its sets, all ticked. */
    fun start(resolved: List<ResolvedRoutineExercise>): List<LogReviewExercise> =
        resolved.map { entry ->
            LogReviewExercise(
                routineExerciseId = entry.routineExercise.id,
                exerciseId = entry.exercise.id,
                sets = entry.sets.map { LogReviewSet(it) },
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
            if (index == exerciseIndex) exercise.copy(sets = exercise.sets.map { it.copy(isTicked = ticked) }) else exercise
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
                val sets = exercise.sets.indices.filter { exercise.sets[it].isTicked && isMissing(exercise.sets[it].values, type) }
                if (sets.isEmpty()) null else index to sets
            }.toMap()

    /** How many sets of [review] are ticked. */
    fun tickedCount(review: List<LogReviewExercise>): Int = review.sumOf { exercise -> exercise.sets.count { it.isTicked } }

    /** Whether [review] can be saved: a set is ticked and no ticked set lacks a value ([missing]). */
    fun canSave(
        review: List<LogReviewExercise>,
        typeOf: (Long) -> ExerciseType?,
    ): Boolean = tickedCount(review) > 0 && missing(review, typeOf).isEmpty()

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
        review.filter(::isTicked).associate { it.routineExerciseId to it.exerciseId }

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
