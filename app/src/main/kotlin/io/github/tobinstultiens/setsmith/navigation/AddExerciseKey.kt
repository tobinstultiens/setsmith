package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the exercise picker (LOG-03), opened to add an exercise to the workout of [date], an ISO
 * date (`2026-12-02`). The picker hands [date] on to the training screen.
 */
@Serializable
data class AddExerciseKey(
    val date: String,
) : NavKey
