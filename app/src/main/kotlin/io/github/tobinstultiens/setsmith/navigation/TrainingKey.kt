package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the training screen of one exercise on one day. [date] is an ISO date (`2026-12-02`).
 * Opens a placeholder until the training screen (LOG-04) exists.
 */
@Serializable
data class TrainingKey(
    val exerciseId: Long,
    val date: String,
) : NavKey
