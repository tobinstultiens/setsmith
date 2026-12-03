package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import kotlinx.serialization.Serializable

/**
 * Navigation key of the exercise picker in pick mode: choose an exercise and return it. Search, the category list,
 * "New exercise" and "Edit exercise" work as with [AddExerciseKey]; choosing an exercise closes the picker and
 * hands its id to the caller under [pickRequest] (see [ExercisePickResults]) instead of opening the training screen.
 *
 * The picker may be limited: with [onlyType] (an [ExerciseType] name) it lists only exercises of that type, and it
 * never lists [excludedExerciseId]. Replacing an exercise in a workout (LOG-07) uses both; by default it lists all.
 */
@Serializable
data class PickExerciseKey(
    val pickRequest: String,
    val onlyType: String? = null,
    val excludedExerciseId: Long? = null,
) : NavKey {
    /** The limit as the picker applies it; an unknown type name limits nothing. */
    val filter: ExerciseFilter
        get() =
            ExerciseFilter(
                type = ExerciseType.entries.firstOrNull { it.name == onlyType },
                excludedId = excludedExerciseId,
            )

    companion object {
        /** A pick limited to what [filter] offers. */
        fun limitedTo(
            pickRequest: String,
            filter: ExerciseFilter,
        ) = PickExerciseKey(pickRequest, filter.type?.name, filter.excludedId)
    }
}
