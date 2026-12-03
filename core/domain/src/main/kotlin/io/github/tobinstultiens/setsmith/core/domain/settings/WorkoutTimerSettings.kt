package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow

/**
 * The options of the workout timer (LOG-10), both off by default.
 *
 * @property autoStart the first set saved for today starts today's timer (`WorkoutTimeRules.autoStarts`).
 * @property autoStop ticking the last open set of today stops it, while "Mark sets complete" is on
 *   (`WorkoutTimeRules.autoStops`).
 */
data class WorkoutTimerOptions(
    val autoStart: Boolean = false,
    val autoStop: Boolean = false,
) {
    companion object {
        val Default = WorkoutTimerOptions()
    }
}

/** The stored timer options, split off from [SettingsRepository] (which extends it) for the detekt limit. */
interface WorkoutTimerSettings {
    /** The options last chosen; [WorkoutTimerOptions.Default] until they are stored. */
    val workoutTimerOptions: Flow<WorkoutTimerOptions>

    suspend fun setWorkoutTimerOptions(options: WorkoutTimerOptions)
}
