package io.github.tobinstultiens.setsmith.core.data.export

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import io.github.tobinstultiens.setsmith.core.data.backup.ContentResolverDocuments
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Reaches the document the user created for an export, by URI string. Tests replace it with plain files. It
 * mirrors the backup's document helper rather than extending it, so the two features stay independent.
 */
internal interface ExportDocuments {
    fun openOutput(uri: String): OutputStream

    /** A stream into the private [file] of the share folder. */
    fun openFile(file: File): OutputStream

    /** Deletes the document at [uri] if it can; used to take back a file whose writing failed. */
    fun delete(uri: String)

    /** A URI for the private [file] that other apps can be granted read access to. */
    fun shareableUri(file: File): String
}

/** Documents of the Storage Access Framework, through the content resolver; no storage permission is needed. */
internal class ContentResolverExportDocuments(
    private val context: Context,
) : ExportDocuments {
    // "wt" truncates: some providers keep the old tail of a longer file with plain "w".
    override fun openOutput(uri: String): OutputStream =
        context.contentResolver.openOutputStream(uri.toUri(), "wt") ?: throw FileNotFoundException(uri)

    override fun openFile(file: File): OutputStream = FileOutputStream(file)

    override fun delete(uri: String) {
        val target: Uri = uri.toUri()
        try {
            DocumentsContract.deleteDocument(context.contentResolver, target)
        } catch (_: Exception) {
            // A provider that cannot delete leaves an empty or partial document; the export is reported as failed.
        }
    }

    // The share folder and its provider are the ones the backup already declares; only the file differs.
    override fun shareableUri(file: File): String =
        FileProvider.getUriForFile(context, ContentResolverDocuments.authority(context), file).toString()
}
