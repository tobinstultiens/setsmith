package io.github.tobinstultiens.setsmith.core.data.backup

import io.github.tobinstultiens.setsmith.core.data.log.DataLog
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupFolderRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FolderListing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.security.MessageDigest

/**
 * The automatic backup folder (DAT-02) on a [DocumentTree]. A backup is written by [FileBackupRepository] into a
 * private file and checked there, copied into the document, then read back from the storage app and compared byte
 * for byte (length and SHA-256): only then does it count as written.
 *
 * A delete is refused for any document whose name is not an automatic backup's, or that is no longer in the folder
 * under the name the caller knows, whatever the caller asks for.
 */
internal class DocumentTreeBackupFolders(
    private val tree: DocumentTree,
    private val backups: FileBackupRepository,
    private val ioDispatcher: CoroutineDispatcher,
) : BackupFolderRepository {
    override suspend fun adopt(folderUri: String): BackupFolder? =
        io {
            guarded("adopt folder") {
                tree.takePermission(folderUri)
                val name = guarded("folder name") { tree.folderName(folderUri) }
                BackupFolder(folderUri, name ?: fallbackName(folderUri))
            }
        }

    override suspend fun release(folderUri: String) {
        io { guarded("release folder") { tree.releasePermission(folderUri) } }
    }

    override fun isSameFolder(
        first: String,
        second: String,
    ): Boolean = first == second || tree.folderKey(first).let { it != null && it == tree.folderKey(second) }

    override suspend fun check(folderUri: String): FolderProblem? = io { problemOf(folderUri) }

    override suspend fun list(folderUri: String): FolderListing =
        io {
            val problem = problemOf(folderUri)
            if (problem != null) {
                FolderListing.Unavailable(problem)
            } else {
                guarded("list folder") { FolderListing.Available(tree.list(folderUri)) }
                    ?: FolderListing.Unavailable(FolderProblem.MISSING)
            }
        }

    override suspend fun create(
        folderUri: String,
        name: String,
    ): FolderDocument? = io { guarded("create document") { tree.create(folderUri, name, MIME_TYPE) } }

    override suspend fun writeBackup(
        folderUri: String,
        document: FolderDocument,
    ): Boolean =
        backups.withCheckedBackupFile { file ->
            guarded("copy to folder") {
                tree.openOutput(folderUri, document.id).use { output ->
                    file.inputStream().use { it.copyTo(output, COPY_BUFFER_BYTES) }
                    output.flush()
                }
                val expected = file.inputStream().use { digest(it) }
                val actual = tree.openInput(folderUri, document.id).use { digest(it) }
                actual == expected
            } == true
        }

    override suspend fun delete(
        folderUri: String,
        document: FolderDocument,
    ): Boolean =
        io {
            AutomaticBackupRules.isAutomaticBackupName(document.name) &&
                guarded("delete document") {
                    tree.nameOf(folderUri, document.id) == document.name && tree.delete(folderUri, document.id)
                } == true
        }

    /** The folder's problem; a check that fails in an unexpected way counts as a missing folder. */
    @Suppress("TooGenericExceptionCaught")
    private fun problemOf(folderUri: String): FolderProblem? =
        try {
            tree.problem(folderUri)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            DataLog.warn(BACKUP_LOG_TAG, "Backup folder check failed", failure)
            FolderProblem.MISSING
        }

    private suspend fun <T> io(block: suspend () -> T): T = withContext(ioDispatcher) { block() }

    /** Length and SHA-256 of everything in [input]. */
    private fun digest(input: InputStream): Pair<Long, String> {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        var length = 0L
        var read = input.read(buffer)
        while (read >= 0) {
            digest.update(buffer, 0, read)
            length += read
            read = input.read(buffer)
        }
        return length to digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        /** A backup file has no registered type of its own; the same as a manual backup. */
        const val MIME_TYPE = "application/octet-stream"
        const val COPY_BUFFER_BYTES = 64 * 1024

        /** The last part of a tree URI's path, for a storage app that does not report the folder's name. */
        fun fallbackName(folderUri: String): String =
            java.net.URLDecoder
                .decode(folderUri.substringAfterLast('/'), "UTF-8")
                .substringAfterLast('/')
                .substringAfterLast(':')
    }
}
