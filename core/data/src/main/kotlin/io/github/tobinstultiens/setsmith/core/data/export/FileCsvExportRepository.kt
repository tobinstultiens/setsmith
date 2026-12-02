package io.github.tobinstultiens.setsmith.core.data.export

import io.github.tobinstultiens.setsmith.core.domain.export.CsvExportWriter
import io.github.tobinstultiens.setsmith.core.domain.export.ExportDateRange
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind
import io.github.tobinstultiens.setsmith.core.domain.export.ExportResult
import io.github.tobinstultiens.setsmith.core.domain.repository.CsvExportRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * CSV export with files (DAT-03). The rows come from [CsvExportWriter] and are streamed through a buffered UTF-8
 * writer into the destination, one record at a time. UTF-8 is written without a byte order mark.
 *
 * A failed write never counts as success: a document the user created is deleted again (when its provider
 * allows it), and a file for the share sheet is written under a temporary name and renamed only when complete.
 *
 * [shareDir] is the folder the app's non-exported file provider hands out (the backup's); only this feature's own
 * `setsmith_*.csv` files in it are replaced, so a shared backup there is left alone.
 */
internal class FileCsvExportRepository(
    private val writer: CsvExportWriter,
    private val documents: ExportDocuments,
    private val shareDir: File,
    private val ioDispatcher: CoroutineDispatcher,
) : CsvExportRepository {
    private val mutex = Mutex()

    override suspend fun exportTo(
        kind: ExportKind,
        range: ExportDateRange,
        destinationUri: String,
    ): ExportResult =
        serialized {
            try {
                val rows = documents.openOutput(destinationUri).use { write(kind, range, it) }
                ExportResult.Done(rows, destinationUri)
            } catch (cancellation: CancellationException) {
                documents.delete(destinationUri)
                throw cancellation
            } catch (_: Exception) {
                documents.delete(destinationUri)
                ExportResult.Failed
            }
        }

    override suspend fun exportForSharing(
        kind: ExportKind,
        range: ExportDateRange,
        fileName: String,
    ): ExportResult =
        serialized {
            shareDir.mkdirs()
            shareDir
                .listFiles { file -> file.name.startsWith("setsmith_") && file.name.endsWith(".csv") }
                ?.forEach { it.delete() }
            // Only the name counts: a path in it cannot place the file elsewhere.
            val target = File(shareDir, File(fileName).name)
            val temporary = File(shareDir, target.name + ".tmp")
            try {
                val rows = documents.openFile(temporary).use { write(kind, range, it) }
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
                ExportResult.Done(rows, documents.shareableUri(target))
            } catch (cancellation: CancellationException) {
                temporary.delete()
                target.delete()
                throw cancellation
            } catch (_: Exception) {
                temporary.delete()
                target.delete()
                ExportResult.Failed
            }
        }

    private suspend fun write(
        kind: ExportKind,
        range: ExportDateRange,
        stream: OutputStream,
    ): Int {
        val out = stream.bufferedWriter(StandardCharsets.UTF_8)
        val rows =
            when (kind) {
                ExportKind.WORKOUTS -> writer.writeWorkouts(range, out)
                ExportKind.BODY -> writer.writeBody(range, out)
            }
        out.flush()
        return rows
    }

    private suspend fun serialized(block: suspend () -> ExportResult): ExportResult =
        mutex.withLock { withContext(ioDispatcher) { block() } }
}
