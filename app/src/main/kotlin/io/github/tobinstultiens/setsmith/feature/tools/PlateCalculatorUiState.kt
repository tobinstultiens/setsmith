package io.github.tobinstultiens.setsmith.feature.tools

import io.github.tobinstultiens.setsmith.core.domain.calc.BarWeight
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateResult
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement

/** Where the bar weight the plate calculator uses comes from. */
enum class BarSource {
    /** The default bar of the unit system (Settings). */
    DEFAULT,

    /** The exercise's own bar, set earlier with "Use for this exercise". */
    EXERCISE,

    /** A weight typed on this screen and not stored. */
    TYPED,
}

/**
 * What the plate calculator (TLS-03) shows. Every weight is a number in the weight unit of [unitSystem] (the exercise's,
 * or the app's without an exercise), and so are the plates the calculator uses.
 *
 * [exerciseName] is null without an exercise. [target] and [bar] are the two fields; [barSource] says where [bar] comes
 * from. [canSaveBar] when a typed bar can be stored as the exercise's own ("Use for this exercise"), [canResetBar] when
 * there is a typed bar or an own bar to go back to the default bar from. [result] is null while there is no target.
 * [heaviestPlate] is the heaviest plate of the unit, switched on or not, so the drawing keeps its scale when plates are
 * switched off.
 */
data class PlateCalculatorUiState(
    val isLoading: Boolean = true,
    val exerciseName: String? = null,
    val unitSystem: UnitSystem = UnitSystem.Default,
    val weightIncrement: Double = WeightIncrement.default(UnitSystem.Default),
    val target: Double = 0.0,
    val bar: Double = BarWeight.default(UnitSystem.Default),
    val barSource: BarSource = BarSource.DEFAULT,
    val defaultBar: Double = BarWeight.default(UnitSystem.Default),
    val canSaveBar: Boolean = false,
    val canResetBar: Boolean = false,
    val result: PlateResult? = null,
    val heaviestPlate: Double = 0.0,
    val hasUsablePlates: Boolean = true,
)
