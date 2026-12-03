package io.github.tobinstultiens.setsmith.core.domain.calc

/**
 * The estimated one-rep maximum (1RM) and its inverse. Brzycki below [EPLEY_FROM_REPS] reps, Epley from there up;
 * see `docs/calculations.md`. Everything here works on kilograms and returns unrounded values; the screens round
 * to two decimals when they show them ([UnitConverter.toDisplayWeight]).
 */
object OneRepMax {
    /** From this many reps on the estimate uses Epley instead of Brzycki. */
    const val EPLEY_FROM_REPS = 10

    /** The highest rep count of the estimated records view (1RM to 15RM) and the most the rep cap setting allows. */
    const val MAX_RECORD_REPS = 15

    /** The default of the rep cap setting: sets with more reps do not count towards the best estimate. */
    const val DEFAULT_REP_CAP = 15

    private const val BRZYCKI_INTERCEPT = 1.0278
    private const val BRZYCKI_SLOPE = 0.0278
    private const val EPLEY_DIVISOR = 30.0

    /**
     * The estimated 1RM of [reps] repetitions of [weightKg], or null when there is none: no weight or no reps.
     * One rep is the weight itself.
     */
    fun estimate(
        weightKg: Double,
        reps: Int,
    ): Double? =
        when {
            weightKg <= 0.0 || reps <= 0 -> null
            reps == 1 -> weightKg
            reps < EPLEY_FROM_REPS -> weightKg / (BRZYCKI_INTERCEPT - BRZYCKI_SLOPE * reps)
            else -> weightKg * (1 + reps / EPLEY_DIVISOR)
        }

    /**
     * The weight that [reps] repetitions are worth when the 1RM is [oneRepMaxKg]: the formulas of [estimate]
     * solved for the weight, so `estimate(weightForReps(m, n), n) == m`. One rep is the 1RM itself.
     */
    fun weightForReps(
        oneRepMaxKg: Double,
        reps: Int,
    ): Double {
        require(reps >= 1) { "reps must be at least 1" }
        return when {
            reps == 1 -> oneRepMaxKg
            reps < EPLEY_FROM_REPS -> oneRepMaxKg * (BRZYCKI_INTERCEPT - BRZYCKI_SLOPE * reps)
            else -> oneRepMaxKg / (1 + reps / EPLEY_DIVISOR)
        }
    }
}
