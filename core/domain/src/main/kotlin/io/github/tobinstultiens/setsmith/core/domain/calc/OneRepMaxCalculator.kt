package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep

/**
 * The answer of the 1RM calculator: the estimated 1RM and [table], the weight of 2RM to 15RM, rounded as chosen. All
 * weights are numbers in the unit shown (the `weightKg` of a table line is a number in that unit, not kilograms).
 */
data class OneRepMaxResult(
    val oneRepMax: Double,
    val table: List<EstimatedRecord>,
)

/**
 * The 1RM calculator (TLS-02): a weight and reps give the estimated 1RM and the table of 2RM to 15RM, with the
 * functions of the estimated records ([OneRepMax]). It works on the number shown, in the unit of the exercise: the
 * formulas are linear, so no conversion is needed. Nothing is rounded before the table is derived.
 */
object OneRepMaxCalculator {
    /** The most reps the calculator takes. Above 15 reps the estimate still uses Epley; the table stops at 15RM. */
    const val MAX_REPS = 100

    /** The first rep count of the table (1RM is the estimate itself). */
    const val TABLE_FROM_REPS = 2

    /** The result for [reps] repetitions of [weight], or null when there is none: no weight or no reps. */
    fun result(
        weight: Double,
        reps: Int,
        rounding: RoundingStep,
    ): OneRepMaxResult? {
        val estimate = OneRepMax.estimate(weight, reps.coerceAtMost(MAX_REPS)) ?: return null
        return OneRepMaxResult(
            oneRepMax = WeightRounding.round(estimate, rounding),
            table =
                (TABLE_FROM_REPS..OneRepMax.MAX_RECORD_REPS).map {
                    EstimatedRecord(it, WeightRounding.round(OneRepMax.weightForReps(estimate, it), rounding))
                },
        )
    }
}
