package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.serialization.Serializable

/*
 * Keys of the calculators. The 1RM and set calculators (TLS-02) are opened from the menu of the training screen of a
 * weight-and-reps exercise; both work for one exercise and add their sets to the workout of one day. The plate
 * calculator (TLS-03) is opened from the training screen of any exercise that records weight, or from the drawer of
 * the home screen without an exercise.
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

/**
 * The plate calculator (TLS-03). From the training screen it is opened for [exerciseId] with its current weight as
 * [target] (a number in the exercise's weight unit); from the drawer both are null and it works in the app's
 * unit system with the default bar.
 */
@Serializable
data class PlateCalculatorKey(
    val exerciseId: Long? = null,
    val target: Double? = null,
) : NavKey

/** Managing the plates (TLS-03), opened on the plates of [unit], or of the app's unit system when it is null. */
@Serializable
data class PlatesKey(
    val unit: UnitSystem? = null,
) : NavKey
