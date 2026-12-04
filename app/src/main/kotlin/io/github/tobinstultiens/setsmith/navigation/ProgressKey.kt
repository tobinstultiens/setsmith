package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the progress screen of one exercise (UI-07): its Records, Statistics and Goals as tabs, opened by
 * the trophy of the training screen and of the exercise overview. The screen opens on the Records tab, or on
 * Statistics for a type that has no records; it shows only the tabs that apply to the exercise's type.
 *
 * [date] is the ISO date the screen was opened on: the statistics' "this workout", week, month and year are relative
 * to it. It is null when the exercise has no workout to refer to (the overview of an exercise that was never logged):
 * the "this workout" period is then left out, and the week, the month and the year are relative to today.
 */
@Serializable
data class ProgressKey(
    val exerciseId: Long,
    val date: String? = null,
) : NavKey
