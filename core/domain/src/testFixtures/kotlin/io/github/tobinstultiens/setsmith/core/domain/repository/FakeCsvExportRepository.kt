package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.export.ExportDateRange
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind
import io.github.tobinstultiens.setsmith.core.domain.export.ExportResult
import kotlinx.coroutines.CompletableDeferred

/**
 * In-memory [CsvExportRepository] for tests. [rows] is the row count it reports; set [succeeds] to false to make
 * it fail, and [gate] to hold calls until the test completes it. Every call is recorded.
 */
class FakeCsvExportRepository(
    var rows: Int = 3,
    var succeeds: Boolean = true,
) : CsvExportRepository {
    data class Call(
        val kind: ExportKind,
        val range: ExportDateRange,
        val target: String,
    )

    val saved = mutableListOf<Call>()
    val shared = mutableListOf<Call>()
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun exportTo(
        kind: ExportKind,
        range: ExportDateRange,
        destinationUri: String,
    ): ExportResult {
        gate?.await()
        saved += Call(kind, range, destinationUri)
        return if (succeeds) ExportResult.Done(rows, destinationUri) else ExportResult.Failed
    }

    override suspend fun exportForSharing(
        kind: ExportKind,
        range: ExportDateRange,
        fileName: String,
    ): ExportResult {
        gate?.await()
        shared += Call(kind, range, fileName)
        return if (succeeds) ExportResult.Done(rows, "content://exports/$fileName") else ExportResult.Failed
    }
}
