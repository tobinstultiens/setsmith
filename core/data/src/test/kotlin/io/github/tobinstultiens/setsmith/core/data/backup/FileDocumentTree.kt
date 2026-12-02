package io.github.tobinstultiens.setsmith.core.data.backup

import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * A [DocumentTree] on plain directories: the tree URI is the directory's path, a document id is the file name.
 * Like a storage app it keeps permissions per folder, renames a new document whose name is taken ("name (1).ext"),
 * and can be told to lose bytes while writing.
 */
internal class FileDocumentTree : DocumentTree {
    private val permitted = mutableSetOf<String>()

    /** When true, every write loses its last bytes, like an interrupted upload. */
    var truncateWrites = false

    /** Takes the permission away, as the user can in the system settings or by clearing the storage app. */
    fun revoke(treeUri: String) {
        permitted -= treeUri
    }

    override fun takePermission(treeUri: String) {
        if (!File(treeUri).isDirectory) throw SecurityException("No such folder")
        permitted += treeUri
    }

    /** A directory is the same folder under any spelling of its path, for example with a trailing `/.`. */
    override fun folderKey(treeUri: String): String = File(treeUri).canonicalPath

    override fun releasePermission(treeUri: String) {
        permitted -= treeUri
    }

    override fun problem(treeUri: String): FolderProblem? =
        when {
            treeUri !in permitted -> FolderProblem.PERMISSION_LOST
            !File(treeUri).isDirectory -> FolderProblem.MISSING
            else -> null
        }

    override fun folderName(treeUri: String): String = File(treeUri).name

    override fun list(treeUri: String): List<FolderDocument> =
        File(treeUri).listFiles()?.map { FolderDocument(it.name, it.name) } ?: throw IOException("Cannot list")

    override fun create(
        treeUri: String,
        name: String,
        mimeType: String,
    ): FolderDocument {
        check(problem(treeUri) == null) { "Folder not usable" }
        var file = File(treeUri, name)
        var counter = 1
        while (file.exists()) {
            file = File(treeUri, "${name.substringBeforeLast('.')} (${counter++}).${name.substringAfterLast('.')}")
        }
        check(file.createNewFile())
        return FolderDocument(file.name, file.name)
    }

    override fun nameOf(
        treeUri: String,
        documentId: String,
    ): String? = File(treeUri, documentId).takeIf { it.isFile }?.name

    override fun openOutput(
        treeUri: String,
        documentId: String,
    ): OutputStream {
        check(problem(treeUri) == null) { "Folder not usable" }
        val output = FileOutputStream(File(treeUri, documentId))
        return if (truncateWrites) TruncatingOutputStream(output) else output
    }

    override fun openInput(
        treeUri: String,
        documentId: String,
    ): InputStream = FileInputStream(File(treeUri, documentId))

    override fun delete(
        treeUri: String,
        documentId: String,
    ): Boolean = problem(treeUri) == null && File(treeUri, documentId).delete()

    /** Drops the last 100 bytes written. */
    private class TruncatingOutputStream(
        output: OutputStream,
    ) : FilterOutputStream(output) {
        private val buffer = java.io.ByteArrayOutputStream()

        override fun write(b: Int) {
            buffer.write(b)
        }

        override fun write(
            b: ByteArray,
            off: Int,
            len: Int,
        ) {
            buffer.write(b, off, len)
        }

        override fun close() {
            val bytes = buffer.toByteArray()
            out.write(bytes, 0, maxOf(0, bytes.size - 100))
            out.close()
        }
    }
}
