package io.github.tobinstultiens.setsmith.core.domain.settings

import io.github.tobinstultiens.setsmith.core.domain.calc.BarWeight
import kotlinx.coroutines.flow.Flow

/**
 * The setting of the plate calculator (TLS-03): the default bar weight, one number per unit system like the default
 * weight increment. Split off from [SettingsRepository] (which extends it) for the detekt limit; stored, backed up and
 * restored with the other settings.
 */
interface PlateSettings {
    /**
     * The default bar weight in the weight unit of [system]; [BarWeight.default] (20 kg, 45 lb) until one is stored.
     * Kept per system because a 20 kg bar and a 45 lb bar are different bars.
     */
    fun defaultBarWeight(system: UnitSystem): Flow<Double>

    /** Stores the default bar [weight] for [system]; [BarWeight.isValid] must accept it. */
    suspend fun setDefaultBarWeight(
        system: UnitSystem,
        weight: Double,
    )
}
