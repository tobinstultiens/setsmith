package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * The weight of the bar the plate calculator (TLS-03) loads.
 *
 * There is a default per unit system (20 kg in metric, 45 lb in imperial), stored as a setting like the default
 * weight increment and changed in Settings or from the calculator, and an exercise may have its own bar weight
 * (`Exercise.barWeightKg`), stored in kilograms like every weight of an exercise. The exercise's own bar wins for that
 * exercise ([resolve]).
 */
object BarWeight {
    const val DEFAULT_KILOGRAMS = 20.0
    const val DEFAULT_POUNDS = 45.0

    /** The heaviest bar accepted, in the unit it is entered in (more is a typing slip). */
    const val MAX_WEIGHT = 1000.0

    /** The default bar until the user chooses one: 20 kg in metric, 45 lb in imperial. */
    fun default(system: UnitSystem): Double =
        when (system) {
            UnitSystem.METRIC -> DEFAULT_KILOGRAMS
            UnitSystem.IMPERIAL -> DEFAULT_POUNDS
        }

    /**
     * Whether [number], typed as a bar weight in the unit shown, can be stored: above zero and at most [MAX_WEIGHT].
     * An empty field (null) is not a bar weight.
     */
    fun isValid(number: Double?): Boolean = number != null && number.isFinite() && number > 0.0 && number <= MAX_WEIGHT

    /**
     * The bar weight to use, in the weight unit of [unit]: the exercise's own bar [exerciseBarKg] (null when it has
     * none, or when the calculator was not opened for an exercise) shown in [unit] with two decimals, else
     * [defaultBar], the default of [unit]. A stored bar so small that it shows as 0 falls back to the default.
     */
    fun resolve(
        exerciseBarKg: Double?,
        unit: UnitSystem,
        defaultBar: Double,
    ): Double =
        exerciseBarKg
            ?.let { UnitConverter.toDisplayWeight(it, unit) }
            ?.takeIf { it > 0.0 }
            ?: defaultBar

    /** The kilograms to store for a bar weight of [number] typed in the weight unit of [unit]. */
    fun toStored(
        number: Double,
        unit: UnitSystem,
    ): Double = UnitConverter.toStoredKilograms(number, unit)
}
