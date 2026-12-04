package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the training screen of one exercise on one day. [date] is an ISO date (`2026-12-02`).
 * With [selectedSetId] the Track tab opens with that set of the day selected for editing (from the history).
 * [recordNoticeExerciseId] is set when a superset jump (LOG-11) opens the screen right after a new record of that
 * exercise was saved: the screen shows that record's notice once.
 */
@Serializable
data class TrainingKey(
    override val exerciseId: Long,
    val date: String,
    val selectedSetId: Long? = null,
    val recordNoticeExerciseId: Long? = null,
) : NavKey,
    ExerciseTabsKey {
    override val day: String get() = date
}
