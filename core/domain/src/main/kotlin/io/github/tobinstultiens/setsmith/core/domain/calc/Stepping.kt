package io.github.tobinstultiens.setsmith.core.domain.calc

import java.math.BigDecimal
import java.math.RoundingMode

/** Stepping a number field with plus and minus. */
object Stepping {
    /** Most decimals a stepped value keeps. */
    const val DECIMALS = UnitConverter.DISPLAY_DECIMALS

    /** [current] plus [delta] ([delta] may be negative), exact to [DECIMALS] decimals and never below zero. */
    fun step(
        current: Double,
        delta: Double,
    ): Double {
        val sum = BigDecimal.valueOf(current).add(BigDecimal.valueOf(delta))
        return sum.setScale(DECIMALS, RoundingMode.HALF_UP).max(BigDecimal.ZERO).toDouble()
    }
}
