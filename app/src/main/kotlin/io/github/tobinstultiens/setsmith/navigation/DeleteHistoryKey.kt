package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation key of the screen that deletes workout history in bulk (DAT-04), reached from the settings screen. */
@Serializable
data object DeleteHistoryKey : NavKey
