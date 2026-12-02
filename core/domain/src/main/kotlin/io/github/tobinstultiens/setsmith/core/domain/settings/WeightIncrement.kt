package io.github.tobinstultiens.setsmith.core.domain.settings

/** The step of the weight plus and minus buttons, in the unit the weight is shown in. */
object WeightIncrement {
    const val DEFAULT_KILOGRAMS = 2.5
    const val DEFAULT_POUNDS = 5.0

    /** The increment used until the user chooses one: 2.5 kg in metric, 5 lb in imperial. */
    fun default(system: UnitSystem): Double =
        when (system) {
            UnitSystem.METRIC -> DEFAULT_KILOGRAMS
            UnitSystem.IMPERIAL -> DEFAULT_POUNDS
        }
}
