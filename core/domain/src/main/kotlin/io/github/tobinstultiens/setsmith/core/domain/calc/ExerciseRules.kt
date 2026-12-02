package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise

/** Why an exercise name is not accepted. */
enum class ExerciseNameError {
    /** Nothing but whitespace. */
    EMPTY,

    /** Another exercise already has this name, ignoring case. */
    TAKEN,
}

/**
 * What an exercise's name must be: the same rule as a category's ([NameRules]). It is stored trimmed, must not be
 * empty after trimming, and no other exercise, in any category, may have the same name ignoring case. An exercise
 * may be renamed to its own name with different capitalisation. Starter exercises follow the same rule.
 */
object ExerciseRules {
    /** [name] as it is stored: without leading and trailing whitespace. */
    fun normalizedName(name: String): String = NameRules.normalizedName(name)

    /** Whether [name] is the same name as any of [otherNames]. */
    fun isNameTaken(
        name: String,
        otherNames: Collection<String>,
    ): Boolean = NameRules.isNameTaken(name, otherNames)

    /**
     * What is wrong with [name] for the exercise [exerciseId] (0 for a new one), given all stored [exercises];
     * null when it is accepted. The exercise's own stored name does not count as taken.
     */
    fun nameError(
        name: String,
        exerciseId: Long,
        exercises: Collection<Exercise>,
    ): ExerciseNameError? =
        when {
            normalizedName(name).isEmpty() -> ExerciseNameError.EMPTY
            isNameTaken(name, exercises.filter { it.id != exerciseId }.map { it.name }) -> ExerciseNameError.TAKEN
            else -> null
        }
}
