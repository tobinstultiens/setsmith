package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/*
 * Keys of the calculators (TLS-02), opened from the menu of the training screen of a weight-and-reps exercise.
 * Both work for one exercise and add their sets to the workout of one day.
 */

/**
 * The 1RM calculator of [exerciseId]; sets it adds go to [date], an ISO date (`2026-12-02`). It starts with the
 * weight and reps of the set [setId] when it is not null (the set selected on the training screen), otherwise of
 * the last set of that day, otherwise empty.
 */
@Serializable
data class OneRepMaxCalculatorKey(
    val exerciseId: Long,
    val date: String,
    val setId: Long? = null,
) : NavKey

/** The set calculator of [exerciseId]; sets it adds go to [date], an ISO date (`2026-12-02`). */
@Serializable
data class SetCalculatorKey(
    val exerciseId: Long,
    val date: String,
) : NavKey
