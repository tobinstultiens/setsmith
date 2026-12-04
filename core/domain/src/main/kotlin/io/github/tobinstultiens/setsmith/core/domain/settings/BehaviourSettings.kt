package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow

/**
 * The two behaviour options of SET-01 that have no screen of their own: whether the training screen keeps the
 * display awake and whether Back on the home screen asks before leaving the app. Split off from
 * [SettingsRepository] (which extends it) for the detekt limit; stored, backed up and restored with the other
 * settings.
 */
interface BehaviourSettings {
    /** Whether the training screen keeps the screen awake while it is shown; false until stored. */
    val keepScreenOn: Flow<Boolean>

    suspend fun setKeepScreenOn(keep: Boolean)

    /** Whether Back on the home screen asks before the app is left; false until stored. */
    val confirmBeforeExit: Flow<Boolean>

    suspend fun setConfirmBeforeExit(confirm: Boolean)
}
