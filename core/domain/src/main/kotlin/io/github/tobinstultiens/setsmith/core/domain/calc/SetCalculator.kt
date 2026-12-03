package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import java.math.BigDecimal

/** One line of the set calculator: [percent] of the maximum is [weight]. */
data class PercentageRow(
    val percent: Double,
    val weight: Double,
)

/**
 * The set calculator (TLS-02): what weight is a percentage of a maximum. It works on the number shown, in the
 * unit of the exercise, and never converts units: 75% of 100 is 75 in kilograms and in pounds.
 */
object SetCalculator {
    /** The percentages that are always listed: 50% to 100% in steps of 5%. */
    val standardPercentages: List<Int> = (50..100 step 5).toList()

    /** The least the custom percentage may be. */
    const val MIN_CUSTOM_PERCENT = 1.0

    /** The most the custom percentage may be. */
    const val MAX_CUSTOM_PERCENT = 200.0

    private val hundred = BigDecimal(100)

    /** Whether [percent] may be used as the custom percentage: from 1 to 200, decimals allowed. */
    fun isValidCustomPercent(percent: Double): Boolean = percent in MIN_CUSTOM_PERCENT..MAX_CUSTOM_PERCENT

    /** [percent] of [maximum], rounded as chosen with [rounding] ([WeightRounding.round]). */
    fun weightAt(
        maximum: Double,
        percent: Double,
        rounding: RoundingStep,
    ): Double {
        val exact = BigDecimal.valueOf(maximum).multiply(BigDecimal.valueOf(percent)).divide(hundred)
        return WeightRounding.round(exact.toDouble(), rounding)
    }

    /**
     * The standard percentages of [maximum], lowest first, or empty when there is no maximum (zero or less). The
     * custom percentage, when it is valid, is a further row from [weightAt].
     */
    fun rows(
        maximum: Double,
        rounding: RoundingStep,
    ): List<PercentageRow> =
        if (maximum <= 0.0) {
            emptyList()
        } else {
            standardPercentages.map { PercentageRow(it.toDouble(), weightAt(maximum, it.toDouble(), rounding)) }
        }
}
