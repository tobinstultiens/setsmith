package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlin.math.roundToInt

/** The length a speed and a pace are per. */
enum class PaceUnit { KILOMETRE, MILE }

/**
 * The speed and pace of a set with a distance and a time.
 *
 * @property unit kilometres (speed in km/h, pace in min/km) or miles (mph, min/mi).
 * @property speed per hour in [unit], rounded to 2 decimals.
 * @property paceSeconds the time for one [unit] in whole seconds; shown as m:ss.
 */
data class SpeedAndPace(
    val unit: PaceUnit,
    val speed: Double,
    val paceSeconds: Int,
)

/**
 * What the history shows when a set is opened. The values are null when they do not apply to the exercise type;
 * [speedAndPace] is also null when the distance or the time is zero, and [oneRepMaxKg] (the estimated 1RM, see
 * [OneRepMax]) when the weight or the reps are zero, and for a drop, which never holds a best (EFF-01, EFF-03).
 */
data class SetDetails(
    val volumeKg: Double? = null,
    val oneRepMaxKg: Double? = null,
    val speedAndPace: SpeedAndPace? = null,
) {
    companion object {
        private const val SECONDS_PER_HOUR = 3600.0
        private const val SPEED_DECIMALS = 2

        /** The details of [set] of an exercise of [type]; [system] decides the unit of a distance entered in m or ft. */
        fun of(
            type: ExerciseType,
            set: WorkoutSet,
            system: UnitSystem,
        ): SetDetails =
            when (type) {
                ExerciseType.WEIGHT_AND_REPS -> {
                    SetDetails(
                        volumeKg = (set.weightKg * set.reps).roundedTo(UnitConverter.STORED_DECIMALS),
                        oneRepMaxKg = OneRepMax.estimate(set.weightKg, set.reps).takeUnless { set.isDrop },
                    )
                }

                ExerciseType.DISTANCE_AND_TIME -> {
                    SetDetails(speedAndPace = speedAndPace(set, system))
                }

                else -> {
                    SetDetails()
                }
            }

        /** The unit a distance entered in [entered] is measured in: itself for km and mi, otherwise by [system]. */
        fun paceUnitFor(
            entered: DistanceUnit,
            system: UnitSystem,
        ): PaceUnit =
            when (entered) {
                DistanceUnit.KILOMETRES -> {
                    PaceUnit.KILOMETRE
                }

                DistanceUnit.MILES -> {
                    PaceUnit.MILE
                }

                DistanceUnit.METRES, DistanceUnit.FEET -> {
                    if (system == UnitSystem.METRIC) PaceUnit.KILOMETRE else PaceUnit.MILE
                }
            }

        private fun speedAndPace(
            set: WorkoutSet,
            system: UnitSystem,
        ): SpeedAndPace? = speedAndPaceIn(set, paceUnitFor(set.distanceUnit, system))

        /**
         * The speed and pace of [set] measured in [unit], whatever unit the set was entered in; null when the
         * distance or the time is zero. [of] uses the set's own unit ([paceUnitFor]); the exercise statistics
         * measure every set of a period in one unit so that their speeds can be compared.
         */
        fun speedAndPaceIn(
            set: WorkoutSet,
            unit: PaceUnit,
        ): SpeedAndPace? {
            if (set.distanceMetres <= 0.0 || set.durationSeconds <= 0) return null
            val lengthUnit = if (unit == PaceUnit.KILOMETRE) DistanceUnit.KILOMETRES else DistanceUnit.MILES
            val length = UnitConverter.metresTo(set.distanceMetres, lengthUnit)
            val seconds = set.durationSeconds.toDouble()
            return SpeedAndPace(
                unit = unit,
                speed = (length / (seconds / SECONDS_PER_HOUR)).roundedTo(SPEED_DECIMALS),
                paceSeconds = (seconds / length).roundToInt(),
            )
        }
    }
}
