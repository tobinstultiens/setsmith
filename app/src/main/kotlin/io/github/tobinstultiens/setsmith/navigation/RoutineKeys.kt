package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/*
 * The routine screens carry the day selected on the home screen when the routines were opened ([date], an ISO date
 * such as `2026-12-02`): tapping an exercise of a routine day opens its training screen on that day, and "Log all"
 * logs the routine day to it (RTN-03).
 */

/** Navigation key of the routine list (RTN-01), opened from the home screen's menu while [date] is selected. */
@Serializable
data class RoutinesKey(
    val date: String,
) : NavKey

/** Navigation key of one routine (RTN-01): its notes and its days, opened from the routine list. */
@Serializable
data class RoutineKey(
    val routineId: Long,
    val date: String,
) : NavKey

/** Navigation key of one day of a routine (RTN-01): its exercises, opened from the routine. */
@Serializable
data class RoutineDayKey(
    val dayId: Long,
    val date: String,
) : NavKey

/** Navigation key of one exercise of a routine day (RTN-02): its predefined sets, opened from the day. */
@Serializable
data class RoutineExerciseKey(
    val routineExerciseId: Long,
) : NavKey

/** Navigation key of the review "Log all" opens (RTN-03): the sets of the routine day [dayId] to log to [date]. */
@Serializable
data class LogRoutineDayKey(
    val dayId: Long,
    val date: String,
) : NavKey
