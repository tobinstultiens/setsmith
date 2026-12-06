package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.LocalDate

/**
 * One set of the "Log all" review of a routine day (RTN-03): its [values], each field a value or null (no value), and
 * whether it is logged ([isTicked]). EFF-04 adds what its predefined set plans, taken when the review opened and
 * logged with the set: [plan] (rep range and target effort, `PredefinedPlanRules.planOf`) and [drops] (each becomes a
 * planned drop under it). Changing the set's values in the review leaves both alone.
 */
data class LogReviewSet(
    val values: PredefinedSetValues,
    val isTicked: Boolean = true,
    val plan: SetPlan = SetPlan.None,
    val drops: PlannedDrops = PlannedDrops.None,
)

/**
 * One exercise of the "Log all" review (RTN-03): the routine exercise [routineExerciseId] of the exercise
 * [exerciseId], with its [sets] in order. An exercise without predefined sets has none and adds nothing.
 */
data class LogReviewExercise(
    val routineExerciseId: Long,
    val exerciseId: Long,
    val sets: List<LogReviewSet>,
)

/**
 * One set to add to a day by "Log all" (RTN-03): of the exercise [exerciseId], with [values] as they are stored.
 *
 * EFF-01 adds: [plan], what the routine planned for the set (copied, so later routine changes leave it alone);
 * [isPlanned], whether it is written as a planned set rather than a done one (only `LogPlannedRoutineDayUseCase` sets
 * it); and for a planned drop, [parentIndex] (the place in the request's sets of the set it follows, which comes before
 * it) and [dropPercent] (the percentage its weight was worked out with).
 */
data class RoutineLogSet(
    val exerciseId: Long,
    val values: SetValues,
    val plan: SetPlan = SetPlan.None,
    val isPlanned: Boolean = false,
    val parentIndex: Int? = null,
    val dropPercent: Int? = null,
)

/**
 * What "Log all" stores (RTN-03): the [sets] to add to [date], in the routine day's order, and the [supersets] to
 * recreate there (their `exerciseIds` the exercises of the members that get sets), as a copy recreates them
 * (`SupersetTransfer.carried`).
 */
data class RoutineLogRequest(
    val date: LocalDate,
    val sets: List<RoutineLogSet>,
    val supersets: List<Superset> = emptyList(),
)

/** The outcome of "Log all". */
sealed interface RoutineLogResult {
    /** The [sets] were added (with their ids, in the order they were added). */
    data class Logged(
        val sets: List<WorkoutSet>,
    ) : RoutineLogResult

    /** Nothing was written: no set is ticked, or the exercises of every ticked set are gone. */
    data object NothingToLog : RoutineLogResult

    /** Nothing was written: a ticked set still lacks a value its exercise needs (`RoutineLogRules.isMissing`). */
    data object MissingValues : RoutineLogResult
}
