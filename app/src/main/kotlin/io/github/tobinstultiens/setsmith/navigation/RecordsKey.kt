package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation key of the records screen (PRG-02) of one weight-and-reps exercise, reached from its training screen. */
@Serializable
data class RecordsKey(
    val exerciseId: Long,
) : NavKey
