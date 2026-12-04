package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation key of one routine (RTN-01): its notes and its days, opened from the routine list. */
@Serializable
data class RoutineKey(
    val routineId: Long,
) : NavKey

/** Navigation key of one day of a routine (RTN-01): its exercises, opened from the routine. */
@Serializable
data class RoutineDayKey(
    val dayId: Long,
) : NavKey

/** Navigation key of one exercise of a routine day (RTN-02): its predefined sets, opened from the day. */
@Serializable
data class RoutineExerciseKey(
    val routineExerciseId: Long,
) : NavKey
