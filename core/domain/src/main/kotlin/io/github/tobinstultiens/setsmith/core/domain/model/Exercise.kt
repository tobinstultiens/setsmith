package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * An exercise that sets are logged for.
 *
 * @property id database id; 0 for an exercise that has not been stored yet.
 * @property name unique among all exercises ignoring case (see `ExerciseRules`), stored trimmed.
 * @property categoryId the [Category] the exercise belongs to.
 * @property type which values a set of this exercise records.
 * @property notes free text about the exercise; empty when it has none.
 * @property weightUnit the unit its weights are shown and entered in; only matters for types that record weight.
 */
data class Exercise(
    val id: Long = 0,
    val name: String,
    val categoryId: Long,
    val type: ExerciseType,
    val notes: String = "",
    val weightUnit: ExerciseWeightUnit = ExerciseWeightUnit.APP_DEFAULT,
)
