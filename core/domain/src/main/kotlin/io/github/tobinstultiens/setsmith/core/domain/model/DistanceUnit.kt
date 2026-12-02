package io.github.tobinstultiens.setsmith.core.domain.model

import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * The unit a distance was entered in. The distance itself is always stored in metres;
 * the unit only says how to show it again.
 */
enum class DistanceUnit {
    METRES,
    KILOMETRES,
    MILES,
    FEET,
    ;

    companion object {
        /** The unit offered first for an exercise without history: kilometres in metric, miles in imperial. */
        fun defaultFor(system: UnitSystem): DistanceUnit =
            when (system) {
                UnitSystem.METRIC -> KILOMETRES
                UnitSystem.IMPERIAL -> MILES
            }
    }
}
