package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the statistics screen (PRG-04) of one exercise, reached from its training screen. [date] is the
 * ISO date the training screen was open on: "this workout", the week, the month and the year are relative to it.
 */
@Serializable
data class StatisticsKey(
    val exerciseId: Long,
    val date: String,
) : NavKey
