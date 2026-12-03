package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the copy screen (LOG-08): the sets of [sourceDate] to tick, change and copy to [targetDate]. Both
 * are ISO dates (`2026-12-02`).
 */
@Serializable
data class CopyWorkoutKey(
    val sourceDate: String,
    val targetDate: String,
) : NavKey
