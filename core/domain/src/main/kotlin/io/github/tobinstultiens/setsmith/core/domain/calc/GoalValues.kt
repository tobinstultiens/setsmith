package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/** What a goal's current value comes from, so the goal list can show it. */
sealed interface GoalSource {
    /** The one set behind a set-based goal type ([GoalType.isPerWorkout] false). */
    data class OneSet(
        val set: WorkoutSet,
    ) : GoalSource

    /** The day behind a workout-based goal type: [sets] are the exercise's sets of [date], in set order. */
    data class OneDay(
        val date: LocalDate,
        val sets: List<WorkoutSet>,
    ) : GoalSource
}

/** A goal's current value, in the stored unit of its measure (kilograms, reps, metres, seconds), and its [source]. */
data class GoalCurrent(
    val value: Double,
    val source: GoalSource,
)

/**
 * The current value of a goal (PRG-07): the best value of its type over the exercise's sets dated inside the goal's
 * window, both ends included (an open end is open). Documented in `docs/calculations.md`, "Exercise goals".
 *
 * - Estimated 1RM: the best estimate exactly as the Records tab finds it ([PersonalRecords.estimatedRecords]: the
 *   same formula, only sets with a weight and at most the rep cap's reps, ties at 4 decimals to the earliest set).
 * - Max weight: the heaviest weight of one set; when the type records reps, only sets with at least one rep count
 *   (a weight-and-reps set without reps lifted nothing yet). Max set volume: the largest weight times reps of one set.
 * - Workout volume, workout reps, max workout distance, max workout time: the largest total of one day.
 *
 * A value must be above zero to count, as in the records and the statistics. Equal values (compared at the stored 4
 * decimals) go to the earliest set (date, position, id) or the earliest day. With nothing that counts there is no
 * current value (null).
 */
object GoalValues {
    /**
     * The current value of [goal] for an exercise of [exerciseType], from [sets] (of any exercise and date, in any
     * order); [repCap] is the setting "Most reps for the estimated 1RM". Null when no set in the window counts, or when
     * the goal's type does not apply to [exerciseType].
     */
    fun current(
        goal: Goal,
        exerciseType: ExerciseType,
        sets: List<WorkoutSet>,
        repCap: Int,
    ): GoalCurrent? {
        if (!goal.type.appliesTo(exerciseType)) return null
        // Planned sets count nowhere; drops count in the day totals and never in a best set (SetCounting).
        val inWindow = SetCounting.totals(sets).filter { it.exerciseId == goal.exerciseId && it.date in goal.window }
        return when (goal.type) {
            GoalType.ESTIMATED_ONE_REP_MAX -> {
                PersonalRecords
                    .estimatedRecords(inWindow, repCap)
                    ?.let { GoalCurrent(it.oneRepMaxKg, GoalSource.OneSet(it.source)) }
            }

            GoalType.MAX_WEIGHT -> {
                bestSet(inWindow) { if (!exerciseType.hasReps || it.reps >= 1) it.weightKg else 0.0 }
            }

            GoalType.MAX_SET_VOLUME -> {
                bestSet(inWindow) { (it.weightKg * it.reps).stored() }
            }

            GoalType.WORKOUT_VOLUME -> {
                bestDay(inWindow) { day -> day.sumOf { it.weightKg * it.reps }.stored() }
            }

            GoalType.WORKOUT_REPS -> {
                bestDay(inWindow) { day -> day.sumOf { it.reps }.toDouble() }
            }

            GoalType.MAX_WORKOUT_DISTANCE -> {
                bestDay(inWindow) { day -> day.sumOf { it.distanceMetres }.stored() }
            }

            GoalType.MAX_WORKOUT_TIME -> {
                bestDay(inWindow) { day -> day.sumOf { it.durationSeconds }.toDouble() }
            }
        }
    }

    /** The set with the highest [measure] above zero, the earliest of equal ones. */
    private fun bestSet(
        sets: List<WorkoutSet>,
        measure: (WorkoutSet) -> Double,
    ): GoalCurrent? =
        SetCounting
            .bests(sets)
            .map { it to measure(it) }
            .filter { it.second > 0.0 }
            .sortedWith(
                compareByDescending<Pair<WorkoutSet, Double>> { it.second.stored() }
                    .thenBy(PersonalRecords.earliestFirst) { it.first },
            ).firstOrNull()
            ?.let { (set, value) -> GoalCurrent(value, GoalSource.OneSet(set)) }

    /** The day whose sets give the highest [total] above zero, the earliest of equal ones. */
    private fun bestDay(
        sets: List<WorkoutSet>,
        total: (List<WorkoutSet>) -> Double,
    ): GoalCurrent? =
        sets
            .groupBy { it.date }
            .map { (date, day) -> GoalSource.OneDay(date, day.sortedWith(PersonalRecords.earliestFirst)) }
            .map { it to total(it.sets) }
            .filter { it.second > 0.0 }
            .sortedWith(
                compareByDescending<Pair<GoalSource.OneDay, Double>> { it.second.stored() }
                    .thenBy { it.first.date },
            ).firstOrNull()
            ?.let { (day, value) -> GoalCurrent(value, day) }

    private fun Double.stored(): Double = roundedTo(UnitConverter.STORED_DECIMALS)
}
