package io.github.tobinstultiens.setsmith.feature.log.training

import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement

/**
 * What the training screen shows for one exercise on one day.
 *
 * @property weight the weight field, in the weight unit of [unitSystem].
 * @property sets the exercise's sets of the day, numbered from 1.
 * @property selectedSetId the set loaded into the fields, or null when the fields are for a new set.
 * @property canSave whether the field values may be stored as a set (see `SetValidation`).
 * @property isConfirmingDelete whether the "delete this set?" dialog is open.
 */
data class TrainingUiState(
    val isLoading: Boolean = true,
    val exerciseName: String = "",
    val exerciseType: ExerciseType? = null,
    val unitSystem: UnitSystem = UnitSystem.Default,
    val weightIncrement: Double = WeightIncrement.default(UnitSystem.Default),
    val weight: Double = 0.0,
    val reps: Int = 0,
    val sets: List<NumberedSet> = emptyList(),
    val selectedSetId: Long? = null,
    val canSave: Boolean = false,
    val isConfirmingDelete: Boolean = false,
) {
    val isEditing: Boolean get() = selectedSetId != null
}
