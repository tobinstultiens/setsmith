package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * The unit an exercise's weights are shown and entered in. Weights are stored in kilograms whatever this is; the
 * unit actually used is decided by `WeightUnitRules.resolve`.
 */
enum class ExerciseWeightUnit {
    /** Follow the app's unit system: kilograms in metric, pounds in imperial. */
    APP_DEFAULT,

    /** Always kilograms. */
    KILOGRAMS,

    /** Always pounds. */
    POUNDS,
}
