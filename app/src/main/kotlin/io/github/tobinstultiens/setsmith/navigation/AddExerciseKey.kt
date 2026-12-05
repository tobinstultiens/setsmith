package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** What a tap on an exercise in the exercise list does (UI-02b). */
@Serializable
enum class ExerciseListMode {
    /** Choose the exercise for the day: it is added there and its training screen opens (Home's add button). */
    ADD_TO_DAY,

    /** Manage the exercises: a tap opens the exercise's editor and nothing is added to any day (the drawer). */
    MANAGE,
}

/**
 * Navigation key of the exercise list (LOG-03, UI-02b). In [ExerciseListMode.ADD_TO_DAY], the default, it is
 * opened to add an exercise to the workout of [date], an ISO date (`2026-12-02`), and hands [date] on to the
 * training screen. In [ExerciseListMode.MANAGE] a tap opens the editor instead and [date] is not used.
 * The mode is part of the key, so it survives rotation and process death.
 */
@Serializable
data class AddExerciseKey(
    val date: String,
    val mode: ExerciseListMode = ExerciseListMode.ADD_TO_DAY,
) : NavKey
