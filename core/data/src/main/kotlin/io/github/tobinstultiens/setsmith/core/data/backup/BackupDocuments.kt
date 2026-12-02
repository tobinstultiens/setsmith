package io.github.tobinstultiens.setsmith.core.data.backup

import android.content.Context
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream

/** Reaches the documents the user picks, by URI string. Tests replace it with plain files. */
internal interface BackupDocuments {
    fun openInput(uri: String): InputStream

    fun openOutput(uri: String): OutputStream

    /** A URI for the private [file] that other apps can be granted read access to. */
    fun shareableUri(file: File): String
}

/** Documents of the Storage Access Framework, through the content resolver; no storage permission is needed. */
internal class ContentResolverDocuments(
    private val context: Context,
) : BackupDocuments {
    override fun openInput(uri: String): InputStream =
        context.contentResolver.openInputStream(uri.toUri()) ?: throw FileNotFoundException(uri)

    // "wt" truncates: some providers keep the old tail of a longer file with plain "w".
    override fun openOutput(uri: String): OutputStream =
        context.contentResolver.openOutputStream(uri.toUri(), "wt") ?: throw FileNotFoundException(uri)

    override fun shareableUri(file: File): String =
        FileProvider.getUriForFile(context, authority(context), file).toString()

    companion object {
        /** Also declared, as `${applicationId}.backups`, in this module's manifest. */
        fun authority(context: Context): String = "${context.packageName}.backups"
    }
}
