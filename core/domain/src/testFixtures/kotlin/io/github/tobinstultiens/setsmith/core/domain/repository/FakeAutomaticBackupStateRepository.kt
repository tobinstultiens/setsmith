package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupAttempt
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupStatus
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.PendingBackup
import io.github.tobinstultiens.setsmith.core.domain.backup.WrittenBackup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [AutomaticBackupStateRepository] for tests in any module, with the same folder checks as the real one. */
class FakeAutomaticBackupStateRepository(
    folder: BackupFolder? = null,
) : AutomaticBackupStateRepository {
    private val current = MutableStateFlow(AutomaticBackupStatus(folder = folder))
    private val written = mutableListOf<WrittenBackup>()
    private var nextSequence = 1L

    /** The document of a run that has not finished, as stored. */
    var pending: PendingBackup? = null
        private set

    override val status: Flow<AutomaticBackupStatus> = current

    /** The stored status, for assertions. */
    val value: AutomaticBackupStatus get() = current.value

    override suspend fun setFolder(
        folder: BackupFolder?,
        sameFolderUris: Set<String>,
    ) {
        val previous = current.value
        if (folder == null) {
            current.value = AutomaticBackupStatus()
            return
        }
        val kept = sameFolderUris + folder.uri
        val sameAsBefore = previous.folder?.uri in kept
        current.value =
            AutomaticBackupStatus(folder = folder, lastSuccessAt = previous.lastSuccessAt.takeIf { sameAsBefore })
        val record = written.filter { it.folderUri in kept }.map { it.copy(folderUri = folder.uri) }
        written.clear()
        written += record
        pending = pending?.takeIf { it.folderUri == folder.uri }
    }

    override suspend fun writtenBackups(): List<WrittenBackup> = written.toList()

    override suspend fun pendingBackup(): PendingBackup? = pending

    override suspend fun setPendingBackup(pending: PendingBackup) {
        this.pending = pending
    }

    override suspend fun clearPendingBackup() {
        pending = null
    }

    override suspend fun addWrittenBackup(
        folderUri: String,
        document: FolderDocument,
    ) {
        if (current.value.folder?.uri != folderUri) return
        written += WrittenBackup(folderUri, document, nextSequence++)
        pending = null
    }

    /** Records [document] as written, as if by an earlier run; for setting up a folder with old backups. */
    fun seedWritten(
        folderUri: String,
        document: FolderDocument,
        sequence: Long = nextSequence,
    ) {
        written += WrittenBackup(folderUri, document, sequence)
        nextSequence = maxOf(nextSequence, sequence + 1)
    }

    override suspend fun forgetBackups(backups: Collection<WrittenBackup>) {
        written.removeAll(backups.toSet())
    }

    override suspend fun recordAttempt(
        folderUri: String,
        attempt: AutomaticBackupAttempt,
    ) {
        current.update { status ->
            if (status.folder?.uri != folderUri) {
                status
            } else {
                status.copy(
                    lastAttempt = attempt,
                    lastSuccessAt =
                        if (attempt.outcome == AutomaticBackupOutcome.WRITTEN) attempt.at else status.lastSuccessAt,
                )
            }
        }
    }
}
