package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the exercise picker in pick mode: choose an exercise and return it. Search, the category list,
 * "New exercise" and "Edit exercise" work as with [AddExerciseKey]; choosing an exercise closes the picker and
 * hands its id to the caller under [pickRequest] (see [ExercisePickResults]) instead of opening the training screen.
 */
@Serializable
data class PickExerciseKey(
    val pickRequest: String,
) : NavKey
