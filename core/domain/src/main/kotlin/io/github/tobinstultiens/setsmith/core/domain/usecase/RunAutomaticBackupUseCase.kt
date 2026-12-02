package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupAttempt
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.PendingBackup
import io.github.tobinstultiens.setsmith.core.domain.repository.AutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupFolderRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FolderListing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Writes one automatic backup (DAT-02) into the chosen folder and keeps the newest five, following
 * [AutomaticBackupRules]. The scheduled backup and "Back up now" both run this.
 *
 * 1. The folder must be listable; otherwise the run ends with the folder problem and touches nothing.
 * 2. A document left by an interrupted run is deleted, if the rules allow it.
 * 3. A new document is created and remembered as pending, then the backup is written into it and read back.
 *    If that fails (or the run is cancelled), only this new document is deleted.
 * 4. Only after the new backup is verified and recorded are old automatic backups beyond the newest five deleted.
 *
 * The outcome is stored as the last run. Returns null, and stores nothing, if no folder is chosen.
 * Callers run one at a time (the scheduler's unique work); the record is changed with atomic writes only.
 */
class RunAutomaticBackupUseCase
    @Inject
    constructor(
        private val state: AutomaticBackupStateRepository,
        private val folders: BackupFolderRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(): AutomaticBackupOutcome? {
            val folderUri =
                state.status
                    .first()
                    .folder
                    ?.uri ?: return null
            val outcome = run(folderUri)
            state.recordAttempt(folderUri, AutomaticBackupAttempt(clock.instant(), outcome))
            return outcome
        }

        private suspend fun run(folderUri: String): AutomaticBackupOutcome =
            when (val listing = folders.list(folderUri)) {
                is FolderListing.Unavailable -> {
                    AutomaticBackupOutcome.of(listing.problem)
                }

                is FolderListing.Available -> {
                    deleteUnfinished(folderUri, listing.documents)
                    val name =
                        AutomaticBackupRules.fileName(
                            LocalDateTime.now(clock),
                            listing.documents.map { it.name }.toSet(),
                        )
                    folders.create(folderUri, name)?.let { writeInto(folderUri, it) }
                        ?: AutomaticBackupOutcome.WRITE_FAILED
                }
            }

        /** Writes the backup into the new [document]; old backups are pruned only once it is verified and recorded. */
        private suspend fun writeInto(
            folderUri: String,
            document: FolderDocument,
        ): AutomaticBackupOutcome {
            state.setPendingBackup(PendingBackup(folderUri, document))
            val verified =
                try {
                    folders.writeBackup(folderUri, document)
                } catch (cancellation: CancellationException) {
                    withContext(NonCancellable) { discard(folderUri, document) }
                    throw cancellation
                }
            if (!verified) {
                discard(folderUri, document)
                return AutomaticBackupOutcome.WRITE_FAILED
            }
            state.addWrittenBackup(folderUri, document)
            prune(folderUri)
            return AutomaticBackupOutcome.WRITTEN
        }

        /** Deletes the document a crashed or cancelled run created, if it is still there unchanged. */
        private suspend fun deleteUnfinished(
            folderUri: String,
            present: List<FolderDocument>,
        ) {
            val pending = state.pendingBackup() ?: return
            if (AutomaticBackupRules.mayDeletePending(pending, folderUri, present, state.writtenBackups())) {
                folders.delete(folderUri, pending.document)
            }
            // Deleted, or not ours to delete any more: either way it is no longer pending.
            state.clearPendingBackup()
        }

        /** Deletes the document this run created and could not complete. */
        private suspend fun discard(
            folderUri: String,
            document: FolderDocument,
        ) {
            if (folders.delete(folderUri, document)) state.clearPendingBackup()
            // Otherwise it stays pending, and the next run tries again.
        }

        /** Deletes recorded automatic backups beyond the newest [AutomaticBackupRules.KEEP]. */
        private suspend fun prune(folderUri: String) {
            val present = (folders.list(folderUri) as? FolderListing.Available)?.documents ?: return
            val written = state.writtenBackups()
            val deleted =
                AutomaticBackupRules
                    .backupsToDelete(folderUri, written, present)
                    .filter { folders.delete(folderUri, it.document) }
            state.forgetBackups(deleted + AutomaticBackupRules.staleRecords(folderUri, written, present))
        }
    }
