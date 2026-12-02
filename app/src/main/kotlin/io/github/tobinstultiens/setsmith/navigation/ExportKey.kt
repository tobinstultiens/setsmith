package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation key of the CSV export screen (DAT-03), reached from the settings screen. */
@Serializable
data object ExportKey : NavKey
