package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.export.ExportDateRange
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind
import io.github.tobinstultiens.setsmith.core.domain.export.ExportResult

/**
 * Writes the CSV export files (DAT-03). Destinations are URI strings so this interface stays free of Android
 * types. The file is written as a stream; if writing fails, the destination is not left behind as a partial
 * file and the result is [ExportResult.Failed]. All functions are main-safe.
 */
interface CsvExportRepository {
    /** Writes the [kind] file for [range] into the document at [destinationUri] (made by the file picker). */
    suspend fun exportTo(
        kind: ExportKind,
        range: ExportDateRange,
        destinationUri: String,
    ): ExportResult

    /**
     * Writes the file named [fileName] into the app's private share folder and returns, in [ExportResult.Done],
     * a URI other apps can be given read access to.
     */
    suspend fun exportForSharing(
        kind: ExportKind,
        range: ExportDateRange,
        fileName: String,
    ): ExportResult
}
