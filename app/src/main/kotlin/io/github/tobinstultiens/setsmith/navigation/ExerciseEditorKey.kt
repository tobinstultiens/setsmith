package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/*
 * Keys of exercise management (EXR-02), opened from the exercise picker.
 */

/**
 * Creates an exercise, or changes the exercise [exerciseId] when it is not [NEW_EXERCISE]. A new exercise starts
 * in the category [categoryId] when it is not [NO_CATEGORY] (the category open in the picker).
 */
@Serializable
data class ExerciseEditorKey(
    val exerciseId: Long = NEW_EXERCISE,
    val categoryId: Long = NO_CATEGORY,
) : NavKey {
    companion object {
        const val NEW_EXERCISE = 0L
        const val NO_CATEGORY = 0L
    }
}
