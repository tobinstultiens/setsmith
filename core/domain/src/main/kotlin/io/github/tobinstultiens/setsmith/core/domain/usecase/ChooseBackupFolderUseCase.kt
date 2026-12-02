package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.repository.AutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupFolderRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Chooses the folder the user picked for automatic backups (DAT-02).
 *
 * The permission is kept first; if that fails nothing changes. Choosing the folder that was already chosen (or
 * whose backups are still recorded after automatic backup was turned off) keeps the record of the backups this app
 * wrote into it, even if the storage app returned another URI for it, so those backups are still pruned to the
 * newest five. Choosing another folder forgets that record, so nothing in the previous folder is ever deleted, and
 * releases the previous folder's permission.
 */
class ChooseBackupFolderUseCase
    @Inject
    constructor(
        private val state: AutomaticBackupStateRepository,
        private val folders: BackupFolderRepository,
    ) {
        /** Returns the chosen folder, or null if its permission could not be kept. */
        suspend operator fun invoke(folderUri: String): BackupFolder? {
            val folder = folders.adopt(folderUri) ?: return null
            val previous = state.status.first().folder
            val known = state.writtenBackups().map { it.folderUri } + listOfNotNull(previous?.uri)
            val sameFolder =
                known
                    .filter { it != folder.uri && folders.isSameFolder(it, folder.uri) }
                    .toSet()
            state.setFolder(folder, sameFolder)
            if (previous != null && previous.uri != folder.uri) folders.release(previous.uri)
            return folder
        }
    }
