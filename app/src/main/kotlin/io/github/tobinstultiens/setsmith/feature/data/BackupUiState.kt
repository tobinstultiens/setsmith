package io.github.tobinstultiens.setsmith.feature.data

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupHealth
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupSummary
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import java.time.Instant

/**
 * What the backup and restore screen shows.
 *
 * [saveRequest] and [shareRequest] ask the route to open the system file picker (with that file name) or the
 * share sheet (with that URI); the route clears them once it has. [restoreCandidate] is a checked backup
 * waiting for the user to confirm that all current data is replaced. [restartRequired] means the restore is
 * committed and the app must restart to load it. [automatic] is the automatic backup (DAT-02).
 */
data class BackupUiState(
    val work: BackupWork? = null,
    val saveRequest: String? = null,
    val shareRequest: String? = null,
    val restoreCandidate: BackupSummary? = null,
    val message: BackupMessage? = null,
    val restartRequired: Boolean = false,
    val automatic: AutomaticBackupUiState = AutomaticBackupUiState(),
) {
    /** While true, no other backup or restore can be started. */
    val isBusy: Boolean get() = work != null || restartRequired || restoreCandidate != null
}

/**
 * Automatic backup (DAT-02): the folder, the time and result of the last backup, whether one runs now and when the
 * next is due.
 */
data class AutomaticBackupUiState(
    val folderName: String? = null,
    val health: AutomaticBackupHealth = AutomaticBackupHealth.NotSetUp,
    val running: Boolean = false,
    val nextRunAt: Instant? = null,
) {
    val isSetUp: Boolean get() = folderName != null

    /** "Back up now" runs only with a folder, and not while a backup runs. */
    val canBackUpNow: Boolean get() = isSetUp && !running
}

/** What is running. */
enum class BackupWork { BACKING_UP, CHECKING, RESTORING }

/** The result of the last action, shown until the next one starts. */
sealed interface BackupMessage {
    data object BackupSaved : BackupMessage

    data object BackupFailed : BackupMessage

    data class RestoreRefused(
        val reason: RestoreRefusal,
    ) : BackupMessage

    /** The checked backup could not be scheduled for restore; nothing was changed. */
    data object RestoreFailed : BackupMessage

    /** The restore committed before the last restart could not be put in place; the earlier data was kept. */
    data object PreviousRestoreFailed : BackupMessage

    /** The folder picked for automatic backup cannot be kept; the earlier choice stays. */
    data object FolderNotKept : BackupMessage
}
