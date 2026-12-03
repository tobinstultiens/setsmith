package io.github.tobinstultiens.setsmith.core.domain.settings

private const val TWO_AND_A_HALF_STEP = 2.5
private const val FIVE_STEP = 5.0
private const val TEN_STEP = 10.0

/**
 * What the results of the calculators (TLS-02) are rounded to: the nearest multiple of [step], or not at all. The
 * step is a number in the weight unit being shown, so 2.5 means 2.5 kg for a kilogram exercise and 2.5 lb for a
 * pound exercise. One choice is stored and shared by both calculators.
 */
enum class RoundingStep(
    val step: Double?,
) {
    NONE(null),
    TWO_AND_A_HALF(TWO_AND_A_HALF_STEP),
    FIVE(FIVE_STEP),
    TEN(TEN_STEP),
    ;

    companion object {
        val Default: RoundingStep = NONE
    }
}
