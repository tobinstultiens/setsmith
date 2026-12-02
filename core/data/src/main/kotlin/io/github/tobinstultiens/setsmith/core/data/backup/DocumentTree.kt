package io.github.tobinstultiens.setsmith.core.data.backup

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * A folder the user picked with the system folder picker, named by its tree URI, and the documents directly in it.
 * Tests replace it with a plain directory. Functions may throw; [DocumentTreeBackupFolders] turns that into results.
 */
internal interface DocumentTree {
    /** Keeps read and write permission for [treeUri] across restarts. Throws a SecurityException if it cannot. */
    fun takePermission(treeUri: String)

    fun releasePermission(treeUri: String)

    /**
     * What identifies the folder [treeUri] to its storage app (its authority and tree document id), equal for two
     * URIs of the same folder even if they are spelled differently; null if [treeUri] is not a tree URI.
     */
    fun folderKey(treeUri: String): String?

    /** Null if the folder can be reached with a kept permission, otherwise why not. */
    fun problem(treeUri: String): FolderProblem?

    /** The folder's name as its storage app shows it, or null if it cannot be read. */
    fun folderName(treeUri: String): String?

    /** The documents directly in the folder. */
    fun list(treeUri: String): List<FolderDocument>

    /** Creates an empty document named [name] (the storage app may adjust the name) and returns it. */
    fun create(
        treeUri: String,
        name: String,
        mimeType: String,
    ): FolderDocument

    /** The current name of the document [documentId], or null if it is gone. */
    fun nameOf(
        treeUri: String,
        documentId: String,
    ): String?

    fun openOutput(
        treeUri: String,
        documentId: String,
    ): OutputStream

    fun openInput(
        treeUri: String,
        documentId: String,
    ): InputStream

    /** Deletes the document [documentId]; false if the storage app did not. */
    fun delete(
        treeUri: String,
        documentId: String,
    ): Boolean
}

/** [DocumentTree] through the Storage Access Framework: no storage permission, any storage app (also cloud ones). */
internal class ContentResolverDocumentTree(
    private val context: Context,
) : DocumentTree {
    private val resolver: ContentResolver get() = context.contentResolver

    override fun takePermission(treeUri: String) {
        resolver.takePersistableUriPermission(treeUri.toUri(), READ_WRITE)
    }

    override fun releasePermission(treeUri: String) {
        val uri = treeUri.toUri()
        if (resolver.persistedUriPermissions.any { it.uri == uri }) {
            resolver.releasePersistableUriPermission(
                uri,
                READ_WRITE,
            )
        }
    }

    @Suppress("SwallowedException") // Not a tree URI: it has no key, and is only ever the same as itself.
    override fun folderKey(treeUri: String): String? =
        try {
            val uri = treeUri.toUri()
            uri.authority?.let { authority -> "$authority/${DocumentsContract.getTreeDocumentId(uri)}" }
        } catch (_: IllegalArgumentException) {
            null
        }

    @Suppress("TooGenericExceptionCaught", "SwallowedException") // Any failure of the storage app means "unreachable".
    override fun problem(treeUri: String): FolderProblem? {
        val uri = treeUri.toUri()
        val held = resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission && it.isWritePermission }
        if (!held) return FolderProblem.PERMISSION_LOST
        return try {
            val exists = query(rootDocument(uri), arrayOf(Document.COLUMN_DOCUMENT_ID)) { it.moveToFirst() } == true
            if (exists) null else FolderProblem.MISSING
        } catch (_: SecurityException) {
            FolderProblem.PERMISSION_LOST
        } catch (_: Exception) {
            // FileNotFoundException, IllegalArgumentException or IllegalStateException from the storage app.
            FolderProblem.MISSING
        }
    }

    override fun folderName(treeUri: String): String? =
        query(rootDocument(treeUri.toUri()), arrayOf(Document.COLUMN_DISPLAY_NAME)) { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    override fun list(treeUri: String): List<FolderDocument> {
        val uri = treeUri.toUri()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
        return query(children, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME)) { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    add(FolderDocument(id, cursor.getString(1).orEmpty()))
                }
            }
        } ?: throw IOException("The folder could not be listed")
    }

    override fun create(
        treeUri: String,
        name: String,
        mimeType: String,
    ): FolderDocument {
        val created =
            DocumentsContract.createDocument(resolver, rootDocument(treeUri.toUri()), mimeType, name)
                ?: throw IOException("The document could not be created")
        val id = DocumentsContract.getDocumentId(created)
        return FolderDocument(id, nameOf(treeUri, id) ?: name)
    }

    @Suppress("SwallowedException") // A document that cannot be found has no name.
    override fun nameOf(
        treeUri: String,
        documentId: String,
    ): String? =
        try {
            query(document(treeUri, documentId), arrayOf(Document.COLUMN_DISPLAY_NAME)) { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: FileNotFoundException) {
            null
        }

    // A new, empty document: plain "w" is the mode every storage app supports.
    override fun openOutput(
        treeUri: String,
        documentId: String,
    ): OutputStream =
        resolver.openOutputStream(document(treeUri, documentId), "w") ?: throw FileNotFoundException(documentId)

    override fun openInput(
        treeUri: String,
        documentId: String,
    ): InputStream = resolver.openInputStream(document(treeUri, documentId)) ?: throw FileNotFoundException(documentId)

    override fun delete(
        treeUri: String,
        documentId: String,
    ): Boolean = DocumentsContract.deleteDocument(resolver, document(treeUri, documentId))

    private fun rootDocument(tree: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

    private fun document(
        treeUri: String,
        documentId: String,
    ): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri.toUri(), documentId)

    private fun <T> query(
        uri: Uri,
        columns: Array<String>,
        read: (Cursor) -> T,
    ): T? = resolver.query(uri, columns, null, null, null)?.use(read)

    private companion object {
        const val READ_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
