package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation

/**
 * Backs up the whole database and the settings to one file and restores them from one.
 *
 * Files are named by URI strings (`content://...` from the system file picker), so this interface stays
 * free of Android types. All functions are main-safe and run one at a time.
 *
 * Restore happens in two steps so the user can be warned in between: [prepareRestore] copies and checks
 * the file completely without touching the current data, then [commitRestore] marks the checked copy to
 * replace the current data the next time the app process starts. The app restarts right after the
 * commit; the replacement itself is done before the database or the settings are opened again, so no
 * screen ever sees half of the old and half of the new data.
 */
interface BackupRepository {
    /** Writes a complete backup into the document at [destinationUri]. Returns false if it could not. */
    suspend fun writeBackup(destinationUri: String): Boolean

    /**
     * Writes a complete backup named [fileName] into the app's private storage and returns a URI other
     * apps can be given read access to (for the share sheet), or null if it could not be written.
     */
    suspend fun writeShareableBackup(fileName: String): String?

    /** Copies the file at [sourceUri] into private storage and checks all of it. Replaces any earlier prepared file. */
    suspend fun prepareRestore(sourceUri: String): RestorePreparation

    /**
     * Marks the prepared backup to replace all current data at the next app start. Returns false, and
     * changes nothing, if there is no complete prepared backup.
     */
    suspend fun commitRestore(): Boolean

    /** Deletes a prepared backup that the user decided not to restore. */
    suspend fun discardPreparedRestore()

    /**
     * True, once, if the last committed restore could not be put in place and the data from before it was
     * kept. Later calls return false until another restore fails.
     */
    suspend fun takeFailedRestore(): Boolean
}
