package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/** What changing an exercise's weight unit does to the weights it has logged. */
enum class WeightUnitChangeMode {
    /**
     * The logged weights stay the same physical weight and are shown converted: 100 kg is then shown as
     * 220.46 lb. Nothing stored changes.
     */
    CONVERT,

    /**
     * The logged numbers stay and now mean the new unit: 100 kg becomes 100 lb. The stored kilograms of every
     * set of the exercise are rewritten ([WeightUnitRules.keptNumberKilograms]).
     */
    KEEP_NUMBERS,
}

/**
 * The weight unit of an exercise. Weights are shown and entered in one unit per exercise, expressed as the
 * [UnitSystem] whose weight unit it is (kilograms for [UnitSystem.METRIC], pounds for [UnitSystem.IMPERIAL]), so
 * `UnitConverter` and the per-system weight increments apply unchanged. Distances do not follow it; they keep the
 * app's unit system.
 */
object WeightUnitRules {
    /** The weight in the worked example of the unit-change question ("100 kg becomes 220.46 lb"). */
    const val EXAMPLE_WEIGHT = 100.0

    /**
     * The unit the weights of an exercise with the setting [exerciseUnit] are shown and entered in, when the
     * app's unit system is [appSystem]. Every screen that shows or accepts a weight of an exercise uses this.
     */
    fun resolve(
        exerciseUnit: ExerciseWeightUnit,
        appSystem: UnitSystem,
    ): UnitSystem =
        when (exerciseUnit) {
            ExerciseWeightUnit.APP_DEFAULT -> appSystem
            ExerciseWeightUnit.KILOGRAMS -> UnitSystem.METRIC
            ExerciseWeightUnit.POUNDS -> UnitSystem.IMPERIAL
        }

    /**
     * The kilograms to store for a set weighing [kilograms] when its exercise's weights change from being shown
     * in [from] to [to] and the user keeps the numbers: the number shown in [from] ([UnitConverter.toDisplayWeight])
     * read as a number in [to] ([UnitConverter.toStoredKilograms]). The set then shows in [to] exactly the number
     * it showed in [from]; see `docs/calculations.md`. Unchanged when [from] and [to] are the same.
     */
    fun keptNumberKilograms(
        kilograms: Double,
        from: UnitSystem,
        to: UnitSystem,
    ): Double =
        if (from == to) {
            kilograms
        } else {
            UnitConverter.toStoredKilograms(UnitConverter.toDisplayWeight(kilograms, from), to)
        }

    /** What [EXAMPLE_WEIGHT] shown in [from] is shown as in [to] after [WeightUnitChangeMode.CONVERT]. */
    fun convertedExample(
        from: UnitSystem,
        to: UnitSystem,
    ): Double = UnitConverter.toDisplayWeight(UnitConverter.toStoredKilograms(EXAMPLE_WEIGHT, from), to)
}
