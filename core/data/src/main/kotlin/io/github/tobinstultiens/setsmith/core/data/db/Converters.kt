package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.ColumnTypeConverter
import java.time.LocalDate

/**
 * Dates are stored as ISO-8601 text (`2026-01-15`): readable in a backup and sorted
 * correctly by plain text comparison.
 */
internal object Converters {
    @ColumnTypeConverter
    fun localDateToText(date: LocalDate): String = date.toString()

    @ColumnTypeConverter
    fun textToLocalDate(text: String): LocalDate = LocalDate.parse(text)
}
