package io.github.tobinstultiens.setsmith.core.domain.settings

import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMax

/** The step of the weight plus and minus buttons, in the unit the weight is shown in. */
object WeightIncrement {
    const val DEFAULT_KILOGRAMS = 2.5
    const val DEFAULT_POUNDS = 5.0

    /** The largest increment the settings accept, in the unit it is entered in (more is a typing slip). */
    const val MAX_INCREMENT = 1000.0

    /** The increment used until the user chooses one: 2.5 kg in metric, 5 lb in imperial. */
    fun default(system: UnitSystem): Double =
        when (system) {
            UnitSystem.METRIC -> DEFAULT_KILOGRAMS
            UnitSystem.IMPERIAL -> DEFAULT_POUNDS
        }

    /**
     * Whether [number], typed for the app's increment, can be stored: a number above zero and at most
     * [MAX_INCREMENT]. An empty field (null) is not valid: unlike an exercise's own increment, the app's has no
     * "none" (it is what everything else falls back to).
     */
    fun isValid(number: Double?): Boolean =
        number != null && number.isFinite() && number > 0.0 && number <= MAX_INCREMENT
}

/** The limits of the rep cap of the estimated one-rep max (PRG-02), shared by the settings screen and the storage. */
object RecordRepCap {
    const val MIN = 1
    const val MAX = OneRepMax.MAX_RECORD_REPS

    /** Whether [cap] can be stored: from [MIN] to [MAX]. */
    fun isValid(cap: Int): Boolean = cap in MIN..MAX
}
