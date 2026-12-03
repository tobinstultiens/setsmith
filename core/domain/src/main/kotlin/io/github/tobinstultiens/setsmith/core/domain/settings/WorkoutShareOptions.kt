package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow

/**
 * What "Share workout" (LOG-08) adds to the shared text besides the workout itself.
 *
 * @property includeVolume the volume of every weight-and-reps exercise and of the day.
 * @property includeSetCounts the number of sets of every exercise and of the day.
 */
data class WorkoutShareOptions(
    val includeVolume: Boolean = false,
    val includeSetCounts: Boolean = false,
) {
    companion object {
        val Default = WorkoutShareOptions()
    }
}

/**
 * The remembered choices of the share dialog, split off from [SettingsRepository] (which extends it) so that
 * interface stays within the detekt limit of functions per interface.
 */
interface WorkoutShareSettings {
    /** The share options last chosen; [WorkoutShareOptions.Default] until they are stored. */
    val workoutShareOptions: Flow<WorkoutShareOptions>

    suspend fun setWorkoutShareOptions(options: WorkoutShareOptions)
}
