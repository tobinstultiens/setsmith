package io.github.tobinstultiens.setsmith.core.domain.model

import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * A weight plate the user owns, for the plate calculator (TLS-03).
 *
 * Unlike every other weight of the app, a plate's [weight] is stored in its own [unit] and not in kilograms: a 45 lb
 * plate is 45 lb, not 20.4117 kg. Plates are physical objects made in one unit, and the calculator adds them up in
 * that unit, so keeping the number exact keeps every sum exact (`docs/calculations.md`, "Plate calculator").
 *
 * @property id database id; 0 for a plate that has not been stored yet.
 * @property weight the weight of one plate in [unit], above zero, with at most two decimals (`PlateRules`).
 * @property unit which plate set it belongs to: [UnitSystem.METRIC] for kilogram plates, [UnitSystem.IMPERIAL] for
 *   pound plates. The calculator uses the set of the unit the weight is in.
 * @property color the colour it is drawn in, one of the app's palette (`PlateRules.isAllowedColor`).
 * @property quantity how many plates of this weight the user owns; each side of the bar can take half of them,
 *   rounded down. Zero means none is used.
 * @property isEnabled switched on: a plate that is off is not used, whatever its quantity.
 * @property position its place in the list of its unit: the plates of a unit are kept heaviest first.
 * @property isDefault one of the default plates (`DefaultPlates`): it can be changed and switched off, not deleted.
 */
data class Plate(
    val id: Long = 0,
    val weight: Double,
    val unit: UnitSystem,
    val color: Int,
    val quantity: Int,
    val isEnabled: Boolean = true,
    val position: Int = 0,
    val isDefault: Boolean = false,
) {
    /** How many plates of this weight one side of the bar can take: half the quantity, rounded down, when on. */
    val perSide: Int get() = if (isEnabled && quantity > 0) quantity / 2 else 0
}
