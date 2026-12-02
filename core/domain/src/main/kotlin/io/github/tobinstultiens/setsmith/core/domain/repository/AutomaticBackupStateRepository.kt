package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupAttempt
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupStatus
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.PendingBackup
import io.github.tobinstultiens.setsmith.core.domain.backup.WrittenBackup
import kotlinx.coroutines.flow.Flow

/**
 * What automatic backup (DAT-02) remembers: the chosen folder, the last run, and which files in the folder this
 * app wrote. It belongs to this installation, like the folder permission it describes, so it is kept apart from
 * the settings: it is neither part of a backup file nor of Android's own backup, and a restore does not change it.
 *
 * Every write is atomic. Writes about a folder ([addWrittenBackup], [recordAttempt]) are ignored if another
 * folder was chosen in the meantime, so a run that was still busy cannot mix two folders' records.
 */
interface AutomaticBackupStateRepository {
    /** The chosen folder and the last run; emits again whenever they change. */
    val status: Flow<AutomaticBackupStatus>

    /**
     * Chooses [folder] for automatic backups, or none to turn them off. Forgets the last run, the record of written
     * backups and any pending document: they belong to the previous folder, whose files are never touched again.
     */
    suspend fun setFolder(folder: BackupFolder?)

    /** The verified backups this app wrote, oldest first. */
    suspend fun writtenBackups(): List<WrittenBackup>

    /** The document of a run that has not finished, if there is one. */
    suspend fun pendingBackup(): PendingBackup?

    /** Remembers [pending] before anything is written into it, so an interrupted run can be cleaned up. */
    suspend fun setPendingBackup(pending: PendingBackup)

    suspend fun clearPendingBackup()

    /**
     * Records [document] in [folderUri] as written and verified, newer than every recorded backup, and clears the
     * pending document. Ignored if [folderUri] is no longer the chosen folder.
     */
    suspend fun addWrittenBackup(
        folderUri: String,
        document: FolderDocument,
    )

    /** Forgets [backups], after they were deleted or because their files are gone. */
    suspend fun forgetBackups(backups: Collection<WrittenBackup>)

    /** Stores [attempt] as the last run for [folderUri]. Ignored if [folderUri] is no longer the chosen folder. */
    suspend fun recordAttempt(
        folderUri: String,
        attempt: AutomaticBackupAttempt,
    )
}
