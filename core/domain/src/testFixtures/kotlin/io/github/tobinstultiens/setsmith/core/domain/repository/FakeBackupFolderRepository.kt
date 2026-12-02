package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import kotlinx.coroutines.CompletableDeferred

/**
 * In-memory [BackupFolderRepository] for tests: one folder per URI, holding documents with a content marker.
 * Failures are set through the public properties; deletes are recorded. Like the real one, it refuses to delete
 * a document whose name is not an automatic backup's, or that is no longer in the folder under that name.
 */
class FakeBackupFolderRepository(
    var problem: FolderProblem? = null,
    var createSucceeds: Boolean = true,
    var writeSucceeds: Boolean = true,
    var deleteSucceeds: Boolean = true,
    var adoptable: Boolean = true,
) : BackupFolderRepository {
    private val folders = mutableMapOf<String, MutableMap<FolderDocument, String>>()
    private var nextId = 1

    val deleted = mutableListOf<FolderDocument>()
    val released = mutableListOf<String>()

    /** Holds [writeBackup] until completed, to observe a running backup or cancel it. */
    var writeGate: CompletableDeferred<Unit>? = null

    /** The documents in [folderUri] by name, with their content. */
    fun contents(folderUri: String): Map<String, String> =
        folders[folderUri].orEmpty().mapKeys { it.key.name }.toSortedMap()

    /** The names of the documents in [folderUri], sorted. */
    fun names(folderUri: String): List<String> = contents(folderUri).keys.toList()

    /** Puts a document named [name] with [content] into [folderUri], as the user or another app would. */
    fun put(
        folderUri: String,
        name: String,
        content: String = "foreign",
    ): FolderDocument {
        val document = FolderDocument("doc-${nextId++}", name)
        folders.getOrPut(folderUri) { mutableMapOf() }[document] = content
        return document
    }

    /** Removes the document named [name], as if the user deleted it. */
    fun removeDocument(
        folderUri: String,
        name: String,
    ) {
        folders[folderUri]?.keys?.removeAll { it.name == name }
    }

    /**
     * Makes [otherUri] a second URI of the folder [folderUri], as a storage app may hand out for the same folder:
     * both reach the same documents, and [isSameFolder] is true for them.
     */
    fun alias(
        otherUri: String,
        folderUri: String,
    ) {
        folders[otherUri] = folders.getOrPut(folderUri) { mutableMapOf() }
    }

    /** Removes the folder and everything in it, as if the user deleted it. */
    fun removeFolder(folderUri: String) {
        folders.remove(folderUri)
    }

    override suspend fun adopt(folderUri: String): BackupFolder? {
        if (!adoptable) return null
        folders.getOrPut(folderUri) { mutableMapOf() }
        return BackupFolder(folderUri, folderUri.substringAfterLast('/'))
    }

    override suspend fun release(folderUri: String) {
        released += folderUri
    }

    override fun isSameFolder(
        first: String,
        second: String,
    ): Boolean = first == second || folders[first].let { it != null && it === folders[second] }

    override suspend fun check(folderUri: String): FolderProblem? =
        problem ?: if (folderUri in folders) null else FolderProblem.MISSING

    override suspend fun list(folderUri: String): FolderListing =
        check(folderUri)?.let { FolderListing.Unavailable(it) }
            ?: FolderListing.Available(folders.getValue(folderUri).keys.toList())

    override suspend fun create(
        folderUri: String,
        name: String,
    ): FolderDocument? {
        if (!createSucceeds || check(folderUri) != null) return null
        return put(folderUri, name, content = "")
    }

    override suspend fun writeBackup(
        folderUri: String,
        document: FolderDocument,
    ): Boolean {
        writeGate?.await()
        val folder = folders[folderUri] ?: return false
        if (document !in folder) return false
        folder[document] = if (writeSucceeds) COMPLETE else "partial"
        return writeSucceeds
    }

    override suspend fun delete(
        folderUri: String,
        document: FolderDocument,
    ): Boolean {
        val folder = folders[folderUri] ?: return false
        if (!deleteSucceeds || !AutomaticBackupRules.isAutomaticBackupName(document.name) || document !in folder) {
            return false
        }
        folder.remove(document)
        deleted += document
        return true
    }

    companion object {
        /** The content of a complete backup written by [writeBackup]. */
        const val COMPLETE = "complete backup"
    }
}
