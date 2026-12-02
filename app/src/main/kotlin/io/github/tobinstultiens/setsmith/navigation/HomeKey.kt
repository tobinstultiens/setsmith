package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation key of the home screen, the start destination. */
@Serializable
data object HomeKey : NavKey

/*
 * Keys of the destinations reachable from the home screen. Until their issues are built each one
 * opens a placeholder screen.
 */

@Serializable
data object CalendarKey : NavKey

@Serializable
data object AddExerciseKey : NavKey

@Serializable
data object RoutinesKey : NavKey

@Serializable
data object BodyTrackerKey : NavKey

@Serializable
data object AnalysisKey : NavKey

@Serializable
data object ToolsKey : NavKey

@Serializable
data object SettingsKey : NavKey
