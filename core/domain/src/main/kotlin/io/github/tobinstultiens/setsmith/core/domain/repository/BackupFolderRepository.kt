package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem

/**
 * The folder automatic backups (DAT-02) are written to, reached through the system's document access (a tree URI
 * from the folder picker; no storage permission). The folder may belong to a cloud storage app. All functions are
 * main-safe and never throw; a failure is reported in the result.
 */
interface BackupFolderRepository {
    /**
     * Keeps the permission for the folder at [folderUri], which the user just picked, across restarts, and returns
     * it with its name; null if the permission cannot be kept.
     */
    suspend fun adopt(folderUri: String): BackupFolder?

    /** Gives up the kept permission for [folderUri]. Nothing in the folder is changed. */
    suspend fun release(folderUri: String)

    /**
     * True if [first] and [second] name the same folder of the same storage app, as that app identifies it (for a
     * tree URI: its authority and tree document id), even if the two strings differ.
     */
    fun isSameFolder(
        first: String,
        second: String,
    ): Boolean

    /** Null if the folder can be reached with the kept permission, otherwise why not. */
    suspend fun check(folderUri: String): FolderProblem?

    /** The documents in the folder, or why it cannot be read. */
    suspend fun list(folderUri: String): FolderListing

    /** Creates an empty document named [name], or returns null if it cannot. The storage app may adjust the name. */
    suspend fun create(
        folderUri: String,
        name: String,
    ): FolderDocument?

    /**
     * Writes a complete backup of all data into [document], reads it back, and returns true only if what the folder
     * holds is the complete backup.
     */
    suspend fun writeBackup(
        folderUri: String,
        document: FolderDocument,
    ): Boolean

    /**
     * Deletes [document], which must still be in the folder under the same name. Refuses (returns false) for any
     * name that is not an automatic backup's.
     */
    suspend fun delete(
        folderUri: String,
        document: FolderDocument,
    ): Boolean
}

/** The content of the backup folder, or why it cannot be read. */
sealed interface FolderListing {
    data class Available(
        val documents: List<FolderDocument>,
    ) : FolderListing

    data class Unavailable(
        val problem: FolderProblem,
    ) : FolderListing
}
