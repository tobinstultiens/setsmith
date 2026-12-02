package io.github.tobinstultiens.setsmith.core.domain.export

import java.time.LocalDate

/**
 * The days an export covers. [start] and [end] are both inclusive and each optional: no [start] means from
 * the beginning, no [end] means up to the latest, neither means everything.
 */
data class ExportDateRange(
    val start: LocalDate? = null,
    val end: LocalDate? = null,
) {
    /** False when the range ends before it starts; nothing can lie in it. */
    val isValid: Boolean get() = start == null || end == null || start <= end

    operator fun contains(date: LocalDate): Boolean = (start == null || date >= start) && (end == null || date <= end)

    companion object {
        val All = ExportDateRange()
    }
}

/** The two files that can be exported. */
enum class ExportKind(
    private val namePart: String,
) {
    WORKOUTS("workouts"),
    BODY("body"),
    ;

    /** The suggested file name, such as `setsmith_workouts_2026-12-02.csv`; [today] is the day of the export. */
    fun fileName(today: LocalDate): String = "setsmith_${namePart}_${ExportFormats.date(today)}.csv"

    companion object {
        const val MIME_TYPE = "text/csv"
    }
}

/** What an export did. */
sealed interface ExportResult {
    /** The file is complete at [uri] and holds [rows] rows below the header. */
    data class Done(
        val rows: Int,
        val uri: String,
    ) : ExportResult

    /** Nothing usable was written; no file is left behind where one could be mistaken for the export. */
    data object Failed : ExportResult
}
