package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the statistics screen (PRG-04) of one exercise, reached from its training screen or its overview.
 * [date] is the ISO date the screen was opened on: "this workout", the week, the month and the year are relative to
 * it. It is null when the exercise has no workout to refer to (the overview of an exercise that was never logged): the
 * "this workout" period is then left out, and the week, the month and the year are relative to today.
 */
@Serializable
data class StatisticsKey(
    val exerciseId: Long,
    val date: String?,
) : NavKey
