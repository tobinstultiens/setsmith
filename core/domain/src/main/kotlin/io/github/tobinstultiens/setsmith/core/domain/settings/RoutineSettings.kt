package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow

/**
 * The routine screen's one choice (UI-09): which routine was open last, so the routines entry opens it again, also
 * after the app was closed. Split off from [SettingsRepository] (which extends it) for the detekt limit; stored in
 * the settings DataStore file. A routine that no longer exists is skipped by the screen.
 */
interface RoutineSettings {
    /** The id of the routine shown last, or null until one is stored. It may name a routine deleted since. */
    val lastRoutineId: Flow<Long?>

    suspend fun setLastRoutineId(id: Long)
}
