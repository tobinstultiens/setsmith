package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * The unit a distance was entered in. The distance itself is always stored in metres;
 * the unit only says how to show it again.
 */
enum class DistanceUnit {
    METRES,
    KILOMETRES,
    MILES,
    FEET,
}
