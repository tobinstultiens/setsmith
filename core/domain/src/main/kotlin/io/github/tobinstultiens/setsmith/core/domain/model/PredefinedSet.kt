package io.github.tobinstultiens.setsmith.core.domain.model

import io.github.tobinstultiens.setsmith.core.domain.calc.PlanError

/**
 * The values of a predefined set of a routine exercise (RTN-02), in canonical units: kilograms, metres and seconds.
 * Each field is either a fixed value or null, which means blank: "use what I did last time" (resolved by
 * `PredefinedSetRules.resolve` when the day is logged). Only the fields of the exercise's type are ever set; a set
 * with every field blank is allowed and takes everything from the last workout.
 *
 * @property distanceUnit the unit the fixed distance was entered in, to show it again as typed; null exactly when
 *   [distanceMetres] is null.
 */
data class PredefinedSetValues(
    val weightKg: Double? = null,
    val reps: Int? = null,
    val distanceMetres: Double? = null,
    val distanceUnit: DistanceUnit? = null,
    val durationSeconds: Long? = null,
) {
    /** Whether every field is blank. */
    val isBlank: Boolean
        get() = weightKg == null && reps == null && distanceMetres == null && durationSeconds == null

    companion object {
        /** A set with every field blank. */
        val Blank = PredefinedSetValues()
    }
}

/**
 * One predefined set of a routine exercise (RTN-02).
 *
 * @property routineExerciseId the routine exercise it belongs to; deleting that row deletes its sets.
 * @property position place among the sets of the routine exercise; they are listed by position, then id, and
 *   numbered from 1 in that order.
 * @property plan what is planned besides the values (EFF-01): the most reps of a rep range, a target effort and the
 *   drops that follow the set. Written on its own (`PredefinedSetRepository.updatePredefinedSetPlan`), so changing the
 *   values never touches it, except that a range whose fewest reps are gone or reach its most reps ends
 *   (`PredefinedPlanRules.afterValues`).
 */
data class PredefinedSet(
    val id: Long = 0,
    val routineExerciseId: Long,
    val position: Int = 0,
    val values: PredefinedSetValues = PredefinedSetValues.Blank,
    val plan: PredefinedSetPlan = PredefinedSetPlan.None,
)

/** An exercise to add to a routine day together with its predefined sets, in order ("Add from workout"). */
data class PlannedExercise(
    val exerciseId: Long,
    val sets: List<PredefinedSetValues>,
)

/**
 * A routine exercise as it would be logged on a day (RTN-02, used by "Log all" of RTN-03): the [routineExercise], its
 * [exercise], and its predefined sets in order with every blank field resolved from the last workout where
 * possible ([sets]; a field that is still null has no value to log). EFF-04: [plans] and [drops] are what each set
 * plans (same index as [sets]): its rep range and target effort as a logged set keeps them, and its planned drops.
 */
data class ResolvedRoutineExercise(
    val routineExercise: RoutineExercise,
    val exercise: Exercise,
    val sets: List<PredefinedSetValues>,
    val plans: List<SetPlan> = emptyList(),
    val drops: List<PlannedDrops> = emptyList(),
)

/** The outcome of writing a predefined set's plan (EFF-01, `PredefinedSetRepository.updatePredefinedSetPlan`). */
sealed interface PlanWriteResult {
    /** The plan is stored, as [plan] (normalised for the set's values and the exercise's type). */
    data class Saved(
        val plan: PredefinedSetPlan,
    ) : PlanWriteResult

    /** There is no such set; nothing was written. */
    data object NotFound : PlanWriteResult

    /** The plan does not go with the set's values ([PlanError]); nothing was written. */
    data class Refused(
        val error: PlanError,
    ) : PlanWriteResult
}
