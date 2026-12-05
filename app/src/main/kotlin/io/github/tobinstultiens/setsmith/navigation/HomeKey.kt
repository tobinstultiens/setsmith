package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the home screen, the start destination.
 *
 * [date] is an ISO date (`2026-12-02`) the screen should show when it is opened (the calendar's "Go to day"), or
 * null to open on today. [request] numbers such an opening: the screen applies a date once per [request], so a
 * rotation keeps the day the user moved on to, and opening the same date again shows it again.
 * With [selectExerciseId] (and a [date]) the screen opens in selection mode with that exercise selected: the training
 * screen's "Add to superset" starts the superset flow of the selection mode that way.
 */
@Serializable
data class HomeKey(
    val date: String? = null,
    val request: Int = 0,
    val selectExerciseId: Long? = null,
) : NavKey

/**
 * A request to open the home screen on [date] (an ISO date), numbered so that each one is applied once: the timer
 * notification's tap opens today (LOG-10).
 */
data class DayRequest(
    val number: Int,
    val date: String,
)

// Keys of the destinations reachable from the menu of the home screen.

@Serializable
data object BodyTrackerKey : NavKey

@Serializable
data object AnalysisKey : NavKey

@Serializable
data object SettingsKey : NavKey
