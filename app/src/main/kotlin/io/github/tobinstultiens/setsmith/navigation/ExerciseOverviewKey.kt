package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * A destination that shows the History and Graph tabs of one exercise: the training screen ([TrainingKey]), where
 * there is a [day] to log on, and the exercise overview ([ExerciseOverviewKey]), where there is none. The two tabs'
 * ViewModels are created from this, so they are the same code in both places.
 */
interface ExerciseTabsKey {
    val exerciseId: Long

    /** The ISO date sets are copied to from the history, or null when the destination is read-only. */
    val day: String?
}

/**
 * Navigation key of the exercise overview: the History and Graph of one exercise, with its records, statistics,
 * notes and link, outside a workout. It has no day: nothing can be logged, changed or copied there, and opening or
 * leaving it stores nothing. Reached from the exercise picker's menu and from the calendar's day panel.
 */
@Serializable
data class ExerciseOverviewKey(
    override val exerciseId: Long,
) : NavKey,
    ExerciseTabsKey {
    override val day: String? get() = null
}
