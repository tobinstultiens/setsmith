package io.github.tobinstultiens.setsmith.feature.tools

import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMaxResult
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement

/**
 * What the 1RM calculator shows. Weights are numbers in the weight unit of [unitSystem] (the exercise's own unit
 * resolved against the app's); nothing is converted to kilograms until a set is added to the workout.
 *
 * @property weight the weight field and [reps] the reps field; the reps stop at `OneRepMaxCalculator.MAX_REPS`.
 * @property result the estimated 1RM and the table of 2RM to 15RM, rounded as [rounding] says; null while the weight
 *   or the reps are empty or zero.
 * @property selectedReps the row chosen to add to the workout: 1 for the estimated 1RM, 2 to 15 for the table.
 * @property selectedWeight the weight of that row.
 * @property addReps the reps typed for the set to add; zero is empty.
 * @property canAddSets whether the exercise records weight and reps, so rows can be added; [canAdd] whether the
 *   chosen row and the reps allow adding now.
 * @property added the set that was just added, until the screen has shown the message.
 */
data class OneRepMaxCalculatorUiState(
    val isLoading: Boolean = true,
    val exerciseName: String = "",
    val unitSystem: UnitSystem = UnitSystem.Default,
    val weightIncrement: Double = WeightIncrement.default(UnitSystem.Default),
    val weight: Double = 0.0,
    val reps: Int = 0,
    val rounding: RoundingStep = RoundingStep.Default,
    val result: OneRepMaxResult? = null,
    val selectedReps: Int? = null,
    val selectedWeight: Double? = null,
    val addReps: Int = 0,
    val canAddSets: Boolean = false,
    val canAdd: Boolean = false,
    val added: AddedSetUi? = null,
)
