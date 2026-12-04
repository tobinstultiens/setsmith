package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.log.DataLog
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import kotlinx.coroutines.CancellationException

private const val TAG = "AutomaticBackup"

/**
 * Reschedules the automatic backup (DAT-02) after a change that is already stored. Scheduling never makes the
 * change fail: an error is only logged.
 */
@Suppress("TooGenericExceptionCaught")
internal suspend fun AutomaticBackupScheduler.scheduleAfterChangeQuietly() {
    try {
        scheduleAfterChange()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        DataLog.warn(TAG, "Automatic backup could not be scheduled", failure)
    }
}
