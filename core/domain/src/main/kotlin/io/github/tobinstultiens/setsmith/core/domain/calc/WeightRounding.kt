package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import java.math.BigDecimal
import java.math.RoundingMode

/** Rounds the results of the calculators (TLS-02); see `docs/calculations.md`. */
object WeightRounding {
    /**
     * [value] rounded as the calculators show it: to the nearest multiple of the step of [rounding], halves up
     * (51.25 with steps of 2.5 is 52.5, 2.5 with steps of 5 is 5), in decimal arithmetic; with [RoundingStep.NONE]
     * to two decimals, half up, as every weight is shown. The value is a number in the weight unit being shown, so
     * the same function serves kilograms and pounds.
     */
    fun round(
        value: Double,
        rounding: RoundingStep,
    ): Double {
        val step = rounding.step ?: return value.roundedTo(UnitConverter.DISPLAY_DECIMALS)
        val stepSize = BigDecimal.valueOf(step)
        return BigDecimal
            .valueOf(value)
            .divide(stepSize, MAX_QUOTIENT_DECIMALS, RoundingMode.HALF_UP)
            .setScale(0, RoundingMode.HALF_UP)
            .multiply(stepSize)
            .toDouble()
    }

    // Plenty for the quotient of any weight and a step; a half is exact long before this.
    private const val MAX_QUOTIENT_DECIMALS = 12
}
