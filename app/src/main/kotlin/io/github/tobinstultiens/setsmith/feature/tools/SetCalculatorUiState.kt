package io.github.tobinstultiens.setsmith.feature.tools

import io.github.tobinstultiens.setsmith.core.domain.calc.PercentageRow
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement

/**
 * What the set calculator shows. Weights are numbers in the weight unit of [unitSystem] (the exercise's own unit
 * resolved against the app's); nothing is converted to kilograms until a set is added to the workout.
 *
 * @property maximum the maximum field; [bestEstimate] and [heaviest] are the two maximums the exercise's history
 *   offers (null: no data, the button is disabled), already in the exercise's unit.
 * @property rows the percentages 50% to 100% with their weights, rounded as [rounding] says; empty while there is
 *   no maximum.
 * @property customPercent the custom percentage field (zero is empty); [customRow] its row, or null while it is
 *   empty or [isCustomInvalid] (not from 1 to 200).
 * @property selectedRow the row chosen to add to the workout, see [SetCalculatorRows], and [selectedWeight] its weight.
 * @property addReps the reps typed for the set to add; zero is empty.
 * @property canAddSets whether the exercise records weight and reps, so rows can be added; [canAdd] whether the
 *   chosen row and the reps allow adding now.
 * @property added the set that was just added, until the screen has shown the message.
 */
data class SetCalculatorUiState(
    val isLoading: Boolean = true,
    val exerciseName: String = "",
    val unitSystem: UnitSystem = UnitSystem.Default,
    val weightIncrement: Double = WeightIncrement.default(UnitSystem.Default),
    val maximum: Double = 0.0,
    val bestEstimate: Double? = null,
    val heaviest: Double? = null,
    val rounding: RoundingStep = RoundingStep.Default,
    val rows: List<PercentageRow> = emptyList(),
    val customPercent: Double = 0.0,
    val customRow: PercentageRow? = null,
    val isCustomInvalid: Boolean = false,
    val selectedRow: String? = null,
    val selectedWeight: Double? = null,
    val addReps: Int = 0,
    val canAddSets: Boolean = false,
    val canAdd: Boolean = false,
    val added: AddedSetUi? = null,
)

/** The ids of the rows of the set calculator, as kept in [SetCalculatorUiState.selectedRow]. */
object SetCalculatorRows {
    /** The id of the row of the standard [percent]. */
    fun standard(percent: Double): String = "p${percent.toInt()}"

    /** The id of the row of the custom percentage. */
    const val CUSTOM = "custom"
}
