package io.github.tobinstultiens.setsmith.feature.data.export

import io.github.tobinstultiens.setsmith.core.domain.export.ExportDateRange
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind
import java.time.LocalDate

/**
 * What the CSV export screen shows. [start] and [end] are the optional, inclusive ends of the date range.
 *
 * [saveRequest] asks the route to open the system file picker, [shareRequest] (the URI of the file) to open the share sheet; the route
 * clears them once it has. [work] is the file being written.
 */
data class ExportUiState(
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val work: ExportKind? = null,
    val saveRequest: SaveRequest? = null,
    val shareRequest: String? = null,
    val message: ExportMessage? = null,
) {
    val range: ExportDateRange get() = ExportDateRange(start, end)

    /** False when the range ends before it starts; exporting is then not offered. */
    val isRangeValid: Boolean get() = range.isValid

    /** While true, no other export can be started. */
    val isBusy: Boolean get() = work != null || saveRequest != null || shareRequest != null
}

/** The file picker is to open for [kind], suggesting [fileName]. */
data class SaveRequest(
    val kind: ExportKind,
    val fileName: String,
)

/** The result of the last export, shown until the next one starts. */
sealed interface ExportMessage {
    /** The file was written and holds [rows] rows below its header row. */
    data class Exported(
        val kind: ExportKind,
        val rows: Int,
    ) : ExportMessage

    data object Failed : ExportMessage
}
