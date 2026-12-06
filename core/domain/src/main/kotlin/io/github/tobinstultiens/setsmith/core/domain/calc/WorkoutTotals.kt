package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * The totals of one exercise's sets on one day. A total is null when the exercise type does not record it, so the
 * screen shows exactly what applies (see `docs/calculations.md`, "History totals").
 *
 * @property setCount the number of sets, a set with its drops counting once ([SetCounting]); planned sets count
 *   nowhere, drops count in every total and never in the best estimated 1RM.
 * @property volumeKg the sum of weight times reps in kilograms; only for types with weight and reps.
 * @property bestOneRepMaxKg the best estimated 1RM of the sets ([OneRepMax]); only for types with weight and reps,
 *   and null when no set has both a weight and reps.
 * @property weightKg the sum of the weights in kilograms; only for types with weight but no reps.
 * @property reps the sum of the reps; for types with reps.
 * @property distanceMetres the sum of the distances in metres; for types with distance.
 * @property distanceUnit the unit to show [distanceMetres] in: the unit of the most recent set of the workout.
 * @property durationSeconds the sum of the durations; for types with time.
 */
data class WorkoutTotals(
    val setCount: Int,
    val volumeKg: Double? = null,
    val bestOneRepMaxKg: Double? = null,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val distanceMetres: Double? = null,
    val distanceUnit: DistanceUnit? = null,
    val durationSeconds: Long? = null,
) {
    /**
     * The one figure besides the set count that a one-line summary of the day shows: the volume of a weight-and-reps
     * exercise, else the distance, else the duration, else the weight, else the reps. Always one the type records.
     */
    val headline: TotalsFigure
        get() =
            when {
                volumeKg != null -> TotalsFigure.VOLUME
                distanceMetres != null -> TotalsFigure.DISTANCE
                durationSeconds != null -> TotalsFigure.DURATION
                weightKg != null -> TotalsFigure.WEIGHT
                else -> TotalsFigure.REPS
            }

    companion object {
        /** The totals of [sets] (one exercise, one day) for an exercise of [type]. */
        fun of(
            type: ExerciseType,
            sets: List<WorkoutSet>,
        ): WorkoutTotals {
            val counted = SetCounting.totals(sets)
            val mostRecent = counted.maxWithOrNull(compareBy({ it.order }, { it.id }))
            return WorkoutTotals(
                setCount = SetCounting.count(sets),
                volumeKg =
                    if (type.hasWeight && type.hasReps) {
                        counted.sumOf { it.weightKg * it.reps }.roundedTo(UnitConverter.STORED_DECIMALS)
                    } else {
                        null
                    },
                bestOneRepMaxKg =
                    if (type.hasWeight && type.hasReps) {
                        SetCounting.bests(sets).mapNotNull { OneRepMax.estimate(it.weightKg, it.reps) }.maxOrNull()
                    } else {
                        null
                    },
                weightKg =
                    if (type.hasWeight && !type.hasReps) {
                        counted.sumOf { it.weightKg }.roundedTo(UnitConverter.STORED_DECIMALS)
                    } else {
                        null
                    },
                reps = if (type.hasReps) counted.sumOf { it.reps } else null,
                distanceMetres =
                    if (type.hasDistance) {
                        counted.sumOf { it.distanceMetres }.roundedTo(UnitConverter.STORED_DECIMALS)
                    } else {
                        null
                    },
                distanceUnit = if (type.hasDistance) mostRecent?.distanceUnit else null,
                durationSeconds = if (type.hasTime) counted.sumOf { it.durationSeconds } else null,
            )
        }
    }
}

/** A total of [WorkoutTotals], named for choosing which one to show. */
enum class TotalsFigure { VOLUME, DISTANCE, DURATION, WEIGHT, REPS }
