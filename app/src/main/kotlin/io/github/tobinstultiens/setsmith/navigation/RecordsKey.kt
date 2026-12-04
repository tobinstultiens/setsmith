package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the records screen (PRG-02) of one weight-and-reps exercise, reached from its training screen.
 * [date] is the day its statistics (the menu of the records screen) are relative to, as in [StatisticsKey].
 */
@Serializable
data class RecordsKey(
    val exerciseId: Long,
    val date: String? = null,
) : NavKey
