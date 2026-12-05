package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation key of the share review (GAP-01): the sets of [date], an ISO date (`2026-12-02`), to tick and share. */
@Serializable
data class ShareWorkoutKey(
    val date: String,
) : NavKey
