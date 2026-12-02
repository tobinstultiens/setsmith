package io.github.tobinstultiens.setsmith.core.domain.backup

import kotlinx.coroutines.flow.Flow

/**
 * Starts automatic backups (DAT-02) in the background, without the app being open. Implemented in `:app` with
 * WorkManager; the backup itself is [io.github.tobinstultiens.setsmith.core.domain.usecase.RunAutomaticBackupUseCase].
 *
 * Only one automatic backup is waiting or running at a time: scheduling again replaces the waiting one.
 */
interface AutomaticBackupScheduler {
    /**
     * The workout data changed: a backup runs [AutomaticBackupRules.DELAY_AFTER_CHANGE] from now, replacing one
     * that was waiting, so a whole workout ends in one backup. Does nothing while no folder is chosen. Never throws.
     */
    suspend fun scheduleAfterChange()

    /** Runs an automatic backup now, the same way as a scheduled one, replacing one that was waiting. */
    fun runNow()

    /** Cancels a waiting backup, for example because automatic backup was turned off. */
    fun cancel()

    /** Whether a backup is running and when the next one is due. */
    val schedule: Flow<AutomaticBackupSchedule>
}
