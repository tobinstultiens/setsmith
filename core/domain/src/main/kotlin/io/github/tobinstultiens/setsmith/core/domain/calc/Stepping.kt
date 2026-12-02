package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import java.math.BigDecimal
import java.math.RoundingMode

/** Stepping a number field with plus and minus. */
object Stepping {
    /** Most decimals a stepped value keeps. */
    const val DECIMALS = UnitConverter.DISPLAY_DECIMALS

    private const val SMALL_UNIT_STEP = 10.0
    private const val LARGE_UNIT_STEP = 0.5

    /** Reps step by one. */
    const val REPS_INCREMENT = 1.0

    /** How far plus and minus move a distance entered in [unit]; time has no stepping, it is typed. */
    fun distanceIncrement(unit: DistanceUnit): Double =
        when (unit) {
            DistanceUnit.METRES -> SMALL_UNIT_STEP
            DistanceUnit.KILOMETRES -> LARGE_UNIT_STEP
            DistanceUnit.MILES -> LARGE_UNIT_STEP
            DistanceUnit.FEET -> SMALL_UNIT_STEP
        }

    /** [current] plus [delta] ([delta] may be negative), exact to [DECIMALS] decimals and never below zero. */
    fun step(
        current: Double,
        delta: Double,
    ): Double {
        val sum = BigDecimal.valueOf(current).add(BigDecimal.valueOf(delta))
        return sum.setScale(DECIMALS, RoundingMode.HALF_UP).max(BigDecimal.ZERO).toDouble()
    }
}
