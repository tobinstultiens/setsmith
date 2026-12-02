package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation key of the backup and restore screen (DAT-01), reached from the settings screen. */
@Serializable
data object BackupKey : NavKey
