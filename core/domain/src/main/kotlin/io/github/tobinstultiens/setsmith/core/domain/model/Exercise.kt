package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * An exercise that sets are logged for.
 *
 * @property id database id; 0 for an exercise that has not been stored yet.
 * @property categoryId the [Category] the exercise belongs to.
 * @property type which values a set of this exercise records.
 */
data class Exercise(
    val id: Long = 0,
    val name: String,
    val categoryId: Long,
    val type: ExerciseType,
)
