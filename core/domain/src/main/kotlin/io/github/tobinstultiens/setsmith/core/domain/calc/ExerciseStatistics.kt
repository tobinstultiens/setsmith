package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * A "max" or "best" value of the statistics and the set it comes from, so the screen can show that set. [value]
 * is in the stored unit of what it measures: kilograms (weight, set volume, 1RM), reps, metres, seconds,
 * speed per hour in [ExerciseStatistics.paceUnit], or pace seconds per [ExerciseStatistics.paceUnit].
 */
data class StatisticBest(
    val value: Double,
    val set: WorkoutSet,
)

/**
 * The statistics of one exercise over one period (PRG-04). A field is null when the exercise type does not record
 * it (see the table in `docs/calculations.md`); a maximum is also null when no set has a value above zero for it.
 *
 * @property workouts the number of days with at least one set.
 * @property sets the number of sets.
 * @property reps the sum of the reps; for types with reps.
 * @property volumeKg the sum of weight times reps in kilograms; for weight and reps only.
 * @property weightKg the sum of the weights in kilograms; for types with weight but no reps.
 * @property distanceMetres the sum of the distances; for types with a distance. Shown in [distanceUnit], the unit
 *   of the most recent set of the period.
 * @property durationSeconds the sum of the durations; for types with time.
 * @property paceUnit the length [maxSpeed] and [bestPace] are measured in; for distance and time only.
 */
data class ExerciseStatistics(
    val workouts: Int,
    val sets: Int,
    val reps: Int? = null,
    val volumeKg: Double? = null,
    val weightKg: Double? = null,
    val distanceMetres: Double? = null,
    val distanceUnit: DistanceUnit? = null,
    val durationSeconds: Long? = null,
    val maxWeight: StatisticBest? = null,
    val maxReps: StatisticBest? = null,
    val maxSetVolume: StatisticBest? = null,
    val bestOneRepMax: StatisticBest? = null,
    val maxDistance: StatisticBest? = null,
    val maxTime: StatisticBest? = null,
    val maxSpeed: StatisticBest? = null,
    val bestPace: StatisticBest? = null,
    val paceUnit: PaceUnit? = null,
) {
    companion object {
        /**
         * The statistics of the sets of one exercise of [type] that are dated inside [period]; null when there
         * are none (the screen shows an empty state, not zeros). [sets] may be of any dates and in any order.
         * [system] is the app's unit system, which decides the unit of speed and pace for sets entered in m or
         * ft ([SetDetails.paceUnitFor]).
         */
        fun of(
            type: ExerciseType,
            sets: List<WorkoutSet>,
            period: DateSpan,
            system: UnitSystem,
        ): ExerciseStatistics? {
            val inPeriod = period.filter(SetCounting.totals(sets))
            if (inPeriod.isEmpty()) return null
            val mostRecent = inPeriod.maxWith(PersonalRecords.earliestFirst)
            val base =
                ExerciseStatistics(
                    workouts = inPeriod.map { it.date }.distinct().size,
                    sets = SetCounting.count(inPeriod),
                    reps = if (type.hasReps) inPeriod.sumOf { it.reps } else null,
                    volumeKg =
                        if (type.hasWeight &&
                            type.hasReps
                        ) {
                            inPeriod.sumOf { it.weightKg * it.reps }.stored()
                        } else {
                            null
                        },
                    weightKg =
                        if (type.hasWeight && !type.hasReps) {
                            inPeriod
                                .sumOf {
                                    it.weightKg
                                }.stored()
                        } else {
                            null
                        },
                    distanceMetres = if (type.hasDistance) inPeriod.sumOf { it.distanceMetres }.stored() else null,
                    distanceUnit = if (type.hasDistance) mostRecent.distanceUnit else null,
                    durationSeconds = if (type.hasTime) inPeriod.sumOf { it.durationSeconds } else null,
                )
            return base.withBests(type, inPeriod, SetDetails.paceUnitFor(mostRecent.distanceUnit, system))
        }

        private fun ExerciseStatistics.withBests(
            type: ExerciseType,
            sets: List<WorkoutSet>,
            paceUnit: PaceUnit,
        ): ExerciseStatistics {
            val weightAndReps = type.hasWeight && type.hasReps
            val speeds =
                if (type == ExerciseType.DISTANCE_AND_TIME) {
                    sets.associateWith { SetDetails.speedAndPaceIn(it, paceUnit) }
                } else {
                    emptyMap()
                }
            return copy(
                maxWeight = if (type.hasWeight) best(sets) { it.weightKg } else null,
                maxReps = if (type.hasReps) best(sets) { it.reps.toDouble() } else null,
                maxSetVolume = if (weightAndReps) best(sets) { volume(it) } else null,
                bestOneRepMax = if (weightAndReps) best(sets) { OneRepMax.estimate(it.weightKg, it.reps) } else null,
                maxDistance = if (type.hasDistance) best(sets) { it.distanceMetres } else null,
                maxTime = if (type.hasTime) best(sets) { it.durationSeconds.toDouble() } else null,
                maxSpeed = best(sets) { speeds[it]?.speed },
                bestPace = best(sets, lowest = true) { speeds[it]?.paceSeconds?.toDouble() },
                paceUnit = if (type == ExerciseType.DISTANCE_AND_TIME) paceUnit else null,
            )
        }

        /** Weight times reps of one set, rounded like the history's volume. */
        private fun volume(set: WorkoutSet): Double = (set.weightKg * set.reps).roundedTo(UnitConverter.STORED_DECIMALS)

        private fun Double.stored(): Double = roundedTo(UnitConverter.STORED_DECIMALS)

        /**
         * The set with the highest [measure] (the lowest with [lowest], for a pace), the earliest of tied ones;
         * values are compared at the stored 4 decimals, like the records. Sets whose measure is null or not above
         * zero do not take part, so the result is null when no set has a value.
         */
        private fun best(
            sets: List<WorkoutSet>,
            lowest: Boolean = false,
            measure: (WorkoutSet) -> Double?,
        ): StatisticBest? {
            val candidates =
                SetCounting.bests(sets).mapNotNull { set ->
                    measure(set)?.takeIf { it > 0.0 }?.let { StatisticBest(it, set) }
                }
            val byValue = compareBy<StatisticBest> { if (lowest) it.value.stored() else -it.value.stored() }
            return candidates.sortedWith(byValue.thenBy(PersonalRecords.earliestFirst) { it.set }).firstOrNull()
        }
    }
}
